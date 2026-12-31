package com.toolbox.allinone.media

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import kotlin.math.abs
import kotlin.math.sin

/**
 * R62：音乐迷你播放器的轻量均衡器律动条。
 *
 * - 播放中且未关闭应用动效：相位驱动 4 根竖条起伏（LinearEasing 循环，周期随动效速度缩放）。
 * - 暂停 / 关闭动效：只画静态低条，不创建无限动画（修复旧顶栏均衡器无视动效开关的问题）。
 * - 相位只在 Canvas 的 Draw 阶段读取，不触发 Composition 重组。
 */
@Composable
internal fun MiniEqualizerBars(
    playing: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 4,
    periodMillis: Int = 1100,
) {
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.7f, 1.35f)
    val active = playing && motionEnabled
    val phaseState: State<Float> = if (active) {
        val transition = rememberInfiniteTransition(label = "mini_eq")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = (periodMillis / motionScale).toInt().coerceIn(480, 2200),
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "mini_eq_phase",
        )
    } else {
        remember(active) { mutableFloatStateOf(if (playing) 0.85f else 0f) }
    }
    Canvas(modifier) {
        val phase = phaseState.value
        val gap = size.width * 0.16f
        val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1f)
        for (i in 0 until barCount) {
            val fraction = if (active) {
                0.34f + 0.66f * abs(sin(phase + i * 0.86f)).toFloat()
            } else if (playing) {
                0.34f + 0.24f * abs(sin(i * 0.9f + 0.6f)).toFloat()
            } else {
                0.26f
            }
            val h = (size.height * fraction).coerceAtLeast(1.5f)
            drawRoundRect(
                color = color.copy(alpha = if (playing) 0.92f else 0.48f),
                topLeft = Offset(i * (barW + gap), (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}