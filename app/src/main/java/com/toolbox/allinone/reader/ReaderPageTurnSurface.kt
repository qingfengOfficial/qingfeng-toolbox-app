package com.toolbox.allinone.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.feel.FeelSpec
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.ui.theme.QfMochiMotion
import com.toolbox.allinone.ui.theme.QfSpringToken
import io.legado.app.feature.reader.core.model.ReaderPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 覆盖 / 平移翻页（跟手）。
 *
 * 行为对照 Legado 的 `CoverPageDelegate` 与 `SlidePageDelegate`，并按手势规范补齐：
 * - TRACK：逐指事件直接写普通 float 状态，由 `graphicsLayer {}` / `drawWithContent {}`
 *   在绘制阶段读取，1:1 跟手，不启协程、不逐帧触发组合；章首/章末用 28dp 橡皮筋阻尼；
 * - RELEASE：距离 ≥ 屏宽 22% 或同向轻扫的动量投影落点 ≥ 半屏即提交，否则回弹；
 *   释放动画用弹簧并继承松手速度（关闭动效直接落位）；
 * - 可中途抓回：按下即取消释放动画，从当前呈现位移继续拖拽；
 * - 覆盖/平移展示与 30dp 边缘阴影沿用原实现，点击翻页从当前进度重定向、不跳回 0。
 */
@Composable
internal fun ReaderPageTurnSurface(
    pages: List<ReaderPage>,
    pageIndex: Int,
    mode: ReaderPageTurnMode,
    background: Color,
    modifier: Modifier = Modifier,
    dragEnabled: Boolean = true,
    canTurn: (forward: Boolean) -> Boolean = { true },
    onTurn: (forward: Boolean) -> Unit = {},
    pageContent: @Composable (ReaderPage) -> Unit,
) {
    val current = pages.getOrNull(pageIndex)
    if (current == null) {
        Box(modifier.fillMaxSize().background(background))
        return
    }

    val widthPx = current.widthPx.toFloat().coerceAtLeast(1f)
    val scope = rememberCoroutineScope()
    val latestIndex by rememberUpdatedState(pageIndex)
    val canTurnNow by rememberUpdatedState(canTurn)
    val onTurnNow by rememberUpdatedState(onTurn)
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.5f, 2f)
    val edgeResistPx = with(LocalDensity.current) { 28.dp.toPx() }
    val clickTurnMs = if (motionEnabled) (220f * motionScale).toInt().coerceIn(160, 280) else 0

    // 点击翻页的提交后过渡（拖拽提交时跳过，避免二次动画）。
    val progress = remember { Animatable(1f) }
    var previousIndex by remember { mutableIntStateOf(-1) }
    var lastIndex by remember { mutableIntStateOf(pageIndex) }
    var forward by remember { mutableStateOf(true) }
    var skipNextAnimation by remember { mutableStateOf(false) }

    // 跟手拖拽位移（负值 = 下一页，正值 = 上一页）。
    // TRACK 阶段只更新 liveOffset；RELEASE 阶段用 settleOffset 弹簧，二者在绘制层读取。
    var liveOffset by remember { mutableFloatStateOf(0f) }
    val settleOffset = remember { Animatable(0f) }
    val settleJobHolder = remember { arrayOfNulls<Job>(1) }
    var dragging by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf(false) }
    var dragForward by remember { mutableStateOf(true) }

    LaunchedEffect(pageIndex, mode, motionEnabled) {
        val old = lastIndex
        lastIndex = pageIndex
        // 先消费跳过标记：跨章提交时 old 可能已不在新页表范围内，不能依赖索引判断。
        if (skipNextAnimation) {
            skipNextAnimation = false
            previousIndex = -1
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (old == pageIndex || old !in pages.indices) {
            previousIndex = -1
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        forward = pageIndex > old
        previousIndex = old
        if (!motionEnabled) {
            progress.snapTo(1f)
            previousIndex = -1
            return@LaunchedEffect
        }
        // 快速连续翻页时从当前进度继续，不跳回 0；animateTo 会从当前位置重定向。
        if (progress.value >= 0.999f) progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = clickTurnMs, easing = FeelSpec.strongEaseOut),
        )
        previousIndex = -1
    }

    fun settleDrag(commit: Boolean, settled: Float, releaseVelocity: Float) {
        settleJobHolder[0]?.cancel()
        settleJobHolder[0] = scope.launch {
            // 先让释放动画对齐呈现值，再切换到 settleOffset，避免切层瞬间跳回旧值。
            settleOffset.snapTo(liveOffset)
            dragging = false
            settling = true
            val target = if (commit) ReaderPageTurnGeometry.commitTarget(settled, widthPx) else 0f
            if (motionEnabled) {
                settleOffset.animateTo(
                    targetValue = target,
                    animationSpec = QfMochiMotion.spec(
                        if (commit) QfSpringToken.Control else QfSpringToken.Settle,
                        motionScale,
                    ),
                    initialVelocity = releaseVelocity,
                )
            } else {
                settleOffset.snapTo(target)
            }
            if (commit) {
                val fromIndex = latestIndex
                skipNextAnimation = true
                dragForward = settled < 0f
                liveOffset = 0f
                settleOffset.snapTo(0f)
                dragging = false
                settling = false
                onTurnNow(settled < 0f)
                try {
                    delay(120)
                } finally {
                    // 页面未真正切换（章末无下一章）时兜底清除跳过标记；已切换则交给 LaunchedEffect 消费。
                    if (latestIndex == fromIndex) skipNextAnimation = false
                }
            } else {
                liveOffset = 0f
                settleOffset.snapTo(0f)
                dragging = false
                settling = false
            }
        }
    }

    val slide = mode == ReaderPageTurnMode.SLIDE
    val offsetNow: () -> Float = { if (dragging) liveOffset else settleOffset.value }

    Box(
        modifier
            .fillMaxSize()
            .background(background)
            .clipToBounds()
            .pointerInput(
                mode,
                pageIndex,
                pages.size,
                dragEnabled,
                motionEnabled,
                motionScale,
                edgeResistPx,
                widthPx,
            ) {
                if (!dragEnabled) return@pointerInput
                var dragAccumulated = 0f
                var dragVelocity = 0f
                var lastDragTime = 0L
                detectHorizontalDragGestures(
                    onDragStart = {
                        // 可中途抓住正在回弹/翻出的页面：取消释放动画，从当前呈现位移继续跟手。
                        settleJobHolder[0]?.cancel()
                        settleJobHolder[0] = null
                        // 释放动画已接管时读 settleOffset 的当前值；刚松手尚未切层时读 liveOffset，
                        // 避免新按下时页面跳回 0。
                        val presented = if (settling) settleOffset.value else liveOffset
                        dragAccumulated = presented
                        liveOffset = presented
                        dragVelocity = 0f
                        lastDragTime = 0L
                        dragForward = presented <= 0f
                        dragging = true
                        settling = false
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        val intendedForward = amount < 0f
                        val raw = dragAccumulated + amount
                        dragAccumulated = if (canTurnNow(intendedForward)) {
                            raw.coerceIn(-widthPx, widthPx)
                        } else {
                            // 章首/章末没有可去的页面：28dp 橡皮筋阻尼，松手回弹，不闪空白页。
                            FeelSpec.rubberBand(raw, 0f, 0f, edgeResistPx)
                        }
                        if (dragAccumulated < -0.5f) dragForward = true
                        else if (dragAccumulated > 0.5f) dragForward = false
                        liveOffset = dragAccumulated
                        val now = change.uptimeMillis
                        if (lastDragTime > 0L) {
                            val dt = (now - lastDragTime).coerceAtLeast(1L)
                            val instantVelocity = amount * 1000f / dt.toFloat()
                            dragVelocity = dragVelocity * 0.65f + instantVelocity * 0.35f
                        } else {
                            dragVelocity = 0f
                        }
                        lastDragTime = now
                    },
                    onDragEnd = {
                        if (dragging) {
                            val settled = dragAccumulated
                            val commit = canTurnNow(settled < 0f) && ReaderPageTurnGeometry.shouldCommit(
                                dragPx = settled,
                                widthPx = widthPx,
                                velocityPxPerSec = dragVelocity,
                            )
                            settleDrag(commit, settled, dragVelocity)
                        }
                    },
                    onDragCancel = {
                        if (dragging) settleDrag(false, dragAccumulated, 0f)
                    },
                )
            },
    ) {
        if (dragging || settling) {
            val basePage = pages.getOrNull(pageIndex + if (dragForward) 1 else -1)
            if (basePage != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        // 每一页都必须自己铺底色：只靠父层背景的话，跟手时两页的字会叠在一起。
                        .background(background)
                        .graphicsLayer {
                            translationX = if (slide) {
                                if (dragForward) widthPx + offsetNow() else -widthPx + offsetNow()
                            } else {
                                0f
                            }
                        },
                ) {
                    pageContent(basePage)
                }
            }
            PageShadow(
                translation = offsetNow,
                shadowOnRight = dragForward,
                background = background,
            ) {
                pageContent(current)
            }
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(background)
                    .graphicsLayer {
                        translationX = if (slide) {
                            val fraction = progress.value
                            if (forward) widthPx * (1f - fraction) else -widthPx * (1f - fraction)
                        } else {
                            0f
                        }
                    },
            ) {
                pageContent(current)
            }
            val overlayPage = pages.getOrNull(previousIndex)
            if (overlayPage != null) {
                PageShadow(
                    translation = { if (forward) -widthPx * progress.value else widthPx * progress.value },
                    shadowOnRight = forward,
                    background = background,
                ) {
                    pageContent(overlayPage)
                }
            }
        }
    }
}

/**
 * 带 30dp 渐变阴影的页面层，对照 CoverPageDelegate 的 GradientDrawable(0x66111111 → 透明)。
 * [translation] 在图层阶段求值，逐帧拖动不触发重组。
 */
@Composable
private fun PageShadow(
    translation: () -> Float,
    shadowOnRight: Boolean,
    background: Color,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            // 不透明底色是覆盖翻页的前提：否则上层页滑走时，下层页的字会透出来。
            .background(background)
            .graphicsLayer { translationX = translation() }
            .drawWithContent {
                drawContent()
                val shadowWidth = 30f * density
                val brush = if (shadowOnRight) {
                    Brush.horizontalGradient(
                        colors = listOf(Color(0x66111111), Color.Transparent),
                        startX = size.width - shadowWidth,
                        endX = size.width,
                    )
                } else {
                    Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color(0x66111111)),
                        startX = 0f,
                        endX = shadowWidth,
                    )
                }
                drawRect(brush = brush)
            },
    ) {
        content()
    }
}
