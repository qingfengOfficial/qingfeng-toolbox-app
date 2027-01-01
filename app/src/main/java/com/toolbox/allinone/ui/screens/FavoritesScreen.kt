package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped
import com.toolbox.allinone.ui.Screen
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfEmptyState
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.ToolAccentColor
import com.toolbox.allinone.ui.animation.AnimatedItemVisibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.material3.MochiMaterialTheme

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

    // R132：收藏页接入组件库主题桥，概览卡与全部分组列表改用组件库列表容器与列表行。
    MochiMaterialTheme(useMochiControls = true) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, if (LocalQfBottomChromeVisible.current) 104.dp else 28.dp),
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
            MochiListCard(modifier = Modifier.fillMaxWidth()) {
                MochiListRow(
                    title = "跨模块收藏",
                    subtitle = "${favorites.size + lifeFavorites.size} 个工具 · ${musicFavorites.size} 首歌曲 · ${videoFavorites.size} 部视频 · ${pinnedBooks.size} 本书 · ${pinnedNotes.size} 条置顶备忘",
                    leading = { Icon(Icons.Default.Favorite, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) },
                    chevron = true,
                    onClick = { navController.navigateTyped(QfTypedRoute.GlobalSearch) },
                )
            }
        }
        item { QfSectionHeader("工具收藏", "首页或工具卡片上的星标会同步到这里") }
        if (favorites.isEmpty()) item { QfEmptyState("还没有收藏工具", "在工具卡片上点星标，即可加入统一收藏。", Icons.Default.StarBorder) }
        itemsIndexed(favorites, key = { _, tool -> "tool:${tool.route}" }) { rowIndex, tool ->
            AnimatedItemVisibility(rowIndex) {
                val accent = ToolAccentColor(tool.category)
                FavoriteListCard(
                    title = tool.name,
                    subtitle = tool.description,
                    leading = {
                        androidx.compose.material3.Surface(shape = RoundedCornerShape(14.dp), color = accent.copy(alpha = 0.13f)) {
                            Icon(tool.icon, tool.name, modifier = Modifier.padding(10.dp).size(22.dp), tint = accent)
                        }
                    },
                    onClick = {
                        val route = when (tool.route) {
                            "tool_music" -> QfRoutes.MUSIC_LIBRARY
                            "tool_reader" -> QfRoutes.READER_HUB
                            else -> tool.route
                        }
                        navController.navigate(route) { launchSingleTop = true }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        item { QfSectionHeader("生活工具收藏", "愿望、决策、复盘和成长模块") }
        if (lifeFavorites.isEmpty()) item { QfEmptyState("还没有生活工具收藏", "进入生活工具后收藏想持续使用的模块。", Icons.Default.AutoGraph) }
        itemsIndexed(lifeFavorites, key = { _, tool -> "life:${tool.id}" }) { rowIndex, tool ->
            AnimatedItemVisibility(rowIndex) {
                FavoriteListCard(
                    title = tool.title,
                    subtitle = tool.description,
                    leading = {
                        androidx.compose.material3.Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Icon(tool.icon, tool.title, modifier = Modifier.padding(10.dp).size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    },
                    onClick = { navController.navigateTyped(tool.mvpRoute?.let { QfTypedRoute.fromLegacy(it) } ?: QfTypedRoute.LifeTool(tool.id)) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        item { QfSectionHeader("音乐收藏", "在线收藏曲目；点击进入音乐中心继续播放") }
        if (musicFavorites.isEmpty()) item { QfEmptyState("暂无收藏歌曲", "在音乐模块收藏喜欢的曲目后，会显示在这里。", Icons.Default.MusicNote) }
        itemsIndexed(musicFavorites, key = { _, song -> "music:${song.platformTag}:${song.id}" }) { rowIndex, song ->
            AnimatedItemVisibility(rowIndex) {
                FavoriteListCard(
                    title = song.title,
                    subtitle = listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · "),
                    leading = { Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) },
                    onClick = { navController.navigateTyped(QfTypedRoute.MusicLibrary) { launchSingleTop = true } },
                    trailing = {
                        Row {
                            IconButton(onClick = { MusicFavorites.toggle(context, song); favoriteRevision++ }) {
                                Icon(Icons.Default.Favorite, contentDescription = "取消收藏")
                            }
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        item { QfSectionHeader("视频收藏", "收藏与稍后观看内容集中管理") }
        if (videoFavorites.isEmpty()) item { QfEmptyState("暂无收藏视频", "在视频中心的海报卡片上收藏内容后，会显示在这里。", Icons.Default.Movie) }
        itemsIndexed(videoFavorites, key = { _, video -> "video:${video.url}" }) { rowIndex, video ->
            AnimatedItemVisibility(rowIndex) {
                FavoriteListCard(
                    title = video.title,
                    subtitle = video.description.ifBlank { video.sourceLabel.ifBlank { "视频中心" } },
                    leading = { Icon(Icons.Default.Movie, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) },
                    onClick = { navController.navigateTyped(QfTypedRoute.VideoCenter) { launchSingleTop = true } },
                    trailing = {
                        Row {
                            IconButton(onClick = { VideoCenterStore.toggleFavorite(context, video); favoriteRevision++ }) {
                                Icon(Icons.Default.Favorite, contentDescription = "取消收藏")
                            }
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        item { QfSectionHeader("书架与置顶备忘", "书籍固定在书架，置顶备忘作为个人重点内容") }
        if (pinnedBooks.isEmpty() && pinnedNotes.isEmpty()) item {
            QfEmptyState("暂无置顶内容", "在书架中置顶书籍，或在备忘录中置顶重要内容。", Icons.Default.Bookmark)
        }
        itemsIndexed(pinnedBooks, key = { _, book -> "book:${book.id}" }) { rowIndex, book ->
            AnimatedItemVisibility(rowIndex) {
                FavoriteListCard(
                    title = book.title,
                    subtitle = "${book.author} · 阅读进度 ${book.progress}%",
                    leading = { Icon(Icons.Default.Bookmark, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) },
                    onClick = { navController.navigateTyped(QfTypedRoute.ReaderHub) { launchSingleTop = true } },
                    trailing = {
                        Row {
                            IconButton(onClick = { ReaderLibraryRepository(context).setPinned(book.id, false); favoriteRevision++ }) {
                                Icon(Icons.Default.Favorite, contentDescription = "取消置顶")
                            }
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        itemsIndexed(pinnedNotes, key = { _, note -> "note:${note.id}" }) { rowIndex, note ->
            AnimatedItemVisibility(rowIndex) {
                FavoriteListCard(
                    title = note.title.ifBlank { "无标题备忘" },
                    subtitle = note.content.replace('\n', ' ').take(100),
                    leading = { Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) },
                    onClick = { navController.navigateTyped(QfTypedRoute.Memo) { launchSingleTop = true } },
                    trailing = {
                        Row {
                            IconButton(onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        AppDatabase.get(context).noteDao().upsertAll(listOf(note.copy(pinned = false, modifiedAt = System.currentTimeMillis())))
                                    }
                                    favoriteRevision++
                                }
                            }) {
                                Icon(Icons.Default.FavoriteBorder, contentDescription = "取消置顶")
                            }
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
    }
}

@Composable
private fun FavoriteListCard(
    title: String,
    subtitle: String,
    leading: (@Composable () -> Unit),
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    MochiListCard(modifier = modifier.fillMaxWidth()) {
        if (onClick != null) {
            MochiListRow(
                title = title,
                subtitle = subtitle.takeIf { it.isNotBlank() },
                leading = leading,
                trailing = trailing,
                chevron = true,
                onClick = onClick,
            )
        } else {
            MochiListRow(
                title = title,
                subtitle = subtitle.takeIf { it.isNotBlank() },
                leading = leading,
                trailing = trailing,
            )
        }
    }
}