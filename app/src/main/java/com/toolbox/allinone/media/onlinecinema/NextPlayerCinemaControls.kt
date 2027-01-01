/*
 * Control-layer UI adapted from NextPlayer.
 *
 * Upstream: https://github.com/anilbeesetti/nextplayer
 * Reference commit: 472ef50b42858d08f2250287136461067a2cd39c (2027-01-01)
 * Copyright (C) Anil Kumar Beesetti and NextPlayer contributors
 * License: GNU General Public License v3.0 (see assets/licenses/NEXTPLAYER_GPL-3.0.txt)
 *
 * Modifications for 清风工具箱 (2027-01-01):
 * - Ported the top / middle / bottom control layout, circular PlayerButton,
 *   thin-track seek bar with 16dp thumb, time pill, episode pill and locked controls.
 * - Replaced NextPlayer's Media3 compose progress state / Koin ViewModel with the
 *   local ExoPlayer state already owned by OnlineCinemaPlayerScreen.
 * - Added local line selector slot, sleep timer / speed / aspect / cast / PiP actions.
 * - Kept the fast-forward, rewind, brightness and volume gesture HUDs in the host screen.
 *
 * This file is distributed under AGPL-3.0 as part of 清风工具箱; the adapted portions
 * remain available under GPL-3.0. See THIRD_PARTY_NOTICES.md.
 */
package com.toolbox.allinone.media.onlinecinema

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfSeekBar

/** NextPlayer 控制层的圆形半透明按钮底色。 */
internal val CinemaPlayerButtonBlackAlpha = Color.Black.copy(alpha = 0.3f)

/** NextPlayer 播放进度与激活态的浅亮强调色。 */
internal val CinemaPlayerAccent = Color(0xFFD6E4FF)

/**
 * 对应 NextPlayer `buttons/PlayerButton.kt`：40dp 圆形点击区、白色内容、
 * 默认透明底，可按需传入黑色半透明底或文字药丸底。
 */
@Composable
internal fun CinemaPlayerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(8.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val contentColor = if (enabled) Color.White else Color.White.copy(alpha = 0.38f)
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier = modifier
                .clip(CircleShape)
                .background(containerColor)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

/** 顶栏可内联展示的动作；窄屏（如竖屏手机）由 NextPlayer 同款宽度算式自动收进“更多”。 */
internal enum class CinemaPlayerTopAction(
    val contentDescription: String,
) {
    PLAYLIST("选集"),
    CAST("投屏到电视"),
}

@Composable
private fun CinemaPlayerTopActionIcon(action: CinemaPlayerTopAction) {
    when (action) {
        CinemaPlayerTopAction.PLAYLIST -> Icon(
            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
            contentDescription = action.contentDescription,
        )
        CinemaPlayerTopAction.CAST -> Icon(
            imageVector = Icons.Default.Cast,
            contentDescription = action.contentDescription,
        )
    }
}

/**
 * 对应 NextPlayer `ui/controls/ControlsTopView.kt`：
 * 返回圆钮 + 标题/副标题 +（可选）线路文本钮 + 自适应内联动作 + 更多。
 */
@Composable
internal fun CinemaNextControlsTop(
    title: String,
    onBackClick: () -> Unit,
    topActions: List<CinemaPlayerTopAction>,
    onAction: (CinemaPlayerTopAction) -> Unit,
    moreSlot: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    lineSlot: (@Composable () -> Unit)? = null,
    subtitle: @Composable RowScope.() -> Unit,
) {
    val systemBarsPadding = WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
    val extraTopPadding = if (systemBarsPadding.calculateTopPadding() == 0.dp) 16.dp else 0.dp
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val direction = LocalLayoutDirection.current
        val available = maxWidth - systemBarsPadding.calculateLeftPadding(direction) -
            systemBarsPadding.calculateRightPadding(direction) - 16.dp * 2
        val fixedWidth = 40.dp + 16.dp + 16.dp + (if (lineSlot != null) 76.dp else 0.dp)
        val actionSlots = ((available - fixedWidth - 160.dp) / 48.dp).toInt()
        val inlineActionCount = (actionSlots - 1).coerceAtLeast(0)
        Row(
            modifier = Modifier
                .padding(
                    start = systemBarsPadding.calculateLeftPadding(direction),
                    top = systemBarsPadding.calculateTopPadding(),
                    end = systemBarsPadding.calculateRightPadding(direction),
                )
                .padding(horizontal = 16.dp)
                .padding(top = extraTopPadding, bottom = 16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CinemaPlayerButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "返回",
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.ifBlank { "在线影视" },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    content = subtitle,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (lineSlot != null) {
                    lineSlot()
                }
                topActions.take(inlineActionCount).forEach { action ->
                    CinemaPlayerButton(onClick = { onAction(action) }) {
                        CinemaPlayerTopActionIcon(action)
                    }
                }
                moreSlot()
            }
        }
    }
}

/**
 * 对应 NextPlayer `ui/controls/ControlsMiddleView.kt`：
 * 上一集 48dp + 播放/暂停 64dp 主按钮 + 下一集 48dp，间距 40dp。
 */
@Composable
internal fun CinemaNextControlsMiddle(
    isPlaying: Boolean,
    canPrevious: Boolean,
    canNext: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(40.dp, alignment = Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CinemaPlayerButton(
            onClick = onPrevious,
            enabled = canPrevious,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "上一集",
                modifier = Modifier.size(28.dp),
            )
        }
        CinemaPlayerButton(
            onClick = onPlayPause,
            modifier = Modifier.size(64.dp),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "暂停" else "播放",
                modifier = Modifier.size(48.dp),
            )
        }
        CinemaPlayerButton(
            onClick = onNext,
            enabled = canNext,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "下一集",
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/**
 * 对应 NextPlayer `ui/controls/PlayerSeekbar.kt` 的 SimpleSlider：
 * 4dp 半透明白轨 + 白色主轨 + 16dp 白色圆钮（聚焦放大到 22dp）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CinemaNextSeekbar(
    positionMs: Long,
    durationMs: Long,
    onScrub: (Long) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = durationMs.coerceAtLeast(1L).toFloat()
    val safeDuration = durationMs.coerceAtLeast(0L)
    val value = positionMs.coerceIn(0L, safeDuration).toFloat()
    var focused by remember { mutableStateOf(false) }
    val thumbSize by animateDpAsState(
        targetValue = if (focused) 22.dp else 16.dp,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "cinemaSeekThumb",
    )
    val interactionSource = remember { MutableInteractionSource() }
    QfSeekBar(
        value = value,
        onValueChange = { onScrub(it.toLong()) },
        onValueChangeFinished = onScrubFinished,
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .semantics { contentDescription = "播放进度" },
        enabled = durationMs > 0L,
        valueRange = 0f..total,
        interactionSource = interactionSource,
        thumb = {
            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .shadow(4.dp, CircleShape)
                    .background(Color.White, CircleShape)
                    .then(
                        if (focused) {
                            Modifier.border(2.dp, CinemaPlayerAccent, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
            )
        },
        track = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.5f)),
            ) {
                if (durationMs > 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = (value / total).coerceIn(0f, 1f))
                            .height(4.dp)
                            .background(CinemaPlayerAccent),
                    )
                }
            }
        },
    )
}

/**
 * 对应 NextPlayer `ui/controls/ControlsBottomView.kt`：
 * 时间药丸（可点击切换正计时/剩余时间）+ 当前集药丸 + 进度条 + 底部可横滑动作行。
 */
@Composable
internal fun CinemaNextControlsBottom(
    positionMs: Long,
    durationMs: Long,
    showRemainingTime: Boolean,
    isLive: Boolean,
    onToggleTimeDisplay: () -> Unit,
    onScrub: (Long) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
    chapterLabel: String? = null,
    onChapterClick: (() -> Unit)? = null,
    actions: @Composable () -> Unit,
) {
    val systemBarsPadding = WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
    val direction = LocalLayoutDirection.current
    val bottomPadding = if (systemBarsPadding.calculateBottomPadding() == 0.dp) 16.dp else 0.dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = systemBarsPadding.calculateLeftPadding(direction),
                end = systemBarsPadding.calculateRightPadding(direction),
                bottom = systemBarsPadding.calculateBottomPadding(),
            )
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (durationMs > 0L && !isLive) {
                val displayed = positionMs.coerceIn(0L, durationMs)
                val timeText = buildString {
                    if (showRemainingTime) {
                        append("-")
                        append(formatCinemaPlayerTime((durationMs - displayed).coerceAtLeast(0L)))
                    } else {
                        append(formatCinemaPlayerTime(displayed))
                    }
                    append(" / ")
                    append(formatCinemaPlayerTime(durationMs))
                }
                CinemaPlayerButton(
                    onClick = onToggleTimeDisplay,
                    containerColor = CinemaPlayerButtonBlackAlpha,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                    )
                }
            } else if (isLive) {
                CinemaPlayerButton(
                    onClick = onToggleTimeDisplay,
                    containerColor = CinemaPlayerButtonBlackAlpha,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "直播中",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
            if (!chapterLabel.isNullOrBlank() && onChapterClick != null) {
                CinemaPlayerButton(
                    onClick = onChapterClick,
                    containerColor = CinemaPlayerButtonBlackAlpha,
                    contentPadding = PaddingValues(start = 8.dp, top = 1.dp, end = 2.dp, bottom = 1.dp),
                ) {
                    Row(
                        modifier = Modifier.widthIn(max = 180.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = chapterLabel,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
        if (durationMs > 0L && !isLive) {
            CinemaNextSeekbar(
                positionMs = positionMs,
                durationMs = durationMs,
                onScrub = onScrub,
                onScrubFinished = onScrubFinished,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(state = rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            actions()
        }
    }
}

/**
 * 对应 NextPlayer `PlayerLockedControls.kt`：锁屏后只在左上角保留一个解锁圆钮。
 */
@Composable
internal fun CinemaNextLockedControls(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(top = 24.dp),
    ) {
        CinemaPlayerButton(
            onClick = onUnlock,
            containerColor = Color.Black.copy(alpha = 0.5f),
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "解锁控制",
            )
        }
    }
}
