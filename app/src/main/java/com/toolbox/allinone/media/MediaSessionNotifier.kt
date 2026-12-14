package com.toolbox.allinone.media

import android.content.Context
import android.content.Intent
import androidx.media3.common.Player

/**
 * 通知栏媒体控制。
 *
 * 【整改】原先这里是「轻量版」：只用 NotificationCompat 发一条普通 notify()，没有前台服务也没有 MediaSession，
 * 结果是播放时进程仍是普通后台优先级，锁屏/切后台随时被杀，蓝牙线控、系统媒体中心、Android Auto 全都不可用。
 *
 * 现在通知的构建/发布/前台保活统一交给 [MusicPlaybackService]（同一通知 id / 同一渠道，不会出现两条通知），
 * 本类只保留一个薄门面，维持既有调用点签名不变，避免改动扩散。
 */
class MediaSessionNotifier(private val context: Context) {

    private val appContext = context.applicationContext

    init {
        MusicPlaybackService.ensureChannel(appContext)
    }

    /** 发布/刷新通知栏控制。`player` 保留形参以维持既有调用签名。 */
    fun update(player: Player, title: String, artist: String, isPlaying: Boolean) {
        MusicPlaybackService.postNotification(appContext, title, artist, isPlaying)
        // Playback positions publish frequently; WidgetRefresh applies a 30s throttle.
        com.toolbox.allinone.widget.WidgetRefresh.musicIfDue(appContext)
    }

    fun cancel() {
        MusicPlaybackService.cancelNotification(appContext)
    }
}

/** 接收通知栏按钮广播 → 操作 Media3 Player（经 AppContainer 取实例） */
class MediaControlReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.getStringExtra("action") ?: return
        val media = com.toolbox.allinone.core.AppContainer.from(context).media
        when (action) {
            "play" -> media.play()
            "pause" -> media.pause()
            "prev" -> media.skipToPrevious()
            "next" -> media.skipToNext()
        }
    }
}
