package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * FeelCurve `swipe-to-delete` 的 Compose 适配。
 *
 * 官方默认：threshold 60（行程的 60%）、height 56px、snapMs 280。
 * 行内容水平跟手左滑，超出 60% 行程松手后停靠到操作区（行程 96dp，右侧操作区 84dp），
 * 轻扫不足阈值则回弹复位；操作区按钮可点击/Enter/空格删除；
 * 取消触摸、Escape 或外层把 open 改回 false 时回到之前状态；
 * 同屏多行由父级用单一 open 状态协调，打开一行时其他行自动收回。
 * 只对内容层做 translationX，减少动效时直接吸附终态。
 */
object QfSwipeToDeleteDefaults {
    const val ThresholdPercent: Float = 0.6f
    const val SnapMs: Int = 280
    val Travel: Dp = 96.dp
    val ActionWidth: Dp = 84.dp
    val MinHeight: Dp = 56.dp
}

private val QfSwipeEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun QfSwipeToDeleteRow(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    deleteLabel: String = "删除",
    enabled: Boolean = true,
    thresholdPercent: Float = QfSwipeToDeleteDefaults.ThresholdPercent,
    travel: Dp = QfSwipeToDeleteDefaults.Travel,
    actionWidth: Dp = QfSwipeToDeleteDefaults.ActionWidth,
    minHeight: Dp = QfSwipeToDeleteDefaults.MinHeight,
    snapMs: Int = QfSwipeToDeleteDefaults.SnapMs,
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable () -> Unit,
) {
    val feel = rememberFeelConfig()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val safeTravelDp = travel.coerceIn(64.dp, 140.dp)
    val safeActionDp = actionWidth.coerceIn(56.dp, safeTravelDp)
    val travelPx = with(density) { safeTravelDp.toPx() }
    val thresholdPx = travelPx * thresholdPercent.coerceIn(0.2f, 0.9f)
    val safeSnap = snapMs.coerceIn(80, 600)
    val offset = remember { Animatable(if (open) travelPx else 0f) }
    val dragX = remember { mutableFloatStateOf(0f) }
    val dragging = remember { mutableStateOf(false) }
    val dragJob = remember { arrayOfNulls<Job>(1) }
    val openLatest = rememberUpdatedState(open)
    val onOpenChangeLatest = rememberUpdatedState(onOpenChange)
    val onDeleteLatest = rememberUpdatedState(onDelete)
    val reveal: () -> Float = { if (dragging.value) dragX.floatValue else offset.value }

    fun settle(settledReveal: Float, targetOpen: Boolean) {
        dragJob[0]?.cancel()
        val target = if (targetOpen) travelPx else 0f
        dragJob[0] = scope.launch {
            offset.snapTo(settledReveal.coerceIn(0f, travelPx))
            dragging.value = false
            if (targetOpen != openLatest.value) onOpenChangeLatest.value(targetOpen)
            if (!feel.enabled) offset.snapTo(target) else offset.animateTo(target, tween(feel.ms(safeSnap), easing = QfSwipeEase))
        }
    }

    LaunchedEffect(open, travelPx, feel.enabled, feel.scale) {
        if (dragging.value) return@LaunchedEffect
        val target = if (open) travelPx else 0f
        if (abs(offset.value - target) > 0.5f) {
            if (!feel.enabled) offset.snapTo(target) else offset.animateTo(target, tween(feel.ms(safeSnap), easing = QfSwipeEase))
        }
    }

    val actionAreaModifier = if (open) {
        Modifier
            .clickable(role = Role.Button, onClickLabel = deleteLabel) { onDeleteLatest.value() }
            .semantics { contentDescription = deleteLabel }
    } else {
        Modifier.clearAndSetSemantics {}
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight.coerceAtLeast(48.dp))
            .clip(shape)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp && event.key == Key.Escape && dragging.value) {
                    settle(dragX.floatValue, openLatest.value)
                    true
                } else {
                    false
                }
            }
            .semantics {
                stateDescription = if (open) "已展开删除操作" else "未展开删除操作"
            },
    ) {
        Box(
            modifier = Modifier.matchParentSize(),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(safeActionDp)
                    .background(MaterialTheme.colorScheme.error)
                    .then(actionAreaModifier),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = deleteLabel,
                        color = MaterialTheme.colorScheme.onError,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = -reveal() }
                .pointerInput(enabled, travelPx, thresholdPx, safeSnap, feel.enabled, feel.scale) {
                    if (!enabled) return@pointerInput
                    var dragAccumulated = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragJob[0]?.cancel()
                            dragAccumulated = if (dragging.value) dragX.floatValue else offset.value
                            dragX.floatValue = dragAccumulated
                            dragging.value = true
                        },
                        onDragEnd = {
                            val settled = dragAccumulated
                            settle(settled, settled >= thresholdPx)
                        },
                        onDragCancel = {
                            settle(dragX.floatValue, openLatest.value)
                        },
                        onHorizontalDrag = { change, drag ->
                            change.consume()
                            dragAccumulated = (dragAccumulated - drag).coerceIn(0f, travelPx)
                            dragX.floatValue = dragAccumulated
                        },
                    )
                },
        ) {
            content()
        }
    }
}
