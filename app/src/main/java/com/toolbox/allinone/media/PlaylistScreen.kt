package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 解析单个音频 uri → (标题, 歌手, 时长ms)，本地库/歌单通用 */
suspend fun resolveSongMeta(context: Context, uriString: String): Triple<String, String, Long> =
    withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val projection = arrayOf(
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    Triple(
                        c.getString(0) ?: "未知歌曲",
                        c.getString(1) ?: "",
                        c.getLong(2),
                    )
                } else Triple(uri.lastPathSegment ?: uriString, "", 0L)
            } ?: Triple(uriString, "", 0L)
        }.getOrDefault(Triple(uriString, "", 0L))
    }

// ===== 歌单列表页 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistListScreen(navController: NavController, showTopBar: Boolean = true) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { LocalPlaylistRepository(context) }
    var playlists by remember { mutableStateOf(repo.all()) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    // 当前弹窗的目标歌单 id：非 null = 重命名该歌单，null = 新建歌单。
    // 重命名必须固定目标 id，不能再按「新名字是否已存在」去猜对象。
    var editingPlaylistId by remember { mutableStateOf<String?>(null) }

    fun refresh() { playlists = repo.all() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (showTopBar) {
                TopAppBar(
                    title = { Text("本地歌单", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                )
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (playlists.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.QueueMusic, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Text("还没有歌单", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("把喜欢的本地音乐收集到歌单里", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { editingPlaylistId = null; newName = ""; showCreate = true }) { Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("新建歌单") }
                    }
                }
            } else {
                LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 116.dp, bottom = 200.dp)) {
                    itemsIndexed(playlists, key = { index, pl -> "${index}_${pl.id}" }) { index, pl ->
                        ListItem(
                            modifier = Modifier.fillMaxWidth().clickable {
                                navController.navigate("playlist_detail/${pl.id}") { launchSingleTop = true }
                            },
                            leadingContent = {
                                Icon(Icons.Default.QueueMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                            },
                            headlineContent = { Text(pl.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium) },
                            supportingContent = { Text("${pl.songUris.size} 首") },
                            trailingContent = {
                                IconButton(onClick = {
                                    editingPlaylistId = pl.id
                                    newName = pl.name
                                    showCreate = true
                                }) { Icon(Icons.Default.Edit, "重命名", Modifier.size(20.dp)) }
                            }
                        )
                    }
                }
            }
            // 底部新建按钮（列表模式也有入口）
            if (playlists.isNotEmpty()) {
                OutlinedButton(
                    onClick = { editingPlaylistId = null; newName = ""; showCreate = true },
                    // 作为音乐 tab 嵌入时（showTopBar=false）：底部悬浮胶囊(~98dp)+MiniPlayer(~190dp)会遮住
                    // 这个固定按钮 → 追加 bottom=170dp 避让；独立路由模式（有自己 Scaffold）不加
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .then(if (showTopBar) Modifier else Modifier.padding(bottom = 170.dp))
                ) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("新建歌单")
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false; editingPlaylistId = null },
            title = { Text(if (editingPlaylistId != null) "重命名歌单" else "新建歌单") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("歌单名称") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    // 重命名：固定作用于发起编辑的那个歌单（editingPlaylistId）；
                    // 新建：仅当名字非空且不与现有歌单重名时才 create，不再凭空多出歌单。
                    val targetId = editingPlaylistId
                    when {
                        targetId != null && newName.isNotBlank() -> {
                            repo.rename(targetId, newName)
                            newName = ""
                            editingPlaylistId = null
                            showCreate = false
                            refresh()
                        }
                        targetId == null && newName.isNotBlank() && playlists.none { it.name == newName } -> {
                            repo.create(newName)
                            newName = ""
                            showCreate = false
                            refresh()
                        }
                    }
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false; newName = ""; editingPlaylistId = null }) { Text("取消") } }
        )
    }
}

// ===== 歌单详情页 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(navController: NavController, playlistId: String) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val scope = rememberCoroutineScope()
    val repo = remember { LocalPlaylistRepository(context) }
    var playlist by remember { mutableStateOf(repo.get(playlistId)) }
    var metas by remember { mutableStateOf<Map<String, Triple<String, String, Long>>>(emptyMap()) }
    var showRename by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(playlistId) {
        playlist = repo.get(playlistId)
        val uris = playlist?.songUris.orEmpty()
        val result = mutableMapOf<String, Triple<String, String, Long>>()
        uris.forEach { u -> result[u] = resolveSongMeta(context, u) }
        metas = result
    }

    fun refresh() {
        playlist = repo.get(playlistId)
        scope.launch {
            val uris = playlist?.songUris.orEmpty()
            val result = mutableMapOf<String, Triple<String, String, Long>>()
            uris.forEach { u -> result[u] = resolveSongMeta(context, u) }
            metas = result
        }
    }

    fun playAll(startIndex: Int = 0) {
        val pl = playlist ?: return
        val songs = pl.songUris
        if (songs.isEmpty()) return
        val queue = songs.map { uri ->
            val m = metas[uri]
            QueueSong(uri = uri, title = m?.first ?: "未知", artist = m?.second ?: "", durationMs = m?.third ?: 0L)
        }
        container.media.setQueue(queue, startIndex)
        container.media.play()
        navController.navigate(MediaPlayerRoute.create(android.net.Uri.parse(songs[startIndex]))) { launchSingleTop = true }
    }

    val pl = playlist
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(pl?.name ?: "歌单", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { renameInput = pl?.name.orEmpty(); showRename = true }) { Icon(Icons.Default.Edit, "重命名", Modifier.size(20.dp)) }
                    IconButton(onClick = { showDeleteConfirm = true }) { Icon(Icons.Default.Delete, "删除歌单", Modifier.size(20.dp)) }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val songUris = pl?.songUris.orEmpty()
            if (songUris.isNotEmpty()) {
                Button(
                    onClick = { playAll(0) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("播放全部（${songUris.size} 首）")
                }
            }
            if (songUris.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.MusicNote, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Text("歌单还是空的", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("回音乐库点歌单图标即可把歌曲加入", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(songUris, key = { i, uri -> "uri_${i}_$uri" }) { index, uri ->
                        val m = metas[uri]
                        ListItem(
                            modifier = Modifier.fillMaxWidth().clickable { playAll(index) },
                            leadingContent = {
                                Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                            },
                            headlineContent = { Text(m?.first ?: uri, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium) },
                            supportingContent = { Text(m?.second?.ifBlank { "本地音乐" } ?: "本地音乐", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        formatPlaylistDuration(m?.third ?: 0L),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    IconButton(onClick = {
                                        repo.removeSong(playlistId, uri)
                                        refresh()
                                    }) { Icon(Icons.Default.Delete, "移出歌单", Modifier.size(20.dp)) }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("重命名歌单") },
            text = { OutlinedTextField(value = renameInput, onValueChange = { renameInput = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (renameInput.isNotBlank()) {
                        repo.rename(playlistId, renameInput)
                        refresh()
                    }
                    showRename = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("取消") } }
        )
    }
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除歌单") },
            text = { Text("确定删除「${pl?.name.orEmpty()}」吗？歌单内的歌曲文件不会被删除。") },
            confirmButton = {
                TextButton(onClick = {
                    repo.delete(playlistId)
                    showDeleteConfirm = false
                    navController.popBackStack()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") } }
        )
    }
}

// ===== 加入歌单弹层（音乐库歌曲行调用） =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    songUri: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val repo = remember { LocalPlaylistRepository(context) }
    var playlists by remember { mutableStateOf(repo.all()) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .padding(horizontal = 20.dp)
                // ModalBottomSheet 默认不处理底部导航栏 inset，这里补上再留 24dp 呼吸位
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text("加入歌单", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            feedback?.let {
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
            }
            Spacer(Modifier.height(6.dp))
            if (playlists.isEmpty()) {
                Text("还没有歌单，先新建一个吧", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 90.dp)) {
                    itemsIndexed(playlists, key = { index, pl -> "${index}_${pl.id}" }) { index, pl ->
                        ListItem(
                            modifier = Modifier.fillMaxWidth().clickable {
                                val added = repo.addSong(pl.id, songUri)
                                feedback = if (added) "已加入「${pl.name}」" else "已在「${pl.name}」中"
                                playlists = repo.all()
                            },
                            leadingContent = { Icon(Icons.Default.QueueMusic, null, modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary) },
                            headlineContent = { Text(pl.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text("${pl.songUris.size} 首") },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("新建歌单")
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("新建歌单") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, placeholder = { Text("歌单名称") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (newName.isNotBlank()) {
                        // 直接用 create 的返回值，不再靠 repo.all().last() 猜新建歌单
                        val created = repo.create(newName)
                        repo.addSong(created.id, songUri)
                        playlists = repo.all()
                        feedback = "已新建并加入"
                        newName = ""
                        showCreate = false
                    }
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("取消") } }
        )
    }
}

private fun formatPlaylistDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "--:--"
    val totalSeconds = durationMs / 1_000L
    return "%d:%02d".format(java.util.Locale.ROOT, totalSeconds / 60L, totalSeconds % 60L)
}
