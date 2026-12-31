package com.toolbox.allinone.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import io.legado.app.feature.reader.core.model.ReaderPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 覆盖 / 平移翻页（跟手）。
 *
 * 行为对照 Legado 的 `CoverPageDelegate` 与 `SlidePageDelegate`：
 * - 覆盖：新页铺在底层，当前页盖在上面跟手滑出，移出边缘叠加 30dp 渐变阴影；
 * - 平移：新页从另一侧同步进入，两页随手指一起横移。
 *
 * 松手超过屏宽 22% 提交翻页，否则 160ms 回弹。逐帧位移全部在
 * `graphicsLayer {}` / `drawWithContent {}` 内读取，拖动期间只失效图层，
 * 不触发整页重组。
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

    // 点击翻页的提交后过渡（拖拽提交时跳过，避免二次动画）。
    val progress = remember { Animatable(1f) }
    var previousIndex by remember { mutableIntStateOf(-1) }
    var lastIndex by remember { mutableIntStateOf(pageIndex) }
    var forward by remember { mutableStateOf(true) }
    var skipNextAnimation by remember { mutableStateOf(false) }

    // 跟手拖拽位移（负值 = 下一页，正值 = 上一页）。
    // 手指事件按累计值同步推进，snapTo 协程只保留最新一条，避免高刷屏拖动时堆积协程。
    val dragOffset = remember { Animatable(0f) }
    val dragJobHolder = remember { arrayOfNulls<Job>(1) }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var dragForward by remember { mutableStateOf(true) }

    LaunchedEffect(pageIndex, mode) {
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
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
        previousIndex = -1
    }

    val slide = mode == ReaderPageTurnMode.SLIDE

    Box(
        modifier
            .fillMaxSize()
            .background(background)
            .clipToBounds()
            .pointerInput(mode, pageIndex, pages.size, dragEnabled) {
                if (!dragEnabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragAccumulated = 0f
                        dragJobHolder[0]?.cancel()
                        dragJobHolder[0] = scope.launch { dragOffset.snapTo(0f) }
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        val forwardDrag = amount < 0f
                        if (!canTurnNow(forwardDrag)) {
                            // 章首/章末没有可去的页面时不跟手，避免空白页闪动。
                            dragAccumulated = 0f
                            dragJobHolder[0]?.cancel()
                            dragJobHolder[0] = scope.launch { dragOffset.snapTo(0f) }
                        } else {
                            dragForward = forwardDrag
                            if (!dragging) dragging = true
                            dragAccumulated = (dragAccumulated + amount).coerceIn(-widthPx, widthPx)
                            val next = dragAccumulated
                            dragJobHolder[0]?.cancel()
                            dragJobHolder[0] = scope.launch { dragOffset.snapTo(next) }
                        }
                    },
                    onDragEnd = {
                        if (dragging) {
                            val settled = dragAccumulated.coerceIn(-widthPx, widthPx)
                            val commit = ReaderPageTurnGeometry.shouldCommit(settled, widthPx)
                            dragJobHolder[0]?.cancel()
                            scope.launch {
                                dragOffset.snapTo(settled)
                                if (!commit) {
                                    dragOffset.animateTo(0f, tween(160))
                                    dragAccumulated = 0f
                                    dragging = false
                                    return@launch
                                }
                                dragOffset.animateTo(
                                    ReaderPageTurnGeometry.commitTarget(settled, widthPx),
                                    tween(160, easing = FastOutSlowInEasing),
                                )
                                // 页码不变（章末也没有下一章）时不残留跳过标记。
                                val fromIndex = latestIndex
                                skipNextAnimation = true
                                dragging = false
                                onTurnNow(settled < 0f)
                                dragOffset.snapTo(0f)
                                dragAccumulated = 0f
                                delay(120)
                                if (latestIndex == fromIndex) skipNextAnimation = false
                            }
                        }
                    },
                    onDragCancel = {
                        dragJobHolder[0]?.cancel()
                        dragAccumulated = 0f
                        scope.launch {
                            dragOffset.animateTo(0f, tween(160))
                            dragging = false
                        }
                    },
                )
            },
    ) {
        if (dragging) {
            val basePage = pages.getOrNull(pageIndex + if (dragForward) 1 else -1)
            if (basePage != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        // 每一页都必须自己铺底色：只靠父层背景的话，跟手时两页的字会叠在一起。
                        .background(background)
                        .graphicsLayer {
                            translationX = if (slide) {
                                if (dragForward) widthPx + dragOffset.value else -widthPx + dragOffset.value
                            } else {
                                0f
                            }
                        },
                ) {
                    pageContent(basePage)
                }
            }
            PageShadow(
                translation = { dragOffset.value },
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
