package com.toolbox.allinone

import android.app.Application
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.core.log.LogGuard
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.widget.WidgetRefreshWorker
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class ToolboxApp : Application() {
    companion object {
        @Volatile
        lateinit var instance: ToolboxApp
    }

    val container: AppContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { AppContainer(this) }
    override fun onCreate() {
        super.onCreate()
        instance = this
        PDFBoxResourceLoader.init(this)
        StatusNotifier.ensureChannel(this)
        // 统一日志中枢：崩溃快照 + 主线程看门狗 + 生命周期 + 本进程 logcat
        LogGuard.install(this)
        WidgetRefreshWorker.schedule(this)
        com.toolbox.allinone.weather.WeatherRefreshWorker.schedule(this)
        // 注入全局 context 供 MusicApiClient / LX 音源使用
        com.toolbox.allinone.media.MusicApiClient.appContext = applicationContext
        com.toolbox.allinone.media.MusicThemeState.init(this)
        com.toolbox.allinone.media.MusicLog.init(applicationContext)
        com.toolbox.allinone.media.MusicLyricsCache.init(applicationContext)
        com.toolbox.allinone.media.LxRuntime.warmup(applicationContext)
        // 独立 YunX 功能模块：网盘/媒体解析、账号、下载与预览运行时。
        com.yunx.app.YunXRuntime.install(this)
    }
}
