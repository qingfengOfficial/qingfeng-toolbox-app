package com.toolbox.allinone.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.toolbox.allinone.R
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.media.loadCoverCachedPublic

/**
 * 音乐控制小组件：显示当前播放曲目 + 上一首 / 播放暂停 / 下一首。
 * 【安全】按钮点击显式广播发给非导出的 [MusicControlReceiver]；本 receiver 只处理
 * 系统 APPWIDGET_UPDATE。此前 MUSIC_* 控制 action 挂在本（导出）receiver 上，
 * 任意第三方应用均可注入广播控制播放，已移除。
 */
class MusicWidgetReceiver : QfAppWidgetProvider() {

    companion object {
        const val ACTION_PREV = MusicControlReceiver.ACTION_PREV
        const val ACTION_TOGGLE = MusicControlReceiver.ACTION_TOGGLE
        const val ACTION_NEXT = MusicControlReceiver.ACTION_NEXT

        /** 广播控制播放（widget 点击入口，目标为非导出 receiver）。 */
        fun dispatch(context: Context, action: String) {
            val intent = Intent(context, MusicControlReceiver::class.java).apply { this.action = action }
            context.sendBroadcast(intent)
        }
    }

    override suspend fun render(context: Context, appWidgetId: Int): RemoteViews {
        val theme = WidgetConfigStore.theme(context, appWidgetId)
        val style = WidgetConfigStore.style(context, appWidgetId)
        val state = AppContainer.from(context).media.state.value
        val title = state.title.ifBlank { "未在播放" }
        val artist = state.artist.ifBlank { "清风音乐" }
        val isPlaying = state.isPlaying

        val (widthDp, heightDp) = WidgetRenderEngine.widgetBounds(context, appWidgetId)
        val musicLayout = WidgetRenderEngine.musicLayoutForDimensions(widthDp, heightDp)
        val views = RemoteViews(context.packageName, musicLayout)
        WidgetRenderEngine.theme(views, theme, context, "music", appWidgetId)
        WidgetRenderEngine.header(views, "音乐控制", R.drawable.ic_widget_music, if (isPlaying) "播放中" else "已暂停")
        // 标题（小尺寸用 14dp，大尺寸用 18dp；固定 dp 避免系统大字体把卡片撑爆）
        views.setTextViewText(R.id.widget_primary, title)
        val primaryDp = if (musicLayout == R.layout.widget_music_small) {
            if (style == "compact") 13f else 14f
        } else {
            if (style == "compact") 16f else 18f
        }
        views.setTextViewTextSize(R.id.widget_primary, android.util.TypedValue.COMPLEX_UNIT_DIP, primaryDp)
        views.setTextViewText(R.id.widget_secondary, artist)
        views.setImageViewResource(R.id.widget_music_cover, R.drawable.ic_widget_music)
        state.let { playback ->
            loadCoverCachedPublic(context, playback.uri, playback.coverUrl.takeIf { it.isNotBlank() })?.let { cover ->
                views.setImageViewBitmap(R.id.widget_music_cover, cover)
            }
            val duration = playback.durationMs.coerceAtLeast(0L)
            val position = playback.positionMs.coerceIn(0L, duration.takeIf { it > 0L } ?: Long.MAX_VALUE)
            val progress = if (duration > 0L) ((position * 1000L) / duration).toInt().coerceIn(0, 1000) else 0
            views.setProgressBar(R.id.widget_music_progress, 1000, progress, false)
            views.setTextViewText(
                R.id.widget_music_time,
                if (duration > 0L) "${formatMusicWidgetTime(position)} / ${formatMusicWidgetTime(duration)}" else "等待播放进度"
            )
        }
        views.setTextViewText(R.id.widget_music_toggle, if (isPlaying) "暂停" else "播放")
        views.setTextViewText(R.id.widget_footer, if (style == "quick") "立即打开播放器 ›" else "打开播放器 ›")
        views.setViewVisibility(R.id.widget_footer, if (style == "compact") android.view.View.GONE else android.view.View.VISIBLE)

        // 按钮点击 → 显式广播给非导出的 MusicControlReceiver（外部应用无法注入）
        views.setOnClickPendingIntent(R.id.widget_music_prev, controlPendingIntent(context, appWidgetId, ACTION_PREV))
        views.setOnClickPendingIntent(R.id.widget_music_toggle, controlPendingIntent(context, appWidgetId, ACTION_TOGGLE))
        views.setOnClickPendingIntent(R.id.widget_music_next, controlPendingIntent(context, appWidgetId, ACTION_NEXT))
        // Cover/title and footer open the player; transport controls retain their own actions.
        val openPlayer = openPlayerPendingIntent(context, appWidgetId)
        views.setOnClickPendingIntent(R.id.widget_root, openPlayer)
        views.setOnClickPendingIntent(R.id.widget_music_cover, openPlayer)
        views.setOnClickPendingIntent(R.id.widget_primary, openPlayer)
        views.setOnClickPendingIntent(R.id.widget_footer, openPlayer)
        return views
    }

    private fun controlPendingIntent(context: Context, appWidgetId: Int, action: String): PendingIntent {
        val intent = Intent(context, MusicControlReceiver::class.java).apply {
            this.action = action
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context, appWidgetId * 10 + action.hashCode() % 100, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openPlayerPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        // 通过白名单路由直接打开播放器库，而不是只回到首页。
        val intent = Intent(context, com.toolbox.allinone.MainActivity::class.java).apply {
            action = "com.toolbox.allinone.widget.OPEN_MUSIC"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("com.toolbox.allinone.widget.ROUTE", com.toolbox.allinone.ui.QfRoutes.MUSIC_LIBRARY)
        }
        return PendingIntent.getActivity(
            context, appWidgetId * 10 + 99, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 由 [MusicControlReceiver] 在控制播放后调用，刷新所有音乐小组件状态。 */
    internal suspend fun refreshAfterControl(context: Context) {
        runCatching {
            val ids = AppWidgetManager.getInstance(context)
                .getAppWidgetIds(android.content.ComponentName(context, MusicWidgetReceiver::class.java))
            ids.forEach { id ->
                runCatching {
                    val views = render(context, id)
                    WidgetRenderEngine.applyInstanceRules(context, views, id)
                    AppWidgetManager.getInstance(context).updateAppWidget(id, views)
                }
            }
        }
    }
}

private fun formatMusicWidgetTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}
