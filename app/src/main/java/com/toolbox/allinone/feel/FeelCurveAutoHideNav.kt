package com.toolbox.allinone.feel

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * FeelCurve「auto-hide-nav」的 Compose 适配：顶部导航向下滚动收起，向上滚动重新出现。
 *
 * - 隐藏阈值 35dp、隐藏 220ms、显示 160ms，均为官方默认值。
 * - 滚动量来自 NestedScrollConnection 的真实 consumed，不把越界回弹算成滚动。
 * - 回到顶部、键盘焦点进入导航或关闭动效时，导航始终可见。
 * - 只通过 graphicsLayer 平移，不改变列表布局，因此不会让内容跳动。
 */
data class QfAutoHideNavState(
    val anchor: Int,
    val hidden: Boolean,
)

/**
 * 纯函数移植官方 navState：可见时锚点只向下取最小，隐藏时锚点只向上取最大；
 * 离锚点累计达到 threshold 才切换显隐；scrollTop 回到 0 时强制显示。
 */
internal fun qfAutoHideNavStep(
    anchor: Int,
    hidden: Boolean,
    top: Int,
    threshold: Int,
): QfAutoHideNavState {
    if (top <= 0) return QfAutoHideNavState(0, false)
    val next = if (hidden) max(anchor, top) else min(anchor, top)
    if (abs(top - next) >= threshold) {
        return QfAutoHideNavState(top, !hidden)
    }
    return QfAutoHideNavState(next, hidden)
}

private val QfAutoHideNavEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

@Composable
fun QfAutoHideNavHost(
    modifier: Modifier = Modifier,
    threshold: Dp = 35.dp,
    hideMs: Int = 220,
    showMs: Int = 160,
    topBar: @Composable () -> Unit,
    content: @Composable (topInset: Dp) -> Unit,
) {
    val density = LocalDensity.current
    val motionEnabled = LocalMotionEnabled.current
    val thresholdPx = with(density) { threshold.coerceAtLeast(1.dp).roundToPx() }
    val hideDuration = hideMs.coerceIn(80, 800)
    val showDuration = showMs.coerceIn(60, 800)

    var scrollTop by remember { mutableFloatStateOf(0f) }
    var navState by remember { mutableStateOf(QfAutoHideNavState(0, false)) }
    var hidden by remember { mutableStateOf(false) }
    var barFocused by remember { mutableStateOf(false) }
    var barHeightPx by remember { mutableIntStateOf(0) }

    // 新阈值、焦点进出或切换减少动效时，从当前滚动位置重新计锚并先显示导航。
    LaunchedEffect(barFocused, motionEnabled, thresholdPx) {
        hidden = false
        navState = QfAutoHideNavState(scrollTop.roundToInt(), false)
    }

    val connection = remember(thresholdPx, motionEnabled, hideDuration, showDuration) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (consumed.y == 0f) return Offset.Zero
                val nextScrollTop = (scrollTop - consumed.y).coerceAtLeast(0f)
                scrollTop = nextScrollTop
                if (!motionEnabled || barFocused) return Offset.Zero
                val next = qfAutoHideNavStep(
                    anchor = navState.anchor,
                    hidden = navState.hidden,
                    top = nextScrollTop.roundToInt(),
                    threshold = thresholdPx,
                )
                if (next != navState) {
                    navState = next
                    hidden = next.hidden
                }
                return Offset.Zero
            }
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val measuredInset = with(density) { barHeightPx.toDp() }
    val topInset = if (barHeightPx > 0) measuredInset else statusTop + 72.dp

    val barOffset by animateFloatAsState(
        targetValue = if (hidden && !barFocused && motionEnabled) -barHeightPx.toFloat() else 0f,
        animationSpec = tween(
            durationMillis = if (hidden && !barFocused && motionEnabled) hideDuration else showDuration,
            easing = QfAutoHideNavEaseOut,
        ),
        label = "qfAutoHideNavOffset",
    )

    Box(modifier.fillMaxSize().nestedScroll(connection)) {
        content(topInset)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { barHeightPx = it.height }
                .focusGroup()
                .onFocusChanged { barFocused = it.hasFocus }
                .graphicsLayer { translationY = barOffset },
        ) {
            topBar()
        }
    }
}
