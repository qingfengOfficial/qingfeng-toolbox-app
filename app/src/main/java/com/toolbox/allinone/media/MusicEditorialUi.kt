package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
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
import com.toolbox.allinone.ui.theme.LocalThemeDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Voyage 音乐编辑化组件（R232）：
 * - 每日推荐：日期 + 推荐理由 + 可横滑的今日歌曲；
 * - 排行榜：大封面 + 更新时间 + 曲目/播放量，不再只显示一个 72dp 小图；
 * - 歌单/榜单详情：封面 hero + 作者/标签/简介/播放/收藏/评论/更新时间。
 *
 * 这些组件只读取 API 已解析出来的字段，不伪造任何统计值；字段为空时整块隐藏。
 */

internal fun musicEditorialCount(value: Long): String = when {
    value >= 100_000_000L -> String.format(Locale.CHINA, "%.1f亿", value / 100_000_000.0)
    value >= 10_000L -> String.format(Locale.CHINA, "%.1f万", value / 10_000.0)
    value > 0L -> value.toString()
    else -> "—"
}

internal fun musicEditorialDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return SimpleDateFormat("yyyy.MM.dd", Locale.CHINA).format(Date(epochMillis))
}

private fun musicPlaylistSubtitle(playlist: OnlinePlaylist): String = buildString {
    if (playlist.trackCount > 0) append("${playlist.trackCount} 首")
    if (playlist.playCount > 0) {
        if (isNotEmpty()) append(" · ")
        append("播放 ${musicEditorialCount(playlist.playCount)}")
    }
    if (playlist.creatorName.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append("by ${playlist.creatorName}")
    }
}

@Composable
fun MusicDailyShelf(
    daily: MusicDailyRecommendation,
    onOpenSong: (OnlineSong) -> Unit,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (daily.songs.isEmpty()) return
    val dark = LocalThemeDark.current
    Column(modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "每日推荐",
                    color = MusicVoyage.ink(dark),
                    fontFamily = MusicVoyage.DisplayFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    daily.dateLabel.ifBlank { "今天" } + " · 按你的口味挑选",
                    color = MusicVoyage.muted(dark),
                    fontSize = 10.sp,
                )
            }
            Text(
                "${daily.songs.size} 首",
                color = MusicVoyage.accent(dark),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            onClick = onPlayAll,
            shape = RoundedCornerShape(22.dp),
            color = MusicVoyage.card(dark),
            border = BorderStroke(1.dp, MusicVoyage.line(dark)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                SongCoverImage(coverUrl = daily.songs.first().coverUrl, size = 82.dp)
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "今天为你挑了 ${daily.songs.size} 首",
                        color = MusicVoyage.ink(dark),
                        fontFamily = MusicVoyage.DisplayFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    val reason = daily.reasons[daily.songs.first().id].orEmpty()
                    Text(
                        reason.ifBlank { "从熟悉的声音开始，慢慢听点新的" },
                        color = MusicVoyage.muted(dark),
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PlayArrow, null, tint = MusicVoyage.accent(dark), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("播放今日推荐", color = MusicVoyage.accent(dark), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(daily.songs.take(12), key = { "daily_${it.id}" }) { song ->
                Surface(
                    onClick = { onOpenSong(song) },
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier.width(96.dp),
                ) {
                    Column {
                        SongCoverImage(coverUrl = song.coverUrl, size = 96.dp)
                        Spacer(Modifier.height(5.dp))
                        Text(
                            song.title,
                            color = MusicVoyage.ink(dark),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            song.artist,
                            color = MusicVoyage.muted(dark),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MusicChartShelf(
    charts: List<NcmToplistInfo>,
    onOpen: (NcmToplistInfo) -> Unit,
    onOpenAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (charts.isEmpty()) return
    val dark = LocalThemeDark.current
    Column(modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "排行榜",
                    color = MusicVoyage.ink(dark),
                    fontFamily = MusicVoyage.DisplayFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text("官方榜单 · 每个封面都来自接口", color = MusicVoyage.muted(dark), fontSize = 10.sp)
            }
            if (onOpenAll != null) {
                Surface(onClick = onOpenAll, color = Color.Transparent) {
                    Text("全部 ${charts.size} 个", color = MusicVoyage.accent(dark), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Text("${charts.size} 个", color = MusicVoyage.accent(dark), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(charts.take(12), key = { "chart_${it.id}" }) { chart ->
                Surface(
                    onClick = { onOpen(chart) },
                    shape = RoundedCornerShape(18.dp),
                    color = MusicVoyage.card(dark),
                    border = BorderStroke(1.dp, MusicVoyage.line(dark)),
                    modifier = Modifier.width(152.dp),
                ) {
                    Column {
                        Box {
                            SongCoverImage(coverUrl = chart.coverUrl, size = 152.dp)
                            if (chart.type.isNotBlank()) {
                                Text(
                                    "官方",
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MusicVoyage.ClayDeep.copy(alpha = 0.88f))
                                        .padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                            if (chart.playCount > 0L) {
                                Text(
                                    "播放 ${musicEditorialCount(chart.playCount)}",
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))))
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                )
                            }
                        }
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                            Text(
                                chart.name,
                                color = MusicVoyage.ink(dark),
                                fontFamily = MusicVoyage.DisplayFamily,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                buildString {
                                    if (chart.updateFrequency.isNotBlank()) append(chart.updateFrequency)
                                    if (chart.trackCount > 0) {
                                        if (isNotEmpty()) append(" · ")
                                        append("${chart.trackCount} 首")
                                    }
                                    val updated = musicEditorialDate(chart.updateTime)
                                    if (updated.isNotBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(updated)
                                    }
                                }.ifBlank { "榜单" },
                                color = MusicVoyage.muted(dark),
                                fontSize = 9.sp,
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

@Composable
fun PlaylistDetailHero(
    detail: MusicPlaylistDetail,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownload: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val playlist = detail.playlist
    val dark = LocalThemeDark.current
    val shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MusicVoyage.heroBrush(dark))
            .padding(horizontal = 20.dp, vertical = 22.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            SongCoverImage(coverUrl = playlist.coverUrl, size = 116.dp)
            Spacer(Modifier.width(15.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (detail.isChart) "CHART" else "PLAYLIST",
                    color = MusicVoyage.Cream.copy(alpha = 0.65f),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    playlist.name.ifBlank { "歌单详情" },
                    color = MusicVoyage.Cream,
                    fontFamily = MusicVoyage.DisplayFamily,
                    fontSize = 24.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                if (playlist.creatorName.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (playlist.creatorAvatarUrl.isNotBlank()) {
                            SongCoverImage(coverUrl = playlist.creatorAvatarUrl, size = 20.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            playlist.creatorName,
                            color = MusicVoyage.Cream.copy(alpha = 0.82f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                }
                Text(
                    musicPlaylistSubtitle(playlist).ifBlank { "清风音乐" },
                    color = MusicVoyage.Cream.copy(alpha = 0.70f),
                    fontSize = 9.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val badges = buildList {
            if (playlist.official) add("官方")
            if (playlist.highQuality) add("高品质")
            if (playlist.category.isNotBlank()) add(playlist.category)
            addAll(playlist.tags)
        }
        if (badges.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                badges.take(5).forEach { tag ->
                    Text(
                        tag,
                        color = MusicVoyage.Cream.copy(alpha = 0.82f),
                        fontSize = 8.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
        if (playlist.description.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                playlist.description,
                color = MusicVoyage.Cream.copy(alpha = 0.72f),
                fontSize = 10.sp,
                lineHeight = 15.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            MusicHeroStat("播放", musicEditorialCount(playlist.playCount))
            MusicHeroStat("收藏", musicEditorialCount(playlist.subscribedCount))
            MusicHeroStat("评论", musicEditorialCount(playlist.commentCount))
            MusicHeroStat("分享", musicEditorialCount(playlist.shareCount))
            MusicHeroStat("曲目", if (playlist.trackCount > 0) playlist.trackCount.toString() else "—")
        }
        val updated = musicEditorialDate(playlist.updateTime)
        val created = musicEditorialDate(playlist.createTime)
        val dateLine = listOf(
            updated.takeIf { it.isNotBlank() }?.let { "最近更新 $it" },
            created.takeIf { it.isNotBlank() }?.let { "创建于 $it" },
        ).filterNotNull().joinToString(" · ")
        if (dateLine.isNotBlank()) {
            Spacer(Modifier.height(7.dp))
            Text(
                dateLine,
                color = MusicVoyage.Cream.copy(alpha = 0.52f),
                fontSize = 8.sp,
            )
        }
        Spacer(Modifier.height(15.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = onPlayAll,
                shape = RoundedCornerShape(50),
                color = MusicVoyage.Cream,
                modifier = Modifier.height(36.dp),
            ) {
                Row(Modifier.padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PlayArrow, null, tint = MusicVoyage.ClayDeep, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("播放全部", color = MusicVoyage.ClayDeep, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Surface(
                onClick = onShuffle,
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.13f),
                modifier = Modifier.height(36.dp),
            ) {
                Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shuffle, null, tint = MusicVoyage.Cream, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("随机", color = MusicVoyage.Cream, fontSize = 11.sp)
                }
            }
            if (onDownload != null) {
                Surface(
                    onClick = onDownload,
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.13f),
                    modifier = Modifier.height(36.dp),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Download, null, tint = MusicVoyage.Cream, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("下载", color = MusicVoyage.Cream, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicHeroStat(label: String, value: String) {
    Column {
        Text(value, color = MusicVoyage.Cream, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(label, color = MusicVoyage.Cream.copy(alpha = 0.58f), fontSize = 8.sp)
    }
}

/** 通用歌曲行：专辑/时长/音质/平台都可读，列表信息不只剩标题。 */
@Composable
fun MusicEditorialSongRow(
    song: OnlineSong,
    index: Int? = null,
    note: String? = null,
    onClick: () -> Unit,
    onDownload: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val dark = LocalThemeDark.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (index != null) {
                Text(
                    index.toString().padStart(2, '0'),
                    color = MusicVoyage.muted(dark),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.width(24.dp),
                )
            }
            SongCoverImage(coverUrl = song.coverUrl, size = 48.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = MusicVoyage.ink(dark),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · "),
                    color = MusicVoyage.muted(dark),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val facts = buildString {
                    if (song.durationMs > 0) append(formatMusicEditorialDuration(song.durationMs))
                    if (song.qualityTag.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(song.qualityTag)
                    }
                    if (song.platformTag.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(song.platformTag)
                    }
                }
                if (facts.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(facts, color = MusicVoyage.muted(dark).copy(alpha = 0.75f), fontSize = 8.sp, maxLines = 1)
                }
                if (!note.isNullOrBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(note, color = MusicVoyage.accent(dark), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onDownload != null) {
                androidx.compose.material3.IconButton(onClick = onDownload) {
                    Icon(Icons.Default.Download, contentDescription = "下载", tint = MusicVoyage.muted(dark), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

internal fun formatMusicEditorialDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    return "%d:%02d".format(Locale.CHINA, totalSeconds / 60, totalSeconds % 60)
}
