/*
 * YunX (云析) - A network drive share-link parser and high-speed downloader for Android.
 * Copyright (C) 2026 CYQawa
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.yunx.app

import android.app.Application
import android.content.Context
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.util.Log
import com.yunx.app.data.prefs.SettingsRepository
import com.yunx.app.util.AppStrings

/**
 * Startup hooks required by the embedded YunX feature.
 *
 * The host app owns the Application and crash reporter. YunX anti-tamper/package-identity probes
 * are intentionally not run in an embedded distribution; they assumed `com.yunx.app` was the
 * applicationId and would terminate the host process. All YunX data remains in its own DB/prefs.
 */
object YunXRuntime {
    @Volatile private var installed = false

    @Synchronized
    fun install(app: Application) {
        if (installed) return
        installed = true
        AppStrings.install(app)
        com.yunx.app.data.network.XunleiDeviceFingerprint.init(app)
        com.yunx.app.data.network.Pan123DeviceId.install(app)
        com.yunx.app.data.network.video.HeadlessWebView.install(app)

        runCatching {
            val prefs = app.getSharedPreferences("yunx_settings", Context.MODE_PRIVATE)
            if (prefs.getBoolean("proxy_enabled", false)) {
                val host = prefs.getString("proxy_host", "")?.takeIf { it.isNotBlank() }
                val port = prefs.getInt("proxy_port", 7890)
                if (host != null && port in 1..65535) {
                    com.yunx.app.data.network.HttpClients.setProxy(host, port)
                }
            }
        }.onFailure { Log.w("YunX", "恢复代理配置失败：${it.message}") }

        Thread {
            runCatching { com.yunx.app.data.download.DownloadSaver.purgeOwnPendingFiles(app) }
                .onFailure { Log.w("YunX", "清理下载残留失败：${it.message}") }
        }.start()

        com.yunx.app.util.DiagnosticLog.install(app)
        com.yunx.app.data.download.DownloadDebugLog.install(app)
        runCatching { com.yunx.app.util.LinkOpener.syncAll(app) }
            .onFailure { Log.w("YunX", "同步外部链接入口失败：${it.message}") }
        autoStartGopeedIfSelected(app)

        app.registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
                    com.yunx.app.data.network.HttpClients.evictIdleConnections()
                    Log.w("YunX", "onTrimMemory level=$level：已释放空闲连接")
                }
            }
            override fun onConfigurationChanged(newConfig: Configuration) = Unit
            override fun onLowMemory() {
                com.yunx.app.data.network.HttpClients.evictIdleConnections()
            }
        })
    }

    private fun autoStartGopeedIfSelected(ctx: Context) {
        runCatching {
            val engine = com.yunx.app.data.gopeed.GopeedEngine
            val settingsRepo = SettingsRepository(ctx)
            engine.syncInstalledState(ctx)
            if (settingsRepo.downloadEngine != SettingsRepository.ENGINE_GOPEED) return
            if (!engine.isInstalled(ctx)) {
                settingsRepo.downloadEngine = SettingsRepository.ENGINE_BUILTIN
                return
            }
            Thread {
                runCatching { engine.start(ctx, engine.resolveDownloadDir(ctx)) }
                    .onFailure { Log.e("YunX", "启动时自动加载 Gopeed 引擎失败：${it.message}", it) }
            }.start()
        }.onFailure { Log.w("YunX", "初始化 Gopeed 引擎失败：${it.message}") }
    }
}
