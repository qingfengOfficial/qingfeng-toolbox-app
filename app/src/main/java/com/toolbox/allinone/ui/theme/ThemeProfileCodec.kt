package com.toolbox.allinone.ui.theme

import android.content.Context
import org.json.JSONObject

object ThemeProfileCodec {
    private const val FORMAT = "qf-theme"
    private const val VERSION = 1
    private val allowedStringKeys = setOf(
        ThemeKeys.MODE, ThemeKeys.COLOR_SOURCE, ThemeKeys.ACCENT, ThemeKeys.CUSTOM_HEX,
        ThemeKeys.STYLE, ThemeKeys.NAV_STYLE, ThemeKeys.SHAPE, ThemeKeys.BACKGROUND_STYLE,
        ThemeKeys.BACKGROUND_URI, ThemeKeys.FONT_FAMILY, ThemeKeys.GLASS_SCHEME
    )
    private val allowedBooleanKeys = setOf(ThemeKeys.DYNAMIC_COLOR, ThemeKeys.AMOLED, ThemeKeys.HIGH_CONTRAST)
    private val allowedFloatKeys = setOf(
        ThemeKeys.GLASS_STRENGTH, ThemeKeys.MOTION_SCALE, ThemeKeys.BACKGROUND_ALPHA, ThemeKeys.FONT_SCALE
    )
    private val allowedFontFamilies = setOf("default", "sans", "serif", "mono")

    /** 当前主题配置的完整值快照，供导出与“我的主题方案”复用。 */
    fun snapshotValues(context: Context): JSONObject {
        val prefs = themePrefs(context)
        return JSONObject().apply {
            allowedStringKeys.forEach { key -> prefs.getString(key, null)?.let { put(key, it) } }
            allowedBooleanKeys.forEach { key -> put(key, prefs.getBoolean(key, false)) }
            allowedFloatKeys.forEach { key -> put(key, prefs.getFloat(key, 1f).toDouble()) }
        }
    }

    fun export(context: Context): String {
        return JSONObject().apply {
            put("format", FORMAT)
            put("version", VERSION)
            put("name", "清风主题")
            put("values", snapshotValues(context))
        }.toString(2)
    }

    fun import(context: Context, raw: String) {
        require(raw.length <= 64 * 1024) { "主题文件过大" }
        val root = JSONObject(raw)
        require(root.optString("format") == FORMAT) { "不是清风 .qftheme 主题文件" }
        require(root.optInt("version", -1) in 1..VERSION) { "不支持的主题版本" }
        val values = root.optJSONObject("values") ?: error("主题配置缺失")
        applyValues(context, values)
        // 导入 .qftheme 后清除内置套装标记，主题工作室按实际字段展示。
        themePrefs(context).edit().remove(ThemePacks.KEY).apply()
    }

    /** 校验并应用一组主题值；导入文件与本地保存方案共用同一套校验。 */
    fun applyValues(context: Context, values: JSONObject) {
        val editor = themePrefs(context).edit()
        allowedStringKeys.forEach { key ->
            if (values.has(key)) {
                val value = values.optString(key, "")
                require(value.length <= 4096) { "主题字段过长：$key" }
                when (key) {
                    ThemeKeys.CUSTOM_HEX -> require(parseHexColor(value) != null) { "自定义主题色无效" }
                    ThemeKeys.FONT_FAMILY -> require(value in allowedFontFamilies) { "不支持的字体选项" }
                    ThemeKeys.MODE -> require(value in setOf("system", "on", "off")) { "显示模式无效" }
                    ThemeKeys.COLOR_SOURCE -> require(value in setOf("dynamic", "preset", "custom")) { "配色来源无效" }
                    ThemeKeys.STYLE -> require(value in setOf("native", "glass", "ios", "voyage", "google")) { "主题风格无效" }
                    ThemeKeys.NAV_STYLE -> require(value in setOf("native", "glass", "capsule", "glass_capsule")) { "导航样式无效" }
                    ThemeKeys.SHAPE -> require(value in setOf("standard", "rounded", "square")) { "圆角风格无效" }
                    ThemeKeys.GLASS_SCHEME -> require(value in QfGlassScheme.entries.map { it.id }.toSet()) { "玻璃方案无效" }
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