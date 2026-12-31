/*
 * SPDX-License-Identifier: GPL-3.0-only
 * Toplist grouping and catalog presentation adapted from MeloX
 * (https://github.com/youshen2/MeloX), Features/Toplists/ToplistsView.swift.
 */
package com.toolbox.allinone.media

import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiChip


internal data class RankingCategory(val id: Int, val title: String)

internal val rankingCategories = listOf(
    RankingCategory(1, "热歌"),
    RankingCategory(2, "新歌"),
    RankingCategory(4, "飙升"),
    RankingCategory(5, "原创"),
)

internal const val PAGE_SIZE = 20
private const val RANKING_PAGE_SIZE = PAGE_SIZE

private fun OnlineSong.rankingKey(): String =
    if (id > 0L) "id:$id" else "meta:${title}|${artist}|${album}"

private fun mergeUniqueSongs(base: List<OnlineSong>, extra: List<OnlineSong>): List<OnlineSong> {
    if (extra.isEmpty()) return base
    val seen = base.mapTo(mutableSetOf()) { it.rankingKey() }
    return base + extra.filter { seen.add(it.rankingKey()) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicRankingsScreen(navController: NavController, container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember { MusicPlaybackController(context, container.media) }
    var platformId by rememberSaveable { mutableStateOf(MusicSourceStore.searchPlatform(context).id) }
    var categoryId by rememberSaveable { mutableIntStateOf(1) }
    var allSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var nextOffset by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var loadMoreError by remember { mutableStateOf<String?>(null) }
    var recommendedSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var recommendationLoading by remember { mutableStateOf(false) }
    var recommendationLoaded by remember { mutableStateOf(false) }
    var officialCharts by remember { mutableStateOf<List<NcmToplistInfo>>(emptyList()) }
    var topArtists by remember { mutableStateOf<List<MusicCatalogEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var requestGeneration by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    suspend fun loadRecommendations(generation: Int) {
        if (recommendationLoaded || recommendationLoading) return
        recommendationLoading = true
        try {
            val daily = runCatching { MusicApiClient.dailyRecommendationsAny(40) }.getOrNull()
            val candidates = daily?.songs?.takeIf { it.isNotEmpty() }
                ?: runCatching {
                    if (categoryId == 2) MusicApiClient.discoverNewAny(40)
                    else MusicApiClient.discoverHotAny(40)
                }.getOrDefault(emptyList())
            if (generation == requestGeneration) {
                val ranked = allSongs
                val seen = ranked.mapTo(mutableSetOf()) { it.rankingKey() }
                recommendedSongs = candidates
                    .filter { seen.add(it.rankingKey()) }
                    .distinctBy { it.rankingKey() }
                recommendationLoaded = true
            }
        } finally {
            if (generation == requestGeneration) recommendationLoading = false
        }
    }

    fun load(forceCatalogRefresh: Boolean = false) {
        val generation = ++requestGeneration
        loading = allSongs.isEmpty()
        refreshing = true
        error = null
        loadingMore = false
        loadMoreError = null
        recommendationLoading = false
        recommendationLoaded = false
        recommendedSongs = emptyList()
        scope.launch {
            try {
                MusicApiClient.loadBase(context)
                MusicApiClient.loadMode(context)
                val (loadedSongs, loadedCharts, loadedArtists) = coroutineScope {
                    val songsTask = async {
                        // 首屏只取一页；后续页由滚到底触发，不再一次性预取 100 首。
                        MusicApiClient.rankingForCurrentPlatform(categoryId, RANKING_PAGE_SIZE, 0)
                    }
                    val chartsTask = async {
                        if (!forceCatalogRefresh && officialCharts.isNotEmpty()) officialCharts
                        else runCatching { MusicApiClient.toplistListAny() }.getOrDefault(emptyList())
                    }
                    val artistsTask = async {
                        if (!forceCatalogRefresh && topArtists.isNotEmpty()) topArtists
                        else runCatching { MusicApiClient.topArtistsAny(50) }.getOrDefault(emptyList())
                    }
                    Triple(songsTask.await(), chartsTask.await(), artistsTask.await())
                }
                if (generation == requestGeneration) {
                    val distinct = loadedSongs.distinctBy { it.rankingKey() }
                    allSongs = distinct
                    nextOffset = loadedSongs.size
                    hasMore = loadedSongs.size >= RANKING_PAGE_SIZE
                    officialCharts = loadedCharts
                    topArtists = loadedArtists
                    if (distinct.isEmpty() && loadedCharts.isEmpty()) {
                        val p = MusicSourceStore.SearchPlatform.entries.firstOrNull { it.id == platformId }
                        error = if (p == MusicSourceStore.SearchPlatform.BILIBILI ||
                            p == MusicSourceStore.SearchPlatform.QISHUI
                        ) {
                            "【${p.title}】当前仅支持账号歌单，公开榜单尚未接入；请切换网易云、QQ、酷狗、酷我或聚合平台"
                        } else {
                            "【${p?.title ?: platformId}】暂未返回可用排行榜，请下拉重试或切换平台。"
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                if (generation == requestGeneration) {
                    error = failure.message ?: "排行榜加载失败"
                    hasMore = false
                }
            } finally {
                if (generation == requestGeneration) {
                    loading = false
                    refreshing = false
                }
            }
        }
    }

    fun loadMore() {
        if (loading || refreshing || loadingMore || recommendationLoading) return
        if (loadMoreError != null) return
        if (!hasMore) {
            if (!recommendationLoaded) {
                val generation = requestGeneration
                scope.launch { loadRecommendations(generation) }
            }
            return
        }
        val generation = requestGeneration
        loadingMore = true
        loadMoreError = null
        scope.launch {
            try {
                val next = MusicApiClient.rankingForCurrentPlatform(
                    categoryId,
                    RANKING_PAGE_SIZE,
                    nextOffset,
                )
                if (generation != requestGeneration) return@launch
                val merged = mergeUniqueSongs(allSongs, next)
                val added = merged.size - allSongs.size
                allSongs = merged
                nextOffset += next.size
                hasMore = next.size >= RANKING_PAGE_SIZE && added > 0
                if (!hasMore && !recommendationLoaded) {
                    // 榜单页取空或整页重复：停止翻页，转推荐续流，不把重复歌曲伪装成新排名。
                    loadingMore = false
                    loadRecommendations(generation)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                if (generation == requestGeneration) {
                    loadMoreError = failure.message ?: "加载下一页失败"
                }
            } finally {
                if (generation == requestGeneration) loadingMore = false
            }
        }
    }

    LaunchedEffect(platformId, categoryId) {
        officialCharts = emptyList()
        topArtists = emptyList()
        allSongs = emptyList()
        nextOffset = 0
        hasMore = true
        loadMoreError = null
        recommendedSongs = emptyList()
        recommendationLoaded = false
        recommendationLoading = false
        load(forceCatalogRefresh = true)
    }

    // 滚到接近底部就请求下一页；到榜尾后只触发一次推荐续流，不循环请求。
    LaunchedEffect(listState, allSongs.size, hasMore, recommendedSongs.size, loadingMore, recommendationLoading, loadMoreError) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                val total = listState.layoutInfo.totalItemsCount
                if (total > 0 && lastVisible >= total - 5 && loadMoreError == null) loadMore()
            }
    }

    fun play(song: OnlineSong, queue: List<OnlineSong>) {
        scope.launch {
            val result = controller.startSong(
                song = song,
                list = queue,
                preferredSource = MusicPlaybackPreferences.sourceName(context),
            ) ?: return@launch
            navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
        }
    }

    fun playAllSongs() {
        val first = allSongs.firstOrNull() ?: return
        play(first, allSongs)
    }

    fun shuffleAll() {
        if (allSongs.isEmpty()) return
        play(allSongs[allSongs.indices.random()], allSongs)
    }

    val categoryTitle = rankingCategories.firstOrNull { it.id == categoryId }?.title ?: "热歌"
    val platformTitle = MusicSourceStore.SearchPlatform.entries.firstOrNull { it.id == platformId }?.title ?: platformId

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("排行榜", fontWeight = FontWeight.Bold)
                        Text(
                            "分类榜随平台切换 · 官方榜目录横滑查看",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { load(forceCatalogRefresh = true) }, enabled = !refreshing) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新排行榜")
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { load(forceCatalogRefresh = true) },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    RankingHero(
                        categoryTitle = categoryTitle,
                        platformTitle = platformTitle,
                        songs = allSongs,
                        totalCount = allSongs.size,
                        onPlayAll = { playAllSongs() },
                        onShuffle = { shuffleAll() },
                    )
                }
                item {
                    RankingFilterBar(
                        platformId = platformId,
                        categoryId = categoryId,
                        onPlatformSelect = { next ->
                            val item = MusicSourceStore.SearchPlatform.entries.firstOrNull { it.id == next }
                            if (item != null && platformId != next) {
                                MusicSourceStore.setSearchPlatform(context, item)
                                requestGeneration++
                                allSongs = emptyList()
                                nextOffset = 0
                                hasMore = true
                                loadMoreError = null
                                recommendedSongs = emptyList()
                                recommendationLoaded = false
                                recommendationLoading = false
                                officialCharts = emptyList()
                                topArtists = emptyList()
                                loading = true
                                error = null
                                platformId = next
                            }
                        },
                        onCategorySelect = { next ->
                            if (categoryId != next) {
                                requestGeneration++
                                allSongs = emptyList()
                                nextOffset = 0
                                hasMore = true
                                loadMoreError = null
                                recommendedSongs = emptyList()
                                recommendationLoaded = false
                                recommendationLoading = false
                                loading = true
                                error = null
                                categoryId = next
                            }
                        },
                    )
                }

                when {
                    loading && allSongs.isEmpty() -> item {
                        Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    allSongs.isEmpty() -> item {
                        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                error ?: "该分类暂时没有数据。",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            TextButton(onClick = { load() }) { Text("重新加载") }
                        }
                    }
                    else -> {
                        if (allSongs.size >= 3) {
                            item {
                                RankingPodium(songs = allSongs.take(3), onPlay = { song -> play(song, allSongs) })
                            }
                        }
                        item {
                            RankingSectionHeader(
                                "榜单歌曲",
                                "${platformTitle} · 第 ${if (allSongs.size >= 3) 4 else 1} 名起 · 已加载 ${allSongs.size} 首${if (hasMore) " · 上拉继续" else ""}",
                                action = "播放全部",
                                onAction = { playAllSongs() },
                            )
                        }
                        val startIndex = if (allSongs.size >= 3) 3 else 0
                        itemsIndexed(
                            allSongs.drop(startIndex),
                            key = { _, song -> "rank_${platformId}_${categoryId}_${song.rankingKey()}" },
                            contentType = { _, _ -> "ranking_song" },
                        ) { index, song ->
                            RankingSongRow(rank = index + startIndex + 1, song = song) {
                                play(song, allSongs)
                            }
                        }
                        if (recommendedSongs.isNotEmpty()) {
                            item {
                                RankingSectionHeader(
                                    "继续为你推荐",
                                    "榜单之外 · 不计入排名 · ${recommendedSongs.size} 首",
                                    action = "播放推荐",
                                    onAction = {
                                        recommendedSongs.firstOrNull()?.let { play(it, recommendedSongs) }
                                    },
                                )
                            }
                            itemsIndexed(
                                recommendedSongs,
                                key = { _, song -> "rec_${platformId}_${categoryId}_${song.rankingKey()}" },
                                contentType = { _, _ -> "ranking_recommendation" },
                            ) { _, song ->
                                RankingRecommendationRow(song = song) {
                                    play(song, recommendedSongs)
                                }
                            }
                        }
                        item {
                            RankingListFooter(
                                loadedCount = allSongs.size,
                                hasMore = hasMore,
                                loadingMore = loadingMore,
                                recommendationLoading = recommendationLoading,
                                recommendationCount = recommendedSongs.size,
                                recommendationLoaded = recommendationLoaded,
                                error = loadMoreError,
                                onLoadMore = {
                                    loadMoreError = null
                                    loadMore()
                                },
                            )
                        }
                    }
                }

                if (officialCharts.isNotEmpty()) {
                    item {
                        RankingSectionHeader("榜单目录", "网易云官方榜与全球榜 · 横滑查看，点开即播")
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(officialCharts.take(12), key = { chart -> "chart_${chart.id}" }, contentType = { "official_chart" }) { chart ->
                                OfficialChartCard(chart = chart) {
                                    navController.navigateTyped(QfTypedRoute.OnlinePlaylist(chart.id.toString())) { launchSingleTop = true }
                                }
                            }
                        }
                    }
                }

                if (topArtists.isNotEmpty()) {
                    item {
                        RankingSectionHeader(
                            "热门歌手",
                            if (platformId == MusicSourceStore.SearchPlatform.QQ.id) "QQ 音乐热门歌手 · 横滑查看" else "网易云热力值 · 横滑查看",
                        )
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(topArtists.take(10), key = { index, artist -> "top_artist_${artist.id}_$index" }, contentType = { _, _ -> "artist_rank" }) { index, artist ->
                                ArtistRankCard(rank = index + 1, artist = artist) {
                                    navController.navigateTyped(QfTypedRoute.MusicArtist(artist.id.toString())) { launchSingleTop = true }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToplistCatalogRow(chart: NcmToplistInfo, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                SongCoverImage(coverUrl = chart.coverUrl.takeIf { it.startsWith("http") }, size = 88.dp)
                if (chart.isOfficialToplist) {
                    Text(
                        "官方",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.88f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(chart.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val updateDate = musicEditorialDate(chart.updateTime)
                val statLine = listOfNotNull(
                    chart.updateFrequency.takeIf { it.isNotBlank() } ?: updateDate.takeIf { it.isNotBlank() },
                    chart.trackCount.takeIf { it > 0 }?.let { "$it 首" },
                    chart.playCount.takeIf { it > 0L }?.let { "播放 ${formatCatalogPlayCount(it)}" },
                ).distinct().joinToString(" · ")
                if (statLine.isNotBlank()) {
                    Text(statLine, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val note = chart.copywriter.ifBlank { chart.description }.ifBlank { chart.creatorName }
                if (note.isNotBlank()) {
                    Text(note, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.Default.PlayArrow, contentDescription = "查看榜单", tint = MaterialTheme.colorScheme.primary)
        }
    }
}


private fun rankingPreviewSongs(): List<OnlineSong> = listOf(
    OnlineSong(1, "晴天", "周杰伦", "叶惠美", 269_000, "", null, "SQ", "网易云"),
    OnlineSong(2, "稻香", "周杰伦", "魔杰座", 223_000, "", null, "HQ", "网易云"),
    OnlineSong(3, "夜曲", "周杰伦", "十一月的萧邦", 226_000, "", null, "SQ", "网易云"),
    OnlineSong(4, "七里香", "周杰伦", "七里香", 299_000, "", null, "HQ", "网易云"),
    OnlineSong(5, "演员", "薛之谦", "绅士", 261_000, "", null, "", "网易云"),
    OnlineSong(6, "起风了", "买辣椒也用券", "起风了", 325_000, "", null, "SQ", "网易云"),
    OnlineSong(7, "成都", "赵雷", "无法长大", 328_000, "", null, "HQ", "网易云"),
    OnlineSong(8, "光年之外", "邓紫棋", "光年之外", 235_000, "", null, "SQ", "网易云"),
    OnlineSong(9, "平凡之路", "朴树", "猎户星座", 302_000, "", null, "", "网易云"),
    OnlineSong(10, "告白气球", "周杰伦", "周杰伦的床边故事", 215_000, "", null, "HQ", "网易云"),
)

@Preview(name = "音乐排行榜 · 新设计", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
internal fun MusicRankingPreview() {
    val songs = rankingPreviewSongs()
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.NATIVE) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    RankingHero(
                        categoryTitle = "热歌",
                        platformTitle = "网易云",
                        songs = songs,
                        totalCount = songs.size,
                        onPlayAll = {},
                        onShuffle = {},
                    )
                }
                item { RankingFilterBar("netease", 1, {}, {}) }
                item { RankingPodium(songs = songs.take(3), onPlay = {}) }
                item { RankingSectionHeader("榜单歌曲", "网易云 · 第 4 名起 · 已加载 ${songs.size} 首", "播放全部", {}) }
                itemsIndexed(
                    songs.drop(3),
                    key = { _, song -> "preview_${song.id}" },
                    contentType = { _, _ -> "ranking_song" },
                ) { index, song ->
                    RankingSongRow(rank = index + 4, song = song, onClick = {})
                }
                item { RankingSectionHeader("继续为你推荐", "榜单之外 · 不计入排名 · 2 首", "播放推荐", {}) }
                itemsIndexed(
                    songs.takeLast(2),
                    key = { _, song -> "preview_rec_${song.id}" },
                    contentType = { _, _ -> "ranking_recommendation" },
                ) { _, song ->
                    RankingRecommendationRow(song = song, onClick = {})
                }
                item {
                    RankingListFooter(
                        loadedCount = songs.size,
                        hasMore = false,
                        loadingMore = false,
                        recommendationLoading = false,
                        recommendationCount = 2,
                        recommendationLoaded = true,
                        error = null,
                    )
                }
            }
        }
    }
}

private val playlistRecommendationCategories = listOf(
    "每日推荐", "华语", "流行", "轻音乐", "摇滚", "民谣", "电子", "说唱", "影视原声", "ACG", "运动", "工作", "学习", "睡前", "治愈",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicPlaylistRecommendationsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var category by rememberSaveable { mutableStateOf("每日推荐") }
    var playlists by remember { mutableStateOf<List<OnlinePlaylist>>(emptyList()) }
    var daily by remember { mutableStateOf<MusicDailyRecommendation?>(null) }
    var loading by remember { mutableStateOf(true) }
    val container = remember { AppContainer.from(context) }
    val controller = remember { MusicPlaybackController(context, container.media) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var requestGeneration by remember { mutableIntStateOf(0) }

    fun load() {
        val generation = ++requestGeneration
        refreshing = true
        loading = playlists.isEmpty()
        error = null
        scope.launch {
            try {
                MusicApiClient.loadBase(context)
                MusicApiClient.loadMode(context)
                if (category == "每日推荐") {
                    val result = MusicApiClient.dailyRecommendationsAny(60)
                    if (generation == requestGeneration) {
                        daily = result
                        playlists = emptyList()
                        if (result.songs.isEmpty()) {
                            val platform = MusicSourceStore.searchPlatform(context)
                            error = if (platform == MusicSourceStore.SearchPlatform.NETEASE ||
                                platform == MusicSourceStore.SearchPlatform.AGGREGATE
                            ) "今天暂时没有取到每日推荐，请下拉重试。" else "当前 API 平台暂无每日推荐；每日推荐是网易云能力，请切换网易云或聚合平台。"
                        }
                    }
                } else {
                    val results = MusicApiClient.playlistRecommendationsAny(category, 60)
                    if (generation == requestGeneration) {
                        daily = null
                        playlists = results
                        if (results.isEmpty()) {
                            val platform = MusicSourceStore.searchPlatform(context)
                            error = if (platform == MusicSourceStore.SearchPlatform.NETEASE ||
                                platform == MusicSourceStore.SearchPlatform.AGGREGATE
                            ) "暂时没有获取到该风格歌单，请下拉重试或更换分类。" else "当前 API 平台暂未接入歌单广场；请切换网易云或聚合平台浏览歌单。"
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                if (generation == requestGeneration) error = failure.message ?: "歌单推荐加载失败"
            } finally {
                if (generation == requestGeneration) {
                    loading = false
                    refreshing = false
                }
            }
        }
    }

    LaunchedEffect(category) { load() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (category == "每日推荐") "每日推荐" else "歌单推荐", fontWeight = FontWeight.Bold)
                        Text(
                            if (category == "每日推荐") "每天为你挑歌，带推荐理由" else "按风格与场景发现音乐",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { load() }, enabled = !refreshing) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新歌单")
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { load() },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.66f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    if (category == "每日推荐") "今天听点不一样的" else "$category · 歌单精选",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    if (category == "每日推荐") "今天听点不一样的 · 每日歌曲" else "只展示当前分类的可用结果，支持下拉刷新",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        playlistRecommendationCategories.forEach { label ->
                            MochiChip(
                                label = label,
                                selected = category == label,
                                onClick = {
                                    if (category != label) {
                                        requestGeneration++ // invalidate the previous category request immediately
                                        playlists = emptyList()
                                        daily = null
                                        loading = true
                                        error = null
                                        category = label
                                    }
                                },
                            )
                        }
                    }
                    Text(
                        if (category == "每日推荐") "每日推荐歌曲由当前音乐接口提供；下拉可刷新今日歌单。"
                        else "${category}分类 · 结果为空时可重试或切换分类，不会用其他分类的歌单冒充。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 3.dp, bottom = 5.dp),
                    )
                }
                if (loading) {
                    item { Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                } else if (category == "每日推荐" && daily != null && daily!!.songs.isNotEmpty()) {
                    val current = daily!!
                    item {
                        MusicDailyShelf(
                            daily = current,
                            onOpenSong = { song ->
                                scope.launch {
                                    val result = controller.startSong(
                                        song = song,
                                        list = current.songs,
                                        preferredSource = MusicPlaybackPreferences.sourceName(context),
                                    )
                                    if (result != null) {
                                        navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
                                    }
                                }
                            },
                            onPlayAll = {
                                scope.launch {
                                    val first = current.songs.firstOrNull() ?: return@launch
                                    val result = controller.startSong(
                                        song = first,
                                        list = current.songs,
                                        preferredSource = MusicPlaybackPreferences.sourceName(context),
                                    )
                                    if (result != null) {
                                        navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
                                    }
                                }
                            },
                        )
                    }
                    itemsIndexed(current.songs, key = { index, song -> "daily_row_${index}_${song.id}" }) { index, song ->
                        MusicEditorialSongRow(song = song, index = index + 1, note = current.reasons[song.id], onClick = {
                            scope.launch {
                                val result = controller.startSong(
                                    song = song,
                                    list = current.songs,
                                    preferredSource = MusicPlaybackPreferences.sourceName(context),
                                )
                                if (result != null) {
                                    navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
                                }
                            }
                        })
                    }
                } else if (playlists.isEmpty()) {
                    item { Text(error ?: "当前分类暂无歌单。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp)) }
                    item { TextButton(onClick = { load() }) { Text("重新加载") } }
                } else {
                    items(playlists.chunked(2), key = { row -> "recommend_${category}_${row.first().id}" }) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            row.forEach { playlist ->
                                Surface(
                                    modifier = Modifier.weight(1f).clickable {
                                        navController.navigateTyped(QfTypedRoute.OnlinePlaylist(playlist.id.toString())) { launchSingleTop = true }
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        SongCoverImage(
                                            coverUrl = playlist.coverUrl.takeIf { it.startsWith("http") },
                                            size = 112.dp,
                                            title = playlist.name,
                                        )
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                playlist.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                minLines = 2,
                                            )
                                            Text(
                                                if (playlist.trackCount > 0) "${playlist.trackCount} 首歌曲" else "打开查看曲目",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                            if (playlist.playCount > 0) {
                                                Text(
                                                    "播放 ${formatCatalogPlayCount(playlist.playCount)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                )
                                            }
                                            if (playlist.creatorName.isNotBlank()) {
                                                Text(
                                                    "by ${playlist.creatorName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private fun formatCatalogPlayCount(value: Long): String = when {
    value >= 100_000_000L -> "%.1f亿".format(value / 100_000_000.0)
    value >= 10_000L -> "%.1f万".format(value / 10_000.0)
    else -> value.toString()
}
