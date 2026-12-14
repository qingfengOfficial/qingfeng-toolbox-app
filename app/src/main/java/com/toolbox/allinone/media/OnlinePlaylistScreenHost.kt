package com.toolbox.allinone.media
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Checkbox
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 时长格式化（mm:ss）。 */
private fun formatMs(value: Long): String {
    val total = (value / 1000L).coerceAtLeast(0L)
    val seconds = total % 60
    val minutes = (total / 60) % 60
    val hours = total / 3600
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
}

/**
 * 在线歌单详情：拉取网易云歌单歌曲列表，支持整单播放/单曲播放。
 * （由推荐歌单入口 online_playlist/{id} 跳转）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlinePlaylistScreenHost(
    navController: NavController,
    playlistId: Long,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val playbackController = remember { MusicPlaybackController(context, container.media) }
    val scope = rememberCoroutineScope()
    var songs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var detail by remember { mutableStateOf<MusicPlaylistDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var loadGeneration by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    // 单曲、勾选歌曲与整单下载共用同一音质/目录弹窗，避免三套下载逻辑产生差异。
    var downloadDialogSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var downloadQuality by rememberSaveable { mutableStateOf("320k") }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedSongKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batchDownloading by remember { mutableStateOf(false) }
    val downloadPrefs = context.getSharedPreferences("music_download", Context.MODE_PRIVATE)
    // 【下载目录·文件管理应用选择】OpenDocumentTree 选目录（SAF 持久授权，无需 MANAGE_EXTERNAL_STORAGE）
    val savedDirUri = remember { downloadPrefs.getString("dir_uri", null) }
    var downloadDirUri by remember { mutableStateOf(savedDirUri?.let { runCatching { Uri.parse(it) }.getOrNull() }) }
    var downloadDirName by remember { mutableStateOf(downloadPrefs.getString("dir_name", null) ?: "未选择文件夹") }
    val chooseDownloadDir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }.isSuccess
        if (!persisted) {
            feedback = "未能保存文件夹授权，请重新选择可写文件夹。"
            return@rememberLauncherForActivityResult
        }
        downloadDirUri = uri
        val name = runCatching {
            androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri)?.name
        }.getOrNull()?.takeIf { it.isNotBlank() }
        downloadDirName = name ?: uri.lastPathSegment?.substringAfterLast(':') ?: "已选择文件夹"
        downloadPrefs.edit().putString("dir_uri", uri.toString()).putString("dir_name", downloadDirName).apply()
    }

    fun reloadPlaylist() {
        val generation = ++loadGeneration
        loading = songs.isEmpty()
        refreshing = true
        error = null
        scope.launch {
            try {
                val page = MusicApiClient.playlistDetailPageAny(playlistId, 200)
                if (generation == loadGeneration) {
                    detail = page
                    songs = page?.songs.orEmpty()
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                if (generation == loadGeneration) error = failure.message ?: "歌单加载失败"
            } finally {
                if (generation == loadGeneration) {
                    loading = false
                    refreshing = false
                }
            }
        }
    }

    LaunchedEffect(playlistId) {
        loadGeneration++ // 使切换歌单前尚未完成的请求失效，避免旧歌单覆盖新内容。
        loading = true
        refreshing = false
        error = null
        songs = emptyList()
        detail = null
        selectionMode = false
        selectedSongKeys = emptySet()
        reloadPlaylist()
    }

    fun playSong(song: OnlineSong, list: List<OnlineSong>) {
        scope.launch {
            // 【点歌加载提示】取链最长 12s，期间给用户可见反馈（不再"点了没反应"）
            feedback = "正在获取《${song.title}》播放地址…"
            val result = playbackController.startSong(
                song = song,
                list = list,
                preferredSource = MusicPlaybackPreferences.sourceName(context),
            )
            if (result == null) {
                feedback = "无法获取《${song.title}》的可播放音源"
                delay(3000)
                feedback = null
                return@launch
            }
            feedback = null
            navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
        }
    }
    fun playAll(list: List<OnlineSong>, startIndex: Int = 0) {
        if (list.isEmpty()) return
        scope.launch {
            val target = list[startIndex.coerceIn(0, list.lastIndex)]
            // 【点歌加载提示】同上
            feedback = "正在获取《${target.title}》播放地址…"
            val result = playbackController.startSong(
                song = target,
                list = list,
                preferredSource = MusicPlaybackPreferences.sourceName(context),
            )
            if (result == null) {
                feedback = "当前歌单没有可播放音源"
                delay(3000)
                feedback = null
                return@launch
            }
            feedback = null
            navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
        }
    }

    fun songSelectionKey(song: OnlineSong): String = "${song.id}|${song.title}|${song.artist}"

    fun downloadSong(song: OnlineSong) {
        MusicLog.d("download", "歌单详情打开下载弹窗 song=${song.id} ${song.title}")
        downloadDialogSongs = listOf(song)
    }

    fun openDownloadDialog(list: List<OnlineSong>) {
        val targets = list.distinctBy { songSelectionKey(it) }
        if (targets.isEmpty()) {
            feedback = "没有可下载的歌曲"
            return
        }
        downloadDialogSongs = targets
    }

    fun doDownload(song: OnlineSong, quality: String, dirUri: Uri) {
        scope.launch {
            feedback = "正在获取《${song.title}》下载地址…"
            val result = MusicPlaylistDownload.download(context, song, quality, dirUri)
            feedback = when (result.status) {
                MusicPlaylistDownload.Status.COMPLETED -> "《${song.title}》下载完成。${result.detail}"
                MusicPlaylistDownload.Status.ALREADY_RUNNING -> "《${song.title}》已在下载中，不重复提交。"
                MusicPlaylistDownload.Status.FAILED -> "《${song.title}》下载失败：${result.detail}"
            }
            delay(3500)
            feedback = null
        }
    }

    fun doDownloadBatch(list: List<OnlineSong>, quality: String, dirUri: Uri) {
        val targets = list.distinctBy { songSelectionKey(it) }
        if (targets.isEmpty()) {
            feedback = "没有可下载的歌曲"
            return
        }
        if (batchDownloading) {
            feedback = "当前批量下载尚未完成，请勿重复提交。"
            return
        }
        scope.launch {
            batchDownloading = true
            var completed = 0
            var failed = 0
            var skipped = 0
            val failedTitles = mutableListOf<String>()
            try {
                targets.forEachIndexed { index, song ->
                    feedback = "批量下载 ${index + 1}/${targets.size} · ${song.title}"
                    when (MusicPlaylistDownload.download(context, song, quality, dirUri).status) {
                        MusicPlaylistDownload.Status.COMPLETED -> completed++
                        MusicPlaylistDownload.Status.ALREADY_RUNNING -> skipped++
                        MusicPlaylistDownload.Status.FAILED -> {
                            failed++
                            if (failedTitles.size < 3) failedTitles += song.title
                        }
                    }
                }
                val detail = if (failedTitles.isEmpty()) "" else " 失败示例：${failedTitles.joinToString("、")}。"
                feedback = "批量下载完成：成功 $completed 首，失败 $failed 首，跳过 $skipped 首。$detail 可在「下载管理」查看任务。"
                delay(6000)
                feedback = null
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                feedback = "批量下载已中断，已完成任务可在「下载管理」查看。"
                throw cancelled
            } finally {
                batchDownloading = false
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        detail?.playlist?.name?.ifBlank { "歌单详情" } ?: "歌单详情",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    if (songs.isNotEmpty()) {
                        IconButton(enabled = !batchDownloading, onClick = { playAll(songs, 0) }) {
                            Icon(Icons.Default.PlayArrow, "播放全部", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(enabled = !batchDownloading, onClick = { openDownloadDialog(songs) }) {
                            Icon(Icons.Default.Download, "一键下载整单", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // 反馈提示
            feedback?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }
            // ── 单曲、勾选歌曲、整单共用下载设置 ──
            if (downloadDialogSongs.isNotEmpty()) {
                val targets = downloadDialogSongs
                val isBatch = targets.size > 1
                val target = targets.first()
                AlertDialog(
                    onDismissRequest = { downloadDialogSongs = emptyList() },
                    title = { Text(if (isBatch) "批量下载 ${targets.size} 首歌曲" else "下载《${target.title}》") },
                    text = {
                        Column {
                            if (isBatch) Text("将按顺序下载，避免多个大文件同时占用网络。失败歌曲会继续处理后续任务。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("选择音质：", style = MaterialTheme.typography.labelLarge)
                            listOf("128k", "320k", "flac").forEach { q ->
                                Row(
                                    Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                        .clickable { downloadQuality = q }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        if (downloadQuality == q) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                        null,
                                        tint = if (downloadQuality == q) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(q, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("下载到文件夹：", style = MaterialTheme.typography.labelLarge)
                            Row(
                                Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                    .clickable { chooseDownloadDir.launch(null) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.FolderOpen, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    downloadDirName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (downloadDirUri != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(Icons.Default.KeyboardArrowRight, "选择文件夹", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = downloadDirUri != null,
                            onClick = {
                                val selectedTargets = downloadDialogSongs.toList()
                                val directory = downloadDirUri
                                downloadDialogSongs = emptyList()
                                if (directory != null) {
                                    if (selectedTargets.size == 1) doDownload(selectedTargets.first(), downloadQuality, directory)
                                    else doDownloadBatch(selectedTargets, downloadQuality, directory)
                                }
                            },
                        ) { Text(if (isBatch) "开始批量下载" else "下载") }
                    },
                    dismissButton = { TextButton(onClick = { downloadDialogSongs = emptyList() }) { Text("取消") } },
                )
            }
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { reloadPlaylist() },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                when {
                    loading && songs.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("正在加载歌单…", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                    }
                    error != null && songs.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(error ?: "加载失败", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp))
                    }
                    songs.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("歌单暂无歌曲，下拉可重新加载。", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                    }
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 90.dp),
                    ) {
                        item {
                            detail?.let { page ->
                                PlaylistDetailHero(
                                    detail = page,
                                    onPlayAll = { playAll(songs, 0) },
                                    onShuffle = { playAll(songs.shuffled(), 0) },
                                    onDownload = { openDownloadDialog(songs) },
                                )
                            }
                        }
                        item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (selectionMode) "已选 ${selectedSongKeys.size} / ${songs.size} 首" else "共 ${songs.size} 首",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            if (selectionMode) {
                                TextButton(onClick = {
                                    selectedSongKeys = if (songs.all { selectedSongKeys.contains(songSelectionKey(it)) }) emptySet()
                                    else songs.map(::songSelectionKey).toSet()
                                }) { Text(if (songs.isNotEmpty() && songs.all { selectedSongKeys.contains(songSelectionKey(it)) }) "取消全选" else "全选") }
                                Button(
                                    enabled = selectedSongKeys.isNotEmpty() && !batchDownloading,
                                    onClick = { openDownloadDialog(songs.filter { selectedSongKeys.contains(songSelectionKey(it)) }) },
                                ) {
                                    Icon(Icons.Default.Download, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("下载所选")
                                }
                            } else {
                                TextButton(onClick = { selectionMode = true; selectedSongKeys = emptySet() }) { Text("勾选下载") }
                                OutlinedButton(enabled = !batchDownloading, onClick = { openDownloadDialog(songs) }) { Text("一键下载") }
                            }
                        }
                        }
                        itemsIndexed(songs, key = { index, song -> "${index}_${song.id}" }) { index, song ->
                                val selectionKey = songSelectionKey(song)
                                Row(
                                    Modifier.fillMaxWidth().clickable {
                                        if (selectionMode) {
                                            selectedSongKeys = selectedSongKeys.toMutableSet().apply {
                                                if (!add(selectionKey)) remove(selectionKey)
                                            }.toSet()
                                        } else playSong(song, songs)
                                    }.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (selectionMode) {
                                        Checkbox(
                                            checked = selectedSongKeys.contains(selectionKey),
                                            onCheckedChange = { checked ->
                                                selectedSongKeys = selectedSongKeys.toMutableSet().apply {
                                                    if (checked) add(selectionKey) else remove(selectionKey)
                                                }.toSet()
                                            },
                                        )
                                    }
                                    SongCoverImage(coverUrl = song.coverUrl, size = 42.dp)
                                    Spacer(Modifier.width(11.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                        Text(
                                            buildString {
                                                append(song.artist)
                                                if (song.album.isNotBlank()) append(" · ").append(song.album)
                                                append(" · ").append(formatMs(song.durationMs))
                                                if (song.qualityTag.isNotBlank()) append(" · ").append(song.qualityTag)
                                                if (song.platformTag.isNotBlank()) append(" · ").append(song.platformTag)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(enabled = !batchDownloading, onClick = { downloadSong(song) }) {
                                        Icon(Icons.Default.Download, "下载", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    }
                                    Icon(Icons.Default.PlayArrow, "播放", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                }
            }
        }
    }
}