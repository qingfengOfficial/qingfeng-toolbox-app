package com.toolbox.allinone.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.animation.AnimatedItemVisibility
import com.toolbox.allinone.ui.theme.LocalThemeDark
import java.util.Calendar
import java.util.Locale

/**
 * 暖纸 风格的音乐页面组件（v39 精修）：
 * - Masthead：杂志刊头，版本签 + 日期 + 大标题 + 诗句引线 + 纸面数据栏；
 * - Hero：每日推荐主卡（陶土红渐变 + 黑胶探出 + 叠层封套）；
 * - PlaylistShelf：带编号的横向歌单架；
 * - LibraryStats：单张纸面唱片架账簿。
 *
 * 只在 MusicThemeState.is暖纸() 时由页面调用；不改变其它三套主题的布局。
 */

private fun voyageDateLabel(): String {
    val c = Calendar.getInstance()
    val week = when (c.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "周一"
        Calendar.TUESDAY -> "周二"
        Calendar.WEDNESDAY -> "周三"
        Calendar.THURSDAY -> "周四"
        Calendar.FRIDAY -> "周五"
        Calendar.SATURDAY -> "周六"
        else -> "周日"
    }
    return "${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日 · $week"
}

@Composable
fun MusicVoyageMasthead(
    greeting: String,
    poem: String,
    songCount: Int,
    favoriteCount: Int,
    playlistCount: Int,
    modifier: Modifier = Modifier,
    songLabel: String = "热歌",
    sourceLabel: String = "",
) {
    val dark = LocalThemeDark.current
    val accent = musicUiAccent(dark)
    val edition = when {
        greeting.contains("早") || greeting.contains("晨") || greeting.contains("午") -> "MORNING EDITION"
        greeting.contains("晚") || greeting.contains("夜") -> "EVENING EDITION"
        else -> "DAILY EDITION"
    }
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "清风音乐",
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.width(18.dp).height(1.dp).background(musicUiLine(dark)))
            Spacer(Modifier.weight(1f))
            Text(
                edition,
                color = accent.copy(alpha = 0.82f),
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )
        }
        Spacer(Modifier.height(11.dp))
        Text(
            "$greeting，听点好的",
            color = musicUiInk(dark),
            fontFamily = musicUiDisplayFamily(),
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(2.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent.copy(alpha = 0.55f))
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    poem,
                    color = musicUiInk(dark).copy(alpha = 0.78f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    listOf(sourceLabel.takeIf { it.isNotBlank() }, voyageDateLabel())
                        .filterNotNull().joinToString(" · "),
                    color = musicUiMuted(dark),
                    fontSize = 8.5.sp,
                    letterSpacing = 0.7.sp,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(musicUiCard(dark, if (dark) 0.72f else 0.56f))
                .border(1.dp, musicUiLine(dark), RoundedCornerShape(16.dp))
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VoyageStat(songLabel, songCount, dark, Modifier.weight(1f))
            VoyageStatDivider(dark)
            VoyageStat("收藏", favoriteCount, dark, Modifier.weight(1f))
            VoyageStatDivider(dark)
            VoyageStat("歌单", playlistCount, dark, Modifier.weight(1f))
        }
    }
}

@Composable
private fun VoyageStatDivider(dark: Boolean) {
    Box(
        Modifier
            .width(1.dp)
            .height(24.dp)
            .background(musicUiLine(dark))
    )
}

@Composable
private fun VoyageStat(label: String, value: Int, dark: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (value > 0) value.toString().padStart(2, '0') else "—",
            color = musicUiInk(dark),
            fontFamily = musicUiDisplayFamily(),
            fontSize = 19.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(1.dp))
        Text(label, color = musicUiMuted(dark), fontSize = 9.sp, letterSpacing = 0.8.sp)
    }
}

@Composable
fun MusicVoyageHero(
    song: OnlineSong,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    eyebrow: String = "DAILY MIX · 今日推荐",
    supportingText: String = "",
) {
    val dark = LocalThemeDark.current
    val voyage = MusicThemeState.isVoyage()
    val heroInk = if (voyage) MusicVoyage.Cream else MaterialTheme.colorScheme.onSurface
    val heroMuted = if (voyage) MusicVoyage.Cream.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
    val heroEyebrow = if (voyage) MusicVoyage.Cream.copy(alpha = 0.78f) else musicUiAccent(dark)
    val heroAccentLine = if (voyage) MusicVoyage.Cream.copy(alpha = 0.50f) else musicUiAccent(dark)
    val heroBorder = if (voyage) Color.White.copy(alpha = 0.12f) else musicUiLine(dark)
    val heroRing = if (voyage) Color.White.copy(alpha = 0.10f) else musicUiLine(dark).copy(alpha = 0.55f)
    val heroBg = if (voyage) MusicVoyage.heroBrush(dark) else Brush.linearGradient(
        listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.20f),
        )
    )
    val ctaBg = if (voyage) MusicVoyage.Cream else MaterialTheme.colorScheme.primary
    val ctaInk = if (voyage) MusicVoyage.ClayDeep else MaterialTheme.colorScheme.onPrimary
    val ghostBg = if (voyage) Color.White.copy(alpha = 0.10f) else Color.Transparent
    val ghostLine = if (voyage) MusicVoyage.Cream.copy(alpha = 0.20f) else musicUiLine(dark)
    val ghostInk = if (voyage) MusicVoyage.Cream.copy(alpha = 0.90f) else MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(26.dp)
    Surface(
        onClick = onPlay,
        shape = shape,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(196.dp)
                .clip(shape)
                .background(heroBg)
                .border(1.dp, heroBorder, shape)
        ) {
            // 右下角同心圆弧 + 左侧细金线，唱片/年轮式编辑装饰。
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 4.dp)
                    .size(164.dp)
                    .border(1.dp, heroRing, CircleShape)
            )
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 20.dp, top = 20.dp)
                    .width(22.dp)
                    .height(2.dp)
                    .background(heroAccentLine)
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 14.dp, top = 26.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        eyebrow,
                        color = heroEyebrow,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                    )
                    Spacer(Modifier.height(9.dp))
                    Text(
                        song.title.ifBlank { "未命名单曲" },
                        color = heroInk,
                        fontFamily = musicUiDisplayFamily(),
                        fontSize = 24.sp,
                        lineHeight = 29.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        listOf(supportingText, song.artist, song.album)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                            .ifBlank { "清风音乐推荐" },
                        color = heroMuted,
                        fontSize = 9.5.sp,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(15.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ctaBg,
                            modifier = Modifier.height(35.dp),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    null,
                                    tint = ctaInk,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    "立即播放",
                                    color = ctaInk,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(Modifier.width(7.dp))
                        Surface(
                            onClick = onShuffle,
                            shape = RoundedCornerShape(50),
                            color = ghostBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ghostLine),
                            modifier = Modifier.height(35.dp),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.Shuffle,
                                    null,
                                    tint = ghostInk,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "换一批",
                                    color = ghostInk,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                // 叠层封套 + 探出的黑胶盘：和播放页唱片语言一致。
                Box(
                    Modifier.width(122.dp).height(118.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // 后层纸衬
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 2.dp, top = 4.dp)
                            .size(108.dp)
                            .graphicsLayer { rotationZ = -5f }
                            .clip(RoundedCornerShape(17.dp))
                            .background(heroInk.copy(alpha = 0.12f))
                            .border(1.dp, heroInk.copy(alpha = 0.18f), RoundedCornerShape(17.dp))
                    )
                    // 黑胶盘从右侧探出
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 0.dp)
                            .size(82.dp)
                            .offset(x = 2.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFF4A4748), Color(0xFF1B191D), Color(0xFF0A090B))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(25.dp)
                                .clip(CircleShape)
                                .background(if (voyage) MusicVoyage.ClayLight.copy(alpha = 0.72f) else MaterialTheme.colorScheme.primary)
                                .border(1.dp, heroInk.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(4.dp).clip(CircleShape).background(Color(0xFF0B0B0D)))
                        }
                    }
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .size(108.dp)
                            .shadow(
                                elevation = 14.dp,
                                shape = RoundedCornerShape(18.dp),
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.30f),
                                spotColor = Color.Black.copy(alpha = 0.36f),
                            )
                    ) {
                        SongCoverImage(
                            coverUrl = song.coverUrl,
                            size = 108.dp,
                            title = song.title,
                            artist = song.artist,
                            corner = 18.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MusicVoyagePlaylistShelf(
    playlists: List<OnlinePlaylist>,
    onOpen: (OnlinePlaylist) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (playlists.isEmpty()) return
    val dark = LocalThemeDark.current
    val voyage = MusicThemeState.isVoyage()
    val onAccent = musicUiOnAccent()
    Column(modifier.fillMaxWidth().padding(bottom = 2.dp)) {
        MusicVoyageSectionHeader(
            kicker = "COLLECTION",
            title = "歌单架",
            subtitle = "按氛围与场景挑选",
            trailing = "滑动浏览",
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(playlists.take(10), key = { _, playlist -> "voyage_pl_${playlist.id}" }) { index, playlist ->
                AnimatedItemVisibility(index) {
                Surface(
                    onClick = { onOpen(playlist) },
                    shape = RoundedCornerShape(20.dp),
                    color = musicUiCard(dark, if (dark) 0.92f else 0.84f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, musicUiLine(dark)),
                    modifier = Modifier.width(138.dp),
                ) {
                    Column {
                        Box {
                            SongCoverImage(
                                coverUrl = playlist.coverUrl,
                                size = 138.dp,
                                title = playlist.name,
                                artist = playlist.creatorName,
                                corner = 16.dp,
                            )
                            Text(
                                (index + 1).toString().padStart(2, '0'),
                                color = onAccent,
                                fontFamily = musicUiDisplayFamily(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (voyage) Color(0xFF2A1810).copy(alpha = 0.58f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.78f))
                                    .border(1.dp, onAccent.copy(alpha = 0.24f), RoundedCornerShape(50))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (voyage) MusicVoyage.Cream.copy(alpha = 0.92f) else MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    null,
                                    tint = if (voyage) MusicVoyage.ClayDeep else MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                            Text(
                                playlist.name,
                                color = musicUiInk(dark),
                                fontFamily = musicUiDisplayFamily(),
                                fontSize = 13.5.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                buildString {
                                    if (playlist.trackCount > 0) append("${playlist.trackCount} 首")
                                    if (playlist.playCount > 0) {
                                        if (isNotEmpty()) append(" · ")
                                        append("播放 ${voyageCount(playlist.playCount)}")
                                    }
                                }.ifBlank { "歌单" },
                                color = musicUiMuted(dark),
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (playlist.creatorName.isNotBlank()) {
                                Text(
                                    "by ${playlist.creatorName}",
                                    color = musicUiMuted(dark).copy(alpha = 0.78f),
                                    fontSize = 8.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

private fun voyageCount(value: Long): String = when {
    value >= 100_000_000L -> String.format(Locale.getDefault(), "%.1f亿", value / 100_000_000.0)
    value >= 10_000L -> String.format(Locale.getDefault(), "%.1f万", value / 10_000.0)
    else -> value.toString()
}

@Composable
fun MusicVoyageLibraryStats(
    songCount: Int,
    artistCount: Int,
    albumCount: Int,
    totalDurationMs: Long,
    modifier: Modifier = Modifier,
) {
    val dark = LocalThemeDark.current
    val hours = totalDurationMs / 3_600_000L
    val minutes = (totalDurationMs % 3_600_000L) / 60_000L
    val durationLabel = if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
    Column(modifier.fillMaxWidth()) {
        MusicVoyageSectionHeader(
            kicker = "LOCAL LIBRARY",
            title = "你的唱片架",
            subtitle = "本地曲目、歌手与时长账簿",
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MusicVoyage.card(dark).copy(alpha = if (dark) 0.78f else 0.64f))
                .border(1.dp, MusicVoyage.line(dark), RoundedCornerShape(18.dp))
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VoyageMetric("曲目", songCount.toString(), Modifier.weight(1f), dark)
            VoyageMetricDivider(dark)
            VoyageMetric("歌手", artistCount.toString(), Modifier.weight(1f), dark)
            VoyageMetricDivider(dark)
            VoyageMetric("专辑", albumCount.toString(), Modifier.weight(1f), dark)
            VoyageMetricDivider(dark)
            VoyageMetric("总时长", durationLabel, Modifier.weight(1.25f), dark)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun VoyageMetricDivider(dark: Boolean) {
    Box(Modifier.width(1.dp).height(26.dp).background(MusicVoyage.line(dark)))
}

@Composable
private fun VoyageMetric(label: String, value: String, modifier: Modifier, dark: Boolean) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value.ifBlank { "—" },
            color = MusicVoyage.ink(dark),
            fontFamily = MusicVoyage.DisplayFamily,
            fontSize = 17.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(1.dp))
        Text(label, color = MusicVoyage.muted(dark), fontSize = 9.sp)
    }
}