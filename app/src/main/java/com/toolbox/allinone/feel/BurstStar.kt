package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/**
 * 收藏星标：收藏时炸一圈光环 + 6 颗粒子，图标本体弹一下（sin 曲线，峰值 1.3 倍）。
 *
 * 参数取自 ui-moments like-burst：520ms 展开、取消只要 240ms；
 * 只在"收藏"这一下给触觉，取消不给，避免连续取消时手麻。
 */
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
) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val burst = remember { Animatable(0f) }
    val idle = idleTint

    Box(
        modifier = modifier
            .size(boxSize)
            .clip(CircleShape)
            .clickable {
                onToggle()
                if (!selected) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch {
                        burst.snapTo(0f)
                        burst.animateTo(1f, tween(feel.ms(520), easing = FeelSpec.smoothEase))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (burst.value > 0f) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val base = size.minDimension
                drawCircle(
                    color = tint.copy(alpha = (1f - burst.value) * 0.55f),
                    radius = base * 0.26f + base * 0.24f * burst.value,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                for (i in 0 until 6) {
                    val angle = Math.toRadians((i * 60).toDouble())
                    val distance = base * 0.34f * burst.value
                    drawCircle(
                        color = tint.copy(alpha = (1f - burst.value) * 0.85f),
                        radius = base * 0.035f,
                        center = Offset(
                            center.x + (cos(angle) * distance).toFloat(),
                            center.y + (sin(angle) * distance).toFloat(),
                        ),
                    )
                }
            }
        }
        Icon(
            imageVector = if (selected) iconSelected else iconUnselected,
            contentDescription = if (selected) "取消收藏" else "收藏",
            tint = if (selected) tint else idle,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    val kick = 1f + 0.3f * sin(burst.value * PI).toFloat()
                    scaleX = kick
                    scaleY = kick
                },
        )
    }
}