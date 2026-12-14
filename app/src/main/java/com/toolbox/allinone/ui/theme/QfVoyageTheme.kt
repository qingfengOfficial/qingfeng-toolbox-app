package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * 全局 Voyage 纸感主题。
 *
 * 音乐模块先落地了米纸 + 陶土红，这一份把同一套颜色提升为全局主题选项：
 * 浅色是暖米纸与纸卡，深色是深咖啡与焦糖；主色固定陶土红，不跟随自定义取色。
 * 硬编码页面不会自动换色，但所有使用 MaterialTheme.colorScheme 的页面会一起变化。
 */
object QfVoyagePalette {
    val Clay = Color(0xFFC0543A)
    val ClayLight = Color(0xFFE27A5D)
    val ClayDeep = Color(0xFF8F3D2A)
    val Amber = Color(0xFFD99A55)

    val Paper = Color(0xFFF4EDE1)
    val PaperRaised = Color(0xFFFCF7EE)
    val PaperCard = Color(0xFFFFFAF2)
    val PaperLine = Color(0xFFDCCCB8)
    val Ink = Color(0xFF2B211A)
    val InkMuted = Color(0xFF736253)

    val Espresso = Color(0xFF14100D)
    val EspressoRaised = Color(0xFF1D1713)
    val EspressoCard = Color(0xFF241D17)
    val EspressoLine = Color(0xFF3B2D23)
    val Cream = Color(0xFFF5EADB)
    val CreamMuted = Color(0xFFBDA995)

    fun paper(isDark: Boolean): Color = if (isDark) Espresso else Paper
    fun raised(isDark: Boolean): Color = if (isDark) EspressoRaised else PaperRaised
    fun card(isDark: Boolean): Color = if (isDark) EspressoCard else PaperCard
    fun line(isDark: Boolean): Color = if (isDark) EspressoLine else PaperLine
    fun ink(isDark: Boolean): Color = if (isDark) Cream else Ink
    fun muted(isDark: Boolean): Color = if (isDark) CreamMuted else InkMuted
    fun accent(isDark: Boolean): Color = if (isDark) ClayLight else Clay
}

fun voyageLightColorScheme(): ColorScheme = lightColorScheme(
    primary = QfVoyagePalette.Clay,
    onPrimary = Color(0xFFFFF8F0),
    primaryContainer = Color(0xFFF0D7C9),
    onPrimaryContainer = Color(0xFF4B2117),
    inversePrimary = QfVoyagePalette.ClayLight,
    secondary = Color(0xFF9A5C2E),
    onSecondary = Color(0xFFFFF8F0),
    secondaryContainer = Color(0xFFF4DEC6),
    onSecondaryContainer = Color(0xFF43240F),
    tertiary = QfVoyagePalette.ClayDeep,
    onTertiary = Color(0xFFFFF8F0),
    tertiaryContainer = Color(0xFFE8D2C2),
    onTertiaryContainer = Color(0xFF3E1B13),
    background = QfVoyagePalette.Paper,
    onBackground = QfVoyagePalette.Ink,
    surface = QfVoyagePalette.PaperCard,
    onSurface = QfVoyagePalette.Ink,
    surfaceVariant = Color(0xFFEADCC9),
    onSurfaceVariant = Color(0xFF6B5A49),
    surfaceTint = QfVoyagePalette.Clay,
    inverseSurface = Color(0xFF332A22),
    inverseOnSurface = Color(0xFFF8F0E5),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFFB9A18A),
    outlineVariant = QfVoyagePalette.PaperLine,
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFAF2),
    surfaceDim = Color(0xFFE8DDCE),
    surfaceContainer = Color(0xFFF8F1E6),
    surfaceContainerHigh = Color(0xFFF2E9DC),
    surfaceContainerHighest = Color(0xFFECE2D4),
    surfaceContainerLow = Color(0xFFFCF7EE),
    surfaceContainerLowest = Color(0xFFFFFBF6),
)

fun voyageDarkColorScheme(): ColorScheme = darkColorScheme(
    primary = QfVoyagePalette.ClayLight,
    onPrimary = Color(0xFF351007),
    primaryContainer = Color(0xFF5B2A1D),
    onPrimaryContainer = Color(0xFFFFDCCF),
    inversePrimary = QfVoyagePalette.Clay,
    secondary = QfVoyagePalette.Amber,
    onSecondary = Color(0xFF3A1F05),
    secondaryContainer = Color(0xFF553315),
    onSecondaryContainer = Color(0xFFFFDCB8),
    tertiary = Color(0xFFE6B79E),
    onTertiary = Color(0xFF3E1B13),
    tertiaryContainer = Color(0xFF5A2C20),
    onTertiaryContainer = Color(0xFFFFDCCF),
    background = QfVoyagePalette.Espresso,
    onBackground = QfVoyagePalette.Cream,
    surface = QfVoyagePalette.EspressoCard,
    onSurface = QfVoyagePalette.Cream,
    surfaceVariant = Color(0xFF33261E),
    onSurfaceVariant = Color(0xFFC9B7A6),
    surfaceTint = QfVoyagePalette.ClayLight,
    inverseSurface = QfVoyagePalette.Cream,
    inverseOnSurface = Color(0xFF332A22),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8D7664),
    outlineVariant = QfVoyagePalette.EspressoLine,
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF3A2E25),
    surfaceDim = Color(0xFF14100D),
    surfaceContainer = Color(0xFF1D1713),
    surfaceContainerHigh = Color(0xFF282019),
    surfaceContainerHighest = Color(0xFF33281F),
    surfaceContainerLow = Color(0xFF191310),
    surfaceContainerLowest = Color(0xFF0F0B09),
)

/** 纸面背景：纵向米纸渐层 + 两团极低透明度陶土/焦糖光斑，避免全屏纯色发闷。 */
@Composable
fun VoyageAppBackdrop(
    dark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            if (dark) Color(0xFF181310) else Color(0xFFF7F1E6),
                            QfVoyagePalette.paper(dark),
                            if (dark) Color(0xFF100D0B) else Color(0xFFEDE3D3),
                        )
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            QfVoyagePalette.accent(dark).copy(alpha = if (dark) 0.16f else 0.10f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.12f),
                        radius = size.width * 0.75f,
                    ),
                    radius = size.width * 0.75f,
                    center = Offset(size.width * 0.92f, size.height * 0.12f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            QfVoyagePalette.Amber.copy(alpha = if (dark) 0.10f else 0.07f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.05f, size.height * 0.85f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.05f, size.height * 0.85f),
                )
            }
    ) {
        Box(Modifier.fillMaxSize().background(Color.Transparent)) {
            content()
        }
    }
}
