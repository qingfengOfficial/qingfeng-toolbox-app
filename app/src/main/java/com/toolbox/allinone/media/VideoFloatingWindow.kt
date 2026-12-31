@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlin.math.roundToInt

/**
 * R84（参考版 视频小窗）：
 * 清风影厅（VideoCenterScreen）内的可拖动视频小窗。由 VideoCenterScreen 持有 ExoPlayer，
 * 小窗只是切换同一播放器的 PlayerView 宿主，不新申请系统悬浮窗 / 画中画权限，
 * 随 VideoCenterScreen 生命周期存在，不跨页面常驻。
 */
internal const val VIDEO_FLOATING_WINDOW_TITLE = "视频小窗"
internal const val VIDEO_FLOATING_WINDOW_ENLARGE = "放大小窗"
internal const val VIDEO_FLOATING_WINDOW_RESTORE = "恢复默认大小"
internal const val VIDEO_FLOATING_WINDOW_HIDE_CONTROLS = "隐藏控制"
internal const val VIDEO_FLOATING_WINDOW_SHOW_CONTROLS = "显示控制"

/** 小窗默认 / 放大宽度（dp）；屏幕过窄时按可用宽度收紧。 */
internal const val VIDEO_FLOATING_WINDOW_DEFAULT_WIDTH_DP = 184f
internal const val VIDEO_FLOATING_WINDOW_ENLARGED_WIDTH_DP = 288f

/**
 * 小窗可拖动范围：右 / 下锚点固定，只能向左、向上拖动。
 * 返回 (maxLeftDp, maxUpDp)，均为非负值；底部固定预留 92dp 避开影厅胶囊底栏，
 * 向上拖动时额外预留约 48dp 给手势导航条 / 状态栏，避免贴到屏幕顶边被裁切。
 */
internal fun videoFloatingWindowBounds(
    screenWidthDp: Float,
    screenHeightDp: Float,
    windowWidthDp: Float,
    windowHeightDp: Float,
): Pair<Float, Float> {
    val maxLeft = (screenWidthDp - windowWidthDp - 24f).coerceAtLeast(0f)
    val maxUp = (screenHeightDp - windowHeightDp - 140f).coerceAtLeast(0f)
    return maxLeft to maxUp
}

/** 夹紧拖动后的偏移（dp）；x 越小越靠左，y 越小越靠上，范围固定为 [-maxLeft, 0] / [-maxUp, 0]。 */
internal fun clampVideoFloatingWindowOffset(
    currentX: Float,
    currentY: Float,
    deltaX: Float,
    deltaY: Float,
    maxLeft: Float,
    maxUp: Float,
): Pair<Float, Float> {
    val left = maxLeft.coerceAtLeast(0f)
    val up = maxUp.coerceAtLeast(0f)
    return (currentX + deltaX).coerceIn(-left, 0f) to (currentY + deltaY).coerceIn(-up, 0f)
}

@Composable
internal fun VideoFloatingWindow(
    entry: VideoEntry,
    player: ExoPlayer,
    onRestoreFull: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    var enlarged by rememberSaveable(entry.url) { mutableStateOf(false) }
    var controlsVisible by rememberSaveable(entry.url) { mutableStateOf(true) }
    var dragX by rememberSaveable(entry.url) { mutableFloatStateOf(0f) }
    var dragY by rememberSaveable(entry.url) { mutableFloatStateOf(0f) }
    var isPlaying by remember(entry.url) { mutableStateOf(player.isPlaying) }

    val maxWidthDp = (configuration.screenWidthDp - 24).coerceAtLeast(120).toFloat()
    val widthDp = (if (enlarged) VIDEO_FLOATING_WINDOW_ENLARGED_WIDTH_DP else VIDEO_FLOATING_WINDOW_DEFAULT_WIDTH_DP)
        .coerceAtMost(maxWidthDp)
    val windowHeightDp = 44f + widthDp * 9f / 16f + if (controlsVisible) 44f else 0f
    val (maxLeftDp, maxUpDp) = videoFloatingWindowBounds(
        screenWidthDp = configuration.screenWidthDp.toFloat(),
        screenHeightDp = configuration.screenHeightDp.toFloat(),
        windowWidthDp = widthDp,
        windowHeightDp = windowHeightDp,
    )
    LaunchedEffect(maxLeftDp, maxUpDp) {
        val (nextX, nextY) = clampVideoFloatingWindowOffset(dragX, dragY, 0f, 0f, maxLeftDp, maxUpDp)
        if (nextX != dragX) dragX = nextX
        if (nextY != dragY) dragY = nextY
    }
    DisposableEffect(player, entry.url) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        isPlaying = player.isPlaying
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    Surface(
        modifier = modifier
            .width(widthDp.dp)
            .offset {
                with(density) {
                    IntOffset(dragX.dp.roundToPx(), dragY.dp.roundToPx())
                }
            }
            .shadow(12.dp, RoundedCornerShape(16.dp))
            .semantics { contentDescription = "$VIDEO_FLOATING_WINDOW_TITLE · ${entry.title}" },
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0D1017),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .pointerInput(maxLeftDp, maxUpDp) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val dxDp = dragAmount.x / density.density
                            val dyDp = dragAmount.y / density.density
                            val (nextX, nextY) = clampVideoFloatingWindowOffset(
                                currentX = dragX,
                                currentY = dragY,
                                deltaX = dxDp,
                                deltaY = dyDp,
                                maxLeft = maxLeftDp,
                                maxUp = maxUpDp,
                            )
                            dragX = nextX
                            dragY = nextY
                        }
                    }
                    .semantics { contentDescription = "拖动视频小窗" }
                    .padding(start = 8.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    Icons.Default.PictureInPictureAlt,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.80f),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = VIDEO_FLOATING_WINDOW_TITLE,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "关闭视频小窗",
                        tint = Color.White.copy(alpha = 0.86f),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            this.player = player
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            keepScreenOn = true
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        }
                    },
                    update = { view ->
                        if (view.player !== player) view.player = player
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        view.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    },
                )
                Box(
                    Modifier.fillMaxSize().clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { controlsVisible = !controlsVisible }
                )
                if (!controlsVisible) {
                    Surface(
                        onClick = { controlsVisible = true },
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                    ) {
                        Text(
                            text = VIDEO_FLOATING_WINDOW_SHOW_CONTROLS,
                            color = Color.White,
                            fontSize = 10.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (controlsVisible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = { if (player.isPlaying) player.pause() else player.play() },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    // 外层 44dp 命中区 + 内层小胶囊视觉，保持小窗紧凑同时不缩小触摸目标。
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { enlarged = !enlarged },
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = if (enlarged) VIDEO_FLOATING_WINDOW_RESTORE else VIDEO_FLOATING_WINDOW_ENLARGE,
                                color = Color.White,
                                fontSize = 10.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { controlsVisible = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = VIDEO_FLOATING_WINDOW_HIDE_CONTROLS,
                                color = Color.White,
                                fontSize = 10.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onRestoreFull),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.12f),
                        ) {
                            Icon(
                                Icons.Default.Fullscreen,
                                contentDescription = "返回播放页",
                                tint = Color.White,
                                modifier = Modifier.padding(6.dp).size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}