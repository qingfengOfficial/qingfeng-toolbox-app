package com.toolbox.allinone.feel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton

/** CSS `ease`：删除行滑出、收起与撤销提示共用。 */
private val UndoDeleteEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/**
 * FeelCurve `undo-delete`「可撤销删除」条目容器。
 *
 * 官方默认：travel 36dp（12..72）、duration 320ms（100..1200）。
 * 删除时条目向左滑出 `travel` 并同时收起高度、淡出；撤销时从原位置滑回展开。
 * 条目仍由调用方保留在列表原索引中，所以撤销不会插入重复项。
 * 关闭动效时直接切换可见性，不播放过渡。
 */
@Composable
fun QfUndoDeleteItem(
    removed: Boolean,
    modifier: Modifier = Modifier,
    travel: Dp = 36.dp,
    durationMs: Int = 320,
    content: @Composable () -> Unit,
) {
    val safeTravel = travel.coerceIn(12.dp, 72.dp)
    val safeDuration = durationMs.coerceIn(100, 1200)
    val motionEnabled = LocalMotionEnabled.current
    val feel = rememberFeelConfig()
    val effectiveMs = if (motionEnabled) feel.ms(safeDuration) else 0
    val travelPx = with(LocalDensity.current) { safeTravel.toPx().toInt() }
    val rootModifier = modifier.clipToBounds()

    if (effectiveMs <= 0) {
        if (!removed) Box(rootModifier) { content() }
        return
    }
    Box(rootModifier) {
        AnimatedVisibility(
            visible = !removed,
            enter = slideInHorizontally(
                animationSpec = tween(effectiveMs, easing = UndoDeleteEase),
                initialOffsetX = { -travelPx },
            ) + expandVertically(
                animationSpec = tween(effectiveMs, easing = UndoDeleteEase),
                expandFrom = Alignment.Top,
            ) + fadeIn(animationSpec = tween(effectiveMs, easing = UndoDeleteEase)),
            exit = slideOutHorizontally(
                animationSpec = tween(effectiveMs, easing = UndoDeleteEase),
                targetOffsetX = { -travelPx },
            ) + shrinkVertically(
                animationSpec = tween(effectiveMs, easing = UndoDeleteEase),
                shrinkTowards = Alignment.Top,
            ) + fadeOut(animationSpec = tween(effectiveMs, easing = UndoDeleteEase)),
        ) { content() }
    }
}

/**
 * `undo-delete` 的撤销提示条：条目移出后显示「已移出 …」并提供 48dp 高的可视化撤销按钮。
 * 提示条随入场/退场展开收起，不拦截列表本身；文案不进入动画快照，撤销由调用方恢复原条目。
 */
@Composable
fun QfUndoDeleteBar(
    message: String,
    visible: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String = "撤销",
    durationMs: Int = 320,
) {
    val safeDuration = durationMs.coerceIn(100, 1200)
    val motionEnabled = LocalMotionEnabled.current
    val feel = rememberFeelConfig()
    val effectiveMs = if (motionEnabled) feel.ms(safeDuration) else 0
    val shape = RoundedCornerShape(14.dp)
    val enter = if (effectiveMs > 0) {
        expandVertically(
            animationSpec = tween(effectiveMs, easing = UndoDeleteEase),
            expandFrom = Alignment.Top,
        ) + fadeIn(animationSpec = tween(effectiveMs, easing = UndoDeleteEase))
    } else {
        EnterTransition.None
    }
    val exit = if (effectiveMs > 0) {
        shrinkVertically(
            animationSpec = tween(effectiveMs, easing = UndoDeleteEase),
            shrinkTowards = Alignment.Top,
        ) + fadeOut(animationSpec = tween(effectiveMs, easing = UndoDeleteEase))
    } else {
        ExitTransition.None
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), shape)
                .padding(start = 12.dp, end = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onUndo) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
