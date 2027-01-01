package com.toolbox.allinone.reader

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalQfPopupCorner
import com.toolbox.allinone.ui.theme.LocalQfShapeScale
import com.toolbox.allinone.ui.theme.LocalThemeFontFamilyChoice
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.theme.QfShapeScale
import com.toolbox.allinone.ui.theme.QfVoyagePalette
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.qfShapesForStyle
import com.toolbox.allinone.ui.theme.qfThemeTypography
import ui.feice.mochi.material3.MochiMaterialTheme

/** 阅读器的一套配色：纸面、正文、浮动控件。 */
data class ReaderPalette(
    val background: Color,
    val foreground: Color,
    val chrome: Color,
)

/**
 * 主题到配色的唯一映射。
 *
 * `ReaderScreen` 与在线章节 pager 都要用同一套颜色；以前各写一份 `when`，
 * 加主题时漏掉一处就会编译报错。这里集中一份，两处都从这里取。
 */
@Composable
fun readerPalette(theme: ReaderTheme): ReaderPalette = when (theme) {
    ReaderTheme.PAPER -> ReaderPalette(
        background = QfVoyagePalette.Paper,
        foreground = QfVoyagePalette.Ink,
        chrome = QfVoyagePalette.PaperRaised.copy(alpha = 0.96f),
    )
    ReaderTheme.SEPIA -> ReaderPalette(
        background = Color(0xFFEFE3C9),
        foreground = Color(0xFF4A3D2E),
        chrome = Color(0xFFE3D5B8).copy(alpha = 0.96f),
    )
    ReaderTheme.GREEN -> ReaderPalette(
        background = Color(0xFFDCE5D2),
        foreground = Color(0xFF33402F),
        chrome = Color(0xFFCFDAC2).copy(alpha = 0.96f),
    )
    ReaderTheme.NIGHT -> ReaderPalette(
        background = QfVoyagePalette.Espresso,
        foreground = QfVoyagePalette.Cream,
        chrome = QfVoyagePalette.EspressoRaised.copy(alpha = 0.96f),
    )
    ReaderTheme.OLED -> ReaderPalette(
        background = Color.Black,
        foreground = Color(0xFF9A9A9A),
        chrome = Color(0xFF101014).copy(alpha = 0.98f),
    )
    ReaderTheme.SYSTEM -> ReaderPalette(
        background = MaterialTheme.colorScheme.background,
        foreground = MaterialTheme.colorScheme.onBackground,
        chrome = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
    )
}

/** 阅读界面是否属于深色纸面（决定状态栏图标、Material 配色方向）。 */
fun ReaderPalette.isDarkPaper(): Boolean = background.luminance() < 0.5f

/**
 * 把 MaterialTheme 也切到阅读器配色。
 *
 * 只改纸面颜色是不够的：排版面板、目录、弹窗、按钮、进度圈全都取
 * `MaterialTheme.colorScheme`，夜间主题下会冒出一块浅色面板，就是"一黑一白"。
 * 阅读器内部一律套这一层，Material 组件才会跟着纸面走。
 */
@Composable
fun ReaderThemeScope(theme: ReaderTheme, content: @Composable () -> Unit) {
    val palette = readerPalette(theme)
    val dark = palette.isDarkPaper()
    val accent = if (dark) QfVoyagePalette.ClayLight else QfVoyagePalette.Clay
    val onAccent = if (dark) Color(0xFF241B0E) else Color.White
    val scheme = if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = Color(0xFF3B3122),
            onPrimaryContainer = Color(0xFFF2DDBA),
            inversePrimary = accent,
            secondary = Color(0xFFB8C39A),
            onSecondary = Color(0xFF1E2416),
            secondaryContainer = Color(0xFF2E3527),
            onSecondaryContainer = Color(0xFFD8E2C4),
            tertiary = Color(0xFFE6B79E),
            onTertiary = Color(0xFF3E1B13),
            tertiaryContainer = Color(0xFF5A2C20),
            onTertiaryContainer = Color(0xFFFFDCCF),
            background = palette.background,
            onBackground = palette.foreground,
            surface = palette.chrome.copy(alpha = 1f),
            onSurface = palette.foreground,
            surfaceVariant = Color(0xFF2A2A30),
            onSurfaceVariant = palette.foreground.copy(alpha = 0.66f),
            surfaceTint = accent,
            surfaceBright = Color(0xFF3A3630),
            surfaceDim = palette.background,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.chrome.copy(alpha = 1f),
            surfaceContainer = palette.chrome.copy(alpha = 1f),
            surfaceContainerHigh = Color(0xFF32323A),
            surfaceContainerHighest = Color(0xFF3A3A42),
            inverseSurface = palette.foreground,
            inverseOnSurface = palette.background,
            outline = palette.foreground.copy(alpha = 0.30f),
            outlineVariant = palette.foreground.copy(alpha = 0.16f),
            error = Color(0xFFE08A80),
            onError = Color(0xFF2A0F0C),
            errorContainer = Color(0xFF3A1E1A),
            onErrorContainer = Color(0xFFF3C7C2),
            scrim = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = Color(0xFFF1E1C8),
            onPrimaryContainer = Color(0xFF3A2A17),
            inversePrimary = accent,
            secondary = Color(0xFF64704B),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE2E8D5),
            onSecondaryContainer = Color(0xFF2C3620),
            tertiary = Color(0xFF9A5C2E),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFF4DEC6),
            onTertiaryContainer = Color(0xFF43240F),
            background = palette.background,
            onBackground = palette.foreground,
            surface = palette.chrome.copy(alpha = 1f),
            onSurface = palette.foreground,
            surfaceVariant = Color(0xFFEDE3D0),
            onSurfaceVariant = palette.foreground.copy(alpha = 0.66f),
            surfaceTint = accent,
            surfaceBright = Color(0xFFFFFDF8),
            surfaceDim = Color(0xFFE5D9C2),
            surfaceContainerLowest = Color(0xFFFFFEFA),
            surfaceContainerLow = palette.chrome.copy(alpha = 1f),
            surfaceContainer = palette.chrome.copy(alpha = 1f),
            surfaceContainerHigh = Color(0xFFE6DAC3),
            surfaceContainerHighest = Color(0xFFDDCEB3),
            inverseSurface = Color(0xFF2E2A22),
            inverseOnSurface = palette.background,
            outline = palette.foreground.copy(alpha = 0.30f),
            outlineVariant = palette.foreground.copy(alpha = 0.14f),
            error = Color(0xFFA63B32),
            onError = Color.White,
            errorContainer = Color(0xFFF8D7D2),
            onErrorContainer = Color(0xFF3A0A06),
            scrim = Color.Black,
        )
    }
    val style = ThemeStyle.VOYAGE
    val scale = remember {
        QfShapeScale(extraSmall = 14.dp, small = 18.dp, medium = 24.dp, large = 28.dp, extraLarge = 34.dp)
    }
    val shapes = remember { qfShapesForStyle(style, scale) }
    val fontChoice = LocalThemeFontFamilyChoice.current
    val typography = remember(fontChoice) { qfThemeTypography(style, fontChoice) }
    CompositionLocalProvider(
        LocalThemeStyle provides style,
        LocalQfShapeScale provides scale,
        LocalQfPopupCorner provides 24.dp,
    ) {
        MaterialTheme(colorScheme = scheme, shapes = shapes, typography = typography) {
            MochiMaterialTheme(useMochiControls = true) { content() }
        }
    }
}

/**
 * 状态栏 / 导航栏跟着纸面走。
 *
 * App 其它页面把系统栏设成透明，阅读页如果纸面是黑的而系统栏还留着浅色底，
 * 顶部就会横一条白边。进入阅读时把窗口底色也刷成纸面，退出时还原。
 */
@Composable
fun ReaderSystemBars(background: Color) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = (view.context as? Activity)?.window ?: return
    val darkPaper = background.luminance() >= 0.5f
    DisposableEffect(background, window, view) {
        val previousStatus = window.statusBarColor
        val previousNavigation = window.navigationBarColor
        val controller = WindowCompat.getInsetsController(window, view)
        val previousLightStatus = controller.isAppearanceLightStatusBars
        val previousLightNavigation = controller.isAppearanceLightNavigationBars
        window.statusBarColor = background.toArgb()
        window.navigationBarColor = background.toArgb()
        controller.isAppearanceLightStatusBars = darkPaper
        controller.isAppearanceLightNavigationBars = darkPaper
        onDispose {
            window.statusBarColor = previousStatus
            window.navigationBarColor = previousNavigation
            controller.isAppearanceLightStatusBars = previousLightStatus
            controller.isAppearanceLightNavigationBars = previousLightNavigation
        }
    }
}
