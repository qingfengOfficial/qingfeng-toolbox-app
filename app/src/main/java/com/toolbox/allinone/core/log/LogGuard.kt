package com.toolbox.allinone.core.log

import android.app.Activity
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.os.StrictMode
import com.toolbox.allinone.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 日志与稳定性守卫：一次性把“全方面”的观测点装好。
 *
 * 覆盖范围：
 *  - 未捕获异常（主线程 + 任意子线程）→ 现场快照落盘
 *  - 主线程卡顿看门狗（>1.5s 记 W，附主线程栈）
 *  - Activity 生命周期、配置变更、Intent
 *  - 内存压力（onTrimMemory / onLowMemory）
 *  - StrictMode 违规（仅 debug）
 *  - 本进程 logcat 持续捕获
 */
object LogGuard {

    private const val TAG = "LogGuard"
    private const val WATCHDOG_INTERVAL_MS = 1000L
    private const val STALL_THRESHOLD_MS = 1500L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val mainExecutor = java.util.concurrent.Executor { r -> mainHandler.post(r) }
    private var lastTick = 0L
    private var watchdogRunning = false
    private var maxStallMs = 0L

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            if (lastTick > 0) {
                val stall = now - lastTick - WATCHDOG_INTERVAL_MS
                if (stall > STALL_THRESHOLD_MS) {
                    maxStallMs = maxOf(maxStallMs, stall)
                    QfLog.w(TAG, "主线程卡顿 ${stall}ms\n${mainThreadStack()}")
                }
            }
            lastTick = now
            if (watchdogRunning) mainHandler.postDelayed(this, WATCHDOG_INTERVAL_MS)
        }
    }

    fun install(app: Application) {
        QfLog.install(app)
        QfLog.i(TAG, "启动 版本 ${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE}) pid=${Process.myPid()}")
        installCrashHandler(app)
        installLifecycleLogging(app)
        installStrictModeIfDebug()
        // logcat 进程启动是阻塞操作，放后台线程，避免拖慢冷启动。
        Thread({ LogcatBridge.start() }, "qf-logcat-boot").apply { isDaemon = true }.start()
        startWatchdog()
        QfLog.event(TAG, "log_pipeline_ready", "buffer=8000 file=2MBx5 logcat=${LogcatBridge.isRunning}")
    }

    // ------------------------------------------------------------ 崩溃

    private fun installCrashHandler(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeCrashSnapshot(app, thread.name, throwable) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** 把崩溃现场写成独立文件：环境 + 全部线程栈 + 最近日志 + logcat 尾巴。 */
    fun writeCrashSnapshot(context: Context, threadName: String, throwable: Throwable) {
        QfLog.logFatalSync(threadName, throwable)
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val body = buildString {
            appendLine("========== 崩溃快照 $stamp ==========")
            appendLine("线程: $threadName")
            appendLine("类型: ${throwable.javaClass.name}")
            appendLine("信息: ${throwable.message}")
            appendLine()
            appendLine(QfLog.environmentReport(context))
            appendLine()
            appendLine("---------- 异常堆栈 ----------")
            appendLine(throwable.stackTraceToString())
            appendLine("---------- 全部线程 ----------")
            Thread.getAllStackTraces().forEach { (t, frames) ->
                appendLine("\"${t.name}\" state=${t.state} id=${t.id}")
                frames.take(24).forEach { appendLine("    at $it") }
                appendLine()
            }
            appendLine("---------- 最近 300 条应用日志 ----------")
            QfLog.snapshot(limit = 300).forEach { appendLine(it.toFileLine().trimEnd()) }
            appendLine("---------- logcat 尾巴 ----------")
            appendLine(LogcatBridge.dump(600))
            appendLine("---------- 内存 ----------")
            appendLine("nativeHeap=${Debug.getNativeHeapAllocatedSize() / 1024}KB")
            val rt = Runtime.getRuntime()
            appendLine("javaUsed=${(rt.totalMemory() - rt.freeMemory()) / 1024}KB javaMax=${rt.maxMemory() / 1024}KB")
        }
        runCatching {
            val dir = QfLog.logDir(context).apply { mkdirs() }
            File(dir, "crash-$stamp.txt").writeText(body)
        }
        // R123：同一份快照再导出一份到公共下载目录，用户不用 root 也能把日志发出来。
        CrashExport.toDownloads(context, "崩溃-$stamp.txt", body)
        // R124：同时登记为「待查看报告」，下次启动时弹窗给用户复制 / 另存。
        CrashReportStore.save(context, "崩溃报告", body)
    }

    // ------------------------------------------------------------ 生命周期

    private fun installLifecycleLogging(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                val intent = activity.intent
                QfLog.d(TAG, "onCreate ${activity.javaClass.simpleName} action=${intent?.action} data=${intent?.data} restore=${savedInstanceState != null}")
            }

            override fun onActivityStarted(activity: Activity) {
                QfLog.d(TAG, "onStart ${activity.javaClass.simpleName}")
            }

            override fun onActivityResumed(activity: Activity) {
                QfLog.d(TAG, "onResume ${activity.javaClass.simpleName}")
            }

            override fun onActivityPaused(activity: Activity) {
                QfLog.d(TAG, "onPause ${activity.javaClass.simpleName}")
            }

            override fun onActivityStopped(activity: Activity) {
                QfLog.d(TAG, "onStop ${activity.javaClass.simpleName}")
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

            override fun onActivityDestroyed(activity: Activity) {
                QfLog.d(TAG, "onDestroy ${activity.javaClass.simpleName} finishing=${activity.isFinishing}")
            }
        })

        app.registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) {
                QfLog.i(TAG, "配置变更 uiMode=${newConfig.uiMode} night=${newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK} w=${newConfig.screenWidthDp}dp")
            }

            override fun onLowMemory() {
                QfLog.w(TAG, "onLowMemory")
            }

            override fun onTrimMemory(level: Int) {
                // 只记关键档位，避免刷屏。
                if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
                    QfLog.w(TAG, "onTrimMemory level=$level")
                }
            }
        })
    }

    // ------------------------------------------------------------ StrictMode

    private fun installStrictModeIfDebug() {
        if (!BuildConfig.DEBUG) return
        runCatching {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .detectCustomSlowCalls()
                    .penaltyListener(mainExecutor) { violation ->
                        QfLog.w("StrictMode", "线程策略: " + violation.stackTrace.take(6).joinToString(" <- "))
                    }
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectLeakedSqlLiteObjects()
                    .detectActivityLeaks()
                    .penaltyListener(mainExecutor) { violation ->
                        QfLog.w("StrictMode", "VM 策略: $violation")
                    }
                    .build()
            )
        }
    }

    // ------------------------------------------------------------ 看门狗

    private fun startWatchdog() {
        if (watchdogRunning) return
        watchdogRunning = true
        lastTick = SystemClock.uptimeMillis()
        mainHandler.postDelayed(tick, WATCHDOG_INTERVAL_MS)
    }

    fun stopWatchdog() {
        watchdogRunning = false
        mainHandler.removeCallbacks(tick)
    }

    fun maxStall(): Long = maxStallMs

    private fun mainThreadStack(): String {
        val main = Looper.getMainLooper().thread
        val frames = main.stackTrace
        return frames.take(20).joinToString("\n") { "    at $it" }
    }

    /** 手动触发一次全量诊断快照（用户点“抓取诊断包”时用）。 */
    fun captureDiagnostics(context: Context): File {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(QfLog.logDir(context).apply { mkdirs() }, "diag-$stamp.txt")
        file.writeText(
            buildString {
                appendLine(QfLog.environmentReport(context))
                appendLine("主线程最大卡顿: ${maxStallMs}ms")
                appendLine()
                appendLine("---------- 应用日志 ----------")
                QfLog.snapshot(limit = 2000).forEach { appendLine(it.toFileLine().trimEnd()) }
                appendLine("---------- logcat ----------")
                appendLine(LogcatBridge.dump(1000))
            }
        )
        QfLog.i(TAG, "诊断快照已生成 ${file.name}")
        return file
    }
}