package com.toolbox.allinone.ui.theme

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedThemeProfile(
    val id: String,
    val name: String,
    val valuesJson: String,
    val createdAt: Long,
)

/**
 * 本机保存的自定义主题方案：保存当前完整主题配置，支持一键应用、覆盖同名方案与删除。
 * 只保存在 toolbox_prefs，不上传网络；壁纸仅保存系统授予的持久化 URI。
 */
object ThemeProfileStore {
    const val MAX_PROFILES = 12
    private const val KEY = "theme_saved_profiles"

    fun list(context: Context): List<SavedThemeProfile> {
        val raw = themePrefs(context).getString(KEY, "[]").orEmpty()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val values = obj.optString("values").takeIf { it.isNotBlank() } ?: continue
                    add(SavedThemeProfile(id, name, values, obj.optLong("createdAt", 0L)))
                }
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, name: String): SavedThemeProfile {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(24)
        require(clean.isNotBlank()) { "请输入方案名称" }
        val now = System.currentTimeMillis()
        val item = SavedThemeProfile(
            id = "theme_${now}_${(System.nanoTime() % 100000).toInt().coerceAtLeast(0)}",
            name = clean,
            valuesJson = ThemeProfileCodec.snapshotValues(context).toString(),
            createdAt = now,
        )
        val remaining = list(context).filterNot { it.name.equals(clean, ignoreCase = true) }
        persist(context, (listOf(item) + remaining).take(MAX_PROFILES))
        return item
    }

    fun delete(context: Context, id: String) {
        persist(context, list(context).filterNot { it.id == id })
    }

    fun apply(context: Context, id: String): Boolean {
        val profile = list(context).firstOrNull { it.id == id } ?: return false
        val values = runCatching { JSONObject(profile.valuesJson) }.getOrNull() ?: return false
        ThemeProfileCodec.applyValues(context, values)
        // 应用自定义保存方案后不再标记为某个内置套装，避免主题工作室高亮错误。
        themePrefs(context).edit().remove(ThemePacks.KEY).apply()
        return true
    }

    fun summary(profile: SavedThemeProfile): String {
        val values = runCatching { JSONObject(profile.valuesJson) }.getOrNull() ?: return "自定义主题"
        val style = when (values.optString(ThemeKeys.STYLE, "native")) {
            "glass" -> "液态玻璃"
            "ios" -> "圆角卡片"
            "voyage" -> "暖纸"
            "google" -> "清朗"
            else -> "原生"
        }
        val color = when (values.optString(ThemeKeys.COLOR_SOURCE, "dynamic")) {
            "custom" -> values.optString(ThemeKeys.CUSTOM_HEX, "").uppercase().ifBlank { "自定义色" }
            "preset" -> ThemePresets.firstOrNull { it.id == values.optString(ThemeKeys.ACCENT) }?.name ?: "预设配色"
            else -> "动态取色"
        }
        val mode = when (values.optString(ThemeKeys.MODE, "system")) {
            "on" -> "深色"
            "off" -> "浅色"
            else -> "跟随系统"
        }
        val font = when (values.optString(ThemeKeys.FONT_FAMILY, "default")) {
            "serif" -> "衬线"
            "mono" -> "等宽"
            "sans" -> "无衬线"
            else -> "默认字体"
        }
        val glass = if (values.optString(ThemeKeys.STYLE, "native") == "glass") {
            " · " + QfGlassScheme.fromId(values.optString(ThemeKeys.GLASS_SCHEME, QfGlassScheme.DEFAULT_ID)).label
        } else ""
        return "$style · $color · $mode · $font$glass"
    }

    private fun persist(context: Context, profiles: List<SavedThemeProfile>) {
        val array = JSONArray()
        profiles.forEach { profile ->
            array.put(JSONObject().apply {
                put("id", profile.id)
                put("name", profile.name)
                put("values", profile.valuesJson)
                put("createdAt", profile.createdAt)
            })
        }
        themePrefs(context).edit().putString(KEY, array.toString()).apply()
    }
}