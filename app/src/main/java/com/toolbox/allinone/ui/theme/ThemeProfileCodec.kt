package com.toolbox.allinone.ui.theme

import android.content.Context
import org.json.JSONObject

object ThemeProfileCodec {
    private const val FORMAT = "qf-theme"
    private const val VERSION = 1
    private val allowedStringKeys = setOf(
        ThemeKeys.MODE, ThemeKeys.COLOR_SOURCE, ThemeKeys.ACCENT, ThemeKeys.CUSTOM_HEX,
        ThemeKeys.STYLE, ThemeKeys.NAV_STYLE, ThemeKeys.SHAPE, ThemeKeys.BACKGROUND_STYLE,
        ThemeKeys.BACKGROUND_URI
    )
    private val allowedBooleanKeys = setOf(ThemeKeys.DYNAMIC_COLOR, ThemeKeys.AMOLED, ThemeKeys.HIGH_CONTRAST)
    private val allowedFloatKeys = setOf(
        ThemeKeys.GLASS_STRENGTH, ThemeKeys.MOTION_SCALE, ThemeKeys.BACKGROUND_ALPHA, ThemeKeys.FONT_SCALE
    )

    fun export(context: Context): String {
        val prefs = themePrefs(context)
        return JSONObject().apply {
            put("format", FORMAT)
            put("version", VERSION)
            put("name", "清风主题")
            val values = JSONObject()
            allowedStringKeys.forEach { key -> prefs.getString(key, null)?.let { values.put(key, it) } }
            allowedBooleanKeys.forEach { key -> values.put(key, prefs.getBoolean(key, false)) }
            allowedFloatKeys.forEach { key -> values.put(key, prefs.getFloat(key, 1f).toDouble()) }
            put("values", values)
        }.toString(2)
    }

    fun import(context: Context, raw: String) {
        require(raw.length <= 64 * 1024) { "主题文件过大" }
        val root = JSONObject(raw)
        require(root.optString("format") == FORMAT) { "不是清风 .qftheme 主题文件" }
        require(root.optInt("version", -1) in 1..VERSION) { "不支持的主题版本" }
        val values = root.optJSONObject("values") ?: error("主题配置缺失")
        val editor = themePrefs(context).edit()
        allowedStringKeys.forEach { key ->
            if (values.has(key)) {
                val value = values.optString(key, "")
                require(value.length <= 4096) { "主题字段过长：$key" }
                when (key) {
                    ThemeKeys.CUSTOM_HEX -> require(parseHexColor(value) != null) { "自定义主题色无效" }
                    ThemeKeys.GLASS_STRENGTH, ThemeKeys.MOTION_SCALE, ThemeKeys.BACKGROUND_ALPHA -> Unit
                }
                editor.putString(key, value)
            }
        }
        allowedBooleanKeys.forEach { key -> if (values.has(key)) editor.putBoolean(key, values.optBoolean(key)) }
        allowedFloatKeys.forEach { key ->
            if (values.has(key)) {
                val value = values.optDouble(key, 1.0).toFloat()
                require(value.isFinite() && value in 0f..2f) { "主题数值越界：$key" }
                editor.putFloat(key, value)
            }
        }
        editor.apply()
    }
}
