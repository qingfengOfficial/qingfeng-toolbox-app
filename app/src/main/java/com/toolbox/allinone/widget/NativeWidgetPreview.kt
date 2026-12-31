package com.toolbox.allinone.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.toolbox.allinone.R
import com.toolbox.allinone.core.AppContainer
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-app preview host for the actual native RemoteViews layout. Unlike a separately drawn Compose
 * mock card, this inflates the same XML layout resources used by AppWidgetProvider instances.
 */
@Composable
fun NativeWidgetPreview(
    widgetType: String,
    widthDp: Int,
    heightDp: Int,
    style: String = "info",
    theme: String = "ios",
    accent: String = "auto",
    visibleFields: Set<String>? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // 静态预览 / 截图渲染环境无法绘制 AndroidView 里的 RemoteViews，用同尺寸官方预览图兜底；
    // 真机仍走下面真实的 RemoteViews 渲染。
    if (LocalInspectionMode.current) {
        val resName = "widget_preview_" + WidgetPreviewRenderer.typeIdFromProvider(widgetType)
        val previewRes = context.resources.getIdentifier(resName, "drawable", context.packageName)
            .takeIf { it != 0 } ?: R.drawable.widget_preview_overview
        Box(
            modifier = modifier.fillMaxWidth().height((heightDp + 12).dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(previewRes),
                contentDescription = null,
                modifier = Modifier.width(widthDp.dp).height(heightDp.dp),
                contentScale = ContentScale.Fit
            )
        }
        return
    }
    val nightMode = androidx.compose.ui.platform.LocalConfiguration.current.uiMode
    val previewViews by produceState<RemoteViews?>(
        initialValue = null,
        widgetType, widthDp, heightDp, style, theme, accent, visibleFields, nightMode
    ) {
        // Weather JSON and cached album art may require disk reads. Prepare the same RemoteViews
        // used on the home screen away from the UI thread, then inflate it on the main thread.
        value = withContext(Dispatchers.IO) {
            WidgetPreviewRenderer.create(
                context = context,
                widgetType = widgetType,
                widthDp = widthDp,
                heightDp = heightDp,
                style = style,
                theme = theme,
                accent = accent,
                visibleFields = visibleFields
            )
        }
    }
    Box(
        modifier = modifier.fillMaxWidth().height((heightDp + 12).dp),
        contentAlignment = Alignment.Center
    ) {
        previewViews?.let { remoteViews ->
            key(widgetType, widthDp, heightDp, style, theme, accent, visibleFields, nightMode, remoteViews) {
                AndroidView(
                    factory = { viewContext -> remoteViews.apply(viewContext, FrameLayout(viewContext)) },
                    modifier = Modifier.width(widthDp.dp).height(heightDp.dp)
                )
            }
        }
    }
}

/** Reusable size/type mapping + preview content; appearance and XML are shared with real widgets. */
object WidgetPreviewRenderer {
    fun typeIdFromProvider(providerName: String): String {
        val name = providerName.substringAfterLast('.').lowercase()
        return when {
            "overview" in name -> "overview"
            "weather" in name -> "weather"
            "temperature" in name -> "temperature"
            "music" in name -> "music"
            "filetransfer" in name || name == "transfer" -> "transfer"
            "document" in name -> "documents"
            "infrared" in name -> "infrared"
            "calculator" in name -> "calculator"
            "exercise" in name -> "exercise"
            "health" in name -> "health"
            "step" in name -> "steps"
            "battery" in name -> "battery"
            "convert" in name -> "convert"
            "memo" in name -> "memo"
            "clock" in name -> "clock"
            "tools" in name -> "tools"
            "glance" in name -> "glance_pilot"
            "file" in name -> "files"
            else -> "overview"
        }
    }

    fun effectiveDimensions(widgetType: String, sizeId: String): Pair<Int, Int> {
        val size = when (sizeId) {
            "medium" -> 220 to 130
            "large" -> 300 to 300
            else -> 110 to 110
        }
        val type = typeIdFromProvider(widgetType).let { normalized ->
            if (normalized == "overview" || normalized == "weather" || normalized == "music") normalized else widgetType.lowercase()
        }
        val minWidth = when {
            type == "overview" || type == "weather" || "overview" in type || "weather" in type -> 180
            else -> 110
        }
        val minHeight = when {
            type == "glance_pilot" || "glance" in type -> 100
            else -> 110
        }
        return maxOf(size.first, minWidth) to maxOf(size.second, minHeight)
    }

    fun create(
        context: Context,
        widgetType: String,
        widthDp: Int,
        heightDp: Int,
        style: String,
        theme: String,
        accent: String = "auto",
        visibleFields: Set<String>? = null,
    ): RemoteViews {
        val type = typeIdFromProvider(widgetType)
        val views = when (type) {
            "overview" -> RemoteViews(context.packageName, R.layout.widget_overview)
            "weather" -> RemoteViews(context.packageName, WidgetRenderEngine.weatherLayoutForDimensions(widthDp, heightDp))
            "temperature" -> RemoteViews(context.packageName, R.layout.widget_weather_small)
            "music" -> RemoteViews(context.packageName, WidgetRenderEngine.musicLayoutForDimensions(widthDp, heightDp))
            else -> RemoteViews(context.packageName, WidgetRenderEngine.unifiedLayoutForDimensions(widthDp, heightDp))
        }

        when (type) {
            "overview" -> renderOverview(context, views, style, theme, accent)
            "weather" -> renderWeather(context, views, style, theme, accent)
            "temperature" -> renderTemperature(context, views, style, theme, accent)
            "music" -> renderMusic(context, views, style, theme, accent, widthDp, heightDp)
            else -> renderUnified(context, views, type, style, theme, accent, widthDp, heightDp)
        }
        WidgetRenderEngine.applyDensity(
            views,
            style,
            isOverview = type == "overview",
            isWeather = type == "weather" || type == "temperature",
            isRing = type == "health" || type == "exercise" || type == "steps",
            isMusic = type == "music"
        )

        if (type == "health" || type == "exercise") {
            WidgetRenderEngine.hide(views, R.id.widget_progress_container)
            WidgetRenderEngine.hide(views, R.id.widget_dot_container)
        }
        WidgetRenderEngine.applySizeConstraints(
            context = context,
            views = views,
            widthDp = widthDp,
            heightDp = heightDp,
            isOverview = type == "overview",
            isWeather = type == "weather" || type == "temperature",
            isMusic = type == "music",
            isRing = type == "health" || type == "exercise" || type == "steps"
        )
        WidgetRenderEngine.applyVisibleFields(
            views,
            visibleFields ?: WidgetConfigStore.defaultVisibleFields(type),
            type,
        )
        return views
    }

    private fun renderOverview(context: Context, views: RemoteViews, style: String, theme: String, accent: String) {
        val weather = WidgetDataSource.loadWeather(context)
        val battery = WidgetDataSource.loadBattery(context)
        val hasWeather = weather.available
        val alarmTime = nextAlarmTime(context) ?: "暂无"
        WidgetRenderEngine.theme(views, theme, context, "home", accent = accent)
        views.setImageViewResource(R.id.overview_icon, R.drawable.ic_widget_overview)
        views.setTextViewText(R.id.overview_title, "清风总览")
        views.setTextViewText(R.id.overview_trailing, "今日概览")
        views.setTextViewText(R.id.overview_alarm_label, "下一闹钟")
        views.setTextViewText(R.id.overview_alarm_value, alarmTime)
        views.setTextViewText(R.id.overview_alarm_meta, if (alarmTime == "暂无") "轻触设置" else "下一次提醒")
        views.setTextViewText(R.id.overview_weather_label, weather.city.ifBlank { "天气" })
        views.setTextViewText(R.id.overview_weather_value, if (hasWeather) "${weather.temp}°" else "—")
        views.setTextViewText(R.id.overview_weather_meta, if (hasWeather) weather.condition else "待同步")
        views.setTextViewText(R.id.overview_memo, "备忘记录")
        views.setTextViewText(R.id.overview_battery, "电量 ${battery.level}%${if (battery.charging) " · 充电中" else ""}")
        views.setProgressBar(R.id.overview_battery_progress, 100, battery.level, false)
        views.setTextViewText(R.id.overview_footer, "打开清风工具箱 ›")
        views.setViewVisibility(R.id.overview_footer, if (style == "compact") android.view.View.GONE else android.view.View.VISIBLE)
        if (style == "quick") {
            listOf(R.id.overview_alarm_meta, R.id.overview_weather_meta, R.id.overview_memo, R.id.overview_battery, R.id.overview_battery_progress).forEach {
                views.setViewVisibility(it, android.view.View.GONE)
            }
        }
    }

    private fun renderWeather(context: Context, views: RemoteViews, style: String, theme: String, accent: String) {
        val weather = WidgetDataSource.loadWeather(context)
        val hasData = weather.available
        WidgetRenderEngine.theme(views, theme, context, "weather", accent = accent)
        WidgetRenderEngine.weatherSurface(views, context, theme)
        WidgetRenderEngine.header(views, weather.city.ifBlank { "天气" }, R.drawable.ic_widget_weather, WidgetDataSource.weatherStatus(weather))
        WidgetRenderEngine.primary(
            views,
            if (hasData) "${weather.temp}°" else "—",
            if (style == "compact") 30f else 38f,
            if (hasData) weather.condition else "打开天气完成首次同步"
        )
        WidgetRenderEngine.secondary(views, if (hasData) weather.condition else "县 / 区 / 乡镇天气")
        WidgetRenderEngine.meta(views, if (hasData) "${when (WidgetDataSource.weatherStatus(weather)) {
                "数据较旧" -> "缓存较旧 · "
                "时间异常" -> "设备时间异常 · "
                else -> ""
            }}更新于 ${formatWidgetTime(weather.lastRefreshAt)}" else "本地天气小组件 · 点击同步")
        WidgetRenderEngine.weatherScene(views, weather)
        WidgetRenderEngine.weatherStats(views, weather, showWind = hasData)
        WidgetRenderEngine.weatherForecast(views, weather)
        WidgetRenderEngine.footer(views, if (style == "quick") "打开天气 ›" else "查看天气详情 ›", visible = style != "compact")
    }

    private fun renderTemperature(context: Context, views: RemoteViews, style: String, theme: String, accent: String) {
        val weather = WidgetDataSource.loadWeather(context)
        val hasData = weather.available
        WidgetRenderEngine.theme(views, theme, context, "temperature", accent = accent)
        WidgetRenderEngine.weatherSurface(views, context, theme)
        WidgetRenderEngine.header(views, weather.city.ifBlank { "温度" }, R.drawable.ic_widget_temperature, if (hasData) "实时" else "待同步")
        WidgetRenderEngine.primary(views, if (hasData) "${weather.temp}°" else "—", 36f, if (hasData) "体感 ${weather.feelsLike}°" else "天气待同步")
        WidgetRenderEngine.secondary(views, weather.condition.ifBlank { "打开天气完成首次同步" })
        WidgetRenderEngine.meta(
            views,
            if (hasData) "湿度 ${weather.humidity}% · 风 ${String.format(java.util.Locale.getDefault(), "%.1f", weather.windSpeed)}级"
            else "本地天气小组件"
        )
        WidgetRenderEngine.weatherScene(views, weather)
        WidgetRenderEngine.weatherStats(views, weather, showWind = hasData)
        WidgetRenderEngine.weatherForecast(views, weather)
        WidgetRenderEngine.footer(views, "打开天气 ›", style != "compact")
    }

    private fun renderMusic(context: Context, views: RemoteViews, style: String, theme: String, accent: String, widthDp: Int, heightDp: Int) {
        val state = runCatching { AppContainer.from(context).media.state.value }.getOrNull()
        val title = state?.title.orEmpty().ifBlank { "未在播放" }
        val artist = state?.artist.orEmpty().ifBlank { "清风音乐" }
        val playing = state?.isPlaying == true
        WidgetRenderEngine.theme(views, theme, context, "music", accent = accent)
        WidgetRenderEngine.header(views, "音乐控制", R.drawable.ic_widget_music, if (playing) "播放中" else "已暂停")
        views.setTextViewText(R.id.widget_primary, title)
        val smallMusic = WidgetRenderEngine.musicLayoutForDimensions(widthDp, heightDp) == R.layout.widget_music_small
        val primaryDp = when {
            smallMusic -> if (style == "compact") 13f else 14f
            else -> if (style == "compact") 16f else 18f
        }
        views.setTextViewTextSize(R.id.widget_primary, android.util.TypedValue.COMPLEX_UNIT_DIP, primaryDp)
        views.setTextViewText(R.id.widget_secondary, artist)
        views.setImageViewResource(R.id.widget_music_cover, R.drawable.ic_widget_music)
        state?.let { playback ->
            com.toolbox.allinone.media.loadCoverCachedPublic(
                context,
                playback.uri,
                playback.coverUrl.takeIf { it.isNotBlank() }
            )?.let { bitmap -> views.setImageViewBitmap(R.id.widget_music_cover, bitmap) }
        }
        val duration = state?.durationMs ?: 0L
        val position = state?.positionMs ?: 0L
        val progress = if (duration > 0L) ((position.coerceIn(0L, duration) * 1000L) / duration).toInt() else 0
        views.setProgressBar(R.id.widget_music_progress, 1000, progress.coerceIn(0, 1000), false)
        views.setTextViewText(R.id.widget_music_time, if (duration > 0L) "${formatMediaTime(position)} / ${formatMediaTime(duration)}" else "桌面音乐控制")
        views.setTextViewText(R.id.widget_music_toggle, if (playing) "暂停" else "播放")
        views.setTextViewText(R.id.widget_footer, if (style == "quick") "立即打开播放器 ›" else "打开播放器 ›")
        views.setViewVisibility(R.id.widget_footer, if (style == "compact") android.view.View.GONE else android.view.View.VISIBLE)
        views.setTextViewText(R.id.widget_music_prev, "上一首")
        views.setTextViewText(R.id.widget_music_next, "下一首")
    }

    private fun renderUnified(context: Context, views: RemoteViews, type: String, style: String, theme: String, accent: String, widthDp: Int, heightDp: Int) {
        val route = routeFor(type)
        WidgetRenderEngine.theme(views, theme, context, route, accent = accent)
        WidgetBackdropRenderer.apply(
            views, context, theme,
            WidgetRenderEngine.accentForRoute(context, route, accent), widthDp, heightDp
        )
        when (type) {
            "steps" -> {
                val steps = WidgetDataSource.loadSteps(context)
                val ratio = (steps.current.toFloat() / steps.target.coerceAtLeast(1)).coerceIn(0f, 1f)
                WidgetRenderEngine.header(views, "今日步数", R.drawable.ic_widget_step, "${(ratio * 100).toInt().coerceIn(0, 100)}%")
                WidgetRenderEngine.primary(views, steps.current.toString(), if (style == "compact") 28f else 31f, "步")
                WidgetRenderEngine.secondary(views, "目标 ${steps.target} 步")
                WidgetRenderEngine.meta(views, if (ratio >= 1f) "今日目标已完成" else "继续保持")
                WidgetRenderEngine.ringProgress(views, ratio, context, WidgetDesign.GREEN)
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.hide(views, R.id.widget_dot_container)
                WidgetRenderEngine.footer(views, "打开健康 ›", style != "compact")
            }
            "health" -> {
                val steps = WidgetDataSource.loadSteps(context)
                val ratio = (steps.current.toFloat() / steps.target.coerceAtLeast(1)).coerceIn(0f, 1f)
                val granted = WidgetDataSource.isHealthPermissionGranted(context)
                WidgetRenderEngine.header(views, "健康", R.drawable.ic_widget_health, if (granted) "今日" else "需授权")
                WidgetRenderEngine.primary(views, steps.current.toString(), if (style == "compact") 27f else 31f, "步")
                WidgetRenderEngine.secondary(views, if (granted) "目标 ${steps.target} 步 · ${(ratio * 100).toInt()}%" else "开启活动识别后开始统计")
                WidgetRenderEngine.meta(views, if (ratio >= 1f) "今日目标已完成" else "计步 · 权限 · 趋势")
                WidgetRenderEngine.ringProgress(views, ratio, context, WidgetDesign.GREEN)
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.hide(views, R.id.widget_dot_container)
                WidgetRenderEngine.footer(views, "打开健康 ›", style != "compact")
            }
            "exercise" -> {
                val steps = WidgetDataSource.loadSteps(context)
                val ratio = (steps.current.toFloat() / steps.target.coerceAtLeast(1)).coerceIn(0f, 1f)
                WidgetRenderEngine.header(views, "运动", R.drawable.ic_widget_exercise, "今日")
                WidgetRenderEngine.ringProgress(views, ratio, context, WidgetDesign.GREEN)
                WidgetRenderEngine.primary(views, "${(ratio * 100).toInt()}%", 27f, "目标 ${steps.target}")
                WidgetRenderEngine.secondary(views, "已完成 ${steps.current} 步")
                WidgetRenderEngine.meta(views, if (ratio >= 1f) "今日目标已完成" else "继续保持活动")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.hide(views, R.id.widget_dot_container)
                WidgetRenderEngine.footer(views, "打开运动 ›", style != "compact")
            }
            "clock" -> {
                val alarm = nextAlarmTime(context)
                WidgetRenderEngine.header(views, "下一闹钟", R.drawable.ic_widget_alarm)
                WidgetRenderEngine.primary(views, alarm ?: "暂无", if (style == "compact") 26f else 30f)
                WidgetRenderEngine.secondary(views, if (alarm == null) "当前没有启用的闹钟" else "下一次提醒")
                WidgetRenderEngine.meta(views, "轻触设置")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "打开闹钟 ›", style != "compact")
            }
            "memo" -> {
                val count = runCatching {
                    context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
                        .getString("memo_items", null)?.let { org.json.JSONArray(it).length() } ?: 0
                }.getOrDefault(0)
                WidgetRenderEngine.header(views, "备忘录", R.drawable.ic_widget_memo, "$count 条")
                WidgetRenderEngine.primary(views, count.toString(), if (style == "compact") 28f else 32f)
                WidgetRenderEngine.secondary(views, if (count > 0) "待处理备忘" else "今天没有待处理事项")
                WidgetRenderEngine.meta(views, "本地记录")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "打开备忘录 ›", style != "compact")
            }
            "calculator" -> {
                val count = WidgetDataSource.loadRecentOperationCount(context, "tool_calc")
                WidgetRenderEngine.header(views, "计算器", R.drawable.ic_widget_calculator, "离线")
                WidgetRenderEngine.primary(views, if (count > 0) count.toString() else "—", if (style == "compact") 28f else 32f, "次记录")
                WidgetRenderEngine.secondary(views, if (count > 0) "最近 $count 次操作" else "还没有计算记录")
                WidgetRenderEngine.meta(views, "四则 · 科学 · 百分比 · 本地")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "打开计算器 ›", style != "compact")
            }
            "tools" -> {
                val recent = WidgetDataSource.loadRecentTools(context, 3)
                WidgetRenderEngine.header(views, "工具", R.drawable.ic_widget_tools, if (recent.isEmpty()) "待使用" else "最近")
                WidgetRenderEngine.primary(views, recent.firstOrNull()?.name ?: "工具中心", if (style == "compact") 17f else 21f)
                WidgetRenderEngine.secondary(views, if (recent.isEmpty()) "常用功能会显示在这里" else "最近：${recent.joinToString(" · ") { it.name }}")
                WidgetRenderEngine.meta(views, "本地工具 · 最近使用 ${recent.size} 项")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "打开工具中心 ›", style != "compact")
            }
            "files" -> {
                val recent = WidgetDataSource.loadRecentFiles(context, 4)
                WidgetRenderEngine.header(views, "文件工具", R.drawable.ic_widget_file, if (recent.isEmpty()) "待打开" else "最近")
                WidgetRenderEngine.primary(views, if (recent.isEmpty()) "—" else "${recent.size}", if (style == "compact") 28f else 31f, "最近文件")
                WidgetRenderEngine.secondary(views, recent.firstOrNull()?.name ?: "暂无最近文件")
                WidgetRenderEngine.meta(views, "浏览 · 预览 · 转换 · 清理 · 快传")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "打开文件工具 ›", style != "compact")
            }
            "documents" -> {
                val recent = WidgetDataSource.loadRecentFiles(context, 4)
                WidgetRenderEngine.header(views, "文档", R.drawable.ic_widget_document, if (recent.isEmpty()) "等待" else "最近")
                WidgetRenderEngine.primary(views, if (recent.isEmpty()) "—" else "${recent.size}", 29f, "个最近文件")
                WidgetRenderEngine.secondary(views, recent.firstOrNull()?.name ?: "暂无最近文档")
                WidgetRenderEngine.meta(views, if (recent.size > 1) "还有 ${recent.size - 1} 个可快速恢复" else "万能打开 · 阅读 · 预览")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.hide(views, R.id.widget_dot_container)
                WidgetRenderEngine.hideRing(views)
                WidgetRenderEngine.footer(views, "打开文件工具 ›", style != "compact")
            }
            "convert" -> {
                WidgetRenderEngine.header(views, "格式转换", R.drawable.ic_widget_convert, "待处理")
                WidgetRenderEngine.primary(views, "—", if (style == "compact") 25f else 30f, "目标")
                WidgetRenderEngine.secondary(views, "选择文件开始转换")
                WidgetRenderEngine.meta(views, "图片 · 文档 · 音视频")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "打开转换工具 ›", style != "compact")
            }
            "transfer" -> {
                val transfer = WidgetDataSource.loadTransfer(context)
                WidgetRenderEngine.header(views, "文件快传", R.drawable.ic_widget_transfer, if (transfer.count > 0) "${transfer.successCount}/${transfer.count}" else "局域网")
                WidgetRenderEngine.primary(views, if (transfer.count == 0) "—" else transfer.count.toString(), 30f, "次记录")
                WidgetRenderEngine.secondary(views, transfer.summary)
                WidgetRenderEngine.meta(views, if (transfer.count == 0) "同网传输 · 无需登录" else "成功 ${transfer.successCount}/${transfer.count} · 局域网")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "打开文件快传 ›", style != "compact")
            }
            "battery" -> {
                val battery = WidgetDataSource.loadBattery(context)
                val mode = when {
                    battery.level <= 20 -> WidgetRenderEngine.ProgressMode.RED
                    battery.charging -> WidgetRenderEngine.ProgressMode.GREEN
                    else -> WidgetRenderEngine.ProgressMode.BLUE
                }
                WidgetRenderEngine.header(views, "电池", R.drawable.ic_widget_battery, when {
                    battery.charging && battery.level >= 100 -> "已充满"
                    battery.charging -> "充电中"
                    battery.level <= 20 -> "电量低"
                    else -> "正常"
                })
                WidgetRenderEngine.primary(views, "${battery.level}%", if (style == "compact") 28f else 31f)
                WidgetRenderEngine.secondary(views, if (battery.charging) "设备正在充电" else "当前电池状态")
                WidgetRenderEngine.meta(views, "系统电量")
                WidgetRenderEngine.progress(views, battery.level / 100f, mode)
                WidgetRenderEngine.dotProgress(views, (battery.level / 10f).toFloat().let { kotlin.math.round(it).toInt().coerceIn(0, 10) }, 10, context)
                WidgetRenderEngine.footer(views, "查看设备信息 ›", style != "compact")
            }
            "infrared" -> {
                val supported = runCatching {
                    (context.getSystemService(Context.CONSUMER_IR_SERVICE) as? android.hardware.ConsumerIrManager)?.hasIrEmitter() == true
                }.getOrDefault(false)
                WidgetRenderEngine.header(views, "红外遥控", R.drawable.ic_widget_ir, if (supported) "可用" else "不支持")
                WidgetRenderEngine.primary(views, if (supported) "遥控器" else "—", if (style == "compact") 28f else 31f, "遥控器")
                WidgetRenderEngine.secondary(views, if (supported) "已保存遥控器" else "本机没有红外发射器")
                WidgetRenderEngine.meta(views, if (supported) "电视 · 空调 · 家电 · 宏" else "支持设备将自动显示此能力")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "打开红外遥控 ›", style != "compact")
            }
            "temperature" -> {
                val weather = WidgetDataSource.loadWeather(context)
                val hasData = weather.available
                WidgetRenderEngine.header(views, "温度", R.drawable.ic_widget_temperature, "当前天气")
                WidgetRenderEngine.primary(views, if (hasData) "${weather.temp}°" else "—", if (style == "compact") 29f else 33f)
                WidgetRenderEngine.secondary(views, if (hasData) "${weather.condition} · 体感 ${weather.feelsLike}°" else "打开天气完成首次同步")
                WidgetRenderEngine.meta(views, "温度快速卡")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "查看天气 ›", style != "compact")
            }
            else -> {
                WidgetRenderEngine.header(views, "清风工具箱", R.drawable.ic_widget_tools)
                WidgetRenderEngine.primary(views, "常用工具", 25f)
                WidgetRenderEngine.secondary(views, "快速打开高频功能")
                WidgetRenderEngine.meta(views, "清风工具箱")
                WidgetRenderEngine.hide(views, R.id.widget_progress_container)
                WidgetRenderEngine.footer(views, "打开工具中心 ›", style != "compact")
            }
        }
    }

    private fun routeFor(type: String): String = when (type) {
        "overview" -> "home"
        "weather", "temperature" -> "weather"
        "steps", "health", "exercise" -> "tool_health"
        "clock" -> "clock"
        "memo" -> "tool_memo"
        "calculator" -> "tool_calc"
        "tools" -> "tools"
        "files", "documents" -> "file_tools"
        "convert" -> "conversion"
        "transfer" -> "file_share"
        "battery" -> "battery"
        "infrared" -> "tool_infrared"
        "music" -> "music"
        else -> "home"
    }

    private fun nextAlarmTime(context: Context): String? = runCatching {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val info = alarmManager?.nextAlarmClock ?: return@runCatching null
        val cal = Calendar.getInstance().apply { timeInMillis = info.triggerTime }
        "%02d:%02d".format(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }.getOrNull()

    private fun formatMediaTime(milliseconds: Long): String {
        val totalSeconds = milliseconds.coerceAtLeast(0L) / 1000L
        return "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
    }

    private fun formatWidgetTime(timestamp: Long): String {
        if (timestamp <= 0L) return "未同步"
        val minutes = ((System.currentTimeMillis() - timestamp).coerceAtLeast(0L) / 60_000L).toInt()
        return when {
            minutes < 1 -> "刚刚"
            minutes < 60 -> "${minutes}分钟前"
            else -> "${minutes / 60}小时前"
        }
    }
}
