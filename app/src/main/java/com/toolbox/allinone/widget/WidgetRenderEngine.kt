package com.toolbox.allinone.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.toolbox.allinone.MainActivity
import com.toolbox.allinone.R

/**
 * RemoteViews 的统一视觉与交互渲染层。
 *
 * 设计语言是“HTML/CSS inspired”：明确的 header / hero / meta / action 区块，
 * 但实际渲染仍使用原生 RemoteViews，避免 WebView 在桌面小组件中的性能、生命周期和
 * 厂商 Launcher 兼容性问题。
 */
object WidgetRenderEngine {
    private const val ACTION_OPEN = "com.toolbox.allinone.widget.OPEN"
    private const val ROUTE_EXTRA = "com.toolbox.allinone.widget.ROUTE"
    private val UNIFIED_ROUTES = setOf(
        "battery", "clock", "conversion", "exercise", "file_share", "file_tools",
        "tool_calc", "tool_converter", "tool_device", "tool_health", "tool_infrared",
        "tool_memo", "tools", "step"
    )

    /**
     * Launcher 上报的尺寸。部分桌面在 resize / 首次添加时会短暂给出 0 或只给 MAX；
     * 这里统一兜底，避免把 0 当作“超大尺寸”去选 4×2 布局。
     */
    fun widgetBounds(context: Context, appWidgetId: Int): Pair<Int, Int> {
        val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val widthDp = if (minW > 0) minW else maxW
        val heightDp = if (minH > 0) minH else maxH
        return widthDp.coerceAtLeast(0) to heightDp.coerceAtLeast(0)
    }

    fun weather(context: Context, appWidgetId: Int): RemoteViews {
        val (widthDp, heightDp) = widgetBounds(context, appWidgetId)
        val providerName = runCatching {
            AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider?.className
        }.getOrNull().orEmpty()
        // 温度卡只占 2×2，始终走小天气布局，避免 120dp 天气插画压到文字上。
        val layout = if (providerName.contains("Temperature")) {
            R.layout.widget_weather_small
        } else {
            weatherLayoutForDimensions(widthDp, heightDp)
        }
        return RemoteViews(context.packageName, layout).also {
            val intent = mainPendingIntent(context, appWidgetId, "weather")
            it.setOnClickPendingIntent(R.id.widget_root, intent)
            it.setOnClickPendingIntent(R.id.widget_footer, intent)
        }
    }

    fun unified(context: Context, appWidgetId: Int, route: String? = null): RemoteViews {
        val (widthDp, heightDp) = widgetBounds(context, appWidgetId)
        val layout = unifiedLayoutForDimensions(widthDp, heightDp)
        return RemoteViews(context.packageName, layout).also {
            val intent = mainPendingIntent(context, appWidgetId, route)
            it.setOnClickPendingIntent(R.id.widget_root, intent)
            it.setOnClickPendingIntent(R.id.widget_footer, intent)
            // Keep the widget responsive to dark mode without copying Compose theme internals into RemoteViews.
            if (route == "home" || route == "tools") {
                it.setTextViewText(R.id.widget_footer, "打开清风工具箱")
            }
        }
    }

    /** Keep desktop rendering and in-app previews on the exact same size-to-layout mapping. */
    fun weatherLayoutForDimensions(widthDp: Int, heightDp: Int): Int =
        if (widthDp <= 0 || heightDp <= 0 || widthDp < 300 || heightDp < 150) {
            R.layout.widget_weather_small
        } else {
            R.layout.widget_weather
        }

    /** Music cards need a denser two-row variant at small launcher sizes. */
    fun musicLayoutForDimensions(widthDp: Int, heightDp: Int): Int =
        if (widthDp <= 0 || heightDp <= 0 || widthDp < 240 || heightDp < 185) {
            R.layout.widget_music_small
        } else {
            R.layout.widget_music
        }

    /** Same sizing thresholds are used by real AppWidget instances and the preview renderer. */
    fun unifiedLayoutForDimensions(widthDp: Int, heightDp: Int): Int = when {
        widthDp <= 179 || heightDp <= 99 -> R.layout.widget_unified_small
        // iOS large 家族：4×4 左右的高卡片给主数值和环形进度更多呼吸空间。
        widthDp >= 220 && heightDp >= 220 -> R.layout.widget_unified_large
        widthDp >= 220 && heightDp >= 120 -> R.layout.widget_unified_wide
        else -> R.layout.widget_unified_compact
    }

    fun overview(context: Context, appWidgetId: Int): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_overview).also {
            it.setOnClickPendingIntent(R.id.widget_root, mainPendingIntent(context, appWidgetId, "home"))
            val palette = WidgetComponents.colors(context)
            listOf(R.id.overview_title, R.id.overview_alarm_value, R.id.overview_weather_value).forEach { id -> it.setTextColor(id, palette.primary) }
            listOf(R.id.overview_alarm_label, R.id.overview_weather_label, R.id.overview_weather_meta, R.id.overview_memo, R.id.overview_battery).forEach { id -> it.setTextColor(id, palette.secondary) }
            listOf(R.id.overview_trailing, R.id.overview_alarm_meta, R.id.overview_footer).forEach { id -> it.setTextColor(id, palette.accent) }
            it.setInt(R.id.overview_icon, "setBackgroundResource", if (WidgetComponents.colors(context).surface == WidgetDesign.SURFACE_DARK) R.drawable.widget_icon_surface_dark else R.drawable.widget_icon_surface)
            it.setInt(R.id.widget_root, "setBackgroundResource", if (WidgetComponents.colors(context).surface == WidgetDesign.SURFACE_DARK) R.drawable.widget_bg_qf_surface_dark else R.drawable.widget_bg_qf_surface)
        }

    fun applyAccent(views: RemoteViews, color: Int) {
        views.setInt(R.id.widget_accent_strip, "setBackgroundColor", color)
        views.setTextColor(R.id.widget_header_trailing, color)
        views.setTextColor(R.id.widget_footer, color)
    }

    fun accentForRoute(context: Context, route: String, accentOverride: String? = null): Int {
        val dark = WidgetComponents.colors(context).surface == WidgetDesign.SURFACE_DARK
        val override = accentOverride?.takeIf { it.isNotBlank() && it != "auto" }
        if (override != null) return accentPalette(override, dark)
        return when (route) {
            "weather" -> if (dark) 0xFF0A84FF.toInt() else 0xFF007AFF.toInt()
            "tool_health" -> if (dark) 0xFF30D158.toInt() else 0xFF34C759.toInt()
            "clock" -> if (dark) 0xFFBF5AF2.toInt() else 0xFFAF52DE.toInt()
            "tool_memo" -> if (dark) 0xFFFF9F0A.toInt() else 0xFFFF9500.toInt()
            "tool_calc" -> if (dark) 0xFF8E8E93.toInt() else 0xFF8E8E93.toInt()
            "tools" -> if (dark) 0xFF5E5CE6.toInt() else 0xFF5856D6.toInt()
            "file_tools" -> if (dark) 0xFFFF9F0A.toInt() else 0xFFFF9500.toInt()
            "tool_infrared" -> if (dark) 0xFF40C8E0.toInt() else 0xFF30B0C7.toInt()
            "conversion", "tool_converter" -> if (dark) 0xFFBF5AF2.toInt() else 0xFFAF52DE.toInt()
            "battery" -> if (dark) 0xFFFF9F0A.toInt() else 0xFFFF9500.toInt()
            "home" -> if (dark) 0xFF0A84FF.toInt() else 0xFF007AFF.toInt()
            "exercise" -> if (dark) 0xFFFF453A.toInt() else 0xFFFF3B30.toInt()
            "temperature" -> if (dark) 0xFFFF9F0A.toInt() else 0xFFFF9500.toInt()
            "file_share" -> if (dark) 0xFF40C8E0.toInt() else 0xFF30B0C7.toInt()
            "music" -> if (dark) 0xFFFF375F.toInt() else 0xFFFF2D55.toInt()
            else -> WidgetComponents.colors(context).accent
        }
    }

    private fun accentPalette(id: String, dark: Boolean): Int = when (id) {
        "blue" -> if (dark) 0xFF0A84FF.toInt() else 0xFF007AFF.toInt()
        "green" -> if (dark) 0xFF30D158.toInt() else 0xFF34C759.toInt()
        "purple" -> if (dark) 0xFFBF5AF2.toInt() else 0xFFAF52DE.toInt()
        "orange" -> if (dark) 0xFFFF9F0A.toInt() else 0xFFFF9500.toInt()
        "pink" -> if (dark) 0xFFFF375F.toInt() else 0xFFFF2D55.toInt()
        "red" -> if (dark) 0xFFFF453A.toInt() else 0xFFFF3B30.toInt()
        "teal" -> if (dark) 0xFF40C8E0.toInt() else 0xFF30B0C7.toInt()
        "graphite" -> if (dark) 0xFFAEAEB2.toInt() else 0xFF8E8E93.toInt()
        else -> if (dark) WidgetDesign.ACCENT_DARK else WidgetDesign.ACCENT_LIGHT
    }

    fun theme(
        views: RemoteViews,
        theme: String,
        context: Context,
        route: String? = null,
        appWidgetId: Int? = null,
        accent: String? = null,
    ) {
        val accentOverride = accent ?: appWidgetId?.let { WidgetConfigStore.accent(context, it) }
        if (route == "home") {
            val palette = WidgetComponents.colors(context)
            val dark = palette.surface == WidgetDesign.SURFACE_DARK
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                when (theme) {
                    "frosted" -> R.drawable.widget_bg_frosted
                    "aurora" -> if (dark) R.drawable.widget_bg_aurora_dark else R.drawable.widget_bg_aurora
                    "crystal" -> if (dark) R.drawable.widget_bg_crystal_dark else R.drawable.widget_bg_crystal
                    "gradient" -> if (dark) R.drawable.widget_bg_qf_surface_dark else R.drawable.widget_bg_gradient_unified
                    else -> if (dark) R.drawable.widget_bg_ios_dark else R.drawable.widget_bg_ios_light
                }
            )
            listOf(R.id.overview_title, R.id.overview_alarm_value, R.id.overview_weather_value).forEach {
                views.setTextColor(it, palette.primary)
            }
            listOf(R.id.overview_alarm_label, R.id.overview_weather_label, R.id.overview_weather_meta, R.id.overview_memo, R.id.overview_battery).forEach {
                views.setTextColor(it, palette.secondary)
            }
            val accent = accentForRoute(context, route, accentOverride)
            listOf(R.id.overview_trailing, R.id.overview_alarm_meta, R.id.overview_footer).forEach {
                views.setTextColor(it, accent)
            }
            views.setInt(
                R.id.overview_icon,
                "setBackgroundResource",
                if (dark) R.drawable.widget_icon_surface_dark else R.drawable.widget_icon_surface
            )
            views.setInt(R.id.overview_icon, "setBackgroundColor", Color.TRANSPARENT)
            views.setTextViewTextSize(R.id.overview_title, TypedValue.COMPLEX_UNIT_DIP, 13f)
            views.setTextViewTextSize(R.id.overview_trailing, TypedValue.COMPLEX_UNIT_DIP, 10f)
            views.setTextViewTextSize(R.id.overview_alarm_label, TypedValue.COMPLEX_UNIT_DIP, 10f)
            views.setTextViewTextSize(R.id.overview_weather_label, TypedValue.COMPLEX_UNIT_DIP, 10f)
            views.setTextViewTextSize(R.id.overview_alarm_meta, TypedValue.COMPLEX_UNIT_DIP, 10f)
            views.setTextViewTextSize(R.id.overview_weather_meta, TypedValue.COMPLEX_UNIT_DIP, 10f)
            views.setTextViewTextSize(R.id.overview_memo, TypedValue.COMPLEX_UNIT_DIP, 10f)
            views.setTextViewTextSize(R.id.overview_battery, TypedValue.COMPLEX_UNIT_DIP, 10f)
            views.setTextViewTextSize(R.id.overview_footer, TypedValue.COMPLEX_UNIT_DIP, 11f)
            return
        }
        BaseWidget.apply(context, views, theme)
        val accent = route?.let { accentForRoute(context, it, accentOverride) }
            ?: accentPalette("auto", WidgetComponents.colors(context).surface == WidgetDesign.SURFACE_DARK)
        if (appWidgetId != null && route != null && route in UNIFIED_ROUTES) {
            val (widthDp, heightDp) = widgetBounds(context, appWidgetId)
            WidgetBackdropRenderer.apply(views, context, theme, accent, widthDp, heightDp)
        }
        route?.let { applyAccent(views, accent) }
    }

    fun weatherSurface(views: RemoteViews, context: Context, theme: String = "ios") {
        val dark = WidgetComponents.colors(context).surface == WidgetDesign.SURFACE_DARK
        val background = when (theme) {
            "frosted" -> R.drawable.widget_bg_frosted
            "aurora" -> if (dark) R.drawable.widget_bg_aurora_dark else R.drawable.widget_bg_aurora
            "crystal" -> if (dark) R.drawable.widget_bg_crystal_dark else R.drawable.widget_bg_crystal
            "gradient" -> if (dark) R.drawable.widget_bg_weather_dark else R.drawable.widget_bg_gradient_unified
            else -> if (dark) R.drawable.widget_bg_ios_dark else R.drawable.widget_bg_ios_light
        }
        views.setInt(R.id.widget_root, "setBackgroundResource", background)
    }

    fun header(views: RemoteViews, title: String, icon: Int, trailing: String? = null) {
        views.setImageViewResource(R.id.widget_icon, icon)
        views.setTextViewText(R.id.widget_title, title)
        views.setTextViewText(R.id.widget_header_trailing, trailing.orEmpty())
        views.setViewVisibility(R.id.widget_header_trailing, if (trailing.isNullOrBlank()) View.GONE else View.VISIBLE)
    }

    fun primary(views: RemoteViews, value: String, valueSp: Float = 30f, side: String? = null) {
        views.setTextViewText(R.id.widget_primary, value)
        views.setTextViewTextSize(R.id.widget_primary, TypedValue.COMPLEX_UNIT_DIP, valueSp)
        views.setTextViewText(R.id.widget_primary_side, side.orEmpty())
        views.setViewVisibility(R.id.widget_primary_side, if (side.isNullOrBlank()) View.GONE else View.VISIBLE)
    }

    fun secondary(views: RemoteViews, text: String?, accent: Boolean = false, context: Context? = null) {
        views.setTextViewText(R.id.widget_secondary, text.orEmpty())
        if (accent) {
            views.setTextColor(R.id.widget_secondary, context?.let { WidgetComponents.colors(it).accent } ?: Color.rgb(77, 127, 242))
        }
        views.setViewVisibility(R.id.widget_secondary, if (text.isNullOrBlank()) View.GONE else View.VISIBLE)
    }

    fun meta(views: RemoteViews, text: String?) {
        views.setTextViewText(R.id.widget_meta, text.orEmpty())
        views.setViewVisibility(R.id.widget_meta, if (text.isNullOrBlank()) View.GONE else View.VISIBLE)
    }

    fun progress(views: RemoteViews, ratio: Float, mode: ProgressMode = ProgressMode.BLUE) {
        val progress = (ratio.coerceIn(0f, 1f) * 100).toInt()
        views.setViewVisibility(R.id.widget_progress_blue, if (mode == ProgressMode.BLUE) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_progress_green, if (mode == ProgressMode.GREEN) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_progress_red, if (mode == ProgressMode.RED) View.VISIBLE else View.GONE)
        views.setProgressBar(R.id.widget_progress_blue, 100, progress, false)
        views.setProgressBar(R.id.widget_progress_green, 100, progress, false)
        views.setProgressBar(R.id.widget_progress_red, 100, progress, false)
    }

    fun dotProgress(views: RemoteViews, current: Int, max: Int, context: Context) {
        DotProgressBar.render(context, views, current, max)
    }

    fun ringProgress(views: RemoteViews, progress: Float, context: Context, activeColor: Int = WidgetDesign.ACCENT_LIGHT) {
        CircularProgressBar.render(context, views, progress, activeColor)
    }

    fun hideRing(views: RemoteViews) = WidgetComponents.hideRing(views)

    fun footer(views: RemoteViews, text: String?, visible: Boolean = true) {
        views.setTextViewText(R.id.widget_footer, text.orEmpty())
        views.setViewVisibility(R.id.widget_footer, if (visible && !text.isNullOrBlank()) View.VISIBLE else View.GONE)
    }

    fun weatherScene(views: RemoteViews, weather: WidgetWeather) {
        if (!weather.available) {
            views.setViewVisibility(R.id.widget_weather_scene, View.GONE)
            return
        }
        views.setViewVisibility(R.id.widget_weather_scene, View.VISIBLE)
        val condition = weather.condition.trim()
        val key = weather.icon.lowercase()
        val night = condition.contains("夜") || condition.contains("月") || condition.contains("晴夜") || key.contains("night")
        val rain = key.contains("rain") || condition.contains("雨")
        val snow = key.contains("snow") || condition.contains("雪")
        val storm = key.contains("storm") || condition.contains("雷")
        val cloudy = key.contains("cloud") || condition.contains("阴") || condition.contains("多云") || condition.contains("雾")

        views.setViewVisibility(R.id.widget_weather_sun, if (!night && !cloudy && !rain && !snow && !storm) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_weather_moon, if (night) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_weather_cloud_back, if (night || cloudy || rain || snow || storm) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_weather_cloud_front, if (night || cloudy || rain || snow || storm) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_weather_precip, if (rain && !storm) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_weather_storm, if (storm) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.widget_weather_snow, if (snow && !storm) View.VISIBLE else View.GONE)

        val phase = ((System.currentTimeMillis() / 60_000L) % 8L).toFloat()
        val backDrift = -3f + phase * 1.5f
        val frontDrift = 4f - phase * 1.0f
        views.setFloat(R.id.widget_weather_cloud_back, "setTranslationX", backDrift)
        views.setFloat(R.id.widget_weather_cloud_front, "setTranslationX", frontDrift)
        views.setFloat(R.id.widget_weather_cloud_back, "setAlpha", if (night) 0.56f else 0.70f)
        views.setFloat(R.id.widget_weather_cloud_front, "setAlpha", if (night) 0.84f else 0.96f)
    }

    fun weatherStats(views: RemoteViews, weather: WidgetWeather, showWind: Boolean = true) {
        if (!weather.available) {
            views.setViewVisibility(R.id.widget_weather_stats, View.GONE)
            return
        }
        views.setTextViewText(R.id.widget_weather_stat_feels, "体感 ${weather.feelsLike}°")
        views.setTextViewText(R.id.widget_weather_stat_humidity, "湿度 ${weather.humidity}%")
        val windText = if (showWind) "风 ${String.format(java.util.Locale.getDefault(), "%.1f", weather.windSpeed)}级" else "本地缓存"
        views.setTextViewText(R.id.widget_weather_stat_wind, windText)
        views.setViewVisibility(R.id.widget_weather_stats, View.VISIBLE)
    }


    /** Hourly forecast + daylight window for the full weather layout; compact hosts hide it. */
    fun weatherForecast(views: RemoteViews, weather: WidgetWeather) {
        val forecastIds = listOf(
            R.id.widget_weather_hour_1,
            R.id.widget_weather_hour_2,
            R.id.widget_weather_hour_3,
            R.id.widget_weather_hour_4
        )
        val available = weather.hourly.take(4)
        forecastIds.forEachIndexed { index, id ->
            val item = available.getOrNull(index)
            if (item == null) {
                views.setViewVisibility(id, View.GONE)
            } else {
                views.setTextViewText(id, "${item.hour}时\n${item.temp}°\n雨${item.precipitationChance}%")
                views.setViewVisibility(id, View.VISIBLE)
            }
        }
        views.setViewVisibility(R.id.widget_weather_forecast, if (available.isEmpty()) View.GONE else View.VISIBLE)
        val daylight = listOfNotNull(
            weather.sunrise.takeIf { it.isNotBlank() }?.let { "日出 $it" },
            weather.sunset.takeIf { it.isNotBlank() }?.let { "日落 $it" }
        ).joinToString("    ·    ")
        views.setTextViewText(R.id.widget_weather_sun_times, daylight)
        views.setViewVisibility(R.id.widget_weather_sun_times, if (daylight.isBlank()) View.GONE else View.VISIBLE)
    }

    /** Apply instance density after feature-specific content has been written. */
    fun applyDensity(
        views: RemoteViews,
        style: String,
        isOverview: Boolean = false,
        isWeather: Boolean = false,
        isRing: Boolean = false,
        isMusic: Boolean = false
    ) {
        val normalized = WidgetConfigStore.normalizeStyle(style)
        if (isOverview) {
            when (normalized) {
                "compact" -> {
                    hide(views, R.id.overview_alarm_meta)
                    hide(views, R.id.overview_weather_meta)
                }
                "quick" -> {
                    hide(views, R.id.overview_alarm_meta)
                    hide(views, R.id.overview_weather_meta)
                    hide(views, R.id.overview_memo)
                }
                "minimal" -> {
                    listOf(
                        R.id.overview_trailing, R.id.overview_alarm_label, R.id.overview_alarm_meta,
                        R.id.overview_weather_label, R.id.overview_weather_meta, R.id.overview_memo,
                        R.id.overview_battery, R.id.overview_battery_progress, R.id.overview_footer
                    ).forEach { hide(views, it) }
                }
                "dashboard" -> {
                    listOf(
                        R.id.overview_trailing, R.id.overview_alarm_label, R.id.overview_alarm_meta,
                        R.id.overview_weather_label, R.id.overview_weather_meta, R.id.overview_memo,
                        R.id.overview_battery, R.id.overview_battery_progress, R.id.overview_footer
                    ).forEach { show(views, it) }
                    views.setTextViewTextSize(R.id.overview_weather_value, TypedValue.COMPLEX_UNIT_DIP, 32f)
                }
            }
            return
        }
        when (normalized) {
            "compact" -> hide(views, R.id.widget_meta)
            "quick" -> {
                hide(views, R.id.widget_meta)
                // Quick-entry mode prioritizes the tap target and live controls over supporting copy.
                hide(views, R.id.widget_secondary)
                if (isWeather) {
                    hide(views, R.id.widget_weather_forecast)
                    hide(views, R.id.widget_weather_sun_times)
                }
            }
            "minimal" -> {
                hide(views, R.id.widget_header_trailing)
                hide(views, R.id.widget_meta)
                hide(views, R.id.widget_footer)
                if (isWeather) {
                    hide(views, R.id.widget_weather_stats)
                    hide(views, R.id.widget_weather_forecast)
                    hide(views, R.id.widget_weather_sun_times)
                }
            }
            "dashboard" -> {
                // Data-rich mode restores optional details after a previous compact/minimal render.
                show(views, R.id.widget_meta)
                show(views, R.id.widget_footer)
                if (isWeather) {
                    show(views, R.id.widget_weather_stats)
                } else if (isMusic) {
                    show(views, R.id.widget_music_progress)
                    show(views, R.id.widget_music_time)
                } else if (!isRing) {
                    show(views, R.id.widget_progress_container)
                }
                views.setTextViewTextSize(R.id.widget_primary, TypedValue.COMPLEX_UNIT_DIP, when {
                    isMusic -> 18f
                    isWeather -> 34f
                    isRing -> 29f
                    else -> 32f
                })
            }
            else -> Unit // info: balanced title, value, supporting text and action.
        }
    }

    /**
     * 按桌面实际授予的尺寸裁剪内容并收紧留白 / 字号。
     * RemoteViews 不会像 Compose 那样自动重排，2×2 卡片若保留 4×2 的页脚、进度条和 30dp 主数值，
     * 就会被桌面格子裁掉或互相挤压；这里统一在渲染末尾做保守降级。
     */
    fun applySizeConstraints(
        context: Context,
        views: RemoteViews,
        widthDp: Int,
        heightDp: Int,
        isOverview: Boolean = false,
        isWeather: Boolean = false,
        isMusic: Boolean = false,
        isRing: Boolean = false,
    ) {
        val selectedLayout = when {
            isOverview -> R.layout.widget_overview
            isWeather -> weatherLayoutForDimensions(widthDp, heightDp)
            isMusic -> musicLayoutForDimensions(widthDp, heightDp)
            else -> unifiedLayoutForDimensions(widthDp, heightDp)
        }
        // 0 表示 Launcher 还没上报有效尺寸：按对应布局的保守默认值处理，而不是当成无限大。
        val w = if (widthDp > 0) widthDp else when (selectedLayout) {
            R.layout.widget_weather_small, R.layout.widget_music_small, R.layout.widget_unified_small -> 160
            R.layout.widget_overview -> 320
            else -> 200
        }
        val h = if (heightDp > 0) heightDp else when (selectedLayout) {
            R.layout.widget_weather_small, R.layout.widget_music_small, R.layout.widget_unified_small -> 140
            R.layout.widget_overview -> 150
            else -> 150
        }
        fun setRootPadding(dp: Int) {
            val px = (dp * context.resources.displayMetrics.density + 0.5f).toInt()
            views.setViewPadding(R.id.widget_root, px, px, px, px)
        }
        fun capText(id: Int, maxDp: Float) {
            views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, maxDp)
        }

        if (isOverview) {
            setRootPadding(when {
                h <= 134 || w <= 259 -> 10
                h <= 164 -> 12
                else -> 14
            })
            if (h <= 174 || w <= 219) hide(views, R.id.overview_footer)
            if (w <= 259) {
                hide(views, R.id.overview_memo)
                hide(views, R.id.overview_battery)
                hide(views, R.id.overview_battery_progress)
            }
            if (w <= 199) hide(views, R.id.overview_trailing)
            if (h <= 149) hide(views, R.id.overview_battery_progress)
            if (h <= 134) {
                hide(views, R.id.overview_memo)
                hide(views, R.id.overview_battery)
                capText(R.id.overview_alarm_value, 23f)
                capText(R.id.overview_weather_value, 21f)
            } else if (h <= 159) {
                capText(R.id.overview_alarm_value, 25f)
                capText(R.id.overview_weather_value, 22f)
            }
            return
        }

        if (isWeather) {
            val smallWeather = selectedLayout == R.layout.widget_weather_small
            // 小天气卡 / 温度卡的空间不足以容纳插画，插画会压住标题、温度和天气文案。
            if (smallWeather || w <= 299) {
                hide(views, R.id.widget_weather_scene)
                hide(views, R.id.widget_header_trailing)
                hide(views, R.id.widget_weather_forecast)
                hide(views, R.id.widget_weather_sun_times)
            }
            setRootPadding(when {
                h <= 124 -> 10
                smallWeather || h <= 174 -> 12
                else -> 14
            })
            if (smallWeather) {
                if (h <= 179) hide(views, R.id.widget_footer)
                if (h <= 139) hide(views, R.id.widget_weather_stats)
                if (h <= 124) hide(views, R.id.widget_meta)
                if (h <= 119) hide(views, R.id.widget_secondary)
            } else {
                // 4×2 大天气卡：按高度分层显示，任何一层都不超过 240dp 上限。
                hide(views, R.id.widget_footer)
                if (h <= 174) hide(views, R.id.widget_weather_stats)
                if (h <= 214) hide(views, R.id.widget_weather_forecast)
                if (h <= 234) hide(views, R.id.widget_weather_sun_times)
                if (h <= 154) hide(views, R.id.widget_meta)
            }
            return
        }

        if (isMusic) {
            val smallMusic = selectedLayout == R.layout.widget_music_small
            if (w <= 159 || h <= 124) hide(views, R.id.widget_header_trailing)
            if (smallMusic) {
                setRootPadding(when {
                    h <= 114 -> 8
                    h <= 129 -> 10
                    h <= 164 -> 11
                    else -> 12
                })
                if (h <= 179) hide(views, R.id.widget_footer)
                if (h <= 149) {
                    hide(views, R.id.widget_music_time)
                    hide(views, R.id.widget_music_progress)
                } else if (h <= 164) {
                    hide(views, R.id.widget_music_time)
                }
                if (h <= 134) hide(views, R.id.widget_secondary)
                capText(R.id.widget_primary, 14f)
                if (w <= 159) {
                    // 窄 2 格只保留上一首 / 播放暂停 / 下一首符号，播放状态仍由中间按钮显示。
                    views.setTextViewText(R.id.widget_music_prev, "‹")
                    views.setTextViewText(R.id.widget_music_next, "›")
                    views.setTextViewTextSize(R.id.widget_music_prev, TypedValue.COMPLEX_UNIT_DIP, 16f)
                    views.setTextViewTextSize(R.id.widget_music_next, TypedValue.COMPLEX_UNIT_DIP, 16f)
                    views.setTextViewTextSize(R.id.widget_music_toggle, TypedValue.COMPLEX_UNIT_DIP, 12f)
                    listOf(R.id.widget_music_prev, R.id.widget_music_toggle, R.id.widget_music_next).forEach {
                        views.setViewPadding(it, 0, 2, 0, 2)
                    }
                }
            } else {
                setRootPadding(if (h <= 204) 12 else 14)
                if (h <= 209) hide(views, R.id.widget_footer)
                if (h <= 199) hide(views, R.id.widget_music_time)
                if (h <= 189) hide(views, R.id.widget_music_progress)
            }
            return
        }

        // Unified / tool widgets.
        if (isRing) {
            hide(views, R.id.widget_progress_container)
            hide(views, R.id.widget_dot_container)
            if (h <= 199) {
                hide(views, R.id.widget_footer)
                hide(views, R.id.widget_meta)
                hide(views, R.id.widget_secondary)
            }
            if (h <= 149) hide(views, R.id.widget_ring)
        }
        when (selectedLayout) {
            R.layout.widget_unified_small -> {
                setRootPadding(if (h <= 164) 10 else 12)
                if (w <= 159 || h <= 124) hide(views, R.id.widget_header_trailing)
                if (h <= 164) hide(views, R.id.widget_footer)
                if (h <= 149) hide(views, R.id.widget_meta)
                if (h <= 124) hide(views, R.id.widget_progress_container)
                if (h <= 124 || w <= 139) hide(views, R.id.widget_dot_container)
                if (h <= 104) hide(views, R.id.widget_secondary)
                if (h <= 124) capText(R.id.widget_primary, 22f)
                else if (h <= 149) capText(R.id.widget_primary, 26f)
            }
            R.layout.widget_unified_compact -> {
                setRootPadding(when {
                    h <= 139 -> 10
                    h <= 169 -> 11
                    else -> 12
                })
                if (h <= 199) hide(views, R.id.widget_footer)
                if (h <= 184) hide(views, R.id.widget_meta)
                if (h <= 169) hide(views, R.id.widget_progress_container)
                if (h <= 179) hide(views, R.id.widget_dot_container)
                if (h <= 149) hide(views, R.id.widget_secondary)
                if (h <= 139) hide(views, R.id.widget_header_trailing)
                if (h <= 159) capText(R.id.widget_primary, 24f)
                else if (h <= 189) capText(R.id.widget_primary, 26f)
            }
            R.layout.widget_unified_wide -> {
                setRootPadding(when {
                    h <= 144 -> 10
                    h <= 169 -> 12
                    else -> 14
                })
                if (h <= 199) hide(views, R.id.widget_footer)
                if (h <= 174) hide(views, R.id.widget_progress_container)
                if (h <= 164) hide(views, R.id.widget_meta)
                if (h <= 179) hide(views, R.id.widget_dot_container)
                if (h <= 149) hide(views, R.id.widget_secondary)
                if (h <= 139) hide(views, R.id.widget_primary_side)
                if (h <= 159) capText(R.id.widget_primary, 30f)
                else if (h <= 179) capText(R.id.widget_primary, 34f)
            }
            R.layout.widget_unified_large -> {
                if (h <= 224) hide(views, R.id.widget_footer)
                if (h <= 204) hide(views, R.id.widget_meta)
                if (h <= 244) capText(R.id.widget_primary, 38f)
            }
        }
    }

    /** Apply user-selected information fields after size/density rules; this same method is used by previews. */
    fun applyVisibleFields(views: RemoteViews, visibleFields: Set<String>, widgetType: String) {
        fun hideWhenNotSelected(field: String, vararg viewIds: Int) {
            if (field !in visibleFields) viewIds.forEach { hide(views, it) }
        }
        when (widgetType) {
            "weather", "temperature" -> {
                hideWhenNotSelected("status", R.id.widget_header_trailing)
                hideWhenNotSelected("secondary", R.id.widget_secondary)
                hideWhenNotSelected("stats", R.id.widget_weather_stats)
                hideWhenNotSelected("forecast", R.id.widget_weather_forecast)
                hideWhenNotSelected("daylight", R.id.widget_weather_sun_times)
                hideWhenNotSelected("footer", R.id.widget_footer)
            }
            "music" -> {
                hideWhenNotSelected("status", R.id.widget_header_trailing)
                hideWhenNotSelected("artist", R.id.widget_secondary)
                hideWhenNotSelected("cover", R.id.widget_music_cover)
                hideWhenNotSelected("progress", R.id.widget_music_progress, R.id.widget_music_time)
                hideWhenNotSelected("controls", R.id.widget_music_prev, R.id.widget_music_toggle, R.id.widget_music_next)
                hideWhenNotSelected("footer", R.id.widget_footer)
            }
            "overview" -> Unit // Overview has a dedicated information layout and keeps its curated hierarchy.
            else -> {
                hideWhenNotSelected("status", R.id.widget_header_trailing)
                hideWhenNotSelected("secondary", R.id.widget_secondary)
                hideWhenNotSelected("meta", R.id.widget_meta)
                hideWhenNotSelected("footer", R.id.widget_footer)
            }
        }
    }

    /** Apply stored density and current AppWidget dimensions identically on every update path. */
    fun applyInstanceRules(
        context: Context,
        views: RemoteViews,
        appWidgetId: Int,
        isOverview: Boolean = false,
        isWeather: Boolean = false,
        isMusic: Boolean = false,
    ) {
        val manager = AppWidgetManager.getInstance(context)
        val providerName = manager.getAppWidgetInfo(appWidgetId)?.provider?.className.orEmpty()
        val ring = appWidgetManagerIsRing(context, appWidgetId)
        val music = isMusic || providerName == MusicWidgetReceiver::class.java.name
        applyDensity(
            views,
            WidgetConfigStore.style(context, appWidgetId),
            isOverview = isOverview,
            isWeather = isWeather,
            isRing = ring,
            isMusic = music
        )
        // The route picker is per AppWidget instance. Preserve dedicated music controls while
        // making the widget body/footer honor the saved destination on every refresh.
        WidgetConfigStore.route(context, appWidgetId)?.takeIf { it.isNotBlank() }?.let { route ->
            val openIntent = mainPendingIntent(context, appWidgetId, route)
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)
            views.setOnClickPendingIntent(if (isOverview) R.id.overview_footer else R.id.widget_footer, openIntent)
        }
        val (widthDp, heightDp) = widgetBounds(context, appWidgetId)
        applySizeConstraints(
            context = context,
            views = views,
            widthDp = widthDp,
            heightDp = heightDp,
            isOverview = isOverview,
            isWeather = isWeather,
            isMusic = music,
            isRing = ring
        )
        val widgetType = WidgetPreviewRenderer.typeIdFromProvider(providerName)
        applyVisibleFields(views, WidgetConfigStore.visibleFields(context, appWidgetId, widgetType), widgetType)
    }

    private fun appWidgetManagerIsRing(context: Context, appWidgetId: Int): Boolean {
        val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider?.className
        return provider == ExerciseWidgetReceiver::class.java.name ||
            provider == HealthWidgetReceiver::class.java.name ||
            provider == StepWidgetReceiver::class.java.name
    }

    fun hide(views: RemoteViews, id: Int) = views.setViewVisibility(id, View.GONE)
    fun show(views: RemoteViews, id: Int) = views.setViewVisibility(id, View.VISIBLE)

    private fun mainPendingIntent(context: Context, requestCode: Int, route: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (!route.isNullOrBlank()) putExtra(ROUTE_EXTRA, route)
        }
        val stableRequestCode = 10000 + (requestCode * 31 + (route?.hashCode() ?: 0)).and(0x3fffffff)
        return PendingIntent.getActivity(
            context,
            stableRequestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    enum class ProgressMode { BLUE, GREEN, RED }
}
