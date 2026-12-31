/*
 * SPDX-License-Identifier: GPL-3.0-only
 * Catalog search separation and entity navigation adapted from MeloX
 * (https://github.com/youshen2/MeloX), Features/Search/SearchDiscoveryView.swift.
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * 在线音乐独立搜索页：搜索历史 + 热搜 + 实时联想（输入自动匹配歌名） + 搜索结果列表。
 * 从发现页搜索栏点击进入（输入框已改为入口，不再在发现页内直接搜索）。
 */
@Composable
fun MusicSearchScreen(
    navController: NavController,
    initialKeyword: String,
    appContainer: AppContainer,
) {
    MochiMaterialTheme(useMochiControls = true) { MusicSearchScreenContent(navController, initialKeyword, appContainer) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MusicSearchScreenContent(
    navController: NavController,
    initialKeyword: String,
    appContainer: AppContainer,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playbackController = remember { MusicPlaybackController(context, appContainer.media) }

    var query by remember { mutableStateOf(initialKeyword) }
    var searchType by remember { mutableStateOf(MusicSearchType.SONG) }
    var searching by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var catalogResults by remember { mutableStateOf<List<MusicCatalogEntry>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var history by remember { mutableStateOf(MusicSearchHistory.load(context)) }
    var hotWords by remember { mutableStateOf<List<String>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var platform by remember { mutableStateOf(MusicSourceStore.searchPlatform(context)) }
    // R107：本机曲库快照与当前关键词的「资料库中」命中；仅首次搜索时扫描一次。
    var localLibrary by remember { mutableStateOf<List<LibrarySong>?>(null) }
    var localResults by remember { mutableStateOf<List<MusicSearchLocalHit>>(emptyList()) }
    val focusRequester = remember { FocusRequester() }
    // 搜索请求代际：慢响应不得覆盖用户后发起的新搜索。
    val searchGeneration = remember { AtomicLong(0L) }
    val suggestionGeneration = remember { AtomicLong(0L) }

    // 热搜跟随平台切换，不能把上一平台的热搜词留在新平台下。
    LaunchedEffect(platform) {
        hotWords = runCatching { MusicApiClient.hotSearchAny(10) }.getOrDefault(emptyList())
    }

    // 进入页面：自动聚焦键盘
    LaunchedEffect(Unit) {
        // 首帧后再请求焦点：避免节点未 attach 时 requestFocus() 抛
        // "FocusRequester is not initialized" 崩溃（真机 app_20261105.log 00:26:32 实锤）
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
    }

    // 实时联想：输入变化后 debounce 500ms，调在线搜索取前 10 个歌名自动呈现
    LaunchedEffect(query, searched, platform) {
        suggestions = emptyList()
        val requestedQuery = query.trim()
        if (requestedQuery.isBlank() || searched) return@LaunchedEffect
        val requestId = suggestionGeneration.incrementAndGet()
        delay(500)
        if (suggestionGeneration.get() != requestId || query.trim() != requestedQuery || searched) return@LaunchedEffect
        val hits = try {
            MusicApiClient.searchAny(requestedQuery, MusicSearchType.SONG, 10)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            emptyList()
        }
        if (suggestionGeneration.get() == requestId && query.trim() == requestedQuery && !searched) {
            suggestions = hits
        }
    }

    // R107：搜索完成后同时匹配本机曲库（资料库中）；曲库只在首次需要时扫描一次。
    LaunchedEffect(searched, query, searchType) {
        if (searched && searchType == MusicSearchType.SONG && query.isNotBlank()) {
            val library = localLibrary ?: runCatching { scanAudioLibrary(context) }
                .getOrNull().orEmpty().also { localLibrary = it }
            localResults = MusicSearchRules.filterLocal(
                songs = library.map { song ->
                    MusicSearchLocalHit(
                        uri = song.uri.toString(),
                        title = song.title,
                        artist = song.artist,
                        album = song.album,
                        durationMs = song.durationMs,
                    )
                },
                keyword = query,
            )
        } else {
            localResults = emptyList()
        }
    }

    fun doSearch(keyword: String? = null) {
        val kw = keyword?.trim() ?: query.trim()
        if (kw.isBlank()) return
        query = kw
        searched = true
        suggestions = emptyList()
        suggestionGeneration.incrementAndGet()
        val requestId = searchGeneration.incrementAndGet()
        MusicSearchHistory.record(context, kw)
        history = MusicSearchHistory.load(context)
        scope.launch {
            searching = true
            message = null
            var songRes: List<OnlineSong> = emptyList()
            var catalogRes: List<MusicCatalogEntry> = emptyList()
            try {
                if (searchType == MusicSearchType.SONG) {
                    songRes = MusicApiClient.searchAny(kw, 100)
                    catalogRes = emptyList()
                } else {
                    songRes = emptyList()
                    catalogRes = MusicApiClient.searchCatalogAny(kw, searchType, 80)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                songRes = emptyList()
                catalogRes = emptyList()
            }
            // 仅最新一次请求可提交 UI 状态，旧请求即使后返回也只能被丢弃。
            if (searchGeneration.get() != requestId) return@launch
            searching = false
            refreshing = false
            results = songRes
            catalogResults = catalogRes
            if (songRes.isEmpty() && catalogRes.isEmpty()) {
                val p = MusicSourceStore.searchPlatform(context)
                message = if (p == MusicSourceStore.SearchPlatform.BILIBILI ||
                    p == MusicSourceStore.SearchPlatform.QISHUI
                ) {
                    "【${p.title}】当前仅支持账号歌单，未接入公开搜索\n请切换网易云、QQ、酷狗、酷我或聚合平台"
                } else {
                    "【${p.title}】没有找到「$kw」的${searchType.title}结果，或当前目录接口暂不可用"
                }
            }
        }
    }

    fun refreshSearchContent() {
        refreshing = true
        if (searched && query.isNotBlank()) {
            doSearch()
        } else {
            val requestedQuery = query.trim()
            val suggestionRequestId = suggestionGeneration.incrementAndGet()
            scope.launch {
                try {
                    hotWords = runCatching { MusicApiClient.hotSearchAny(10) }.getOrDefault(emptyList())
                    history = MusicSearchHistory.load(context)
                    if (requestedQuery.isNotBlank()) {
                        val refreshedSuggestions = try {
                            MusicApiClient.searchAny(requestedQuery, MusicSearchType.SONG, 10)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Throwable) {
                            emptyList()
                        }
                        // 下拉刷新也参与联想请求代际管理，旧刷新不能覆盖用户刚输入的新关键词。
                        if (suggestionGeneration.get() == suggestionRequestId && query.trim() == requestedQuery && !searched) {
                            suggestions = refreshedSuggestions
                        }
                    }
                } finally {
                    refreshing = false
                }
            }
        }
    }

    fun playSong(song: OnlineSong, list: List<OnlineSong>) {
        scope.launch {
            // 【点歌加载提示】取链最长 12s，期间给用户可见反馈
            message = "正在获取《${song.title}》播放地址…"
            val result = playbackController.startSong(
                song = song,
                list = list,
                preferredSource = MusicPlaybackPreferences.sourceName(context),
            )
            if (result == null) {
                message = "《${song.title}》暂时没有可用播放地址，请检查音源配置后重试"
                return@launch
            }
            message = null
            navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
        }
    }

    // R107：相关搜索只来自与当前词互相包含的历史/热搜，不额外联网。
    val relatedQueries = remember(query, searched, history, hotWords) {
        if (searched && query.isNotBlank()) {
            MusicSearchRules.relatedQueries(query, history, hotWords)
        } else {
            emptyList()
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // 顶部：返回 + 搜索框（自动聚焦）
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.Default.ArrowBack, MusicSearchText.CLOSE)
            }
            MochiTextField(
                value = query,
                onValueChange = { q ->
                    if (q != query) {
                        searchGeneration.incrementAndGet()
                        suggestionGeneration.incrementAndGet()
                        query = q
                        searching = false
                        refreshing = false
                        searched = false
                        suggestions = emptyList()
                        results = emptyList()
                        catalogResults = emptyList()
                        message = null
                    }
                },
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                placeholder = MusicSearchText.PLACEHOLDER,
                singleLine = true,
                clearButton = false,
                leading = { Icon(Icons.Default.Search, MusicSearchText.OPEN) },
                trailing = if (query.isNotBlank()) {
                    {
                        Icon(
                            Icons.Default.Clear, MusicSearchText.CLEAR,
                            modifier = Modifier.clickable {
                                searchGeneration.incrementAndGet()
                                suggestionGeneration.incrementAndGet()
                                query = ""
                                searching = false
                                refreshing = false
                                searched = false
                                suggestions = emptyList()
                                results = emptyList()
                                catalogResults = emptyList()
                                message = null
                            },
                        )
                    }
                } else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { doSearch() }),
            )
        }

        if (query.isBlank()) {
            Text(
                MusicSearchText.HINT,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 平台选择 + 搜索类型
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // R107：快捷切换聚合搜索（全部平台）；结果为空时还提供一键重搜。
            MochiChip(
                label = MusicSearchText.ALL_SOURCES,
                selected = platform == MusicSourceStore.SearchPlatform.AGGREGATE,
                onClick = {
                    if (platform != MusicSourceStore.SearchPlatform.AGGREGATE) {
                        platform = MusicSourceStore.SearchPlatform.AGGREGATE
                        MusicSourceStore.setSearchPlatform(context, platform)
                        searchGeneration.incrementAndGet()
                        suggestionGeneration.incrementAndGet()
                        searching = false
                        refreshing = false
                        results = emptyList()
                        catalogResults = emptyList()
                        suggestions = emptyList()
                        message = null
                        if (query.isNotBlank() && searched) {
                            doSearch(query)
                        } else {
                            message = "已切换到全部平台，请重新搜索"
                        }
                    }
                },
                modifier = Modifier.height(32.dp),
            )
            var platformMenu by remember { mutableStateOf(false) }
            Box {
                MusicPlatformSwitchButton(
                    platform = platform,
                    onClick = { platformMenu = true },
                    compact = true,
                )
                MusicDropdownMenu(expanded = platformMenu, onDismissRequest = { platformMenu = false }) {
                    MusicSourceStore.SearchPlatform.entries.forEach { p ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(p.title)
                                    Text(
                                        p.hint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = {
                                platformMenu = false
                                if (platform != p) {
                                    searchGeneration.incrementAndGet()
                                    suggestionGeneration.incrementAndGet()
                                    searching = false
                                    refreshing = false
                                    results = emptyList()
                                    catalogResults = emptyList()
                                    suggestions = emptyList()
                                    message = "已切换到${p.title}，请重新搜索"
                                }
                                platform = p
                                MusicSourceStore.setSearchPlatform(context, p)
                            },
                        )
                    }
                }
            }
            MusicSearchType.values().forEach { type ->
                MochiChip(
                    label = type.title,
                    selected = searchType == type,
                    onClick = {
                    if (searchType != type) {
                        searchGeneration.incrementAndGet()
                        searching = false
                        refreshing = false
                        results = emptyList()
                        catalogResults = emptyList()
                        message = "已切换到${type.title}，请重新搜索"
                    }
                    searchType = type
                },
                    modifier = Modifier.height(32.dp),
                )
            }
        }
        if (searchType != MusicSearchType.SONG &&
            platform != MusicSourceStore.SearchPlatform.NETEASE &&
            platform != MusicSourceStore.SearchPlatform.AGGREGATE
        ) {
            Text(
                if (platform == MusicSourceStore.SearchPlatform.BILIBILI ||
                    platform == MusicSourceStore.SearchPlatform.QISHUI
                ) {
                    "${platform.title}目前仅支持账号歌单，公开搜索尚未接入；请切换网易云、QQ、酷狗、酷我、咪咕或聚合平台。"
                } else {
                    "专辑、歌手、歌单目录目前仅网易云/聚合平台可用；${platform.title}仅支持单曲搜索。"
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        // ===== 内容区 =====
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { refreshSearchContent() },
            modifier = Modifier.fillMaxSize(),
        ) {
        when {
            // 联想中（输入中未回车）
            suggestions.isNotEmpty() && !searched -> {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(suggestions, key = { i, s -> "sug_${i}_${s.id}" }) { _, s ->
                        Row(
                            Modifier.fillMaxWidth().clickable { doSearch(s.title) }.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SongCoverImage(coverUrl = s.coverUrl, size = 36.dp, title = s.title, artist = s.artist)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (s.artist.isNotBlank()) {
                                    Text(s.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            // 搜索结果
            searched -> {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 20.dp)) {
                    if (searching) {
                        item { Box(Modifier.fillMaxWidth().padding(vertical = 30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                    } else {
                        val hasOnlineResults =
                            (searchType == MusicSearchType.SONG && results.isNotEmpty()) ||
                                (searchType != MusicSearchType.SONG && catalogResults.isNotEmpty())
                        if (query.isNotBlank()) {
                            item {
                                Text(
                                    MusicSearchRules.forQuery(query),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        // R107：资料库中——本机 MediaStore 曲库命中，仅本地过滤，不联网。
                        if (searchType == MusicSearchType.SONG && localResults.isNotEmpty()) {
                            item {
                                Text(
                                    MusicSearchRules.localSectionTitle(localResults.size),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            itemsIndexed(localResults, key = { i, hit -> "local_res_${hit.uri}_$i" }) { _, hit ->
                                LocalSearchResultRow(hit) {
                                    navController.navigate(MediaPlayerRoute.create(Uri.parse(hit.uri))) { launchSingleTop = true }
                                }
                            }
                        }
                        if (!hasOnlineResults) {
                            item {
                                SearchEmptyBlock(
                                    detail = message,
                                    offerAllSources = MusicSearchRules.shouldOfferAllSources(platform),
                                    onSearchAllSources = {
                                        platform = MusicSourceStore.SearchPlatform.AGGREGATE
                                        MusicSourceStore.setSearchPlatform(context, platform)
                                        doSearch(query)
                                    },
                                )
                            }
                        } else {
                            message?.let { msg ->
                                item { Text(msg, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
                            }
                            if (searchType == MusicSearchType.SONG && results.isNotEmpty()) {
                                item {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("单曲结果（${results.size}）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.weight(1f))
                                        TextButton(onClick = { playSong(results[0], results) }) { Text("播放全部") }
                                    }
                                }
                                itemsIndexed(results, key = { i, result -> "song_res_${i}_${result.id}" }) { _, result ->
                                    SearchResultRow(
                                        song = result,
                                        sub = listOf(result.artist, result.album).filter { it.isNotBlank() }.distinct().joinToString(" · "),
                                        onClick = { playSong(result, results) },
                                    )
                                }
                            } else if (searchType != MusicSearchType.SONG && catalogResults.isNotEmpty()) {
                                item {
                                    Text("${searchType.title}结果（${catalogResults.size}）", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                itemsIndexed(catalogResults, key = { i, item -> "catalog_res_${item.type.name}_${i}_${item.id}" }) { _, item ->
                                    Row(
                                        Modifier.fillMaxWidth().clickable {
                                            when (item.type) {
                                                MusicSearchType.ALBUM -> navController.navigateTyped(QfTypedRoute.MusicAlbum(item.id.toString())) { launchSingleTop = true }
                                                MusicSearchType.ARTIST -> navController.navigateTyped(QfTypedRoute.MusicArtist(item.id.toString())) { launchSingleTop = true }
                                                MusicSearchType.PLAYLIST -> navController.navigateTyped(QfTypedRoute.OnlinePlaylist(item.id.toString())) { launchSingleTop = true }
                                                MusicSearchType.SONG -> Unit
                                            }
                                        }.padding(horizontal = 16.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SongCoverImage(coverUrl = item.coverUrl, size = 48.dp, title = item.title, artist = item.subtitle)
                                        Column(Modifier.weight(1f).padding(start = 12.dp, end = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(item.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val detail = listOf(item.subtitle, item.detail).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                                            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(item.type.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                        // R107：相关搜索——点击直接复用当前搜索流程。
                        if (relatedQueries.isNotEmpty()) {
                            item { SearchRelatedBlock(relatedQueries) { kw -> doSearch(kw) } }
                        }
                    }
                }
            }
            // 空闲态：搜索历史 + 热搜
            else -> {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (history.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("搜索历史", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { MusicSearchHistory.clear(context); history = MusicSearchHistory.load(context) }) { Text("清空", style = MaterialTheme.typography.labelMedium) }
                            }
                        }
                        itemsIndexed(history, key = { i, h -> "hist_${i}_$h" }) { _, kw ->
                            Row(
                                Modifier.fillMaxWidth().clickable { doSearch(kw) }.padding(horizontal = 18.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(kw, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                IconButton(
                                    onClick = { MusicSearchHistory.remove(context, kw); history = MusicSearchHistory.load(context) },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Delete, "删除历史",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }
                        item { Spacer(Modifier.height(10.dp)) }
                    }
                    if (hotWords.isNotEmpty()) {
                        item {
                            Text("热搜", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
                        }
                        item {
                            // 【热搜排版修复】Row 不换行：热门词过多时每项被极限压缩 → 中文歌名逐字竖排。
                            // 改 FlowRow 流式换行 + 每项 Text maxLines=1，杜绝竖排。
                            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                hotWords.forEach { w ->
                                    Surface(
                                        onClick = { doSearch(w) },
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    ) {
                                        Text(w, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/** R107：本机曲库命中行（直接以本地 Uri 进入播放页）。 */
@Composable
private fun LocalSearchResultRow(hit: MusicSearchLocalHit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.MusicNote,
                contentDescription = MusicSearchText.LOCAL,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(hit.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOf(hit.artist, hit.album).filter { it.isNotBlank() }.distinct().joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            formatSearchDuration(hit.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** R107：在线搜索无结果时的空态：标题 + 平台说明 + 「全部平台」重搜入口。 */
@Composable
private fun SearchEmptyBlock(
    detail: String?,
    offerAllSources: Boolean,
    onSearchAllSources: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(MusicSearchText.NONE, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (!detail.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                detail,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (offerAllSources) {
            Spacer(Modifier.height(12.dp))
            Text(
                MusicSearchText.TRY_ALL,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onSearchAllSources) { Text(MusicSearchText.ALL_SOURCES) }
        }
    }
}

/** R107：相关搜索词片，点击后直接重新搜索。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchRelatedBlock(queries: List<String>, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Text(
            MusicSearchText.SUGGEST,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            queries.forEach { kw ->
                Surface(
                    onClick = { onPick(kw) },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ) {
                    Text(
                        kw,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/** 搜索结果行：封面 + 歌名 + 歌手/专辑（复用 SongCoverImage） */
@Composable
private fun SearchResultRow(
    song: OnlineSong,
    sub: String,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    var favorite by remember(song.id) { mutableStateOf(MusicFavorites.isFavorite(context, song.id)) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongCoverImage(coverUrl = song.coverUrl, size = 46.dp, title = song.title, artist = song.artist)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(song.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (song.detailText.isNotBlank()) {
                Text(
                    song.detailText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (song.platformTag.isNotBlank()) {
                    SearchInfoTag(song.platformTag)
                }
                if (song.qualityTag.isNotBlank()) {
                    SearchInfoTag(song.qualityTag)
                } else if (song.resultType == MusicSearchType.SONG) {
                    SearchInfoTag("音质未标注")
                }
                if (song.album.isNotBlank() && sub.isBlank()) {
                    Text(song.album, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        if (song.resultType == MusicSearchType.SONG) {
            IconButton(
                onClick = { favorite = MusicFavorites.toggle(context, song) },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    if (favorite) "取消收藏" else "收藏",
                    tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                formatSearchDuration(song.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                when (song.resultType) {
                    MusicSearchType.ALBUM -> "专辑"
                    MusicSearchType.ARTIST -> "歌手"
                    MusicSearchType.PLAYLIST -> "歌单"
                    MusicSearchType.SONG -> ""
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SearchInfoTag(label: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun formatSearchDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "时长未知"
    val totalSeconds = durationMs / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(java.util.Locale.ROOT, minutes, seconds)
}
