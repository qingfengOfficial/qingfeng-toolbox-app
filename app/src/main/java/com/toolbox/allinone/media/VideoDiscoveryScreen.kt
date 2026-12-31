package com.toolbox.allinone.media

import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfWavyLoadingProgress
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Card
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiChip


private val DISCOVERY_MODES = listOf("目录源", "发现榜单", "公开资料", "公版片库")
private val AREA_OPTIONS = listOf("全部", "大陆", "美国", "日本", "韩国", "香港", "台湾", "泰国", "其他")
private val YEAR_FALLBACK = listOf("全部", "2026", "2025", "2024", "2023", "2022", "2021", "2020", "2019")
private const val CATEGORY_CHIP_LIMIT = 16

/**
 * 发现榜单：只对用户自建的苹果CMS接口做 `ac=list` 分类浏览。
 *
 * 不内置站点、不抓取第三方榜单、不执行脚本。分类、地区、年份、排序全部是接口查询参数，
 * 接口不支持时由服务端返回空列表，界面给出可读提示。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoDiscoveryScreen(
    modifier: Modifier = Modifier,
    // 嵌入视频中心（悬浮顶栏 + 底部胶囊导航）时由外层传入避让内边距；独立使用保持原默认值。
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
    sources: List<VideoApiSource>,
    favoriteUrls: Set<String>,
    discoveryMode: String,
    onSelectMode: (String) -> Unit,
    onFavorite: ((VideoEntry) -> Unit)?,
    onOpenEntry: (VideoEntry) -> Unit,
    onManageSources: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val cmsSources = remember(sources) { sources.filter { it.kind == "CMS" } }
    var sourceId by rememberSaveable { mutableStateOf("") }
    var typeId by rememberSaveable { mutableStateOf("") }
    var area by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("time") }
    var categories by remember { mutableStateOf<List<CmsCategory>>(emptyList()) }
    var categoriesLoading by remember { mutableStateOf(false) }
    var categoriesError by remember { mutableStateOf<String?>(null) }
    var showAllCategories by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<VideoEntry>>(emptyList()) }
    var page by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(1) }
    var total by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loadedSourceId by remember { mutableStateOf("") }
    // 筛选切换要能抢在上一页请求前面；用序号丢弃过期响应，而不是用 loading 挡住新请求。
    var requestSeq by remember { mutableIntStateOf(0) }
    var categorySeq by remember { mutableIntStateOf(0) }
    val categoryCache = remember { mutableStateMapOf<String, List<CmsCategory>>() }

    val activeSource = cmsSources.firstOrNull { it.id == sourceId } ?: cmsSources.firstOrNull()

    fun loadPage(reset: Boolean, force: Boolean = false) {
        val source = activeSource ?: return
        if (!reset && loading) return
        if (!reset && pageCount > 0 && page >= pageCount) return
        val target = if (reset) 1 else page + 1
        val seq = ++requestSeq
        loading = true
        error = null
        scope.launch {
            val result = runCatching {
                fetchCmsBrowsePage(source, CmsBrowseFilter(typeId, area, year, sort), target, useCache = !force)
            }
            if (seq != requestSeq) return@launch
            loading = false
            result.onSuccess { pageResult ->
                val merged = if (reset) pageResult.entries else (entries + pageResult.entries).distinctBy { it.url }
                entries = merged
                page = if (pageResult.page > 0) pageResult.page else target
                pageCount = pageResult.pageCount.coerceAtLeast(1)
                total = pageResult.total
                loadedSourceId = source.id
                if (merged.isEmpty()) {
                    error = "接口没有返回条目；可能该分类/筛选不受支持，或接口需要登录。"
                } else if (reset) {
                    error = null
                }
            }.onFailure {
                error = "请求失败：${it.message.orEmpty().take(140)}"
            }
        }
    }

    fun loadCategories(force: Boolean = false) {
        val source = activeSource ?: return
        // 先递增序号：即使命中缓存，也要让上一个源的在途分类请求作废，
        // 否则旧响应回来会覆盖刚切过来的新源分类。
        val seq = ++categorySeq
        val cached = categoryCache[source.id]
        if (!force && cached != null) {
            categoriesLoading = false
            categories = cached
            categoriesError = null
            return
        }
        categoriesLoading = true
        categoriesError = null
        scope.launch {
            val result = runCatching { fetchCmsCategories(source) }
            if (seq != categorySeq) return@launch
            categoriesLoading = false
            result.onSuccess { list ->
                categoryCache[source.id] = list
                categories = list
                if (list.isEmpty()) categoriesError = "接口没有返回分类树，部分 CMS 只在 ac=videolist 返回数据。"
            }.onFailure {
                categoriesError = "分类加载失败：${it.message.orEmpty().take(120)}"
            }
        }
    }

    LaunchedEffect(activeSource?.id) {
        val source = activeSource ?: return@LaunchedEffect
        if (loadedSourceId != source.id) {
            typeId = ""
            area = ""
            year = ""
            sort = "time"
            entries = emptyList()
            page = 0
            pageCount = 1
            total = 0
            showAllCategories = false
            loadCategories()
            loadPage(true)
        }
    }

    // Apple CMS class trees usually use type_pid=0 for top-level entries. Show the
    // top level first, then the children of the selected parent so a 100+ category
    // source does not turn into one unusable scrolling row.
    val rootCategories = remember(categories) {
        categories.filter { category ->
            category.parentId.isBlank() || category.parentId == "0" || categories.none { it.id == category.parentId }
        }
    }
    val selectedCategory = remember(categories, typeId) { categories.firstOrNull { it.id == typeId } }
    val selectedParentId = remember(selectedCategory) { selectedCategory?.parentId.orEmpty() }
    // 一级分类自己就有子类时，选中它应当展开它的子类；二级分类则平铺同级，
    // 方便在兄弟分类之间直接切换。原来只看 parentId，一级分类永远展不开子类。
    val childCategories = remember(categories, selectedCategory) {
        val selected = selectedCategory ?: return@remember emptyList()
        val ownChildren = categories.filter { it.parentId == selected.id }
        when {
            ownChildren.isNotEmpty() -> ownChildren
            selected.parentId.isNotBlank() && selected.parentId != "0" ->
                categories.filter { it.parentId == selected.parentId }
            else -> emptyList()
        }
    }
    val visibleCategories = if (showAllCategories) rootCategories else rootCategories.take(CATEGORY_CHIP_LIMIT)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DISCOVERY_MODES.forEach { mode ->
                    MochiChip(
                        label = mode,
                        selected = discoveryMode == mode,
                        onClick = {
                            if (mode != discoveryMode) {
                                if (mode != "发现榜单") {
                                    error = null
                                }
                                onSelectMode(mode)
                            }
                        },
                    )
                }
            }
        }

        if (cmsSources.isEmpty()) {
            item {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Explore, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("发现榜单需要 CMS 接口", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        }
                        Text(
                            "先添加一个 CMS V10 接口，再按分类、地区、年份浏览。应用不内置任何片源或站点列表。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = onManageSources, modifier = Modifier.fillMaxWidth()) {
                            Text("去接口管理")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FilterList, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("筛选", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(
                            "${cmsSources.size} 个 CMS 接口",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        cmsSources.forEach { source ->
                            MochiChip(
                                label = source.name.take(14),
                                selected = source.id == activeSource?.id,
                                onClick = { sourceId = source.id },
                            )
                        }
                    }
                    Text(
                        "分类",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (categoriesLoading) {
                        QfWavyLoadingProgress(modifier = Modifier.fillMaxWidth().height(16.dp))
                    }
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        MochiChip(
                            label = "全部",
                            selected = typeId.isBlank(),
                            onClick = { if (typeId.isNotBlank()) { typeId = ""; loadPage(true) } },
                        )
                        visibleCategories.forEach { category ->
                            MochiChip(
                                // 选中子类时父级也保持高亮，用户能看出当前处在哪棵树下。
                                label = category.name.take(10),
                                selected = typeId == category.id || category.id == selectedParentId,
                                onClick = {
                                    if (typeId != category.id) {
                                        typeId = category.id
                                        loadPage(true)
                                    }
                                },
                            )
                        }
                        if (rootCategories.size > CATEGORY_CHIP_LIMIT) {
                            TextButton(onClick = { showAllCategories = !showAllCategories }) {
                                Text(if (showAllCategories) "收起" else "更多 ${rootCategories.size - CATEGORY_CHIP_LIMIT}")
                            }
                        }
                    }
                    if (childCategories.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("子类", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            childCategories.forEach { category ->
                                MochiChip(
                                    label = category.name.take(10),
                                    selected = typeId == category.id,
                                    onClick = {
                                        if (typeId != category.id) {
                                            typeId = category.id
                                            loadPage(true)
                                        }
                                    },
                                )
                            }
                        }
                    }
                    categoriesError?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    }
                    Text("地区", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        AREA_OPTIONS.forEach { option ->
                            val value = if (option == "全部") "" else option
                            MochiChip(
                                label = option,
                                selected = area == value,
                                onClick = { if (area != value) { area = value; loadPage(true) } },
                            )
                        }
                    }
                    Text("年份", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        YEAR_FALLBACK.forEach { option ->
                            val value = if (option == "全部") "" else option
                            MochiChip(
                                label = option,
                                selected = year == value,
                                onClick = { if (year != value) { year = value; loadPage(true) } },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("排序", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(10.dp))
                        MochiChip(
                            label = "最新",
                            selected = sort == "time",
                            onClick = { if (sort != "time") { sort = "time"; loadPage(true) } },
                        )
                        Spacer(Modifier.width(7.dp))
                        MochiChip(
                            label = "热门",
                            selected = sort == "hit",
                            onClick = { if (sort != "hit") { sort = "hit"; loadPage(true) } },
                        )
                        Spacer(Modifier.weight(1f))
                        IconButtonRefresh(enabled = !loading, onClick = { loadCategories(true); loadPage(true, force = true) })
                    }
                    Text(
                        if (total > 0) {
                            buildString {
                                append("共 ").append(total).append(" 条")
                                append(" · 第 ").append(page.coerceAtLeast(1)).append("/").append(pageCount.coerceAtLeast(1)).append(" 页")
                                activeSource?.name?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
                            }
                        } else {
                            "按分类浏览接口返回的条目"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }

        error?.let { message ->
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        message,
                        modifier = Modifier.padding(11.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        if (loading && entries.isEmpty()) {
            item { QfWavyLoadingProgress(modifier = Modifier.fillMaxWidth().height(16.dp)) }
        }

        if (!loading && entries.isEmpty()) {
            item {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            error ?: "当前筛选没有结果。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                typeId = ""
                                area = ""
                                year = ""
                                sort = "time"
                                showAllCategories = false
                                loadPage(true)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("清除筛选，重新加载") }
                    }
                }
            }
        }

        items(entries.chunked(3), key = { row -> row.joinToString("|") { it.id } }) { row ->
            VideoPosterRow(
                entries = row,
                columnCount = 3,
                onClick = onOpenEntry,
                favoriteUrls = favoriteUrls,
                onFavorite = onFavorite,
            )
        }

        if (entries.isNotEmpty()) {
            item {
                val hasMore = page < pageCount
                OutlinedButton(
                    onClick = { loadPage(false) },
                    enabled = !loading && hasMore,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp),
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("加载中")
                    } else if (hasMore) {
                        Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("加载第 ${page + 1} 页")
                    } else {
                        Text("已到最后一页 · 共 $total 条")
                    }
                }
            }
        }
    }
}

@Composable
private fun IconButtonRefresh(enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
            Text("刷新", fontSize = 11.sp)
        }
    }
}
