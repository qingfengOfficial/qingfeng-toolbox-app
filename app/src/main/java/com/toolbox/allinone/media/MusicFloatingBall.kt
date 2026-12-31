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
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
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

/**
 * R82（参考版 音乐悬浮球）：
 * 音乐模块内的悬浮球，不申请系统悬浮窗权限，随 MusicHomeScreen 生命周期存在。
 * 收起后显示可拖动圆形封面球；点击「展开播放控制」显示紧凑播放面板；
 * 面板右上角「收回悬浮球」重新折叠为圆形球。
 */
@Composable
internal fun MusicFloatingBall(
    state: MediaPlaybackState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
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
    // 展开面板 268dp 宽：把面板限制在屏幕内（左右各留 12dp，顶部留 52dp，不压住底部导航）。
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
    // 交互修复：展开面板沿用悬浮球拖动后的位置（按面板尺寸 clamp），不再跳回右下角；
    // 折叠态仍用球自身边界。旋转/分屏后自动把旧像素偏移收回到新边界内。
    val positionModifier = if (expanded) {
        // 在布局阶段的 offset lambda 内读取并 clamp，拖动期间只重新布局，不重组整个悬浮球。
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

    if (state.uri == null) return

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
        label = "musicFloatingBallMode",
        contentAlignment = Alignment.BottomEnd,
    ) { isExpanded ->
        if (isExpanded) {
            Surface(
                modifier = Modifier
                    .width(268.dp)
                    .shadow(10.dp, cardShape),
                shape = cardShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                tonalElevation = 3.dp,
            ) {
                Column(Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SongCoverImage(
                            uri = state.uri,
                            coverUrl = state.coverUrl,
                            size = 40.dp,
                            title = state.title,
                            artist = state.artist,
                            corner = 9.dp,
                        )
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = state.title.ifBlank { "正在播放" },
                                color = ink,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOf(
                                    state.artist.ifBlank { "未知歌手" },
                                    state.playbackQuality.takeIf { it.isNotBlank() },
                                ).filterNotNull().joinToString(" · "),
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
                                contentDescription = "收回悬浮球",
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
                                if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (state.isPlaying) "暂停" else "播放",
                                tint = accent,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        IconButton(onClick = onNext, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Default.FastForward,
                                contentDescription = "下一首",
                                tint = ink,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(onClick = onOpen, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Default.KeyboardArrowUp,
                                contentDescription = "打开播放器",
                                tint = ink,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "关闭播放条",
                                tint = muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (state.durationMs > 0L) {
                        val progress = (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp)
                                .height(2.dp),
                            color = accent,
                            trackColor = accent.copy(alpha = 0.12f),
                            gapSize = (-1).dp,
                            drawStopIndicator = {},
                        )
                    }
                }
            }
        } else {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .semantics { contentDescription = "展开播放控制：${state.title.ifBlank { "正在播放" }}" }
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(2.dp, accent.copy(alpha = 0.72f), CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClickLabel = "展开播放控制",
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
                SongCoverImage(
                    uri = state.uri,
                    coverUrl = state.coverUrl,
                    size = 50.dp,
                    title = state.title,
                    artist = state.artist,
                    corner = 25.dp,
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
                    Icon(
                        if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "暂停" else "播放",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

/** 圆形悬浮球拖动边界：右边界固定为初始锚点，向左/上可拖，向下保留 96dp 余量。 */
internal fun clampFloatingBallDrag(
    currentX: Float,
    currentY: Float,
    deltaX: Float,
    deltaY: Float,
    maxLeft: Float,
    maxUp: Float,
    maxDown: Float,
): Pair<Float, Float> {
    val left = maxLeft.coerceAtLeast(0f)
    val up = maxUp.coerceAtLeast(0f)
    val down = maxDown.coerceAtLeast(0f)
    val x = (currentX + deltaX).coerceIn(-left, 0f)
    val y = (currentY + deltaY).coerceIn(-up, down)
    return x to y
}