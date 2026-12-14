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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.animation.AnimatedItemVisibility
import com.toolbox.allinone.ui.theme.LocalThemeDark
import java.util.Calendar
import java.util.Locale

/**
 * Voyage 风格的音乐页面组件：
 * - Masthead：杂志刊头，日期 + 大标题 + 本地/收藏/歌单统计；
 * - Hero：每日推荐主卡（陶土红渐变 + 大封面）；
 * - PlaylistShelf：横向歌单架；
 * - LibraryStats：本地唱片架概览。
 *
 * 只在 MusicThemeState.isVoyage() 时由页面调用；不改变其它三套主题的布局。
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
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "清风音乐",
                color = MusicVoyage.accent(dark),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.width(18.dp).height(1.dp).background(MusicVoyage.line(dark)))
            Spacer(Modifier.weight(1f))
            Text(
                listOf(sourceLabel.takeIf { it.isNotBlank() }, voyageDateLabel())
                    .filterNotNull().joinToString(" · "),
                color = MusicVoyage.muted(dark),
                fontSize = 10.sp,
                letterSpacing = 0.5.sp,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "$greeting，听点好的",
            color = MusicVoyage.ink(dark),
            fontFamily = MusicVoyage.DisplayFamily,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(5.dp))
        Text(
            poem,
            color = MusicVoyage.muted(dark),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            VoyageStat(songLabel, songCount, dark)
            VoyageStat("收藏", favoriteCount, dark)
            VoyageStat("歌单", playlistCount, dark)
        }
    }
}

@Composable
private fun VoyageStat(label: String, value: Int, dark: Boolean) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            if (value > 0) value.toString() else "—",
            color = MusicVoyage.ink(dark),
            fontFamily = MusicVoyage.DisplayFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(4.dp))
        Text(label, color = MusicVoyage.muted(dark), fontSize = 10.sp)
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
    val shape = RoundedCornerShape(24.dp)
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
                .height(186.dp)
                .clip(shape)
                .background(MusicVoyage.heroBrush(dark))
                .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
        ) {
            // 右下角同心圆弧，给主卡一点“唱片/年轮”的编辑感，不抢文字。
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = 8.dp)
                    .size(150.dp)
                    .clip(RoundedCornerShape(75.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(75.dp))
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        eyebrow,
                        color = MusicVoyage.Cream.copy(alpha = 0.78f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        song.title.ifBlank { "未命名单曲" },
                        color = MusicVoyage.Cream,
                        fontFamily = MusicVoyage.DisplayFamily,
                        fontSize = 25.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        listOf(supportingText, song.artist, song.album)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                            .ifBlank { "清风音乐推荐" },
                        color = MusicVoyage.Cream.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MusicVoyage.Cream,
                            modifier = Modifier.height(34.dp),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    null,
                                    tint = MusicVoyage.ClayDeep,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    "立即播放",
                                    color = MusicVoyage.ClayDeep,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = onShuffle,
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Default.Shuffle,
                                    null,
                                    tint = MusicVoyage.Cream.copy(alpha = 0.86f),
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "换一批",
                                    color = MusicVoyage.Cream.copy(alpha = 0.86f),
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Box(
                    Modifier
                        .size(112.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    SongCoverImage(coverUrl = song.coverUrl, size = 100.dp)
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
    Column(modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "歌单架",
                    color = MusicVoyage.ink(dark),
                    fontFamily = MusicVoyage.DisplayFamily,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "按氛围与场景挑选",
                    color = MusicVoyage.muted(dark),
                    fontSize = 10.sp,
                )
            }
            Text(
                "滑动浏览",
                color = MusicVoyage.accent(dark),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(playlists.take(10), key = { _, playlist -> "voyage_pl_${playlist.id}" }) { index, playlist ->
                AnimatedItemVisibility(index) {
                Surface(
                    onClick = { onOpen(playlist) },
                    shape = RoundedCornerShape(18.dp),
                    color = MusicVoyage.card(dark),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MusicVoyage.line(dark)),
                    modifier = Modifier.width(132.dp),
                ) {
                    Column {
                        SongCoverImage(coverUrl = playlist.coverUrl, size = 132.dp)
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                            Text(
                                playlist.name,
                                color = MusicVoyage.ink(dark),
                                fontFamily = MusicVoyage.DisplayFamily,
                                fontSize = 13.sp,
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
                                color = MusicVoyage.muted(dark),
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (playlist.creatorName.isNotBlank()) {
                                Text(
                                    "by ${playlist.creatorName}",
                                    color = MusicVoyage.muted(dark).copy(alpha = 0.78f),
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
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 6.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "你的唱片架",
                color = MusicVoyage.ink(dark),
                fontFamily = MusicVoyage.DisplayFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "LOCAL LIBRARY",
                color = MusicVoyage.accent(dark),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VoyageMetric("曲目", songCount.toString(), Modifier.weight(1f), dark)
            VoyageMetric("歌手", artistCount.toString(), Modifier.weight(1f), dark)
            VoyageMetric("专辑", albumCount.toString(), Modifier.weight(1f), dark)
            VoyageMetric("总时长", durationLabel, Modifier.weight(1.25f), dark)
        }
    }
}

@Composable
private fun VoyageMetric(label: String, value: String, modifier: Modifier, dark: Boolean) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MusicVoyage.card(dark).copy(alpha = if (dark) 0.85f else 0.72f))
            .border(1.dp, MusicVoyage.line(dark), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            value,
            color = MusicVoyage.ink(dark),
            fontFamily = MusicVoyage.DisplayFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(label, color = MusicVoyage.muted(dark), fontSize = 9.sp)
    }
}
