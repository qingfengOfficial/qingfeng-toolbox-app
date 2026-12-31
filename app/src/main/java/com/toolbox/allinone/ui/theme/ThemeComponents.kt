package com.toolbox.allinone.ui.theme

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val hapticEnabled = LocalHapticEnabled.current
    val haptics = LocalHapticFeedback.current
    val motion = qfMotionLanguage()
    val feel = com.toolbox.allinone.feel.rememberFeelConfig()
    val density = LocalDensity.current
    val liftPx = with(density) { motion.pressLift.toPx() }
    val motionScale = LocalMotionScale.current
    // R126：按压松手改 mochi PressDown / PressRelease 弹簧，换目标时继承当前位置与速度；
    // 关闭动效时直接 snap，且按压缩放也受总开关约束，避免“动效已关但卡片仍回弹”。
    val pressSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float> = if (motionEnabled) {
        QfMochiMotion.spec(
            if (pressed) QfSpringToken.PressDown else QfSpringToken.PressRelease,
            motionScale,
        )
    } else {
        snap()
    }
    val scale by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) feel.pressScale() else 1f,
        animationSpec = pressSpec,
        label = "qfPressScale"
    )
    val lift by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) -liftPx else 0f,
        animationSpec = pressSpec,
        label = "qfPressLift"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = lift
        }
        .clickable(interactionSource = source, indication = null, onClick = {
            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        })
}

/**
 * R126：给保留 Material 涟漪的按钮补一层 mochi 弹簧按压缩放，只读 interactionSource，不改点击逻辑。
 * 按下 PressDown、松开 PressRelease；动效关闭或禁用时保持静止，不创建逐帧动画。
 */
@Composable
fun Modifier.qfPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val motionEnabled = LocalMotionEnabled.current && enabled
    val scale by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) 0.97f else 1f,
        animationSpec = if (motionEnabled) {
            QfMochiMotion.spec(
                if (pressed) QfSpringToken.PressDown else QfSpringToken.PressRelease,
                LocalMotionScale.current,
            )
        } else {
            snap()
        },
        label = "qfMaterialPressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    // 保留组件名兼容旧调用；在液态玻璃主题下自动升级为方案化 Haze 毛玻璃卡片。
    val interaction = remember { MutableInteractionSource() }
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
    } else Modifier
    if (LocalThemeStyle.current == ThemeStyle.GLASS) {
        QfHazeGlassSurface(
            modifier = modifier.then(clickableModifier),
            shape = QfCardDefaults.shape,
        ) {
            Box(Modifier.fillMaxWidth(), content = content)
        }
    } else {
        Box(
            modifier = modifier
                .then(clickableModifier)
                .clip(QfCardDefaults.shape)
                .background(MaterialTheme.colorScheme.surface),
            content = content
        )
    }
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
