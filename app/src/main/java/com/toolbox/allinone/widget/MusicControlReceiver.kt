package com.toolbox.allinone.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 音乐小组件控制广播接收器（exported=false，仅本应用可达）。
 *
 * 与 [MusicWidgetReceiver] 分离的原因：
 * widget 更新广播要求 receiver `exported=true`（系统发送 APPWIDGET_UPDATE），
 * 但控制播放的广播绝不能开放给任意第三方应用，否则设备上任何 App 都能静默切歌/暂停。
 * 这里用显式 Intent + 非导出组件承接控制动作。
 *
 * 常量由本类持有（[MusicWidgetReceiver] 转引），避免两个类互相引用初始化。
 */
class MusicControlReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PREV = "com.toolbox.allinone.widget.MUSIC_PREV"
        const val ACTION_TOGGLE = "com.toolbox.allinone.widget.MUSIC_TOGGLE"
        const val ACTION_NEXT = "com.toolbox.allinone.widget.MUSIC_NEXT"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_PREV && action != ACTION_TOGGLE && action != ACTION_NEXT) return

        // 【修复】ExoPlayer 的公开方法必须在创建它的线程（主线程）调用，
        // 原先这里在 Dispatchers.IO 直接调 skipToPrevious()/toggle()/skipToNext()，
        // 会抛 IllegalStateException 并被 runCatching 静默吞掉 ——
        // 表现为“小组件上一曲/下一曲偶尔没反应”且无任何日志，极难排查。
        // 现改为：播放控制切回主线程；小组件刷新（磁盘/广播 I/O）仍留后台。
        val pending = goAsync()
        Handler(Looper.getMainLooper()).post {
            when (action) {
                ACTION_PREV -> runCatching { AppContainer.from(context).media.skipToPrevious() }
                    .onFailure { com.toolbox.allinone.media.MusicLog.e("widget", "上一曲失败: ${it.javaClass.simpleName}: ${it.message}") }
                ACTION_TOGGLE -> runCatching { AppContainer.from(context).media.toggle() }
                    .onFailure { com.toolbox.allinone.media.MusicLog.e("widget", "播放/暂停失败: ${it.javaClass.simpleName}: ${it.message}") }
                ACTION_NEXT -> runCatching { AppContainer.from(context).media.skipToNext() }
                    .onFailure { com.toolbox.allinone.media.MusicLog.e("widget", "下一曲失败: ${it.javaClass.simpleName}: ${it.message}") }
            }
            // 控制后刷新所有音乐小组件（同步播放/暂停状态）：磁盘/广播 I/O，放后台线程
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runCatching { MusicWidgetReceiver().refreshAfterControl(context) }
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
