package com.toolbox.allinone.media

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import kotlin.math.roundToInt

internal const val RADIO_FLOATING_BALL_CLOSE = "关闭悬浮球"
internal const val RADIO_FLOATING_BALL_COLLAPSE = "收回悬浮球"
internal const val RADIO_FLOATING_BALL_EXPAND = "展开播放控制"
internal const val RADIO_FLOATING_BALL_OPEN = "打开播放器"

/**
 * R85（参考版 电台悬浮球）：
 * 电台页面内的悬浮播放球，不申请系统悬浮窗权限，随 RadioScreen 生命周期存在。
 * 收起后显示可拖动圆形球；点击「展开播放控制」出现紧凑控制面板；
 * 面板右上角「收回悬浮球」重新折叠为圆形球。
 */
@Composable
internal fun RadioFloatingBall(
    station: RadioStation,
    isPlaying: Boolean,
    isBuffering: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.7f, 1.35f)
    var dragX by rememberSaveable { mutableFloatStateOf(0f) }
    var dragY by rememberSaveable { mutableFloatStateOf(0f) }
    val maxLeft = with(density) {
        (configuration.screenWidthDp.dp - 82.dp).toPx().coerceAtLeast(0f)
    }
    val maxUp = with(density) {
        (configuration.screenHeightDp.dp - 230.dp).toPx().coerceAtLeast(0f)
    }
    val maxDown = with(density) { 96.dp.toPx() }
    // 展开面板 268dp 宽：与音乐悬浮球一致，沿用拖动后的位置并把面板限制在屏幕内。
    val panelMaxLeft = with(density) {
        (configuration.screenWidthDp.dp - 268.dp - 28.dp).toPx().coerceAtLeast(0f)
    }
    val panelMaxUp = with(density) {
        (configuration.screenHeightDp.dp - 270.dp).toPx().coerceAtLeast(0f)
    }
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val cardShape = RoundedCornerShape(22.dp)
    val positionModifier = if (expanded) {
        Modifier.offset {
            IntOffset(
                dragX.coerceIn(-panelMaxLeft, 0f).roundToInt(),
                dragY.coerceIn(-panelMaxUp, 0f).roundToInt(),
            )
        }
    } else {
        Modifier.offset {
            IntOffset(
                dragX.coerceIn(-maxLeft, 0f).roundToInt(),
                dragY.coerceIn(-maxUp, maxDown).roundToInt(),
            )
        }
    }
    LaunchedEffect(configuration.screenWidthDp, configuration.screenHeightDp, expanded) {
        val boundLeft = if (expanded) panelMaxLeft else maxLeft
        val boundUp = if (expanded) panelMaxUp else maxUp
        val boundDown = if (expanded) 0f else maxDown
        val nextX = dragX.coerceIn(-boundLeft, 0f)
        val nextY = dragY.coerceIn(-boundUp, boundDown)
        if (nextX != dragX || nextY != dragY) {
            dragX = nextX
            dragY = nextY
        }
    }

    AnimatedContent(
        targetState = expanded,
        modifier = modifier.then(positionModifier),
        transitionSpec = {
            if (!motionEnabled) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                val enterMs = (180 * motionScale).toInt().coerceAtLeast(80)
                val exitMs = (120 * motionScale).toInt().coerceAtLeast(60)
                (fadeIn(tween(enterMs)) + scaleIn(initialScale = 0.92f, animationSpec = tween(enterMs))) togetherWith
                    (fadeOut(tween(exitMs)) + scaleOut(targetScale = 0.92f, animationSpec = tween(exitMs)))
            }
        },
        label = "radioFloatingBallMode",
        contentAlignment = Alignment.BottomEnd,
    ) { isExpanded ->
        if (isExpanded) {
            Surface(
                modifier = Modifier
                    .width(268.dp)
                    .shadow(10.dp, cardShape)
                    .semantics { contentDescription = "电台悬浮球控制面板" },
                shape = cardShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                tonalElevation = 3.dp,
            ) {
                Column(Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = accent.copy(alpha = 0.14f),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isBuffering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = accent,
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Radio,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = station.name,
                                color = ink,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = when {
                                    isBuffering -> "正在缓冲…"
                                    isPlaying -> "正在播放"
                                    else -> listOf(station.metaLine.ifBlank { "在线电台" }, "已暂停").filter { it.isNotBlank() }.joinToString(" · ")
                                },
                                color = muted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onExpandedChange(false) },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = RADIO_FLOATING_BALL_COLLAPSE,
                                tint = muted,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(onClick = onToggle, modifier = Modifier.size(44.dp)) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "暂停" else "播放",
                                tint = accent,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        IconButton(onClick = onOpen, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Default.KeyboardArrowUp,
                                contentDescription = RADIO_FLOATING_BALL_OPEN,
                                tint = ink,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = RADIO_FLOATING_BALL_CLOSE,
                                tint = muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        } else {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .semantics { contentDescription = RADIO_FLOATING_BALL_EXPAND }
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(2.dp, accent.copy(alpha = 0.72f), CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClickLabel = RADIO_FLOATING_BALL_EXPAND,
                    ) { onExpandedChange(true) }
                    .pointerInput(maxLeft, maxUp, maxDown) {
                        detectDragGestures { change, amount ->
                            change.consume()
                            val next = clampFloatingBallDrag(
                                currentX = dragX,
                                currentY = dragY,
                                deltaX = amount.x,
                                deltaY = amount.y,
                                maxLeft = maxLeft,
                                maxUp = maxUp,
                                maxDown = maxDown,
                            )
                            dragX = next.first
                            dragY = next.second
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Radio,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(27.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(1.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}