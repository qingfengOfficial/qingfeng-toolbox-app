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
        // iOS alert 是 14dp 小圆角，不是 Material 的 28dp 大圆角。
        ThemeStyle.IOS -> RoundedCornerShape(14.dp)
        else -> RoundedCornerShape(LocalQfPopupCorner.current)
    }
    val sheetShape: Shape @Composable get() = when (LocalThemeStyle.current) {
        ThemeStyle.IOS -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        else -> RoundedCornerShape(
            topStart = LocalQfPopupCorner.current,
            topEnd = LocalQfPopupCorner.current
        )
    }
}

object QfShape {
    val extraSmall: Shape @Composable get() = RoundedCornerShape(LocalQfShapeScale.current.extraSmall)
    val small: Shape @Composable get() = RoundedCornerShape(LocalQfShapeScale.current.small)
    val medium: Shape @Composable get() = RoundedCornerShape(LocalQfShapeScale.current.medium)
    val large: Shape @Composable get() = RoundedCornerShape(LocalQfShapeScale.current.large)
    val xLarge: Shape @Composable get() = RoundedCornerShape(LocalQfShapeScale.current.extraLarge)
    val capsule: Shape @Composable get() = RoundedCornerShape(LocalQfShapeScale.current.capsule)
}

/**
 * Card language that is intentionally more than color:
 * - GLASS: translucent surface + white rim + deep shadow + large radius
 * - IOS: grouped flat surface + hairline + small shadow + medium radius
 * - VOYAGE: paper card + clay rule + no shadow + tight radius
 * - NATIVE: solid surface + quiet outline + low shadow
 */
object QfCardDefaults {
    val shape: Shape @Composable get() = when (LocalThemeStyle.current) {
        // iOS 的 grouped inset card 是 10–12dp 小圆角白卡，不是 Material 的大圆角。
        ThemeStyle.IOS -> RoundedCornerShape(12.dp)
        else -> QfShape.large
    }

    val surfaceAlpha: Float @Composable get() = when (LocalThemeStyle.current) {
        ThemeStyle.GLASS -> if (LocalThemeDark.current) 0.94f else 0.92f
        ThemeStyle.VOYAGE -> 0.985f
        ThemeStyle.GOOGLE -> 1f
        else -> 1f
    }

    val border: BorderStroke @Composable get() = when (LocalThemeStyle.current) {
        ThemeStyle.GLASS -> BorderStroke(1.dp, Color.White.copy(alpha = 0.56f))
        ThemeStyle.IOS -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f))
        ThemeStyle.VOYAGE -> BorderStroke(1.dp, QfVoyagePalette.line(LocalThemeDark.current).copy(alpha = 0.92f))
        ThemeStyle.GOOGLE -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
        ThemeStyle.NATIVE -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
    }

    val shadow: Dp @Composable get() = when (LocalThemeStyle.current) {
        ThemeStyle.GLASS -> 10.dp
        ThemeStyle.IOS -> 0.dp
        ThemeStyle.VOYAGE -> 0.dp
        ThemeStyle.GOOGLE -> 0.dp
        ThemeStyle.NATIVE -> 2.dp
    }

    val tintAlpha: Float @Composable get() = when (LocalThemeStyle.current) {
        ThemeStyle.GLASS -> 0.085f
        ThemeStyle.IOS -> 0.018f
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
    return when (style) {
        "glass" -> QfStylePreview(
            backdrop = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            surface = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
            border = Color.White.copy(alpha = 0.72f),
            shape = RoundedCornerShape(26.dp),
            // 玻璃卡是半透明表面，不能再叠阴影：阴影会从半透明底色里透出来，
            // 整张卡会发灰。玻璃的层次交给白边和内层样片。
            shadow = 0.dp,
            accent = MaterialTheme.colorScheme.primary,
            fontFamily = FontFamily.SansSerif,
            shapeLabel = "半透明 · 26dp 大圆角",
        )
        "ios" -> QfStylePreview(
            backdrop = if (dark) Color(0xFF000000) else Color(0xFFF2F2F7),
            surface = if (dark) Color(0xFF1C1C1E) else Color.White,
            border = if (dark) Color(0xFF38383A) else Color(0xFFD1D1D6),
            shape = RoundedCornerShape(12.dp),
            shadow = 0.dp,
            accent = Color(0xFF0A84FF),
            fontFamily = FontFamily.SansSerif,
            shapeLabel = "分组白卡 · 12dp 小圆角",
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
    val density = LocalDensity.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val liftPx = with(density) { motion.pressLift.toPx() }
    val scale by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) motion.pressScale else 1f,
        animationSpec = if (motionEnabled) motion.pressSpec() else snap(),
        label = "qfSurfaceScale"
    )
    val lift by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) -liftPx else 0f,
        animationSpec = if (motionEnabled) motion.pressSpec() else snap(),
        label = "qfSurfaceLift"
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
            Box(content = content)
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
