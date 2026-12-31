package com.toolbox.allinone.core.log

import android.content.Context
import android.os.Build
import android.os.Process
import android.util.Log
import com.toolbox.allinone.core.storage.AppStorage
import com.toolbox.allinone.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 统一日志中枢。
 *
 * 定位：应用内的 catlog。三条来源汇总到同一套缓冲与落盘链路：
 *  1. 业务代码主动打点（[QfLog.i] / [w] / [e] / [event]）
 *  2. 本进程 logcat（[LogcatBridge]，含系统/三方库/Compose 输出）
 *  3. 崩溃与 ANR 现场快照（[QfLog.install] + [MainThreadWatchdog]）
 *
 * 线程模型：
 *  - 写入侧只做一次加锁的环形缓冲写入 + 入队，文件 I/O 全部在单线程写盘线程完成；
 *  - UI 只订阅 [version]（一个 Long 自增号），按需 [snapshot]，避免高频重组。
 */
object QfLog {

    const val TAG_ROOT = "QfLog"

    /** 内存环形缓冲上限。超过后丢弃最旧条目。 */
    private const val RING_CAPACITY = 8000

    /** 单个日志文件上限，超过即滚动。 */
    private const val MAX_FILE_BYTES = 2 * 1024 * 1024L

    /** 保留的日志文件个数。 */
    private const val MAX_KEEP_FILES = 5

    private const val DIR_NAME = "logs"

    private val clock = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
    }
    private val fileClock = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyyMMdd-HH", Locale.US)
    }

    private val ring = ArrayDeque<LogEntry>(RING_CAPACITY)
    private val lock = Any()
    private val idGen = AtomicLong(0)

    private val _version = MutableStateFlow(0L)

    /** 每次有新日志自增，UI 用 debounce 后读取 [snapshot]。 */
    val version: StateFlow<Long> = _version.asStateFlow()

    @Volatile
    var minLevel: LogLevel = LogLevel.V

    @Volatile
    var mirrorToLogcat: Boolean = true

    @Volatile
    private var appContext: Context? = null

    private val writeQueue = LinkedBlockingQueue<String>(4096)

    private val fileThread = Executors.newSingleThreadExecutor { r ->
        Thread(r, "qf-log-writer").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
    }

    /** 启动落盘线程与应用上下文绑定。重复调用安全。 */
    fun install(context: Context) {
        val app = context.applicationContext
        if (appContext === app) return
        appContext = app
        fileThread.execute {
            runCatching { logDir(app).mkdirs() }
            runCatching { File(app.filesDir, DIR_NAME).mkdirs() }
            drainLoop()
        }
    }

    // ---------------------------------------------------------------- 写入 API

    fun v(tag: String, message: String) = log(LogLevel.V, tag, message, null)
    fun d(tag: String, message: String) = log(LogLevel.D, tag, message, null)
    fun i(tag: String, message: String) = log(LogLevel.I, tag, message, null)
    fun w(tag: String, message: String, error: Throwable? = null) = log(LogLevel.W, tag, message, error)
    fun e(tag: String, message: String, error: Throwable? = null) = log(LogLevel.E, tag, message, error)

    /** 关键业务事件：统一 EVENT 源，便于在控制台按来源过滤。 */
    fun event(tag: String, action: String, detail: String = "") =
        log(LogLevel.I, tag, if (detail.isEmpty()) "event:$action" else "event:$action | $detail", null, "event")

    fun log(level: LogLevel, tag: String, message: String, error: Throwable?, source: String = "app") {
        if (level.weight < minLevel.weight) return
        val entry = LogEntry(
            id = idGen.incrementAndGet(),
            timeMillis = System.currentTimeMillis(),
            level = level,
            tag = tag,
            message = message,
            throwable = error,
            threadName = Thread.currentThread().name,
            source = source
        )
        synchronized(lock) {
            if (ring.size >= RING_CAPACITY) ring.pollFirst()
            ring.addLast(entry)
        }
        _version.value = entry.id

        if (mirrorToLogcat) {
            when (level) {
                LogLevel.V -> Log.v(tag, message, error)
                LogLevel.D -> Log.d(tag, message, error)
                LogLevel.I -> Log.i(tag, message, error)
                LogLevel.W -> Log.w(tag, message, error)
                else -> Log.e(tag, message, error)
            }
        }
        enqueue(entry.toFileLine())
    }

    /** 崩溃路径：同步写盘，进程即将结束时不能再排队。 */
    fun logFatalSync(threadName: String, error: Throwable) {
        val entry = LogEntry(
            id = idGen.incrementAndGet(),
            timeMillis = System.currentTimeMillis(),
            level = LogLevel.F,
            tag = "Crash",
            message = "uncaught on thread=$threadName",
            throwable = error,
            threadName = threadName,
            source = "crash"
        )
        synchronized(lock) {
            if (ring.size >= RING_CAPACITY) ring.pollFirst()
            ring.addLast(entry)
        }
        _version.value = entry.id
        runCatching { Log.e(TAG_ROOT, "FATAL $threadName", error) }
        runCatching { appendToFile(entry.toFileLine()) }
    }

    // ---------------------------------------------------------------- 读取 API

    fun snapshot(levels: Set<LogLevel>? = null, query: String = "", limit: Int = 4000): List<LogEntry> {
        val q = query.trim()
        synchronized(lock) {
            val out = ArrayList<LogEntry>(minOf(ring.size, limit))
            var it = ring.descendingIterator()
            while (it.hasNext()) {
                val e = it.next()
                if (levels != null && e.level !in levels) continue
                if (q.isNotEmpty() && !e.matches(q)) continue
                out.add(e)
                if (out.size >= limit) break
            }
            out.reverse()
            return out
        }
    }

    fun size(): Int = synchronized(lock) { ring.size }

    fun clearMemory() {
        synchronized(lock) { ring.clear() }
        _version.value = idGen.incrementAndGet()
    }

    /** 清空内存缓冲 + 落盘文件（崩溃文件保留）。 */
    fun clearAll(): Boolean = runCatching {
        clearMemory()
        val ctx = appContext ?: return false
        AppStorage.logDirs(ctx).forEach { dir ->
            dir.listFiles()
                ?.filter { it.name.startsWith("qf-") && it.extension == "log" }
                ?.forEach { it.delete() }
        }
        true
    }.getOrDefault(false)

    // ---------------------------------------------------------------- 落盘

    private fun enqueue(line: String) {
        if (appContext == null) return
        if (!writeQueue.offer(line)) {
            // 队列满：丢掉最旧的一行，保证不阻塞调用线程（含主线程/热路径）。
            writeQueue.poll()
            writeQueue.offer(line)
        }
    }

    private fun drainLoop() {
        while (true) {
            val first = runCatching { writeQueue.take() }.getOrNull() ?: continue
            val batch = StringBuilder(first)
            var count = 1
            while (count < 256) {
                val next = writeQueue.poll() ?: break
                batch.append(next)
                count++
            }
            runCatching { appendToFile(batch.toString()) }
        }
    }

    private fun appendToFile(text: String) {
        val ctx = appContext ?: return
        val dir = logDir(ctx).apply { mkdirs() }
        val name = "qf-${fileClock.get()!!.format(Date())}.log"
        val file = File(dir, name)
        if (file.exists() && file.length() > MAX_FILE_BYTES) {
            rotate(dir, file)
        }
        file.appendText(text)
    }

    private fun rotate(dir: File, current: File) {
        runCatching {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            current.renameTo(File(dir, "qf-rolled-$stamp.log"))
        }
        val logs = dir.listFiles { f -> f.name.startsWith("qf-") && f.extension == "log" }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        logs.drop(MAX_KEEP_FILES).forEach { runCatching { it.delete() } }
    }

    /** 优先公共 Download/清风工具箱/log，无权限时退回私有 filesDir/logs。 */
    fun logDir(context: Context): File = AppStorage.logDir(context)

    /** 公共 log 与历史私有 logs 合并读取，避免切换目录后旧日志丢失。 */
    fun listFiles(context: Context): List<File> = runCatching {
        AppStorage.logDirs(context).flatMap { dir ->
            dir.listFiles { f ->
                f.isFile && (f.extension == "log" || f.name.startsWith("crash-"))
            }?.toList().orEmpty()
        }.distinctBy { it.name }.sortedByDescending { it.lastModified() }
    }.getOrDefault(emptyList())

    fun formatTime(millis: Long): String = clock.get()!!.format(Date(millis))

    /** 环境摘要，导出与诊断页共用。 */
    fun environmentReport(context: Context): String = buildString {
        appendLine("===== 清风工具箱 运行环境 =====")
        appendLine("应用版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("包名: ${context.packageName}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("机型: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("设备代号: ${Build.DEVICE} / ${Build.PRODUCT}")
        appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("屏幕: ${context.resources.displayMetrics.widthPixels}x${context.resources.displayMetrics.heightPixels} @${context.resources.displayMetrics.density}")
        appendLine("进程: pid=${Process.myPid()} uid=${Process.myUid()}")
        appendLine("Java: ${System.getProperty("java.vm.version")}")
        val rt = Runtime.getRuntime()
        appendLine("内存: used=${(rt.totalMemory() - rt.freeMemory()) / 1024 / 1024}MB / max=${rt.maxMemory() / 1024 / 1024}MB")
        appendLine("日志缓冲: ${size()} 条, 水位=${minLevel.name}")
        appendLine("logcat 捕获: ${if (LogcatBridge.isRunning) "运行中(${LogcatBridge.lineCount()} 行)" else "未启动/不可用"}")
    }
}