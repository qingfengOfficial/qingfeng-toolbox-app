package com.toolbox.allinone.feel

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tan

/**
 * FeelCurve `scroll-velocity-skew` 的 Compose 适配。
 *
 * 官方默认：maxSkew 4°、damping 0.16；滚动时 delta = scrollTop - lastTop（Compose 中
 * 等于 -consumed.y），instant = clamp(delta / 26px, -1, 1)，
 * velocity = clamp(velocity * 0.35 + instant * 0.65, -1, 1)，skew = velocity * maxSkew；
 * 每帧按 (1 - damping)^(dt/16.67) 衰减，|velocity| < 0.001 时归零停止；
 * 滚到顶/底边界时速度与倾斜清零。每行按奇偶交替横向偏移 0.55 / -0.45 倍 skew。
 * 只做绘制层 skew + 位移，不改行高和布局；滚动状态在 draw 阶段读取，不触发重组。
 * Compose 的 graphicsLayer 没有 skewX，这里用 Canvas.skew(tan(角度), 0) 绕中心实现。
 */
object QfScrollVelocitySkewDefaults {
    const val MaxSkew: Float = 4f
    const val Damping: Float = 0.16f
    const val NormalizePx: Float = 26f
    const val MaxVelocity: Float = 1f
    const val StopThreshold: Float = 0.001f
}

class QfScrollVelocitySkewState internal constructor(density: Float) {
    private var densityPx: Float = density.coerceAtLeast(0.1f)
    private var velocity: Float = 0f
    private var decayJob: Job? = null
    private var scope: CoroutineScope? = null

    var skewDegrees by mutableFloatStateOf(0f)
        private set

    var enabled: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                if (!value) reset()
            }
        }

    internal fun updateDensity(value: Float) {
        densityPx = value.coerceAtLeast(0.1f)
    }

    internal fun attachScope(value: CoroutineScope) {
        scope = value
    }

    internal fun onScrollDelta(consumedY: Float, canScrollBackward: Boolean, canScrollForward: Boolean) {
        if (!enabled || consumedY == 0f) return
        val topDelta = -consumedY
        if ((topDelta < 0f && !canScrollBackward) || (topDelta > 0f && !canScrollForward)) {
            reset()
            return
        }
        val instant = (topDelta / (QfScrollVelocitySkewDefaults.NormalizePx * densityPx))
            .coerceIn(-1f, 1f)
        velocity = (velocity * 0.35f + instant * 0.65f).coerceIn(-1f, 1f)
        skewDegrees = velocity * QfScrollVelocitySkewDefaults.MaxSkew
        scheduleDecay()
    }

    private fun scheduleDecay() {
        val activeScope = scope ?: return
        if (decayJob?.isActive == true) return
        decayJob = activeScope.launch {
            var last = withFrameNanos { it }
            val damping = QfScrollVelocitySkewDefaults.Damping.coerceIn(0.02f, 0.6f)
            while (isActive) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1_000_000f).coerceIn(4f, 48f)
                last = now
                val next = velocity * (1f - damping).pow(dt / 16.67f)
                velocity = next
                if (abs(next) < QfScrollVelocitySkewDefaults.StopThreshold) {
                    velocity = 0f
                    skewDegrees = 0f
                    break
                }
                skewDegrees = next * QfScrollVelocitySkewDefaults.MaxSkew
            }
        }
    }

    fun reset() {
        decayJob?.cancel()
        decayJob = null
        velocity = 0f
        skewDegrees = 0f
    }
}

@Composable
fun rememberQfScrollVelocitySkewState(): QfScrollVelocitySkewState {
    val feel = rememberFeelConfig()
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val state = remember { QfScrollVelocitySkewState(density) }
    SideEffect {
        state.updateDensity(density)
        state.attachScope(scope)
        state.enabled = feel.enabled
    }
    return state
}

@Composable
fun rememberQfScrollVelocitySkewConnection(
    state: QfScrollVelocitySkewState,
    listState: LazyListState,
): NestedScrollConnection = remember(state, listState) {
    object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (consumed.y != 0f) {
                state.onScrollDelta(consumed.y, listState.canScrollBackward, listState.canScrollForward)
            }
            return Offset.Zero
        }
    }
}

fun Modifier.qfScrollVelocitySkew(
    state: QfScrollVelocitySkewState,
    index: Int = 0,
): Modifier = drawWithContent {
    val skew = state.skewDegrees
    if (skew == 0f) {
        drawContent()
        return@drawWithContent
    }
    val skewFactor = tan(skew.toDouble() * (PI / 180.0)).toFloat()
    val shiftPx = skew * (if (index % 2 == 0) 0.55f else -0.45f) * density
    val canvas = drawContext.canvas
    canvas.save()
    canvas.translate(size.width / 2f + shiftPx, size.height / 2f)
    canvas.skew(skewFactor, 0f)
    canvas.translate(-size.width / 2f, -size.height / 2f)
    drawContent()
    canvas.restore()
}
