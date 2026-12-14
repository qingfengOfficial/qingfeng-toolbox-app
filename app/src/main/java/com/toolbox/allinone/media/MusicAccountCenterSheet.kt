package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.toolbox.allinone.core.AppContainer
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val MUSIC_DESKTOP_USER_AGENT_FALLBACK =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

/** Keep the embedded browser's actual Chromium version while replacing the Android/mobile identity. */
private fun desktopUserAgentFrom(defaultUserAgent: String): String {
    if (defaultUserAgent.isBlank()) return MUSIC_DESKTOP_USER_AGENT_FALLBACK
    val desktop = defaultUserAgent
        .replace(Regex("\\([^)]*Android[^)]*\\)"), "(Windows NT 10.0; Win64; x64)")
        .replace(Regex("\\s+Mobile\\b", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+wv\\b", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\bVersion/4\\.0\\s+"), "")
    return desktop.takeIf { it.contains("Windows NT", ignoreCase = true) && it.contains("Chrome/", ignoreCase = true) }
        ?: MUSIC_DESKTOP_USER_AGENT_FALLBACK
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicAccountCenterSheet(
    navController: NavController,
    container: AppContainer,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember { MusicPlaybackController(context, container.media) }
    var refreshTick by remember { mutableIntStateOf(0) }
    // Ignore outdated list requests when the user switches platforms/playlists quickly.
    var accountLoadGeneration by remember { mutableIntStateOf(0) }
    var loginTarget by remember { mutableStateOf<MusicAccountPlatform?>(null) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var bridgeText by remember { mutableStateOf(MusicAccountRepository.accountBridgeUrl(context)) }
    var bridgeSaved by remember { mutableStateOf(false) }
    var activePlatform by remember { mutableStateOf<MusicAccountPlatform?>(null) }
    var playlists by remember { mutableStateOf<List<MusicAccountPlaylist>>(emptyList()) }
    var tracks by remember { mutableStateOf<List<MusicAccountTrack>>(emptyList()) }
    var trackFilter by remember { mutableStateOf("") }
    var selectedPlaylist by remember { mutableStateOf<MusicAccountPlaylist?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showBridgeInfo by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedTrackKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var downloadDialogTracks by remember { mutableStateOf<List<MusicAccountTrack>>(emptyList()) }
    var downloadQuality by remember { mutableStateOf("320k") }
    var batchDownloading by remember { mutableStateOf(false) }
    val downloadPrefs = remember { context.getSharedPreferences("music_download", Context.MODE_PRIVATE) }
    val savedDirUri = remember { downloadPrefs.getString("dir_uri", null) }
    var downloadDirUri by remember { mutableStateOf(savedDirUri?.let { runCatching { Uri.parse(it) }.getOrNull() }) }
    var downloadDirName by remember { mutableStateOf(downloadPrefs.getString("dir_name", null) ?: "未选择文件夹") }
    val chooseDownloadDir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val permissionSaved = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.isSuccess
            if (permissionSaved) {
                downloadDirUri = uri
                downloadDirName = runCatching { androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri)?.name }
                    .getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast(':') ?: "已选择文件夹"
                downloadPrefs.edit().putString("dir_uri", uri.toString()).putString("dir_name", downloadDirName).apply()
            } else {
                statusMessage = "未能保存文件夹授权，请重新选择一个可写文件夹。"
            }
        }
    }

    fun clearListState() {
        accountLoadGeneration++
        loading = false
        playlists = emptyList()
        tracks = emptyList()
        trackFilter = ""
        selectionMode = false
        selectedTrackKeys = emptySet()
        downloadDialogTracks = emptyList()
        selectedPlaylist = null
        activePlatform = null
        error = null
        statusMessage = null
    }

    fun loadPlaylists(platform: MusicAccountPlatform) {
        val requestGeneration = ++accountLoadGeneration
        activePlatform = platform
        selectedPlaylist = null
        tracks = emptyList()
        playlists = emptyList()
        trackFilter = ""
        selectionMode = false
        selectedTrackKeys = emptySet()
        downloadDialogTracks = emptyList()
        loading = true
        error = null
        statusMessage = null
        scope.launch {
            try {
                val result = MusicAccountRepository.playlists(context, platform)
                if (requestGeneration != accountLoadGeneration || activePlatform != platform) return@launch
                playlists = result
                if (result.isEmpty()) statusMessage = "账号已连接，但平台当前没有返回歌单。可尝试刷新，或检查登录状态。"
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                if (requestGeneration == accountLoadGeneration && activePlatform == platform) {
                    error = failure.message ?: "歌单加载失败"
                }
            } finally {
                if (requestGeneration == accountLoadGeneration) loading = false
            }
        }
    }

    fun loadTracks(playlist: MusicAccountPlaylist) {
        val requestGeneration = ++accountLoadGeneration
        selectedPlaylist = playlist
        tracks = emptyList()
        trackFilter = ""
        selectionMode = false
        selectedTrackKeys = emptySet()
        downloadDialogTracks = emptyList()
        loading = true
        error = null
        statusMessage = null
        scope.launch {
            try {
                val result = MusicAccountRepository.tracks(context, playlist)
                if (requestGeneration != accountLoadGeneration || selectedPlaylist?.id != playlist.id || activePlatform?.id != playlist.platformId) return@launch
                tracks = result
                if (result.isEmpty()) statusMessage = "歌单已打开，但接口暂未返回歌曲。"
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                if (requestGeneration == accountLoadGeneration && selectedPlaylist?.id == playlist.id) {
                    error = failure.message ?: "歌曲加载失败"
                }
            } finally {
                if (requestGeneration == accountLoadGeneration) loading = false
            }
        }
    }

    fun playTrack(track: MusicAccountTrack) {
        scope.launch {
            statusMessage = "正在匹配并准备播放《${track.title}》…"
            val nativeId = track.id.toLongOrNull()
            val candidateList: List<OnlineSong>
            val targetSong: OnlineSong
            if (track.platformId == "netease" && nativeId != null && nativeId > 0L) {
                candidateList = tracks.mapNotNull { item ->
                    val id = item.id.toLongOrNull()?.takeIf { it > 0L } ?: return@mapNotNull null
                    OnlineSong(id, item.title, item.artist, item.album, item.durationMs, item.coverUrl, null, platformTag = "网易云")
                }
                targetSong = candidateList.firstOrNull { it.id == nativeId }
                    ?: OnlineSong(nativeId, track.title, track.artist, track.album, track.durationMs, track.coverUrl, null, platformTag = "网易云")
            } else {
                val query = listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" ")
                val matches = try {
                    MusicApiClient.searchAny(query, 8)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    statusMessage = failure.message ?: "搜索音源失败，请检查网络后重试。"
                    return@launch
                }
                targetSong = matchAccountPlaylistSong(track, matches)
                    ?: run {
                        statusMessage = "没有找到足够匹配《${track.title}》的曲目，已阻止播放无关搜索结果。"
                        return@launch
                    }
                val targetTitle = normalizeSongName(targetSong.title)
                candidateList = matches.filter { candidate ->
                    val candidateTitle = normalizeSongName(candidate.title)
                    candidateTitle == targetTitle || (targetTitle.length >= 4 && candidateTitle.startsWith(targetTitle))
                }.distinctBy { it.id }.ifEmpty { listOf(targetSong) }
            }
            val result = try {
                player.startSong(targetSong, candidateList)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                MusicLog.e("account", "歌单单曲播放失败 title=${track.title}: ${failure.message}")
                null
            }
            if (result == null) {
                statusMessage = "《${track.title}》暂时无法播放；可尝试其他音源。"
            } else {
                statusMessage = null
                navController.navigate(MediaPlayerRoute.create(android.net.Uri.parse(result.url))) { launchSingleTop = true }
            }
        }
    }

    fun trackSelectionKey(track: MusicAccountTrack): String = "${track.platformId}|${track.id}|${track.title}|${track.artist}"

    fun openTrackDownloadDialog(items: List<MusicAccountTrack>) {
        val targets = items.distinctBy(::trackSelectionKey)
        if (targets.isEmpty()) {
            statusMessage = "没有可下载的歌曲。"
            return
        }
        downloadDialogTracks = targets
    }

    suspend fun resolveTrackForDownload(track: MusicAccountTrack, platform: MusicAccountPlatform): OnlineSong? {
        if (platform == MusicAccountPlatform.NETEASE) {
            val nativeId = track.id.toLongOrNull()?.takeIf { it > 0L } ?: return null
            return OnlineSong(
                id = nativeId,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                coverUrl = track.coverUrl,
                songUrl = null,
                platformTag = "网易云",
            )
        }
        val query = listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" ")
        if (query.isBlank()) return null
        val matches = try {
            MusicApiClient.searchAny(query, 8)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            emptyList()
        }
        val normalizedTitle = normalizeSongName(track.title)
        val normalizedArtist = normalizeSongName(track.artist)
        val chosen = matches.firstOrNull {
            normalizeSongName(it.title) == normalizedTitle &&
                (normalizedArtist.isBlank() || normalizeSongName(it.artist).contains(normalizedArtist) || normalizedArtist.contains(normalizeSongName(it.artist)))
        } ?: matches.firstOrNull { normalizeSongName(it.title) == normalizedTitle }
            ?: matches.firstOrNull { candidate ->
                val candidateTitle = normalizeSongName(candidate.title)
                normalizedTitle.length >= 4 && (candidateTitle.startsWith(normalizedTitle) || normalizedTitle.startsWith(candidateTitle))
            }
            ?: return null
        // Preserve the account playlist's display metadata while using the resolved source ID for URL lookup.
        return chosen.copy(
            title = track.title.ifBlank { chosen.title },
            artist = track.artist.ifBlank { chosen.artist },
            album = track.album.ifBlank { chosen.album },
            durationMs = track.durationMs.takeIf { it > 0L } ?: chosen.durationMs,
            coverUrl = track.coverUrl.ifBlank { chosen.coverUrl },
        )
    }

    fun downloadAccountTracks(items: List<MusicAccountTrack>, quality: String, directoryUri: Uri) {
        val platform = activePlatform
        if (platform == null || batchDownloading) return
        val targets = items.distinctBy(::trackSelectionKey)
        if (targets.isEmpty()) {
            statusMessage = "没有可下载的歌曲。"
            return
        }
        scope.launch {
            batchDownloading = true
            var completed = 0
            var failed = 0
            var skipped = 0
            val failedTitles = mutableListOf<String>()
            val resolvedIds = mutableSetOf<Long>()
            try {
                targets.forEachIndexed { index, track ->
                    statusMessage = "下载 ${index + 1}/${targets.size}：${track.title}"
                    val resolved = try {
                        resolveTrackForDownload(track, platform)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (error: Throwable) {
                        MusicLog.e("download", "账号歌单匹配失败 title=${track.title}: ${error.message}")
                        null
                    }
                    if (resolved == null) {
                        failed++
                        if (failedTitles.size < 3) failedTitles += track.title
                        MusicDownloader.recordFailure(
                            key = "account_${track.platformId}_${track.id}_$quality",
                            title = track.title,
                            artist = track.artist,
                            quality = quality,
                            error = "没有匹配到可用音源，请检查搜索音源或平台曲目标题。",
                            album = track.album,
                            coverUrl = track.coverUrl,
                            targetDirUri = directoryUri.toString(),
                        )
                    } else if (!resolvedIds.add(resolved.id)) {
                        skipped++
                    } else {
                        when (MusicPlaylistDownload.download(context, resolved, quality, directoryUri).status) {
                            MusicPlaylistDownload.Status.COMPLETED -> completed++
                            MusicPlaylistDownload.Status.ALREADY_RUNNING -> skipped++
                            MusicPlaylistDownload.Status.FAILED -> {
                                failed++
                                if (failedTitles.size < 3) failedTitles += track.title
                            }
                        }
                    }
                }
                val detail = if (failedTitles.isEmpty()) "" else "失败示例：${failedTitles.joinToString("、")}。"
                statusMessage = "歌单下载完成：成功 $completed 首，失败 $failed 首，跳过 $skipped 首。$detail 可在「下载管理」查看。"
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                statusMessage = "批量下载已中断。已完成任务可在「下载管理」查看。"
                throw cancelled
            } finally {
                batchDownloading = false
            }
        }
    }

    fun playPlaylist() {
        val platform = activePlatform ?: return
        val sourceTracks = tracks
        if (sourceTracks.isEmpty()) {
            statusMessage = "当前歌单没有可播放的歌曲。"
            return
        }
        scope.launch {
            loading = true
            error = null
            statusMessage = if (platform == MusicAccountPlatform.NETEASE) "正在准备完整歌单队列…" else "正在匹配歌单歌曲并准备播放队列（最多前 20 首）…"
            try {
                val queue: List<OnlineSong> = if (platform == MusicAccountPlatform.NETEASE) {
                    sourceTracks.mapNotNull { item ->
                        val id = item.id.toLongOrNull()?.takeIf { it > 0L } ?: return@mapNotNull null
                        OnlineSong(id, item.title, item.artist, item.album, item.durationMs, item.coverUrl, null, platformTag = "网易云")
                    }.distinctBy { it.id }
                } else {
                    val candidates = sourceTracks.take(20)
                    val semaphore = Semaphore(3)
                    coroutineScope {
                        candidates.map { item ->
                            async {
                                semaphore.withPermit {
                                    val query = listOf(item.title, item.artist).filter { it.isNotBlank() }.joinToString(" ")
                                    val results = try {
                                        MusicApiClient.searchAny(query, 8)
                                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                        throw cancelled
                                    } catch (failure: Throwable) {
                                        MusicLog.i("account", "歌单队列匹配失败 title=${item.title}: ${failure.message}")
                                        emptyList()
                                    }
                                    matchAccountPlaylistSong(item, results)
                                }
                            }
                        }.awaitAll().filterNotNull().distinctBy { it.id }
                    }
                }
                if (queue.isEmpty()) {
                    statusMessage = "没有匹配到可播放的曲目，请更换搜索音源或单独点击歌曲重试。"
                    return@launch
                }
                val started = try {
                    player.startSong(queue.first(), queue)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    MusicLog.e("account", "歌单队列启动失败: ${failure.message}")
                    null
                }
                if (started == null) {
                    statusMessage = "歌单已加载，但当前音源未能取得可播放地址。"
                } else {
                    statusMessage = if (platform == MusicAccountPlatform.NETEASE) "已开始播放歌单。" else "已开始播放，已匹配 ${queue.size} 首歌曲。"
                    navController.navigate(MediaPlayerRoute.create(android.net.Uri.parse(started.url))) { launchSingleTop = true }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                statusMessage = t.message ?: "准备歌单播放失败，请重试。"
            } finally {
                loading = false
            }
        }
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp).padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.LibraryMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("平台账号与歌单", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("登录自己的账号，读取个人歌单与收藏", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (activePlatform != null) {
                    IconButton(onClick = { activePlatform?.let(::loadPlaylists) }) { Icon(Icons.Default.Refresh, "刷新歌单") }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("账号凭据保护", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                    }
                    Text("登录 Cookie 使用 Android Keystore 的 AES-GCM 加密后保存在本机。退出登录会删除本应用保存的会话并清理内嵌页面的该平台 Cookie；不会把账号密码交给清风工具箱。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (activePlatform == null) {
                Text("选择音乐平台", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                MusicAccountPlatform.entries.forEach { platform ->
                    val loggedIn = remember(refreshTick, platform) { MusicAccountRepository.isLoggedIn(context, platform) }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (loggedIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                                Icon(if (loggedIn) Icons.Default.CheckCircle else Icons.Default.MusicNote, null, tint = if (loggedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(23.dp))
                            }
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(platform.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(if (loggedIn) "已保存登录态 · ${platform.hint}" else platform.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            if (loggedIn) {
                                TextButton(onClick = { loadPlaylists(platform) }) { Text("歌单") }
                                IconButton(onClick = {
                                    MusicAccountRepository.logout(context, platform)
                                    clearProviderWebCookies(platform)
                                    refreshTick++
                                    if (activePlatform == platform) clearListState()
                                }) { Icon(Icons.Default.Logout, "退出登录", tint = MaterialTheme.colorScheme.error) }
                            } else {
                                Button(onClick = { loginError = null; loginTarget = platform; webView = null }) { Text("登录") }
                            }
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = { clearListState() }) { Icon(Icons.Default.ArrowBack, "返回平台列表") }
                    Column(Modifier.weight(1f)) {
                        Text(selectedPlaylist?.name ?: "${activePlatform?.title.orEmpty()} · 我的歌单", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (selectedPlaylist == null) "${playlists.size} 个歌单" else "${tracks.size} 首歌曲", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { if (selectedPlaylist == null) activePlatform?.let(::loadPlaylists) else selectedPlaylist?.let(::loadTracks) }) { Icon(Icons.Default.Refresh, "刷新") }
                }
                when {
                    loading -> Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("正在读取账号歌单…", style = MaterialTheme.typography.bodyMedium)
                    }
                    error != null -> Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(error.orEmpty(), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { selectedPlaylist?.let(::loadTracks) ?: activePlatform?.let(::loadPlaylists) }) { Text("重试") }
                                if (activePlatform !in listOf(MusicAccountPlatform.NETEASE, MusicAccountPlatform.BILIBILI)) TextButton(onClick = { showBridgeInfo = true }) { Text("配置接口") }
                            }
                        }
                    }
                    selectedPlaylist == null -> {
                        if (playlists.isEmpty() && statusMessage == null) Text("暂无歌单。登录后点右上刷新重试。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        playlists.forEach { playlist ->
                            MusicAccountPlaylistCard(playlist) { loadTracks(playlist) }
                        }
                    }
                    else -> {
                        if (selectedPlaylist?.description?.isNotBlank() == true) Text(selectedPlaylist!!.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { playPlaylist() }, enabled = tracks.isNotEmpty() && !loading, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("播放歌单")
                            }
                            OutlinedButton(onClick = { openTrackDownloadDialog(tracks) }, enabled = tracks.isNotEmpty() && !batchDownloading) {
                                Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("一键下载")
                            }
                        }
                        OutlinedTextField(
                            value = trackFilter,
                            onValueChange = { trackFilter = it; selectedTrackKeys = emptySet() },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            placeholder = { Text("搜索歌名、歌手或专辑") },
                        )
                        val visibleTracks = tracks.filter { item ->
                            val query = trackFilter.trim()
                            query.isBlank() || item.title.contains(query, ignoreCase = true) ||
                                item.artist.contains(query, ignoreCase = true) || item.album.contains(query, ignoreCase = true)
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (selectionMode) "已选 ${selectedTrackKeys.size} 首" else "歌单曲目",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (selectionMode) {
                                TextButton(onClick = {
                                    val visibleKeys = visibleTracks.map(::trackSelectionKey).toSet()
                                    selectedTrackKeys = if (visibleKeys.isNotEmpty() && visibleKeys.all { selectedTrackKeys.contains(it) }) {
                                        selectedTrackKeys - visibleKeys
                                    } else selectedTrackKeys + visibleKeys
                                }) { Text(if (visibleTracks.isNotEmpty() && visibleTracks.all { selectedTrackKeys.contains(trackSelectionKey(it)) }) "取消全选" else "全选") }
                                Button(
                                    enabled = selectedTrackKeys.isNotEmpty() && !batchDownloading,
                                    onClick = { openTrackDownloadDialog(tracks.filter { selectedTrackKeys.contains(trackSelectionKey(it)) }) },
                                ) {
                                    Icon(Icons.Default.Download, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("下载所选")
                                }
                            } else {
                                TextButton(onClick = { selectionMode = true; selectedTrackKeys = emptySet() }) { Text("勾选下载") }
                            }
                        }
                        if (visibleTracks.isEmpty()) {
                            Text(if (tracks.isEmpty()) "此歌单暂无歌曲" else "没有匹配的歌曲", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        visibleTracks.forEach { track ->
                            val trackKey = trackSelectionKey(track)
                            Surface(
                                shape = RoundedCornerShape(15.dp),
                                color = if (selectedTrackKeys.contains(trackKey)) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (selectionMode) selectedTrackKeys = selectedTrackKeys.toMutableSet().apply { if (!add(trackKey)) remove(trackKey) }.toSet()
                                    else playTrack(track)
                                },
                            ) {
                                Row(Modifier.padding(horizontal = 7.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (selectionMode) {
                                        Checkbox(
                                            checked = selectedTrackKeys.contains(trackKey),
                                            onCheckedChange = { checked -> selectedTrackKeys = selectedTrackKeys.toMutableSet().apply { if (checked) add(trackKey) else remove(trackKey) }.toSet() },
                                        )
                                    }
                                    MusicAccountCover(track.coverUrl, Modifier.size(48.dp))
                                    Spacer(Modifier.width(9.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(track.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(listOf(track.artist, track.album).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "未知歌手" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { openTrackDownloadDialog(listOf(track)) }) {
                                        Icon(Icons.Default.Download, "下载歌曲", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Icon(Icons.Default.PlayArrow, "播放", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 4.dp)) }

            if (activePlatform == null) {
                HorizontalAccountBridgeSettings(
                    value = bridgeText,
                    saved = bridgeSaved,
                    onValueChange = { bridgeText = it; bridgeSaved = false },
                    onSave = {
                        MusicAccountRepository.saveAccountBridgeUrl(context, bridgeText)
                        bridgeSaved = true
                    },
                )
            }
        }
    }

    loginTarget?.let { platform ->
        fun closeLoginPage() {
            loginTarget = null
            webView?.stopLoading()
            webView?.onPause()
            webView?.destroy()
            webView = null
        }

        Dialog(
            onDismissRequest = { closeLoginPage() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.98f).fillMaxHeight(0.94f).padding(5.dp),
                shape = QfPopupDefaults.dialogShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("登录 ${platform.title}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("桌面网页 · 扫码登录", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { closeLoginPage() }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "关闭登录页面")
                        }
                    }
                    Text(
                        "已强制使用电脑版网页。请在官方页面完成登录后点“保存登录状态”；二维码偏小时可双指放大，也可横向滚动查看桌面网页。账号密码由平台页面处理。若平台禁止内嵌登录，请改用平台官方 App/浏览器。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    loginError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                            factory = { viewContext ->
                                WebView(viewContext).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.loadsImagesAutomatically = true
                                    settings.javaScriptCanOpenWindowsAutomatically = true
                                    settings.setSupportMultipleWindows(false)
                                    // The default mobile UA may be several major versions behind if hardcoded.
                                    // Retain the bundled WebView Chromium version, but expose desktop identity.
                                    settings.userAgentString = desktopUserAgentFrom(settings.userAgentString.orEmpty())
                                    settings.useWideViewPort = true
                                    // Do not fit the whole desktop page into a phone width: that would shrink QR codes.
                                    settings.loadWithOverviewMode = false
                                    settings.setSupportZoom(true)
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    settings.mediaPlaybackRequiresUserGesture = true
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    webViewClient = WebViewClient()
                                    webChromeClient = WebChromeClient()
                                    webView = this
                                    loadUrl(platform.loginUrl)
                                }
                            },
                            update = { webView = it },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { closeLoginPage() }) { Text("取消") }
                        Button(onClick = {
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.flush()
                            val cookies = platform.hosts.associateNotNull { host ->
                                cookieManager.getCookie("https://$host/")?.takeIf { it.isNotBlank() }?.let { host to it }
                            }
                            if (cookies.isEmpty()) {
                                loginError = "还没有检测到 ${platform.title} 的登录 Cookie。请先在页面完成登录，确认登录成功后再保存。"
                            } else {
                                MusicAccountRepository.saveCookies(context, platform, cookies)
                                    .onSuccess {
                                        refreshTick++
                                        statusMessage = "${platform.title}登录态已加密保存。"
                                        closeLoginPage()
                                    }
                                    .onFailure { loginError = it.message ?: "保存登录态失败" }
                            }
                        }) { Text("保存登录状态") }
                    }
                }
            }
        }
    }

    if (showBridgeInfo) {
        AlertDialog(
            onDismissRequest = { showBridgeInfo = false },
            title = { Text("多平台歌单接口") },
            text = { Text("QQ、酷我、酷狗和汽水音乐的个人歌单读取接口并不统一。本应用通过兼容桥接 API 读取这些平台：支持 /api/v1/playlist/user?source=平台标识 与 /api/v1/playlist/detail?source=平台标识&id=歌单ID 形式。请仅填写你信任的 HTTPS 自建服务；桥接服务会收到你所选平台的 Cookie。未配置时不会把登录凭据发送给第三方。", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { showBridgeInfo = false }) { Text("知道了") } },
        )
    }

    if (downloadDialogTracks.isNotEmpty()) {
        val targets = downloadDialogTracks
        val isBatch = targets.size > 1
        AlertDialog(
            onDismissRequest = { downloadDialogTracks = emptyList() },
            title = { Text(if (isBatch) "批量下载 ${targets.size} 首歌曲" else "下载《${targets.first().title}》") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (isBatch) Text("歌曲将逐首匹配当前音源并顺序下载。非网易云平台需要搜索匹配，个别歌曲可能因无可用音源而跳过。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("选择音质", style = MaterialTheme.typography.labelLarge)
                    listOf("128k", "320k", "flac").forEach { quality ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { downloadQuality = quality }.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.RadioButton(selected = downloadQuality == quality, onClick = { downloadQuality = quality })
                            Spacer(Modifier.width(7.dp))
                            Text(quality)
                        }
                    }
                    Text("保存位置", style = MaterialTheme.typography.labelLarge)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { chooseDownloadDir.launch(null) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.FolderOpen, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(downloadDirName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        Icon(Icons.Default.KeyboardArrowRight, "选择文件夹")
                    }
                    if (downloadDirUri == null) Text("请先选择可写入的文件夹。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = downloadDirUri != null && !batchDownloading,
                    onClick = {
                        val chosenTracks = downloadDialogTracks.toList()
                        val directory = downloadDirUri
                        downloadDialogTracks = emptyList()
                        if (directory != null) downloadAccountTracks(chosenTracks, downloadQuality, directory)
                    },
                ) { Text(if (isBatch) "开始批量下载" else "开始下载") }
            },
            dismissButton = { TextButton(onClick = { downloadDialogTracks = emptyList() }) { Text("取消") } },
        )
    }
}

@Composable
private fun HorizontalAccountBridgeSettings(
    value: String,
    saved: Boolean,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Wifi, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text("多平台歌单桥接（可选）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Text("网易云与 B 站音频有内置读取适配；QQ / 酷我 / 酷狗 / 汽水需一个支持这些平台个人歌单的兼容 API。桥接地址默认留空，不会自动上传登录态。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth(), label = { Text("桥接 API 地址（HTTPS）") }, placeholder = { Text("https://你的可信服务") }, singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSave, enabled = MusicAccountRepository.isTrustedBridgeAddress(value)) { Text("保存地址") }
                if (saved) Text("已保存", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text("接口约定：GET /api/v1/playlist/user?source=qq&page=1&limit=50；歌单详情可用 /api/v1/playlist/detail 或 /api/v1/music/playlist。汽水音乐桥接 source 使用 soda。服务需遵循所用平台的登录态与隐私规则。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MusicAccountPlaylistCard(playlist: MusicAccountPlaylist, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(17.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            MusicAccountCover(playlist.coverUrl, Modifier.size(62.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(playlist.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${playlist.trackCount.coerceAtLeast(0)} 首歌曲${if (playlist.playCount > 0L) " · 播放 ${compactMusicCount(playlist.playCount)}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                if (playlist.description.isNotBlank()) Text(playlist.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.CloudDownload, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MusicAccountCover(url: String, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
        if (url.startsWith("http://") || url.startsWith("https://")) {
            AsyncImage(model = url, contentDescription = "歌单封面", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().clip(RoundedCornerShape(13.dp)))
        } else {
            Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
        }
    }
}

private fun clearProviderWebCookies(platform: MusicAccountPlatform) {
    val manager = CookieManager.getInstance()
    platform.hosts.forEach { host ->
        val url = "https://$host/"
        manager.getCookie(url).orEmpty().split(';').forEach { cookie ->
            val name = cookie.substringBefore('=').trim()
            if (name.isNotBlank()) manager.setCookie(url, "$name=; Max-Age=0; Path=/")
        }
    }
    manager.flush()
}

private fun matchAccountPlaylistSong(track: MusicAccountTrack, matches: List<OnlineSong>): OnlineSong? {
    val wantedTitle = normalizeSongName(track.title)
    if (wantedTitle.isBlank()) return null
    val wantedArtist = normalizeSongName(track.artist)
    val titleMatches = matches.filter { candidate ->
        val candidateTitle = normalizeSongName(candidate.title)
        candidateTitle == wantedTitle || (wantedTitle.length >= 4 && (candidateTitle.startsWith(wantedTitle) || wantedTitle.startsWith(candidateTitle)))
    }
    if (titleMatches.isEmpty()) return null
    return titleMatches.firstOrNull { candidate ->
        wantedArtist.isNotBlank() && normalizeSongName(candidate.artist).let { artist ->
            artist.isNotBlank() && (artist.contains(wantedArtist) || wantedArtist.contains(artist))
        }
    } ?: titleMatches.firstOrNull()
}

private fun normalizeSongName(value: String): String = value.lowercase().replace(Regex("[\\s\\p{Punct}，。！？、；：‘’“”（）【】《》]+"), "")
private fun compactMusicCount(value: Long): String = when {
    value >= 100_000_000L -> "%.1f 亿".format(value / 100_000_000.0)
    value >= 10_000L -> "%.1f 万".format(value / 10_000.0)
    else -> value.toString()
}

private inline fun <T, K, V : Any> Iterable<T>.associateNotNull(transform: (T) -> Pair<K, V>?): Map<K, V> = mapNotNull(transform).toMap()
