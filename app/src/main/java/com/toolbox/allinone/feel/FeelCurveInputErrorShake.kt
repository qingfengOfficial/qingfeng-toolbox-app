package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

object QfInputErrorShakeDefaults {
    /** 官方横向摆动次数 3（左右往返共 6 段）。 */
    const val Shakes: Int = 3

    /** 官方最大振幅 10dp（仅输入框外壳，不带动下方错误文字）。 */
    val Amplitude: Dp = 10.dp

    /** 官方总时长 420ms（120..900）。 */
    const val DurationMs: Int = 420
}

/** 官方 ease-out 曲线 cubic-bezier(0, 0, .58, 1)。 */
private val InputErrorShakeEase = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/**
 * 单次错误抖动的位移序列（单位 px）：奇数次向右、偶数次向左，幅度线性衰减，
 * 最后回 0；与官方 keyframes 逐帧参数一致，独立成纯函数便于静态验收。
 */
internal fun qfInputErrorShakeOffsets(shakes: Int, ampPx: Float): List<Float> {
    val safeShakes = shakes.coerceIn(1, 6)
    val steps = safeShakes * 2
    return (1..steps).map { index ->
        val direction = if (index % 2 == 1) 1f else -1f
        val decay = 1f - (index - 1).toFloat() / (steps + 1).toFloat()
        direction * ampPx * decay
    }
}

/** 记录本轮错误抖动令牌；每次无效提交调用 [shake]，相同错误串重复出现也会重新播。 */
class QfInputErrorShakeState internal constructor() {
    var key by mutableIntStateOf(0)
        private set

    fun shake() {
        key += 1
    }
}

@Composable
fun rememberQfInputErrorShakeState(): QfInputErrorShakeState =
    remember { QfInputErrorShakeState() }

/**
 * FeelCurve `input-error-shake`「错误输入抖动」。
 *
 * 校验失败时让输入框外壳横向摆动 3 次并逐渐衰减，错误文字放在组件外保持静止；
 * 输入变化（[active] 变 false）立即停止并复位，不把动画泄漏到下一次输入。
 * 减少动效时完全跳过位移；只改 graphicsLayer.translationX，不触发布局。
 */
@Composable
fun QfInputErrorShakeBox(
    shakeKey: Int,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    shakes: Int = QfInputErrorShakeDefaults.Shakes,
    amplitude: Dp = QfInputErrorShakeDefaults.Amplitude,
    durationMs: Int = QfInputErrorShakeDefaults.DurationMs,
    content: @Composable BoxScope.() -> Unit,
) {
    val feel = rememberFeelConfig()
    val density = LocalDensity.current
    val safeShakes = shakes.coerceIn(1, 6)
    val safeDuration = durationMs.coerceIn(120, 900)
    val amplitudePx = with(density) { amplitude.coerceIn(2.dp, 20.dp).toPx() }
    val offsetX = remember { Animatable(0f) }

    LaunchedEffect(shakeKey, active, feel.enabled, safeShakes, safeDuration, amplitudePx) {
        if (!active || shakeKey <= 0 || !feel.enabled) {
            offsetX.snapTo(0f)
            return@LaunchedEffect
        }
        val totalMs = feel.ms(safeDuration).coerceAtLeast(1)
        val offsets = qfInputErrorShakeOffsets(safeShakes, amplitudePx)
        val stepCount = offsets.size
        val spec = keyframes<Float> {
            durationMillis = totalMs
            offsets.forEachIndexed { index, value ->
                val rawFraction = (index + 1).toFloat() / (stepCount + 1).toFloat()
                val easedFraction = InputErrorShakeEase.transform(rawFraction)
                val time = (easedFraction * totalMs).roundToInt()
                    .coerceIn(1, (totalMs - 1).coerceAtLeast(1))
                value at time
            }
            0f at totalMs
        }
        offsetX.snapTo(0f)
        offsetX.animateTo(0f, spec)
    }

    Box(
        modifier = modifier.graphicsLayer { translationX = offsetX.value },
        content = content,
    )
}
