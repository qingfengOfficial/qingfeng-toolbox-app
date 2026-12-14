package com.toolbox.allinone.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import androidx.navigation.compose.currentBackStackEntryAsState
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.lifetools.LifeToolCatalog
import com.toolbox.allinone.media.MusicFavorites
import com.toolbox.allinone.media.LocalPlaylistRepository
import com.toolbox.allinone.media.VideoCenterStore
import com.toolbox.allinone.reader.ReaderLibraryRepository
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.Screen
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfEmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton

private data class GlobalSearchResult(
    val id: String,
    val title: String,
    val detail: String,
    val group: String,
    val route: String,
    val searchableText: String = detail,
)

private val searchGroups = listOf("全部", "工具", "备忘", "音乐", "视频", "书籍", "生活")

private const val SEARCH_HISTORY_KEY = "global_search_history"

private fun loadSearchHistory(context: android.content.Context): List<String> = runCatching {
    val raw = context.getSharedPreferences("toolbox_prefs", android.content.Context.MODE_PRIVATE)
        .getString(SEARCH_HISTORY_KEY, null) ?: return emptyList()
    val array = org.json.JSONArray(raw)
    (0 until array.length()).map { array.getString(it) }
}.getOrDefault(emptyList())

private fun pushSearchHistory(context: android.content.Context, term: String) {
    val clean = term.trim()
    if (clean.isBlank()) return
    val next = (listOf(clean) + loadSearchHistory(context).filterNot { it.equals(clean, true) }).take(8)
    val array = org.json.JSONArray()
    next.forEach { array.put(it) }
    context.getSharedPreferences("toolbox_prefs", android.content.Context.MODE_PRIVATE)
        .edit().putString(SEARCH_HISTORY_KEY, array.toString()).apply()
}

private data class SearchQuick(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val route: String)

private val searchQuickEntries = listOf(
    SearchQuick("计算器", Icons.Default.Calculate, Screen.Calculator.route),
    SearchQuick("文件工具", Icons.Default.FolderOpen, Screen.FileTools.route),
    SearchQuick("小说阅读", Icons.Default.Book, QfRoutes.READER_HUB),
    SearchQuick("音乐", Icons.Default.MusicNote, QfRoutes.MUSIC_LIBRARY),
    SearchQuick("备忘", Icons.Default.Note, Screen.Memo.route),
    SearchQuick("天气", Icons.Default.Build, Screen.Weather.route),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(navController: NavController, initialQuery: String = "") {
    val context = LocalContext.current
    val currentEntry by navController.currentBackStackEntryAsState()
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var selectedGroup by remember { mutableStateOf("全部") }
    var allResults by remember { mutableStateOf<List<GlobalSearchResult>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf(loadSearchHistory(context)) }

    LaunchedEffect(context, currentEntry?.destination?.route) {
        if (currentEntry?.destination?.route != Screen.GlobalSearch.route) return@LaunchedEffect
        loading = true
        loadError = null
        val loadedAndError = withContext(Dispatchers.IO) {
            var noteLoadError: String? = null
            val results = buildList {
                toolItems.forEach { tool ->
                    val route = when (tool.route) {
                        "tool_music" -> QfRoutes.MUSIC_LIBRARY
                        "tool_reader" -> QfRoutes.READER_HUB
                        "tool_video" -> QfRoutes.VIDEO_CENTER
                        else -> tool.route
                    }
                    add(GlobalSearchResult("tool:${tool.route}", tool.name, tool.description, "工具", route))
                }
                LifeToolCatalog.all.forEach { tool ->
                    add(GlobalSearchResult("life:${tool.id}", tool.title, tool.description, "生活", tool.mvpRoute ?: "life_tool/${tool.id}"))
                }
                MusicFavorites.load(context).forEach { song ->
                    add(GlobalSearchResult("music:${song.platformTag}:${song.id}", song.title, listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · "), "音乐", QfRoutes.MUSIC_LIBRARY))
                }
                (VideoCenterStore.favorites(context) + VideoCenterStore.recent(context)).distinctBy { it.url }.forEach { video ->
                    add(GlobalSearchResult("video:${video.url}", video.title, video.description.ifBlank { video.sourceLabel.ifBlank { "最近播放或收藏" } }, "视频", QfRoutes.VIDEO_CENTER))
                }
                LocalPlaylistRepository(context).all().forEach { playlist ->
                    add(GlobalSearchResult("playlist:${playlist.id}", playlist.name, "本地歌单 · ${playlist.songUris.size} 首歌曲", "音乐", QfRoutes.LOCAL_PLAYLISTS))
                }
                ReaderLibraryRepository(context).all().forEach { book ->
                    add(GlobalSearchResult("book:${book.id}", book.title, "${book.author} · 阅读进度 ${book.progress}%", "书籍", QfRoutes.READER_HUB))
                }
                val notes = runCatching { AppDatabase.get(context).noteDao().getActive().take(5000) }
                    .onFailure { noteLoadError = "部分本地备忘未能加入搜索，请检查数据库状态。" }
                    .getOrDefault(emptyList())
                notes.forEach { note ->
                    add(GlobalSearchResult("note:${note.id}", note.title.ifBlank { "无标题备忘" }, note.content.replace('\n', ' ').take(110), "备忘", Screen.Memo.route, searchableText = note.content))
                }
            }
            results.distinctBy { it.id } to noteLoadError
        }
        allResults = loadedAndError.first
        loadError = loadedAndError.second
        loading = false
    }

    val normalizedQuery = query.trim()
    val filtered = remember(allResults, normalizedQuery, selectedGroup) {
        allResults.asSequence()
            .filter { selectedGroup == "全部" || it.group == selectedGroup }
            .filter { result ->
                normalizedQuery.isBlank() || result.title.contains(normalizedQuery, true) ||
                    result.detail.contains(normalizedQuery, true) || result.searchableText.contains(normalizedQuery, true) || result.group.contains(normalizedQuery, true)
            }
            .sortedWith(compareBy<GlobalSearchResult> { if (normalizedQuery.isNotBlank() && it.title.equals(normalizedQuery, true)) 0 else 1 }.thenBy { it.title })
            .take(300)
            .toList()
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "全局搜索",
                subtitle = "工具、备忘、音乐、视频与书架"
            )
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("搜索名称、作者、内容或关键词") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (query.isNotBlank()) {
                        pushSearchHistory(context, query)
                        history = loadSearchHistory(context)
                    }
                }),
                trailingIcon = {
                    if (query.isNotBlank()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "清除搜索") }
                },
            )
            Spacer(Modifier.height(10.dp))
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 4.dp)) {
                items(searchGroups) { group ->
                    FilterChip(selected = selectedGroup == group, onClick = { selectedGroup = group }, label = { Text(group) })
                }
            }
            Spacer(Modifier.height(8.dp))
            if (normalizedQuery.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("搜索结果", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(if (loading) "正在索引…" else "${filtered.size} 项", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            AnimatedVisibility(visible = loadError != null) {
                Text(loadError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
            }
            when {
                loading -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("正在整理本地内容…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                normalizedQuery.isBlank() -> SearchStartPanel(
                    history = history,
                    counts = allResults.groupingBy { it.group }.eachCount(),
                    total = allResults.size,
                    onHistoryClick = { query = it },
                    onClearHistory = {
                        context.getSharedPreferences("toolbox_prefs", android.content.Context.MODE_PRIVATE)
                            .edit().remove(SEARCH_HISTORY_KEY).apply()
                        history = emptyList()
                    },
                    onQuick = { navController.navigate(it) { launchSingleTop = true } },
                )
                filtered.isEmpty() -> QfEmptyState(
                    title = "没有找到相关内容",
                    message = "换个关键词，或切换上方分类继续查找。",
                    icon = Icons.Default.SearchOff,
                )
                else -> LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(filtered, key = { it.id }, contentType = { it.group }) { result ->
                        NativeSurfaceCard(Modifier.fillMaxWidth()) {
                            ListItem(
                                leadingContent = {
                                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                        Icon(
                                            imageVector = when (result.group) {
                                                "备忘" -> Icons.Default.Description
                                                "音乐" -> Icons.Default.MusicNote
                                                "视频" -> Icons.Default.Movie
                                                "书籍" -> Icons.Default.Book
                                                "生活" -> Icons.Default.Favorite
                                                else -> Icons.Default.Build
                                            },
                                            contentDescription = result.group,
                                            modifier = Modifier.padding(10.dp).size(21.dp),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                },
                                headlineContent = { Text(result.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
                                supportingContent = {
                                    Text(result.detail.ifBlank { result.group }, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                },
                                trailingContent = {
                                    AssistChip(onClick = {
                                        if (normalizedQuery.isNotBlank()) {
                                            pushSearchHistory(context, normalizedQuery)
                                            history = loadSearchHistory(context)
                                        }
                                        navController.navigate(result.route) { launchSingleTop = true }
                                    }, label = { Text("打开") })
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 空关键词时的搜索起始页：最近搜索、常用入口、本机索引概况。
 * 之前这里直接把整份索引铺出来，用户既不知道从哪搜起，也看不出索引里有什么。
 */
@Composable
private fun SearchStartPanel(
    history: List<String>,
    counts: Map<String, Int>,
    total: Int,
    onHistoryClick: (String) -> Unit,
    onClearHistory: () -> Unit,
    onQuick: (String) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (history.isNotEmpty()) {
            item {
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("最近搜索", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            androidx.compose.material3.TextButton(onClick = onClearHistory) { Text("清空", style = MaterialTheme.typography.labelMedium) }
                        }
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(history) { term ->
                                AssistChip(onClick = { onHistoryClick(term) }, label = { Text(term) })
                            }
                        }
                    }
                }
            }
        }
        item {
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("常用入口", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        searchQuickEntries.take(3).forEach { quick ->
                            AssistChip(
                                onClick = { onQuick(quick.route) },
                                label = { Text(quick.label, maxLines = 1) },
                                leadingIcon = { Icon(quick.icon, null, Modifier.size(16.dp)) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        searchQuickEntries.drop(3).forEach { quick ->
                            AssistChip(
                                onClick = { onQuick(quick.route) },
                                label = { Text(quick.label, maxLines = 1) },
                                leadingIcon = { Icon(quick.icon, null, Modifier.size(16.dp)) }
                            )
                        }
                    }
                }
            }
        }
        item {
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("本机索引 $total 项", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        searchGroups.drop(1).joinToString(" · ") { group ->
                            "$group ${counts[group] ?: 0}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "输入关键词开始搜索；内容只在本机建立索引，不会上传。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
