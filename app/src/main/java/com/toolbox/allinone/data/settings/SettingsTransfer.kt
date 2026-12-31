package com.toolbox.allinone.data.settings

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** 一次设置导入的校验结果：只包含已识别、类型安全且不含敏感的键。 */
data class SettingsImportPlan(
    val values: Map<String, Any>,
    val skippedCount: Int,
    val warnings: List<String>,
    val isLegacy: Boolean,
    val sourceAppVersion: String,
) {
    val groups: String get() = SettingsTransfer.groupSummary(values.keys)
}

/**
 * 设置导入导出：只处理明确列出的界面/行为偏好，绝不导出 API Key、Cookie、Token、
 * 备忘录、书架、文件 URI 等个人内容；导入时逐项做类型与范围校验，兼容旧版扁平 JSON。
 */
object SettingsTransfer {
    const val FORMAT = "qingfeng-toolbox-settings"
    const val VERSION = 1
    const val FILE_NAME = "qingfeng-toolbox-settings.json"

    private val ROUTE_KEY_REGEX = Regex("^[A-Za-z0-9_./-]{1,64}$")
    private val HEX_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
    private val ACCENT_REGEX = Regex("^[a-z0-9_]{1,32}$")
    private val QUICK_ROUTE_REGEX = Regex("^[a-z0-9_]{1,48}$")
    private val SAFE_TOKEN_REGEX = Regex("^[A-Za-z0-9_./:-]{1,64}$")

    private val BOOL_KEYS = setOf(
        "dynamic_color", "theme_amoled", "theme_motion_enabled", "theme_high_contrast",
        "auto_refresh", "show_notif", "haptic", "notification_history",
        "ir_vibration", "ir_log_enabled", "ir_auto_update",
    )

    private val FLOAT_RANGES = mapOf(
        "theme_glass_strength" to 0.6f..1.4f,
        "theme_motion_scale" to 0.7f..1.35f,
        "theme_background_alpha" to 0.15f..0.85f,
        "theme_font_scale" to 0.85f..1.35f,
    )

    private val INT_RANGES = mapOf(
        "ir_repeat_delay" to 60..500,
    )

    private val STRING_KEYS = setOf(
        "dark_mode", "theme_color_source", "theme_accent", "theme_custom_hex",
        "theme_shape", "theme_style", "nav_style", "bottom_nav_items",
        "theme_background_style", "theme_font_family",
        "temp_unit", "wind_unit",
        "tool_layout_order", "tool_layout_hidden", "quick_tool_routes",
    )

    val ALLOWED_KEYS: Set<String> = BOOL_KEYS + FLOAT_RANGES.keys + INT_RANGES.keys + STRING_KEYS

    /** 恢复默认设置时额外清理的设备相关主题键（不参与导入导出）。 */
    const val RESET_ONLY_BACKGROUND_URI = "theme_background_uri"

    private val SENSITIVE_PARTS = listOf(
        "token", "secret", "password", "cookie", "credential", "api_key", "apikey",
        "session", "peer_", "vault", "auth", "memo", "reader", "shelf", "backup",
    )

    fun isSensitiveKey(key: String): Boolean {
        val lower = key.lowercase(Locale.ROOT)
        return SENSITIVE_PARTS.any { lower.contains(it) }
    }

    fun exportableCount(prefs: SharedPreferences): Int =
        prefs.all.keys.count { it in ALLOWED_KEYS && !isSensitiveKey(it) }

    fun export(prefs: SharedPreferences, appVersion: String, now: Long = System.currentTimeMillis()): JSONObject {
        val settings = JSONObject()
        prefs.all.toSortedMap().forEach { (key, value) ->
            if (key !in ALLOWED_KEYS || isSensitiveKey(key)) return@forEach
            when (value) {
                is Boolean -> settings.put(key, value)
                is Int -> settings.put(key, value)
                is Long -> settings.put(key, value)
                is Float -> if (value.isFinite()) settings.put(key, value.toDouble())
                is String -> settings.put(key, value)
            }
        }
        return JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", now)
            .put("appVersion", appVersion)
            .put("settings", settings)
    }

    fun parse(text: String): SettingsImportPlan {
        val root = JSONObject(text)
        val hasFormat = root.has("format")
        val format = root.optString("format", "")
        if (hasFormat && format != FORMAT) error("不是清风工具箱设置文件")
        val version = if (hasFormat) root.optInt("version", -1) else 0
        if (hasFormat && version !in 1..VERSION) error("设置文件版本 $version 不受支持")
        val payload = if (hasFormat) {
            root.optJSONObject("settings") ?: error("设置文件缺少 settings 字段")
        } else root
        val sourceVersion = root.optString("appVersion", "").takeIf { hasFormat }.orEmpty()
        val warnings = mutableListOf<String>()
        if (!hasFormat) warnings += "检测到旧版扁平设置文件，仅恢复可识别的安全设置项。"
        val values = linkedMapOf<String, Any>()
        var skipped = 0
        val keys = payload.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key !in ALLOWED_KEYS || isSensitiveKey(key)) {
                skipped++
                continue
            }
            val normalized = normalize(key, payload.opt(key))
            if (normalized == null) skipped++ else values[key] = normalized
        }
        if (values.isEmpty()) error("文件中没有可导入的设置项（共忽略 $skipped 项）")
        if (skipped > 0) warnings += "已忽略 $skipped 项未识别、值不合法或涉及敏感信息的条目。"
        return SettingsImportPlan(
            values = values,
            skippedCount = skipped,
            warnings = warnings,
            isLegacy = !hasFormat,
            sourceAppVersion = sourceVersion,
        )
    }

    fun applyTo(editor: SharedPreferences.Editor, values: Map<String, Any>): Int {
        var count = 0
        values.forEach { (key, value) ->
            if (key !in ALLOWED_KEYS || isSensitiveKey(key)) return@forEach
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is String -> editor.putString(key, value)
                else -> return@forEach
            }
            count++
        }
        return count
    }

    /** 清除全部可移植设置与设备相关壁纸，不动密钥、备忘录、城市与文件数据。返回实际移除的键数。 */
    fun resetDefaults(prefs: SharedPreferences): Int {
        val keys = ALLOWED_KEYS + RESET_ONLY_BACKGROUND_URI
        val existing = keys.filter { prefs.contains(it) }
        if (existing.isNotEmpty()) prefs.edit().apply { existing.forEach { remove(it) } }.apply()
        return existing.size
    }

    fun groupSummary(keys: Collection<String>): String {
        val groups = linkedSetOf<String>()
        keys.forEach { key ->
            groups += when {
                key.startsWith("ir_") -> "红外"
                key.startsWith("tool_layout_") || key == "quick_tool_routes" -> "工具布局"
                key in setOf("temp_unit", "wind_unit", "auto_refresh") -> "天气"
                key in setOf("nav_style", "bottom_nav_items") -> "导航"
                key in setOf("show_notif", "notification_history", "haptic") -> "通用"
                else -> "主题与外观"
            }
        }
        val order = listOf("主题与外观", "导航", "天气", "通用", "红外", "工具布局")
        return order.filter { it in groups }.joinToString("、").ifBlank { "无" }
    }

    private fun normalize(key: String, raw: Any?): Any? {
        return when (key) {
            in BOOL_KEYS -> raw as? Boolean
            in FLOAT_RANGES -> {
                val number = raw as? Number ?: return null
                val v = number.toDouble()
                val range = FLOAT_RANGES.getValue(key)
                if (!v.isFinite() || v < range.start || v > range.endInclusive) null else v.toFloat()
            }
            in INT_RANGES -> {
                val number = raw as? Number ?: return null
                val v = number.toDouble()
                if (!v.isFinite() || v % 1.0 != 0.0) return null
                val i = v.toInt()
                val range = INT_RANGES.getValue(key)
                if (i in range) i else null
            }
            in STRING_KEYS -> {
                val value = raw as? String ?: return null
                normalizeString(key, value)
            }
            else -> null
        }
    }

    private fun normalizeString(key: String, raw: String): String? {
        val value = raw.trim()
        return when (key) {
            "dark_mode" -> value.takeIf { it in setOf("system", "on", "off") }
            "theme_color_source" -> value.takeIf { it in setOf("dynamic", "preset", "custom") }
            "theme_accent" -> value.takeIf { ACCENT_REGEX.matches(it) }
            "theme_custom_hex" -> value.takeIf { HEX_REGEX.matches(it) }?.uppercase(Locale.ROOT)
            "theme_shape" -> value.takeIf { it in setOf("standard", "rounded", "square") }
            "theme_style" -> value.takeIf { it in setOf("native", "glass", "ios", "voyage", "google") }
            "nav_style" -> value.takeIf { it in setOf("native", "capsule", "glass_capsule", "glass") }
            "bottom_nav_items" -> {
                val routes = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                if (routes.isEmpty() || routes.size > 5 || routes.distinct().size != routes.size) return null
                if (routes.any { !QUICK_ROUTE_REGEX.matches(it) }) return null
                routes.joinToString(",")
            }
            "theme_background_style" -> value.takeIf { SAFE_TOKEN_REGEX.matches(it) }
            "theme_font_family" -> value.takeIf { it in setOf("default", "sans", "serif", "mono") }
            "temp_unit" -> value.takeIf { it in setOf("celsius", "fahrenheit") }
            "wind_unit" -> value.takeIf { it in setOf("kmh", "ms") }
            "tool_layout_order", "tool_layout_hidden", "quick_tool_routes" -> normalizeRouteArray(value)
            else -> null
        }
    }

    private fun normalizeRouteArray(raw: String): String? {
        if (raw.length > 4096) return null
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return null
        if (array.length() > 400) return null
        val out = JSONArray()
        for (i in 0 until array.length()) {
            val route = array.optString(i, "")
            if (!ROUTE_KEY_REGEX.matches(route)) return null
            out.put(route)
        }
        return out.toString()
    }
}
