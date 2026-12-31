package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * IconButton 专用的按压回弹：按下缩到 0.9，松手用 ζ0.42 的弹簧弹回 1（略微过冲）。
 * 只读调用方自己的 InteractionSource，不拦截点击，不依赖 Material 的 ripple。
 */
@Composable
fun Modifier.feelPress(
    interaction: MutableInteractionSource,
    scaleTo: Float = 0.9f,
): Modifier {
    val feel = rememberFeelConfig()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && feel.enabled) scaleTo else 1f,
        animationSpec = if (feel.enabled) spring(dampingRatio = 0.42f, stiffness = 650f) else tween(0),
        label = "feelPress",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * 播放/暂停主按钮：按下整颗缩到 0.88，图标在播放/暂停切换时从 0.86 弹回 1。
 * 底色/图标色由调用方传入（播放器是深色背景，不跟主题）。
 */
@Composable
fun FeelPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    background: Color,
    tint: Color,
    iconSize: Dp = 34.dp,
) {
    val feel = rememberFeelConfig()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && feel.enabled) 0.88f else 1f,
        animationSpec = if (feel.enabled) spring(dampingRatio = 0.42f, stiffness = 650f) else tween(0),
        label = "playButtonPress",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.86f,
        animationSpec = if (feel.enabled) spring(dampingRatio = 0.5f, stiffness = 520f) else tween(0),
        label = "playButtonIcon",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(background)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isPlaying) "暂停" else "播放",
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
    }
}

/**
 * 弹性勾选框：24dp 圆环，勾上时底色淡入、边框换主题色、对勾从 0.5 弹到 1（ζ0.42 / 650），
 * 取消时同时反向收回；过档给一次 TextHandleMove 触觉。语义保持 Checkbox。
 */
@Composable
fun FeelCheckBox(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
    onTint: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val fill by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (feel.enabled) spring(dampingRatio = 0.42f, stiffness = 650f) else tween(0),
        label = "feelCheckFill",
    )
    val pop by animateFloatAsState(
        targetValue = if (checked) 1f else 0.88f,
        animationSpec = if (feel.enabled) spring(dampingRatio = 0.4f, stiffness = 620f) else tween(0),
        label = "feelCheckPop",
    )
    val bg by animateColorAsState(
        targetValue = if (checked) tint else Color.Transparent,
        animationSpec = tween(if (feel.enabled) feel.ms(160) else 0),
        label = "feelCheckBg",
    )
    val stroke by animateColorAsState(
        targetValue = if (checked) tint else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(if (feel.enabled) feel.ms(160) else 0),
        label = "feelCheckStroke",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pop
                scaleY = pop
            }
            .clip(CircleShape)
            .background(bg)
            .border(2.dp, stroke, CircleShape)
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                interactionSource = interaction,
                indication = null,
                onValueChange = {
                    onCheckedChange()
                    if (feel.enabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = onTint,
            modifier = Modifier
                .size(size * 0.68f)
                .graphicsLayer {
                    alpha = fill.coerceIn(0f, 1f)
                    val s = 0.5f + fill.coerceIn(0f, 1f) * 0.5f
                    scaleX = s
                    scaleY = s
                },
        )
    }
}