package com.toolbox.allinone.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.core.androidUiProfile
import androidx.compose.foundation.interaction.collectIsPressedAsState

/** Shared semantic status colors are configured in res/values/colors.xml. */
val QfSuccessColor: Color
    @Composable get() = androidx.compose.ui.res.colorResource(
        if (LocalThemeDark.current) com.toolbox.allinone.R.color.qf_status_success_dark else com.toolbox.allinone.R.color.qf_status_success_light
    )
val QfWarningColor: Color
    @Composable get() = androidx.compose.ui.res.colorResource(
        if (LocalThemeDark.current) com.toolbox.allinone.R.color.qf_status_warning_dark else com.toolbox.allinone.R.color.qf_status_warning_light
    )
val QfErrorColor: Color
    @Composable get() = androidx.compose.ui.res.colorResource(
        if (LocalThemeDark.current) com.toolbox.allinone.R.color.qf_status_error_dark else com.toolbox.allinone.R.color.qf_status_error_light
    )
val QfInfoColor: Color
    @Composable get() = MaterialTheme.colorScheme.primary

@Composable
fun Modifier.qfClickable(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val motionEnabled = LocalMotionEnabled.current
    val motion = qfMotionLanguage()
    val density = LocalDensity.current
    val liftPx = with(density) { motion.pressLift.toPx() }
    val scale by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) motion.pressScale else 1f,
        animationSpec = if (motionEnabled) motion.pressSpec() else snap(),
        label = "qfPressScale"
    )
    val lift by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) -liftPx else 0f,
        animationSpec = if (motionEnabled) motion.pressSpec() else snap(),
        label = "qfPressLift"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = lift
        }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
    } else Modifier
    val glass = isLiquidGlassTheme()
    Box(
        modifier = modifier
            .then(clickableModifier)
            .background(
                brush = if (glass) {
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.80f),
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f)
                        )
                    )
                } else Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface)),
                shape = MaterialTheme.shapes.large
            )
            .then(if (glass) Modifier.padding(1.dp) else Modifier),
        content = content
    )
}

/**
 * 类原生统一容器：用于首页、工具列表和设置页，避免不同模块各自发明卡片样式。
 */
@Composable
fun NativeSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    QfSurface(
        modifier = modifier,
        onClick = onClick,
        content = content
    )
}

@Composable
fun NativeSectionTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.layout.Column(modifier = modifier) {
        androidx.compose.material3.Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!subtitle.isNullOrBlank()) {
            androidx.compose.material3.Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
