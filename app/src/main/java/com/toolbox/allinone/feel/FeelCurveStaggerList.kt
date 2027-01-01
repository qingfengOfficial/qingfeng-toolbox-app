package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.delay
import kotlin.math.min

/**
 * FeelCurve `stagger-list`「列表错落入场」。
 *
 * 官方默认：stagger 30ms（10..100）、duration 320ms（160..700）、rise 12dp（0..32）、
 * cap 8（2..20）、animateAdded true；每行从 opacity 0 / translateY(+rise) 回到静止，
 * 缓动 cubic-bezier(0.2, 0.8, 0.2, 1)（与 [FeelSpec.pressEase] 相同），第 cap 项之后
 * 延迟封顶；首次展示整组入场，之后只让新增的 key 按加入顺序入场，旧行不重播；
 * 动效关闭时直接静态显示。
 */
@Composable
fun <T> QfStaggerList(
    items: List<T>,
    key: (T) -> String,
    modifier: Modifier = Modifier,
    staggerMs: Int = 30,
    durationMs: Int = 320,
    rise: Dp = 12.dp,
    cap: Int = 8,
    animateAdded: Boolean = true,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable (item: T, index: Int) -> Unit,
) {
    val motionEnabled = LocalMotionEnabled.current
    val feel = rememberFeelConfig()
    val safeStagger = staggerMs.coerceIn(10, 100)
    val safeDuration = durationMs.coerceIn(160, 700)
    val safeRise = rise.coerceIn(0.dp, 32.dp)
    val safeCap = cap.coerceIn(2, 20)
    val risePx = with(LocalDensity.current) { safeRise.toPx() }
    val effectiveDuration = if (motionEnabled) feel.ms(safeDuration) else 0
    val effectiveStagger = if (motionEnabled) feel.ms(safeStagger) else 0

    val ids = items.map(key)
    val tracker = remember { StaggerEntranceTracker() }
    val previousKnown = tracker.knownIds
    val firstFrame = !tracker.hasRendered

    SideEffect {
        tracker.knownIds = ids.toSet()
        tracker.hasRendered = true
    }

    var addedOrder = 0
    Column(modifier = modifier, verticalArrangement = verticalArrangement) {
        items.forEachIndexed { index, item ->
            val id = ids[index]
            val isNew = id !in previousKnown
            val shouldAnimate = motionEnabled && effectiveDuration > 0 &&
                (firstFrame || (animateAdded && isNew))
            val order = when {
                firstFrame -> index
                animateAdded && isNew -> addedOrder++
                else -> 0
            }
            androidx.compose.runtime.key(id) {
                StaggerEntrance(
                    animate = shouldAnimate,
                    order = order,
                    staggerMs = effectiveStagger,
                    durationMs = effectiveDuration,
                    risePx = risePx,
                    cap = safeCap,
                ) {
                    content(item, index)
                }
            }
        }
    }
}

private class StaggerEntranceTracker {
    var hasRendered: Boolean = false
    var knownIds: Set<String> = emptySet()
}

@Composable
private fun StaggerEntrance(
    animate: Boolean,
    order: Int,
    staggerMs: Int,
    durationMs: Int,
    risePx: Float,
    cap: Int,
    content: @Composable () -> Unit,
) {
    val shouldAnimate = remember { animate }
    val progress = remember { Animatable(if (shouldAnimate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!shouldAnimate) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        val delayMs = min(order.coerceAtLeast(0), cap.coerceAtLeast(0)) * staggerMs.coerceAtLeast(1)
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs.coerceAtLeast(1),
                easing = FeelSpec.pressEase,
            ),
        )
    }
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * risePx
        },
    ) {
        content()
    }
}
