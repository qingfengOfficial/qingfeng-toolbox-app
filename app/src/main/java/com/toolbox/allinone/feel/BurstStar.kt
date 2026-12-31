package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 收藏星标：按 FeelCurve MCP `like-burst`（默认预设）实现的点赞/收藏粒子爆发。
 *
 * - 16 颗粒子沿 2πi/16 - π/2 均匀散开，偶数长轨迹到 radius、奇数短轨迹到 0.76×radius；
 * - 图标缩放关键帧 0% 1 → 12% 0.82 → 36% 1.35 → 70% 0.96 → 100% 1，总时长 640ms；
 * - 粒子最后 32% 时间淡出，仅收藏时播放，取消时立即清理；关闭动效时只更新状态；
 * - 外层命中区至少 44dp，视觉图标尺寸仍由 [iconSize] 决定。
 */
private const val LIKE_BURST_COUNT = 16
private const val LIKE_BURST_DURATION_MS = 640
private const val LIKE_BURST_BOUNCE = 1.35f
private const val LIKE_BURST_SHORT_RATIO = 0.76f
private const val LIKE_BURST_FADE_START = 0.68f
private const val LIKE_BURST_LONG_RATIO = 1f

private fun likeBurstScale(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return when {
        p < 0.12f -> lerpFloat(1f, 0.82f, p / 0.12f)
        p < 0.36f -> lerpFloat(0.82f, LIKE_BURST_BOUNCE, (p - 0.12f) / 0.24f)
        p < 0.70f -> lerpFloat(LIKE_BURST_BOUNCE, 0.96f, (p - 0.36f) / 0.34f)
        else -> lerpFloat(0.96f, 1f, (p - 0.70f) / 0.30f)
    }
}

private fun likeBurstFade(progress: Float): Float =
    if (progress <= LIKE_BURST_FADE_START) 1f
    else ((1f - progress) / (1f - LIKE_BURST_FADE_START)).coerceIn(0f, 1f)

private fun lerpFloat(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction.coerceIn(0f, 1f)

@Composable
fun BurstStar(
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    iconSize: Dp = 18.dp,
    boxSize: Dp = 32.dp,
    iconSelected: ImageVector = Icons.Default.Star,
    iconUnselected: ImageVector = Icons.Default.StarBorder,
    idleTint: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
    altTint: Color = MaterialTheme.colorScheme.tertiary,
) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val burst = remember { Animatable(0f) }
    var burstTrigger by remember { mutableIntStateOf(0) }
    val touchSize = maxOf(boxSize, 44.dp)
    val burstRadius = (boxSize * 0.95f).coerceIn(24.dp, 44.dp)

    LaunchedEffect(burstTrigger, feel.enabled) {
        if (burstTrigger == 0 || !feel.enabled) {
            burst.snapTo(0f)
            return@LaunchedEffect
        }
        burst.snapTo(0f)
        burst.animateTo(1f, tween(feel.ms(LIKE_BURST_DURATION_MS), easing = LinearEasing))
        burst.snapTo(0f)
    }

    Box(
        modifier = modifier.size(touchSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val progress = burst.value
            if (progress <= 0f || progress >= 1f) return@Canvas
            val center = Offset(size.width / 2f, size.height / 2f)
            val radiusPx = burstRadius.toPx()
            val fade = likeBurstFade(progress)
            val travel = 1f - (1f - progress) * (1f - progress)
            for (i in 0 until LIKE_BURST_COUNT) {
                val angle = (2.0 * PI * i / LIKE_BURST_COUNT - PI / 2.0)
                val ratio = if (i % 2 == 0) LIKE_BURST_LONG_RATIO else LIKE_BURST_SHORT_RATIO
                val distance = radiusPx * ratio * travel
                drawCircle(
                    color = (if (i % 2 == 0) tint else altTint).copy(alpha = fade * 0.9f),
                    radius = 2.2.dp.toPx(),
                    center = Offset(
                        center.x + (cos(angle) * distance).toFloat(),
                        center.y + (sin(angle) * distance).toFloat(),
                    ),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .clickable {
                    val willSelect = !selected
                    onToggle()
                    if (willSelect) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        burstTrigger += 1
                    } else {
                        // 取消收藏时立即清理粒子并取消未完成的动画。
                        burstTrigger = 0
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (selected) iconSelected else iconUnselected,
                contentDescription = if (selected) "取消收藏" else "收藏",
                tint = if (selected) tint else idleTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        val scale = likeBurstScale(burst.value)
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }
    }
}
