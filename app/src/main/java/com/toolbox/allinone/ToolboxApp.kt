package com.toolbox.allinone

import android.app.Application
import android.os.SystemClock
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.core.log.CrashExport
import com.toolbox.allinone.core.log.LogGuard
import com.toolbox.allinone.core.log.QfLog
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.widget.WidgetRefreshWorker
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ToolboxApp : Application() {
    companion object {
        @Volatile
        lateinit var instance: ToolboxApp
    }

    val container: AppContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { AppContainer(this) }
    override fun onCreate() {
        super.onCreate()
        instance = this

        // R123 启动闪退诊断：① 崩溃兜底最早装，后面任何一步炸了都能留下栈；
        // ② 每个初始化步骤单独 try/catch，一步失败不再连坐整机启动；
        // ③ 结果同时写进「Download/清风工具箱/log/启动报告-*.txt」，设备上可直接取。
        val steps = StringBuilder()
        var index = 0
        fun step(name: String, block: () -> Unit) {
            index++
            val begin = SystemClock.elapsedRealtime()
            try {
                block()
                steps.appendLine("[$index] OK   $name  ${SystemClock.elapsedRealtime() - begin}ms")
            } catch (t: Throwable) {
                steps.appendLine("[$index] FAIL $name  ${t.javaClass.name}: ${t.message}")
                steps.appendLine(t.stackTraceToString())
                QfLog.e("ToolboxApp", "初始化失败 $name", t)
            }
        }

        // 统一日志中枢：崩溃快照 + 主线程看门狗 + 生命周期 + 本进程 logcat
        step("LogGuard.install") { LogGuard.install(this) }
        step("PDFBoxResourceLoader.init") { PDFBoxResourceLoader.init(this) }
        step("CollageConstants.init") { com.t8rin.collages.config.CollageConstants.init(this) }
        step("StatusNotifier.ensureChannel") { StatusNotifier.ensureChannel(this) }
        step("WidgetRefreshWorker.schedule") { WidgetRefreshWorker.schedule(this) }
        step("WeatherRefreshWorker.schedule") {
            com.toolbox.allinone.weather.WeatherRefreshWorker.schedule(this)
        }
        // 注入全局 context 供 MusicApiClient / LX 音源使用
        step("MusicApiClient.appContext") {
            com.toolbox.allinone.media.MusicApiClient.appContext = applicationContext
        }
        step("MusicThemeState.init") { com.toolbox.allinone.media.MusicThemeState.init(this) }
        step("MusicLog.init") { com.toolbox.allinone.media.MusicLog.init(applicationContext) }
        step("ReaderLog.init") { com.toolbox.allinone.reader.ReaderLog.init(applicationContext) }
        step("MusicLyricsCache.init") {
            com.toolbox.allinone.media.MusicLyricsCache.init(applicationContext)
        }
        step("LxRuntime.warmup") { com.toolbox.allinone.media.LxRuntime.warmup(applicationContext) }
        // R157：云端影视源运行时只初始化 context；Python 解释器等首次搜索时再启动，避免拖慢冷启动。
        step("VideoCloudSources.init") {
            com.toolbox.allinone.media.VideoCloudSources.init(applicationContext)
        }
        // 独立 YunX 功能模块：网盘/媒体解析、账号、下载与预览运行时。
        step("YunXRuntime.install") { com.yunx.app.YunXRuntime.install(this) }

        writeStartupReport(steps.toString())
    }

    /** 启动报告落到公共下载目录，应用打不开时也能从文件管理器取出。 */
    private fun writeStartupReport(steps: String) {
        runCatching {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val failed = steps.contains("FAIL")
            val body = buildString {
                appendLine("========== 启动报告 $stamp ==========")
                appendLine("应用 ${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})  结果=${if (failed) "有初始化失败" else "全部初始化成功"}")
                appendLine()
                appendLine(steps)
                appendLine("---------- 环境 ----------")
                appendLine(QfLog.environmentReport(this@ToolboxApp))
                appendLine("---------- 最近 200 条应用日志 ----------")
                QfLog.snapshot(limit = 200).forEach { appendLine(it.toFileLine().trimEnd()) }
            }
            CrashExport.toDownloads(this, "启动报告-$stamp.txt", body)
            // R124：初始化有失败项时登记为待查看报告，下次进界面弹窗可复制 / 另存。
            if (failed) {
                com.toolbox.allinone.core.log.CrashReportStore.save(this, "初始化失败", body)
            }
        }
    }
}
