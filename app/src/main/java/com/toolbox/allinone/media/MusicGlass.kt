package com.toolbox.allinone.media

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.core.storage.safeBoolean
import com.toolbox.allinone.core.storage.safeString
import androidx.compose.runtime.CompositionLocalProvider
import com.toolbox.allinone.ui.theme.LocalQfIosPalette
import com.toolbox.allinone.ui.theme.LocalQfPopupCorner
import com.toolbox.allinone.ui.theme.LocalQfShapeScale
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalThemeFontFamilyChoice
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.theme.QfShapeScale
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.qfIosPalette
import com.toolbox.allinone.ui.theme.qfShapesForStyle
import com.toolbox.allinone.ui.theme.qfThemeTypography
import ui.feice.mochi.material3.MochiMaterialTheme
import com.toolbox.allinone.ui.theme.QfContinuousShape
import com.toolbox.allinone.ui.theme.QfShapes26
import com.toolbox.allinone.ui.theme.ThemePresets
import com.toolbox.allinone.ui.theme.parseHexColor

/**
 * 音乐主题偏好（音乐模块独立，与全局主题隔离）。
 * 音乐页切主题只影响音乐模块自身，绝不写全局 ThemeKeys.STYLE / NAV_STYLE——
 * 否则会触发全局重组 + 主界面导航样式联动，违背"主题只影响音乐模块"约束。
 */
object MusicThemePrefs {
    private const val PREFS = "music_theme"
    const val KEY_STYLE = "music_theme_style"
    const val KEY_COLOR_SOURCE = "music_color_source"
    const val KEY_ACCENT = "music_accent"
    const val KEY_CUSTOM_HEX = "music_custom_hex"
    private const val KEY_VOYAGE_MIGRATED = "music_voyage_migrated"

    /** 暖纸纸感主题：米纸底、陶土红强调、衬线标题。 */
    const val STYLE_VOYAGE = "voyage"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * 音乐主题默认从旧的液态玻璃迁移到 暖纸 一次。
     *
     * 规则：
     * - 全新安装直接使用 暖纸；
     * - 老用户如果仍是默认的 glass（没有主动选过其它样式），升级后也迁移到 暖纸；
     * - 已经选过 native / ios 的用户保持原选择，只在面板里新增 暖纸 选项。
     * - 用户之后主动点选任一风格时写入 migrated=true，不再被迁移逻辑覆盖。
     */
    fun style(context: Context): String {
        val p = prefs(context)
        val stored = p.safeString(KEY_STYLE, null)
        if (stored.isNullOrBlank()) {
            p.edit()
                .putString(KEY_STYLE, STYLE_VOYAGE)
                .putBoolean(KEY_VOYAGE_MIGRATED, true)
                .apply()
            return STYLE_VOYAGE
        }
        if (!p.safeBoolean(KEY_VOYAGE_MIGRATED, false)) {
            p.edit().putBoolean(KEY_VOYAGE_MIGRATED, true).apply()
            if (stored == "glass") {
                p.edit().putString(KEY_STYLE, STYLE_VOYAGE).apply()
                return STYLE_VOYAGE
            }
        }
        return stored
    }

    fun setStyle(context: Context, style: String) {
        prefs(context).edit()
            .putString(KEY_STYLE, style)
            .putBoolean(KEY_VOYAGE_MIGRATED, true)
            .apply()
    }

    // ── 音乐模块独立配色（与全局主题配色隔离） ──
    fun colorSource(context: Context): String =
        prefs(context).safeString(KEY_COLOR_SOURCE, "dynamic") ?: "dynamic"

    fun accent(context: Context): String =
        prefs(context).safeString(KEY_ACCENT, "cyan") ?: "cyan"

    fun customHex(context: Context): String =
        prefs(context).safeString(KEY_CUSTOM_HEX, "#00A6B7") ?: "#00A6B7"

    fun setColor(context: Context, source: String, accent: String, customHex: String) {
        prefs(context).edit()
            .putString(KEY_COLOR_SOURCE, source)
            .putString(KEY_ACCENT, accent)
            .putString(KEY_CUSTOM_HEX, customHex)
            .apply()
    }

    fun isIos(context: Context): Boolean = style(context) == "ios"
}

/** 解析音乐模块配色 seed（独立配色：dynamic→预设默认 / preset→选中预设 / custom→自定义 hex） */
fun musicSeedColor(): Color {
    // 暖纸样式固定使用陶土红，用户自定义配色只在其它样式下生效，避免米纸底被青紫染脏。
    if (MusicThemeState.isVoyage()) return MusicVoyage.Clay
    return when (MusicThemeState.colorSource) {
        "custom" -> parseHexColor(MusicThemeState.customHex) ?: ThemePresets.first().color
        "preset" -> ThemePresets.firstOrNull { it.id == MusicThemeState.accent }?.color
            ?: ThemePresets.first().color
        else -> ThemePresets.first().color
    }
}

/** 暖纸 专用 ColorScheme：米纸/深咖啡两套，强调色固定陶土红。 */
private fun voyageColorScheme(isDark: Boolean): androidx.compose.material3.ColorScheme {
    return if (isDark) {
        androidx.compose.material3.darkColorScheme(
            primary = MusicVoyage.ClayLight,
            onPrimary = Color(0xFF21100B),
            primaryContainer = Color(0xFF4A241A),
            onPrimaryContainer = Color(0xFFFFE8DE),
            secondary = Color(0xFFD9B99B),
            onSecondary = Color(0xFF271A12),
            secondaryContainer = Color(0xFF32241A),
            onSecondaryContainer = Color(0xFFF0DCC8),
            tertiary = MusicVoyage.Amber,
            onTertiary = Color(0xFF26180A),
            tertiaryContainer = Color(0xFF3A2814),
            onTertiaryContainer = Color(0xFFFFE4C4),
            background = MusicVoyage.Espresso,
            onBackground = MusicVoyage.Cream,
            surface = MusicVoyage.EspressoRaised,
            onSurface = MusicVoyage.Cream,
            surfaceVariant = Color(0xFF34271E),
            onSurfaceVariant = MusicVoyage.CreamMuted,
            outline = Color(0xFF9A7E69),
            outlineVariant = MusicVoyage.EspressoLine,
            error = Color(0xFFE7A09A),
            onError = Color(0xFF2A0F0C),
            errorContainer = Color(0xFF5A211B),
            onErrorContainer = Color(0xFFFFDAD6),
            surfaceTint = MusicVoyage.ClayLight,
            surfaceBright = Color(0xFF3A2E25),
            surfaceDim = Color(0xFF14100D),
            surfaceContainerLowest = Color(0xFF0F0B09),
            surfaceContainerLow = Color(0xFF191310),
            surfaceContainer = Color(0xFF1D1713),
            surfaceContainerHigh = Color(0xFF282019),
            surfaceContainerHighest = Color(0xFF33281F),
            inverseSurface = MusicVoyage.Cream,
            inverseOnSurface = Color(0xFF332A22),
            inversePrimary = MusicVoyage.Clay,
            scrim = Color.Black,
        )
    } else {
        androidx.compose.material3.lightColorScheme(
            primary = MusicVoyage.Clay,
            onPrimary = Color(0xFFFFF8F3),
            primaryContainer = Color(0xFFF8DDD2),
            onPrimaryContainer = Color(0xFF4A1A0E),
            secondary = Color(0xFF6D5847),
            onSecondary = Color(0xFFFFF8F1),
            secondaryContainer = Color(0xFFEFE1D0),
            onSecondaryContainer = Color(0xFF2B211A),
            tertiary = Color(0xFF9A6A2E),
            onTertiary = Color(0xFFFFF8EE),
            tertiaryContainer = Color(0xFFF5E2C8),
            onTertiaryContainer = Color(0xFF321F0A),
            background = MusicVoyage.Paper,
            onBackground = MusicVoyage.Ink,
            surface = MusicVoyage.PaperRaised,
            onSurface = MusicVoyage.Ink,
            surfaceVariant = Color(0xFFEADCCB),
            onSurfaceVariant = MusicVoyage.InkMuted,
            outline = Color(0xFF9C8572),
            outlineVariant = MusicVoyage.PaperLine,
            error = Color(0xFFA63B32),
            onError = Color.White,
            errorContainer = Color(0xFFF8D7D2),
            onErrorContainer = Color(0xFF3A0A06),
            surfaceTint = MusicVoyage.Clay,
            surfaceBright = Color(0xFFFFFAF2),
            surfaceDim = Color(0xFFE8DDCE),
            surfaceContainerLowest = Color(0xFFFFFBF6),
            surfaceContainerLow = Color(0xFFFCF7EE),
            surfaceContainer = Color(0xFFF8F1E6),
            surfaceContainerHigh = Color(0xFFF2E9DC),
            surfaceContainerHighest = Color(0xFFECE2D4),
            inverseSurface = Color(0xFF332A22),
            inverseOnSurface = Color(0xFFF8F0E5),
            inversePrimary = MusicVoyage.ClayLight,
            scrim = Color.Black,
        )
    }
}

/** 音乐模块独立 ColorScheme：由 seed 生成（浅/深两套），供 MusicHomeScreen 的 MaterialTheme 包裹使用 */
@Composable
fun musicColorScheme(isDark: Boolean): androidx.compose.material3.ColorScheme {
    // seed 直接读（内部订阅 MusicThemeState 的 mutableStateOf，配色切换时自动重算）
    val seed = musicSeedColor()
    // 跟随主题工作室选中的液态玻璃子方案（清透/雾面/液态/深雾），避免音乐页仍停留在默认雾面。
    val glassScheme = com.toolbox.allinone.ui.theme.LocalGlassScheme.current
    val scheme = remember(seed, isDark, MusicThemeState.style, glassScheme) {
        when {
            MusicThemeState.isVoyage() -> voyageColorScheme(isDark)
            // iOS 档走语义色板 + 分组列表角色，tint 跟随主题强调色。
            MusicThemeState.isIos() -> com.toolbox.allinone.ui.theme.qfIosColorScheme(isDark, seed)
            // R125：液态玻璃档走中性分组色板（画布 #F2F2F7/#000，卡片 #FFFFFF/#1C1C1E），强调色仅留给主按钮/选中态。
            MusicThemeState.style == "glass" -> com.toolbox.allinone.ui.theme.qfGlassColorScheme(seed, isDark, false, glassScheme)
            isDark -> androidx.compose.material3.darkColorScheme(
            primary = musicBlend(seed, Color.White, 0.28f),
            onPrimary = musicBlend(seed, Color.Black, 0.76f),
            primaryContainer = musicBlend(seed, Color.Black, 0.40f),
            onPrimaryContainer = Color(0xFFF7FBFF),
            secondary = musicBlend(seed, Color.White, 0.36f),
            onSecondary = musicBlend(seed, Color.Black, 0.78f),
            secondaryContainer = musicBlend(seed, Color.Black, 0.42f),
            onSecondaryContainer = Color(0xFFF2F7FF),
            tertiary = musicBlend(musicBlend(seed, Color(0xFF6EE7B7), 0.35f), Color.White, 0.15f),
            onTertiary = Color(0xFF062E24),
            tertiaryContainer = musicBlend(seed, Color.Black, 0.36f),
            onTertiaryContainer = Color(0xFFF0FFF8),
            background = Color(0xFF0F1216),
            onBackground = Color(0xFFF7F9FB),
            surface = Color(0xFF171A1F),
            onSurface = Color(0xFFF7F9FB),
            surfaceVariant = Color(0xFF424951),
            onSurfaceVariant = Color(0xFFF0F4F8),
            outline = Color(0xFFA8B2BC),
            outlineVariant = Color(0xFF66717C),
            error = Color(0xFFF2B8B5),
            onError = Color(0xFF601410),
            errorContainer = Color(0xFF8C1D18),
            onErrorContainer = Color(0xFFF9DEDC),
            surfaceTint = musicBlend(seed, Color.White, 0.28f),
            surfaceBright = Color(0xFF2D323B),
            surfaceDim = Color(0xFF0F1216),
            surfaceContainerLowest = Color(0xFF0B0D10),
            surfaceContainerLow = Color(0xFF12151A),
            surfaceContainer = Color(0xFF171A1F),
            surfaceContainerHigh = Color(0xFF1F232A),
            surfaceContainerHighest = Color(0xFF272C34),
            inverseSurface = Color(0xFFEDF1F5),
            inverseOnSurface = Color(0xFF171A1F),
            inversePrimary = musicBlend(seed, Color.White, 0.28f),
            scrim = Color.Black,
        )
        else -> androidx.compose.material3.lightColorScheme(
            primary = musicBlend(seed, Color.Black, 0.10f),
            onPrimary = Color.White,
            primaryContainer = musicBlend(seed, Color.White, 0.70f),
            onPrimaryContainer = musicBlend(seed, Color.Black, 0.55f),
            secondary = musicBlend(seed, Color.Black, 0.25f),
            onSecondary = Color.White,
            secondaryContainer = musicBlend(seed, Color.White, 0.75f),
            onSecondaryContainer = musicBlend(seed, Color.Black, 0.60f),
            tertiary = musicBlend(seed, Color(0xFF6EE7B7), 0.45f),
            onTertiary = Color.White,
            tertiaryContainer = musicBlend(seed, Color.White, 0.80f),
            onTertiaryContainer = musicBlend(seed, Color.Black, 0.65f),
            background = Color(0xFFF5F6FA),
            onBackground = Color(0xFF171A1F),
            surface = Color(0xFFFDFDFF),
            onSurface = Color(0xFF171A1F),
            surfaceVariant = Color(0xFFE8E9EF),
            onSurfaceVariant = Color(0xFF4A4F57),
            outline = Color(0xFF9AA1AC),
            outlineVariant = Color(0xFFC9CDD6),
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B),
            surfaceTint = musicBlend(seed, Color.Black, 0.10f),
            surfaceBright = Color.White,
            surfaceDim = Color(0xFFE5E8EF),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF8F9FC),
            surfaceContainer = Color(0xFFFDFDFF),
            surfaceContainerHigh = Color(0xFFF0F2F7),
            surfaceContainerHighest = Color(0xFFE7EAF1),
            inverseSurface = Color(0xFF171A1F),
            inverseOnSurface = Color(0xFFF5F6FA),
            inversePrimary = musicBlend(seed, Color.Black, 0.10f),
            scrim = Color.Black,
        )
    }
    } // 关 remember(seed, isDark)
    return scheme
}

/** 颜色混合（对齐全局 Theme.kt 的 blend 逻辑） */
private fun musicBlend(a: Color, b: Color, amount: Float): Color {
    val w = amount.coerceIn(0f, 1f)
    return Color(
        red = a.red * (1f - w) + b.red * w,
        green = a.green * (1f - w) + b.green * w,
        blue = a.blue * (1f - w) + b.blue * w,
        alpha = a.alpha * (1f - w) + b.alpha * w,
    )
}

/**
 * 音乐主题 Compose 状态：写入后立即触发音乐浮层重组（无需 recreate）。
 * 与 prefs 分离：prefs 持久化，状态驱动 UI。
 */
object MusicThemeState {
    var style by mutableStateOf(MusicThemePrefs.STYLE_VOYAGE)
        private set
    // 音乐模块独立配色（Compose 状态，驱动 UI 即时重组）
    var colorSource by mutableStateOf("dynamic")
        private set
    var accent by mutableStateOf("cyan")
        private set
    var customHex by mutableStateOf("#00A6B7")
        private set

    /** 冷启动/进入音乐模块时从全局主题恢复。 */
    fun init(context: Context) {
        style = MusicThemePrefs.style(context)
        colorSource = MusicThemePrefs.colorSource(context)
        accent = MusicThemePrefs.accent(context)
        customHex = MusicThemePrefs.customHex(context)
    }
    fun set(style: String) {
        this.style = style
    }
    fun setColor(source: String, accent: String, customHex: String) {
        this.colorSource = source
        this.accent = accent
        this.customHex = customHex
    }
    fun isIos(): Boolean = style == "ios"

    fun isNative(): Boolean = style == "native"

    fun isVoyage(): Boolean = style == MusicThemePrefs.STYLE_VOYAGE
}

/** 音乐主题下的内容卡片底色（列表行/卡片容器）：完全透明——背景氛围光/磨砂直接透出，不叠任何色块 */
fun musicCardColor(
    isDark: Boolean,
    style: String = MusicThemeState.style,
): Color = when (style) {
    // 暖纸：纸卡轻底色，列表与米纸背景之间有清楚的层级。
    MusicThemePrefs.STYLE_VOYAGE -> MusicVoyage.card(isDark).copy(alpha = if (isDark) 0.92f else 0.86f)
    // 原生：保持完全透明
    "native" -> Color.Transparent
    // R125：iOS / 液态玻璃两档正文卡片改为实色分组卡（浅白 / 深 #1C1C1E），无描边无阴影
    "ios" -> if (isDark) Color(0xFF1C1C1E) else Color.White
    "glass" -> if (isDark) Color(0xFF1C1C1E) else Color.White
    else -> Color.Transparent
}

/**
 * 音乐主题浮层（音源工作台等底部面板/弹窗）统一表面令牌：
 * 所有弹层跟随「音乐主题」而不是全局主题，避免同一个音乐模块内出现两套配色与卡片语言。
 * - 暖纸：深咖啡/米纸画布、纸卡 + 纸线描边、陶土红强调；
 * - 液态玻璃 / iOS：纯黑或 #F2F2F7 分组画布、实色分组卡（#1C1C1E / #FFFFFF）无描边；
 * - 原生：音乐 Material surface 与低对比表面色。
 */
@Composable
fun musicSheetCanvasColor(): Color {
    val dark = LocalThemeDark.current
    return when {
        MusicThemeState.isVoyage() -> MusicVoyage.paper(dark)
        MusicThemeState.isIos() || MusicThemeState.style == "glass" ->
            if (dark) Color(0xFF000000) else Color(0xFFF2F2F7)
        else -> MaterialTheme.colorScheme.surface
    }
}

@Composable
fun musicSheetCardColor(raised: Boolean = false): Color {
    val dark = LocalThemeDark.current
    return when {
        MusicThemeState.isVoyage() ->
            if (raised) MusicVoyage.raised(dark) else MusicVoyage.card(dark).copy(alpha = if (dark) 0.92f else 0.86f)
        MusicThemeState.isIos() || MusicThemeState.style == "glass" ->
            if (raised) (if (dark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))
            else (if (dark) Color(0xFF1C1C1E) else Color.White)
        else -> if (raised) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    }
}

@Composable
fun musicSheetCardBorderColor(): Color? {
    val dark = LocalThemeDark.current
    return when {
        MusicThemeState.isVoyage() -> MusicVoyage.line(dark)
        MusicThemeState.isIos() || MusicThemeState.style == "glass" -> null
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
    }
}

@Composable
fun musicSheetCardBorder(): BorderStroke? =
    musicSheetCardBorderColor()?.let { BorderStroke(1.dp, it) }

/** 音乐主题对应的全局风格枚举：让 Qf 组件（顶栏/按钮/弹层）也跟随音乐主题，而不是全局风格。 */
internal fun musicThemeStyle(): ThemeStyle = when {
    MusicThemeState.isVoyage() -> ThemeStyle.VOYAGE
    MusicThemeState.isIos() -> ThemeStyle.IOS
    MusicThemeState.style == "glass" -> ThemeStyle.GLASS
    else -> ThemeStyle.NATIVE
}

/** 音乐自有圆角尺度：与 musicSurfaceShape / musicDialogShape / musicSheetShape 对齐。 */
internal fun musicShapeScale(): QfShapeScale = when {
    MusicThemeState.isVoyage() -> QfShapeScale(extraSmall = 14.dp, small = 18.dp, medium = 24.dp, large = 28.dp, extraLarge = 32.dp)
    MusicThemeState.isIos() -> QfShapeScale(extraSmall = 8.dp, small = 12.dp, medium = 16.dp, large = 20.dp, extraLarge = 26.dp)
    MusicThemeState.style == "glass" -> QfShapeScale(extraSmall = 10.dp, small = 14.dp, medium = 20.dp, large = 22.dp, extraLarge = 28.dp)
    else -> QfShapeScale(extraSmall = 8.dp, small = 12.dp, medium = 16.dp, large = 18.dp, extraLarge = 20.dp)
}

/**
 * 音乐模块完整主题作用域：配色 + 形状 + 字阶 + Qf 风格局部令牌。
 * 所有音乐页面（主页面、独立二级路由、弹层）都应进入该作用域，避免混入全局主题的圆角/衬线/字距。
 */
@Composable
fun MusicThemeScope(content: @Composable () -> Unit) {
    val dark = LocalThemeDark.current
    val style = musicThemeStyle()
    val scale = musicShapeScale()
    val shapes = remember(style) { qfShapesForStyle(style, scale) }
    val fontChoice = LocalThemeFontFamilyChoice.current
    val typography = remember(style, fontChoice) { qfThemeTypography(style, fontChoice) }
    val seed = musicSeedColor()
    CompositionLocalProvider(
        LocalThemeStyle provides style,
        LocalQfShapeScale provides scale,
        LocalQfPopupCorner provides scale.extraLarge,
        LocalQfIosPalette provides qfIosPalette(dark, seed),
    ) {
        MaterialTheme(
            colorScheme = musicColorScheme(dark),
            shapes = shapes,
            typography = typography,
        ) {
            // Mochi 控件库只读取当前 MaterialTheme 映射；放在音乐 MaterialTheme 内层，避免继续使用全局 Mochi 配色。
            MochiMaterialTheme(useMochiControls = true) { content() }
        }
    }
}

/** 音乐独立路由外壳：完整音乐主题 + 音乐环境背景（暖纸渐变光斑 / iOS 与玻璃纯色分组画布）。 */
@Composable
fun MusicRouteTheme(content: @Composable () -> Unit) {
    val accent = if (MusicThemeState.isVoyage()) MusicVoyage.Clay to MusicVoyage.Amber else musicAccentPalette("music-route")
    MusicThemeScope {
        MusicAmbientBackdrop(accent = accent) { content() }
    }
}

/** 音乐模块通用底部弹层：显式包音乐配色，自动套音乐主题圆角与画布色。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicThemeBottomSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    MusicThemeScope {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            shape = musicSheetShape(),
            containerColor = musicSheetCanvasColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            content = content,
        )
    }
}

/** 音乐模块通用弹窗：显式包音乐配色，统一音乐主题圆角、卡片底色并去掉默认 tonalElevation。 */
@Composable
fun MusicThemeAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    MusicThemeScope {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            dismissButton = dismissButton,
            icon = icon,
            title = title,
            text = text,
            shape = musicDialogShape(),
            containerColor = musicSheetCardColor(),
            tonalElevation = 0.dp,
        )
    }
}

/** 音乐主题底部面板顶部圆角：液态玻璃 28dp / iOS 26dp / 暖纸与原生 24dp。 */
fun musicSheetShape(): Shape = when {
    MusicThemeState.style == "glass" -> QfContinuousShape(28.dp, topOnly = true)
    MusicThemeState.isIos() -> QfContinuousShape(26.dp, topOnly = true)
    else -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
}

/** 音乐主题弹窗圆角：液态玻璃 28dp / iOS 26dp / 其余 20dp。 */
fun musicDialogShape(): Shape = when {
    MusicThemeState.style == "glass" -> QfContinuousShape(28.dp)
    MusicThemeState.isIos() -> QfContinuousShape(26.dp)
    else -> RoundedCornerShape(20.dp)
}

/** 音乐主题卡片圆角：液态玻璃 22dp / iOS 20dp / 暖纸 18dp / 原生 16dp。 */
fun musicSurfaceShape(): Shape = when {
    MusicThemeState.style == "glass" -> QfContinuousShape(22.dp)
    MusicThemeState.isIos() -> QfContinuousShape(20.dp)
    MusicThemeState.isVoyage() -> RoundedCornerShape(18.dp)
    else -> RoundedCornerShape(16.dp)
}

/**
 * MobiMusic 液态玻璃设计参数（Round11-14 合并版）。
 *
 * 核心设计：
 * - 玻璃底色：深色主题 = 深蓝灰渐变（alpha≈0.60，半透明，配合 haze 模糊透出背后内容），
 *   浅色主题 = 白色系提亮渐变（顶部最亮、底部仍亮于页面背景，不再发灰压暗）。
 * - 边缘高光：贴合圆角的 1dp 白色描边（深色 0.10 / 浅色 0.55）。
 * - 选中滑块：白色半透明（深色 0.13 / 浅色 0.42），比底色亮一档，形成"玻璃内嵌"层次。
 * - 图标色：深色白、浅色近黑（0x16181C），选中 0.98 / 未选 0.68。
 * - 阴影：柔和黑浅色极轻（0.05/0.07）——重投影会在胶囊下缘铺灰带+整齐外缘线（白框错觉）。
 *
 * ⚠️ 透明液态玻璃三要素：半透明渐变底（≈0.60）+ 磨砂模糊（MusicBackdrop）+ 白色高光边缘。
 */
object MobiGlass {

    /**
     * 玻璃底（glass 风格，R125 中性厚玻璃）：
     * 中性分组底色（浅 #F2F2F7 系 / 深 #1C1C1E 系）+ 顶部高光，不再用品牌色/主色染底渐变。
     */
    fun glassBrush(isDark: Boolean): Brush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xC41C1C1E),
                Color(0xC4141416),
                Color(0xC4101012),
            )
        )
    } else {
        // 浅色：#F2F2F7 系中透明渐变，顶部最亮、底部轻微回落但仍亮于页面分组背景。
        Brush.verticalGradient(
            listOf(
                Color(0xB8F2F2F7),
                Color(0xAEE9E9EF),
                Color(0xA6E2E2E8),
            )
        )
    }

    /** 兼容别名：round14 原命名为 brush（已确认 0 调用，作为历史兼容保留一行说明） */
    // 注：原 brush() 别名已删除（全项目 0 引用），统一使用 glassBrush()。

    /**
     * iOS 风格玻璃底（中性 iOS 玻璃，R125）：
     * 浅色 #D9F2F2F7 系垂直渐变、深色 #E61C1C1E 系，不再用主色 tint。
     */
    fun iosBrush(isDark: Boolean): Brush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xE61C1C1E),
                Color(0xE6161616),
                Color(0xE6121214),
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xD9F2F2F7),
                Color(0xD9E9E9EF),
                Color(0xD9E2E2E8),
            )
        )
    }

    /** 贴合圆角的白色细描边（液态玻璃边缘高光） */
    fun edgeHighlight(isDark: Boolean): Color =
        Color.White.copy(alpha = if (isDark) 0.10f else 0.55f)

    /** 顶部横向渐变高光（sweep 效果） */
    fun topHighlight(isDark: Boolean): Color =
        Color.White.copy(alpha = if (isDark) 0.14f else 0.24f)

    /** 选中滑块内嵌底色（比玻璃底色亮一档） */
    fun slider(isDark: Boolean): Color =
        if (isDark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.42f)

    /** 选中滑块边缘细描边 */
    fun sliderEdge(isDark: Boolean): Color =
        if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.22f)

    /** 图标/文字主色调。未选中态 0.68（Round12 提亮，10sp 小字可读性） */
    fun iconTint(isDark: Boolean, selected: Boolean): Color =
        Color(if (isDark) 0xFFFFFFFFL else 0xFF16181C).copy(alpha = if (selected) 0.98f else 0.68f)

    /** 悬浮阴影参数（深色稍强；浅色极轻——重投影会被误认为"白框/分割线"） */
    fun shadowAmbient(isDark: Boolean): Color =
        Color.Black.copy(alpha = if (isDark) 0.20f else 0.05f)

    fun shadowSpot(isDark: Boolean): Color =
        Color.Black.copy(alpha = if (isDark) 0.24f else 0.07f)

    // ── iOS 风格（控制中心式毛玻璃）：G2 连续圆角 + 中性底色 + 细描边高光 ──

    /** iOS 风格浮层圆角：G2 连续圆角 26dp（QfShapes26.section） */
    fun iosShape(): Shape = QfShapes26.section

    /** 厚玻璃浮层圆角：G2 连续圆角 28dp（QfShapes26.card） */
    fun glassShape(): Shape = QfShapes26.card

    /** iOS 风格边缘高光（细描边高光：深色 0.14 / 浅色 0.50） */
    fun iosEdge(isDark: Boolean): Color =
        Color.White.copy(alpha = if (isDark) 0.14f else 0.50f)

    /** iOS 风格选中滑块（更亮，毛玻璃内嵌层次更强） */
    fun iosSlider(isDark: Boolean): Color =
        if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.55f)
}