package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.LocalThemeDark

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController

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
    if (visible && state.uri != null) {
        val isDark = LocalThemeDark.current
        // 音乐模块专属主题（Compose 状态驱动即时刷新）：原生=不透明实色 / 玻璃=玻璃渐变 / iOS=玻璃渐变
        val isNative = MusicThemeState.isNative()
        val isIos = MusicThemeState.isIos()
        val isVoyage = MusicThemeState.isVoyage()
        val shape = when {
            isVoyage -> RoundedCornerShape(18.dp)
            isNative -> RoundedCornerShape(12.dp)
            isIos -> MobiGlass.iosShape()
            else -> RoundedCornerShape(22.dp)
        }
        val ink = if (isVoyage) MusicVoyage.ink(isDark) else MobiGlass.iconTint(isDark, true)
        val inkMuted = if (isVoyage) MusicVoyage.muted(isDark) else MobiGlass.iconTint(isDark, false)

        // round10s 重写：Box + glassBrush 玻璃结构（对照 LiquidCapsuleNav），杜绝实色黑块
        Box(
            modifier = modifier
                .width((LocalConfiguration.current.screenWidthDp.dp - 48.dp).coerceAtMost(360.dp))
                .shadow(
                    // Round12：4dp 轻投影（与底部导航统一玻璃材质）
                    elevation = if (isVoyage) 2.dp else 4.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = if (isVoyage) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.08f)
                        else if (isIos) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.28f) else MobiGlass.shadowAmbient(isDark),
                    spotColor = if (isVoyage) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.10f)
                        else if (isIos) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.32f) else MobiGlass.shadowSpot(isDark),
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
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    // 播放条本体点击进入播放器（扩大触发范围：封面/标题/进度条区域皆可点）
                    state.uri?.let { navController.navigate(MediaPlayerRoute.create(it)) { launchSingleTop = true } }
                }
                .pointerInput(state.uri, state.queueIndex) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            dx += amount
                        },
                        onDragEnd = {
                            // Round12：60dp 阈值（按密度换算），3.5x 屏约 210px，滚动列表斜拖不再误切歌
                            val threshold = 60.dp.toPx()
                            when {
                                dx <= -threshold -> onNext()
                                dx >= threshold -> onPrevious()
                            }
                            dx = 0f
                        },
                        onDragCancel = { dx = 0f },
                    )
                }
        ) {
            Box(Modifier.padding(start = 7.dp, end = 3.dp)) {
                Row(
                    modifier = Modifier.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SongCoverImage(
                        uri = state.uri,
                        coverUrl = state.coverUrl,
                        size = 42.dp,
                        // 【封面补全】本地歌曲无内嵌封面时，靠 title/artist 触发 LocalCoverResolver 网络搜图补全
                        title = state.title,
                        artist = state.artist,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = state.title.ifBlank { "正在播放" },
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                        )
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
                    IconButton(onClick = onToggle) {
                        Icon(
                            if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isPlaying) "暂停" else "播放",
                            tint = ink,
                        )
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.FastForward, contentDescription = "下一首", modifier = Modifier.size(20.dp), tint = ink)
                    }
                    IconButton(onClick = {
                        state.uri?.let { navController.navigate(MediaPlayerRoute.create(it)) { launchSingleTop = true } }
                    }, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "打开播放器", modifier = Modifier.size(22.dp), tint = ink)
                    }
                    // 【用户反馈】关闭按钮：停止播放并收起播放条（stop() 会清空 state.uri，hasMiniPlayer 转 false 自动隐藏）
                    IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "关闭播放条", modifier = Modifier.size(20.dp), tint = inkMuted)
                    }
                }
                if (state.durationMs > 0L) {
                    LinearProgressIndicator(
                        progress = { com.toolbox.allinone.ui.animation.safeProgress(state.positionMs.toFloat() / state.durationMs.toFloat()) },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    )
                }
            }
        }
    }
}