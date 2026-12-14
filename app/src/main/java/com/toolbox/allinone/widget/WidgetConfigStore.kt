package com.toolbox.allinone.widget

import android.content.Context

/** Per-instance widget configuration. Keys are always scoped by the platform AppWidget id. */
object WidgetConfigStore {
    private const val PREFS = "qf_widget_config"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val validStyles = setOf("info", "compact", "quick", "minimal", "dashboard")
    private val validThemes = setOf("ios", "glass", "frosted", "gradient", "aurora", "crystal")

    private val validAccents = setOf("auto", "blue", "green", "purple", "orange", "pink", "red", "teal", "graphite")

    private val weatherFields = listOf("status", "secondary", "stats", "forecast", "daylight", "footer")
    private val musicFields = listOf("status", "cover", "artist", "progress", "controls", "footer")
    private val standardFields = listOf("status", "secondary", "meta", "footer")

    fun normalizeStyle(style: String?): String = style?.takeIf { it in validStyles } ?: "info"
    fun normalizeAccent(accent: String?): String = accent?.takeIf { it in validAccents } ?: "auto"
    fun normalizeTheme(theme: String?): String = when (theme) {
        // 旧版 glass/white 实例统一升级为 iOS 纯色外观，避免已放置的组件仍停留在渐变玻璃。
        "white", "glass", null -> "ios"
        else -> theme?.takeIf { it in validThemes } ?: "ios"
    }

    fun save(context: Context, widgetId: Int, route: String, style: String) {
        prefs(context).edit()
            .putString(key("route", widgetId), route)
            .putString(key("style", widgetId), normalizeStyle(style))
            .apply()
    }

    /** Persist appearance in one editor commit so a widget never observes a mixed style/theme pair. */
    fun saveAppearance(context: Context, widgetId: Int, style: String, theme: String) {
        prefs(context).edit()
            .putString(key("style", widgetId), normalizeStyle(style))
            .putString(key("theme", widgetId), normalizeTheme(theme))
            .apply()
    }


    /** Save a complete per-instance configuration with one preference edit before refresh. */
    fun saveConfiguration(
        context: Context,
        widgetId: Int,
        route: String,
        style: String,
        theme: String,
        widgetType: String,
        fields: Set<String>,
        accent: String = "auto",
    ) {
        val supported = supportedVisibleFields(widgetType).toSet()
        val normalizedFields = fields.intersect(supported).sorted().joinToString(",")
        prefs(context).edit()
            .putString(key("route", widgetId), route)
            .putString(key("style", widgetId), normalizeStyle(style))
            .putString(key("theme", widgetId), normalizeTheme(theme))
            .putString(key("visible_fields", widgetId), normalizedFields)
            .putString(key("accent", widgetId), normalizeAccent(accent))
            .apply()
    }

    fun route(context: Context, widgetId: Int): String? =
        prefs(context).getString(key("route", widgetId), null)

    fun style(context: Context, widgetId: Int): String =
        normalizeStyle(prefs(context).getString(key("style", widgetId), "info"))

    /** 视觉主题：ios（iOS 纯色，默认）、frosted（毛玻璃）或 gradient（语义渐变）；与 style（布局密度）独立存储。 */
    fun saveTheme(context: Context, widgetId: Int, theme: String) {
        prefs(context).edit()
            .putString(key("theme", widgetId), normalizeTheme(theme))
            .apply()
    }

    /** Missing/unknown themes fall back to iOS; legacy glass/white upgrade to iOS. Independent of [style]. */
    fun theme(context: Context, widgetId: Int): String =
        normalizeTheme(prefs(context).getString(key("theme", widgetId), "ios"))

    /** 强调色：auto 跟随功能路由，其余覆盖为固定 iOS 系统色，按实例保存。 */
    fun accent(context: Context, widgetId: Int): String =
        normalizeAccent(prefs(context).getString(key("accent", widgetId), "auto"))

    /** Fields are stored per AppWidgetId so two widgets of the same type can show different data. */
    fun supportedVisibleFields(widgetType: String): List<String> = when (widgetType.lowercase()) {
        "weather", "temperature" -> weatherFields
        "music" -> musicFields
        "overview" -> emptyList()
        else -> standardFields
    }

    fun defaultVisibleFields(widgetType: String): Set<String> = supportedVisibleFields(widgetType).toSet()

    fun visibleFields(context: Context, widgetId: Int, widgetType: String): Set<String> {
        val supported = supportedVisibleFields(widgetType).toSet()
        val raw = prefs(context).getString(key("visible_fields", widgetId), null) ?: return supported
        return raw.split(',').filter { it in supported }.toSet()
    }

    fun saveVisibleFields(context: Context, widgetId: Int, widgetType: String, fields: Set<String>) {
        val supported = supportedVisibleFields(widgetType).toSet()
        val normalized = fields.intersect(supported).sorted().joinToString(",")
        prefs(context).edit().putString(key("visible_fields", widgetId), normalized).apply()
    }

    fun remove(context: Context, widgetId: Int) {
        prefs(context).edit()
            .remove(key("route", widgetId))
            .remove(key("style", widgetId))
            .remove(key("theme", widgetId))
            .remove(key("visible_fields", widgetId))
            .apply()
    }

    fun removeAll(context: Context, widgetIds: IntArray) {
        if (widgetIds.isEmpty()) return
        val editor = prefs(context).edit()
        widgetIds.forEach { id ->
            editor.remove(key("route", id))
            editor.remove(key("style", id))
            editor.remove(key("theme", id))
            editor.remove(key("visible_fields", id))
        }
        editor.apply()
    }

    private fun key(prefix: String, widgetId: Int): String = "${prefix}_$widgetId"
}
