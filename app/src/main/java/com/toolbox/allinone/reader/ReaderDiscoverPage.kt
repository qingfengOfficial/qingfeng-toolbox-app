package com.toolbox.allinone.reader

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.toolbox.allinone.ui.theme.QfButton
import com.toolbox.allinone.ui.theme.QfStatePanel
import com.toolbox.allinone.ui.theme.QfTextButton
import ui.feice.mochi.basic.MochiTextField

private data class DiscoverSourceOption(
    val key: String,
    val label: String,
    val detail: String,
    val supportsDiscover: Boolean = true,
)

/** 最近搜索：只存在本机 SharedPreferences，最多 8 条，不参与云同步。 */
private object ReaderDiscoverSearchHistory {
    private const val PREFS = "reader_discover_prefs"
    private const val KEY_HISTORY = "recent_searches"
    private const val MAX_ITEMS = 8

    fun load(context: Context): List<String> {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_HISTORY, "").orEmpty()
        return raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_ITEMS)
    }

    fun add(context: Context, keyword: String): List<String> {
        val normalized = keyword.trim()
        if (normalized.isEmpty()) return load(context)
        val updated = (listOf(normalized) + load(context).filterNot { it.equals(normalized, ignoreCase = true) })
            .take(MAX_ITEMS)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_HISTORY, updated.joinToString("\n")).apply()
        return updated
    }

    fun clear(context: Context): List<String> {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_HISTORY).apply()
        return emptyList()
    }
}

/** 推荐页展示布局：封面书城（默认）或纵向列表。 */
private enum class DiscoverLayoutMode { COVER, LIST }

/** 布局偏好只存本机，换源/重启后保持用户上次选择。 */
private object ReaderDiscoverLayoutStore {
    private const val PREFS = "reader_discover_prefs"
    private const val KEY_LAYOUT = "layout_mode"

    fun load(context: Context): DiscoverLayoutMode {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAYOUT, DiscoverLayoutMode.COVER.name)
        return runCatching { DiscoverLayoutMode.valueOf(raw ?: "") }.getOrDefault(DiscoverLayoutMode.COVER)
    }

    fun save(context: Context, mode: DiscoverLayoutMode) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LAYOUT, mode.name).apply()
    }
}

/** 粗判书源是否配置了发现页；解析失败时按“不支持”处理，但仍可在关闭筛选后选择。 */
private fun supportsDiscover(source: ReaderBookSource): Boolean = runCatching {
    val root = org.json.JSONObject(source.rawJson)
    if (root.optString("exploreUrl").isNotBlank()) return@runCatching true
    if (root.optString("ruleFindUrl").isNotBlank()) return@runCatching true
    val exploreRule = root.opt("ruleExplore")
    when (exploreRule) {
        is org.json.JSONObject -> exploreRule.length() > 0
        is String -> exploreRule.isNotBlank()
        else -> false
    }
}.getOrDefault(false)

private fun discoverBookKey(book: OnlineNovel): String =
    "${book.source}:${book.customSourceId.orEmpty()}:${book.bookUrl ?: book.textUrl}:${book.id}"

private fun discoverSourceLabel(source: String, customSources: List<ReaderBookSource>): String = when (source) {
    ReaderOnlineRepository.SOURCE_GUTENBERG -> "外文经典"
    ReaderOnlineRepository.SOURCE_WIKISOURCE -> "中文维基文库"
    "custom:all" -> "全部自定义源"
    else -> customSources.firstOrNull { "custom:${it.id}" == source }?.name ?: "自定义书源"
}

private fun discoverSourceDetail(source: String, customSources: List<ReaderBookSource>): String = when {
    source == ReaderOnlineRepository.SOURCE_GUTENBERG -> "公共领域 · Project Gutenberg"
    source == ReaderOnlineRepository.SOURCE_WIKISOURCE -> "公共领域 · 中文维基文库"
    source == "custom:all" -> "聚合搜索全部已启用书源"
    else -> "自定义书源 · ${customSources.firstOrNull { "custom:${it.id}" == source }?.group?.ifBlank { "未分组" } ?: "未分组"}"
}

private fun defaultRankingTitle(source: String): String = when (source) {
    ReaderOnlineRepository.SOURCE_GUTENBERG -> "人气下载榜"
    ReaderOnlineRepository.SOURCE_WIKISOURCE -> "文库精选榜"
    else -> "热门榜"
}

/**
 * 书城式小说推荐页：
 * 顶部搜索 + 书源切换；默认展示编辑精选轮播、热门推荐横滑、可切换标签的排行榜、
 * 各分类书单；输入关键词后在同一页切换为搜索结果。
 */
@Composable
internal fun ReaderDiscoverPage(
    query: String,
    source: String,
    customSources: List<ReaderBookSource>,
    discoverGroups: List<ExploreGroup>,
    discoverLoading: Boolean,
    discoverError: String?,
    onRefreshDiscover: () -> Unit,
    onManageSources: () -> Unit,
    onSourceChanged: (String) -> Unit,
    onQueryChanged: (String) -> Unit,
    books: List<OnlineNovel>,
    loading: Boolean,
    error: String?,
    searchActive: Boolean,
    onSearch: () -> Unit,
    onQuickSearch: (String) -> Unit,
    onExitSearch: () -> Unit,
    onOpen: (OnlineNovel) -> Unit,
    onSave: (OnlineNovel) -> Unit,
) {
    val context = LocalContext.current
    var showSourcePicker by remember { mutableStateOf(false) }
    var sourceFilter by remember { mutableStateOf("") }
    var onlyDiscoverCapable by remember { mutableStateOf(false) }
    var searchHistory by remember(context) { mutableStateOf(ReaderDiscoverSearchHistory.load(context)) }
    var layoutMode by remember(context) { mutableStateOf(ReaderDiscoverLayoutStore.load(context)) }

    val sourceOptions = remember(customSources) {
        buildList {
            add(DiscoverSourceOption(ReaderOnlineRepository.SOURCE_GUTENBERG, "外文经典", "公共领域 · Project Gutenberg"))
            add(DiscoverSourceOption(ReaderOnlineRepository.SOURCE_WIKISOURCE, "中文维基文库", "公共领域 · 中文维基文库"))
            if (customSources.size > 1) {
                add(DiscoverSourceOption("custom:all", "全部自定义源", "聚合搜索全部已启用书源"))
            }
            customSources.forEach { item ->
                add(
                    DiscoverSourceOption(
                        key = "custom:${item.id}",
                        label = item.name.ifBlank { "未命名书源" },
                        detail = "自定义书源 · ${item.group.ifBlank { "未分组" }}",
                        supportsDiscover = supportsDiscover(item),
                    )
                )
            }
        }
    }
    val currentSourceLabel = discoverSourceLabel(source, customSources)

    val cleanGroups = remember(discoverGroups) { discoverGroups.filter { it.books.isNotEmpty() } }
    val heroBooks = remember(cleanGroups) {
        cleanGroups.firstOrNull()?.books.orEmpty().distinctBy { discoverBookKey(it) }.take(5)
    }
    val heroKeys = remember(heroBooks) { heroBooks.map { discoverBookKey(it) }.toSet() }
    val allBooks = remember(cleanGroups) {
        cleanGroups.flatMap { it.books }.distinctBy { discoverBookKey(it) }
    }
    val hotBooks = remember(cleanGroups, heroKeys, allBooks) {
        val rest = cleanGroups.firstOrNull()?.books.orEmpty().drop(5) +
            cleanGroups.drop(1).flatMap { it.books }
        rest.distinctBy { discoverBookKey(it) }
            .filterNot { discoverBookKey(it) in heroKeys }
            .take(12)
            .ifEmpty { allBooks.filterNot { discoverBookKey(it) in heroKeys }.take(12) }
            .ifEmpty { allBooks.take(12) }
    }
    val rankingTabs = remember(cleanGroups, allBooks, source) {
        val rankRegex = Regex("榜|排行|排名|畅销|热门|月票|推荐票|人气|口碑|新书|完本|完结|点击|收藏|精选")
        val ranked = cleanGroups
            .filter { rankRegex.containsMatchIn(it.title) }
            .map { it.title to it.books.distinctBy(::discoverBookKey).take(12) }
            .take(4)
        ranked.ifEmpty {
            val sorted = if (source == ReaderOnlineRepository.SOURCE_GUTENBERG) {
                allBooks.sortedWith(compareByDescending<OnlineNovel> { it.downloads }.thenBy { it.id })
            } else {
                allBooks
            }
            listOf(defaultRankingTitle(source) to sorted.take(12))
        }
    }
    val rankedTitles = remember(rankingTabs) { rankingTabs.map { it.first }.toSet() }
    val sections = remember(cleanGroups, rankedTitles, allBooks) {
        val fromGroups = cleanGroups
            .filter { it.title !in rankedTitles }
            .map { it.title to it.books.distinctBy(::discoverBookKey).take(12) }
        (fromGroups.ifEmpty { listOf("更多推荐" to allBooks.take(12)) }).take(8)
    }
    val rankingSignature = rankingTabs.joinToString("|") { it.first }
    var rankingIndex by remember(source, rankingSignature) { mutableIntStateOf(0) }
    val activeRanking = rankingTabs.getOrNull(rankingIndex.coerceIn(0, (rankingTabs.size - 1).coerceAtLeast(0)))

    val suggestions = remember(source, cleanGroups) {
        when (source) {
            ReaderOnlineRepository.SOURCE_GUTENBERG -> listOf("Pride and Prejudice", "Sherlock Holmes", "Dracula", "Jane Eyre")
            ReaderOnlineRepository.SOURCE_WIKISOURCE -> listOf("红楼梦", "西游记", "三国演义", "水浒传")
            "custom:all" -> listOf("都市", "玄幻", "穿越", "悬疑")
            else -> cleanGroups.flatMap { it.books }.map { it.title }.distinct().take(4)
        }
    }
    val failedGroupCount = discoverGroups.count { it.error != null && it.books.isEmpty() }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DiscoverSearchHeader(
                query = query,
                searchLoading = loading,
                searchActive = searchActive,
                sourceLabel = currentSourceLabel,
                sourceDetail = discoverSourceDetail(source, customSources),
                layout = layoutMode,
                onLayoutModeChange = { mode ->
                    layoutMode = mode
                    ReaderDiscoverLayoutStore.save(context, mode)
                },
                placeholder = when {
                    source == ReaderOnlineRepository.SOURCE_GUTENBERG -> "英文书名或作者，如 Pride and Prejudice"
                    source == ReaderOnlineRepository.SOURCE_WIKISOURCE -> "书名或作者，如 红楼梦"
                    source == "custom:all" -> "在全部已启用书源中搜索书名或作者"
                    else -> "在「$currentSourceLabel」搜索书名或作者"
                },
                suggestions = suggestions,
                searchHistory = if (searchActive) emptyList() else searchHistory,
                onSourceClick = { showSourcePicker = true; sourceFilter = "" },
                onManageSources = onManageSources,
                onQueryChanged = onQueryChanged,
                onSearch = {
                    searchHistory = ReaderDiscoverSearchHistory.add(context, query)
                    onSearch()
                },
                onQuickSearch = { keyword ->
                    searchHistory = ReaderDiscoverSearchHistory.add(context, keyword)
                    onQuickSearch(keyword)
                },
                onHistorySelect = { keyword ->
                    searchHistory = ReaderDiscoverSearchHistory.add(context, keyword)
                    onQuickSearch(keyword)
                },
                onClearHistory = { searchHistory = ReaderDiscoverSearchHistory.clear(context) },
                onClearQuery = onExitSearch,
            )
        }

        if (searchActive) {
            if (loading) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(
                                if (books.isEmpty()) "正在搜索「$query」…" else "已返回 ${books.size} 条，其余结果仍在加载…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (error != null && books.isEmpty()) {
                item {
                    DiscoverErrorCard(
                        title = "没有搜到结果",
                        message = error,
                        onRetry = onSearch,
                        onSecondary = onExitSearch,
                        secondaryLabel = "返回推荐",
                    )
                }
            } else if (error != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                error,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            QfTextButton(onClick = onSearch) { Text("重试") }
                        }
                    }
                }
            }
            if (books.isNotEmpty() || (!loading && error == null)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("搜索结果", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (books.isEmpty()) "没有找到匹配书目"
                                else "${books.size} 条 · ${books.map { it.customSourceId ?: it.source }.distinct().size} 个来源",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        QfTextButton(onClick = onExitSearch) {
                            Icon(Icons.Default.Close, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("返回推荐")
                        }
                    }
                }
            }
            if (books.isEmpty() && !loading) {
                item {
                    DiscoverEmptyCard(
                        title = "换个关键词试试",
                        message = "可以试试书名、作者名，或点击「返回推荐」浏览排行榜与分类书单。",
                        actionLabel = "返回推荐",
                        onAction = onExitSearch,
                    )
                }
            }
            itemsIndexed(
                items = books,
                key = { index, book -> "search:$index:${discoverBookKey(book)}" },
            ) { _, book ->
                DiscoverSearchResultCard(
                    book = book,
                    sourceLabel = discoverSourceLabel(
                        if (book.source == ReaderOnlineRepository.SOURCE_CUSTOM && book.customSourceId != null) {
                            "custom:${book.customSourceId}"
                        } else book.source,
                        customSources,
                    ),
                    onOpen = { onOpen(book) },
                    onSave = { onSave(book) },
                )
            }
        } else if (source == "custom:all") {
            item {
                DiscoverEmptyCard(
                    title = "请选择一个具体书源",
                    message = "「全部自定义源」用于聚合搜索。浏览推荐与排行榜时，需要先选择一个支持发现页的书源。",
                    actionLabel = "选择书源",
                    onAction = { showSourcePicker = true; sourceFilter = "" },
                )
            }
            item {
                QfStatePanel(
                    title = "书源管理",
                    message = "可以导入、启用或更新自定义书源，再回到这里浏览该书的推荐与榜单。",
                    icon = Icons.Default.RssFeed,
                    actionLabel = "管理书源",
                    onAction = onManageSources,
                )
            }
        } else {
            when {
                discoverLoading -> {
                    item { DiscoverSkeleton() }
                }
                discoverError != null -> {
                    item {
                        DiscoverErrorCard(
                            title = "推荐内容加载失败",
                            message = discoverError,
                            onRetry = onRefreshDiscover,
                            onSecondary = onManageSources,
                            secondaryLabel = "管理书源",
                        )
                    }
                }
                cleanGroups.isEmpty() -> {
                    item {
                        DiscoverEmptyCard(
                            title = "暂无推荐内容",
                            message = "该来源暂时没有返回推荐或榜单。可以切换书源，或到书源管理检查导入的书源是否启用并配置了发现页。",
                            actionLabel = "切换书源",
                            onAction = { showSourcePicker = true; sourceFilter = "" },
                        )
                    }
                }
                else -> {
                    if (layoutMode == DiscoverLayoutMode.COVER) {
                        if (heroBooks.isNotEmpty()) {
                            item { DiscoverHeroCarousel(books = heroBooks, sourceLabel = currentSourceLabel, onOpen = onOpen) }
                        }
                        if (hotBooks.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DiscoverSectionHeading("热门推荐", "根据当前书源实时解析 · 点击封面查看详情")
                                    LazyRow(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        contentPadding = PaddingValues(horizontal = 1.dp, vertical = 2.dp),
                                    ) {
                                        items(hotBooks, key = { "hot:${discoverBookKey(it)}" }) { book ->
                                            DiscoverCoverCard(book = book, badge = null, onClick = { onOpen(book) })
                                        }
                                    }
                                }
                            }
                        }
                    } else if (hotBooks.isNotEmpty()) {
                        item {
                            DiscoverBookListCard(
                                title = "热门推荐",
                                subtitle = "列表视图 · 根据当前书源实时解析",
                                books = hotBooks,
                                source = source,
                                customSources = customSources,
                                currentSourceLabel = currentSourceLabel,
                                onOpen = onOpen,
                                maxItems = 10,
                            )
                        }
                    }
                    if (rankingTabs.isNotEmpty() && activeRanking != null) {
                        item {
                            DiscoverRankingCard(
                                tabs = rankingTabs.map { it.first },
                                selectedIndex = rankingIndex.coerceIn(0, rankingTabs.lastIndex),
                                books = activeRanking.second,
                                source = source,
                                sourceLabel = currentSourceLabel,
                                onSelectTab = { rankingIndex = it },
                                onOpen = onOpen,
                            )
                        }
                    }
                    if (layoutMode == DiscoverLayoutMode.COVER) {
                        itemsIndexed(sections, key = { index, item -> "section:$index:${item.first}" }) { _, section ->
                            val title = section.first
                            val sectionBooks = section.second
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DiscoverSectionHeading(title, "共 ${sectionBooks.size} 本 · 左右滑动查看更多")
                                LazyRow(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(horizontal = 1.dp, vertical = 2.dp),
                                ) {
                                    items(sectionBooks, key = { book -> "section:$title:${discoverBookKey(book)}" }) { book ->
                                        DiscoverCoverCard(book = book, badge = null, onClick = { onOpen(book) })
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(sections, key = { index, item -> "section:$index:${item.first}" }) { _, section ->
                            val title = section.first
                            val sectionBooks = section.second
                            DiscoverBookListCard(
                                title = title,
                                subtitle = "列表视图 · 共 ${sectionBooks.size} 本",
                                books = sectionBooks,
                                source = source,
                                customSources = customSources,
                                currentSourceLabel = currentSourceLabel,
                                onOpen = onOpen,
                                maxItems = 8,
                            )
                        }
                    }
                    if (failedGroupCount > 0) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "有 $failedGroupCount 个分类加载失败，可刷新重试或切换书源",
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    QfTextButton(onClick = onRefreshDiscover) { Text("刷新") }
                                }
                            }
                        }
                    }
                    item {
                        DiscoverFooterInfo(
                            source = source,
                            sourceLabel = currentSourceLabel,
                            groupCount = cleanGroups.size,
                            onRefresh = onRefreshDiscover,
                            onSwitchSource = { showSourcePicker = true; sourceFilter = "" },
                            onManageSources = onManageSources,
                        )
                    }
                }
            }
        }
    }

    if (showSourcePicker) {
        val keyword = sourceFilter.trim()
        val discoverCapableCount = sourceOptions.count {
            it.key.startsWith("custom:") && it.key != "custom:all" && it.supportsDiscover
        }
        val filteredOptions = sourceOptions.filter { option ->
            val matchesKeyword = keyword.isBlank() ||
                option.label.contains(keyword, ignoreCase = true) ||
                option.detail.contains(keyword, ignoreCase = true)
            val matchesScope = !onlyDiscoverCapable || option.key == source || option.supportsDiscover
            matchesKeyword && matchesScope
        }
        AlertDialog(
            onDismissRequest = { showSourcePicker = false; sourceFilter = "" },
            title = { Text("选择书源", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiTextField(
                        value = sourceFilter,
                        onValueChange = { sourceFilter = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "按名称、分组筛选书源",
                        singleLine = true,
                        leading = { Icon(Icons.Default.Search, null) },
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DiscoverFilterPill(
                            label = "全部书源",
                            selected = !onlyDiscoverCapable,
                            onClick = { onlyDiscoverCapable = false },
                        )
                        DiscoverFilterPill(
                            label = "支持推荐 ($discoverCapableCount)",
                            selected = onlyDiscoverCapable,
                            onClick = { onlyDiscoverCapable = true },
                        )
                    }
                    Text(
                        "共 ${filteredOptions.size} 个可选来源（内置 2 个 · 自定义 ${customSources.size} 个）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyColumn(
                        Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filteredOptions, key = { it.key }) { option ->
                            val selected = option.key == source
                            Surface(
                                onClick = {
                                    showSourcePicker = false
                                    sourceFilter = ""
                                    if (!selected) onSourceChanged(option.key)
                                },
                                shape = RoundedCornerShape(15.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f),
                                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            option.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            if (option.key.startsWith("custom:") && option.key != "custom:all" && !option.supportsDiscover) {
                                                "${option.detail} · 未配置发现页"
                                            } else {
                                                option.detail
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (selected) {
                                        Text(
                                            "当前",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                        if (filteredOptions.isEmpty()) {
                            item {
                                Text(
                                    "没有匹配的书源，换个关键词试试",
                                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                QfTextButton(onClick = { showSourcePicker = false; sourceFilter = "" }) { Text("关闭") }
            },
            dismissButton = {
                QfTextButton(onClick = {
                    showSourcePicker = false
                    sourceFilter = ""
                    onManageSources()
                }) { Text("管理书源") }
            },
        )
    }
}

@Composable
private fun DiscoverSearchHeader(
    query: String,
    searchLoading: Boolean,
    searchActive: Boolean,
    sourceLabel: String,
    sourceDetail: String,
    layout: DiscoverLayoutMode,
    onLayoutModeChange: (DiscoverLayoutMode) -> Unit,
    placeholder: String,
    suggestions: List<String>,
    searchHistory: List<String>,
    onSourceClick: () -> Unit,
    onManageSources: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onSearch: () -> Unit,
    onQuickSearch: (String) -> Unit,
    onHistorySelect: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClearQuery: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onSourceClick,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.74f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(Icons.Default.AutoStories, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                sourceLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                sourceDetail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(Icons.Default.SwapHoriz, "切换书源", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
                Surface(
                    onClick = onManageSources,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                ) {
                    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.RssFeed, "管理书源", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                    }
                }
                if (!searchActive) {
                    DiscoverLayoutToggle(layout = layout, onSelect = onLayoutModeChange)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                MochiTextField(
                    value = query,
                    onValueChange = onQueryChanged,
                    modifier = Modifier.weight(1f),
                    placeholder = placeholder,
                    singleLine = true,
                    leading = { Icon(Icons.Default.Search, null) },
                )
                Spacer(Modifier.width(6.dp))
                when {
                    searchLoading -> Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                    searchActive -> {
                        IconButton(onClick = onClearQuery) {
                            Icon(Icons.Default.Close, "返回推荐", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    else -> {
                        IconButton(onClick = onSearch) {
                            Icon(Icons.Default.Search, "搜索书目", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            if (searchHistory.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "最近搜索",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    searchHistory.forEach { keyword ->
                        Surface(
                            onClick = { onHistorySelect(keyword) },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f),
                        ) {
                            Text(
                                keyword,
                                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                            )
                        }
                    }
                    Surface(
                        onClick = onClearHistory,
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent,
                    ) {
                        Text(
                            "清空",
                            Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (suggestions.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "大家都在搜",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    suggestions.forEach { keyword ->
                        Surface(
                            onClick = { onQuickSearch(keyword) },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.56f),
                        ) {
                            Text(
                                keyword,
                                Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverLayoutToggle(layout: DiscoverLayoutMode, onSelect: (DiscoverLayoutMode) -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Row(
            Modifier.height(42.dp).padding(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DiscoverLayoutToggleItem(
                icon = Icons.Default.GridView,
                label = "封面视图",
                selected = layout == DiscoverLayoutMode.COVER,
                onClick = { onSelect(DiscoverLayoutMode.COVER) },
            )
            DiscoverLayoutToggleItem(
                icon = Icons.Default.ViewList,
                label = "列表视图",
                selected = layout == DiscoverLayoutMode.LIST,
                onClick = { onSelect(DiscoverLayoutMode.LIST) },
            )
        }
    }
}

@Composable
private fun DiscoverLayoutToggleItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f) else Color.Transparent,
        modifier = Modifier.size(width = 34.dp, height = 38.dp),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun DiscoverHeroCarousel(
    books: List<OnlineNovel>,
    sourceLabel: String,
    onOpen: (OnlineNovel) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { books.size })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            contentPadding = PaddingValues(horizontal = 1.dp),
            modifier = Modifier.fillMaxWidth().height(194.dp),
        ) { page ->
            val book = books[page]
            Surface(
                onClick = { onOpen(book) },
                shape = RoundedCornerShape(28.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)).background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.surfaceVariant,
                            )
                        )
                    )
                ) {
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 14.dp)
                            .size(108.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                    )
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                                Row(
                                    Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                                    Text(
                                        "编辑精选 · $sourceLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                book.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontSize = 20.sp,
                                lineHeight = 25.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                book.author.ifBlank { "未知作者" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.74f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                                Row(
                                    Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        "查看详情",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                            shadowElevation = 6.dp,
                            modifier = Modifier.size(width = 92.dp, height = 128.dp),
                        ) {
                            DiscoverBookCover(book, Modifier.fillMaxSize(), cornerRadius = 16)
                        }
                    }
                }
            }
        }
        if (books.size > 1) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                books.indices.forEach { index ->
                    val selected = index == pagerState.currentPage
                    Box(
                        Modifier.padding(horizontal = 3.dp)
                            .size(width = if (selected) 18.dp else 6.dp, height = 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverSectionHeading(title: String, subtitle: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DiscoverCoverCard(
    book: OnlineNovel,
    badge: String?,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        modifier = Modifier.width(104.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.size(width = 104.dp, height = 140.dp),
                ) {
                    DiscoverBookCover(book, Modifier.fillMaxSize(), cornerRadius = 15)
                }
                if (!badge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 15.dp, bottomEnd = 12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopStart),
                    ) {
                        Text(
                            badge,
                            Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Text(
                book.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp,
                modifier = Modifier.heightIn(min = 36.dp),
            )
            Text(
                book.author.ifBlank { "未知作者" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 列表视图下的书单卡片：复用榜单行样式，按顺序纵向展示。 */
@Composable
private fun DiscoverBookListCard(
    title: String,
    subtitle: String,
    books: List<OnlineNovel>,
    source: String,
    customSources: List<ReaderBookSource>,
    currentSourceLabel: String,
    onOpen: (OnlineNovel) -> Unit,
    maxItems: Int = 10,
) {
    val visible = remember(books, maxItems) { books.take(maxItems) }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    "${visible.size} 本",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(4.dp))
            visible.forEachIndexed { index, book ->
                val bookSourceKey = when {
                    book.source == ReaderOnlineRepository.SOURCE_CUSTOM && !book.customSourceId.isNullOrBlank() ->
                        "custom:${book.customSourceId}"
                    book.source.isNotBlank() -> book.source
                    else -> source
                }
                val label = if (bookSourceKey.startsWith("custom:")) {
                    discoverSourceLabel(bookSourceKey, customSources)
                } else {
                    currentSourceLabel
                }
                DiscoverRankingRow(
                    rank = index + 1,
                    book = book,
                    source = bookSourceKey,
                    sourceLabel = label,
                    onClick = { onOpen(book) },
                )
                if (index != visible.lastIndex) {
                    HorizontalDivider(
                        Modifier.padding(start = 66.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverRankingCard(
    tabs: List<String>,
    selectedIndex: Int,
    books: List<OnlineNovel>,
    source: String,
    sourceLabel: String,
    onSelectTab: (Int) -> Unit,
    onOpen: (OnlineNovel) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                    Icon(
                        Icons.Default.Star,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(7.dp).size(19.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text("排行榜", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "实时榜单 · 点击条目查看书籍详情",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, title ->
                    val selected = index == selectedIndex
                    Surface(
                        onClick = { onSelectTab(index) },
                        shape = RoundedCornerShape(50),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            title,
                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            if (books.isEmpty()) {
                Text(
                    "该榜单暂无书籍",
                    Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                books.forEachIndexed { index, book ->
                    DiscoverRankingRow(
                        rank = index + 1,
                        book = book,
                        source = source,
                        sourceLabel = sourceLabel,
                        onClick = { onOpen(book) },
                    )
                    if (index != books.lastIndex) {
                        HorizontalDivider(
                            Modifier.padding(start = 66.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverRankingRow(
    rank: Int,
    book: OnlineNovel,
    source: String,
    sourceLabel: String,
    onClick: () -> Unit,
) {
    val badgeColor = when (rank) {
        1 -> Color(0xFFD9A13B)
        2 -> Color(0xFF98A2AE)
        3 -> Color(0xFFB97845)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeContent = if (rank <= 3) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(8.dp)).background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    rank.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeContent,
                )
            }
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(width = 40.dp, height = 54.dp),
            ) {
                DiscoverBookCover(book, Modifier.fillMaxSize(), cornerRadius = 9)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    book.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${book.author.ifBlank { "未知作者" }} · ${rankingMeta(book, source, sourceLabel)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Default.ChevronRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun rankingMeta(book: OnlineNovel, source: String, sourceLabel: String): String = when {
    source == ReaderOnlineRepository.SOURCE_GUTENBERG && book.downloads > 0 -> "下载热度 ${book.downloads}"
    book.source == ReaderOnlineRepository.SOURCE_WIKISOURCE -> "中文维基文库"
    book.source == ReaderOnlineRepository.SOURCE_CUSTOM || source.startsWith("custom:") -> sourceLabel
    book.downloads > 0 -> "下载热度 ${book.downloads}"
    else -> sourceLabel
}

@Composable
private fun DiscoverSearchResultCard(
    book: OnlineNovel,
    sourceLabel: String,
    onOpen: () -> Unit,
    onSave: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(width = 68.dp, height = 90.dp),
            ) {
                DiscoverBookCover(book, Modifier.fillMaxSize(), cornerRadius = 13)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    book.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    book.author.ifBlank { "未知作者" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    rankingMeta(book, book.source, sourceLabel),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    QfButton(
                        onClick = onOpen,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Default.MenuBook, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("详情", style = MaterialTheme.typography.labelMedium)
                    }
                    QfTextButton(onClick = onSave) {
                        Icon(Icons.Default.Bookmark, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("收藏", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverBookCover(book: OnlineNovel, modifier: Modifier, cornerRadius: Int) {
    Box(
        modifier.clip(RoundedCornerShape(cornerRadius.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(
                Icons.Default.AutoStories,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                book.title.trim().take(2),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
            )
        }
        if (book.coverUrl.isNotBlank()) {
            AsyncImage(
                model = book.coverUrl,
                contentDescription = "《${book.title}》封面",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun DiscoverSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth().height(194.dp),
        ) {
            Column(
                Modifier.fillMaxSize().padding(18.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        "正在加载推荐与榜单…",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "首次打开会解析书源分类，可能需要几秒",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(width = 104.dp, height = 140.dp),
                ) {}
            }
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth().height(180.dp),
        ) {}
    }
}

@Composable
private fun DiscoverErrorCard(
    title: String,
    message: String,
    onRetry: () -> Unit,
    onSecondary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(shape = RoundedCornerShape(11.dp), color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)) {
                    Icon(
                        Icons.Default.Refresh,
                        null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(8.dp).size(19.dp),
                    )
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QfButton(onClick = onRetry, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("重新加载")
                }
                if (onSecondary != null && secondaryLabel != null) {
                    QfTextButton(onClick = onSecondary) { Text(secondaryLabel) }
                }
            }
        }
    }
}

@Composable
private fun DiscoverEmptyCard(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(Icons.Default.AutoStories, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(2.dp))
                QfButton(onClick = onAction, shape = RoundedCornerShape(14.dp)) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun DiscoverFilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Text(
            label,
            Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun DiscoverFooterInfo(
    source: String,
    sourceLabel: String,
    groupCount: Int,
    onRefresh: () -> Unit,
    onSwitchSource: () -> Unit,
    onManageSources: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(
                "「$sourceLabel」共 $groupCount 个推荐分组",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                when (source) {
                    ReaderOnlineRepository.SOURCE_GUTENBERG ->
                        "推荐与榜单来自 Gutendex / Project Gutenberg 公开目录；人气榜按目录下载热度排序。"
                    ReaderOnlineRepository.SOURCE_WIKISOURCE ->
                        "推荐内容来自中文维基文库公开接口；不同作品的版权与许可状态请在来源页面确认。"
                    else ->
                        "推荐与榜单由你导入的书源规则实时解析，内容与可用性取决于书源站点；请只导入可信书源。"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                QfTextButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("刷新推荐")
                }
                QfTextButton(onClick = onSwitchSource) { Text("切换书源") }
                QfTextButton(onClick = onManageSources) { Text("管理书源") }
            }
        }
    }
}
