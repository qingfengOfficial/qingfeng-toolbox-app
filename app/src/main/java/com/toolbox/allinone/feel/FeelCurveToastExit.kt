package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

object QfToastExitDefaults {
    /** 官方入场时长 220ms（80..400）。 */
    const val EnterMs: Int = 220

    /** 官方退场时长 190ms（80..400）。 */
    const val ExitMs: Int = 190

    /** 官方横向位移 16dp（6..28）。 */
    val Travel: Dp = 16.dp

    /**
     * 官方演示停留 2600ms（1200..5000）。
     *
     * 播放器里的轻提示由调用方自己的 1.5–2.6s 清空逻辑驱动显隐，
     * 这里只暴露官方默认值做记录，不重复计时，避免双计时提前消失。
     */
    const val HoldMs: Int = 2600
}

/** 入场曲线 cubic-bezier(.16, 1, .3, 1)。 */
private val ToastEnterEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** 退场曲线 cubic-bezier(.4, 0, 1, 1)。 */
private val ToastExitEase = CubicBezierEasing(0.4f, 0f, 1f, 1f)

/**
 * FeelCurve `toast-exit`「一侧滑入 / 同侧滑出」。
 *
 * 官方行为：入场从左侧 -16dp 滑到 0、透明度 0→1，220ms 强 ease-out；
 * 退场从 0 滑到右侧 +16dp、透明度 1→0，190ms ease-in。
 * 退场期间冻结调用方传入的文案快照，动画结束后才通知外层卸载；
 * 中途再次显示会从当前进度反向接回，不跳帧；减少动效时直接到位。
 *
 * 官方演示的右下角固定槽位/堆叠布局属于演示器布局，不搬进通用组件，
 * 由使用方决定提示条的位置与外观，这里只负责显隐形变。
 */
@Composable
fun QfToastExit(
    visible: Boolean,
    onExitFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
    enterMs: Int = QfToastExitDefaults.EnterMs,
    exitMs: Int = QfToastExitDefaults.ExitMs,
    travel: Dp = QfToastExitDefaults.Travel,
    content: @Composable () -> Unit,
) {
    val feel = rememberFeelConfig()
    // -1 = 入场起点（左侧，透明），0 = 停稳，+1 = 退场终点（右侧，透明）
    val progress = remember { Animatable(if (visible) -1f else 1f) }
    val travelPx = with(LocalDensity.current) { travel.toPx() }
    val latestExitFinished by rememberUpdatedState(onExitFinished)

    LaunchedEffect(visible, feel.enabled, feel.scale, enterMs, exitMs) {
        if (!feel.enabled) {
            progress.snapTo(if (visible) 0f else 1f)
            if (!visible) latestExitFinished()
            return@LaunchedEffect
        }
        if (visible) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(feel.ms(enterMs), easing = ToastEnterEase),
            )
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(feel.ms(exitMs), easing = ToastExitEase),
            )
            latestExitFinished()
        }
    }

    val exiting = !visible
    val containerModifier = if (exiting) {
        modifier.clearAndSetSemantics { }
    } else {
        modifier
    }
    Box(
        modifier = containerModifier.graphicsLayer {
            // 只改绘制层：位移与透明度，不触发布局重排
            val p = progress.value.coerceIn(-1f, 1f)
            translationX = p * travelPx
            alpha = (1f - abs(p)).coerceIn(0f, 1f)
        }
    ) {
        content()
    }
}
