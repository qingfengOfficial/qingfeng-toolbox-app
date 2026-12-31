package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * R125 主题令牌层：按 mochi-compose 设计规范（iOS 26.5 语义色 + G2 连续圆角 + 中性液态玻璃）
 * 重做的 iOS 与液态玻璃主题公共令牌。
 *
 * 只放令牌与纯函数，不碰业务数据与路由；其它三个主题（原生 / Google / 暖纸）不读取这里。
 */

// ───────────────────────── iOS 26.5 语义色板 ─────────────────────────

@Immutable
data class QfIosPalette(
    val red: Color,
    val orange: Color,
    val yellow: Color,
    val green: Color,
    val mint: Color,
    val teal: Color,
    val cyan: Color,
    val blue: Color,
    val indigo: Color,
    val purple: Color,
    val pink: Color,
    val brown: Color,
    val gray: Color,
    val gray2: Color,
    val gray3: Color,
    val gray4: Color,
    val gray5: Color,
    val gray6: Color,
    val tint: Color,
    val link: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val quaternaryLabel: Color,
    val placeholderText: Color,
    val separator: Color,
    val opaqueSeparator: Color,
    val background: Color,
    val secondaryBackground: Color,
    val tertiaryBackground: Color,
    val groupedBackground: Color,
    val secondaryGroupedBackground: Color,
    val tertiaryGroupedBackground: Color,
    val fill: Color,
    val secondaryFill: Color,
    val tertiaryFill: Color,
    val quaternaryFill: Color,
    val switchOff: Color,
)

private val QfIosLightPalette = QfIosPalette(
    red = Color(0xFFFF383C),
    orange = Color(0xFFFF8D28),
    yellow = Color(0xFFFFCC00),
    green = Color(0xFF34C759),
    mint = Color(0xFF00C8B3),
    teal = Color(0xFF00C3D0),
    cyan = Color(0xFF00C0E8),
    blue = Color(0xFF0088FF),
    indigo = Color(0xFF6155F5),
    purple = Color(0xFFCB30E0),
    pink = Color(0xFFFF2D55),
    brown = Color(0xFFAC7F5E),
    gray = Color(0xFF8E8E93),
    gray2 = Color(0xFFAEAEB2),
    gray3 = Color(0xFFC7C7CC),
    gray4 = Color(0xFFD1D1D6),
    gray5 = Color(0xFFE5E5EA),
    gray6 = Color(0xFFF2F2F7),
    tint = Color(0xFF0088FF),
    link = Color(0xFF007AFF),
    label = Color(0xFF000000),
    secondaryLabel = Color(0x993C3C43),
    tertiaryLabel = Color(0x4C3C3C43),
    quaternaryLabel = Color(0x2D3C3C43),
    placeholderText = Color(0x4C3C3C43),
    separator = Color(0x1F3C3C43),
    opaqueSeparator = Color(0xFFC6C6C8),
    background = Color(0xFFFFFFFF),
    secondaryBackground = Color(0xFFF2F2F7),
    tertiaryBackground = Color(0xFFFFFFFF),
    groupedBackground = Color(0xFFF2F2F7),
    secondaryGroupedBackground = Color(0xFFFFFFFF),
    tertiaryGroupedBackground = Color(0xFFF2F2F7),
    fill = Color(0x33787880),
    secondaryFill = Color(0x29787880),
    tertiaryFill = Color(0x1F767680),
    quaternaryFill = Color(0x14747480),
    switchOff = Color(0xFFE9E9EA),
)

private val QfIosDarkPalette = QfIosPalette(
    red = Color(0xFFFF4245),
    orange = Color(0xFFFF9230),
    yellow = Color(0xFFFFD600),
    green = Color(0xFF30D158),
    mint = Color(0xFF00DAC3),
    teal = Color(0xFF00D2E0),
    cyan = Color(0xFF3CD3FE),
    blue = Color(0xFF0091FF),
    indigo = Color(0xFF6D7CFF),
    purple = Color(0xFFDB34F2),
    pink = Color(0xFFFF375F),
    brown = Color(0xFFB78A66),
    gray = Color(0xFF8E8E93),
    gray2 = Color(0xFF636366),
    gray3 = Color(0xFF48484A),
    gray4 = Color(0xFF3A3A3C),
    gray5 = Color(0xFF2C2C2E),
    gray6 = Color(0xFF1C1C1E),
    tint = Color(0xFF0091FF),
    link = Color(0xFF0984FF),
    label = Color(0xFFFFFFFF),
    secondaryLabel = Color(0x99EBEBF5),
    tertiaryLabel = Color(0x4CEBEBF5),
    quaternaryLabel = Color(0x28EBEBF5),
    placeholderText = Color(0x4CEBEBF5),
    separator = Color(0x80545458),
    opaqueSeparator = Color(0xFF38383A),
    background = Color(0xFF000000),
    secondaryBackground = Color(0xFF1C1C1E),
    tertiaryBackground = Color(0xFF2C2C2E),
    groupedBackground = Color(0xFF000000),
    secondaryGroupedBackground = Color(0xFF1C1C1E),
    tertiaryGroupedBackground = Color(0xFF2C2C2E),
    fill = Color(0x5C787880),
    secondaryFill = Color(0x52787880),
    tertiaryFill = Color(0x3D767680),
    quaternaryFill = Color(0x2E767680),
    switchOff = Color(0xFF39393D),
)

fun qfIosPalette(dark: Boolean): QfIosPalette = if (dark) QfIosDarkPalette else QfIosLightPalette

/** 业务组件需要系统红/绿/蓝等原始语义色时从这里取，避免各自硬编码。 */
val LocalQfIosPalette = staticCompositionLocalOf { QfIosLightPalette }

/** iOS 主题的 Material 角色映射：primary=tint、background=grouped、surface=分组卡片、outline=opaqueSeparator。 */
fun qfIosColorScheme(dark: Boolean): ColorScheme {
    val p = qfIosPalette(dark)
    // 显式列出每个角色，避免两套 builder 的参数顺序漂移。
    if (dark) {
        return darkColorScheme(
            primary = p.tint,
            onPrimary = Color.White,
            primaryContainer = p.secondaryFill,
            onPrimaryContainer = p.label,
            inversePrimary = p.link,
            secondary = p.gray,
            onSecondary = Color.White,
            secondaryContainer = p.secondaryFill,
            onSecondaryContainer = p.label,
            tertiary = p.indigo,
            onTertiary = Color.White,
            tertiaryContainer = p.tertiaryFill,
            onTertiaryContainer = p.label,
            background = p.groupedBackground,
            onBackground = p.label,
            // 应用内卡片与列表大量直接使用 surface：映射到分组卡片色（深色 #1C1C1E），
            // 画布（background）保持纯黑，形成 iOS 分组列表的白卡/深卡层级。
            surface = p.secondaryGroupedBackground,
            onSurface = p.label,
            surfaceVariant = p.secondaryBackground,
            onSurfaceVariant = p.secondaryLabel,
            surfaceTint = Color.Transparent,
            surfaceBright = p.gray4,
            surfaceDim = p.background,
            surfaceContainerLowest = p.groupedBackground,
            surfaceContainerLow = p.secondaryGroupedBackground,
            surfaceContainer = p.secondaryGroupedBackground,
            surfaceContainerHigh = p.tertiaryBackground,
            surfaceContainerHighest = p.gray4,
            inverseSurface = p.secondaryGroupedBackground,
            inverseOnSurface = p.label,
            error = p.red,
            onError = Color.White,
            errorContainer = p.secondaryFill,
            onErrorContainer = p.red,
            outline = p.opaqueSeparator,
            outlineVariant = p.separator,
            scrim = Color.Black,
        )
    }
    return lightColorScheme(
        primary = p.tint,
        onPrimary = Color.White,
        primaryContainer = p.secondaryFill,
        onPrimaryContainer = p.label,
        inversePrimary = p.tint,
        secondary = p.gray,
        onSecondary = Color.White,
        secondaryContainer = p.secondaryFill,
        onSecondaryContainer = p.label,
        tertiary = p.indigo,
        onTertiary = Color.White,
        tertiaryContainer = p.tertiaryFill,
        onTertiaryContainer = p.label,
        background = p.groupedBackground,
        onBackground = p.label,
        surface = p.secondaryGroupedBackground,
        onSurface = p.label,
        surfaceVariant = p.secondaryBackground,
        onSurfaceVariant = p.secondaryLabel,
        surfaceTint = Color.Transparent,
        surfaceBright = p.tertiaryBackground,
        surfaceDim = p.gray5,
        surfaceContainerLowest = p.secondaryGroupedBackground,
        surfaceContainerLow = p.background,
        surfaceContainer = p.groupedBackground,
        surfaceContainerHigh = p.tertiaryGroupedBackground,
        surfaceContainerHighest = p.gray5,
        inverseSurface = p.secondaryGroupedBackground,
        inverseOnSurface = p.label,
        error = p.red,
        onError = Color.White,
        errorContainer = Color(0xFFFFE5E3),
        onErrorContainer = p.red,
        outline = p.opaqueSeparator,
        outlineVariant = p.separator,
        scrim = Color.Black,
    )
}

// ───────────────────────── 玻璃主题：中性分组色板 ─────────────────────────

private fun glassSeedBlend(a: Color, b: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = 1f,
    )
}

/**
 * 液态玻璃主题的 Material 角色映射：玻璃表面本身保持中性，只把用户强调色留给主按钮/选中态。
 * 浅色：分组画布 #F2F2F7 + 白卡；深色：纯黑画布 + #1C1C1E 卡片。
 */
fun qfGlassColorScheme(
    seed: Color,
    dark: Boolean,
    amoled: Boolean,
    scheme: QfGlassScheme = QfGlassScheme.FROSTED,
): ColorScheme {
    val primary = if (dark) glassSeedBlend(seed, Color.White, 0.28f) else seed
    val primaryContainer = if (dark) glassSeedBlend(seed, Color.Black, 0.42f) else glassSeedBlend(seed, Color.White, 0.80f)
    val onPrimaryContainer = if (dark) Color(0xFFF7FBFF) else glassSeedBlend(seed, Color.Black, 0.66f)
    val secondary = if (dark) glassSeedBlend(seed, Color.White, 0.36f) else glassSeedBlend(seed, Color(0xFF6750A4), 0.42f)
    val secondaryContainer = if (dark) glassSeedBlend(seed, Color.Black, 0.42f) else glassSeedBlend(seed, Color.White, 0.82f)
    val onSecondaryContainer = if (dark) Color(0xFFF2F7FF) else glassSeedBlend(seed, Color.Black, 0.70f)
    val tertiary = if (dark) glassSeedBlend(glassSeedBlend(seed, Color(0xFF6EE7B7), 0.35f), Color.White, 0.15f)
    else glassSeedBlend(seed, Color(0xFF006C4C), 0.45f)
    val tertiaryContainer = if (dark) glassSeedBlend(seed, Color.Black, 0.36f) else glassSeedBlend(seed, Color.White, 0.80f)
    val onTertiaryContainer = if (dark) Color(0xFFF0FFF8) else glassSeedBlend(seed, Color.Black, 0.72f)
    // 玻璃主题：画布透明，由 LiquidGlassBackdrop 的环境渐变/壁纸承担底色；
    // 所有 Material 表面色自带半透明，Mochi/Material 组件无需逐个改写就能透出背景。
    val schemeSpec = qfGlassSchemeSpec(scheme, dark)
    val regularAlpha = if (dark) schemeSpec.alphaRegularDark else schemeSpec.alphaRegularLight
    val surfaceAlpha = (regularAlpha * 0.78f + 0.14f).coerceIn(0.42f, 0.88f)
    val canvas = Color.Transparent
    val cardBase = if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    val raisedBase = if (dark) Color(0xFF2C2C2E) else Color(0xFFFFFFFF)
    val variantBase = if (dark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
    val card = cardBase.copy(alpha = surfaceAlpha)
    val raised = raisedBase.copy(alpha = (surfaceAlpha + 0.08f).coerceAtMost(0.94f))
    val variant = variantBase.copy(alpha = (surfaceAlpha + 0.04f).coerceAtMost(0.92f))
    val containerLow = cardBase.copy(alpha = (surfaceAlpha - 0.05f).coerceAtLeast(0.28f))
    val containerLowest = cardBase.copy(alpha = (surfaceAlpha - 0.08f).coerceAtLeast(0.24f))
    val onCanvas = if (dark) Color(0xFFFFFFFF) else Color(0xFF1C1C1E)
    val onVariant = if (dark) Color(0xFFAEAEB2) else Color(0xFF6C6C70)
    val outline = (if (dark) Color(0xFF9A9AA0) else Color(0xFF6C6C70)).copy(alpha = 0.72f)
    val outlineVariant = (if (dark) Color(0xFF63636A) else Color(0xFF8E8E93)).copy(alpha = 0.42f)
    if (dark) {
        return darkColorScheme(
            primary = primary,
            onPrimary = glassSeedBlend(primary, Color.Black, 0.74f),
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            inversePrimary = primary,
            secondary = secondary,
            onSecondary = glassSeedBlend(secondary, Color.Black, 0.76f),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = Color(0xFF062E24),
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = canvas,
            onBackground = onCanvas,
            surface = card,
            onSurface = onCanvas,
            surfaceVariant = variant,
            onSurfaceVariant = onVariant,
            surfaceTint = Color.Transparent,
            surfaceBright = Color(0xFF3A3A3C).copy(alpha = (surfaceAlpha + 0.12f).coerceAtMost(0.96f)),
            surfaceDim = card,
            surfaceContainerLowest = containerLowest,
            surfaceContainerLow = containerLow,
            surfaceContainer = card,
            surfaceContainerHigh = raised,
            surfaceContainerHighest = Color(0xFF3A3A3C).copy(alpha = (surfaceAlpha + 0.14f).coerceAtMost(0.96f)),
            inverseSurface = Color(0xFFF2F2F7),
            inverseOnSurface = Color(0xFF1C1C1E),
            error = Color(0xFFFF453A),
            onError = Color.White,
            errorContainer = Color(0xFF5A1A16),
            onErrorContainer = Color(0xFFFFDAD6),
            outline = outline,
            outlineVariant = outlineVariant,
            scrim = Color.Black,
        )
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = primary,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = Color.White,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = canvas,
        onBackground = onCanvas,
        surface = card,
        onSurface = onCanvas,
        surfaceVariant = variant,
        onSurfaceVariant = onVariant,
        surfaceTint = Color.Transparent,
        surfaceBright = raised,
        surfaceDim = Color(0xFFE5E5EA).copy(alpha = (surfaceAlpha + 0.06f).coerceAtMost(0.94f)),
        surfaceContainerLowest = containerLowest,
        surfaceContainerLow = containerLow,
        surfaceContainer = card,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = Color(0xFFE5E5EA).copy(alpha = (surfaceAlpha + 0.14f).coerceAtMost(0.94f)),
        inverseSurface = Color(0xFF1C1C1E),
        inverseOnSurface = Color(0xFFF2F2F7),
        error = Color(0xFFFF3B30),
        onError = Color.White,
        errorContainer = Color(0xFFFFE5E3),
        onErrorContainer = Color(0xFF410002),
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = Color.Black,
    )
}

// ───────────────────────── G2 连续圆角 Shape ─────────────────────────

/**
 * 连续曲率圆角矩形（自写贝塞尔近似 G2）：直线边先以 1.28r 的过渡段平滑接入曲线，
 * 控制柄落在 0.45 × 过渡段处，避免普通 RoundedCornerShape 在切点处曲率突变。
 * [topOnly] / [bottomOnly] 用于底部面板只圆顶部两角。
 */
class QfContinuousShape(
    private val radius: Dp,
    private val topOnly: Boolean = false,
    private val bottomOnly: Boolean = false,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        val raw = with(density) { radius.toPx() }
        val halfMin = min(w, h) * 0.5f
        val r = raw.coerceIn(0f, halfMin)
        if (r <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        // 过渡段长度 k：圆角越大越接近半圆；限制在短边一半以内，保证凹凸方向正确。
        val k = (r * 1.28f).coerceAtMost(halfMin)
        val handle = k * 0.45f
        val tl = if (bottomOnly) 0f else k
        val tr = if (bottomOnly) 0f else k
        val br = if (topOnly) 0f else k
        val bl = if (topOnly) 0f else k
        val path = Path().apply {
            moveTo(tl, 0f)
            if (tr > 0f) {
                lineTo(w - tr, 0f)
                cubicTo(w - tr + handle, 0f, w, tr - handle, w, tr)
            } else {
                lineTo(w, 0f)
            }
            if (br > 0f) {
                lineTo(w, h - br)
                cubicTo(w, h - br + handle, w - br + handle, h, w - br, h)
            } else {
                lineTo(w, h)
            }
            if (bl > 0f) {
                lineTo(bl, h)
                cubicTo(bl - handle, h, 0f, h - bl + handle, 0f, h - bl)
            } else {
                lineTo(0f, h)
            }
            if (tl > 0f) {
                lineTo(0f, tl)
                cubicTo(0f, tl - handle, tl - handle, 0f, tl, 0f)
            } else {
                lineTo(0f, 0f)
            }
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean = other is QfContinuousShape &&
        other.radius == radius && other.topOnly == topOnly && other.bottomOnly == bottomOnly

    override fun hashCode(): Int = ((radius.hashCode() * 31 + topOnly.hashCode()) * 31) + bottomOnly.hashCode()
}

/** 常用连续圆角形状：分组列表 26dp、卡片/弹窗 28dp、面板 32dp（仅顶部）。 */
object QfShapes26 {
    val section: Shape = QfContinuousShape(26.dp)
    val card: Shape = QfContinuousShape(28.dp)
    val control: Shape = QfContinuousShape(14.dp)
    val small: Shape = QfContinuousShape(10.dp)
    val dialog: Shape = QfContinuousShape(28.dp)
    val panelTop: Shape = QfContinuousShape(32.dp, topOnly = true)
    val capsule: Shape = RoundedCornerShape(50)
}

/** iOS 分组列表尺寸（mochi ListDefaults / iOS 26 UIKit 对照表）。 */
object QfIosListMetrics {
    val rowMinHeight = 52.dp
    val rowVerticalPadding = 15.dp
    val textPadding = 16.dp
    val sectionCorner = 26.dp
    val cardCorner = 28.dp
    val panelCorner = 32.dp
    val sectionSpacing = 28.dp
    val headerGap = 10.dp
    val footerGap = 8.dp
    val supportingTextGap = 4.dp
    val iconTileSize = 28.dp
    val iconTileGap = 15.dp
}

// ───────────────────────── 液态玻璃方案与三档材质 ─────────────────────────

enum class QfGlassGrade { REGULAR, THICK, FROSTED }

data class QfGlassSpec(
    val grade: QfGlassGrade,
    val blurRadius: Dp,
    val surfaceAlpha: Float,
    val highlightAlpha: Float,
    val hairlineAlpha: Float,
    val shadowElevation: Dp,
)

enum class QfGlassScheme(val id: String, val label: String, val subtitle: String) {
    CLEAR("clear", "清透玻璃", "低遮盖 · 通透水光 · 强模糊"),
    FROSTED("frosted", "雾面玻璃", "乳白磨砂 · 柔和漫反射 · 全局毛玻璃"),
    LIQUID("liquid", "液态水光", "流动彩晕 · 强高光折射 · 通透厚玻璃"),
    DEEP("deep", "深雾厚玻璃", "高遮盖 · 极强模糊 · 沉稳耐看");

    companion object {
        const val DEFAULT_ID = "frosted"
        fun fromId(id: String?): QfGlassScheme = entries.firstOrNull { it.id == id } ?: FROSTED
    }
}

/** 单个液态玻璃方案在不同深浅模式下的材质与环境参数。 */
data class QfGlassSchemeSpec(
    val baseBlurDp: Float,
    val alphaRegularLight: Float,
    val alphaRegularDark: Float,
    val highlightLight: Float,
    val highlightDark: Float,
    val borderLight: Float,
    val borderDark: Float,
    val noiseFactor: Float,
    val accentTintAlpha: Float,
    val shadowDp: Float,
    val ambientAlpha: Float,
    val canvasLight: Long,
    val canvasDark: Long,
    val blobsLight: List<Long>,
    val blobsDark: List<Long>,
)

fun qfGlassSchemeSpec(scheme: QfGlassScheme, dark: Boolean): QfGlassSchemeSpec = when (scheme) {
    QfGlassScheme.CLEAR -> QfGlassSchemeSpec(
        baseBlurDp = 20f,
        alphaRegularLight = 0.34f, alphaRegularDark = 0.32f,
        highlightLight = 0.58f, highlightDark = 0.30f,
        borderLight = 0.62f, borderDark = 0.38f,
        noiseFactor = 0.015f, accentTintAlpha = 0.08f, shadowDp = 12f, ambientAlpha = 0.62f,
        canvasLight = 0xFFEAF3FF, canvasDark = 0xFF07101E,
        blobsLight = listOf(0xFF7FB8FF, 0xFF8BE8E0, 0xFFD9C2FF),
        blobsDark = listOf(0xFF2F6BFF, 0xFF17B8C9, 0xFF7A5CFF),
    )
    QfGlassScheme.FROSTED -> QfGlassSchemeSpec(
        baseBlurDp = 34f,
        alphaRegularLight = 0.70f, alphaRegularDark = 0.68f,
        highlightLight = 0.32f, highlightDark = 0.16f,
        borderLight = 0.42f, borderDark = 0.20f,
        noiseFactor = 0.13f, accentTintAlpha = 0.025f, shadowDp = 8f, ambientAlpha = 0.46f,
        canvasLight = 0xFFEEF2F7, canvasDark = 0xFF0C0E14,
        blobsLight = listOf(0xFFA9C7E8, 0xFFBFE3D2, 0xFFD7CCF0),
        blobsDark = listOf(0xFF46658F, 0xFF3E7C6D, 0xFF6A5A9C),
    )
    QfGlassScheme.LIQUID -> QfGlassSchemeSpec(
        baseBlurDp = 26f,
        alphaRegularLight = 0.44f, alphaRegularDark = 0.42f,
        highlightLight = 0.72f, highlightDark = 0.42f,
        borderLight = 0.72f, borderDark = 0.48f,
        noiseFactor = 0.025f, accentTintAlpha = 0.14f, shadowDp = 12f, ambientAlpha = 0.85f,
        canvasLight = 0xFFE6F0FF, canvasDark = 0xFF08051A,
        blobsLight = listOf(0xFF6FB4FF, 0xFFB38CFF, 0xFFFF9ECF),
        blobsDark = listOf(0xFF2A72FF, 0xFF9B4DFF, 0xFFFF4FA3),
    )
    QfGlassScheme.DEEP -> QfGlassSchemeSpec(
        baseBlurDp = 52f,
        alphaRegularLight = 0.82f, alphaRegularDark = 0.80f,
        highlightLight = 0.22f, highlightDark = 0.10f,
        borderLight = 0.30f, borderDark = 0.14f,
        noiseFactor = 0.09f, accentTintAlpha = 0.015f, shadowDp = 10f, ambientAlpha = 0.38f,
        canvasLight = 0xFFE9EDF5, canvasDark = 0xFF06070B,
        blobsLight = listOf(0xFF94A7C4, 0xFFA8C9D9, 0xFFB9B2E0),
        blobsDark = listOf(0xFF243B66, 0xFF254E5C, 0xFF473A78),
    )
}

/** 玻璃底层中性面色：浅色用白、深色用抬升灰 #1C1C1E（不使用品牌色染底）。 */
fun qfGlassBaseColor(dark: Boolean): Color = if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)

/** 玻璃描边高光色（顶部亮、底部弱），随当前玻璃方案变化。 */
@androidx.compose.runtime.Composable
fun qfGlassHairlineColor(grade: QfGlassGrade, dark: Boolean): Color =
    Color.White.copy(alpha = qfGlassSpec(grade).hairlineAlpha)

/**
 * 按档位、当前玻璃方案与用户玻璃强度（0.6–1.4）解析玻璃参数：
 * - Regular：栏、胶囊导航、正文毛玻璃卡片
 * - Thick：弹窗、菜单、面板
 * - Frosted：均匀毛玻璃（偏好磨砂）
 */
@androidx.compose.runtime.Composable
fun qfGlassSpec(grade: QfGlassGrade = QfGlassGrade.REGULAR): QfGlassSpec {
    val dark = LocalThemeDark.current
    val strength = LocalGlassStrength.current.coerceIn(0.6f, 1.4f)
    val scheme = qfGlassSchemeSpec(LocalGlassScheme.current, dark)
    val regularAlpha = if (dark) scheme.alphaRegularDark else scheme.alphaRegularLight
    val baseBlur = when (grade) {
        QfGlassGrade.REGULAR -> scheme.baseBlurDp
        QfGlassGrade.THICK -> scheme.baseBlurDp * 1.3f
        QfGlassGrade.FROSTED -> scheme.baseBlurDp * 1.5f
    }
    val baseAlpha = when (grade) {
        QfGlassGrade.REGULAR -> regularAlpha
        QfGlassGrade.THICK -> (regularAlpha + 0.14f).coerceAtMost(0.92f)
        QfGlassGrade.FROSTED -> (regularAlpha + 0.18f).coerceAtMost(0.95f)
    }
    val alpha = (baseAlpha + (strength - 1f) * 0.22f).coerceIn(0.20f, 0.96f)
    val baseHighlight = if (dark) scheme.highlightDark else scheme.highlightLight
    val highlight = when (grade) {
        QfGlassGrade.REGULAR -> baseHighlight
        QfGlassGrade.THICK -> baseHighlight * 0.75f
        QfGlassGrade.FROSTED -> baseHighlight * 0.85f
    }.coerceIn(0f, 0.82f)
    val baseBorder = if (dark) scheme.borderDark else scheme.borderLight
    val hairline = when (grade) {
        QfGlassGrade.REGULAR -> baseBorder
        QfGlassGrade.THICK -> baseBorder * 0.75f
        QfGlassGrade.FROSTED -> baseBorder * 0.90f
    }.coerceIn(0f, 0.82f)
    val shadow = when (grade) {
        QfGlassGrade.REGULAR -> scheme.shadowDp
        QfGlassGrade.THICK -> scheme.shadowDp * 1.4f
        QfGlassGrade.FROSTED -> scheme.shadowDp * 0.9f
    }
    return QfGlassSpec(
        grade = grade,
        blurRadius = (baseBlur * strength).coerceIn(6f, 96f).dp,
        surfaceAlpha = alpha,
        highlightAlpha = highlight,
        hairlineAlpha = hairline,
        shadowElevation = (shadow * (0.7f + 0.3f * strength)).dp,
    )
}
