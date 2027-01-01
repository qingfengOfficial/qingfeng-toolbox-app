package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * FeelCurve `bulk-action-bar` 的 Compose 适配。
 *
 * 官方默认：lift 20px、duration 320ms；多选操作栏在选中数 0→正时向上抬起 20（此处 20dp）
 * 并淡入，清空时下落并淡出；同一时间只有一次过渡，中途反向从当前进度接续。
 * 隐藏期间清除子节点语义，避免淡出中的按钮被读屏或误触；按钮密度与焦点环由内容自身保留。
 * 只改翻译与透明度，不动测量尺寸；减少动效时直接显隐到终态。
 */
object QfBulkActionBarDefaults {
    val Lift: Dp = 20.dp
    const val DurationMs: Int = 320
}

private val BulkBarEase = CubicBezierEasing(0.22f, 0.74f, 0.22f, 1f)

@Composable
fun QfBulkActionBar(
    visible: Boolean,
    modifier: Modifier = Modifier,
    lift: Dp = QfBulkActionBarDefaults.Lift,
    durationMs: Int = QfBulkActionBarDefaults.DurationMs,
    content: @Composable () -> Unit,
) {
    val feel = rememberFeelConfig()
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    var rendered by remember { mutableStateOf(visible) }
    val safeLift = lift.coerceIn(0.dp, 20.dp)
    val safeDuration = durationMs.coerceIn(120, 640)
    val liftPx = with(LocalDensity.current) { safeLift.toPx() }

    LaunchedEffect(visible, feel.enabled, feel.scale, safeDuration, liftPx) {
        if (visible) {
            rendered = true
            if (!feel.enabled) {
                progress.snapTo(1f)
            } else {
                progress.animateTo(1f, tween(feel.ms(safeDuration), easing = BulkBarEase))
            }
        } else {
            if (!feel.enabled) {
                progress.snapTo(0f)
                rendered = false
            } else {
                progress.animateTo(0f, tween(feel.ms(safeDuration), easing = BulkBarEase))
                rendered = false
            }
        }
    }

    if (!rendered) return

    val hiddenSemantics = if (visible) Modifier else Modifier.clearAndSetSemantics { }
    Box(modifier = modifier.then(hiddenSemantics)) {
        Box(
            modifier = Modifier.graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                alpha = p
                translationY = (1f - p) * liftPx
            }
        ) {
            content()
        }
    }
}
