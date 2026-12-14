package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.data.db.NoteEntity
import com.toolbox.allinone.lifetools.LifeToolActionKit
import com.toolbox.allinone.lifetools.LifeToolCatalog
import com.toolbox.allinone.media.MusicFavorites
import com.toolbox.allinone.media.OnlineSong
import com.toolbox.allinone.media.VideoCenterStore
import com.toolbox.allinone.reader.ReaderLibraryRepository
import com.toolbox.allinone.reader.ShelfBook
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.Screen
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfEmptyState
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.ToolAccentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class FavoriteSnapshot(
    val music: List<OnlineSong>,
    val videos: List<com.toolbox.allinone.media.VideoEntry>,
    val books: List<ShelfBook>,
    val notes: List<NoteEntity>,
)

@Composable
fun FavoritesScreen(navController: NavController) {
    val context = LocalContext.current
    val currentEntry by navController.currentBackStackEntryAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val tools = remember { toolItems }
    var favoriteRevision by remember { mutableIntStateOf(0) }
    var musicFavorites by remember { mutableStateOf(emptyList<OnlineSong>()) }
    var videoFavorites by remember { mutableStateOf(emptyList<com.toolbox.allinone.media.VideoEntry>()) }
    var pinnedBooks by remember { mutableStateOf(emptyList<ShelfBook>()) }
    var pinnedNotes by remember { mutableStateOf(emptyList<NoteEntity>()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) favoriteRevision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(context) {
        val prefs = context.getSharedPreferences("toolbox_prefs", 0)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "favorite_tools" || key == "life_tool_favorites") favoriteRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val lifeFavorites = remember(favoriteRevision) {
        LifeToolCatalog.all.filter { LifeToolActionKit.isFavorite(context, it.id) }
    }
    val favorites = remember(tools, favoriteRevision) {
        tools.filter { context.getSharedPreferences("toolbox_prefs", 0).getStringSet("favorite_tools", emptySet()).orEmpty().contains(it.route) }
    }

    LaunchedEffect(favoriteRevision, context, currentEntry?.destination?.route) {
        if (currentEntry?.destination?.route != Screen.Favorites.route) return@LaunchedEffect
        val snapshot = withContext(Dispatchers.IO) {
            runCatching {
                FavoriteSnapshot(
                    music = MusicFavorites.load(context),
                    videos = VideoCenterStore.favorites(context),
                    books = ReaderLibraryRepository(context).all().filter { it.pinned },
                    notes = AppDatabase.get(context).noteDao().getActive().filter { it.pinned },
                )
            }.getOrNull()
        }
        if (snapshot != null) {
            musicFavorites = snapshot.music
            videoFavorites = snapshot.videos
            pinnedBooks = snapshot.books
            pinnedNotes = snapshot.notes
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FeatureHero(
                title = "我的收藏",
                subtitle = "工具、音乐、视频、书籍和置顶备忘集中管理。",
                icon = Icons.Default.Favorite,
                eyebrow = "统一收藏中心",
                accent = MaterialTheme.colorScheme.primary,
            )
        }
        item {
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Favorite, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("跨模块收藏", fontWeight = FontWeight.SemiBold)
                        Text("${favorites.size + lifeFavorites.size} 个工具 · ${musicFavorites.size} 首歌曲 · ${videoFavorites.size} 部视频 · ${pinnedBooks.size} 本书 · ${pinnedNotes.size} 条置顶备忘", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { navController.navigate(Screen.GlobalSearch.route) }) { Icon(Icons.Default.OpenInNew, "全局搜索") }
                }
            }
        }
        item { QfSectionHeader("工具收藏", "首页或工具卡片上的星标会同步到这里") }
        if (favorites.isEmpty()) item { QfEmptyState("还没有收藏工具", "在工具卡片上点星标，即可加入统一收藏。", Icons.Default.StarBorder) }
        items(favorites, key = { "tool:${it.route}" }) { tool ->
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                val accent = ToolAccentColor(tool.category)
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Surface(shape = RoundedCornerShape(14.dp), color = accent.copy(alpha = 0.13f)) {
                        Icon(tool.icon, tool.name, modifier = Modifier.padding(10.dp).size(22.dp), tint = accent)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(tool.name, fontWeight = FontWeight.SemiBold)
                        Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        val route = when (tool.route) {
                            "tool_music" -> QfRoutes.MUSIC_LIBRARY
                            "tool_reader" -> QfRoutes.READER_HUB
                            else -> tool.route
                        }
                        navController.navigate(route) { launchSingleTop = true }
                    }) { Icon(Icons.Default.OpenInNew, "打开") }
                }
            }
        }
        item { QfSectionHeader("生活工具收藏", "愿望、决策、复盘和成长模块") }
        if (lifeFavorites.isEmpty()) item { QfEmptyState("还没有生活工具收藏", "进入生活工具后收藏想持续使用的模块。", Icons.Default.AutoGraph) }
        items(lifeFavorites, key = { "life:${it.id}" }) { tool ->
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Icon(tool.icon, tool.title, modifier = Modifier.padding(10.dp).size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(tool.title, fontWeight = FontWeight.SemiBold)
                        Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { navController.navigate(tool.mvpRoute ?: "life_tool/${tool.id}") }) { Icon(Icons.Default.OpenInNew, "打开") }
                }
            }
        }
        item { QfSectionHeader("音乐收藏", "在线收藏曲目；点击进入音乐中心继续播放") }
        if (musicFavorites.isEmpty()) item { QfEmptyState("暂无收藏歌曲", "在音乐模块收藏喜欢的曲目后，会显示在这里。", Icons.Default.MusicNote) }
        items(musicFavorites, key = { "music:${it.platformTag}:${it.id}" }) { song ->
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(song.title, fontWeight = FontWeight.SemiBold)
                        Text(listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { MusicFavorites.toggle(context, song); favoriteRevision++ }) { Icon(Icons.Default.Favorite, "取消收藏") }
                    IconButton(onClick = { navController.navigate(QfRoutes.MUSIC_LIBRARY) { launchSingleTop = true } }) { Icon(Icons.Default.OpenInNew, "打开音乐") }
                }
            }
        }
        item { QfSectionHeader("视频收藏", "收藏与稍后观看内容集中管理") }
        if (videoFavorites.isEmpty()) item { QfEmptyState("暂无收藏视频", "在视频中心的海报卡片上收藏内容后，会显示在这里。", Icons.Default.Movie) }
        items(videoFavorites, key = { "video:${it.url}" }) { video ->
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Movie, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(video.title, fontWeight = FontWeight.SemiBold)
                        Text(video.description.ifBlank { video.sourceLabel.ifBlank { "视频中心" } }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { VideoCenterStore.toggleFavorite(context, video); favoriteRevision++ }) { Icon(Icons.Default.Favorite, "取消收藏") }
                    IconButton(onClick = { navController.navigate(QfRoutes.VIDEO_CENTER) { launchSingleTop = true } }) { Icon(Icons.Default.OpenInNew, "打开视频中心") }
                }
            }
        }
        item { QfSectionHeader("书架与置顶备忘", "书籍固定在书架，置顶备忘作为个人重点内容") }
        if (pinnedBooks.isEmpty() && pinnedNotes.isEmpty()) item {
            QfEmptyState("暂无置顶内容", "在书架中置顶书籍，或在备忘录中置顶重要内容。", Icons.Default.Bookmark)
        }
        items(pinnedBooks, key = { "book:${it.id}" }) { book ->
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bookmark, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(book.title, fontWeight = FontWeight.SemiBold)
                        Text("${book.author} · 阅读进度 ${book.progress}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { ReaderLibraryRepository(context).setPinned(book.id, false); favoriteRevision++ }) { Icon(Icons.Default.Favorite, "取消置顶") }
                    IconButton(onClick = { navController.navigate(QfRoutes.READER_HUB) { launchSingleTop = true } }) { Icon(Icons.Default.OpenInNew, "打开书架") }
                }
            }
        }
        items(pinnedNotes, key = { "note:${it.id}" }) { note ->
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(note.title.ifBlank { "无标题备忘" }, fontWeight = FontWeight.SemiBold)
                        Text(note.content.replace('\n', ' ').take(100), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                AppDatabase.get(context).noteDao().upsertAll(listOf(note.copy(pinned = false, modifiedAt = System.currentTimeMillis())))
                            }
                            favoriteRevision++
                        }
                    }) { Icon(Icons.Default.FavoriteBorder, "取消置顶") }
                    IconButton(onClick = { navController.navigate(Screen.Memo.route) { launchSingleTop = true } }) { Icon(Icons.Default.OpenInNew, "打开备忘录") }
                }
            }
        }
    }
}
