package com.toolbox.allinone.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource

/** Resource-backed shared spacing tokens. Change res/values/dimens.xml to tune the app. */
object QfSpacing {
    val xxs: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_space_2xs)
    val xs: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_space_xs)
    val sm: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_space_sm)
    val md: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_space_md)
    val lg: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_space_lg)
    val xl: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_space_xl)
    val xxl: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_space_2xl)
    val pageHorizontal: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_page_horizontal_padding)
    val pageVertical: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_page_vertical_padding)
    val cardPadding: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_card_inner_padding)
    val cardGap: Dp @Composable get() = dimensionResource(com.toolbox.allinone.R.dimen.qf_card_gap)
}

/** Resource-backed shape tokens; feature-specific cards may override these when their visual language requires it. */
/** Popup corner radius is provided by ToolboxTheme and mirrors MaterialTheme.shapes.extraLarge. */
val LocalQfPopupCorner = staticCompositionLocalOf { 24.dp }

/** Theme-level radius scale. MaterialTheme.shapes and QfShape are generated from the same values. */
data class QfShapeScale(
    val extraSmall: Dp,
    val small: Dp,
    val medium: Dp,
    val large: Dp,
    val extraLarge: Dp,
    val capsule: Dp = 50.dp,
)

val LocalQfShapeScale = staticCompositionLocalOf {
    QfShapeScale(10.dp, 12.dp, 16.dp, 20.dp, 28.dp)
}

/** Shared popup container rules: dialogs and bottom sheets use the same theme-aware corner radius. */
object QfPopupDefaults {
    val dialogShape: Shape @Composable get() = when (LocalThemeStyle.current) {
        // R125 参考规范：iOS 26 弹窗/警告框 28dp、底部面板顶部 32dp 连续圆角；
        // 液态玻璃弹窗与面板同样走连续圆角（弹窗用 Thick 玻璃）。
        ThemeStyle.IOS, ThemeStyle.GLASS -> QfShapes26.dialog
        else -> RoundedCornerShape(LocalQfPopupCorner.current)
    }
    val sheetShape: Shape @Composable get() = when (LocalThemeStyle.current) {
        ThemeStyle.IOS, ThemeStyle.GLASS -> QfShapes26.panelTop
        else -> RoundedCornerShape(
            topStart = LocalQfPopupCorner.current,
            topEnd = LocalQfPopupCorner.current
        )
    }

    /** 侧滑面板（音乐队列等）：只圆屏幕内侧的左两角，iOS/玻璃用 28dp 面板圆角。 */
    val sideSheetShape: Shape @Composable get() = when (LocalThemeStyle.current) {
        ThemeStyle.IOS, ThemeStyle.GLASS -> RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
        else -> RoundedCornerShape(
            topStart = LocalQfPopupCorner.current,
            bottomStart = LocalQfPopupCorner.current
        )
    }
}

/** iOS / 玻璃主题用自写 G2 连续圆角；原生 / Google / 暖纸保持原 Material 圆角不动。 */
@Composable
private fun qfShapeFor(dp: Dp): Shape = when (LocalThemeStyle.current) {
    ThemeStyle.IOS, ThemeStyle.GLASS -> QfContinuousShape(dp)
    else -> RoundedCornerShape(dp)
}

object QfShape {
    val extraSmall: Shape @Composable get() = qfShapeFor(LocalQfShapeScale.current.extraSmall)
    val small: Shape @Composable get() = qfShapeFor(LocalQfShapeScale.current.small)
    val medium: Shape @Composable get() = qfShapeFor(LocalQfShapeScale.current.medium)
    val large: Shape @Composable get() = qfShapeFor(LocalQfShapeScale.current.large)
    val xLarge: Shape @Composable get() = qfShapeFor(LocalQfShapeScale.current.extraLarge)
    val capsule: Shape @Composable get() = RoundedCornerShape(LocalQfShapeScale.current.capsule)
}

/**
 * Card language that is intentionally more than color:
 * - GLASS: translucent surface + white rim + deep shadow + large radius
 * - IOS: grouped flat surface + hairline + small shadow + medium radius
 * - 参考实现: paper card + clay rule + no shadow + tight radius
 * - NATIVE: solid surface + quiet outline + low shadow
 */
object QfCardDefaults {
    val shape: Shape @Composable get() = when (LocalThemeStyle.current) {
        // R125：iOS 分组列表卡片 26dp 连续圆角；液态玻璃主题正文卡片改为实色分组卡（28dp）。
        ThemeStyle.IOS -> QfShapes26.section
        ThemeStyle.GLASS -> QfShapes26.card
        else -> QfShape.large
    }

    val surfaceAlpha: Float @Composable get() = when (LocalThemeStyle.current) {
        // 液态玻璃：正文卡片也走方案化半透明毛玻璃。
        ThemeStyle.GLASS -> qfGlassSpec(QfGlassGrade.REGULAR).surfaceAlpha
        ThemeStyle.VOYAGE -> 0.985f
        ThemeStyle.GOOGLE -> 1f
        else -> 1f
    }

    /** 正文卡片无装饰描边；透明描边保留字段以兼容既有调用方。 */
    val border: BorderStroke @Composable get() = when (LocalThemeStyle.current) {
        ThemeStyle.GLASS -> BorderStroke(0.75.dp, Color.White.copy(alpha = qfGlassSpec(QfGlassGrade.REGULAR).hairlineAlpha))
        ThemeStyle.IOS -> BorderStroke(0.5.dp, Color.Transparent)
        ThemeStyle.VOYAGE -> BorderStroke(1.dp, QfVoyagePalette.line(LocalThemeDark.current).copy(alpha = 0.92f))
        ThemeStyle.GOOGLE -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
        ThemeStyle.NATIVE -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
    }

    val shadow: Dp @Composable get() = when (LocalThemeStyle.current) {
        // 正文卡片与列表行无阴影；阴影只给浮层（栏、弹窗、开关拇指）。
        ThemeStyle.GLASS -> 0.dp
        ThemeStyle.IOS -> 0.dp
        ThemeStyle.VOYAGE -> 0.dp
        ThemeStyle.GOOGLE -> 0.dp
        ThemeStyle.NATIVE -> 2.dp
    }

    val tintAlpha: Float @Composable get() = when (LocalThemeStyle.current) {
        ThemeStyle.GLASS -> 0f
        ThemeStyle.IOS -> 0f
        ThemeStyle.VOYAGE -> 0.028f
        ThemeStyle.GOOGLE -> 0f
        ThemeStyle.NATIVE -> 0.035f
    }
}

/** Preview tokens used by Settings / Theme Studio, so a style card shows shape and material, not only color. */
data class QfStylePreview(
    val backdrop: Color,
    val surface: Color,
    val border: Color,
    val shape: Shape,
    val shadow: Dp,
    val accent: Color,
    val fontFamily: FontFamily,
    val shapeLabel: String,
)

@Composable
fun qfStylePreview(style: String): QfStylePreview {
    val dark = LocalThemeDark.current
    val glassSpec = qfGlassSpec(QfGlassGrade.REGULAR)
    val glassScheme = LocalGlassScheme.current
    val glassSchemeSpec = qfGlassSchemeSpec(glassScheme, dark)
    return when (style) {
        "glass" -> QfStylePreview(
            backdrop = Color(if (dark) glassSchemeSpec.canvasDark else glassSchemeSpec.canvasLight),
            surface = qfGlassBaseColor(dark).copy(alpha = glassSpec.surfaceAlpha),
            border = Color.White.copy(alpha = glassSpec.hairlineAlpha),
            shape = QfShapes26.card,
            shadow = 0.dp,
            accent = MaterialTheme.colorScheme.primary,
            fontFamily = FontFamily.SansSerif,
            shapeLabel = "全局毛玻璃 · ${glassScheme.label} · 28dp",
        )
        "ios" -> QfStylePreview(
            backdrop = if (dark) Color(0xFF000000) else Color(0xFFF2F2F7),
            surface = if (dark) Color(0xFF1C1C1E) else Color.White,
            border = Color.Transparent,
            shape = QfShapes26.section,
            shadow = 0.dp,
            accent = if (dark) Color(0xFF0091FF) else Color(0xFF0088FF),
            fontFamily = FontFamily.SansSerif,
            shapeLabel = "分组卡片 · 26dp 连续圆角",
        )
        "voyage" -> QfStylePreview(
            backdrop = QfVoyagePalette.paper(dark),
            surface = QfVoyagePalette.card(dark),
            border = QfVoyagePalette.line(dark),
            shape = RoundedCornerShape(14.dp),
            shadow = 0.dp,
            accent = QfVoyagePalette.accent(dark),
            fontFamily = FontFamily.Serif,
            shapeLabel = "米纸衬线 · 14dp 小圆角",
        )
        "google" -> QfStylePreview(
            backdrop = if (dark) Color(0xFF211F26) else Color(0xFFF3EDF7),
            surface = if (dark) Color(0xFF1C1B1F) else Color(0xFFFFFBFE),
            border = if (dark) Color(0xFF49454F) else Color(0xFFCAC4D0),
            shape = RoundedCornerShape(16.dp),
            shadow = 0.dp,
            accent = if (dark) Color(0xFFD0BCFF) else Color(0xFF6750A4),
            fontFamily = FontFamily.SansSerif,
            shapeLabel = "色调表面 · 16dp 卡片",
        )
        else -> QfStylePreview(
            backdrop = MaterialTheme.colorScheme.surfaceVariant,
            surface = MaterialTheme.colorScheme.surface,
            border = MaterialTheme.colorScheme.outlineVariant,
            shape = RoundedCornerShape(20.dp),
            shadow = 2.dp,
            accent = MaterialTheme.colorScheme.primary,
            fontFamily = FontFamily.SansSerif,
            shapeLabel = "实色卡片 · 20dp 圆角",
        )
    }
}

object QfMotion {
    const val pressScale = 0.975f
    const val navSelectedScale = 1f
    const val navUnselectedScale = 0.965f

    @Composable fun pressDuration() = integerResource(com.toolbox.allinone.R.integer.qf_press_ms)
    @Composable fun enterDuration() = integerResource(com.toolbox.allinone.R.integer.qf_item_enter_ms)
}

@Composable
fun QfSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val motionEnabled = com.toolbox.allinone.ui.theme.LocalMotionEnabled.current
    val motion = qfMotionLanguage()
    val feel = com.toolbox.allinone.feel.rememberFeelConfig()
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val liftPx = with(density) { motion.pressLift.toPx() }
    // R126：按压改 mochi PressDown / PressRelease 弹簧（0.96 缩放仍由 FeelSpec 统一），
    // 关闭动效时缩放与抬升都直接 snap 到静止值，避免隐藏动画仍在逐帧驱动。
    val pressSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float> = if (motionEnabled) {
        QfMochiMotion.spec(
            if (pressed) QfSpringToken.PressDown else QfSpringToken.PressRelease,
            LocalMotionScale.current,
        )
    } else {
        snap()
    }
    val scale by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) feel.pressScale() else 1f,
        animationSpec = pressSpec,
        label = "qfSurfaceScale"
    )
    val lift by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) -liftPx else 0f,
        animationSpec = pressSpec,
        label = "qfSurfaceLift"
    )
    val pressOverlay by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) 1f else 0f,
        animationSpec = if (motionEnabled) androidx.compose.animation.core.tween(120) else snap(),
        label = "qfSurfacePressOverlay"
    )
    val clickable = if (onClick != null) {
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = lift
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    } else Modifier
    val tintAlpha = QfCardDefaults.tintAlpha
    val sheenAlpha = when (LocalThemeStyle.current) {
        // R125：iOS 与玻璃的正文卡片都是实色分组表面，不加装饰性高光渐变。
        ThemeStyle.GLASS, ThemeStyle.IOS, ThemeStyle.VOYAGE -> 0f
        else -> if (LocalThemeDark.current) 0.04f else 0.16f
    }
    if (LocalThemeStyle.current == ThemeStyle.GLASS) {
        // 液态玻璃：正文卡片全部走 Haze 方案化毛玻璃（真模糊 + 染色 + 高光 + 细描边）。
        QfHazeGlassSurface(
            modifier = modifier.then(clickable),
            shape = QfCardDefaults.shape,
        ) {
            Box(Modifier.fillMaxWidth()) {
                if (onClick != null && pressOverlay > 0.01f) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.055f * pressOverlay)
                            )
                    )
                }
                Box(content = content)
            }
        }
    } else {
        androidx.compose.material3.Surface(
            modifier = modifier.then(clickable),
            shape = QfCardDefaults.shape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = QfCardDefaults.surfaceAlpha),
            border = QfCardDefaults.border,
            tonalElevation = 0.dp,
            shadowElevation = QfCardDefaults.shadow
        ) {
            Box(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = tintAlpha),
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = tintAlpha * 0.55f)
                                )
                            )
                        )
                )
                // 顶部柔光：让卡片从“平涂色块”变成有光照方向的轻量分层，不改变任何前景对比度。
                if (sheenAlpha > 0.01f) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.White.copy(alpha = sheenAlpha), Color.Transparent),
                                    startY = 0f,
                                    endY = 120f
                                )
                            )
                    )
                }
                if (onClick != null && pressOverlay > 0.01f) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.055f * pressOverlay)
                            )
                    )
                }
                Box(content = content)
            }
        }
    }
}

@Composable
fun QfMetaRow(
    icon: ImageVector,
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(QfSpacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(dimensionResource(com.toolbox.allinone.R.dimen.qf_meta_icon_container_size))
                .clip(QfShape.small)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(dimensionResource(com.toolbox.allinone.R.dimen.qf_icon_size_small)), tint = MaterialTheme.colorScheme.primary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
