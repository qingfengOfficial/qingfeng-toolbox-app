package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.LocalThemeDark

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.toolbox.allinone.feel.FeelSpec
import com.toolbox.allinone.ui.theme.LocalHapticEnabled
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.ui.theme.QfShapes26

@Composable
fun MediaMiniPlayer(
    media: androidx.media3.common.Player,
    stateFlow: kotlinx.coroutines.flow.StateFlow<MediaPlaybackState>,
    navController: NavController,
    visible: Boolean,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit = {},
    onCollapseToBall: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val state by stateFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // 【ANR 防护】原先在 remember{} 组合期（主线程）直接调 sourceLabelForUrl（prefs 读 + JSON 解析），
    // 每次切换 uri/playbackSource 都在主线程做磁盘 I/O。改为异步取，首帧用快路径文案。
    var sourceLabel by androidx.compose.runtime.remember(state.uri?.toString(), state.playbackSource) {
        androidx.compose.runtime.mutableStateOf(state.playbackSource.takeIf { it.isNotBlank() } ?: "本地")
    }
    LaunchedEffect(state.uri?.toString(), state.playbackSource) {
        val direct = state.playbackSource.takeIf { it.isNotBlank() }
        sourceLabel = if (direct != null) {
            direct
        } else {
            val uri = state.uri
            if (uri == null) "本地" else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { MusicApiClient.sourceLabelForUrl(context, uri.toString()) }.getOrNull() ?: "本地"
            }
        }
    }
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrevious by rememberUpdatedState(onPrevious)
    val haptics = LocalHapticFeedback.current
    val hapticEnabled = LocalHapticEnabled.current
    // 迷你播放器左右滑动切歌：TRACK 直接跟手平移（graphicsLayer 绘制期读状态，不重组整条），
    // RELEASE 按 60dp 位移或 0.998 动量投影提交，轻扫也能切歌；回弹/取消立即复位。
    var miniDragDx by remember { mutableFloatStateOf(0f) }
    var miniDragging by remember { mutableStateOf(false) }
    val miniSwipeModifier = Modifier
        .graphicsLayer { translationX = if (miniDragging) miniDragDx else 0f }
        .pointerInput(state.uri, state.queueIndex, hapticEnabled) {
            miniDragging = false
            miniDragDx = 0f
            var dx = 0f
            var velocity = 0f
            var lastTime = 0L
            val maxDrag = size.width.coerceAtLeast(1) * 0.5f
            detectHorizontalDragGestures(
                onDragStart = {
                    dx = 0f
                    velocity = 0f
                    lastTime = 0L
                    miniDragDx = 0f
                    miniDragging = true
                },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    dx = (dx + amount).coerceIn(-maxDrag, maxDrag)
                    miniDragDx = dx
                    val now = change.uptimeMillis
                    if (lastTime > 0L) {
                        val dt = (now - lastTime).coerceAtLeast(1L)
                        val instant = amount * 1000f / dt.toFloat()
                        velocity = velocity * 0.65f + instant * 0.35f
                    } else {
                        velocity = 0f
                    }
                    lastTime = now
                },
                onDragEnd = {
                    val threshold = 60.dp.toPx()
                    val sameDirection = dx != 0f && (dx > 0f) == (velocity > 0f)
                    val projected = dx + FeelSpec.project(velocity)
                    val goNext = dx <= -threshold || (sameDirection && velocity < 0f && projected <= -threshold)
                    val goPrevious = dx >= threshold || (sameDirection && velocity > 0f && projected >= threshold)
                    miniDragging = false
                    miniDragDx = 0f
                    when {
                        goNext -> {
                            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnNext()
                        }
                        goPrevious -> {
                            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnPrevious()
                        }
                    }
                },
                onDragCancel = {
                    miniDragging = false
                    miniDragDx = 0f
                },
            )
        }
    if (visible && state.uri != null) {
        if (MusicThemeState.isVoyage()) {
            val openPlayer: () -> Unit = {
                val uri = state.uri
                if (uri != null) {
                    navController.navigate(MediaPlayerRoute.create(uri)) { launchSingleTop = true }
                }
            }
            MusicVoyageMiniPlayer(
                model = MusicVoyageMiniModel(
                    title = state.title,
                    artist = state.artist,
                    album = state.album.ifBlank { sourceLabel },
                    quality = state.playbackQuality,
                    coverUrl = state.coverUrl,
                    isPlaying = state.isPlaying,
                    progress = if (state.durationMs > 0L) {
                        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f,
                ),
                onOpen = openPlayer,
                onToggle = onToggle,
                onNext = onNext,
                onClose = onClose,
                onCollapse = onCollapseToBall,
                modifier = modifier
                    .width((LocalConfiguration.current.screenWidthDp.dp - 24.dp).coerceAtMost(390.dp))
                    .then(miniSwipeModifier),
            )
            return
        }
        val isDark = LocalThemeDark.current
        // 音乐模块专属主题（Compose 状态驱动即时刷新）：原生=不透明实色 / 玻璃=玻璃渐变 / iOS=玻璃渐变
        val isNative = MusicThemeState.isNative()
        val isIos = MusicThemeState.isIos()
        val isVoyage = MusicThemeState.isVoyage()
        val shape = when {
            isVoyage -> RoundedCornerShape(18.dp)
            isNative -> RoundedCornerShape(12.dp)
            isIos -> MobiGlass.iosShape()
            // R125：液态玻璃档浮层走 G2 连续圆角 28dp
            else -> QfShapes26.card
        }
        val ink = if (isVoyage) MusicVoyage.ink(isDark) else MobiGlass.iconTint(isDark, true)
        val inkMuted = if (isVoyage) MusicVoyage.muted(isDark) else MobiGlass.iconTint(isDark, false)
        val motionEnabled = LocalMotionEnabled.current
        val motionScale = LocalMotionScale.current.coerceIn(0.7f, 1.35f)
        val targetProgress = if (state.durationMs > 0L) {
            (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
        // R62：进度条用缓动追赶播放位置，避免每秒跳变；关闭动效时直接 snap。
        val animatedProgress by animateFloatAsState(
            targetValue = targetProgress,
            animationSpec = if (motionEnabled) {
                tween((480 / motionScale).toInt().coerceAtLeast(150), easing = LinearEasing)
            } else {
                snap()
            },
            label = "miniProgress",
        )

        // 交互修复：不再给整条播放条挂 clickable（会和播放/下一首/关闭等子按钮抢点击）
        // 只在「封面 + 标题信息区」响应打开播放器；控制按钮区域独立响应，点击不再互相干扰。
        val openPlayer: () -> Unit = {
            state.uri?.let { navController.navigate(MediaPlayerRoute.create(it)) { launchSingleTop = true } }
        }
        // round10s 重写：Box + glassBrush 玻璃结构（对照 LiquidCapsuleNav），杜绝实色黑块
        Box(
            modifier = modifier
                .width((LocalConfiguration.current.screenWidthDp.dp - 24.dp).coerceAtMost(390.dp))
                .then(miniSwipeModifier)
                .shadow(
                    // Round12：4dp 轻投影（与底部导航统一玻璃材质）
                    elevation = if (isVoyage) 2.dp else 4.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = if (isVoyage) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.08f)
                        else MobiGlass.shadowAmbient(isDark),
                    spotColor = if (isVoyage) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.10f)
                        else MobiGlass.shadowSpot(isDark),
                )
                .clip(shape)
                .musicGlassSurface(shape)
                .then(if (isVoyage) Modifier.border(1.dp, MusicVoyage.line(isDark), shape) else Modifier)
                .background(
                    when {
                        isVoyage -> MusicVoyage.panelBrush(isDark)
                        isNative -> androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.surface)
                        isIos -> MobiGlass.iosBrush(isDark)
                        else -> MobiGlass.glassBrush(isDark)
                    }
                )
        ) {
            Box(Modifier.padding(start = 7.dp, end = 4.dp)) {
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = "打开播放器",
                                onClick = openPlayer,
                            )
                            .semantics { contentDescription = "打开播放器：${state.title.ifBlank { "正在播放" }}" },
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        SongCoverImage(
                            uri = state.uri,
                            coverUrl = state.coverUrl,
                            size = 42.dp,
                            // 【封面补全】本地歌曲无内嵌封面时，靠 title/artist 触发 LocalCoverResolver 网络搜图补全
                            title = state.title,
                            artist = state.artist,
                        )
                        // R82：收起悬浮球做成封面右上角角标，不挤占标题宽度；点击由角标自己消费，不会误触打开播放器。
                        onCollapseToBall?.let { collapse ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable(onClick = collapse)
                                    .semantics { contentDescription = "收回悬浮球" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.PictureInPictureAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClickLabel = "打开播放器",
                                onClick = openPlayer,
                            ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MiniEqualizerBars(
                                playing = state.isPlaying,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(13.dp).height(12.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            AnimatedContent(
                                targetState = state.title.ifBlank { "正在播放" },
                                transitionSpec = {
                                    if (!motionEnabled) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        fadeIn(tween((170 * motionScale).toInt().coerceAtLeast(80))) togetherWith
                                            fadeOut(tween((110 * motionScale).toInt().coerceAtLeast(60)))
                                    }
                                },
                                label = "miniTitleCrossfade",
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) { title ->
                                Text(
                                    text = title,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ink,
                                )
                            }
                        }
                        val secondaryInfo = buildList {
                            add(state.artist.ifBlank { "未知歌手" })
                            val album = state.album.takeIf { it.isNotBlank() }
                            if (album != null) add(album) else add(sourceLabel)
                            state.playbackQuality.takeIf { it.isNotBlank() }?.let { add(it) }
                        }.joinToString(" · ")
                        Text(
                            text = secondaryInfo,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = inkMuted,
                        )
                    }
                    IconButton(onClick = onToggle, modifier = Modifier.size(44.dp)) {
                        AnimatedContent(
                            targetState = state.isPlaying,
                            transitionSpec = {
                                if (!motionEnabled) {
                                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                } else {
                                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.82f, animationSpec = tween(160))) togetherWith
                                        (fadeOut(tween(90)) + scaleOut(targetScale = 0.82f, animationSpec = tween(90)))
                                }
                            },
                            label = "miniPlayPause",
                        ) { playing ->
                            Icon(
                                if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (playing) "暂停" else "播放",
                                tint = ink,
                            )
                        }
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.FastForward, contentDescription = "下一首", modifier = Modifier.size(20.dp), tint = ink)
                    }
                    IconButton(onClick = openPlayer, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "打开播放器", modifier = Modifier.size(22.dp), tint = ink)
                    }
                    // 【用户反馈】关闭按钮：停止播放并收起播放条（stop() 会清空 state.uri，hasMiniPlayer 转 false 自动隐藏）
                    IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "关闭播放条", modifier = Modifier.size(20.dp), tint = inkMuted)
                    }
                }
                if (state.durationMs > 0L) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        gapSize = (-1).dp,
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}