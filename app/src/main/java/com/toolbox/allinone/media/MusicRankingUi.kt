package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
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
import com.toolbox.allinone.ui.theme.qfClickable
import com.toolbox.allinone.ui.theme.qfMix

private val Gold = Color(0xFFD6A21E)
private val Silver = Color(0xFF9AA0A6)
private val Bronze = Color(0xFFB87333)

@Composable
internal fun RankingHero(
    categoryTitle: String,
    platformTitle: String,
    songs: List<OnlineSong>,
    totalCount: Int,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val top = songs.firstOrNull()
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(primary, qfMix(primary, tertiary, 0.55f))))
    ) {
        Text(
            "01",
            fontSize = 96.sp,
            lineHeight = 96.sp,
            fontWeight = FontWeight.Black,
            color = Color.White.copy(alpha = 0.09f),
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-26).dp),
        )
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.18f)) {
                    Text(
                        "$platformTitle · 每日更新",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.14f)) {
                    Text(
                        "已加载 ${totalCount} 首",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(11.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                ) {
                    SongCoverImage(coverUrl = top?.coverUrl, size = 70.dp, title = top?.title, artist = top?.artist)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${categoryTitle}榜",
                        color = Color.White,
                        fontSize = 24.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        top?.title ?: "正在更新榜单",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        top?.artist?.takeIf { it.isNotBlank() } ?: "实时热歌 · 每小时更新",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.qfClickable(onPlayAll),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = primary, modifier = Modifier.size(17.dp))
                        Text("播放全部", color = primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(
                    modifier = Modifier.qfClickable(onShuffle),
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                ) {
                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Shuffle, contentDescription = "随机播放", tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun RankingFilterBar(
    platformId: String,
    categoryId: Int,
    onPlatformSelect: (String) -> Unit,
    onCategorySelect: (Int) -> Unit,
) {
    val dark = LocalThemeDark.current
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.08f else 0.06f)
    val thumbColor = if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MusicSourceStore.SearchPlatform.entries.forEach { platform ->
                val selected = platform.id == platformId
                Surface(
                    modifier = Modifier.qfClickable { onPlatformSelect(platform.id) },
                    shape = RoundedCornerShape(50),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        0.5.dp,
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    ),
                ) {
                    Text(
                        platform.title,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = trackColor,
        ) {
            Row(Modifier.fillMaxWidth().padding(3.dp)) {
                rankingCategories.forEach { category ->
                    val selected = category.id == categoryId
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) thumbColor else Color.Transparent)
                            .qfClickable { onCategorySelect(category.id) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            category.title,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RankingPodium(
    songs: List<OnlineSong>,
    onPlay: (OnlineSong) -> Unit,
) {
    if (songs.size < 3) return
    // 领奖台视觉顺序：2 / 1 / 3；第一名的封面更高，形成层级。
    val order = listOf(1, 0, 2)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        order.forEach { index ->
            val song = songs.getOrNull(index) ?: return@forEach
            val first = index == 0
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    SongCoverImage(
                        coverUrl = song.coverUrl,
                        size = if (first) 76.dp else 64.dp,
                        title = song.title,
                        artist = song.artist,
                        modifier = Modifier
                            .clip(RoundedCornerShape(if (first) 18.dp else 14.dp))
                            .qfClickable { onPlay(song) },
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).offset(x = (-4).dp, y = (-4).dp),
                        shape = CircleShape,
                        color = when (index) {
                            0 -> Gold
                            1 -> Silver
                            else -> Bronze
                        },
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
                    ) {
                        Box(Modifier.size(if (first) 24.dp else 20.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "${index + 1}",
                                color = Color.White,
                                fontSize = if (first) 12.sp else 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    song.title,
                    fontSize = if (first) 11.sp else 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    song.artist.ifBlank { "未知歌手" },
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun OfficialChartCard(
    chart: NcmToplistInfo,
    onClick: () -> Unit,
) {
    Column(Modifier.width(128.dp).qfClickable(onClick)) {
        Box {
            SongCoverImage(coverUrl = chart.coverUrl.takeIf { it.startsWith("http") }, size = 128.dp)
            if (chart.isOfficialToplist) {
                Text(
                    "官方",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            chart.name,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(
                chart.updateFrequency.takeIf { it.isNotBlank() },
                chart.trackCount.takeIf { it > 0 }?.let { "$it 首" },
            ).joinToString(" · ").ifBlank { "实时榜单" },
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun RankingSongRow(
    rank: Int,
    song: OnlineSong,
    onClick: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().qfClickable(onClick).padding(horizontal = 2.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                rank.toString().padStart(2, '0'),
                modifier = Modifier.width(32.dp),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = when (rank) {
                    1 -> Gold
                    2 -> Silver
                    3 -> Bronze
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                },
            )
            SongCoverImage(coverUrl = song.coverUrl, size = 48.dp, title = song.title, artist = song.artist)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        song.title,
                        modifier = Modifier.weight(1f, fill = false),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (song.qualityTag.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
                        ) {
                            Text(
                                song.qualityTag,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Text(
                    listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "未知歌手" },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = "播放 ${song.title}",
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp),
            )
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 42.dp),
        )
    }
}

@Composable
internal fun RankingRecommendationRow(
    song: OnlineSong,
    onClick: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().qfClickable(onClick).padding(horizontal = 2.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)),
            ) {
                Text(
                    "推荐",
                    modifier = Modifier.width(32.dp).padding(vertical = 3.dp),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            Spacer(Modifier.width(8.dp))
            SongCoverImage(coverUrl = song.coverUrl, size = 48.dp, title = song.title, artist = song.artist)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    song.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "未知歌手" },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = "播放 ${song.title}",
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp),
            )
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 42.dp),
        )
    }
}

@Composable
internal fun RankingListFooter(
    loadedCount: Int,
    hasMore: Boolean,
    loadingMore: Boolean,
    recommendationLoading: Boolean,
    recommendationCount: Int,
    recommendationLoaded: Boolean,
    error: String?,
    onLoadMore: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        when {
            error != null -> Text(
                "加载失败 · 点此重试",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.qfClickable(onLoadMore).padding(8.dp),
            )
            loadingMore -> {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("正在加载下一页…", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            hasMore -> Text(
                "继续上拉加载更多 · 已加载 $loadedCount 首",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.qfClickable(onLoadMore).padding(8.dp),
            )
            recommendationLoading -> {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("榜单已完 · 正在加载推荐…", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            recommendationCount > 0 -> Text(
                "已到榜尾 · 榜单 $loadedCount 首 + 推荐 $recommendationCount 首",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            recommendationLoaded -> Text(
                "已到榜尾 · 共 $loadedCount 首 · 暂无更多推荐",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> Text(
                "榜单已完",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun RankingSectionHeader(
    title: String,
    subtitle: String? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (action != null && onAction != null) {
            Text(
                action,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.qfClickable(onAction).padding(6.dp),
            )
        }
    }
}

@Composable
internal fun ArtistRankCard(
    rank: Int,
    artist: MusicCatalogEntry,
    onClick: () -> Unit,
) {
    Column(Modifier.width(96.dp).qfClickable(onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            SongCoverImage(coverUrl = artist.coverUrl.takeIf { it.startsWith("http") }, size = 76.dp)
            Surface(
                modifier = Modifier.align(Alignment.TopStart).offset(x = (-3).dp, y = (-3).dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
            ) {
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    Text("$rank", color = MaterialTheme.colorScheme.onPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(artist.title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            artist.detail.ifBlank { artist.subtitle }.ifBlank { "歌手" },
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
