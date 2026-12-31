package com.toolbox.allinone.ui.theme

import android.content.Context

/**
 * R62：一键主题套装（ThemePack）。
 *
 * 单个开关只能调整一个维度，普通用户很难把风格、配色、深浅、圆角、玻璃与动效调到协调；
 * 这里把经过人工校对的组合打包成可一键应用的完整主题。所有字段沿用 ThemeKeys 与
 * ThemeProfileCodec 的白名单取值，不引入新的持久化格式。
 */
data class ThemePack(
    val id: String,
    val name: String,
    val subtitle: String,
    val style: String,
    val colorSource: String,
    val accent: String,
    val mode: String,
    val navStyle: String,
    val shape: String,
    val glassStrength: Float,
    /** 液态玻璃子方案：clear / frosted / liquid / deep。 */
    val glassScheme: String = QfGlassScheme.DEFAULT_ID,
    val motionScale: Float,
    val fontFamily: String,
    val fontScale: Float = 1f,
    val amoled: Boolean = false,
    val highContrast: Boolean = false,
    val backgroundAlpha: Float = 0.55f,
    /** 卡片预览主色（与 accent 对应，直接用于套装卡色带，不参与持久化）。 */
    val previewPrimary: Long,
    val previewSecondary: Long,
    val previewBackground: Long,
)

object ThemePacks {
    const val KEY = "theme_pack_id"

    val all: List<ThemePack> = listOf(
        ThemePack(
            id = "aurora_glass",
            name = "极夜玻璃",
            subtitle = "液态玻璃 · 深色 · 冰蓝",
            style = "glass",
            colorSource = "preset",
            accent = "blue",
            mode = "on",
            navStyle = "glass_capsule",
            shape = "rounded",
            glassStrength = 1.35f,
            glassScheme = "liquid",
            motionScale = 1f,
            fontFamily = "default",
            previewPrimary = 0xFF5AA9FF,
            previewSecondary = 0xFF8C7BFF,
            previewBackground = 0xFF0C1220,
        ),
        ThemePack(
            id = "mist_glass",
            name = "晨雾玻璃",
            subtitle = "液态玻璃 · 浅色 · 薄荷",
            style = "glass",
            colorSource = "preset",
            accent = "green",
            mode = "off",
            navStyle = "glass_capsule",
            shape = "rounded",
            glassStrength = 1.15f,
            glassScheme = "frosted",
            motionScale = 1f,
            fontFamily = "default",
            previewPrimary = 0xFF3FBF9A,
            previewSecondary = 0xFF8FD3FF,
            previewBackground = 0xFFEFF7F6,
        ),
        ThemePack(
            id = "paper_day",
            name = "暖纸书卷",
            subtitle = "暖纸 · 浅色 · 衬线",
            style = "voyage",
            colorSource = "preset",
            accent = "orange",
            mode = "off",
            navStyle = "capsule",
            shape = "rounded",
            glassStrength = 1f,
            motionScale = 0.95f,
            fontFamily = "serif",
            previewPrimary = 0xFFB4543C,
            previewSecondary = 0xFFD6A45A,
            previewBackground = 0xFFF6EFE3,
        ),
        ThemePack(
            id = "paper_night",
            name = "夜读暖纸",
            subtitle = "暖纸 · 深色 · 衬线",
            style = "voyage",
            colorSource = "preset",
            accent = "orange",
            mode = "on",
            navStyle = "capsule",
            shape = "rounded",
            glassStrength = 1f,
            motionScale = 0.9f,
            fontFamily = "serif",
            previewPrimary = 0xFFD98E6A,
            previewSecondary = 0xFFB67A3C,
            previewBackground = 0xFF1C1814,
        ),
        ThemePack(
            id = "ios_sky",
            name = "晴空圆角",
            subtitle = "圆角卡片 · 浅色 · 天空蓝",
            style = "ios",
            colorSource = "preset",
            accent = "blue",
            mode = "off",
            navStyle = "glass_capsule",
            shape = "rounded",
            glassStrength = 1.1f,
            motionScale = 1f,
            fontFamily = "sans",
            previewPrimary = 0xFF0A84FF,
            previewSecondary = 0xFF64D2FF,
            previewBackground = 0xFFF2F2F7,
        ),
        ThemePack(
            id = "clear_amoled",
            name = "纯黑清朗",
            subtitle = "清朗 · AMOLED 纯黑 · 青碧",
            style = "google",
            colorSource = "preset",
            accent = "teal",
            mode = "on",
            navStyle = "glass_capsule",
            shape = "rounded",
            glassStrength = 1f,
            motionScale = 1f,
            fontFamily = "sans",
            amoled = true,
            previewPrimary = 0xFF23B5A8,
            previewSecondary = 0xFF7C8CFF,
            previewBackground = 0xFF000000,
        ),
        ThemePack(
            id = "google_forest",
            name = "松林清朗",
            subtitle = "清朗 · 浅色 · 薄荷绿",
            style = "google",
            colorSource = "preset",
            accent = "leaf",
            mode = "off",
            navStyle = "capsule",
            shape = "rounded",
            glassStrength = 1f,
            motionScale = 1.05f,
            fontFamily = "sans",
            previewPrimary = 0xFF6A9B4E,
            previewSecondary = 0xFFA7D489,
            previewBackground = 0xFFF4F8F0,
        ),
        ThemePack(
            id = "native_ink",
            name = "墨黑原生",
            subtitle = "原生 · 深色 · 石墨灰",
            style = "native",
            colorSource = "preset",
            accent = "graphite",
            mode = "on",
            navStyle = "glass_capsule",
            shape = "standard",
            glassStrength = 1f,
            motionScale = 0.95f,
            fontFamily = "default",
            previewPrimary = 0xFF8E949C,
            previewSecondary = 0xFF5B6168,
            previewBackground = 0xFF111315,
        ),
        ThemePack(
            id = "sakura_glass",
            name = "樱雾玻璃",
            subtitle = "液态玻璃 · 浅色 · 樱粉",
            style = "glass",
            colorSource = "preset",
            accent = "pink",
            mode = "off",
            navStyle = "glass_capsule",
            shape = "rounded",
            glassStrength = 1.15f,
            glassScheme = "frosted",
            motionScale = 1f,
            fontFamily = "default",
            previewPrimary = 0xFFD7649B,
            previewSecondary = 0xFFF2A7C3,
            previewBackground = 0xFFF9EEF4,
        ),
        ThemePack(
            id = "ocean_ios",
            name = "海盐圆角",
            subtitle = "圆角卡片 · 浅色 · 海盐青",
            style = "ios",
            colorSource = "preset",
            accent = "teal",
            mode = "off",
            navStyle = "glass_capsule",
            shape = "rounded",
            glassStrength = 1.1f,
            motionScale = 1.05f,
            fontFamily = "sans",
            previewPrimary = 0xFF0E9AA7,
            previewSecondary = 0xFF57C8D8,
            previewBackground = 0xFFF0F8F9,
        ),
        ThemePack(
            id = "amber_google",
            name = "琥珀晴日",
            subtitle = "清朗 · 浅色 · 琥珀黄",
            style = "google",
            colorSource = "preset",
            accent = "amber",
            mode = "off",
            navStyle = "capsule",
            shape = "rounded",
            glassStrength = 1f,
            motionScale = 1.05f,
            fontFamily = "sans",
            previewPrimary = 0xFFD99A00,
            previewSecondary = 0xFFF2C766,
            previewBackground = 0xFFFBF6EA,
        ),
        ThemePack(
            id = "violet_native",
            name = "紫夜原生",
            subtitle = "原生 · 深色 · 星紫",
            style = "native",
            colorSource = "preset",
            accent = "purple",
            mode = "on",
            navStyle = "glass_capsule",
            shape = "standard",
            glassStrength = 1f,
            motionScale = 0.95f,
            fontFamily = "default",
            previewPrimary = 0xFF9A7BE8,
            previewSecondary = 0xFF6D58B8,
            previewBackground = 0xFF14111D,
        ),
        ThemePack(
            id = "glass_clear",
            name = "清透玻璃",
            subtitle = "液态玻璃 · 浅色 · 冰青通透",
            style = "glass",
            colorSource = "preset",
            accent = "cyan",
            mode = "off",
            navStyle = "glass_capsule",
            shape = "rounded",
            glassStrength = 1.05f,
            glassScheme = "clear",
            motionScale = 1f,
            fontFamily = "default",
            previewPrimary = 0xFF3FA9F5,
            previewSecondary = 0xFF6FE3D2,
            previewBackground = 0xFFEAF3FF,
        ),
        ThemePack(
            id = "glass_deep",
            name = "深雾玻璃",
            subtitle = "液态玻璃 · 深色 · 靛蓝厚雾",
            style = "glass",
            colorSource = "preset",
            accent = "blue",
            mode = "on",
            navStyle = "glass_capsule",
            shape = "rounded",
            glassStrength = 1.2f,
            glassScheme = "deep",
            motionScale = 1f,
            fontFamily = "default",
            previewPrimary = 0xFF6D8BFF,
            previewSecondary = 0xFF9B7BFF,
            previewBackground = 0xFF06070B,
        ),
    )

    fun byId(id: String?): ThemePack? = all.firstOrNull { it.id == id }

    fun current(context: Context): ThemePack? =
        byId(themePrefs(context).getString(KEY, null))

    /** 把套装字段写入主题偏好；只写 ThemeProfileCodec 允许的键。 */
    fun apply(context: Context, pack: ThemePack) {
        themePrefs(context).edit()
            .putString(ThemeKeys.STYLE, pack.style)
            .putString(ThemeKeys.COLOR_SOURCE, pack.colorSource)
            .putString(ThemeKeys.ACCENT, pack.accent)
            .putString(ThemeKeys.MODE, pack.mode)
            .putBoolean(ThemeKeys.AMOLED, pack.amoled)
            .putBoolean(ThemeKeys.HIGH_CONTRAST, pack.highContrast)
            .putString(ThemeKeys.SHAPE, pack.shape)
            .putString(ThemeKeys.NAV_STYLE, pack.navStyle)
            .putFloat(ThemeKeys.GLASS_STRENGTH, pack.glassStrength)
            .putString(ThemeKeys.GLASS_SCHEME, pack.glassScheme)
            .putFloat(ThemeKeys.MOTION_SCALE, pack.motionScale)
            .putFloat(ThemeKeys.FONT_SCALE, pack.fontScale)
            .putString(ThemeKeys.FONT_FAMILY, pack.fontFamily)
            .putFloat(ThemeKeys.BACKGROUND_ALPHA, pack.backgroundAlpha)
            .putString(KEY, pack.id)
            .apply()
    }
}
/**
 * R65：主题套装收藏（本地 SharedPreferences，仅保存套装 id）。
 * 收藏不改变当前应用的主题，也不会写入 ThemeProfileCodec 导出字段。
 */
object ThemePackFavorites {
    private const val PREFS = "theme_pack_favorites"
    private const val KEY = "ids"

    fun favorites(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet())
            ?.filter { id -> ThemePacks.byId(id) != null }
            ?.toSet()
            ?: emptySet()

    /** 切换收藏状态，返回切换后是否已收藏。 */
    @Synchronized
    fun toggle(context: Context, id: String): Boolean {
        if (ThemePacks.byId(id) == null) return false
        val next = favorites(context).toMutableSet()
        val added = if (next.contains(id)) {
            next.remove(id); false
        } else {
            next.add(id); true
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY, next).apply()
        return added
    }
}
