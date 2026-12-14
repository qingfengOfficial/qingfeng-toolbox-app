package com.toolbox.allinone.media

import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfStatePanel

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.QfRoutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** 本地音乐条目 */
data class LibrarySong(
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedMs: Long = 0L,
    val relativePath: String = "",
    /** 用户手动选择的本地封面；空表示使用音频内嵌/联网补全封面。 */
    val coverUri: String = "",
)

private enum class LibraryGroupMode(val label: String) {
    SONG("歌曲"),
    ARTIST("歌手"),
    ALBUM("专辑"),
    FOLDER("文件夹"),
}

private enum class LibrarySortOption(val label: String) {
    TITLE("标题"),
    ARTIST("歌手"),
    ALBUM("专辑"),
    DURATION("时长"),
    RECENT("最近添加"),
}

private sealed interface LibraryEntry {
    val key: String

    data class Header(
        override val key: String,
        val title: String,
        val subtitle: String,
    ) : LibraryEntry

    data class SongRow(val song: LibrarySong) : LibraryEntry {
        override val key: String = "song_${song.uri}"
    }
}

/** 扫描 MediaStore 音频库 */
suspend fun scanAudioLibrary(context: Context): List<LibrarySong> = withContext(Dispatchers.IO) {
    val songs = mutableListOf<LibrarySong>()
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.SIZE,
        MediaStore.Audio.Media.DATE_ADDED,
        MediaStore.Audio.Media.RELATIVE_PATH,
    )
    val sortOrder = MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC"
    val overrides = MusicMetadataOverrides.loadAll(context)
    context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val pathCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol) ?: "未命名"
                val artist = cursor.getString(artistCol) ?: "未知歌手"
                val album = cursor.getString(albumCol) ?: "未知专辑"
                val duration = cursor.getLong(durCol)
                val size = cursor.getLong(sizeCol)
                val addedSeconds = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                val path = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                if (duration > 0L) {
                    val songUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val edit = overrides[songUri.toString()]
                    songs.add(
                        LibrarySong(
                            uri = songUri,
                            title = edit?.title?.takeIf { it.isNotBlank() } ?: title,
                            artist = edit?.artist?.takeIf { it.isNotBlank() } ?: artist,
                            album = edit?.album?.takeIf { it.isNotBlank() } ?: album,
                            durationMs = duration,
                            sizeBytes = size,
                            dateAddedMs = addedSeconds * 1000L,
                            relativePath = path,
                            coverUri = edit?.coverUri.orEmpty(),
                        )
                    )
                }
            }
        }
    songs
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val m = totalSec / 60
    val s = totalSec % 60
    return "%d:%02d".format(m, s)
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val mb = bytes / 1024.0 / 1024.0
    return String.format(Locale.getDefault(), "%.1f MB", mb)
}

private fun checkAudioPermission(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= 33 ->
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
    Build.VERSION.SDK_INT >= 23 ->
        context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    else -> true
}

private fun sortLibrarySongs(songs: List<LibrarySong>, option: LibrarySortOption): List<LibrarySong> {
    val byTitle = { song: LibrarySong -> song.title.lowercase(Locale.getDefault()) }
    return when (option) {
        LibrarySortOption.TITLE -> songs.sortedBy(byTitle)
        LibrarySortOption.ARTIST -> songs.sortedWith(
            compareBy<LibrarySong> { it.artist.lowercase(Locale.getDefault()) }
                .thenBy { it.title.lowercase(Locale.getDefault()) }
        )
        LibrarySortOption.ALBUM -> songs.sortedWith(
            compareBy<LibrarySong> { it.album.lowercase(Locale.getDefault()) }
                .thenBy { it.title.lowercase(Locale.getDefault()) }
        )
        LibrarySortOption.DURATION -> songs.sortedBy { it.durationMs }
        LibrarySortOption.RECENT -> songs.sortedWith(
            compareByDescending<LibrarySong> { it.dateAddedMs }
                .thenBy { it.title.lowercase(Locale.getDefault()) }
        )
    }
}

private fun buildLibraryEntries(songs: List<LibrarySong>, mode: LibraryGroupMode): List<LibraryEntry> {
    val entries = mutableListOf<LibraryEntry>()
    when (mode) {
        LibraryGroupMode.SONG -> songs.forEach { entries += LibraryEntry.SongRow(it) }
        LibraryGroupMode.ARTIST -> songs
            .groupBy { it.artist.ifBlank { "未知歌手" } }
            .entries
            .sortedBy { it.key.lowercase(Locale.getDefault()) }
            .forEach { (artist, list) ->
                entries += LibraryEntry.Header("artist_$artist", artist, "${list.size} 首")
                list.forEach { entries += LibraryEntry.SongRow(it) }
            }
        LibraryGroupMode.ALBUM -> songs
            .groupBy { it.album.ifBlank { "未知专辑" } }
            .entries
            .sortedBy { it.key.lowercase(Locale.getDefault()) }
            .forEach { (album, list) ->
                entries += LibraryEntry.Header(
                    "album_$album",
                    album,
                    "${list.firstOrNull()?.artist.orEmpty()} · ${list.size} 首",
                )
                list.forEach { entries += LibraryEntry.SongRow(it) }
            }
        LibraryGroupMode.FOLDER -> songs
            .groupBy { it.relativePath.substringBeforeLast('/', "").ifBlank { "根目录" } }
            .entries
            .sortedBy { it.key.lowercase(Locale.getDefault()) }
            .forEach { (folder, list) ->
                entries += LibraryEntry.Header("folder_$folder", folder, "${list.size} 首")
                list.forEach { entries += LibraryEntry.SongRow(it) }
            }
    }
    return entries
}

/** 音乐库页面：浏览本地音乐并播放 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicLibraryScreen(
    navController: NavController,
    showNavBar: Boolean = true,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    var songs by remember { mutableStateOf<List<LibrarySong>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var showApiSettings by remember { mutableStateOf(false) }
    var apiBase by remember { mutableStateOf(MusicApiClient.baseUrl) }
    // 打开设置前加载已保存的音乐源模式（默认网易云直连）
    var sourceMode by remember { mutableStateOf(MusicApiClient.sourceMode) }
    var hasAudioPermission by remember { mutableStateOf(checkAudioPermission(context)) }
    var permissionRequested by remember { mutableStateOf(false) }
    var showAddToPlaylistUri by remember { mutableStateOf<String?>(null) }
    var groupModeName by rememberSaveable { mutableStateOf(LibraryGroupMode.SONG.name) }
    var sortModeName by rememberSaveable { mutableStateOf(LibrarySortOption.TITLE.name) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    val groupMode = runCatching { LibraryGroupMode.valueOf(groupModeName) }.getOrDefault(LibraryGroupMode.SONG)
    val sortMode = runCatching { LibrarySortOption.valueOf(sortModeName) }.getOrDefault(LibrarySortOption.TITLE)

    fun reload() {
        loading = true
        scanError = null
        scope.launch {
            runCatching { scanAudioLibrary(context) }
                .onSuccess { songs = it }
                .onFailure {
                    songs = emptyList()
                    scanError = it.message?.takeIf(String::isNotBlank) ?: "MediaStore 查询失败"
                }
            loading = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        permissionRequested = true
        if (granted) reload()
    }

    /** 把整个列表（或筛选结果）作为播放队列，从指定位置开始 */
    fun playQueue(list: List<LibrarySong>, startIndex: Int = 0) {
        if (list.isEmpty()) return
        val queue = list.map {
            QueueSong(
                uri = it.uri.toString(),
                title = it.title,
                artist = it.artist,
                durationMs = it.durationMs,
                album = it.album,
            )
        }
        container.media.setQueue(queue, startIndex)
        container.media.play()
        navController.navigate(MediaPlayerRoute.create(list[startIndex].uri)) { launchSingleTop = true }
        // 【用户反馈】本地音乐联网补元数据：只对当前播放曲目异步搜"标题+歌手"，
        // 强匹配成功才写入封面/音源标签 + 建立 uri→在线id 映射（打通播放页在线歌词/封面链路）。
        val current = list[startIndex]
        scope.launch {
            runCatching {
                val results = MusicApiClient.searchAny("${current.title} ${current.artist}", limit = 5)
                val hit = results.firstOrNull { r ->
                    r.title.equals(current.title, ignoreCase = true) &&
                        (current.artist == "未知歌手" || current.artist.isBlank() || r.artist.contains(current.artist, ignoreCase = true))
                }
                if (hit != null) {
                    // 建立本地 uri → 在线 songId 映射，歌词链路（extractOnlineSongId）即可命中
                    MusicApiClient.rememberUrlSongId(context, current.uri.toString(), hit.id)
                    val customCover = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        MusicMetadataOverrides.load(context, current.uri)?.coverUri
                    }
                    if (customCover.isNullOrBlank()) {
                        container.media.updateCurrentMeta(coverUrl = hit.coverUrl)
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (hasAudioPermission) reload() else loading = false
    }

    // 只在歌曲/关键词/排序/分组变化时重算；菜单展开等重组不再重复分组上千首歌。
    val filtered = remember(songs, query) {
        if (query.isBlank()) songs else songs.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.album.contains(query, ignoreCase = true) ||
                it.relativePath.contains(query, ignoreCase = true)
        }
    }
    // 排序/分组可能涉及上千首歌曲，放到 Default 线程，避免在组合阶段卡住主线程。
    var sorted by remember { mutableStateOf<List<LibrarySong>>(emptyList()) }
    var entries by remember { mutableStateOf<List<LibraryEntry>>(emptyList()) }
    var organizing by remember { mutableStateOf(false) }
    LaunchedEffect(filtered, sortMode, groupMode) {
        organizing = true
        val result = withContext(Dispatchers.Default) {
            val nextSorted = sortLibrarySongs(filtered, sortMode)
            nextSorted to buildLibraryEntries(nextSorted, groupMode)
        }
        sorted = result.first
        entries = result.second
        organizing = false
    }
    // 分组视图下“下一首”应限制在当前可见分组内，而不是跳回全部歌曲。
    val visibleSongs = remember(entries) { entries.filterIsInstance<LibraryEntry.SongRow>().map { it.song } }
    val libraryArtistCount = remember(sorted) { sorted.map { it.artist.ifBlank { "未知歌手" } }.distinct().size }
    val libraryAlbumCount = remember(sorted) { sorted.map { it.album.ifBlank { "未知专辑" } }.distinct().size }
    val libraryTotalDuration = remember(sorted) { sorted.sumOf { it.durationMs } }

    fun playSong(song: LibrarySong) {
        // 当前分组/排序后的可见列表作为队列，保证播放器下一首与用户眼前顺序一致。
        val queue = visibleSongs.ifEmpty { sorted }
        val startIndex = queue.indexOfFirst { it.uri == song.uri }.takeIf { it >= 0 } ?: 0
        playQueue(queue, startIndex)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (showNavBar) {
                TopAppBar(
                    title = { Text("音乐", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.Default.ArrowBack, "返回")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            MusicApiClient.loadBase(context)
                            MusicApiClient.loadMode(context)
                            apiBase = MusicApiClient.baseUrl
                            sourceMode = MusicApiClient.sourceMode
                            showApiSettings = true
                        }) {
                            Icon(Icons.Default.Settings, "音源设置")
                        }
                        IconButton(onClick = { reload() }) { Icon(Icons.Default.Refresh, "刷新") }
                    }
                )
            }
        },
        bottomBar = {
            if (showNavBar) {
                MusicNavBar(
                    selected = MusicNavTab.LOCAL,
                    onSelect = { tab ->
                        when (tab) {
                            MusicNavTab.DISCOVER, MusicNavTab.PLAYLIST, MusicNavTab.CLOUD, MusicNavTab.MINE -> Unit
                            MusicNavTab.LOCAL -> Unit
                        }
                    }
                )
            }
        }
    ) { padding ->
        // 作为音乐 tab 嵌入时（showNavBar=false）顶部悬浮顶栏占 0~94dp（状态栏~28+8+顶栏58），
        // Scaffold 只给了状态栏避让，固定搜索框仍会被顶栏遮住 → 额外加 66dp
        Column(Modifier.fillMaxSize().padding(padding).padding(top = if (showNavBar) 0.dp else 66.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索歌名 / 歌手 / 专辑 / 文件夹") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp)
            )

            when {
                loading -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Headphones, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(12.dp))
                            Text("正在扫描本地音乐…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                !hasAudioPermission -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.MusicNote, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("需要音频权限才能扫描本地音乐", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = {
                                if (Build.VERSION.SDK_INT >= 33) {
                                    permissionLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
                                } else {
                                    permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                                }
                            }) { Text("授权访问本地音乐") }
                            if (permissionRequested) {
                                TextButton(onClick = {
                                    hasAudioPermission = checkAudioPermission(context)
                                    if (hasAudioPermission) reload()
                                }) { Text("我已授权，重新扫描") }
                            }
                        }
                    }
                }
                scanError != null -> {
                    Box(Modifier.fillMaxWidth().weight(1f).padding(16.dp), contentAlignment = Alignment.Center) {
                        QfStatePanel(
                            title = "本地音乐扫描失败",
                            message = scanError ?: "无法读取 MediaStore",
                            icon = Icons.Default.MusicNote,
                            error = true,
                            actionLabel = "重新扫描",
                            onAction = { reload() },
                        )
                    }
                }
                filtered.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.MusicNote, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                if (songs.isEmpty()) "未发现本地音乐\n请将歌曲文件放入手机存储后刷新" else "没有匹配的音乐",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (songs.isEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                TextButton(onClick = { reload() }) { Text("重新扫描") }
                            }
                        }
                    }
                }
                else -> {
                    if (MusicThemeState.isVoyage()) {
                        MusicVoyageLibraryStats(
                            songCount = sorted.size,
                            artistCount = libraryArtistCount,
                            albumCount = libraryAlbumCount,
                            totalDurationMs = libraryTotalDuration,
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LibraryGroupMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = groupMode == mode,
                                    onClick = { groupModeName = mode.name },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.height(32.dp),
                                )
                            }
                        }
                        Box {
                            TextButton(onClick = { sortMenuOpen = true }) {
                                Text("排序 · ${sortMode.label}", style = MaterialTheme.typography.labelMedium)
                                Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(16.dp))
                            }
                            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                                LibrarySortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            sortModeName = option.name
                                            sortMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "共 ${sorted.size} 首 · ${groupMode.label}视图" + if (query.isBlank()) "" else " · 筛选结果" + if (organizing) " · 正在整理" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            navController.navigate(QfRoutes.LOCAL_PLAYLISTS) { launchSingleTop = true }
                        }) {
                            Icon(Icons.Default.QueueMusic, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("我的歌单", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Button(
                        onClick = { playQueue(sorted, 0) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("播放全部（${sorted.size} 首）", fontWeight = FontWeight.Medium)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        // 顶部不再留 116dp：标题/筛选/播放按钮已在列表外，避免第一首前出现一大片空白。
                        contentPadding = PaddingValues(top = 6.dp, bottom = 200.dp),
                    ) {
                        items(entries, key = { it.key }, contentType = { entry ->
                            if (entry is LibraryEntry.Header) "library-header" else "local-song-row"
                        }) { entry ->
                            when (entry) {
                                is LibraryEntry.Header -> Row(
                                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            entry.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            entry.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                is LibraryEntry.SongRow -> {
                                    val song = entry.song
                                    val voyage = MusicThemeState.isVoyage()
                                    val dark = LocalThemeDark.current
                                    Surface(
                                        onClick = { playSong(song) },
                                        shape = RoundedCornerShape(if (voyage) 16.dp else 14.dp),
                                        color = musicCardColor(dark),
                                        border = if (voyage) androidx.compose.foundation.BorderStroke(1.dp, MusicVoyage.line(dark)) else null,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
                                    ) {
                                        ListItem(
                                            leadingContent = {
                                                SongCoverImage(
                                                    uri = song.uri,
                                                    coverUrl = song.coverUri.takeIf { it.isNotBlank() },
                                                    size = if (voyage) 46.dp else 42.dp,
                                                    title = song.title,
                                                    artist = song.artist,
                                                )
                                            },
                                            headlineContent = {
                                                Text(
                                                    song.title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = FontWeight.Medium,
                                                    fontFamily = if (voyage) MusicVoyage.DisplayFamily else androidx.compose.ui.text.font.FontFamily.Default,
                                                    color = if (voyage) MusicVoyage.ink(dark) else Color.Unspecified,
                                                )
                                            },
                                            supportingContent = {
                                                Text(
                                                    "${song.artist} · ${song.album}",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            trailingContent = {
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(formatDuration(song.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(formatSize(song.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    IconButton(
                                                        onClick = { showAddToPlaylistUri = song.uri.toString() },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(Icons.Default.QueueMusic, "加入歌单", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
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

    if (showApiSettings) {
        MusicApiSettingsSheet(
            currentBase = apiBase,
            onDismiss = { showApiSettings = false },
            onSaved = { saved ->
                apiBase = saved
                sourceMode = MusicApiClient.sourceMode
            }
        )
    }
    showAddToPlaylistUri?.let { uri ->
        AddToPlaylistSheet(
            songUri = uri,
            onDismiss = { showAddToPlaylistUri = null }
        )
    }
}
