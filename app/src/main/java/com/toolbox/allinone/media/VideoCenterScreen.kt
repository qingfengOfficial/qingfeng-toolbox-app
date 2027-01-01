@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.toolbox.allinone.media

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.content.pm.ActivityInfo
import android.content.ContextWrapper
import android.net.Uri
import android.media.AudioManager
import android.graphics.Typeface
import android.graphics.Color as PlatformColor
import android.util.TypedValue
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.ButtonDefaults
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Icon
import com.toolbox.allinone.ui.theme.QfIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.Surface
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.security.SecureVaultStore
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField



/** Video-only cinema palette from the supplied design brief. It deliberately does not share the music glass theme or the reader paper theme. */
internal fun videoColorScheme(isDark: Boolean) = if (isDark) {
    darkColorScheme(
        primary = Color(0xFF6C7AFF), onPrimary = Color(0xFF10132D),
        primaryContainer = Color(0xFF2D356E), onPrimaryContainer = Color(0xFFE0E3FF),
        inversePrimary = Color(0xFF8B95FF),
        secondary = Color(0xFFB8BFFF), onSecondary = Color(0xFF252B56),
        secondaryContainer = Color(0xFF3A4178), onSecondaryContainer = Color(0xFFE1E3FF),
        tertiary = Color(0xFF8B95FF), onTertiary = Color(0xFF10132D),
        tertiaryContainer = Color(0xFF343C76), onTertiaryContainer = Color(0xFFE0E3FF),
        background = Color(0xFF0F0F12), onBackground = Color(0xFFEDEDEF),
        surface = Color(0xFF1A1A1F), onSurface = Color(0xFFEDEDEF),
        surfaceVariant = Color(0xFF24242A), onSurfaceVariant = Color(0xFFA0A0AA),
        surfaceTint = Color(0xFF6C7AFF), surfaceBright = Color(0xFF2D2D35), surfaceDim = Color(0xFF0B0B0E),
        surfaceContainerLowest = Color(0xFF0B0B0E), surfaceContainerLow = Color(0xFF141418),
        surfaceContainer = Color(0xFF1A1A1F), surfaceContainerHigh = Color(0xFF24242A),
        surfaceContainerHighest = Color(0xFF2E2E36),
        inverseSurface = Color(0xFFEDEDEF), inverseOnSurface = Color(0xFF1A1A1F),
        outline = Color(0xFF8A8A96), outlineVariant = Color(0xFF383840),
        error = Color(0xFFFF453A), onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
        scrim = Color(0xFF000000),
    )
} else {
    lightColorScheme(
        primary = Color(0xFF5A67D8), onPrimary = Color.White,
        primaryContainer = Color(0xFFE1E4FF), onPrimaryContainer = Color(0xFF1D245F),
        inversePrimary = Color(0xFFB8BFFF),
        secondary = Color(0xFF454F9F), onSecondary = Color.White,
        secondaryContainer = Color(0xFFDDE0FF), onSecondaryContainer = Color(0xFF141B4D),
        tertiary = Color(0xFF6C7AFF), onTertiary = Color(0xFF10132D),
        tertiaryContainer = Color(0xFFE1E4FF), onTertiaryContainer = Color(0xFF1D245F),
        background = Color(0xFFF5F5F7), onBackground = Color(0xFF1C1C1E),
        surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1C1C1E),
        surfaceVariant = Color(0xFFE9E9F0), onSurfaceVariant = Color(0xFF555560),
        surfaceTint = Color(0xFF5A67D8), surfaceBright = Color(0xFFFFFFFF), surfaceDim = Color(0xFFE4E4EA),
        surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFAFAFC),
        surfaceContainer = Color(0xFFF0F0F4), surfaceContainerHigh = Color(0xFFE9E9F0),
        surfaceContainerHighest = Color(0xFFE0E0E8),
        inverseSurface = Color(0xFF2B2B30), inverseOnSurface = Color(0xFFF2F2F5),
        outline = Color(0xFF747480), outlineVariant = Color(0xFFD7D7E2),
        error = Color(0xFFBA1A1A), onError = Color.White,
        errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
        scrim = Color(0xFF000000),
    )
}

private enum class VideoTab(val label: String) {
    RECENT("首页"), LOCAL("媒体库"), ONLINE("直链"), SEARCH("搜索"), CINEMA("影视"), PROFILE("我的"), SOURCES("接口管理"), SERVERS("服务器管理")
}

/** Immutable startup snapshot: load the JSON-backed media state as one IO operation. */
private data class VideoCenterSnapshot(
    val posterDensity: String,
    val sources: List<VideoApiSource>,
    val sourceStatuses: List<VideoCenterStore.SourceStatus>,
    val servers: List<VideoServerProfile>,
    val recents: List<VideoEntry>,
    val localLibrary: List<VideoEntry>,
    val favorites: List<VideoEntry>,
    val downloadTasks: List<VideoDownloadTask>,
    val offlineCacheBytes: Long,
)

internal data class VideoEntry(
    val id: String,
    val title: String,
    val url: String,
    val cover: String = "",
    val description: String = "",
    val local: Boolean = false,
    val sourceId: String = "",
    val sourceLabel: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    /** Full Apple CMS line/episode tree; empty for JSON catalogs and local files. */
    val cmsLines: List<VideoCmsLine> = emptyList(),
    val cmsSeriesTitle: String = "",
    val cmsLineName: String = "",
    val year: String = "",
    val area: String = "",
    val remarks: String = "",
    /** 暖纸 同款详情元信息：类型 / 主演 / 导演 / 评分 / 最近更新，用于影厅信息显示。 */
    val category: String = "",
    val actor: String = "",
    val director: String = "",
    val score: String = "",
    val updatedAt: String = "",
    /** Apple CMS vod_id，用于打开详情时按 `ac=videolist&ids=` 懒补全线路与元信息。 */
    val cmsVodId: String = "",
    /** Number of configured sources that returned this title in an aggregate search. */
    val sourceCount: Int = 1,
    /** Per-playback HTTP headers required by the resolved stream (e.g. cloud video source UA). */
    val playbackHeadersJson: String = "{}",
    /** 同集其它线路的延迟地址：当前线路解析失败时按健康顺序自动换线（云端多线路源）。 */
    val fallbackPlayUrls: List<String> = emptyList(),
)

private data class VideoMetadataHit(
    val id: String,
    val title: String,
    val overview: String = "",
    val poster: String = "",
    val year: String = "",
    val rating: Double? = null,
    val provider: String = "",
    val licenseUrl: String = "",
)

internal data class VideoServerProfile(
    val id: String,
    val name: String,
    val kind: String = "Jellyfin",
    val baseUrl: String,
)

internal data class VideoImportPayload(
    val name: String,
    val sources: List<VideoApiSource>,
    val servers: List<VideoServerProfile> = emptyList(),
    val posterDensity: String = "标准",
    val pythonScript: String? = null,
    val pythonFileName: String = "",
    /** python / list / ovp：决定预览文案与导入提示。 */
    val importKind: String = "ovp",
)

internal data class VideoApiSource(
    val id: String,
    val name: String,
    val kind: String = "JSON",
    val endpoint: String,
    val method: String = "GET",
    val listPath: String = "data.list",
    val titlePath: String = "title",
    val urlPath: String = "url",
    val coverPath: String = "cover",
    val descriptionPath: String = "description",
    val keywordParam: String = "q",
    val pageParam: String = "page",
    val headersJson: String = "{}",
    val postBodyTemplate: String = "{\"keyword\": {keywordJson}, \"page\": {page}}",
    /** HTML/CSS rule source. Only static HTML is parsed; no WebView or JavaScript is executed. */
    val htmlItemSelector: String = "",
    val htmlTitleSelector: String = "a",
    val htmlLinkSelector: String = "a",
    val htmlCoverSelector: String = "img",
    val htmlDescriptionSelector: String = "",
    val htmlEpisodeSelector: String = "",
)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoCenterScreen(navController: NavController) {
    val context = LocalContext.current
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.5f, 2f)
    val scope = rememberCoroutineScope()
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val basePosterColumns = when {
        screenWidthDp < 360 -> 2
        screenWidthDp < 600 -> 3
        screenWidthDp < 840 -> 4
        screenWidthDp < 1200 -> 5
        else -> 6
    }
    var posterDensity by rememberSaveable { mutableStateOf("标准") }
    val posterColumns = (basePosterColumns + when (posterDensity) { "紧凑" -> 1; "宽松" -> -1; else -> 0 }).coerceIn(2, 6)
    var selectedTab by rememberSaveable { mutableStateOf(VideoTab.RECENT) }
    var sources by remember { mutableStateOf<List<VideoApiSource>>(emptyList()) }
    var sourceStatuses by remember { mutableStateOf<List<VideoCenterStore.SourceStatus>>(emptyList()) }
    var testingSourceId by remember { mutableStateOf<String?>(null) }
    var batchTesting by remember { mutableStateOf(false) }
    var sourceInfoToShow by remember { mutableStateOf<VideoApiSource?>(null) }
    var cmsDetailEntry by remember { mutableStateOf<VideoEntry?>(null) }
    var showDlnaCast by remember { mutableStateOf(false) }
    var servers by remember { mutableStateOf<List<VideoServerProfile>>(emptyList()) }
    var recents by remember { mutableStateOf<List<VideoEntry>>(emptyList()) }
    var localLibrary by remember { mutableStateOf<List<VideoEntry>>(emptyList()) }
    var favorites by remember { mutableStateOf<List<VideoEntry>>(emptyList()) }
    var downloadTasks by remember { mutableStateOf<List<VideoDownloadTask>>(emptyList()) }
    var offlineCacheBytes by remember { mutableStateOf(0L) }
    var refreshingDownloads by remember { mutableStateOf(false) }
    var storeReady by remember { mutableStateOf(false) }
    // Serialize read-modify-write operations to avoid an older progress snapshot overwriting a
    // newer recent/local-library update when playback changes quickly.
    val videoStoreMutex = remember { Mutex() }
    var showFavorites by rememberSaveable { mutableStateOf(false) }
    var currentEntry by remember { mutableStateOf<VideoEntry?>(null) }
    // 每次点播递增：异步解析直链期间如果用户又点了别的片/线路，旧解析结果到达后必须丢弃，不能反向覆盖新播放。
    var playRequestVersion by remember { mutableStateOf(0) }
    var playbackQueue by remember { mutableStateOf<List<VideoEntry>>(emptyList()) }
    var serverToEdit by remember { mutableStateOf<VideoServerProfile?>(null) }
    var showServerEditor by remember { mutableStateOf(false) }
    var serverToDelete by remember { mutableStateOf<VideoServerProfile?>(null) }
    var pendingImport by remember { mutableStateOf<VideoImportPayload?>(null) }
    var showImportPreview by remember { mutableStateOf(false) }
    var discoveryMode by rememberSaveable { mutableStateOf("目录源") }
    var metadataResults by remember { mutableStateOf<List<VideoMetadataHit>>(emptyList()) }
    var selectedMetadata by remember { mutableStateOf<VideoMetadataHit?>(null) }
    var showTmdbKeyDialog by remember { mutableStateOf(false) }
    var tmdbKeyDraft by remember { mutableStateOf("") }
    var sourceToEdit by remember { mutableStateOf<VideoApiSource?>(null) }
    var showSourceEditor by remember { mutableStateOf(false) }
    var showBulkImport by remember { mutableStateOf(false) }
    var bulkInitialText by remember { mutableStateOf("") }
    var showSourceImporter by remember { mutableStateOf(false) }
    var directUrl by rememberSaveable { mutableStateOf("") }
    var directTitle by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<VideoEntry>>(emptyList()) }
    var resultSourceName by remember { mutableStateOf("") }
    var resultPage by remember { mutableStateOf(1) }
    var hasMoreResults by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var aggregateSearch by rememberSaveable { mutableStateOf(true) }
    var selectedSourceId by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var statusIsError by remember { mutableStateOf(false) }
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var videoFloatingWindow by rememberSaveable { mutableStateOf(false) }
    var sourceToDelete by remember { mutableStateOf<VideoApiSource?>(null) }
    var cloudCatalog by remember { mutableStateOf<VideoCloudCatalog?>(null) }
    var cloudCatalogLoading by remember { mutableStateOf(false) }
    var cloudBusyId by remember { mutableStateOf<String?>(null) }
    var showVideoSourcePicker by remember { mutableStateOf(false) }
    var cloudSourceToRemove by remember { mutableStateOf<VideoCloudSource?>(null) }
    var detailLoadingId by remember { mutableStateOf<String?>(null) }
    val cinemaDark = LocalThemeDark.current

    LaunchedEffect(context, videoStoreMutex) {
        val snapshotResult = runCatching {
            videoStoreMutex.withLock {
                withContext(Dispatchers.IO) {
                    VideoCenterSnapshot(
                        posterDensity = VideoCenterStore.posterDensity(context),
                        sources = VideoCenterStore.sources(context),
                        sourceStatuses = VideoCenterStore.sourceStatuses(context),
                        servers = VideoCenterStore.servers(context),
                        recents = VideoCenterStore.recent(context),
                        localLibrary = VideoCenterStore.localLibrary(context),
                        favorites = VideoCenterStore.favorites(context),
                        downloadTasks = VideoDownloadStore.list(context),
                        offlineCacheBytes = VideoOfflineDownloads.cacheSizeBytes(context),
                    )
                }
            }
        }
        snapshotResult.onSuccess { snapshot ->
            posterDensity = snapshot.posterDensity
            // R157：影视源改为云端脚本（9 个默认源随脚本更新），不再内置旧版单源适配。
            sources = mergeCloudSource(context, snapshot.sources)
            sourceStatuses = snapshot.sourceStatuses
            servers = snapshot.servers
            recents = snapshot.recents
            localLibrary = snapshot.localLibrary
            favorites = snapshot.favorites
            downloadTasks = snapshot.downloadTasks
            offlineCacheBytes = snapshot.offlineCacheBytes
        }.onFailure { error ->
            statusIsError = true
            statusMessage = "读取本地媒体资料失败：${error.message ?: "请重新进入视频中心"}"
        }
        storeReady = true
    }

    LaunchedEffect(context, storeReady) {
        if (!storeReady) return@LaunchedEffect
        cloudCatalogLoading = true
        cloudCatalog = runCatching { VideoCloudSources.loadCatalog(context) }.getOrNull()
        cloudCatalogLoading = false
        // 与音乐音源一致：进入视频模块、还没装任何云端影视源且不在「稍后」冷却期时弹一次选择框。
        if (VideoCloudSources.activeMeta(context) == null && !VideoCloudSources.isPromptSnoozed(context)) {
            showVideoSourcePicker = true
        }
    }

    val player = remember(context) { ExoPlayer.Builder(context).build() }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    LaunchedEffect(currentEntry?.url, currentEntry?.sourceId) {
        val entry = currentEntry ?: return@LaunchedEffect
        val offlineId = entry.url.removePrefix(VideoOfflineDownloads.SCHEME)
            .takeIf { entry.url.startsWith(VideoOfflineDownloads.SCHEME) }
        if (offlineId != null) {
            val headersJson = headersForVideo(context, sources, servers, entry)
            val offlineSource = withContext(Dispatchers.IO) {
                VideoOfflineDownloads.createMediaSource(context, offlineId, headersJson)
            }
            if (offlineSource == null) {
                statusIsError = true
                statusMessage = "离线缓存不存在或不完整；请回到媒体库刷新任务，或重新下载。"
                return@LaunchedEffect
            }
            player.setMediaSource(offlineSource, entry.positionMs.coerceAtLeast(0L))
        } else {
            val mediaItem = MediaItem.fromUri(Uri.parse(entry.url))
            val sourceHeaders = headersForVideo(context, sources, servers, entry)
            val headerMap = runCatching { parseHeaderMap(sourceHeaders) }.getOrDefault(emptyMap())
            if (!entry.local && headerMap.isNotEmpty()) {
                val httpFactory = DefaultHttpDataSource.Factory().setDefaultRequestProperties(headerMap)
                val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
                val mediaSource = DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(mediaItem)
                player.setMediaSource(mediaSource, entry.positionMs.coerceAtLeast(0L))
            } else {
                player.setMediaItem(mediaItem, entry.positionMs.coerceAtLeast(0L))
            }
        }
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(currentEntry?.url) {
        val entry = currentEntry ?: return@LaunchedEffect
        while (currentEntry?.url == entry.url) {
            delay(5_000L)
            if (currentEntry?.url != entry.url) break
            val position = player.currentPosition.coerceAtLeast(0L)
            val duration = player.duration.takeIf { it > 0L } ?: 0L
            if (position > 0L || duration > 0L) {
                // JSON-backed history/library persistence can grow with the local library.
                // Keep periodic disk parsing/writes off the main thread, then publish the
                // refreshed snapshots so both Recent and Local cards show the same progress.
                val snapshots = videoStoreMutex.withLock {
                    withContext(Dispatchers.IO) {
                        VideoCenterStore.updateProgress(context, entry.copy(positionMs = position, durationMs = duration))
                        VideoCenterStore.recent(context) to if (entry.local) VideoCenterStore.localLibrary(context) else null
                    }
                }
                recents = snapshots.first
                snapshots.second?.let { localLibrary = it }
            }
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                statusIsError = true
                statusMessage = "播放失败：${error.errorCodeName}。请检查直链是否有效、是否需要登录，或服务端是否支持当前媒体格式。"
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    fun play(entry: VideoEntry, queueOverride: List<VideoEntry>? = null, notice: String? = null) {
        val requestVersion = ++playRequestVersion
        // R157：云端脚本的剧集地址是 kishuto://play?f=线路&i=令牌&s=源id，播放前交给 Python 解析成直链。
        // 学习音乐播放链路的候选回退：当前线路解析失败时，按健康顺序继续试同集其它线路，成功即切过去。
        if (VideoCloudSources.isDeferredUrl(entry.url)) {
            statusMessage = "正在解析「${entry.title}」播放地址…"
            statusIsError = false
            val candidates = (listOf(entry.url) + entry.fallbackPlayUrls).distinct()
            scope.launch {
                var resolved: ResolvedVideoPlayback? = null
                var chosenUrl = entry.url
                var lastError: String? = null
                for (candidate in candidates) {
                    val attempt = withContext(Dispatchers.IO) {
                        runCatching { VideoCloudSources.resolvePlayback(candidate) }
                    }
                    if (attempt.isSuccess) {
                        resolved = attempt.getOrNull()
                        chosenUrl = candidate
                        break
                    }
                    lastError = attempt.exceptionOrNull()?.message
                }
                if (requestVersion != playRequestVersion) return@launch
                val picked = resolved
                if (picked == null) {
                    statusIsError = true
                    statusMessage = if (candidates.size > 1) {
                        "「${entry.title}」${candidates.size} 条线路都解析失败：${lastError ?: "请稍后重试"}"
                    } else {
                        "「${entry.title}」播放地址解析失败，请换一条线路或稍后重试"
                    }
                    return@launch
                }
                val chosenFlag = VideoCloudSources.deferredLineFlag(chosenUrl)
                val switched = chosenUrl != entry.url
                val updated = entry.copy(
                    url = picked.url,
                    playbackHeadersJson = picked.headersJson,
                    fallbackPlayUrls = emptyList(),
                    cmsLineName = chosenFlag.ifBlank { entry.cmsLineName },
                )
                fun replaceResolved(item: VideoEntry): VideoEntry =
                    if (item.url == entry.url || item.url == chosenUrl) {
                        item.copy(url = picked.url, playbackHeadersJson = picked.headersJson, fallbackPlayUrls = emptyList())
                    } else item
                val updatedQueue = queueOverride?.map { replaceResolved(it) }
                playbackQueue = playbackQueue.map { replaceResolved(it) }
                play(
                    updated,
                    updatedQueue,
                    notice = if (switched && chosenFlag.isNotBlank()) "当前线路不可用，已自动切换到「$chosenFlag」" else notice,
                )
            }
            return
        }
        // 影探源的剧集地址是待解析令牌（如片帝 token），进入播放器前先解析成直链。
        if (YingtanVideoSources.isDeferredUrl(entry.url)) {
            statusMessage = "正在解析「${entry.title}」播放地址…"
            statusIsError = false
            scope.launch {
                val resolved = withContext(Dispatchers.IO) {
                    runCatching { YingtanVideoSources.resolvePlaybackUrl(entry.url) }.getOrNull()
                }
                if (requestVersion != playRequestVersion) return@launch
                if (resolved.isNullOrBlank()) {
                    statusIsError = true
                    statusMessage = "「${entry.title}」播放地址解析失败，请换一条线路或稍后重试"
                    return@launch
                }
                val updated = entry.copy(url = resolved)
                val updatedQueue = queueOverride?.map { if (it.url == entry.url) it.copy(url = resolved) else it }
                playbackQueue = playbackQueue.map { if (it.url == entry.url) it.copy(url = resolved) else it }
                play(updated, updatedQueue)
            }
            return
        }
        // Playback owns a queue snapshot instead of inferring the next item from mutable
        // search results or the capped recent-history list while the player is open.
        val candidateQueue = queueOverride ?: when (selectedTab) {
            VideoTab.SEARCH, VideoTab.SOURCES, VideoTab.SERVERS -> results
            VideoTab.LOCAL -> localLibrary
            VideoTab.PROFILE -> if (showFavorites) favorites else recents
            VideoTab.RECENT -> recents
            VideoTab.CINEMA -> recents
            VideoTab.ONLINE -> listOf(entry)
        }.distinctBy { it.url }
        playbackQueue = if (candidateQueue.any { it.url == entry.url }) candidateQueue
            else (listOf(entry) + candidateQueue.filterNot { it.url == entry.url }).distinctBy { it.url }
        val remembered = recents.firstOrNull { it.url == entry.url }
        val savedPosition = if (entry.positionMs > 0L) entry.positionMs else remembered?.positionMs ?: 0L
        val savedDuration = if (entry.durationMs > 0L) entry.durationMs else remembered?.durationMs ?: 0L
        val resumePosition = if (savedDuration > 0L && savedPosition >= savedDuration - 15_000L) 0L else savedPosition
        val playable = entry.copy(positionMs = resumePosition, durationMs = savedDuration)
        currentEntry = playable
        statusMessage = notice.orEmpty()
        statusIsError = false
        isFullscreen = false
        videoFloatingWindow = false
        // Do not parse or rewrite the recent-history JSON in the click callback.
        scope.launch {
            val result = runCatching {
                videoStoreMutex.withLock {
                    withContext(Dispatchers.IO) {
                        VideoCenterStore.remember(context, playable)
                        VideoCenterStore.recent(context)
                    }
                }
            }
            result.onSuccess { recents = it }
                .onFailure { error ->
                    statusIsError = true
                    statusMessage = "播放已开始，但无法更新最近播放：${error.message ?: "本地存储不可用"}"
                }
        }
    }

    fun playCmsEpisode(series: VideoEntry, line: VideoCmsLine, episode: VideoCmsEpisode) {
        val seriesTitle = series.cmsSeriesTitle.ifBlank { series.title }
        // 同集其它线路（按剧本返回顺序，健康排序已在 detail 做过）作为自动换线候选。
        fun alternativesFor(ep: VideoCmsEpisode): List<String> =
            series.cmsLines.asSequence()
                .filter { it.name != line.name }
                .mapNotNull { other -> other.episodes.firstOrNull { it.index == ep.index }?.url }
                .filter { it != ep.url }
                .distinct()
                .toList()
        val queue = line.episodes.map { item ->
            series.copy(
                id = "${series.id}:${line.name}:${item.index}",
                title = if (line.episodes.size > 1) "$seriesTitle · ${item.title}" else seriesTitle,
                url = item.url,
                positionMs = 0L,
                durationMs = 0L,
                cmsSeriesTitle = seriesTitle,
                cmsLineName = line.name,
                fallbackPlayUrls = alternativesFor(item),
            )
        }
        val target = queue.firstOrNull { it.url == episode.url } ?: return
        cmsDetailEntry = null
        play(target, queueOverride = queue)
    }

    /** 统一入口：有剧集树先打开详情；云端源搜索结果按需向 Python 脚本取线路。 */
    fun openEntry(entry: VideoEntry) {
        if (entry.cmsLines.isNotEmpty()) {
            cmsDetailEntry = entry
            return
        }
        val source = sources.firstOrNull { it.id == entry.sourceId }
        if (!VideoCloudSources.isCloudSource(source)) {
            play(entry)
            return
        }
        if (detailLoadingId != null) return
        detailLoadingId = entry.id
        statusIsError = false
        statusMessage = "正在向云端影视源读取「${entry.title}」的线路与剧集…"
        scope.launch {
            val detailed = withContext(Dispatchers.IO) {
                runCatching { VideoCloudSources.detail(source!!, entry) }
            }
            detailLoadingId = null
            detailed.onSuccess { result ->
                statusMessage = ""
                cmsDetailEntry = result
            }.onFailure { error ->
                statusIsError = true
                statusMessage = "读取线路失败：${error.message ?: "请稍后重试"}"
            }
        }
    }

    fun useSource(source: VideoApiSource) {
        selectedSourceId = source.id
        aggregateSearch = false
        selectedTab = VideoTab.SEARCH
        query = ""
        results = emptyList()
        resultSourceName = source.name
        discoveryMode = "视频接口"
        statusIsError = false
        statusMessage = "已选择接口「${source.name}」；输入片名开始搜索。"
    }

    fun testInterface(source: VideoApiSource, openResults: Boolean = false, keyword: String = "") {
        if (testingSourceId != null) return
        testingSourceId = source.id
        if (openResults) isLoading = true
        statusIsError = false
        statusMessage = "正在测试接口「${source.name}」…"
        scope.launch {
            val startedNs = System.nanoTime()
            val fetched = withContext(Dispatchers.IO) {
                val probeKeyword = if (VideoCloudSources.isCloudSource(source) && keyword.trim().isBlank()) "庆余年" else keyword.trim()
                runCatching { fetchVideoEntries(source, probeKeyword).take(100) }
            }
            val latencyMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceIn(0L, 120_000L).toInt()
            val previous = sourceStatuses.firstOrNull { it.sourceId == source.id }
            val status = fetched.fold(
                onSuccess = { entries ->
                    VideoCenterStore.SourceStatus(
                        sourceId = source.id,
                        ok = true,
                        message = if (entries.isEmpty()) "接口可访问，但当前没有返回可播放条目" else "",
                        checkedAt = System.currentTimeMillis(),
                        itemCount = entries.size,
                        latencyMs = latencyMs,
                        failureStreak = 0,
                        cooldownUntil = 0L,
                    )
                },
                onFailure = { error ->
                    val streak = ((previous?.failureStreak ?: 0) + 1).coerceAtMost(999)
                    VideoCenterStore.SourceStatus(
                        sourceId = source.id,
                        ok = false,
                        message = error.message.orEmpty().take(160),
                        checkedAt = System.currentTimeMillis(),
                        itemCount = 0,
                        latencyMs = latencyMs,
                        failureStreak = streak,
                        cooldownUntil = System.currentTimeMillis() + (30_000L * streak).coerceAtMost(300_000L),
                    )
                },
            )
            sourceStatuses = withContext(Dispatchers.IO) { VideoCenterStore.saveSourceStatus(context, status) }
            testingSourceId = null
            if (openResults) {
                isLoading = false
                fetched.onSuccess { entries ->
                    selectedSourceId = source.id
                    aggregateSearch = false
                    selectedTab = VideoTab.SEARCH
                    query = ""
                    results = entries
                    resultSourceName = source.name
                    discoveryMode = "视频接口"
                    statusIsError = entries.isEmpty()
                    statusMessage = if (entries.isEmpty()) "接口「${source.name}」可访问，但没有返回可播放条目。" else "接口「${source.name}」已返回 ${entries.size} 条内容。"
                }.onFailure { error ->
                    statusIsError = true
                    statusMessage = "接口「${source.name}」测试失败：${error.message ?: "请检查地址和权限"}"
                }
            } else {
                statusIsError = !status.ok
                statusMessage = if (status.ok) {
                    "接口「${source.name}」可用${if (status.itemCount > 0) "，返回 ${status.itemCount} 条" else "，当前没有条目"}。"
                } else {
                    "接口「${source.name}」不可用：${status.message.ifBlank { "请检查地址和权限" }}"
                }
            }
        }
    }

    fun testAllInterfaces() {
        if (batchTesting || testingSourceId != null || sources.isEmpty()) return
        batchTesting = true
        statusIsError = false
        statusMessage = "开始逐个检测 ${sources.size} 个接口…"
        scope.launch {
            var okCount = 0
            var failCount = 0
            sources.forEachIndexed { index, source ->
                statusMessage = "检测 ${index + 1}/${sources.size}：${source.name}"
                testInterface(source, openResults = false, keyword = "")
                // testInterface 自己在同一 scope 里启动请求；等它结束后再测下一个，避免并发限流。
                while (testingSourceId != null) delay(200)
                if (sourceStatuses.firstOrNull { it.sourceId == source.id }?.ok == true) okCount++ else failCount++
            }
            batchTesting = false
            statusIsError = failCount > 0
            statusMessage = "接口检测完成：可用 $okCount 个，异常 $failCount 个"
        }
    }

    fun runDirectorySearch(page: Int = 1, append: Boolean = false) {
        if (isLoading || isLoadingMore) return
        val keyword = query.trim()
        val chosenServer = servers.firstOrNull { it.id == selectedSourceId }
        val chosenSource = sources.firstOrNull { it.id == selectedSourceId } ?: sources.firstOrNull()
        if (aggregateSearch) {
            if (sources.isEmpty()) {
                statusIsError = true
                statusMessage = "还没有可聚合的视频接口；请先添加 JSON 目录或 CMS 接口。"
                return
            }
        } else if (chosenServer == null && chosenSource == null) {
            statusIsError = true
            statusMessage = "还没有可用的搜索来源；请在「接口管理」添加接口或在「我的」连接媒体服务器。"
            return
        }
        val now = System.currentTimeMillis()
        val searchSources = if (aggregateSearch) {
            sources.filter { source ->
                val status = sourceStatuses.firstOrNull { it.sourceId == source.id }
                status == null || status.cooldownUntil <= now
            }
        } else emptyList()
        if (aggregateSearch && searchSources.isEmpty()) {
            statusIsError = true
            statusMessage = "所有接口都在冷却中；可在「接口管理」手动测试，或稍后再试。"
            return
        }
        if (append && page <= 1) return
        if (append) isLoadingMore = true else isLoading = true
        statusIsError = false
        statusMessage = when {
            aggregateSearch -> "正在聚合 ${searchSources.size} 个视频接口${if (keyword.isBlank()) "的最新内容" else "搜索「$keyword」"}…"
            chosenServer != null -> "正在搜索 ${chosenServer.name}…"
            else -> "正在请求 ${chosenSource?.name.orEmpty()}…"
        }
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    if (aggregateSearch) {
                        val batches = searchVideoSources(searchSources, keyword, page)
                        val now = System.currentTimeMillis()
                        val previousStatuses = sourceStatuses.associateBy { it.sourceId }
                        val updatedStatuses = batches.map { batch ->
                            val previous = previousStatuses[batch.source.id]
                            val streak = if (batch.ok) 0 else ((previous?.failureStreak ?: 0) + 1).coerceAtMost(999)
                            VideoCenterStore.SourceStatus(
                                sourceId = batch.source.id,
                                ok = batch.ok,
                                message = batch.error.orEmpty().take(160),
                                checkedAt = now,
                                itemCount = batch.entries.size,
                                latencyMs = batch.latencyMs.toInt().coerceIn(0, 120_000),
                                failureStreak = streak,
                                cooldownUntil = if (batch.ok) 0L else now + (30_000L * streak).coerceAtMost(300_000L),
                            )
                        }
                        var latest = sourceStatuses
                        updatedStatuses.forEach { latest = VideoCenterStore.saveSourceStatus(context, it) }
                        Triple(batches, updatedStatuses, latest)
                    } else {
                        val entries = if (chosenServer != null) {
                            val token = SecureVaultStore.get(context, "video_server_key_${chosenServer.id}").orEmpty()
                            fetchServerEntries(context, chosenServer, token, keyword, page)
                        } else {
                            fetchVideoEntries(chosenSource!!, keyword, page)
                        }
                        Triple(entries, emptyList<VideoCenterStore.SourceStatus>(), sourceStatuses)
                    }
                }
            }
            isLoading = false
            isLoadingMore = false
            outcome.onSuccess { (payload, statusUpdates, latestStatuses) ->
                sourceStatuses = latestStatuses
                var pageItemCount = 0
                val fetched = if (aggregateSearch) {
                    @Suppress("UNCHECKED_CAST")
                    val batches = payload as List<VideoSourceSearchResult>
                    val okBatches = batches.filter { it.ok }
                    val merged = mergeVideoSearchEntries(okBatches.flatMap { it.entries }, keyword)
                    val failed = batches.filterNot { it.ok }
                    pageItemCount = batches.sumOf { it.entries.size }
                    resultSourceName = "聚合 ${okBatches.size}/${batches.size} 个接口"
                    statusIsError = okBatches.isEmpty()
                    statusMessage = buildString {
                        append("聚合返回 ${merged.size} 条内容")
                        if (okBatches.isNotEmpty()) append("，可用 ${okBatches.size} 个接口")
                        if (failed.isNotEmpty()) append("，失败 ${failed.joinToString("、") { it.source.name }}")
                        val skipped = sources.size - batches.size
                        if (skipped > 0) append("，冷却跳过 $skipped 个")
                    }
                    merged
                } else {
                    @Suppress("UNCHECKED_CAST")
                    val entries = payload as List<VideoEntry>
                    pageItemCount = entries.size
                    resultSourceName = chosenServer?.name ?: chosenSource?.name.orEmpty()
                    statusIsError = entries.isEmpty()
                    statusMessage = if (entries.isEmpty()) "请求成功，但没有匹配结果。" else "已获取 ${entries.size} 条结果。"
                    entries
                }
                val previousCount = results.size
                val combined = if (append) mergeVideoSearchEntries(results + fetched, keyword) else fetched
                results = combined
                resultPage = page
                hasMoreResults = pageItemCount >= 20 && (!append || combined.size > previousCount)
                if (statusUpdates.isNotEmpty()) {
                    statusIsError = statusUpdates.all { !it.ok }
                    if (statusIsError) statusMessage = "聚合请求失败：${statusUpdates.firstOrNull { it.message.isNotBlank() }?.message.orEmpty()}"
                }
            }.onFailure { error ->
                statusIsError = true
                statusMessage = "搜索失败：${error.message ?: "请检查接口地址和权限"}"
            }
        }
    }

    fun toggleFavorite(entry: VideoEntry) {
        scope.launch {
            val result = runCatching {
                videoStoreMutex.withLock {
                    withContext(Dispatchers.IO) { VideoCenterStore.toggleFavorite(context, entry) }
                }
            }
            result.onSuccess { updated ->
                favorites = updated
                statusIsError = false
                statusMessage = if (updated.any { it.url == entry.url }) "已加入收藏与稍后观看" else "已从收藏与稍后观看移除"
            }.onFailure { error ->
                statusIsError = true
                statusMessage = "更新收藏失败：${error.message ?: "本地存储不可用"}"
            }
        }
    }

    fun refreshDownloads() {
        if (refreshingDownloads) return
        refreshingDownloads = true
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val refreshed = refreshVideoDownloads(context)
                    refreshed to if (refreshed.imported.isNotEmpty()) VideoCenterStore.localLibrary(context) else null
                }
            }
            result.onSuccess { (refreshed, updatedLibrary) ->
                downloadTasks = refreshed.tasks
                offlineCacheBytes = refreshed.offlineCacheBytes
                if (updatedLibrary != null) localLibrary = updatedLibrary
                statusIsError = false
                statusMessage = if (refreshed.imported.isEmpty()) {
                    "离线任务已刷新：${refreshed.tasks.size} 个任务。"
                } else {
                    "离线任务已刷新：${refreshed.tasks.size} 个任务，${refreshed.imported.size} 个已完成文件加入本地片库。"
                }
            }.onFailure { error ->
                statusIsError = true
                statusMessage = "刷新离线任务失败：${error.message ?: "系统下载服务不可用"}"
            }
            refreshingDownloads = false
        }
    }

    fun pauseAllOfflineDownloads() {
        scope.launch {
            withContext(Dispatchers.IO) { VideoOfflineDownloads.pauseAll(context) }
            val refreshed = withContext(Dispatchers.IO) { refreshVideoDownloads(context) }
            downloadTasks = refreshed.tasks
            offlineCacheBytes = refreshed.offlineCacheBytes
            statusIsError = false
            statusMessage = "已暂停全部 HLS/DASH 清单缓存；单文件下载不受影响。"
        }
    }

    fun resumeAllOfflineDownloads() {
        scope.launch {
            withContext(Dispatchers.IO) { VideoOfflineDownloads.resumeAll(context) }
            delay(600L)
            val refreshed = withContext(Dispatchers.IO) { refreshVideoDownloads(context) }
            downloadTasks = refreshed.tasks
            offlineCacheBytes = refreshed.offlineCacheBytes
            statusIsError = false
            statusMessage = "已继续全部 HLS/DASH 清单缓存。"
        }
    }

    fun clearFinishedDownloads() {
        scope.launch {
            val refreshed = withContext(Dispatchers.IO) {
                clearFinishedVideoDownloads(context)
                refreshVideoDownloads(context)
            }
            downloadTasks = refreshed.tasks
            offlineCacheBytes = refreshed.offlineCacheBytes
            statusIsError = false
            statusMessage = "已清理完成/失败任务；HLS/DASH 缓存已删除，单文件仍保留在 Download/清风工具箱/video。"
        }
    }

    fun playDownloaded(task: VideoDownloadTask) {
        if (task.kind == VideoDownloadTask.KIND_OFFLINE && task.offlineId.isNotBlank()) {
            play(
                VideoEntry(
                    id = "offline:${task.offlineId}",
                    title = task.title,
                    url = "${VideoOfflineDownloads.SCHEME}${task.offlineId}",
                    description = "HLS/DASH 离线缓存 · ${task.relativePath}".take(900),
                    local = true,
                    sourceId = "offline",
                    sourceLabel = "离线缓存",
                )
            )
            return
        }
        if (!task.localUri.startsWith("content:")) {
            statusIsError = true
            statusMessage = "这个离线任务还没有可播放的本地文件；请先刷新下载状态。"
            return
        }
        play(
            VideoEntry(
                id = "download:${task.downloadId}",
                title = task.title,
                url = task.localUri,
                description = "离线下载 · ${task.relativePath}".take(900),
                local = true,
                sourceId = "local",
                sourceLabel = "离线下载",
            )
        )
    }

    LaunchedEffect(selectedTab, storeReady) {
        if (!storeReady || selectedTab != VideoTab.LOCAL) return@LaunchedEffect
        // Keep the queue live while the local tab is open. The loop exits as soon as no
        // task is active, so an idle queue does not wake the DownloadManager every 2 s.
        while (
            downloadTasks.any {
                it.state == VideoDownloadTask.STATE_PENDING ||
                    it.state == VideoDownloadTask.STATE_RUNNING ||
                    it.state == VideoDownloadTask.STATE_PAUSED
            }
        ) {
            refreshDownloads()
            delay(2_000L)
        }
    }

    fun saveCurrentProgress(afterSaved: (() -> Unit)? = null) {        val entry = currentEntry
        if (entry == null) {
            afterSaved?.invoke()
            return
        }
        // Snapshot the player values before dispatching. The JSON-backed store must not run
        // on the UI thread, and navigation to another item must wait for this write to finish
        // so the old item's recent record cannot overtake the new item's record.
        val progressEntry = entry.copy(
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it > 0L } ?: entry.durationMs,
        )
        scope.launch {
            val snapshots = runCatching {
                videoStoreMutex.withLock {
                    withContext(Dispatchers.IO) {
                        VideoCenterStore.updateProgress(context, progressEntry)
                        VideoCenterStore.recent(context) to if (entry.local) VideoCenterStore.localLibrary(context) else null
                    }
                }
            }
            snapshots.onSuccess { value ->
                recents = value.first
                value.second?.let { localLibrary = it }
            }
            // Run the requested navigation/queue action only after the persistence attempt.
            // Apply any failure feedback afterward so play(next) cannot immediately erase it.
            afterSaved?.invoke()
            snapshots.onFailure { error ->
                statusIsError = true
                statusMessage = "保存播放进度失败：${error.message ?: "请稍后重试"}"
            }
        }
    }

    var subtitleImporting by remember { mutableStateOf(false) }

    fun applyExternalSubtitle(uri: Uri) {
        val selectedEntry = currentEntry ?: return
        if (subtitleImporting) return
        val position = player.currentPosition.coerceAtLeast(0L)
        val resumePlaybackAfterSubtitleSwap = player.playWhenReady
        subtitleImporting = true
        statusIsError = false
        statusMessage = "正在读取并校验外挂字幕…"
        scope.launch {
            try {
                // SAF providers may be slow or remote. Normalize encoding and copy to a bounded
                // app cache on IO before replacing the current MediaItem.
                val imported = withContext(Dispatchers.IO) {
                    SubtitleFileImporter.import(context, uri)
                }
                // Do not attach a late subtitle selection to a different item if the user changed
                // videos while the document provider was still reading.
                if (currentEntry?.url != selectedEntry.url) return@launch
                val mime = when (imported.format) {
                    "vtt" -> MimeTypes.TEXT_VTT
                    "ass", "ssa" -> "text/x-ssa"
                    else -> MimeTypes.APPLICATION_SUBRIP
                }
                val subtitleUri = Uri.fromFile(imported.file)
                val subtitle = MediaItem.SubtitleConfiguration.Builder(subtitleUri)
                    .setMimeType(mime)
                    .setLanguage("und")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                // Subtitle disable/override settings belong to the Player, so explicitly restore
                // text-track selection before attaching a new external subtitle configuration.
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .build()
                val item = MediaItem.Builder()
                    .setUri(Uri.parse(selectedEntry.url))
                    .setSubtitleConfigurations(listOf(subtitle))
                    .build()
                val headers = runCatching {
                    parseHeaderMap(headersForVideo(context, sources, servers, selectedEntry))
                }.getOrDefault(emptyMap())
                if (!selectedEntry.local && headers.isNotEmpty()) {
                    val factory = DefaultDataSource.Factory(
                        context,
                        DefaultHttpDataSource.Factory().setDefaultRequestProperties(headers),
                    )
                    player.setMediaSource(DefaultMediaSourceFactory(factory).createMediaSource(item), position)
                } else {
                    player.setMediaItem(item, position)
                }
                player.prepare()
                // Replacing the MediaItem for subtitles must not unexpectedly resume a paused video.
                player.playWhenReady = resumePlaybackAfterSubtitleSwap
                statusIsError = false
                statusMessage = "已加载外挂字幕：${imported.format.uppercase()}（${imported.file.length() / 1024} KiB，已统一为 UTF-8）"
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                statusIsError = true
                statusMessage = "字幕导入失败：${failure.message ?: "格式或编码不受支持"}"
            } finally {
                subtitleImporting = false
            }
        }
    }

    val localVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val persistPermission = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            scope.launch {
                // Some document providers perform IPC while resolving the display name.
                // Keep even that metadata lookup off the main thread on large/remote providers.
                val name = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        }
                    }.getOrNull().orEmpty().ifBlank { uri.lastPathSegment?.substringAfterLast('/') ?: "本地视频" }
                }
                val entry = VideoEntry(id = uri.toString(), title = name, url = uri.toString(), local = true, sourceId = "local", sourceLabel = "本地文件")
                val savedLibrary = runCatching {
                    videoStoreMutex.withLock {
                        withContext(Dispatchers.IO) { VideoCenterStore.addLocalMedia(context, entry) }
                    }
                }
                savedLibrary.onSuccess { updated ->
                    localLibrary = updated
                    statusIsError = false
                    statusMessage = if (persistPermission.isSuccess) "已加入本地媒体库；播放进度独立记录" else "视频已加入本地媒体库，但系统未授予持久文件权限，重启后可能需要重新选择文件。"
                    play(entry)
                }.onFailure { failure ->
                    statusIsError = true
                    statusMessage = "无法保存本地媒体条目：${failure.message.orEmpty()}"
                }
            }
        }
    }

    val exportOvpLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            scope.launch {
                val exported = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = buildVideoOvpPackage(sources, servers, posterDensity)
                        context.contentResolver.openOutputStream(uri, "w")?.use { output -> output.write(bytes) }
                            ?: error("无法打开目标文件进行写入")
                        bytes.size
                    }
                }
                exported.onSuccess { size -> statusIsError = false; statusMessage = "配置包已导出（${size / 1024} KiB）。已剥离 API Key 和请求头。" }
                    .onFailure { error -> statusIsError = true; statusMessage = "导出失败：${error.message ?: "无法写入文件"}" }
            }
        }
    }

    val importOvpLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { readBounded(it, 10 * 1024 * 1024) }
                            ?: error("无法读取所选文件")
                        val displayName = runCatching {
                            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                                if (cursor.moveToFirst()) cursor.getString(0) else null
                            }
                        }.getOrNull().orEmpty().ifBlank { "本地导入配置" }
                        readVideoImportPayload(context, bytes, displayName)
                    }
                }
                imported.onSuccess { payload ->
                    pendingImport = payload
                    showImportPreview = true
                    statusIsError = false
                    statusMessage = "已读取本地视频源，请先检查导入预览。"
                }.onFailure { error ->
                    statusIsError = true
                    statusMessage = "导入文件无法解析：${error.message ?: "格式不正确"}"
                }
            }
        }
    }

    if (showImportPreview && pendingImport != null) {
        VideoThemeScope(cinemaDark) {
        val payload = pendingImport!!
        AlertDialog(
            onDismissRequest = { showImportPreview = false; pendingImport = null },
            title = {
                Text(
                    when {
                        payload.pythonScript != null -> "导入 Python 影视源预览"
                        payload.importKind == "list" -> "导入视频源预览"
                        else -> "导入配置预览"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(payload.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (payload.pythonScript != null) {
                        Text(
                            "将导入本地 Python 影视源「${payload.pythonFileName.ifBlank { payload.name }}」（${(payload.pythonScript.length + 1023) / 1024} KB），导入后会保存到本机脚本目录并设为主源。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "警告：Python 脚本具备执行与联网能力，运行时会加载并执行其中的代码。请只导入你信任的来源；仅用于你有权访问的公开内容。导入后可在「已保存的接口」中测试可用性或删除。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (payload.importKind == "list") {
                        Text(
                            "将导入 ${payload.sources.size} 个视频接口（JSON / CMS）：${payload.sources.take(6).joinToString("、") { it.name.take(24) }}${if (payload.sources.size > 6) " 等" else ""}。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val hosts = payload.sources.mapNotNull { runCatching { Uri.parse(it.endpoint).host?.lowercase() }.getOrNull() }.distinct()
                        Text("目标主机：${hosts.take(12).joinToString("、").ifBlank { "无有效网络目标" }}${if (hosts.size > 12) " 等 ${hosts.size} 个主机" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (payload.sources.any { it.endpoint.startsWith("http://", true) }) Text("注意：清单含未加密的 HTTP 目标。请只对可信的本机或家庭网络地址继续。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        Text("只保存声明式接口映射，不会执行配置内的脚本或请求头；请求头需要重新录入。导入后可在「已保存的接口」中测试可用性或删除。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("将合并 ${payload.sources.size} 个 JSON 目录源、${payload.servers.size} 个媒体服务器配置，并设置海报密度为「${payload.posterDensity}」。", style = MaterialTheme.typography.bodyMedium)
                        val targetUrls = payload.sources.map { it.endpoint } + payload.servers.map { it.baseUrl }
                        val targetHosts = targetUrls.mapNotNull { raw -> runCatching { Uri.parse(raw).host?.lowercase() }.getOrNull() }.distinct()
                        Text("配置目标主机：${targetHosts.take(12).joinToString("、").ifBlank { "无有效网络目标" }}${if (targetHosts.size > 12) " 等 ${targetHosts.size} 个主机" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (targetUrls.any { it.startsWith("http://", true) }) Text("注意：此配置含未加密的局域网 HTTP 目标。请只对可信的本机或家庭网络地址继续。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        Text("导入前会保存当前配置快照。OVP 导出使用保守查询参数白名单、去除 URL 用户信息并剥离请求头；公开 HTTP 地址会被拒绝。导入时不会自动请求上述主机，服务器凭据需重新录入。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("安全提示：当前 OVP v1 尚无数字签名信任验证，来源主机显示仅供核对，不能把未知配置视为可信。此客户端只接受声明式 JSON 字段映射，不会执行配置内的 JavaScript 或脚本。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val importPayload = pendingImport
                    val pyScript = importPayload?.pythonScript
                    if (importPayload != null && pyScript != null) {
                        val scriptName = importPayload.pythonFileName.ifBlank { importPayload.name }
                        val scriptText: String = pyScript
                        showImportPreview = false
                        pendingImport = null
                        statusIsError = false
                        statusMessage = "正在导入本地 Python 视频源「$scriptName」…"
                        scope.launch {
                            VideoCloudSources.importLocalScript(context, scriptName, scriptText)
                                .onSuccess { cloud ->
                                    sources = mergeCloudSource(context, sources)
                                    cloudCatalog = runCatching { VideoCloudSources.loadCatalog(context) }.getOrNull()
                                    statusIsError = false
                                    statusMessage = "已导入本地 Python 视频源「${cloud.name}」并设为主源；可在「已保存的接口」中测试或删除。"
                                }
                                .onFailure { error ->
                                    statusIsError = true
                                    statusMessage = "导入 Python 视频源失败：${error.message ?: "格式不正确"}"
                                }
                        }
                    } else if (importPayload != null) {
                        VideoCenterStore.saveImportRollback(context, sources, servers)
                        val cloudSources = sources.filter { VideoCloudSources.isCloudSource(it) }
                        val mergedUser = sources.filterNot { VideoCloudSources.isCloudSource(it) }.toMutableList()
                        var addedSources = 0
                        var updatedSources = 0
                        var skippedSources = 0
                        importPayload.sources
                            .filterNot { VideoCloudSources.isCloudSource(it) || it.endpoint.isBlank() }
                            .forEach { incoming ->
                                val incomingKey = incoming.endpoint.trimEnd('/').lowercase()
                                val index = mergedUser.indexOfFirst {
                                    it.id == incoming.id || it.endpoint.trimEnd('/').lowercase() == incomingKey
                                }
                                if (index >= 0) {
                                    mergedUser[index] = incoming.copy(id = mergedUser[index].id, headersJson = "{}")
                                    updatedSources++
                                } else if (mergedUser.size < 30) {
                                    mergedUser.add(incoming.copy(headersJson = "{}"))
                                    addedSources++
                                } else {
                                    skippedSources++
                                }
                            }
                        val mergedSources = (mergedUser + cloudSources).distinctBy { it.id }
                        val mergedServers = servers.toMutableList()
                        var skippedServers = 0
                        importPayload.servers.forEach { incoming ->
                            val index = mergedServers.indexOfFirst { it.id == incoming.id }
                            if (index >= 0) mergedServers[index] = incoming
                            else if (mergedServers.size < 20) mergedServers.add(incoming)
                            else skippedServers++
                            // Never silently reuse a locally stored token when an imported profile reuses the same ID.
                            SecureVaultStore.remove(context, "video_server_key_${incoming.id}")
                        }
                        sources = mergeCloudSource(context, mergedSources)
                        servers = mergedServers
                        persistUserSources(context, sources)
                        VideoCenterStore.saveServers(context, servers)
                        posterDensity = importPayload.posterDensity
                        VideoCenterStore.setPosterDensity(context, posterDensity)
                        statusIsError = false
                        statusMessage = if (importPayload.importKind == "list") {
                            "已导入视频源：新增 $addedSources 个、更新 $updatedSources 个（本机用户接口 ${mergedUser.size}/30）" +
                                (if (skippedSources > 0) "，$skippedSources 个因超过 30 个上限未加入" else "") +
                                "；可在「已保存的接口」中测试或删除。"
                        } else {
                            "已导入配置：新增 $addedSources 个、更新 $updatedSources 个目录源（本机用户接口 ${mergedUser.size}/30）" +
                                (if (skippedSources > 0) "，$skippedSources 个因超过 30 个上限未加入" else "") +
                                "；服务器 ${mergedServers.size} 个、海报密度已应用。服务器密钥需重新配置。" +
                                (if (skippedServers > 0) "（${skippedServers} 个服务器超过 20 个上限未加入）" else "")
                        }
                    }
                    if (pyScript == null) {
                        showImportPreview = false
                        pendingImport = null
                    }
                }) { Text(if (payload.pythonScript != null) "导入并启用" else "确认导入") }
            },
            dismissButton = { TextButton(onClick = { showImportPreview = false; pendingImport = null }) { Text("取消") } },
        )
        }
    }

    if (showServerEditor) {
        VideoThemeScope(cinemaDark) {
        VideoServerEditorDialog(
            initial = serverToEdit,
            existingToken = serverToEdit?.let { SecureVaultStore.get(context, "video_server_key_${it.id}").orEmpty() }.orEmpty(),
            onDismiss = { showServerEditor = false; serverToEdit = null },
            onSave = { server, token ->
                SecureVaultStore.put(context, "video_server_key_${server.id}", token.trim())
                val updated = if (servers.any { it.id == server.id }) servers.map { if (it.id == server.id) server else it } else (servers + server).take(20)
                servers = updated
                VideoCenterStore.saveServers(context, updated)
                showServerEditor = false
                serverToEdit = null
                statusIsError = false
                statusMessage = "服务器「${server.name}」已保存在本机，正在执行连接测试。"
                scope.launch {
                    val test = withContext(Dispatchers.IO) { runCatching { fetchServerEntries(context, server, token.trim(), "").take(1) } }
                    test.onSuccess { statusMessage = "连接测试成功：${server.name} 可访问。"; statusIsError = false }
                        .onFailure { statusMessage = "已保存，但连接测试失败：${it.message ?: "请检查 URL 和 API Key"}"; statusIsError = true }
                }
            },
        )
        }
    }

    if (serverToDelete != null) {
        VideoThemeScope(cinemaDark) {
        AlertDialog(
            onDismissRequest = { serverToDelete = null },
            title = { Text("移除媒体服务器？") },
            text = { Text("将移除本机的「${serverToDelete?.name}」连接与保存的本机令牌，不会删除服务器上的媒体内容。") },
            confirmButton = {
                TextButton(onClick = {
                    serverToDelete?.let { SecureVaultStore.remove(context, "video_server_key_${it.id}") }
                    servers = servers.filterNot { it.id == serverToDelete?.id }
                    VideoCenterStore.saveServers(context, servers)
                    serverToDelete = null
                }) { Text("移除") }
            },
            dismissButton = { TextButton(onClick = { serverToDelete = null }) { Text("取消") } },
        )
        }
    }

    if (showTmdbKeyDialog) {
        LaunchedEffect(showTmdbKeyDialog) {
            if (showTmdbKeyDialog && tmdbKeyDraft.isBlank()) tmdbKeyDraft = SecureVaultStore.get(context, "video_tmdb_v3_key").orEmpty()
        }
        VideoThemeScope(cinemaDark) {
        AlertDialog(
            onDismissRequest = { showTmdbKeyDialog = false },
            title = { Text("TMDB 元数据配置") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("填入你自己申请的 TMDB v3 API Key。Key 仅存储在本机加密保险库；也可不填，继续使用 TVMaze 的公开剧集资料。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MochiTextField(
                        value = tmdbKeyDraft,
                        onValueChange = { tmdbKeyDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "TMDB v3 API Key",
                        singleLine = true,
                        secure = true,
                    )
                    Text("署名要求：此产品使用 TMDB API，但未获得 TMDB 的认可或认证。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (tmdbKeyDraft.isBlank()) SecureVaultStore.remove(context, "video_tmdb_v3_key")
                    else SecureVaultStore.put(context, "video_tmdb_v3_key", tmdbKeyDraft.trim())
                    showTmdbKeyDialog = false
                    statusIsError = false
                    statusMessage = if (tmdbKeyDraft.isBlank()) "已清除本机 TMDB Key。" else "TMDB Key 已加密保存在本机。"
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showTmdbKeyDialog = false }) { Text("取消") } },
        )
        }
    }

    if (selectedMetadata != null) {
        VideoThemeScope(cinemaDark) {
        val hit = selectedMetadata!!
        AlertDialog(
            onDismissRequest = { selectedMetadata = null },
            title = { Text(hit.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(listOf(hit.year, hit.provider, hit.rating?.let { "评分 ${String.format(java.util.Locale.ROOT, "%.1f", it)}" }.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(hit.overview.ifBlank { "当前来源没有提供简介。" }, style = MaterialTheme.typography.bodyMedium)
                    if (hit.id.startsWith("archive:")) {
                        Text("来源：Internet Archive。该项目由平台记录为公版 / Creative Commons 许可；上传者填写的许可信息不等于法律认证，请自行核对条目详情。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (hit.licenseUrl.isNotBlank()) Text("许可：${hit.licenseUrl}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    } else {
                        Text("这是公开元数据，不包含视频流。请通过自己的 Jellyfin / Emby / Plex 媒体库或已获授权的目录接口播放。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                if (hit.id.startsWith("archive:")) {
                    TextButton(onClick = {
                        selectedMetadata = null
                        isLoading = true
                        statusIsError = false
                        statusMessage = "正在确认许可并查找可播放文件…"
                        scope.launch {
                            val fetched = withContext(Dispatchers.IO) { runCatching { fetchArchiveVideo(hit.id.removePrefix("archive:")) } }
                            isLoading = false
                            fetched.onSuccess { entry -> play(entry); statusMessage = "已打开 Internet Archive 公开许可标注影片。"; statusIsError = false }
                                .onFailure { error -> statusIsError = true; statusMessage = "无法播放此条目：${error.message ?: "没有可用的 MP4 文件或许可不明确"}" }
                        }
                    }) { Text("校验许可并播放") }
                } else {
                    TextButton(onClick = { query = hit.title; selectedMetadata = null; discoveryMode = "目录源"; selectedTab = VideoTab.SEARCH }) { Text("按片名搜索我的来源") }
                }
            },
            dismissButton = { TextButton(onClick = { selectedMetadata = null }) { Text("关闭") } },
        )
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            applyExternalSubtitle(uri)
        }
    }

    // 返回键层级：全屏/小窗/播放页 → 收藏子视图 → 子标签父级（接口/服务器→我的，其余→首页）→ 离开视频中心。
    val videoParentTab: VideoTab? = when (selectedTab) {
        VideoTab.RECENT -> null
        VideoTab.PROFILE, VideoTab.LOCAL, VideoTab.ONLINE, VideoTab.SEARCH, VideoTab.CINEMA -> VideoTab.RECENT
        VideoTab.SOURCES, VideoTab.SERVERS -> VideoTab.PROFILE
    }
    BackHandler(enabled = currentEntry != null || isFullscreen || videoFloatingWindow || showFavorites || videoParentTab != null) {
        when {
            isFullscreen -> isFullscreen = false
            videoFloatingWindow -> videoFloatingWindow = false
            currentEntry != null -> saveCurrentProgress {
                player.pause()
                currentEntry = null
                isFullscreen = false
                videoFloatingWindow = false
            }
            showFavorites -> showFavorites = false
            videoParentTab != null -> selectedTab = videoParentTab
        }
    }

    sourceInfoToShow?.let { source ->
        VideoThemeScope(cinemaDark) {
            VideoApiInfoDialog(
                source = source,
                status = sourceStatuses.firstOrNull { it.sourceId == source.id },
                onDismiss = { sourceInfoToShow = null },
                onUse = { sourceInfoToShow = null; useSource(source) },
                onTest = { sourceInfoToShow = null; testInterface(source, false) },
            )
        }
    }

    cmsDetailEntry?.let { series ->
        VideoThemeScope(cinemaDark) {
            VideoCmsDetailDialog(
                entry = series,
                onDismiss = { cmsDetailEntry = null },
                onPlay = { line, episode -> playCmsEpisode(series, line, episode) },
                onVerticalPlay = { line, episode ->
                    cmsDetailEntry = null
                    val allLines = series.cmsLines.ifEmpty { listOf(line) }
                    val activeLine = allLines.indexOfFirst { it.name == line.name }.coerceAtLeast(0)
                    val startIndex = line.episodes.indexOfFirst { it.url == episode.url }.coerceAtLeast(0)
                    // Carry every line so the vertical page can switch source without a reload.
                    val payload = encodeShortDramaPlaylist(allLines, activeLine)
                    val titleToken = encodeShortDramaTitle(series.cmsSeriesTitle.ifBlank { series.title })
                    navController.navigate(
                        "${com.toolbox.allinone.ui.QfRoutes.SHORT_DRAMA_PLAY}?payload=$payload&title=$titleToken&index=$startIndex"
                    ) { launchSingleTop = true }
                },
            )
        }
    }

    if (showDlnaCast) {
        VideoThemeScope(cinemaDark) {
            val target = currentEntry
            DlnaCastSheet(
                videoUrl = target?.url.orEmpty(),
                title = target?.title.orEmpty(),
                onDismiss = { showDlnaCast = false },
            )
        }
    }

    if (showSourceImporter) {
        VideoThemeScope(cinemaDark) {
            VideoSourceImportSheet(
                onDismiss = { showSourceImporter = false },
                onImportPython = { name, text ->
                    showSourceImporter = false
                    pendingImport = VideoImportPayload(
                        name = name,
                        sources = emptyList(),
                        pythonScript = text,
                        pythonFileName = name,
                        importKind = "python",
                    )
                    showImportPreview = true
                },
                onImportBulkText = { text ->
                    showSourceImporter = false
                    bulkInitialText = text
                    showBulkImport = true
                },
                onPickLocalFile = {
                    showSourceImporter = false
                    importOvpLauncher.launch(arrayOf("*/*"))
                },
            )
        }
    }

    if (showBulkImport) {
        VideoThemeScope(cinemaDark) {
            val cloudSources = sources.filter { VideoCloudSources.isCloudSource(it) }
            val userSources = sources.filterNot { VideoCloudSources.isCloudSource(it) }
            VideoApiBulkImportDialog(
                initialRaw = bulkInitialText,
                existingEndpoints = sources.map { it.endpoint }.toSet(),
                maxNew = (30 - userSources.size).coerceAtLeast(0),
                onDismiss = { showBulkImport = false; bulkInitialText = "" },
                onImportPython = { name, text ->
                    showBulkImport = false
                    pendingImport = VideoImportPayload(
                        name = name,
                        sources = emptyList(),
                        pythonScript = text,
                        pythonFileName = name,
                        importKind = "python",
                    )
                    showImportPreview = true
                },
                onImport = { imported ->
                    val mergedUser = (userSources + imported)
                        .distinctBy { it.endpoint.trimEnd('/').lowercase() }
                        .take(30)
                    val merged = (mergedUser + cloudSources).distinctBy { it.id }
                    sources = merged
                    persistUserSources(context, sources)
                    imported.forEach { source -> sourceStatuses = VideoCenterStore.removeSourceStatus(context, source.id) }
                    if (selectedSourceId.isBlank()) selectedSourceId = mergedUser.firstOrNull()?.id ?: merged.firstOrNull()?.id.orEmpty()
                    showBulkImport = false
                    bulkInitialText = ""
                    statusIsError = false
                    statusMessage = "已批量导入 ${imported.size} 个视频接口（本机共 ${mergedUser.size} 个用户接口）；可在首页查看类型、地址与测试状态。"
                },
            )
        }
    }

    if (showSourceEditor) {
        VideoThemeScope(cinemaDark) {
        VideoSourceEditorDialog(
            initial = sourceToEdit,
            onDismiss = { showSourceEditor = false; sourceToEdit = null },
            onSave = { source ->
                val cloudSources = sources.filter { VideoCloudSources.isCloudSource(it) }
                val userSources = sources.filterNot { VideoCloudSources.isCloudSource(it) }
                val isUpdate = userSources.any { it.id == source.id }
                if (!isUpdate && userSources.size >= 30) {
                    statusIsError = true
                    statusMessage = "本机视频接口已达 30 个上限，请先删除不用的接口再添加；云端影视源不占这个名额。"
                } else {
                    val updatedUser = if (isUpdate) userSources.map { if (it.id == source.id) source else it }
                    else userSources + source
                    val updated = (updatedUser + cloudSources).distinctBy { it.id }
                    sources = updated
                    persistUserSources(context, sources)
                    sourceStatuses = VideoCenterStore.removeSourceStatus(context, source.id)
                    if (selectedSourceId.isBlank()) selectedSourceId = source.id
                    statusIsError = false
                    statusMessage = if (isUpdate) "接口「${source.name}」已更新到本机。" else "接口「${source.name}」已保存到本机。"
                }
                showSourceEditor = false
                sourceToEdit = null
            }
        )
        }
    }
    if (sourceToDelete != null) {
        VideoThemeScope(cinemaDark) {
        AlertDialog(
            onDismissRequest = { sourceToDelete = null },
            title = { Text("删除视频接口？") },
            text = {
                val isCloud = VideoCloudSources.isCloudSource(sourceToDelete)
                Text(
                    if (isCloud) "将删除本机保存的「${sourceToDelete?.name}」脚本与来源记录；云端仓库不受影响，可重新获取。"
                    else "将移除「${sourceToDelete?.name}」的本地配置，不会删除视频文件。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val deleting = sourceToDelete
                    if (deleting != null && VideoCloudSources.isCloudSource(deleting)) {
                        val cloudId = VideoCloudSources.cloudIdFromSource(deleting).orEmpty()
                        VideoCloudSources.installedCloud(context, cloudId)?.let { cloud ->
                            VideoCloudSources.removeInstalled(context, cloud)
                        }
                        sources = mergeCloudSource(context, sources.filterNot { it.id == deleting.id })
                    } else {
                        deleting?.let {
                            SecureVaultStore.remove(context, "video_source_headers_${it.id}")
                            SecureVaultStore.remove(context, "video_source_endpoint_${it.id}")
                        }
                        sources = sources.filterNot { it.id == deleting?.id }
                        persistUserSources(context, sources)
                    }
                    deleting?.let { sourceStatuses = VideoCenterStore.removeSourceStatus(context, it.id) }
                    if (selectedSourceId == deleting?.id) selectedSourceId = sources.firstOrNull()?.id.orEmpty()
                    sourceToDelete = null
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { sourceToDelete = null }) { Text("取消") } },
        )
        }
    }

    if (showVideoSourcePicker) {
        VideoSourcePromptDialog(
            onDismiss = { showVideoSourcePicker = false },
            onImported = {
                showVideoSourcePicker = false
                sources = mergeCloudSource(context, sources)
                scope.launch { cloudCatalog = runCatching { VideoCloudSources.loadCatalog(context) }.getOrNull() }
                statusIsError = false
                statusMessage = "云端影视源已获取；可在「接口管理 → 云端影视源」设为主源或切换，在搜索页输入片名即可搜索（9 个源随脚本更新）。"
            },
        )
    }
    cloudSourceToRemove?.let { removing ->
        VideoThemeScope(cinemaDark) {
            AlertDialog(
                onDismissRequest = { cloudSourceToRemove = null },
                title = { Text("移除云端影视源？") },
                text = { Text("将删除本机保存的「${removing.name}」脚本，不会影响云端仓库；下次仍可重新获取。") },
                confirmButton = {
                    TextButton(onClick = {
                        val wasActive = VideoCloudSources.isActive(context, removing)
                        VideoCloudSources.removeInstalled(context, removing)
                        sources = mergeCloudSource(context, sources)
                        val newActive = VideoCloudSources.activeMeta(context)
                        cloudSourceToRemove = null
                        statusIsError = false
                        statusMessage = when {
                            wasActive && newActive != null -> "已移除「${removing.name}」；主源已切换到「${newActive.name}」"
                            else -> "已移除云端影视源「${removing.name}」"
                        }
                    }) { Text("移除") }
                },
                dismissButton = { TextButton(onClick = { cloudSourceToRemove = null }) { Text("取消") } },
            )
        }
    }

    if (currentEntry != null && !videoFloatingWindow) {
        VideoThemeScope(cinemaDark) {
        VideoPlayerPage(
            entry = currentEntry!!,
            player = player,
            isFullscreen = isFullscreen,
            apiSource = sources.firstOrNull { it.id == currentEntry?.sourceId },
            onShowSourceInfo = {
                val source = sources.firstOrNull { it.id == currentEntry?.sourceId }
                if (source != null) sourceInfoToShow = source
                else {
                    statusIsError = true
                    statusMessage = "当前媒体没有绑定视频接口；可能来自直链或本地文件。"
                }
            },
            onShowEpisodes = {
                currentEntry?.takeIf { it.cmsLines.isNotEmpty() }?.let { cmsDetailEntry = it }
            },
            onCast = { showDlnaCast = true },
            onBack = { saveCurrentProgress { player.pause(); currentEntry = null; isFullscreen = false; videoFloatingWindow = false; showDlnaCast = false } },
            onToggleFullscreen = { isFullscreen = !isFullscreen },
            onEnterFloatingWindow = {
                if (isFullscreen) isFullscreen = false
                videoFloatingWindow = true
            },
            queuePositionLabel = playbackQueue.indexOfFirst { it.url == currentEntry?.url }
                .takeIf { it >= 0 }?.let { "队列 ${it + 1}/${playbackQueue.size}" }.orEmpty(),
            onPlayPrevious = {
                val index = playbackQueue.indexOfFirst { it.url == currentEntry?.url }
                saveCurrentProgress {
                    if (index > 0) {
                        play(playbackQueue[index - 1], queueOverride = playbackQueue)
                    } else {
                        statusIsError = false
                        statusMessage = "当前播放队列没有上一条视频。"
                    }
                }
            },
            onPlayNext = {
                val index = playbackQueue.indexOfFirst { it.url == currentEntry?.url }
                saveCurrentProgress {
                    if (index >= 0 && index + 1 < playbackQueue.size) {
                        play(playbackQueue[index + 1], queueOverride = playbackQueue)
                    } else {
                        statusIsError = false
                        statusMessage = "当前播放队列已到末尾。请回到媒体库或搜索结果重新建立队列。"
                    }
                }
            },
            onDownload = {
                val target = currentEntry
                if (target == null || target.local) {
                    statusIsError = true
                    statusMessage = "当前媒体不是可下载的在线视频直链。"
                } else {
                    scope.launch {
                        val headersJson = headersForVideo(context, sources, servers, target)
                        if (isManifestVideoUrl(target.url)) {
                            val result = runCatching {
                                VideoOfflineDownloads.enqueue(context, target, headersJson)
                            }
                            result.onSuccess { receipt ->
                                downloadTasks = withContext(Dispatchers.IO) {
                                    VideoDownloadStore.upsert(
                                        context,
                                        VideoDownloadTask(
                                            downloadId = receipt.downloadId,
                                            title = target.title,
                                            url = target.url,
                                            fileName = receipt.title,
                                            relativePath = receipt.relativePath,
                                            kind = VideoDownloadTask.KIND_OFFLINE,
                                            offlineId = receipt.offlineId,
                                        ),
                                    )
                                }
                                statusIsError = false
                                statusMessage = "已加入 HLS/DASH 离线缓存（任务 ${receipt.downloadId}）：${receipt.relativePath}。在“媒体库”刷新状态，完成后可直接播放。"
                            }.onFailure { error ->
                                statusIsError = true
                                statusMessage = error.message?.take(240) ?: "创建 HLS/DASH 离线缓存失败。"
                            }
                        } else {
                            val result = runCatching {
                                withContext(Dispatchers.IO) {
                                    enqueueVideoDownload(
                                        context = context,
                                        entry = target,
                                        headersJson = headersJson,
                                    )
                                }
                            }
                            result.onSuccess { receipt ->
                                downloadTasks = withContext(Dispatchers.IO) {
                                    VideoDownloadStore.upsert(
                                        context,
                                        VideoDownloadTask(
                                            downloadId = receipt.downloadId,
                                            title = target.title,
                                            url = target.url,
                                            fileName = receipt.fileName,
                                            relativePath = receipt.relativePath,
                                        ),
                                    )
                                }
                                statusIsError = false
                                statusMessage = "已加入离线队列（任务 ${receipt.downloadId}）：${receipt.relativePath}。在“媒体库”刷新状态，完成后会自动加入本地片库。"
                            }.onFailure { error ->
                                statusIsError = true
                                statusMessage = error.message?.take(240) ?: "创建视频下载任务失败。"
                            }
                        }
                    }
                }
            },
            statusMessage = statusMessage,
            statusIsError = statusIsError,
            onClearStatus = { statusMessage = ""; statusIsError = false },
            onPickSubtitle = { subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream")) },
        )
        }
        return
    }

    VideoThemeScope(cinemaDark) {
    // 与音乐模块一致：内容区占满全屏，顶栏与底部胶囊导航悬浮覆盖在内容之上，
    // 列表内容可滚动到胶囊背后（不再用 Scaffold 的 innerPadding 把内容截在导航上方）。
    val density = LocalDensity.current
    val statusBarTop = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navigationBarBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val contentTopPadding = statusBarTop + 74.dp
    val contentBottomPadding = navigationBarBottom + 96.dp
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    AnimatedContent(
        targetState = selectedTab,
        transitionSpec = {
            if (!motionEnabled) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val enterMs = (220 * motionScale).toInt().coerceAtLeast(1)
                val exitMs = (160 * motionScale).toInt().coerceAtLeast(1)
                (slideInHorizontally(
                    initialOffsetX = { width -> if (targetState.ordinal >= initialState.ordinal) width / 10 else -width / 10 },
                    animationSpec = tween(enterMs),
                ) + fadeIn(tween(enterMs)) + scaleIn(initialScale = 0.988f, animationSpec = tween(enterMs))) togetherWith
                    (slideOutHorizontally(
                        targetOffsetX = { width -> if (targetState.ordinal >= initialState.ordinal) -width / 16 else width / 16 },
                        animationSpec = tween(exitMs),
                    ) + fadeOut(tween((140 * motionScale).toInt().coerceAtLeast(1))) + scaleOut(targetScale = 0.996f, animationSpec = tween(exitMs)))
            }
        },
        label = "video_center_tab_transition",
        modifier = Modifier.fillMaxSize(),
    ) { tab ->
        if (!storeReady) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(14.dp))
                Text("正在载入本地影厅…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(5.dp))
                Text("正在读取播放记录、媒体库与接口配置", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else when (tab) {
                VideoTab.RECENT -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding, bottom = contentBottomPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            VideoHeroCard(
                                onOpenLocal = { selectedTab = VideoTab.LOCAL; localVideoPicker.launch(arrayOf("video/*")) },
                                onOpenOnline = { selectedTab = VideoTab.ONLINE },
                                onManageSources = { selectedTab = VideoTab.SOURCES },
                            )
                        }
                        item {
                            VideoApiHomeCard(
                                sources = sources,
                                statuses = sourceStatuses,
                                selectedSourceId = selectedSourceId,
                                testingSourceId = testingSourceId,
                                onManage = { selectedTab = VideoTab.SOURCES },
                                onAdd = { sourceToEdit = null; showSourceEditor = true },
                                onImport = { importOvpLauncher.launch(arrayOf("*/*")) },
                                onBulkImport = { showSourceImporter = true },
                                onUse = ::useSource,
                                onTest = { testInterface(it, false) },
                                onInfo = { sourceInfoToShow = it },
                            )
                        }
                        item {
                            VideoFeaturePanel(
                                eyebrow = "OPEN LICENSE LIBRARY",
                                title = "浏览公版与 Creative Commons 影片",
                                description = "无需先配置接口。目录来自 Internet Archive 公开 API；播放前会再次核验条目标注的许可和 MP4 文件。",
                                icon = Icons.Default.Movie,
                            ) {
                                Button(
                                    onClick = {
                                        selectedTab = VideoTab.SEARCH
                                        discoveryMode = "公版片库"
                                        query = ""
                                        results = emptyList()
                                        resultSourceName = ""
                                        isLoading = true
                                        statusIsError = false
                                        statusMessage = "正在加载公开许可标注的影片目录…"
                                        scope.launch {
                                            val fetched = withContext(Dispatchers.IO) { runCatching { fetchPublicDomainCatalog("") } }
                                            isLoading = false
                                            fetched.onSuccess { hits ->
                                                metadataResults = hits
                                                statusIsError = hits.isEmpty()
                                                statusMessage = if (hits.isEmpty()) "暂时没有返回可识别许可标注的影片，请稍后重试或搜索英文片名。" else "已载入 ${hits.size} 条公开许可标注记录；每条播放前都会再次检查许可。"
                                            }.onFailure { error ->
                                                statusIsError = true
                                                statusMessage = "公版片库暂不可用：${error.message ?: "请检查网络连接"}"
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp),
                                ) {
                                    Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(7.dp))
                                    Text("浏览公开许可片库")
                                }
                            }
                        }
                        item {
                            VideoFeaturePanel(
                                eyebrow = "CINEMA + IPTV",
                                title = "在线影视与直播",
                                description = "公版片库、自备 M3U 直播源与节目单统一收进影厅，不再单独占一个工具入口。",
                                icon = Icons.Default.LiveTv,
                            ) {
                                Button(
                                    onClick = { navController.navigateTyped(QfTypedRoute.OnlineCinema) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp),
                                ) {
                                    Icon(Icons.Default.LiveTv, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(7.dp))
                                    Text("打开在线影视")
                                }
                            }
                        }
                        item {
                            VideoMetricStrip(
                                firstLabel = "最近播放",
                                firstValue = recents.size.toString(),
                                secondLabel = "已配置接口",
                                secondValue = sources.size.toString(),
                                thirdLabel = "本地媒体",
                                thirdValue = localLibrary.size.toString(),
                            )
                        }
                        item {
                            SectionHeading("接着观看", "播放记录保存在本机") {
                                TextButton(onClick = { VideoCenterStore.clearRecent(context); recents = emptyList() }, enabled = recents.isNotEmpty()) { Text("清空") }
                            }
                        }
                        if (recents.isEmpty()) {
                            item { VideoEmptyState(title = "你的播放列表还空着", subtitle = "打开本地视频，或前往在线视频添加媒体直链。最近播放会自动出现在这里。", actionLabel = "添加本地视频", onAction = { localVideoPicker.launch(arrayOf("video/*")) }) }
                        } else {
                            items(recents.chunked(posterColumns), key = { row -> row.first().url }) { row ->
                                VideoPosterRow(
                                    entries = row,
                                    columnCount = posterColumns,
                                    onClick = ::play,
                                    favoriteUrls = favorites.map { it.url }.toSet(),
                                    onFavorite = ::toggleFavorite,
                                )
                            }
                        }
                    }
                }
                VideoTab.CINEMA -> {
                    com.toolbox.allinone.media.onlinecinema.OnlineCinemaScreen(
                        navController = navController,
                        embedded = true,
                        embeddedContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding, bottom = contentBottomPadding),
                    )
                }
                VideoTab.LOCAL -> {
                    val localEntries = localLibrary
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding, bottom = contentBottomPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            VideoFeatureBanner(
                                eyebrow = "LOCAL LIBRARY",
                                title = "把本地视频，变成私人影院",
                                subtitle = "本地媒体库独立于最近播放记录；只保存你通过系统选择器授权的 URI，不会扫描未授权目录。若系统权限失效，可重新选择文件。",
                                icon = Icons.Default.FolderOpen,
                                actionLabel = "选择视频文件",
                                onAction = { localVideoPicker.launch(arrayOf("video/*")) },
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = { selectedTab = VideoTab.ONLINE },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(7.dp))
                                Text("使用在线视频直链")
                            }
                        }
                        item {
                            VideoDownloadQueueSection(
                                tasks = downloadTasks,
                                refreshing = refreshingDownloads,
                                onRefresh = ::refreshDownloads,
                                onCancel = { task ->
                                    scope.launch {
                                        cancelVideoDownload(context, task)
                                        val refreshed = withContext(Dispatchers.IO) { refreshVideoDownloads(context) }
                                        downloadTasks = refreshed.tasks
                                        offlineCacheBytes = refreshed.offlineCacheBytes
                                        statusIsError = false
                                        statusMessage = "已取消下载：${task.title}"
                                    }
                                },
                                onRemove = { task ->
                                    scope.launch {
                                        forgetVideoDownload(context, task)
                                        val refreshed = withContext(Dispatchers.IO) { refreshVideoDownloads(context) }
                                        downloadTasks = refreshed.tasks
                                        offlineCacheBytes = refreshed.offlineCacheBytes
                                        statusIsError = false
                                        statusMessage = if (task.kind == VideoDownloadTask.KIND_OFFLINE) {
                                            "已移除离线缓存记录；应用私有缓存已清理。"
                                        } else {
                                            "已移除下载记录；已下载的文件仍保留在 Download/清风工具箱/video。"
                                        }
                                    }
                                },
                                onPlay = { task -> playDownloaded(task) },
                                onPauseAll = ::pauseAllOfflineDownloads,
                                onResumeAll = ::resumeAllOfflineDownloads,
                                offlineCacheBytes = offlineCacheBytes,
                                onClearFinished = ::clearFinishedDownloads,
                            )
                        }
                        item {
                            SectionHeading("本地媒体库", "${localEntries.size} 个已授权条目 · 最多保存 500 项") { }
                        }
                        if (localEntries.isEmpty()) {
                            item { VideoEmptyState("本地媒体库还是空的", "点上方按钮授权添加视频。媒体条目会独立保存，不会因为最近播放超过 20 项而消失。", actionLabel = "选择视频文件", onAction = { localVideoPicker.launch(arrayOf("video/*")) }) }
                        } else {
                            items(localEntries, key = { it.url }) { entry ->
                                VideoEntryCard(entry = entry, onClick = { play(entry) }, onRemove = {
                                    scope.launch {
                                        val removed = runCatching {
                                            videoStoreMutex.withLock {
                                                withContext(Dispatchers.IO) { VideoCenterStore.removeLocalMedia(context, entry.url) }
                                            }
                                        }
                                        removed.onSuccess { updated ->
                                            localLibrary = updated
                                            statusIsError = false
                                            statusMessage = "已从本地媒体库移除；原文件没有删除，最近播放记录不会被清除。"
                                        }.onFailure { error ->
                                            statusIsError = true
                                            statusMessage = "移除失败：${error.message ?: "本地存储不可用"}"
                                        }
                                    }
                                })
                            }
                        }
                    }
                }
                VideoTab.ONLINE -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding, bottom = contentBottomPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            SectionHeading("播放网络直链", "用于你有权访问的 MP4、WebM、HLS 或 DASH 地址") { }
                        }
                        item {
                            VideoFeaturePanel(
                                eyebrow = "QUICK PLAY",
                                title = "直接播放网络视频",
                                description = "网页首页通常不是媒体地址；请填写实际视频流 URL。",
                                icon = Icons.Default.AddLink,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("输入 MP4、WebM、HLS（m3u8）或 DASH（mpd）媒体直链。网页首页地址通常不是可播放媒体地址。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MochiTextField(
                                        value = directTitle,
                                        onValueChange = { directTitle = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = "视频标题（可选）",
                                        singleLine = true,
                                        leading = { Icon(Icons.Default.Movie, null) },
                                    )
                                    MochiTextField(
                                        value = directUrl,
                                        onValueChange = { directUrl = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = "https://example.org/video.mp4",
                                        singleLine = true,
                                        leading = { Icon(Icons.Default.Link, null) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                    )
                                    Button(
                                        onClick = {
                                            val value = directUrl.trim()
                                            if (isHttpUrl(value)) {
                                                play(VideoEntry(value, directTitle.trim().ifBlank { value.substringAfterLast('/').substringBefore('?').ifBlank { "在线视频" } }, value))
                                            } else {
                                                statusIsError = true
                                                statusMessage = "请输入有效的 HTTP 或 HTTPS 媒体直链。"
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = directUrl.isNotBlank(),
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("开始播放")
                                    }
                                }
                            }
                        }
                        if (statusMessage.isNotBlank()) item { VideoStatusCard(statusMessage, statusIsError) }
                    }
                }
                VideoTab.SEARCH -> {
                    if (discoveryMode == "发现榜单") {
                        VideoDiscoveryScreen(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding, bottom = contentBottomPadding),
                            sources = sources,
                            favoriteUrls = favorites.map { it.url }.toSet(),
                            discoveryMode = discoveryMode,
                            onSelectMode = { mode ->
                                discoveryMode = mode
                                statusMessage = ""
                                statusIsError = false
                                if (mode == "公开资料" || mode == "公版片库") metadataResults = emptyList()
                                else if (mode != "发现榜单") { results = emptyList(); resultSourceName = "" }
                            },
                            onFavorite = ::toggleFavorite,
                            onOpenEntry = { entry -> openEntry(entry) },
                            onManageSources = { selectedTab = VideoTab.SOURCES },
                        )
                    } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding, bottom = contentBottomPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("目录源", "发现榜单", "公开资料", "公版片库").forEach { mode ->
                                    MochiChip(
                                        label = mode,
                                        selected = discoveryMode == mode,
                                        onClick = {
                                        discoveryMode = mode
                                        statusMessage = ""
                                        statusIsError = false
                                        if (mode == "公开资料" || mode == "公版片库") metadataResults = emptyList() else { results = emptyList(); resultSourceName = "" }
                                    },
                                    )
                                }
                            }
                        }
                        item {
                            VideoFeatureBanner(
                                eyebrow = "ONLINE DISCOVERY",
                                title = when (discoveryMode) { "公版片库" -> "浏览公开许可标注影片"; "公开资料" -> "检索电影与剧集资料"; else -> "按关键词发现视频" },
                                subtitle = when (discoveryMode) { "公版片库" -> "从 Internet Archive 检索公版 / Creative Commons 标注项目；播放前重新检查许可和媒体文件。"; "公开资料" -> "TMDB / TVMaze 提供海报与简介，不提供视频流。"; else -> "每个目录源独立配置。仅请求你信任且有权使用的 API。" },
                                icon = Icons.Default.Search,
                                actionLabel = if (discoveryMode == "公版片库") "查看使用说明" else "管理视频接口",
                                onAction = { if (discoveryMode == "公版片库") { statusMessage = "许可标注由上传者提供，不等于官方法律认证；打开详情确认许可后再播放。"; statusIsError = false } else selectedTab = VideoTab.SOURCES },
                            )
                        }
                        item {
                            VideoFeaturePanel(
                                eyebrow = "SOURCE SEARCH",
                                title = when (discoveryMode) { "公版片库" -> "搜索公开许可影片"; "公开资料" -> "搜索公开元数据"; else -> "搜索视频目录" },
                                description = when (discoveryMode) { "公版片库" -> "留空可浏览目录；只展示 Archive API 返回的公版 / CC 许可标注项。许可仍需以条目详情为准。"; "公开资料" -> "TMDB / TVMaze 为资料来源，不提供播放链接。"; else -> "支持 GET / POST、请求头和字段映射。网页搜索结果不保证是可播放媒体流。" },
                                icon = Icons.Default.Cloud,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MochiTextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = if (discoveryMode == "公版片库") "影片标题（留空浏览公版资源）" else if (discoveryMode == "公开资料") "电影 / 剧集名称" else "视频名称 / 搜索关键词",
                                        singleLine = true,
                                        leading = { Icon(Icons.Default.Search, null) },
                                        trailing = {
                                            IconButton(
                                                onClick = {
                                                    if (query.trim().isBlank() && discoveryMode != "公版片库" && discoveryMode != "目录源") {
                                                        statusIsError = true
                                                        statusMessage = "先输入片名或关键词，再开始搜索。"
                                                    } else if (discoveryMode == "公版片库") {
                                                        isLoading = true
                                                        statusIsError = false
                                                        statusMessage = "正在检索 Internet Archive 中标注为公版 / Creative Commons 的影片…"
                                                        scope.launch {
                                                            val fetched = withContext(Dispatchers.IO) { runCatching { fetchPublicDomainCatalog(query.trim()) } }
                                                            isLoading = false
                                                            fetched.onSuccess { hits ->
                                                                metadataResults = hits
                                                                statusIsError = hits.isEmpty()
                                                                statusMessage = if (hits.isEmpty()) "没有找到带可识别许可标注的影片。请尝试英文标题或更短关键词。" else "找到 ${hits.size} 条公版 / CC 许可标注记录；播放前会再次校验条目许可。"
                                                            }.onFailure { error ->
                                                                statusIsError = true
                                                                statusMessage = "公版片库请求失败：${error.message ?: "未知错误"}"
                                                            }
                                                        }
                                                    } else if (discoveryMode == "公开资料") {
                                                        isLoading = true
                                                        statusIsError = false
                                                        statusMessage = "正在检索 TMDB / TVMaze 公开元数据…"
                                                        scope.launch {
                                                            val tmdbKey = SecureVaultStore.get(context, "video_tmdb_v3_key").orEmpty()
                                                            val fetched = withContext(Dispatchers.IO) { runCatching { fetchPublicMetadata(query.trim(), tmdbKey) } }
                                                            isLoading = false
                                                            fetched.onSuccess { hits ->
                                                                metadataResults = hits
                                                                statusIsError = hits.isEmpty()
                                                                statusMessage = if (hits.isEmpty()) "没有找到公开资料。TMDB 需要自备 API Key；TVMaze 仅提供部分剧集资料。" else "找到 ${hits.size} 条公开资料；这些是元数据，不代表可播放视频源。"
                                                            }.onFailure { error ->
                                                                statusIsError = true
                                                                statusMessage = "元数据检索失败：${error.message ?: "未知错误"}"
                                                            }
                                                        }
                                                    } else {
                                                        runDirectorySearch(1, false)
                                                    }
                                                },
                                                enabled = !isLoading,
                                            ) {
                                                if (isLoading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                                else Icon(Icons.Default.Search, contentDescription = "搜索接口")
                                            }
                                        },
                                        clearButton = false,
                                    )
                                    if (discoveryMode == "目录源") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            MochiChip(
                                                label = "聚合 ${sources.size} 个接口",
                                                selected = aggregateSearch,
                                                onClick = {
                                                    aggregateSearch = true
                                                    results = emptyList()
                                                    resultSourceName = ""
                                                    hasMoreResults = false
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                            MochiChip(
                                                label = "当前来源",
                                                selected = !aggregateSearch,
                                                onClick = {
                                                    aggregateSearch = false
                                                    results = emptyList()
                                                    resultSourceName = ""
                                                    hasMoreResults = false
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (aggregateSearch) {
                                            Text(
                                                if (sources.isEmpty()) "还没有可聚合的接口；先添加一个，或切换到「当前来源」连接媒体服务器。"
                                                else "一次请求 ${sources.size} 个接口，单源失败不影响其他结果；同名影片会合并为多源卡片。",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (discoveryMode == "目录源" && !aggregateSearch && (sources.isNotEmpty() || servers.isNotEmpty())) {
                                        Text("选择搜索来源", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                            sources.forEach { source ->
                                                Surface(
                                                    modifier = Modifier.fillMaxWidth().clickable { selectedSourceId = source.id },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = if (selectedSourceId == source.id || (selectedSourceId.isBlank() && source == sources.firstOrNull())) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f),
                                                    border = BorderStroke(1.dp, if (selectedSourceId == source.id || (selectedSourceId.isBlank() && source == sources.firstOrNull())) MaterialTheme.colorScheme.primary.copy(alpha = 0.34f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)),
                                                ) {
                                                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.SettingsEthernet, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                                        Column(Modifier.weight(1f).padding(start = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            Text(source.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            Text(if (VideoCloudSources.isCloudSource(source)) "云端脚本 · ${sourceEndpointLabel(source.endpoint)}" else "${source.method} · ${when (source.kind) { "CMS" -> "CMS 接口"; "HTML" -> "HTML 规则"; else -> "JSON" }} · ${sourceEndpointLabel(source.endpoint)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                        if (selectedSourceId == source.id || (selectedSourceId.isBlank() && source == sources.firstOrNull())) {
                                                            Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                                        }
                                                    }
                                                }
                                            }
                                            servers.forEach { server ->
                                                val selected = selectedSourceId == server.id || (selectedSourceId.isBlank() && sources.isEmpty() && server == servers.firstOrNull())
                                                Surface(
                                                    modifier = Modifier.fillMaxWidth().clickable { selectedSourceId = server.id },
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f),
                                                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.34f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)),
                                                ) {
                                                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                                        Column(Modifier.weight(1f).padding(start = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            Text(server.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            Text("${server.kind} · 自托管媒体库", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                        if (selected) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (discoveryMode == "目录源" && sources.isEmpty() && servers.isEmpty()) {
                            item { VideoEmptyState("还没有可用的搜索来源", "添加 JSON 目录或 CMS 接口，或在「我的」连接自己的 Jellyfin / Emby / Plex 媒体库。", actionLabel = "添加视频接口", onAction = { sourceToEdit = null; showSourceEditor = true }) }
                        }
                        if (statusMessage.isNotBlank()) item { VideoStatusCard(statusMessage, statusIsError) }
                        if (discoveryMode == "公开资料" || discoveryMode == "公版片库") {
                            if (metadataResults.isEmpty()) {
                                item {
                                    VideoEmptyState(
                                        if (discoveryMode == "公版片库") "公开许可影片库" else "公开资料不等于视频源",
                                        if (discoveryMode == "公版片库") "检索 Internet Archive 中标注公版 / Creative Commons 的视频；留空后点搜索可浏览。许可标注可能不完整，播放前会再次确认。" else "TMDB 负责电影、剧集海报和简介；TVMaze 提供部分剧集资料。搜索后可在这里查看，不会提供视频直链。",
                                    )
                                }
                            } else {
                                items(metadataResults.chunked(posterColumns), key = { row -> row.first().id }) { row ->
                                    VideoMetadataPosterRow(entries = row, columnCount = posterColumns, onClick = { selectedMetadata = it })
                                }
                            }
                        } else if (resultSourceName.isNotBlank()) {
                            item { SectionHeading("搜索结果", "来源：$resultSourceName · ${results.size} 条") { } }
                            if (results.isEmpty()) {
                                item { VideoEmptyState("没有匹配的视频", "调整关键词，或尝试另一个接口。", actionLabel = "清空关键词", onAction = { query = ""; results = emptyList(); resultSourceName = ""; resultPage = 1; hasMoreResults = false }) }
                            } else {
                                items(results.chunked(posterColumns), key = { row -> row.first().id + row.first().url }) { row ->
                                    VideoPosterRow(
                                    entries = row,
                                    columnCount = posterColumns,
                                    onClick = { entry -> openEntry(entry) },
                                    favoriteUrls = favorites.map { it.url }.toSet(),
                                    onFavorite = ::toggleFavorite,
                                )
                                }
                                if (hasMoreResults) {
                                    item {
                                        OutlinedButton(
                                            onClick = { runDirectorySearch(resultPage + 1, true) },
                                            enabled = !isLoadingMore,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(13.dp),
                                        ) {
                                            if (isLoadingMore) CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
                                            else Text("加载第 ${resultPage + 1} 页")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
                VideoTab.PROFILE -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding, bottom = contentBottomPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            VideoFeatureBanner(
                                eyebrow = "MY MEDIA",
                                title = "你的媒体配置，留在自己的设备里",
                                subtitle = "清风影厅不设项目方服务端，不要求注册；媒体记录与来源配置由你本机管理。",
                                icon = Icons.Default.SettingsEthernet,
                                actionLabel = "管理视频接口",
                                onAction = { selectedTab = VideoTab.SOURCES },
                            )
                        }
                        if (statusMessage.isNotBlank()) item { VideoStatusCard(statusMessage, statusIsError) }
                        item {
                            VideoMetricStrip(
                                firstLabel = "播放记录",
                                firstValue = recents.size.toString(),
                                secondLabel = "接口来源",
                                secondValue = sources.size.toString(),
                                thirdLabel = "本地媒体",
                                thirdValue = localLibrary.size.toString(),
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = { showFavorites = !showFavorites },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(13.dp),
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(if (showFavorites) "隐藏收藏列表（${favorites.size}）" else "收藏与稍后观看（${favorites.size}）")
                            }
                        }
                        if (showFavorites) {
                            item { SectionHeading("收藏与稍后观看", "保存在本机 · 最多 100 项") { } }
                            if (favorites.isEmpty()) {
                                item { VideoEmptyState("收藏列表还是空的", "在首页或搜索结果的海报卡右上角点加号，就能加入稍后观看列表。", actionLabel = "去挑一部", onAction = { selectedTab = VideoTab.RECENT }) }
                            } else {
                                items(favorites.chunked(posterColumns), key = { row -> row.first().url }) { row ->
                                    VideoPosterRow(
                                        entries = row,
                                        columnCount = posterColumns,
                                        onClick = ::play,
                                        favoriteUrls = favorites.map { it.url }.toSet(),
                                        onFavorite = ::toggleFavorite,
                                    )
                                }
                            }
                        }
                        item {
                            VideoFeaturePanel(
                                eyebrow = "QUICK ACCESS",
                                title = "媒体工具",
                                description = "常用入口单独呈现，不把本地媒体、网络播放和来源配置挤在同一张表单里。",
                                icon = Icons.Default.VideoLibrary,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { selectedTab = VideoTab.LOCAL }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text("打开本地媒体库")
                                    }
                                    OutlinedButton(onClick = { selectedTab = VideoTab.ONLINE }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text("播放网络媒体直链")
                                    }
                                    OutlinedButton(onClick = { selectedTab = VideoTab.SEARCH }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text("搜索已配置目录")
                                    }
                                    OutlinedButton(onClick = { selectedTab = VideoTab.SERVERS }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                                        Icon(Icons.Default.Cloud, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text("连接 Jellyfin / Emby / Plex")
                                    }
                                    OutlinedButton(onClick = { showTmdbKeyDialog = true; tmdbKeyDraft = "" }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text(if (SecureVaultStore.get(context, "video_tmdb_v3_key").isNullOrBlank()) "配置 TMDB 元数据 Key" else "管理 TMDB 元数据 Key")
                                    }
                                    Text("海报墙密度", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("紧凑", "标准", "宽松").forEach { density ->
                                            MochiChip(
                                                label = density,
                                                selected = posterDensity == density,
                                                onClick = { posterDensity = density; VideoCenterStore.setPosterDensity(context, density) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                    Text("紧凑增加列数，宽松减少列数；该设置仅影响清风影厅，不会改变音乐或阅读页面。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    OutlinedButton(onClick = { exportOvpLauncher.launch("清风影厅配置.ovp") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text("导出 .ovp 配置包（不含密钥）")
                                    }
                                    OutlinedButton(onClick = { importOvpLauncher.launch(arrayOf("application/zip", "application/octet-stream", "application/json", "*/*")) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text("导入配置包 / JSON")
                                    }
                                    OutlinedButton(onClick = {
                                        val oldSources = VideoCenterStore.rollbackSources(context)
                                        val oldServers = VideoCenterStore.rollbackServers(context)
                                        if (oldSources == null || oldServers == null) {
                                            statusIsError = true
                                            statusMessage = "没有可恢复的配置快照。导入配置前才会生成快照。"
                                        } else {
                                            sources = oldSources
                                            servers = oldServers
                                            sources = mergeCloudSource(context, sources)
                                            persistUserSources(context, sources)
                                            VideoCenterStore.saveServers(context, servers)
                                            servers.forEach { server ->
                                                val oldKey = SecureVaultStore.get(context, "video_import_rollback_server_key_${server.id}")
                                                if (!oldKey.isNullOrBlank()) SecureVaultStore.put(context, "video_server_key_${server.id}", oldKey)
                                            }
                                            statusIsError = false
                                            statusMessage = "已恢复上次导入前的来源配置与本机加密凭据快照。导出的配置包本身仍不包含密钥。"
                                        }
                                    }, enabled = VideoCenterStore.hasRollback(context), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text("恢复导入前配置")
                                    }
                                }
                            }
                        }
                        item {
                            VideoStatusCard("隐私说明：没有项目方服务器或账号；来源配置保存在本机。接口请求头与 TMDB Key 使用 AndroidKeyStore 加密保存；导出的配置包会剥离密钥。视频源须由你自行添加并确认访问权限。")
                        }
                    }
                }
                VideoTab.SOURCES -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding, bottom = contentBottomPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            VideoFeatureBanner(
                                eyebrow = "VIDEO SOURCES",
                                title = "你的来源，你来定义",
                                subtitle = "将视频接口独立管理，搜索、测试、编辑和删除互不干扰。支持通用 JSON 目录、CMS V10 与静态 HTML/CSS 规则源。",
                                icon = Icons.Default.SettingsEthernet,
                                actionLabel = "添加视频接口",
                                onAction = { sourceToEdit = null; showSourceEditor = true },
                            )
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { showSourceImporter = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(13.dp),
                                ) { Icon(Icons.Default.AddLink, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("在线 / 粘贴导入", maxLines = 1) }
                                OutlinedButton(
                                    onClick = { importOvpLauncher.launch(arrayOf("*/*")) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(13.dp),
                                ) { Icon(Icons.Default.Restore, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("本地导入", maxLines = 1) }
                            }
                        }
                        videoCloudSourcesItems(
                            context = context,
                            catalog = cloudCatalog,
                            loading = cloudCatalogLoading,
                            busyId = cloudBusyId,
                            onRefresh = {
                                cloudCatalogLoading = true
                                scope.launch {
                                    val refreshed = runCatching {
                                        VideoCloudSources.refreshCatalogWithProbe(context)
                                    }
                                    val loaded = refreshed.getOrNull()
                                    if (loaded != null) cloudCatalog = loaded
                                    cloudCatalogLoading = false
                                    val failure = refreshed.exceptionOrNull()
                                    statusIsError = failure != null
                                    statusMessage = when {
                                        loaded != null -> "已刷新云端影视源清单（${loaded.sources.size} 条，${loaded.origin}）"
                                        failure is com.toolbox.allinone.update.GithubAccelProbeCancelledException ->
                                            "已取消刷新云端影视源清单"
                                        else -> "刷新云端影视源清单失败，请稍后重试"
                                    }
                                }
                            },
                            onInstall = { cloud ->
                                if (cloudBusyId == null) {
                                    cloudBusyId = cloud.id
                                    statusIsError = false
                                    statusMessage = "正在获取「${cloud.name}」…"
                                    scope.launch {
                                        val result = VideoCloudSources.install(context, cloud)
                                        result.onSuccess {
                                            sources = mergeCloudSource(context, sources)
                                            statusIsError = false
                                            statusMessage = "已获取并设为主源「${cloud.name}」；在搜索页输入片名即可使用 9 个源"
                                        }.onFailure {
                                            statusIsError = true
                                            statusMessage = it.message ?: "获取失败"
                                        }
                                        cloudBusyId = null
                                    }
                                }
                            },
                            onActivate = { cloud ->
                                if (VideoCloudSources.activate(context, cloud)) {
                                    sources = mergeCloudSource(context, sources)
                                    statusIsError = false
                                    statusMessage = "已设「${cloud.name}」为主源；其余已获取云端源仍参与聚合搜索"
                                } else {
                                    statusIsError = true
                                    statusMessage = "启用失败：本机脚本文件不存在，请重新获取"
                                }
                            },
                            onRemove = { cloud -> cloudSourceToRemove = cloud },
                            statusFor = { cloud ->
                                sourceStatuses.firstOrNull { it.sourceId == VideoCloudSources.sourceIdFor(cloud.id) }
                            },
                            testingId = testingSourceId,
                            onTest = { cloud ->
                                val api = VideoCloudSources.installedApiSources(context)
                                    .firstOrNull { it.id == VideoCloudSources.sourceIdFor(cloud.id) }
                                if (api != null) {
                                    testInterface(api, openResults = false, keyword = "庆余年")
                                } else {
                                    statusIsError = true
                                    statusMessage = "请先获取「${cloud.name}」脚本后再检测可用性"
                                }
                            },
                        )
                        item {
                            VideoMetricStrip(
                                firstLabel = "已配置",
                                firstValue = sources.size.toString(),
                                secondLabel = "上限",
                                secondValue = "30",
                                thirdLabel = "请求方式",
                                thirdValue = "GET / POST",
                            )
                        }
                        item {
                            SectionHeading("已保存的接口", "每个来源拥有独立请求头、请求方式和 JSON 字段映射") {
                                TextButton(
                                    onClick = { testAllInterfaces() },
                                    enabled = sources.isNotEmpty() && !batchTesting && testingSourceId == null,
                                ) {
                                    if (batchTesting) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                    else Icon(Icons.Default.Speed, null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (batchTesting) "检测中…" else "检测全部")
                                }
                            }
                        }
                        if (statusMessage.isNotBlank()) item { VideoStatusCard(statusMessage, warning = statusIsError) }
                        if (sources.isEmpty()) {
                            item { VideoEmptyState("接口列表为空", "添加一个你有权限使用的 JSON API 或 CMS V10 接口。", actionLabel = "添加视频接口", onAction = { sourceToEdit = null; showSourceEditor = true }) }
                        } else {
                            items(sources, key = { it.id }) { source ->
                                VideoSourceCard(
                                    source = source,
                                    status = sourceStatuses.firstOrNull { it.sourceId == source.id },
                                    testing = testingSourceId == source.id,
                                    onEdit = { sourceToEdit = source; showSourceEditor = true },
                                    onDelete = { sourceToDelete = source },
                                    onUse = { useSource(source) },
                                    onTest = { testInterface(source, openResults = true, keyword = query) },
                                )
                            }
                        }
                        item { VideoStatusCard("接口安全提示：只添加可信服务。请求头会通过 AndroidKeyStore 加密保存；导出的 .ovp 包不包含请求头。", warning = true) }
                    }
                }
                VideoTab.SERVERS -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentTopPadding, bottom = contentBottomPadding),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            VideoFeatureBanner(
                                eyebrow = "SELF-HOSTED LIBRARY",
                                title = "连接你自己的媒体服务器",
                                subtitle = "支持 Jellyfin / Emby API Key 与 Plex 令牌；媒体请求直接连接你配置的服务器。",
                                icon = Icons.Default.Cloud,
                                actionLabel = "添加服务器",
                                onAction = { serverToEdit = null; showServerEditor = true },
                            )
                        }
                        item { VideoStatusCard("请只连接你自己拥有或获准访问的服务器。API Key 会在本机加密存储；出于安全考虑，配置导出不会包含密钥。") }
                        if (servers.isEmpty()) {
                            item { VideoEmptyState("还没有连接媒体库", "输入 Jellyfin / Emby 地址与 API Key，或 Plex 地址与令牌，即可测试连接并浏览媒体条目。", actionLabel = "添加服务器", onAction = { serverToEdit = null; showServerEditor = true }) }
                        } else {
                            items(servers, key = { it.id }) { server ->
                                VideoServerCard(
                                    server = server,
                                    onEdit = { serverToEdit = server; showServerEditor = true },
                                    onDelete = { serverToDelete = server },
                                    onBrowse = {
                                        isLoading = true
                                        statusMessage = "正在读取 ${server.name} 的媒体库…"
                                        scope.launch {
                                            val fetched = withContext(Dispatchers.IO) { runCatching { fetchServerEntries(context, server, SecureVaultStore.get(context, "video_server_key_${server.id}").orEmpty(), "") } }
                                            isLoading = false
                                            fetched.onSuccess { entries ->
                                                results = entries
                                                resultSourceName = server.name
                                                selectedSourceId = server.id
                                                discoveryMode = "目录源"
                                                selectedTab = VideoTab.SEARCH
                                                statusIsError = entries.isEmpty()
                                                statusMessage = if (entries.isEmpty()) "连接成功，但未找到影片。请检查媒体库权限或筛选条件。" else "已从 ${server.name} 读取 ${entries.size} 条媒体记录。"
                                            }.onFailure { error -> statusIsError = true; statusMessage = "读取媒体库失败：${error.message ?: "未知错误"}" }
                                        }
                                    },
                                    onTest = {
                                        isLoading = true
                                        scope.launch {
                                            val checked = withContext(Dispatchers.IO) { runCatching { fetchServerEntries(context, server, SecureVaultStore.get(context, "video_server_key_${server.id}").orEmpty(), "").take(1) } }
                                            isLoading = false
                                            checked.onSuccess { statusIsError = false; statusMessage = "连接测试成功：${server.name} 可访问。" }
                                                .onFailure { error -> statusIsError = true; statusMessage = "连接测试失败：${error.message ?: "未知错误"}" }
                                        }
                                    },
                                )
                            }
                        }
                        if (isLoading) item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { CircularProgressIndicator(Modifier.size(20.dp)); Text("正在连接媒体服务器…", style = MaterialTheme.typography.bodySmall) } }
                        if (statusMessage.isNotBlank()) item { VideoStatusCard(statusMessage, statusIsError) }
                    }
                }
            }
        }
    // 顶部悬浮标题栏（覆盖在内容之上；背后渐变只用于保证文字可读）
    Column(
            modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                        Color.Transparent,
                    )
                )
            )
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 9.dp, bottom = 7.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            when (selectedTab) {
                                VideoTab.RECENT -> Icons.Default.History
                                VideoTab.LOCAL -> Icons.Default.FolderOpen
                                VideoTab.ONLINE -> Icons.Default.Link
                                VideoTab.SEARCH -> Icons.Default.Search
                                VideoTab.CINEMA -> Icons.Default.LiveTv
                                VideoTab.PROFILE, VideoTab.SOURCES, VideoTab.SERVERS -> Icons.Default.SettingsEthernet
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Column(Modifier.weight(1f).padding(start = 11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        when (selectedTab) {
                            VideoTab.RECENT -> "清风影厅"
                            VideoTab.LOCAL -> "本地片库"
                            VideoTab.ONLINE -> "直链播放"
                            VideoTab.SEARCH -> "目录搜索"
                            VideoTab.CINEMA -> "影视"
                            VideoTab.PROFILE -> "我的媒体"
                            VideoTab.SOURCES -> "视频接口管理"
                            VideoTab.SERVERS -> "服务器管理"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when (selectedTab) {
                            VideoTab.RECENT -> "继续上次的播放，整理你的媒体空间"
                            VideoTab.LOCAL -> "系统授权访问 · 不扫描未授权目录"
                            VideoTab.ONLINE -> "输入媒体 URL，快速开始播放"
                            VideoTab.SEARCH -> "通过你配置的 JSON 目录接口发现视频"
                            VideoTab.CINEMA -> "公版片库、IPTV 直播与放映收藏"
                            VideoTab.PROFILE -> "管理本机媒体入口与来源配置"
                            VideoTab.SOURCES -> "管理请求方式、字段映射和鉴权请求头"
                            VideoTab.SERVERS -> "连接你自己的 Jellyfin / Emby / Plex 媒体库"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                when (selectedTab) {
                    VideoTab.RECENT -> IconButton(onClick = { selectedTab = VideoTab.PROFILE }) {
                        Icon(Icons.Default.Tune, contentDescription = "管理媒体与设置")
                    }
                    VideoTab.LOCAL -> IconButton(onClick = { localVideoPicker.launch(arrayOf("video/*")) }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "打开本地视频")
                    }
                    VideoTab.ONLINE -> IconButton(onClick = { directUrl = ""; directTitle = "" }) {
                        Icon(Icons.Default.Refresh, contentDescription = "清空直链输入")
                    }
                    VideoTab.SEARCH -> IconButton(onClick = { query = ""; results = emptyList(); resultSourceName = ""; statusMessage = ""; statusIsError = false }) {
                        Icon(Icons.Default.Refresh, contentDescription = "清空搜索")
                    }
                    VideoTab.CINEMA -> IconButton(onClick = { selectedTab = VideoTab.RECENT }) {
                        Icon(Icons.Default.Movie, contentDescription = "返回影厅首页")
                    }
                    VideoTab.PROFILE -> IconButton(onClick = { selectedTab = VideoTab.SOURCES }) {
                        Icon(Icons.Default.SettingsEthernet, contentDescription = "管理视频接口")
                    }
                    VideoTab.SOURCES, VideoTab.SERVERS -> IconButton(onClick = { selectedTab = VideoTab.PROFILE }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回我的媒体")
                    }
                }
            }
        }
    // 底部悬浮胶囊导航（覆盖在内容之上，与音乐模块一致）
    VideoCenterTabBar(
        selected = selectedTab,
        onSelect = { selectedTab = it },
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding(),
    )
    val floatingEntry = currentEntry
    if (videoFloatingWindow && floatingEntry != null) {
        VideoFloatingWindow(
            entry = floatingEntry,
            player = player,
            onRestoreFull = { videoFloatingWindow = false },
            onClose = {
                saveCurrentProgress {
                    player.pause()
                    currentEntry = null
                    isFullscreen = false
                    videoFloatingWindow = false
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 12.dp, bottom = 92.dp),
        )
    }
    }
    }
}

@Composable
private fun VideoCenterTabBar(
    selected: VideoTab,
    onSelect: (VideoTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleSelected = when (selected) {
        VideoTab.ONLINE -> VideoTab.LOCAL
        VideoTab.SOURCES, VideoTab.SERVERS -> VideoTab.PROFILE
        VideoTab.CINEMA -> VideoTab.CINEMA
        else -> selected
    }
    val tabs = listOf(
        Triple(VideoTab.RECENT, "首页", Icons.Default.Movie),
        Triple(VideoTab.LOCAL, "媒体库", Icons.Default.VideoLibrary),
        Triple(VideoTab.SEARCH, "搜索", Icons.Default.Search),
        Triple(VideoTab.CINEMA, "影视", Icons.Default.LiveTv),
        Triple(VideoTab.PROFILE, "我的", Icons.Default.SettingsEthernet),
    )

    // Transparent full-width placement only reserves the safe-area height; the actual
    // navigation surface is a centered floating capsule, never a full-width bar.
    Box(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        com.toolbox.allinone.ui.FeatureLiquidGlassCapsuleNav(
            items = tabs.map { (tab, label, icon) ->
                com.toolbox.allinone.ui.FeatureLiquidGlassNavItem(
                    key = tab.name,
                    label = label,
                    icon = icon,
                )
            },
            selectedKey = visibleSelected.name,
            onSelect = { key -> tabs.firstOrNull { it.first.name == key }?.first?.let(onSelect) },
        )
    }
}

/* --------------------------- Video center UI + source engine --------------------------- */

@Composable
private fun VideoHeroCard(
    onOpenLocal: () -> Unit,
    onOpenOnline: () -> Unit,
    onManageSources: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = Color(0xFF171820),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        shadowElevation = 4.dp,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier.align(Alignment.TopEnd).size(190.dp)
                    .clip(RoundedCornerShape(bottomStart = 130.dp, topEnd = 30.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF6C7AFF).copy(alpha = 0.48f), Color(0xFF343A72).copy(alpha = 0.04f))))
            )
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Default.VideoLibrary, null, tint = Color(0xFF8B95FF), modifier = Modifier.size(17.dp))
                    Text("QINGFENG CINEMA", color = Color(0xFF8B95FF), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                }
                Text("为好内容，留一块自己的银幕。", style = MaterialTheme.typography.headlineSmall, color = Color(0xFFEDEDEF), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("本地视频、网络直链与自定义目录，一处管理。", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFA0A0AA))
                Spacer(Modifier.height(3.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onOpenLocal, shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B95FF), contentColor = Color(0xFF10132D))) {
                        Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("打开本地")
                    }
                    OutlinedButton(onClick = onOpenOnline, shape = RoundedCornerShape(15.dp), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEDEDEF))) {
                        Icon(Icons.Default.Link, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("网络直链")
                    }
                    IconButton(onClick = onManageSources) { Icon(Icons.Default.Tune, contentDescription = "管理视频接口", tint = Color(0xFFB8BFFF)) }
                }
            }
        }
    }
}

@Composable
private fun VideoMetricStrip(firstLabel: String, firstValue: String, secondLabel: String, secondValue: String, thirdLabel: String, thirdValue: String) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 15.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(firstLabel to firstValue, secondLabel to secondValue, thirdLabel to thirdValue).forEachIndexed { index, metric ->
                if (index > 0) Box(Modifier.width(1.dp).height(34.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(metric.second, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    Text(metric.first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun SectionHeading(title: String, subtitle: String, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        action()
    }
}

@Composable
private fun VideoFeatureBanner(eyebrow: String, title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, actionLabel: String, onAction: () -> Unit) {
    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(eyebrow, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onAction, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { Text(actionLabel) }
            }
            Surface(shape = RoundedCornerShape(21.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f), modifier = Modifier.size(64.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(30.dp)) }
            }
        }
    }
}

@Composable
private fun VideoFeaturePanel(eyebrow: String, title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(25.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.58f))) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(43.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp)) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.0.sp)
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
internal fun VideoPosterRow(
    entries: List<VideoEntry>,
    columnCount: Int,
    onClick: (VideoEntry) -> Unit,
    favoriteUrls: Set<String> = emptySet(),
    onFavorite: ((VideoEntry) -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        entries.forEach { entry ->
            VideoPosterCard(
                entry = entry,
                onClick = { onClick(entry) },
                modifier = Modifier.weight(1f),
                isFavorite = entry.url in favoriteUrls,
                onFavorite = onFavorite?.let { callback -> { callback(entry) } },
            )
        }
        repeat((columnCount - entries.size).coerceAtLeast(0)) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun VideoPosterCard(
    entry: VideoEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    onFavorite: (() -> Unit)? = null,
) {
    val watchProgress = if (entry.durationMs > 0L && entry.positionMs > 0L) {
        (entry.positionMs.toDouble() / entry.durationMs.toDouble()).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }
    val posterInteraction = remember(entry.id) { MutableInteractionSource() }
    val posterPressed by posterInteraction.collectIsPressedAsState()
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.5f, 2f)
    val posterScale by animateFloatAsState(
        targetValue = if (motionEnabled && posterPressed) 0.975f else 1f,
        animationSpec = tween(durationMillis = if (!motionEnabled) 0 else ((if (posterPressed) 85 else 170) * motionScale).toInt().coerceAtLeast(1)),
        label = "video_poster_press_scale",
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Surface(
            onClick = onClick,
            interactionSource = posterInteraction,
            modifier = Modifier.fillMaxWidth().graphicsLayer {
                scaleX = posterScale
                scaleY = posterScale
            },
            shape = RoundedCornerShape(15.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.68f)),
            shadowElevation = 2.dp,
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF24263B), Color(0xFF343A72), Color(0xFF181A26)))),
                contentAlignment = Alignment.Center,
            ) {
                if (entry.cover.isNotBlank() && isHttpUrl(entry.cover)) {
                    AsyncImage(
                        model = entry.cover,
                        contentDescription = "${entry.title} 海报",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Default.Movie, contentDescription = null, tint = Color(0xFFB4BCFF), modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = entry.title.take(14).ifBlank { "未命名视频" },
                            color = Color(0xFFF3F3FF),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
                // A subtle bottom scrim keeps the play/progress controls legible over bright posters.
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.06f), Color.Transparent, Color.Black.copy(alpha = 0.64f)),
                        ),
                    ),
                )
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.64f),
                ) {
                    Text(
                        text = when {
                            entry.local -> "本地"
                            entry.cmsLines.isNotEmpty() -> "${entry.cmsLines.size}线 · ${entry.cmsLines.sumOf { it.episodes.size }}集"
                            else -> "在线"
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                if (onFavorite != null) {
                    Surface(
                        onClick = onFavorite,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(30.dp),
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.72f),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (isFavorite) Icons.Default.CheckCircle else Icons.Default.Add,
                                contentDescription = if (isFavorite) "从收藏中移除 ${entry.title}" else "收藏 ${entry.title}",
                                tint = if (isFavorite) Color(0xFFB4BCFF) else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                if (watchProgress > 0f) {
                    Text(
                        text = "已看 ${(watchProgress * 100).toInt()}%",
                        modifier = Modifier.align(Alignment.BottomStart).padding(start = 7.dp, bottom = 9.dp),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    LinearProgressIndicator(
                        progress = watchProgress,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(min = 3.dp),
                        color = Color(0xFF9DA7FF),
                        trackColor = Color.Black.copy(alpha = 0.56f),
                    )
                }
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(30.dp),
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "播放 ${entry.title}", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        Text(
            text = entry.title.ifBlank { "未命名视频" },
            modifier = Modifier.padding(horizontal = 2.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = when {
                entry.local -> "本地媒体"
                entry.sourceLabel.isNotBlank() -> entry.sourceLabel + if (entry.sourceCount > 1) " · ${entry.sourceCount} 源" else ""
                entry.sourceId.isNotBlank() -> "已绑定来源"
                else -> "网络媒体"
            },
            modifier = Modifier.padding(horizontal = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun VideoEntryCard(entry: VideoEntry, onClick: () -> Unit, onRemove: (() -> Unit)? = null) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(width = 112.dp, height = 76.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(Color(0xFF28242A), Color(0xFF5B3133)))), contentAlignment = Alignment.Center) {
                if (entry.cover.isNotBlank() && isHttpUrl(entry.cover)) {
                    AsyncImage(model = entry.cover, contentDescription = "${entry.title} 封面", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.10f)))
                }
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f), modifier = Modifier.size(34.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(23.dp)) }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.title.ifBlank { "未命名视频" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(if (entry.local) "本地媒体 · ${entry.sourceLabel.ifBlank { "本地文件" }}" else if (entry.sourceLabel.isNotBlank()) "在线目录 · ${entry.sourceLabel}" else if (entry.sourceId.isNotBlank()) "在线目录 · 已绑定" else "网络媒体直链", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(entry.description.ifBlank { entry.url.substringAfterLast('/').substringBefore('?').ifBlank { "点击继续播放" } }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Default.Close, contentDescription = "从列表移除", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun VideoSourceCard(
    source: VideoApiSource,
    status: VideoCenterStore.SourceStatus?,
    testing: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUse: () -> Unit,
    onTest: () -> Unit,
) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.58f))) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp)) }
                }
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(source.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (VideoCloudSources.isCloudSource(source) && VideoCloudSources.cloudIdFromSource(source).orEmpty().startsWith("local_")) {
                            "本地导入的 Python 影视源脚本 · 可在本机测试或删除"
                        } else {
                            sourceEndpointLabel(source.endpoint)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!VideoCloudSources.isCloudSource(source)) {
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "编辑接口") }
                }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "删除接口", tint = MaterialTheme.colorScheme.error) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (VideoCloudSources.isCloudSource(source)) {
                    val cloudId = VideoCloudSources.cloudIdFromSource(source).orEmpty()
                    if (cloudId.startsWith("local_")) {
                        SourceTag("本地 Python")
                        SourceTag("本地导入")
                        SourceTag("可测试/删除")
                    } else {
                        SourceTag("云端脚本")
                        SourceTag("9 源聚合")
                        SourceTag("内容哈希更新")
                    }
                } else {
                    SourceTag(source.method.uppercase())
                    SourceTag(when (source.kind) { "CMS" -> "CMS V10"; "HTML" -> "HTML 规则源"; else -> "JSON" })
                    SourceTag(
                        when (source.kind) {
                            "CMS" -> "ac=videolist"
                            "HTML" -> "静态 HTML · CSS"
                            else -> "字段映射"
                        }
                    )
                }
            }
            val now = System.currentTimeMillis()
            val cooling = status != null && status.cooldownUntil > now
            val statusText = when {
                testing -> "正在测试接口…"
                status == null -> "尚未测试"
                cooling -> "冷却中 · ${status.message.ifBlank { "连续失败，稍后再试" }.take(36)}"
                status.ok -> "可用 · ${status.itemCount} 条 · ${status.latencyMs} ms"
                else -> "不可用 · ${status.message.ifBlank { "请检查地址和权限" }.take(50)}"
            }
            val statusColor = when {
                testing -> MaterialTheme.colorScheme.primary
                status == null -> MaterialTheme.colorScheme.onSurfaceVariant
                cooling || !status.ok -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (status?.ok == true && !cooling) Icons.Default.CheckCircle else if (status != null) Icons.Default.Warning else Icons.Default.Info,
                    null,
                    modifier = Modifier.size(15.dp),
                    tint = statusColor,
                )
                Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (status != null && status.checkedAt > 0L) {
                val agoMinutes = ((now - status.checkedAt).coerceAtLeast(0L) / 60_000L).toInt()
                Text(
                    if (agoMinutes <= 0) "刚刚检测" else "上次检测：${agoMinutes} 分钟前",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onTest, enabled = !testing, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp)) {
                    if (testing) CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp)); Text(if (testing) "测试中…" else "测试接口")
                }
                Button(onClick = onUse, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp)) { Icon(Icons.Default.Search, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("用于搜索") }
            }
        }
    }
}

@Composable
private fun SourceTag(text: String) {
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun VideoStatusCard(text: String, warning: Boolean = false) {
    val tone = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(shape = RoundedCornerShape(17.dp), color = tone.copy(alpha = 0.09f), border = BorderStroke(1.dp, tone.copy(alpha = 0.25f))) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(if (warning) Icons.Default.Close else Icons.Default.CheckCircle, null, tint = tone, modifier = Modifier.size(19.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun VideoEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(shape = RoundedCornerShape(23.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.68f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f))) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(54.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.VideoLibrary, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(27.dp)) }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(3.dp))
                Button(onClick = onAction, shape = RoundedCornerShape(14.dp)) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun VideoSourceEditorDialog(initial: VideoApiSource?, onDismiss: () -> Unit, onSave: (VideoApiSource) -> Unit) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var kind by remember(initial?.id) { mutableStateOf(initial?.kind ?: "JSON") }
    var endpoint by remember(initial?.id) { mutableStateOf(initial?.endpoint.orEmpty()) }
    var method by remember(initial?.id) { mutableStateOf(initial?.method ?: "GET") }
    var listPath by remember(initial?.id) { mutableStateOf(initial?.listPath ?: "data.list") }
    var titlePath by remember(initial?.id) { mutableStateOf(initial?.titlePath ?: "title") }
    var urlPath by remember(initial?.id) { mutableStateOf(initial?.urlPath ?: "url") }
    var coverPath by remember(initial?.id) { mutableStateOf(initial?.coverPath ?: "cover") }
    var descriptionPath by remember(initial?.id) { mutableStateOf(initial?.descriptionPath ?: "description") }
    var keywordParam by remember(initial?.id) { mutableStateOf(initial?.keywordParam ?: "q") }
    var pageParam by remember(initial?.id) { mutableStateOf(initial?.pageParam ?: "page") }
    var headersJson by remember(initial?.id) { mutableStateOf(initial?.headersJson ?: "{}") }
    var postBody by remember(initial?.id) { mutableStateOf(initial?.postBodyTemplate ?: "{\"keyword\": {keywordJson}, \"page\": {page}}") }
    var htmlItemSelector by remember(initial?.id) { mutableStateOf(initial?.htmlItemSelector.orEmpty()) }
    var htmlTitleSelector by remember(initial?.id) { mutableStateOf(initial?.htmlTitleSelector ?: "a") }
    var htmlLinkSelector by remember(initial?.id) { mutableStateOf(initial?.htmlLinkSelector ?: "a") }
    var htmlCoverSelector by remember(initial?.id) { mutableStateOf(initial?.htmlCoverSelector ?: "img") }
    var htmlDescriptionSelector by remember(initial?.id) { mutableStateOf(initial?.htmlDescriptionSelector.orEmpty()) }
    var htmlEpisodeSelector by remember(initial?.id) { mutableStateOf(initial?.htmlEpisodeSelector.orEmpty()) }
    var error by remember(initial?.id) { mutableStateOf("") }
    var allowInsecureHttp by remember(initial?.id) { mutableStateOf(false) }
    var testKeyword by remember(initial?.id) { mutableStateOf("测试") }
    var testingHtml by remember(initial?.id) { mutableStateOf(false) }
    var testResult by remember(initial?.id) { mutableStateOf("") }
    val editorScope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "添加视频接口" else "编辑视频接口") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("仅配置自己有权访问的视频目录。CMS V10 自动请求 ac=videolist；HTML 规则源只解析静态 HTML 的 CSS 选择器，不执行网页脚本，也不内置任何站点规则。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MochiTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "接口名称",
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiChip(
                        label = "JSON 目录",
                        selected = kind == "JSON",
                        onClick = { kind = "JSON" },
                    )
                    MochiChip(
                        label = "CMS",
                        selected = kind == "CMS",
                        onClick = { kind = "CMS"; method = "GET" },
                    )
                    MochiChip(
                        label = "HTML 规则",
                        selected = kind == "HTML",
                        onClick = { kind = "HTML"; method = "GET" },
                    )
                }
                MochiTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it; if (!it.startsWith("http://", true)) allowInsecureHttp = false },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = if (kind == "CMS") "https://example.org/api.php/provide/vod" else if (kind == "HTML") "https://example.org/search?q={keyword}&page={page}" else "https://example.org/api/videos",
                    singleLine = false,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                if (kind == "CMS") {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                        Text("请求：接口地址?ac=videolist&wd=关键词&pg=页码。播放地址会从 vod_play_url 的多集/多线路格式中取第一条可播放直链。", Modifier.padding(11.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (kind == "HTML") {
                    Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                        Text("只抓取静态 HTML。地址可用 {keyword}、{page} 占位符；未使用时自动追加关键词/页码参数。选择器填写 CSS，例如 .video-list .item；不会执行 JavaScript，也不会绕过登录或付费墙。", Modifier.padding(11.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    MochiTextField(
                        value = htmlItemSelector,
                        onValueChange = { htmlItemSelector = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = ".video-list .item",
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiTextField(
                            value = htmlTitleSelector,
                            onValueChange = { htmlTitleSelector = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "标题选择器",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = htmlLinkSelector,
                            onValueChange = { htmlLinkSelector = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "链接选择器",
                            singleLine = true,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiTextField(
                            value = htmlCoverSelector,
                            onValueChange = { htmlCoverSelector = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "封面选择器",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = htmlDescriptionSelector,
                            onValueChange = { htmlDescriptionSelector = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "简介选择器",
                            singleLine = true,
                        )
                    }
                    MochiTextField(
                        value = htmlEpisodeSelector,
                        onValueChange = { htmlEpisodeSelector = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = ".episode a",
                        singleLine = true,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiTextField(
                            value = testKeyword,
                            onValueChange = { testKeyword = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "测试关键词",
                            singleLine = true,
                        )
                        OutlinedButton(
                            enabled = !testingHtml,
                            onClick = {
                                if (htmlItemSelector.isBlank()) {
                                    testResult = "请先填写条目选择器。"
                                    return@OutlinedButton
                                }
                                if (!isHttpUrl(endpoint.trim())) {
                                    testResult = "请先填写有效的 HTTPS 地址（HTTP 仅限本机/私有局域网）。"
                                    return@OutlinedButton
                                }
                                val draft = VideoApiSource(
                                    id = initial?.id ?: "rule-test",
                                    name = name.ifBlank { "规则测试" },
                                    kind = "HTML",
                                    endpoint = endpoint.trim(),
                                    method = "GET",
                                    keywordParam = keywordParam.trim().ifBlank { "q" },
                                    pageParam = pageParam.trim().ifBlank { "page" },
                                    headersJson = headersJson.trim().ifBlank { "{}" },
                                    htmlItemSelector = htmlItemSelector.trim(),
                                    htmlTitleSelector = htmlTitleSelector.trim().ifBlank { "a" },
                                    htmlLinkSelector = htmlLinkSelector.trim().ifBlank { "a" },
                                    htmlCoverSelector = htmlCoverSelector.trim().ifBlank { "img" },
                                    htmlDescriptionSelector = htmlDescriptionSelector.trim(),
                                    htmlEpisodeSelector = htmlEpisodeSelector.trim(),
                                )
                                testingHtml = true
                                testResult = "正在请求并解析…"
                                editorScope.launch {
                                    val result = runCatching {
                                        withContext(Dispatchers.IO) {
                                            fetchVideoEntries(draft, testKeyword.ifBlank { "测试" }, 1)
                                        }
                                    }
                                    testingHtml = false
                                    testResult = result.fold(
                                        onSuccess = { entries ->
                                            if (entries.isEmpty()) "规则没有解析到条目；请检查选择器、页面是否为静态 HTML、链接是否为 HTTP(S)。"
                                            else "解析到 ${entries.size} 条；首条：${entries.first().title}${if (entries.first().cmsLines.isNotEmpty()) "（${entries.first().cmsLines.first().episodes.size} 集）" else ""}"
                                        },
                                        onFailure = { "测试失败：${it.message?.take(180) ?: "未知错误"}" },
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            if (testingHtml) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Text("测试规则")
                        }
                    }
                    if (testResult.isNotBlank()) {
                        Text(
                            testResult,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (testResult.startsWith("解析到")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (endpoint.startsWith("http://", true)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("允许未加密的局域网请求", style = MaterialTheme.typography.bodyMedium)
                            Text("仅私有地址可用；请求头可能以明文传输，不要用于公共 Wi-Fi。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        QfSwitch(checked = allowInsecureHttp, onCheckedChange = { allowInsecureHttp = it })
                    }
                }
                if (kind == "JSON") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("GET", "POST").forEach { option ->
                            MochiChip(
                                label = option,
                                selected = method == option,
                                onClick = { method = option },
                            )
                        }
                    }
                    MochiTextField(
                        value = listPath,
                        onValueChange = { listPath = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "列表路径",
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiTextField(
                            value = titlePath,
                            onValueChange = { titlePath = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "标题字段",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = urlPath,
                            onValueChange = { urlPath = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "播放地址字段",
                            singleLine = true,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiTextField(
                            value = coverPath,
                            onValueChange = { coverPath = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "封面字段",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = descriptionPath,
                            onValueChange = { descriptionPath = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "简介字段",
                            singleLine = true,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MochiTextField(
                            value = keywordParam,
                            onValueChange = { keywordParam = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "关键词参数",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = pageParam,
                            onValueChange = { pageParam = it },
                            modifier = Modifier.weight(1f),
                            placeholder = "页码参数",
                            singleLine = true,
                        )
                    }
                    if (method == "POST") MochiTextField(
                        value = postBody,
                        onValueChange = { postBody = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "POST JSON 模板",
                        singleLine = false,
                        maxLines = 4,
                    )
                }
                MochiTextField(
                    value = headersJson,
                    onValueChange = { headersJson = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "请求头 JSON（可选）",
                    singleLine = false,
                    maxLines = 4,
                )
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cleanName = name.trim()
                val cleanEndpoint = endpoint.trim()
                when {
                    cleanName.isBlank() || cleanName.length > 120 -> error = "请填写接口名称（最多 120 个字符）。"
                    !isHttpUrl(cleanEndpoint) || cleanEndpoint.length > 2048 -> error = "公开服务必须使用 HTTPS；HTTP 仅允许 localhost 或私有局域网地址，且地址不能超过 2048 个字符。"
                    cleanEndpoint.startsWith("http://", true) && !allowInsecureHttp -> error = "使用未加密 HTTP 前，请勾选风险确认。"
                    kind == "JSON" && (titlePath.isBlank() || urlPath.isBlank()) -> error = "标题和播放地址字段不能为空。"
                    kind == "HTML" && htmlItemSelector.isBlank() -> error = "HTML 规则源必须填写条目选择器。"
                    kind == "HTML" && htmlTitleSelector.isBlank() -> error = "HTML 规则源必须填写标题选择器。"
                    kind == "HTML" && listOf(htmlItemSelector, htmlTitleSelector, htmlLinkSelector, htmlCoverSelector, htmlDescriptionSelector, htmlEpisodeSelector).any { it.length > 300 } -> error = "HTML 选择器不能超过 300 个字符。"
                    headersJson.length > 8192 -> error = "请求头 JSON 不能超过 8192 个字符。"
                    kind == "JSON" && method == "POST" && postBody.length > 4096 -> error = "POST 模板不能超过 4096 个字符。"
                    runCatching { parseHeaderMap(headersJson) }.isFailure -> error = "请求头必须是 JSON 对象，例如 {\"User-Agent\":\"Qingfeng\"}。"
                    kind == "JSON" && method == "POST" && runCatching { postBody.replace("{keywordJson}", "\"test\"").replace("{keyword}", "test").replace("{page}", "1"); JSONObject(postBody.replace("{keywordJson}", "\"test\"").replace("{keyword}", "test").replace("{page}", "1")) }.isFailure -> error = "POST 模板必须是有效 JSON，并可使用 {keywordJson}、{keyword}、{page} 占位符。"
                    else -> onSave(
                        VideoApiSource(
                            id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                            name = cleanName,
                            kind = kind,
                            endpoint = cleanEndpoint,
                            method = if (kind == "CMS" || kind == "HTML") "GET" else method,
                            listPath = listPath.trim(),
                            titlePath = titlePath.trim(),
                            urlPath = urlPath.trim(),
                            coverPath = coverPath.trim(),
                            descriptionPath = descriptionPath.trim(),
                            keywordParam = keywordParam.trim().ifBlank { "q" },
                            pageParam = pageParam.trim().ifBlank { "page" },
                            headersJson = headersJson.trim().ifBlank { "{}" },
                            postBodyTemplate = postBody,
                            htmlItemSelector = htmlItemSelector.trim(),
                            htmlTitleSelector = htmlTitleSelector.trim().ifBlank { "a" },
                            htmlLinkSelector = htmlLinkSelector.trim().ifBlank { "a" },
                            htmlCoverSelector = htmlCoverSelector.trim().ifBlank { "img" },
                            htmlDescriptionSelector = htmlDescriptionSelector.trim(),
                            htmlEpisodeSelector = htmlEpisodeSelector.trim(),
                        )
                    )
                }
            }) { Text("保存接口") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

/** Stable, non-reversible preference suffix; never persist a media URL as a preference key. */
private fun videoPreferenceKey(prefix: String, mediaUrl: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(mediaUrl.toByteArray(StandardCharsets.UTF_8))
    val suffix = digest.joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xff) }
    return "${prefix}_$suffix"
}

@Composable
private fun VideoPlayerPage(
    entry: VideoEntry,
    player: ExoPlayer,
    isFullscreen: Boolean,
    apiSource: VideoApiSource?,
    onShowSourceInfo: () -> Unit,
    onShowEpisodes: () -> Unit = {},
    onCast: () -> Unit = {},
    queuePositionLabel: String = "",
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterFloatingWindow: () -> Unit = {},
    onPlayPrevious: () -> Unit,
    onPlayNext: () -> Unit,
    onDownload: () -> Unit,
    statusMessage: String,
    statusIsError: Boolean,
    onClearStatus: () -> Unit,
    onPickSubtitle: () -> Unit,
) {
    val context = LocalContext.current
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.5f, 2f)
    val playbackPreferences = remember(context) { context.getSharedPreferences("qf_video_playback_preferences", Context.MODE_PRIVATE) }
    var showSpeedPicker by remember { mutableStateOf(false) }
    var showAudioTracks by remember { mutableStateOf(false) }
    var showSubtitleTracks by remember { mutableStateOf(false) }
    var showVideoQuality by remember { mutableStateOf(false) }
    var showAspectMenu by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var playbackSpeed by remember(entry.url) { mutableStateOf(playbackPreferences.getFloat("speed", 1f).coerceIn(0.5f, 2f)) }
    var resizeMode by remember(entry.url) { mutableStateOf(playbackPreferences.getInt("resize_mode", AspectRatioFrameLayout.RESIZE_MODE_FIT).let { mode ->
        if (mode in setOf(AspectRatioFrameLayout.RESIZE_MODE_FIT, AspectRatioFrameLayout.RESIZE_MODE_FILL, AspectRatioFrameLayout.RESIZE_MODE_ZOOM)) mode else AspectRatioFrameLayout.RESIZE_MODE_FIT
    }) }
    var autoPlayNext by remember(context) { mutableStateOf(playbackPreferences.getBoolean("auto_play_next", false)) }
    var sleepTimerEndMs by rememberSaveable(entry.url) { mutableStateOf(0L) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var livePositionMs by remember(entry.url) { mutableStateOf(entry.positionMs.coerceAtLeast(0L)) }
    var liveDurationMs by remember(entry.url) { mutableStateOf(entry.durationMs.coerceAtLeast(0L)) }
    var isPlaying by remember(entry.url) { mutableStateOf(player.isPlaying) }
    var scrubProgress by remember(entry.url) { mutableStateOf<Float?>(null) }
    var fullscreenControlsVisible by rememberSaveable(entry.url) { mutableStateOf(true) }
    var fullscreenControlsRevision by remember(entry.url) { mutableStateOf(0) }
    var timerNotice by remember(entry.url) { mutableStateOf("") }
    var showSubtitleAppearance by remember { mutableStateOf(false) }
    // Store per-video subtitle settings under a URL digest so credentials/query tokens never
    // become visible in SharedPreferences keys. Legacy global values remain migration defaults.
    val subtitleTextSizeKey = remember(entry.url) { videoPreferenceKey("subtitle_text_size_sp", entry.url) }
    val subtitleBackgroundOpacityKey = remember(entry.url) { videoPreferenceKey("subtitle_background_opacity", entry.url) }
    var subtitleTextSizeSp by remember(entry.url) {
        mutableStateOf(
            playbackPreferences.getFloat(
                subtitleTextSizeKey,
                playbackPreferences.getFloat("subtitle_text_size_sp", 18f),
            ).coerceIn(14f, 32f)
        )
    }
    var subtitleBackgroundOpacity by remember(entry.url) {
        mutableStateOf(
            playbackPreferences.getFloat(
                subtitleBackgroundOpacityKey,
                playbackPreferences.getFloat("subtitle_background_opacity", 0.62f),
            ).coerceIn(0.15f, 0.92f)
        )
    }
    var fullscreenViewportSize by remember(entry.url) { mutableStateOf(IntSize.Zero) }
    var gestureHint by remember(entry.url) { mutableStateOf("") }
    var gestureHintRevision by remember(entry.url) { mutableStateOf(0) }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val hostActivity = remember(context) { context.findActivity() }
    val latestGestureDuration = rememberUpdatedState(liveDurationMs)

    fun revealFullscreenControls() {
        fullscreenControlsVisible = true
        fullscreenControlsRevision++
    }
    fun applySubtitleAppearance(view: PlayerView) {
        view.subtitleView?.apply {
            setApplyEmbeddedStyles(false)
            setApplyEmbeddedFontSizes(false)
            setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleTextSizeSp)
            setStyle(
                CaptionStyleCompat(
                    PlatformColor.WHITE,
                    PlatformColor.argb((subtitleBackgroundOpacity * 255f).toInt().coerceIn(0, 255), 0, 0, 0),
                    PlatformColor.TRANSPARENT,
                    CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                    PlatformColor.BLACK,
                    Typeface.DEFAULT_BOLD,
                )
            )
        }
    }
    val primaryPlayInteraction = remember(entry.url) { MutableInteractionSource() }
    val primaryPlayPressed by primaryPlayInteraction.collectIsPressedAsState()
    val primaryPlayScale by animateFloatAsState(
        targetValue = if (motionEnabled && primaryPlayPressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = if (motionEnabled) (130 * motionScale).toInt().coerceAtLeast(1) else 0),
        label = "video_primary_play_press_scale",
    )

    LaunchedEffect(entry.url, playbackSpeed) {
        player.setPlaybackSpeed(playbackSpeed)
        playbackPreferences.edit().putFloat("speed", playbackSpeed).apply()
    }
    LaunchedEffect(entry.url, resizeMode) {
        playbackPreferences.edit().putInt("resize_mode", resizeMode).apply()
    }
    LaunchedEffect(entry.url, subtitleTextSizeSp, subtitleBackgroundOpacity) {
        playbackPreferences.edit()
            .putFloat(subtitleTextSizeKey, subtitleTextSizeSp.coerceIn(14f, 32f))
            .putFloat(subtitleBackgroundOpacityKey, subtitleBackgroundOpacity.coerceIn(0.15f, 0.92f))
            .apply()
    }
    LaunchedEffect(gestureHintRevision) {
        if (gestureHint.isNotBlank()) {
            delay(900L)
            gestureHint = ""
        }
    }
    LaunchedEffect(player, entry.url) {
        while (true) {
            livePositionMs = player.currentPosition.coerceAtLeast(0L)
            liveDurationMs = player.duration.takeIf { it > 0L } ?: entry.durationMs.coerceAtLeast(0L)
            isPlaying = player.isPlaying
            delay(500L)
        }
    }
    LaunchedEffect(sleepTimerEndMs, entry.url) {
        if (sleepTimerEndMs <= 0L) return@LaunchedEffect
        while (sleepTimerEndMs > 0L) {
            nowMs = System.currentTimeMillis()
            if (nowMs >= sleepTimerEndMs) {
                player.pause()
                sleepTimerEndMs = 0L
                timerNotice = "定时关闭已生效，播放已暂停。"
                break
            }
            delay(1_000L)
        }
    }
    LaunchedEffect(isFullscreen) {
        if (isFullscreen) revealFullscreenControls()
        else fullscreenControlsVisible = true
    }
    LaunchedEffect(isFullscreen, fullscreenControlsVisible, fullscreenControlsRevision) {
        if (isFullscreen && fullscreenControlsVisible) {
            delay(4_500L)
            fullscreenControlsVisible = false
        }
    }

    val latestPlayNext by rememberUpdatedState(onPlayNext)
    DisposableEffect(player, autoPlayNext) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && autoPlayNext) latestPlayNext()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    var tracksVersion by remember { mutableStateOf(0) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) { tracksVersion++ }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    // Read this state so the track-picker menus recompose when Media3 reports a new manifest/track set.
    @Suppress("UNUSED_VARIABLE") val observedTrackRevision = tracksVersion

    val originalScreenBrightness = remember(entry.url) {
        hostActivity?.window?.attributes?.screenBrightness ?: -1f
    }
    val originalOrientation = remember(hostActivity) {
        hostActivity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    DisposableEffect(isFullscreen, hostActivity) {
        val window = hostActivity?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        if (isFullscreen) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            // 全屏锁定横屏沉浸：旧实现只隐藏系统栏，竖屏点全屏后仍是竖屏黑边+控件挤在上下，画面很小。
            runCatching { hostActivity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE }
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            runCatching { hostActivity?.requestedOrientation = originalOrientation }
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            runCatching { hostActivity?.requestedOrientation = originalOrientation }
            window?.let { targetWindow ->
                val attributes = targetWindow.attributes
                attributes.screenBrightness = originalScreenBrightness
                targetWindow.attributes = attributes
            }
        }
    }

    if (showSpeedPicker) {
        AlertDialog(
            onDismissRequest = { showSpeedPicker = false },
            title = { Text("播放速度") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { speed ->
                        TextButton(onClick = { playbackSpeed = speed; player.setPlaybackSpeed(speed); showSpeedPicker = false }) {
                            Text("${speed}×${if (playbackSpeed == speed) "  ·  当前" else ""}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeedPicker = false }) { Text("完成") } },
        )
    }

    if (showAudioTracks) {
        AlertDialog(
            onDismissRequest = { showAudioTracks = false },
            title = { Text("音轨选择") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    TextButton(
                        onClick = {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_AUDIO).build()
                            showAudioTracks = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("自动选择音轨") }
                    var count = 0
                    player.currentTracks.groups.forEach { group ->
                        if (group.type == C.TRACK_TYPE_AUDIO) {
                            for (i in 0 until group.length) {
                                count++
                                val format = group.getTrackFormat(i)
                                val title = format.label?.takeIf { it.isNotBlank() }
                                    ?: format.language?.takeIf { it.isNotBlank() }?.let { "音轨 · $it" }
                                    ?: "音轨 $count"
                                val details = buildList {
                                    format.language?.takeIf { it.isNotBlank() && it != title }?.let(::add)
                                    if (format.channelCount > 0) add("${format.channelCount} 声道")
                                    if (format.sampleRate > 0) add("${format.sampleRate / 1000} kHz")
                                    if (format.bitrate > 0) add("${format.bitrate / 1000} kbps")
                                }.joinToString(" · ")
                                TextButton(onClick = {
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(i))).build()
                                    showAudioTracks = false
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text("$title${if (group.isTrackSelected(i)) "  ·  当前" else ""}")
                                        if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    if (count == 0) Text("当前流没有提供可切换的音轨。", Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showAudioTracks = false }) { Text("关闭") } },
        )
    }

    if (showSubtitleTracks) {
        AlertDialog(
            onDismissRequest = { showSubtitleTracks = false },
            title = { Text("内嵌字幕轨道") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    TextButton(
                        onClick = {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .build()
                            showSubtitleTracks = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("自动选择字幕") }
                    TextButton(
                        onClick = {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                            showSubtitleTracks = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("关闭内嵌字幕") }
                    var count = 0
                    player.currentTracks.groups.forEach { group ->
                        if (group.type == C.TRACK_TYPE_TEXT) {
                            for (i in 0 until group.length) {
                                count++
                                val format = group.getTrackFormat(i)
                                val label = format.label?.takeIf { it.isNotBlank() } ?: format.language?.takeIf { it.isNotBlank() } ?: "字幕 $count"
                                val subtitleDetails = buildList {
                                    format.language?.takeIf { it.isNotBlank() }?.let(::add)
                                    format.sampleMimeType?.takeIf { it.isNotBlank() }?.let(::add)
                                    if (format.selectionFlags and C.SELECTION_FLAG_DEFAULT != 0) add("默认")
                                    if (format.selectionFlags and C.SELECTION_FLAG_FORCED != 0) add("强制字幕")
                                    if (format.selectionFlags and C.SELECTION_FLAG_AUTOSELECT != 0) add("可自动选择")
                                }.distinct().joinToString(" · ")
                                TextButton(onClick = {
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(i))).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
                                    showSubtitleTracks = false
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text("$label${if (group.isTrackSelected(i)) "  ·  当前" else ""}")
                                        if (subtitleDetails.isNotBlank()) Text(subtitleDetails, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    if (count == 0) Text("当前视频没有内嵌字幕轨道；可以加载本地 SRT / VTT / ASS 文件。", Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showSubtitleTracks = false }) { Text("关闭") } },
        )
    }

    if (showVideoQuality) {
        AlertDialog(
            onDismissRequest = { showVideoQuality = false },
            title = { Text("画质 / 分辨率") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    TextButton(
                        onClick = {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_VIDEO).build()
                            showVideoQuality = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("自动选择画质") }
                    var count = 0
                    player.currentTracks.groups.forEach { group ->
                        if (group.type == C.TRACK_TYPE_VIDEO) {
                            for (i in 0 until group.length) {
                                count++
                                val format = group.getTrackFormat(i)
                                val label = if (format.height > 0) "${format.height}p" else format.label?.ifBlank { null } ?: "视频轨道 $count"
                                val details = buildList {
                                    if (format.width > 0 && format.height > 0) add("${format.width} × ${format.height}")
                                    if (format.frameRate > 0f) add("${format.frameRate.toInt()} fps")
                                    if (format.bitrate > 0) add("${format.bitrate / 1_000_000} Mbps")
                                }.joinToString(" · ")
                                TextButton(onClick = {
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(i))).build()
                                    showVideoQuality = false
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text("$label${if (group.isTrackSelected(i)) "  ·  当前" else ""}")
                                        if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    if (count == 0) Text("媒体源未提供可切换的视频画质轨道。", Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showVideoQuality = false }) { Text("关闭") } },
        )
    }

    if (showSleepTimer) {
        AlertDialog(
            onDismissRequest = { showSleepTimer = false },
            title = { Text("定时关闭") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { sleepTimerEndMs = 0L; timerNotice = "已关闭定时器。"; showSleepTimer = false }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (sleepTimerEndMs == 0L) "关闭定时器 · 当前" else "关闭定时器")
                    }
                    listOf(15, 30, 45, 60, 90).forEach { minutes ->
                        TextButton(
                            onClick = {
                                sleepTimerEndMs = System.currentTimeMillis() + minutes * 60_000L
                                nowMs = System.currentTimeMillis()
                                timerNotice = "将在 $minutes 分钟后暂停播放。"
                                showSleepTimer = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("${minutes} 分钟后暂停") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleepTimer = false }) { Text("取消") } },
        )
    }

    if (showAspectMenu) {
        AlertDialog(
            onDismissRequest = { showAspectMenu = false },
            title = { Text("画面比例") },
            text = {
                Column {
                    listOf(
                        "适应画面" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
                        "填满画面" to AspectRatioFrameLayout.RESIZE_MODE_FILL,
                        "裁切铺满" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                    ).forEach { (label, mode) ->
                        TextButton(onClick = { resizeMode = mode; showAspectMenu = false }) { Text("$label${if (resizeMode == mode) "  ·  当前" else ""}") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAspectMenu = false }) { Text("完成") } },
        )
    }

    if (showSubtitleAppearance) {
        AlertDialog(
            onDismissRequest = { showSubtitleAppearance = false },
            title = { Text("字幕样式") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("字号 ${subtitleTextSizeSp.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                    QfSlider(
                        value = subtitleTextSizeSp,
                        onValueChange = { subtitleTextSizeSp = it.coerceIn(14f, 32f) },
                        valueRange = 14f..32f,
                    )
                    Text("字幕背景 ${ (subtitleBackgroundOpacity * 100f).toInt() }%", style = MaterialTheme.typography.labelLarge)
                    QfSlider(
                        value = subtitleBackgroundOpacity,
                        onValueChange = { subtitleBackgroundOpacity = it.coerceIn(0.15f, 0.92f) },
                        valueRange = 0.15f..0.92f,
                    )
                    Text("样式会同时应用于内嵌字幕和当前加载的外挂字幕，并按视频记忆。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showSubtitleAppearance = false }) { Text("完成") } },
            dismissButton = { TextButton(onClick = { subtitleTextSizeSp = 18f; subtitleBackgroundOpacity = 0.62f }) { Text("恢复默认") } },
        )
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    fun seekRelative(deltaMs: Long) {
        val duration = player.duration
        val target = (player.currentPosition + deltaMs).let {
            if (duration > 0L) it.coerceIn(0L, duration) else it.coerceAtLeast(0L)
        }
        player.seekTo(target)
    }
    fun togglePlayback() {
        if (player.isPlaying) player.pause() else player.play()
    }
    // 把原来横向滚动的一长排胶囊改成两列网格：窄屏不用来回横滑，也避免 6 个图标挤在一条播放控制栏。
    val playerSettingsActions: List<Pair<String, () -> Unit>> = buildList {
        add("倍速 ${playbackSpeed}×" to { showSpeedPicker = true })
        add("画质" to { showVideoQuality = true })
        add("音轨" to { showAudioTracks = true })
        add("内嵌字幕" to { showSubtitleTracks = true })
        add("加载字幕" to onPickSubtitle)
        add("字幕样式" to { showSubtitleAppearance = true })
        add("画面比例" to { showAspectMenu = true })
        add("小窗播放" to onEnterFloatingWindow)
        if (!entry.local) {
            add("投屏到电视" to onCast)
            add("下载到本机" to onDownload)
        }
        if (apiSource != null) add("接口信息" to onShowSourceInfo)
        if (entry.cmsLines.isNotEmpty()) add("选集" to onShowEpisodes)
    }
    val playDuration = liveDurationMs.takeIf { it > 0L } ?: entry.durationMs.takeIf { it > 0L } ?: player.duration
    val onRetryPlayback: () -> Unit = {
        onClearStatus()
        player.prepare()
        player.playWhenReady = true
    }

    if (isFullscreen) {
        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .onSizeChanged { fullscreenViewportSize = it },
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext -> PlayerView(viewContext).apply {
                    this.player = player
                    useController = false
                    this.resizeMode = resizeMode
                    keepScreenOn = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    applySubtitleAppearance(this)
                } },
                update = {
                    it.resizeMode = resizeMode
                    it.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    applySubtitleAppearance(it)
                },
            )
            // Tap the cinema canvas to reveal or hide the custom overlay. Controls are separate
            // Compose surfaces, so they remain accessible without exposing Media3's duplicate UI.
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(isFullscreen, fullscreenControlsVisible, entry.url, fullscreenViewportSize) {
                        if (!fullscreenControlsVisible) {
                            val axisLockPx = 26.dp.toPx()
                            var dragStartX = 0f
                            var dragAxis = 0 // 1 = timeline, 2 = brightness/volume
                            var totalX = 0f
                            var totalY = 0f
                            var startPosition = 0L
                            var targetPosition = 0L
                            var startBrightness = 0.5f
                            var startVolume = 0
                            var maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            detectDragGestures(
                                onDragStart = { offset ->
                                    dragStartX = offset.x
                                    dragAxis = 0
                                    totalX = 0f
                                    totalY = 0f
                                    startPosition = player.currentPosition.coerceAtLeast(0L)
                                    targetPosition = startPosition
                                    val currentBrightness = hostActivity?.window?.attributes?.screenBrightness ?: -1f
                                    startBrightness = if (currentBrightness >= 0f) currentBrightness else runCatching {
                                        android.provider.Settings.System.getInt(
                                            context.contentResolver,
                                            android.provider.Settings.System.SCREEN_BRIGHTNESS,
                                            128,
                                        ) / 255f
                                    }.getOrDefault(0.5f).coerceIn(0.05f, 1f)
                                    startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                },
                                onDragEnd = {
                                    if (dragAxis == 1 && latestGestureDuration.value > 0L) {
                                        player.seekTo(targetPosition.coerceIn(0L, latestGestureDuration.value))
                                        gestureHint = "定位到 ${formatVideoTime(targetPosition)}"
                                        gestureHintRevision++
                                    }
                                },
                                onDragCancel = { dragAxis = 0 },
                            ) { change, dragAmount ->
                                totalX += dragAmount.x
                                totalY += dragAmount.y
                                if (dragAxis == 0) {
                                    dragAxis = when {
                                        kotlin.math.abs(totalX) > axisLockPx && kotlin.math.abs(totalX) > kotlin.math.abs(totalY) -> 1
                                        kotlin.math.abs(totalY) > axisLockPx && kotlin.math.abs(totalY) > kotlin.math.abs(totalX) -> 2
                                        else -> 0
                                    }
                                }
                                val width = fullscreenViewportSize.width.coerceAtLeast(1)
                                val height = fullscreenViewportSize.height.coerceAtLeast(1)
                                when (dragAxis) {
                                    1 -> {
                                        val duration = latestGestureDuration.value
                                        if (duration > 0L) {
                                            val offsetMs = (totalX / width.toFloat() * duration * 0.55f).toLong()
                                            targetPosition = (startPosition + offsetMs).coerceIn(0L, duration)
                                            gestureHint = "定位 ${formatVideoTime(targetPosition)}"
                                            gestureHintRevision++
                                        }
                                    }
                                    2 -> {
                                        if (dragStartX < width / 2f) {
                                            val next = (startBrightness - totalY / height.toFloat() * 1.25f).coerceIn(0.05f, 1f)
                                            hostActivity?.window?.let { targetWindow ->
                                                val attributes = targetWindow.attributes
                                                attributes.screenBrightness = next
                                                targetWindow.attributes = attributes
                                            }
                                            gestureHint = "亮度 ${(next * 100f).toInt()}%"
                                        } else {
                                            val changeBy = (-totalY / height.toFloat() * maxVolume * 1.45f).toInt()
                                            val next = (startVolume + changeBy).coerceIn(0, maxVolume)
                                            if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) != next) {
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                            }
                                            gestureHint = "音量 $next / $maxVolume"
                                        }
                                        gestureHintRevision++
                                    }
                                }
                                change.consume()
                            }
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (fullscreenControlsVisible) fullscreenControlsVisible = false else revealFullscreenControls()
                    }
            )
            AnimatedVisibility(
                visible = gestureHint.isNotBlank(),
                enter = if (motionEnabled) fadeIn(tween(120)) + scaleIn(initialScale = 0.94f, animationSpec = tween(150)) else EnterTransition.None,
                exit = if (motionEnabled) fadeOut(tween(120)) + scaleOut(targetScale = 0.96f, animationSpec = tween(120)) else ExitTransition.None,
                modifier = Modifier.align(Alignment.Center),
            ) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color.Black.copy(alpha = 0.72f), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))) {
                    Text(gestureHint, Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            }
            AnimatedVisibility(
                visible = fullscreenControlsVisible,
                enter = if (motionEnabled) fadeIn(tween((180 * motionScale).toInt().coerceAtLeast(1))) + slideInVertically(tween((200 * motionScale).toInt().coerceAtLeast(1))) { -it / 4 } else EnterTransition.None,
                exit = if (motionEnabled) fadeOut(tween((120 * motionScale).toInt().coerceAtLeast(1))) + slideOutVertically(tween((140 * motionScale).toInt().coerceAtLeast(1))) { -it / 5 } else ExitTransition.None,
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(onClick = onToggleFullscreen, shape = CircleShape, color = Color.Black.copy(alpha = 0.62f), modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.FullscreenExit, contentDescription = "退出全屏", tint = Color.White) }
                    }
                    Column(Modifier.weight(1f)) {
                        Text("正在播放", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
                        Text(entry.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (apiSource != null) {
                        IconButton(onClick = { onShowSourceInfo(); revealFullscreenControls() }) {
                            Icon(Icons.Default.SettingsEthernet, contentDescription = "接口信息", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = { onCast(); revealFullscreenControls() }) {
                        Icon(Icons.Default.Tv, contentDescription = "投屏到电视", tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                    Surface(onClick = { showSpeedPicker = true; revealFullscreenControls() }, shape = RoundedCornerShape(12.dp), color = Color.Black.copy(alpha = 0.62f)) {
                        Text("${playbackSpeed}×", Modifier.padding(horizontal = 12.dp, vertical = 11.dp), color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                    Surface(
                        onClick = { showSleepTimer = true; revealFullscreenControls() },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                    ) {
                        Text(
                            if (sleepTimerEndMs > 0L) "定时 ${(((sleepTimerEndMs - nowMs).coerceAtLeast(0L) + 59_999L) / 60_000L)}分" else "定时",
                            Modifier.padding(horizontal = 10.dp, vertical = 11.dp), color = Color.White, style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = fullscreenControlsVisible,
                enter = if (motionEnabled) fadeIn(tween((190 * motionScale).toInt().coerceAtLeast(1))) + slideInVertically(tween((210 * motionScale).toInt().coerceAtLeast(1))) { it / 4 } else EnterTransition.None,
                exit = if (motionEnabled) fadeOut(tween((120 * motionScale).toInt().coerceAtLeast(1))) + slideOutVertically(tween((150 * motionScale).toInt().coerceAtLeast(1))) { it / 5 } else ExitTransition.None,
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Box(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val duration = liveDurationMs.coerceAtLeast(0L)
                    val actualProgress = if (duration > 0L) (livePositionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
                    Column(
                        Modifier.fillMaxWidth().widthIn(max = 720.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xCC101014))
                            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)), RoundedCornerShape(22.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formatVideoTime(livePositionMs), color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.labelSmall)
                            QfSlider(
                                value = scrubProgress ?: actualProgress,
                                onValueChange = { value ->
                                    scrubProgress = value
                                    revealFullscreenControls()
                                },
                                onValueChangeFinished = {
                                    scrubProgress?.let { progress ->
                                        if (duration > 0L) player.seekTo((duration * progress).toLong().coerceIn(0L, duration))
                                    }
                                    scrubProgress = null
                                    revealFullscreenControls()
                                },
                                enabled = duration > 0L,
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            )
                            Text(formatVideoTime(duration), color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.labelSmall)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onPlayPrevious(); revealFullscreenControls() }, modifier = Modifier.size(46.dp)) {
                                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "上一条", tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                                IconButton(onClick = { seekRelative(-10_000L); revealFullscreenControls() }, modifier = Modifier.size(46.dp)) {
                                    Icon(Icons.Default.FastRewind, contentDescription = "后退十秒", tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                Surface(
                                    onClick = {
                                        togglePlayback()
                                        revealFullscreenControls()
                                    },
                                    shape = CircleShape,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp).size(54.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = if (isPlaying) "暂停" else "播放", tint = Color(0xFF15151A), modifier = Modifier.size(30.dp))
                                    }
                                }
                                IconButton(onClick = { seekRelative(10_000L); revealFullscreenControls() }, modifier = Modifier.size(46.dp)) {
                                    Icon(Icons.Default.FastForward, contentDescription = "前进十秒", tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                                IconButton(onClick = { onPlayNext(); revealFullscreenControls() }, modifier = Modifier.size(46.dp)) {
                                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "下一条", tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (entry.cmsLines.isNotEmpty()) {
                                    IconButton(onClick = { onShowEpisodes(); revealFullscreenControls() }, modifier = Modifier.size(46.dp)) {
                                        Icon(Icons.Default.VideoLibrary, contentDescription = "选集", tint = Color.White, modifier = Modifier.size(24.dp))
                                    }
                                }
                                IconButton(onClick = { onEnterFloatingWindow(); revealFullscreenControls() }, modifier = Modifier.size(46.dp)) {
                                    Icon(Icons.Default.PictureInPictureAlt, contentDescription = VIDEO_FLOATING_WINDOW_TITLE, tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    } else if (isLandscape) {
        // 横屏（未全屏）：左侧视频按可用高度铺满，右侧信息/设置独立滚动；不再用 16:9 整宽把屏幕高度吃光。
        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Box(
                Modifier.weight(0.58f).fillMaxHeight().background(Color.Black),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            this.player = player
                            useController = true
                            controllerShowTimeoutMs = 5_000
                            this.resizeMode = resizeMode
                            keepScreenOn = true
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                            applySubtitleAppearance(this)
                        }
                    },
                    update = {
                        it.resizeMode = resizeMode
                        it.controllerShowTimeoutMs = 5_000
                        it.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        applySubtitleAppearance(it)
                    },
                )
            }
            Column(
                Modifier.weight(0.42f).fillMaxHeight().statusBarsPadding().navigationBarsPadding()
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text("正在播放", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(entry.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.Fullscreen, contentDescription = "全屏播放", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                VideoPlayerStatusBlock(
                    message = statusMessage,
                    isError = statusIsError,
                    motionEnabled = motionEnabled,
                    motionScale = motionScale,
                    onClear = onClearStatus,
                    onRetry = onRetryPlayback,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SourceTag(if (entry.local) "本地视频" else "网络媒体")
                    if (entry.sourceLabel.isNotBlank()) {
                        if (apiSource != null) {
                            Surface(
                                onClick = onShowSourceInfo,
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            ) {
                                Text(
                                    "接口 · ${entry.sourceLabel}",
                                    Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else SourceTag(entry.sourceLabel)
                    } else if (entry.sourceId.isNotBlank()) SourceTag("来源已绑定")
                    if (playDuration > 0L) SourceTag("${formatVideoTime(livePositionMs)} / ${formatVideoTime(playDuration)}")
                    if (queuePositionLabel.isNotBlank()) SourceTag(queuePositionLabel)
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (playDuration > 0L) {
                            VideoPlaybackProgress(
                                positionMs = livePositionMs,
                                durationMs = playDuration,
                                motionEnabled = motionEnabled,
                                motionScale = motionScale,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                        VideoTransportButtons(
                            isPlaying = isPlaying,
                            playInteraction = primaryPlayInteraction,
                            playScale = primaryPlayScale,
                            onPrevious = onPlayPrevious,
                            onRewind = { seekRelative(-10_000L) },
                            onPlayPause = { togglePlayback() },
                            onForward = { seekRelative(10_000L) },
                            onNext = onPlayNext,
                            compact = true,
                        )
                    }
                }
                AnimatedVisibility(
                    visible = timerNotice.isNotBlank(),
                    enter = if (motionEnabled) fadeIn(tween((180 * motionScale).toInt().coerceAtLeast(1))) +
                        slideInVertically(animationSpec = tween((180 * motionScale).toInt().coerceAtLeast(1))) { it / 5 }
                        else EnterTransition.None,
                    exit = if (motionEnabled) fadeOut(tween((120 * motionScale).toInt().coerceAtLeast(1))) +
                        slideOutVertically(animationSpec = tween((130 * motionScale).toInt().coerceAtLeast(1))) { it / 6 }
                        else ExitTransition.None,
                ) {
                    Text(timerNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("播放设置", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("点按调整", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    VideoSettingsActionGrid(playerSettingsActions)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("自动播放下一条", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(if (autoPlayNext) "播放结束后自动继续" else "播放结束后停留当前视频", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        QfSwitch(
                            checked = autoPlayNext,
                            onCheckedChange = {
                                autoPlayNext = it
                                playbackPreferences.edit().putBoolean("auto_play_next", it).apply()
                            },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("定时关闭", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text(
                                if (sleepTimerEndMs > 0L) "约 ${(((sleepTimerEndMs - nowMs).coerceAtLeast(0L) + 59_999L) / 60_000L)} 分钟后暂停" else "适合睡前观看",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { showSleepTimer = true }, shape = RoundedCornerShape(12.dp)) { Text(if (sleepTimerEndMs > 0L) "调整" else "设置") }
                    }
                }
                if (entry.description.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("简介", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回媒体列表") }
            }
        }
    } else {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // 竖屏顶栏只保留返回/标题/全屏，其它操作收进下方两列设置网格，避免窄屏图标挤成一排。
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        "正在播放",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggleFullscreen) {
                    Icon(Icons.Default.Fullscreen, contentDescription = "全屏播放", tint = MaterialTheme.colorScheme.primary)
                }
            }

            // 稳定的 16:9 银幕，竖屏下优先保证视频面积。
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .aspectRatio(16f / 9f)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        PlayerView(viewContext).apply {
                            this.player = player
                            useController = true
                            controllerShowTimeoutMs = 5_000
                            this.resizeMode = resizeMode
                            keepScreenOn = true
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                            applySubtitleAppearance(this)
                        }
                    },
                    update = {
                        it.resizeMode = resizeMode
                        it.controllerShowTimeoutMs = 5_000
                        it.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        applySubtitleAppearance(it)
                    },
                )
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VideoPlayerStatusBlock(
                    message = statusMessage,
                    isError = statusIsError,
                    motionEnabled = motionEnabled,
                    motionScale = motionScale,
                    onClear = onClearStatus,
                    onRetry = onRetryPlayback,
                )
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        entry.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SourceTag(if (entry.local) "本地视频" else "网络媒体")
                        if (entry.sourceLabel.isNotBlank()) {
                            if (apiSource != null) {
                                Surface(
                                    onClick = onShowSourceInfo,
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                ) {
                                    Text(
                                        "接口 · ${entry.sourceLabel}",
                                        Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else SourceTag(entry.sourceLabel)
                        } else if (entry.sourceId.isNotBlank()) SourceTag("来源已绑定")
                        if (playDuration > 0L) SourceTag("${formatVideoTime(livePositionMs)} / ${formatVideoTime(playDuration)}")
                        if (queuePositionLabel.isNotBlank()) SourceTag(queuePositionLabel)
                    }
                }

                // 进度条与播放控制合并为一张卡，主操作只保留 5 个核心按钮；其余入口进下方设置网格。
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        if (playDuration > 0L) {
                            VideoPlaybackProgress(
                                positionMs = livePositionMs,
                                durationMs = playDuration,
                                motionEnabled = motionEnabled,
                                motionScale = motionScale,
                            )
                        }
                        VideoTransportButtons(
                            isPlaying = isPlaying,
                            playInteraction = primaryPlayInteraction,
                            playScale = primaryPlayScale,
                            onPrevious = onPlayPrevious,
                            onRewind = { seekRelative(-10_000L) },
                            onPlayPause = { togglePlayback() },
                            onForward = { seekRelative(10_000L) },
                            onNext = onPlayNext,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = timerNotice.isNotBlank(),
                    enter = if (motionEnabled) fadeIn(tween((180 * motionScale).toInt().coerceAtLeast(1))) +
                        slideInVertically(animationSpec = tween((180 * motionScale).toInt().coerceAtLeast(1))) { it / 5 }
                        else EnterTransition.None,
                    exit = if (motionEnabled) fadeOut(tween((120 * motionScale).toInt().coerceAtLeast(1))) +
                        slideOutVertically(animationSpec = tween((130 * motionScale).toInt().coerceAtLeast(1))) { it / 6 }
                        else ExitTransition.None,
                ) {
                    Text(timerNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("播放设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("点按调整", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    VideoSettingsActionGrid(playerSettingsActions)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("自动播放下一条", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(if (autoPlayNext) "播放结束后自动继续" else "播放结束后停留当前视频", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        QfSwitch(
                            checked = autoPlayNext,
                            onCheckedChange = {
                                autoPlayNext = it
                                playbackPreferences.edit().putBoolean("auto_play_next", it).apply()
                            },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("定时关闭", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                if (sleepTimerEndMs > 0L) "约 ${(((sleepTimerEndMs - nowMs).coerceAtLeast(0L) + 59_999L) / 60_000L)} 分钟后暂停" else "适合睡前观看",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { showSleepTimer = true }, shape = RoundedCornerShape(12.dp)) { Text(if (sleepTimerEndMs > 0L) "调整" else "设置") }
                    }
                }

                if (entry.description.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("简介", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(entry.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回媒体列表") }
            }
        }
    }
}

@Composable
private fun VideoSettingsActionGrid(actions: List<Pair<String, () -> Unit>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(2).forEach { rowActions ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowActions.forEach { (label, onClick) ->
                    OutlinedButton(
                        onClick = onClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    }
                }
                if (rowActions.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun VideoTransportButtons(
    isPlaying: Boolean,
    playInteraction: MutableInteractionSource,
    playScale: Float,
    onPrevious: () -> Unit,
    onRewind: () -> Unit,
    onPlayPause: () -> Unit,
    onForward: () -> Unit,
    onNext: () -> Unit,
    compact: Boolean = false,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "上一条", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(28.dp))
        }
        IconButton(onClick = onRewind, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.FastRewind, contentDescription = "后退十秒", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
        }
        Surface(
            onClick = onPlayPause,
            interactionSource = playInteraction,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(if (compact) 54.dp else 60.dp).graphicsLayer {
                scaleX = playScale
                scaleY = playScale
            },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "暂停" else "播放",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(if (compact) 28.dp else 32.dp),
                )
            }
        }
        IconButton(onClick = onForward, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.FastForward, contentDescription = "前进十秒", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
        }
        IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = "下一条", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun VideoPlaybackProgress(
    positionMs: Long,
    durationMs: Long,
    motionEnabled: Boolean,
    motionScale: Float,
    modifier: Modifier = Modifier,
) {
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = if (motionEnabled) (240 * motionScale).toInt().coerceAtLeast(1) else 0),
        label = "video_playback_progress",
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        LinearProgressIndicator(
            progress = animatedProgress,
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatVideoTime(positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatVideoTime(durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun VideoPlayerStatusBlock(
    message: String,
    isError: Boolean,
    motionEnabled: Boolean,
    motionScale: Float,
    onClear: () -> Unit,
    onRetry: () -> Unit,
) {
    AnimatedVisibility(
        visible = message.isNotBlank(),
        enter = if (motionEnabled) fadeIn(tween((180 * motionScale).toInt().coerceAtLeast(1))) +
            expandVertically(animationSpec = tween((190 * motionScale).toInt().coerceAtLeast(1)))
            else EnterTransition.None,
        exit = if (motionEnabled) fadeOut(tween((120 * motionScale).toInt().coerceAtLeast(1))) +
            shrinkVertically(animationSpec = tween((150 * motionScale).toInt().coerceAtLeast(1)))
            else ExitTransition.None,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VideoStatusCard(message, warning = isError)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (isError) {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("重试播放") }
                }
                TextButton(onClick = onClear, modifier = Modifier.weight(1f)) { Text("知道了") }
            }
        }
    }
}

private fun formatVideoTime(milliseconds: Long): String {
    if (milliseconds <= 0L) return "00:00"
    val seconds = milliseconds / 1000L
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainder = seconds % 60L
    return if (hours > 0L) String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", hours, minutes, remainder)
    else String.format(java.util.Locale.ROOT, "%02d:%02d", minutes, remainder)
}


@Composable
private fun VideoServerEditorDialog(
    initial: VideoServerProfile?,
    existingToken: String,
    onDismiss: () -> Unit,
    onSave: (VideoServerProfile, String) -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var kind by remember(initial?.id) { mutableStateOf(initial?.kind ?: "Jellyfin") }
    var baseUrl by remember(initial?.id) { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var token by remember(initial?.id) { mutableStateOf(existingToken) }
    var error by remember(initial?.id) { mutableStateOf("") }
    var allowInsecureHttp by remember(initial?.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "连接媒体服务器" else "编辑媒体服务器") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("支持 Jellyfin / Emby 的 API Key，以及 Plex 的访问令牌。请只填你自己管理或获准访问的服务器凭据。媒体流不会经过项目方服务器。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Jellyfin", "Emby", "Plex").forEach { option -> MochiChip(
                        label = option,
                        selected = kind == option,
                        onClick = { kind = option },
                    ) }
                }
                MochiTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "显示名称",
                    singleLine = true,
                )
                MochiTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it; if (!it.startsWith("http://", true)) allowInsecureHttp = false },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "https://media.example.org:8096",
                    singleLine = false,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                if (baseUrl.startsWith("http://", true)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("允许未加密的局域网连接", style = MaterialTheme.typography.bodyMedium)
                            Text("仅 localhost/私有局域网地址可保存；令牌会在网络上以明文发送。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        QfSwitch(checked = allowInsecureHttp, onCheckedChange = { allowInsecureHttp = it })
                    }
                }
                MochiTextField(
                    value = token,
                    onValueChange = { token = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "API Key",
                    singleLine = true,
                    secure = true,
                )
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cleanBase = sanitizeVideoUrl(baseUrl.trim()).trimEnd('/')
                when {
                    name.trim().isBlank() -> error = "请填写服务器名称。"
                    !isHttpUrl(cleanBase) -> error = "公开服务器必须使用 HTTPS；HTTP 仅允许 localhost 或私有局域网地址。"
                    cleanBase.startsWith("http://", true) && !allowInsecureHttp -> error = "使用未加密 HTTP 前，请勾选风险确认。"
                    token.trim().isBlank() -> error = "请填写 API Key；凭据不会被导出。"
                    else -> onSave(
                        VideoServerProfile(id = initial?.id ?: java.util.UUID.randomUUID().toString(), name = name.trim(), kind = kind, baseUrl = cleanBase),
                        token.trim(),
                    )
                }
            }) { Text("保存并测试") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun VideoServerCard(
    server: VideoServerProfile,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onBrowse: () -> Unit,
    onTest: () -> Unit,
) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp)) }
                }
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(server.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${server.kind} · ${server.baseUrl}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    SourceTag("API Key 加密保存在本机")
                }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "编辑服务器") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "移除服务器", tint = MaterialTheme.colorScheme.error) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onTest, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("测试连接") }
                Button(onClick = onBrowse, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Icon(Icons.Default.VideoLibrary, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("浏览媒体库") }
            }
        }
    }
}

@Composable
private fun VideoMetadataPosterRow(entries: List<VideoMetadataHit>, columnCount: Int, onClick: (VideoMetadataHit) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        entries.forEach { hit ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(onClick = { onClick(hit) }, modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Box(contentAlignment = Alignment.Center) {
                        if (hit.poster.isNotBlank() && isHttpUrl(hit.poster)) {
                            AsyncImage(model = hit.poster, contentDescription = "${hit.title} 海报", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        } else {
                            Column(Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Icon(Icons.Default.Movie, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(27.dp))
                                Text(hit.title.take(12), style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Text(hit.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(listOf(hit.year, hit.provider).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        repeat((columnCount - entries.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}

private fun headersForVideo(
    context: Context,
    sources: List<VideoApiSource>,
    servers: List<VideoServerProfile>,
    entry: VideoEntry,
): String {
    // 云端影视源按线路返回的 UA/Referer 只对当前解析出的直链使用（line-level，不跟来源域名绑定）。
    val lineHeaders = entry.playbackHeadersJson.trim()
    if (lineHeaders.isNotBlank() && lineHeaders != "{}") return lineHeaders
    // Do not attach source credentials to a media URL on a different origin. A source may
    // return CDN links, but authentication headers are only sent to the configured origin;
    // cross-origin CDN links must use their own signed URL or a separately configured source.
    sources.firstOrNull { it.id == entry.sourceId }?.let { source ->
        return if (sameVideoOrigin(source.endpoint, entry.url)) source.headersJson else "{}"
    }
    val server = servers.firstOrNull { it.id == entry.sourceId } ?: return "{}"
    if (!sameVideoOrigin(server.baseUrl, entry.url)) return "{}"
    val token = SecureVaultStore.get(context, "video_server_key_${server.id}").orEmpty()
    if (token.isBlank()) return "{}"
    return if (server.kind.equals("Plex", ignoreCase = true)) {
        JSONObject()
            .put("X-Plex-Token", token)
            .put("X-Plex-Product", "Qingfeng Toolbox")
            .put("X-Plex-Client-Identifier", "qingfeng-toolbox-android")
            .toString()
    } else {
        JSONObject().put("X-Emby-Token", token).put("X-MediaBrowser-Token", token).toString()
    }
}

private fun sameVideoOrigin(configuredBase: String, mediaUrl: String): Boolean {
    val base = runCatching { Uri.parse(configuredBase.trim()) }.getOrNull() ?: return false
    val media = runCatching { Uri.parse(mediaUrl.trim()) }.getOrNull() ?: return false
    val baseScheme = base.scheme?.lowercase() ?: return false
    val mediaScheme = media.scheme?.lowercase() ?: return false
    val baseHost = base.host?.lowercase() ?: return false
    val mediaHost = media.host?.lowercase() ?: return false
    if (baseScheme != mediaScheme || baseHost != mediaHost) return false
    fun effectivePort(uri: Uri, scheme: String): Int = uri.port.takeIf { it >= 0 } ?: when (scheme) {
        "https" -> 443
        "http" -> 80
        else -> -1
    }
    return effectivePort(base, baseScheme) == effectivePort(media, mediaScheme)
}

private fun readBounded(input: java.io.InputStream, maximumBytes: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        require(total <= maximumBytes) { "文件超过 ${maximumBytes / (1024 * 1024)} MiB 安全读取上限" }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

private fun buildVideoOvpPackage(sources: List<VideoApiSource>, servers: List<VideoServerProfile>, posterDensity: String): ByteArray {
    val output = ByteArrayOutputStream()
    ZipOutputStream(output).use { zip ->
        val manifest = JSONObject()
            .put("format", "ovp/1")
            .put("name", "清风影厅配置")
            .put("version", "1")
            .put("created_at", System.currentTimeMillis())
            .put("credentialsIncluded", false)
        val entries = linkedMapOf(
            "manifest.json" to manifest.toString(2),
            "sources.json" to VideoCenterStore.exportSources(sources),
            "servers.json" to VideoCenterStore.exportServers(servers),
            "layout.json" to JSONObject().put("posterRatio", "2:3").put("posterDensity", normalizePosterDensity(posterDensity)).put("theme", "cinema").put("tabLayout", "home,library,search,profile").toString(2),
            "README.txt" to "清风影厅 Open Video Profile / OVP v1\n该配置包不包含 API Key、服务器令牌和请求头。导入后需由用户重新配置凭据。\n媒体 URL 与第三方服务可用性由用户自行确认。\n",
        )
        entries.forEach { (name, content) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }
    }
    return output.toByteArray()
}

private fun decodeLocalImportText(bytes: ByteArray): String {
    // 本地 JSON/TXT/PY 可能是 Windows 保存的 GBK/GB18030；UTF-8 解码出现较多替换符时回退 GB18030，避免 Python 中文注释/说明乱码。
    val utf8 = String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
    return if (utf8.count { it == '\uFFFD' } > 2) {
        runCatching { String(bytes, java.nio.charset.Charset.forName("GB18030")).removePrefix("\uFEFF") }.getOrDefault(utf8)
    } else {
        utf8
    }
}

private fun readVideoImportPayload(context: Context, bytes: ByteArray, fallbackName: String): VideoImportPayload {
    require(bytes.isNotEmpty()) { "文件为空" }
    val jsonText = decodeLocalImportText(bytes)
    val lowerName = fallbackName.lowercase()
    val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
    // .py 本地 Python 影视源（TVBox Spider）：单独走本地脚本导入预览，不按 OVP/JSON 解析。
    if (!isZip && (lowerName.endsWith(".py") || jsonText.contains("class Spider") || jsonText.contains("def searchContent"))) {
        val text = jsonText.trim()
        require(text.isNotEmpty()) { "Python 脚本为空" }
        require(text.contains("class Spider") || text.contains("def searchContent")) {
            "不是可用的 TVBox Spider 脚本（需包含 class Spider 或 def searchContent）"
        }
        return VideoImportPayload(
            name = fallbackName,
            sources = emptyList(),
            posterDensity = "标准",
            pythonScript = text,
            pythonFileName = fallbackName,
            importKind = "python",
        )
    }
    val first = jsonText.firstOrNull { !it.isWhitespace() }
    if (first == '{' || first == '[') {
        val text = jsonText.trimStart()
        val root = if (first == '{') JSONObject(text) else JSONObject().put("sources", JSONArray(text))
        val sourceArray = root.optJSONArray("sources") ?: root.optJSONArray("video_sources") ?: JSONArray().apply {
            if (root.has("endpoint") && root.has("name")) put(root)
        }
        var sources = VideoCenterStore.parseSources(context, sourceArray.toString(), loadSecureHeaders = false)
            .map { it.copy(endpoint = sanitizeVideoUrl(it.endpoint), headersJson = "{}") }
            .filter { it.endpoint.isNotBlank() }
        val servers = VideoCenterStore.parseServers(root.optJSONArray("servers")?.toString().orEmpty())
        if (sources.isEmpty() && servers.isEmpty()) {
            // 兼容用户手里的常见 JSON 接口清单（name/url/api/sites 等），复用批量导入解析器。
            val bulk = parseVideoApiBulkImport(jsonText, emptySet(), maxNew = 30)
            sources = bulk.sources
                .map { it.copy(endpoint = sanitizeVideoUrl(it.endpoint), headersJson = "{}") }
                .filter { it.endpoint.isNotBlank() }
            if (sources.isEmpty()) {
                val hint = bulk.invalid.firstOrNull()?.takeIf { it.isNotBlank() }
                error(hint ?: "JSON 中没有有效的目录源或媒体服务器配置")
            }
        }
        require(sources.isNotEmpty() || servers.isNotEmpty()) { "JSON 中没有有效的目录源或媒体服务器配置" }
        val layoutDensity = normalizePosterDensity(root.optJSONObject("layout")?.optString("posterDensity", "标准") ?: "标准")
        return VideoImportPayload(
            root.optString("name", fallbackName), sources, servers, layoutDensity,
            importKind = if (servers.isEmpty()) "list" else "ovp",
        )
    }

    if (!isZip) {
        // 本地文本/JSON 行清单（.txt / .js 中的接口列表等）：复用批量导入解析器。
        val bulk = parseVideoApiBulkImport(jsonText, emptySet(), maxNew = 30)
        if (bulk.sources.isNotEmpty()) {
            val sources = bulk.sources
                .map { it.copy(endpoint = sanitizeVideoUrl(it.endpoint), headersJson = "{}") }
                .filter { it.endpoint.isNotBlank() }
            if (sources.isNotEmpty()) {
                return VideoImportPayload(fallbackName, sources, emptyList(), "标准", importKind = "list")
            }
        }
        val hint = bulk.invalid.firstOrNull()?.takeIf { it.isNotBlank() }
        error(hint ?: "文件不是 OVP 配置包，也没有找到可导入的 JSON/TXT 接口或 Python 脚本")
    }

    val entries = linkedMapOf<String, ByteArray>()
    var totalUnpacked = 0
    var count = 0
    ZipInputStream(bytes.inputStream()).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            count++
            require(count <= 20) { "配置包文件条目过多" }
            require(!entry.isDirectory) { "不接受配置包目录条目" }
            val name = entry.name
            require('/' !in name && '\\' !in name && !name.startsWith(".") && !name.contains("..")) { "配置包包含非法路径" }
            val content = readBounded(zip, 5 * 1024 * 1024)
            totalUnpacked += content.size
            require(totalUnpacked <= 10 * 1024 * 1024) { "配置包解压后超过 10 MiB" }
            if (name in setOf("manifest.json", "sources.json", "servers.json", "layout.json")) entries[name] = content
            zip.closeEntry()
        }
    }
    val manifestRaw = entries["manifest.json"]?.let { String(it, StandardCharsets.UTF_8) } ?: error("不是有效的 OVP 包：缺少 manifest.json")
    val manifest = JSONObject(manifestRaw)
    require(manifest.optString("format") == "ovp/1") { "不支持的配置包格式版本" }
    val sourceRaw = entries["sources.json"]?.let { String(it, StandardCharsets.UTF_8) } ?: "[]"
    val serversRaw = entries["servers.json"]?.let { String(it, StandardCharsets.UTF_8) } ?: "[]"
    val sources = VideoCenterStore.parseSources(context, sourceRaw, loadSecureHeaders = false)
        .map { it.copy(endpoint = sanitizeVideoUrl(it.endpoint), headersJson = "{}") }
    val servers = VideoCenterStore.parseServers(serversRaw)
    val layoutDensity = normalizePosterDensity(
        entries["layout.json"]?.let { raw -> runCatching { JSONObject(String(raw, StandardCharsets.UTF_8)).optString("posterDensity", "标准") }.getOrDefault("标准") } ?: "标准",
    )
    require(sources.size <= 30 && servers.size <= 20) { "配置包中的来源数量超过限制" }
    require(sources.isNotEmpty() || servers.isNotEmpty()) { "配置包没有可导入来源" }
    return VideoImportPayload(manifest.optString("name", fallbackName), sources, servers, layoutDensity)
}

private fun fetchPublicDomainCatalog(query: String): List<VideoMetadataHit> {
    // Search only items whose uploaded metadata identifies a public-domain or Creative Commons license.
    // The license declaration is rechecked against the item metadata before playback.
    val licenseQuery = "mediatype:movies AND (licenseurl:http*creativecommons.org* OR licenseurl:http*publicdomain*)"
    val safeQuery = query.trim()
        .replace(Regex("[^\\p{L}\\p{N}\\s.-]"), " ")
        .replace(Regex("\\s+"), " ")
        .take(80)
    val fullQuery = if (safeQuery.isBlank()) licenseQuery else "$licenseQuery AND title:\"$safeQuery\""
    val url = "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(fullQuery, "UTF-8")}" +
        "&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=year&fl%5B%5D=description&fl%5B%5D=licenseurl" +
        "&sort%5B%5D=downloads%20desc&rows=30&page=1&output=json"
    val root = JSONObject(getBoundedJson(url))
    val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: JSONArray()
    return buildList {
        for (index in 0 until minOf(docs.length(), 30)) {
            val item = docs.optJSONObject(index) ?: continue
            val identifier = item.optString("identifier").trim()
            val title = item.optString("title").trim()
            val license = item.optString("licenseurl").trim()
            if (!identifier.matches(Regex("[A-Za-z0-9._-]{1,180}")) || title.isBlank()) continue
            if (!isRecognizedOpenLicense(license)) continue
            val description = item.optString("description").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
            add(VideoMetadataHit(
                id = "archive:$identifier",
                title = title,
                overview = description.take(1400),
                poster = "https://archive.org/services/img/$identifier",
                year = item.optString("year").take(4),
                provider = "Internet Archive · 公版 / CC 标注",
                licenseUrl = license,
            ))
        }
    }
}

private fun isRecognizedOpenLicense(value: String): Boolean {
    val uri = runCatching { Uri.parse(value.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    val host = uri.host?.lowercase() ?: return false
    val path = uri.path?.lowercase().orEmpty()
    if (scheme !in setOf("http", "https")) return false
    if (host !in setOf("creativecommons.org", "www.creativecommons.org")) return false
    return path.startsWith("/licenses/") || path.startsWith("/publicdomain/")
}

private fun fetchArchiveVideo(identifier: String): VideoEntry {
    require(identifier.matches(Regex("[A-Za-z0-9._-]{1,180}"))) { "无效的 Internet Archive 项目标识符" }
    val root = JSONObject(getBoundedJson("https://archive.org/metadata/$identifier"))
    val metadata = root.optJSONObject("metadata") ?: error("该条目没有元数据")
    val license = metadata.optString("licenseurl")
    require(isRecognizedOpenLicense(license)) { "条目没有可识别的公版 / Creative Commons 许可标注，因此不会自动播放" }
    val files = root.optJSONArray("files") ?: error("条目没有文件列表")
    val candidates = buildList {
        for (index in 0 until minOf(files.length(), 1000)) {
            val file = files.optJSONObject(index) ?: continue
            val name = file.optString("name")
            val format = file.optString("format")
            if (name.isBlank() || file.optString("private") == "true") continue
            if (name.endsWith(".mp4", true) && !name.contains("__ia_thumb") && !name.contains("sample", true)) {
                add(name to format)
            }
        }
    }
    val chosen = candidates.firstOrNull { (_, format) -> format.contains("MPEG4", true) || format.contains("MP4", true) }
        ?: candidates.firstOrNull()
        ?: error("此条目未提供可直接播放的 MP4 文件")
    val filePath = Uri.encode(chosen.first, "-_.!~'()*")
    val title = metadata.optString("title").ifBlank { identifier }.take(180)
    val description = metadata.optString("description").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim().take(1400)
    return VideoEntry(
        id = "archive:$identifier",
        title = title,
        url = "https://archive.org/download/$identifier/$filePath",
        cover = "https://archive.org/services/img/$identifier",
        description = description,
        sourceId = "archive-public",
        sourceLabel = "Internet Archive · ${license.substringAfterLast('/').take(30)}",
    )
}

private fun fetchPlexJson(url: String, token: String): JSONObject {
    require(isHttpUrl(url)) { "Plex 请求地址无效：公开服务器须使用 HTTPS，HTTP 仅允许本机/私有局域网地址" }
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 12_000
        requestMethod = "GET"
        instanceFollowRedirects = false
        setRequestProperty("Accept", "application/json")
        setRequestProperty("X-Plex-Token", token)
        setRequestProperty("X-Plex-Product", "Qingfeng Toolbox")
        setRequestProperty("X-Plex-Client-Identifier", "qingfeng-toolbox-android")
        setRequestProperty("User-Agent", "QingfengToolbox/${com.toolbox.allinone.core.AppVersion.NAME}")
    }
    return try {
        val code = connection.responseCode
        if (code in 300..399) error("服务器返回重定向（HTTP $code）。为避免认证头被转发到其他主机，已阻止自动跳转；请直接填写最终的 HTTPS 地址。")
        val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.use { String(readBounded(it, 4 * 1024 * 1024), StandardCharsets.UTF_8) }.orEmpty()
        if (code == 401 || code == 403) error("Plex 拒绝访问（HTTP $code），请检查令牌和媒体库权限")
        if (code !in 200..299) error("Plex 返回 HTTP $code：${body.take(160)}")
        JSONObject(body)
    } finally {
        connection.disconnect()
    }
}

private fun fetchPlexEntries(server: VideoServerProfile, token: String, keyword: String): List<VideoEntry> {
    val base = server.baseUrl.trimEnd('/')
    val sectionsResponse = fetchPlexJson("$base/library/sections", token)
    val sections = sectionsResponse.optJSONObject("MediaContainer")?.optJSONArray("Directory") ?: JSONArray()
    val candidates = mutableListOf<VideoEntry>()
    val normalizedKeyword = keyword.trim()
    for (sectionIndex in 0 until minOf(sections.length(), 12)) {
        val section = sections.optJSONObject(sectionIndex) ?: continue
        val sectionKey = section.optString("key").trim()
        val sectionType = section.optString("type").lowercase()
        if (sectionKey.isBlank() || (sectionType != "movie" && sectionType != "show")) continue
        val requestedTypes = if (sectionType == "movie") listOf(1) else listOf(4)
        for (mediaType in requestedTypes) {
            if (candidates.size >= 100) break
            val path = if (normalizedKeyword.isBlank()) {
                "/library/sections/${Uri.encode(sectionKey)}/all?type=$mediaType&includeMedia=1"
            } else {
                "/library/sections/${Uri.encode(sectionKey)}/search?type=$mediaType&includeMedia=1&query=${URLEncoder.encode(normalizedKeyword, "UTF-8")}"
            }
            val responseResult = runCatching { fetchPlexJson(base + path, token) }
            if (responseResult.isFailure) continue
            val response = responseResult.getOrNull() ?: continue
            val container = response.optJSONObject("MediaContainer") ?: continue
            val metadata = container.optJSONArray("Metadata") ?: container.optJSONArray("Video") ?: JSONArray()
            for (itemIndex in 0 until minOf(metadata.length(), 100)) {
                if (candidates.size >= 100) break
                val item = metadata.optJSONObject(itemIndex) ?: continue
                val title = item.optString("title").trim()
                val ratingKey = item.optString("ratingKey").trim()
                if (title.isBlank() || ratingKey.isBlank()) continue
                if (normalizedKeyword.isNotBlank() && !title.contains(normalizedKeyword, ignoreCase = true)) continue
                val media = item.optJSONArray("Media")?.optJSONObject(0) ?: item.optJSONObject("Media") ?: continue
                val part = media.optJSONArray("Part")?.optJSONObject(0) ?: media.optJSONObject("Part") ?: continue
                val partKey = part.optString("key").trim()
                // Only accept relative file-part keys from the configured Plex server; never follow arbitrary hosts returned in JSON.
                if (!partKey.startsWith("/library/parts/")) continue
                val durationMs = item.optLong("duration", 0L).coerceAtLeast(0L)
                val year = item.optString("year")
                val summary = item.optString("summary").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                candidates.add(
                    VideoEntry(
                        id = "plex:${server.id}:$ratingKey",
                        title = title.take(180) + if (year.isNotBlank() && !title.contains(year)) " ($year)" else "",
                        url = base + partKey,
                        description = summary.take(900),
                        local = false,
                        sourceId = server.id,
                        sourceLabel = "${server.name} · Plex",
                        durationMs = durationMs,
                    )
                )
            }
        }
        if (candidates.size >= 100) break
    }
    return candidates.distinctBy { it.url }.take(100)
}

private fun fetchServerEntries(context: Context, server: VideoServerProfile, token: String, keyword: String, page: Int = 1): List<VideoEntry> {
    require(isHttpUrl(server.baseUrl)) { "服务器地址无效：公开服务器须使用 HTTPS，HTTP 仅允许本机/私有局域网地址" }
    require(token.isNotBlank()) { "服务器访问凭据为空，请编辑连接并重新填写凭据" }
    val safePage = page.coerceIn(1, 1_000)
    if (server.kind.equals("Plex", ignoreCase = true)) return fetchPlexEntries(server, token, keyword)
    val query = buildString {
        append("Recursive=true&IncludeItemTypes=Movie%2CEpisode&Fields=Overview%2CProductionYear%2CRunTimeTicks&Limit=100")
        if (keyword.isNotBlank()) append("&SearchTerm=").append(URLEncoder.encode(keyword, "UTF-8"))
        append("&StartIndex=").append((safePage - 1) * 100)
        append("&SortBy=SortName&SortOrder=Ascending")
    }
    val endpoint = server.baseUrl.trimEnd('/') + "/Items?$query"
    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 12_000
        requestMethod = "GET"
        instanceFollowRedirects = false
        setRequestProperty("Accept", "application/json")
        setRequestProperty("X-Emby-Token", token)
        setRequestProperty("X-MediaBrowser-Token", token)
    }
    return try {
        val code = connection.responseCode
        if (code in 300..399) error("媒体服务器返回重定向（HTTP $code）。出于凭据保护，客户端不会自动向重定向目标转发令牌；请更新为最终服务器地址。")
        val body = (if (code in 200..299) connection.inputStream else connection.errorStream)?.use { String(readBounded(it, 4 * 1024 * 1024), StandardCharsets.UTF_8) }.orEmpty()
        if (code == 401 || code == 403) error("服务器拒绝访问（HTTP $code）。请检查 API Key 和媒体库权限")
        if (code !in 200..299) error("服务器返回 HTTP $code：${body.take(160)}")
        val root = JSONObject(body)
        val array = root.optJSONArray("Items") ?: root.optJSONArray("items") ?: JSONArray()
        buildList {
            for (i in 0 until minOf(array.length(), 100)) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optString("Id", item.optString("id"))
                val title = item.optString("Name", item.optString("name")).trim()
                if (id.isBlank() || title.isBlank()) continue
                val overview = item.optString("Overview", item.optString("overview"))
                val stream = server.baseUrl.trimEnd('/') + "/Videos/" + URLEncoder.encode(id, "UTF-8") + "/stream?Static=true"
                add(VideoEntry(id = "${server.id}:$id", title = title.take(180), url = stream, description = overview.take(600), sourceId = server.id, sourceLabel = server.name))
            }
        }
    } finally {
        connection.disconnect()
    }
}

private fun fetchPublicMetadata(query: String, tmdbKey: String): List<VideoMetadataHit> {
    require(query.isNotBlank()) { "请输入搜索关键词" }
    val output = mutableListOf<VideoMetadataHit>()
    if (tmdbKey.isNotBlank()) {
        runCatching {

            val url = "https://api.themoviedb.org/3/search/multi?api_key=${URLEncoder.encode(tmdbKey, "UTF-8")}&language=zh-CN&include_adult=false&query=${URLEncoder.encode(query, "UTF-8")}&page=1"
            val body = getBoundedJson(url)
            val root = JSONObject(body)
            val array = root.optJSONArray("results") ?: JSONArray()
            for (i in 0 until minOf(array.length(), 30)) {
                val item = array.optJSONObject(i) ?: continue
                val type = item.optString("media_type")
                if (type != "movie" && type != "tv") continue
                val title = item.optString("title").ifBlank { item.optString("name") }.trim()
                if (title.isBlank()) continue
                val posterPath = item.optString("poster_path")
                val date = item.optString("release_date").ifBlank { item.optString("first_air_date") }
                val overview = item.optString("overview").trim()
                output.add(VideoMetadataHit(
                    id = "tmdb:${type}:${item.optString("id")}",
                    title = title,
                    overview = overview,
                    poster = if (posterPath.isNotBlank() && posterPath != "null") "https://image.tmdb.org/t/p/w342$posterPath" else "",
                    year = date.take(4),
                    rating = if (item.has("vote_average")) item.optDouble("vote_average").takeIf { it > 0.0 } else null,
                    provider = "TMDB",
                ))
            }
                }
    }
    // TVMaze provides show metadata without an API key; it does not provide playback streams.
    runCatching {
        val body = getBoundedJson("https://api.tvmaze.com/search/shows?q=${URLEncoder.encode(query, "UTF-8")}")
        val array = JSONArray(body)
        for (i in 0 until minOf(array.length(), 20)) {
            val show = array.optJSONObject(i)?.optJSONObject("show") ?: continue
            val title = show.optString("name").trim()
            if (title.isBlank()) continue
            val image = show.optJSONObject("image")
            val summary = show.optString("summary").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
            output.add(VideoMetadataHit(
                id = "tvmaze:${show.optString("id")}",
                title = title,
                overview = summary,
                poster = image?.optString("medium").orEmpty().ifBlank { image?.optString("original").orEmpty() },
                year = show.optString("premiered").take(4),
                rating = show.optJSONObject("rating")?.optDouble("average")?.takeIf { it > 0.0 },
                provider = "TVMaze",
            ))
        }
    }
    return output.distinctBy { it.id }.take(60)
}

private fun getBoundedJson(url: String): String {
    require(isHttpUrl(url)) { "请求 URL 无效：公开服务器须使用 HTTPS，HTTP 仅允许本机/私有局域网地址" }
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 6_000
        readTimeout = 10_000
        requestMethod = "GET"
        instanceFollowRedirects = false
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "QingfengToolbox/${com.toolbox.allinone.core.AppVersion.NAME}")
    }
    return try {
        val code = connection.responseCode
        if (code in 300..399) error("请求返回重定向（HTTP $code）。为避免跨主机转发配置，已阻止自动跳转；请填写最终的 HTTPS URL。")
        val input = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = input?.use { String(readBounded(it, 2 * 1024 * 1024), StandardCharsets.UTF_8) }.orEmpty()
        if (code !in 200..299) error("HTTP $code：${body.take(160)}")
        body
    } finally {
        connection.disconnect()
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

/**
 * POST templates can contain static credentials as well as ordinary query parameters.
 * Keep a template only when it has no credential-like keys or bearer/token literals;
 * otherwise export a credential-free generic template and let the recipient configure auth.
 */
internal fun sanitizeVideoPostBodyTemplate(value: String): String {
    if (value.length > 4096) return "{\"keyword\": {keywordJson}, \"page\": {page}}"
    val secretKey = Regex("(?i)[\"']?(api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|token|secret|password|authorization|credential)[\"']?\\s*:")
    val bearerLiteral = Regex("(?i)\\bBearer\\s+[A-Za-z0-9._~+/-]{12,}")
    val credentialQuery = Regex("(?i)[?&](api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|password)=")
    return if (secretKey.containsMatchIn(value) || bearerLiteral.containsMatchIn(value) || credentialQuery.containsMatchIn(value)) {
        "{\"keyword\": {keywordJson}, \"page\": {page}}"
    } else value
}

private fun mergeCloudSource(context: android.content.Context, current: List<VideoApiSource>): List<VideoApiSource> {
    // 与音乐多源生态一致：所有已获取云端源都保留在来源列表（主源置顶），不再只合并活动的一条。
    val userSources = current.filterNot { VideoCloudSources.isCloudSource(it) }
    return (userSources + VideoCloudSources.installedApiSources(context)).distinctBy { it.id }
}

private fun persistUserSources(context: android.content.Context, current: List<VideoApiSource>) {
    VideoCenterStore.saveSources(context, current.filterNot { it.kind == VideoCloudSources.KIND })
}

internal fun sourceEndpointLabel(endpoint: String): String = runCatching {
    if (endpoint.startsWith("kishuto://", ignoreCase = true)) return@runCatching "云端影视脚本 · GitHub 实时获取"
    val uri = Uri.parse(endpoint.trim())
    val host = uri.host?.trim('[', ']').orEmpty()
    if (host.isBlank()) return@runCatching endpoint.take(160)
    val port = if (uri.port >= 0) ":${uri.port}" else ""
    val path = uri.encodedPath.orEmpty()
    val queryHint = if (uri.queryParameterNames.isNotEmpty()) "?…" else ""
    "$host$port$path$queryHint".take(180)
}.getOrDefault(endpoint.take(160))

/**
 * Export-safe URL normalizer. We rebuild the authority so user:password@host is never
 * retained, and keep only a conservative allow-list of non-secret query parameters.
 * Unknown query parameters are intentionally dropped: third-party auth parameter names
 * are too varied for a deny-list to be safe.
 */
internal fun sanitizeVideoUrl(value: String): String {
    return runCatching {
        val uri = Uri.parse(value.trim())
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        require(host.isNotBlank() && (scheme == "https" || (scheme == "http" && isLocalNetworkHost(host))))
        require(uri.pathSegments.none { it.lowercase() in setOf("token", "apikey", "api-key", "secret", "password", "client_secret", "access_token", "refresh_token") }) {
            "包含疑似路径凭据的 URL 不允许导出"
        }
        val portPart = if (uri.port >= 0) ":${uri.port}" else ""
        val authority = if (host.contains(':') && !host.startsWith("[")) "[$host]$portPart" else "$host$portPart"
        val builder = Uri.Builder()
            .scheme(scheme)
            .encodedAuthority(authority)
            .encodedPath(uri.encodedPath.orEmpty())
        val safeQueryKeys = setOf(
            "q", "query", "keyword", "search", "page", "limit", "offset", "lang", "language",
            "type", "year", "category", "sort", "sort_by", "format", "output", "fields", "fl",
            "mediatype", "include_adult", "includeMedia", "recursive", "page_size", "per_page",
            "order", "direction", "count", "rows", "filter", "genre", "season", "episode"
        )
        uri.queryParameterNames.forEach { key ->
            if (key in safeQueryKeys) {
                uri.getQueryParameters(key).take(5).forEach { valuePart ->
                    builder.appendQueryParameter(key, valuePart.take(512))
                }
            }
        }
        builder.build().toString()
    }.getOrDefault("")
}

/**
 * HTTPS is required for public hosts. Plain HTTP is accepted only for loopback or private/local LAN hosts.
 * Parsed without android.net.Uri so the check also works in plain JVM unit tests.
 */
internal fun isHttpUrl(value: String): Boolean {
    val trimmed = value.trim()
    val schemeEnd = trimmed.indexOf("://")
    if (schemeEnd <= 0) return false
    val scheme = trimmed.substring(0, schemeEnd).lowercase()
    if (scheme != "https" && scheme != "http") return false
    val rest = trimmed.substring(schemeEnd + 3)
    val authorityEnd = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
    val authority = if (authorityEnd < 0) rest else rest.substring(0, authorityEnd)
    if (authority.isBlank() || authority.contains('@')) return false
    val host = when {
        authority.startsWith("[") -> {
            val close = authority.indexOf(']')
            if (close <= 1) return false
            authority.substring(1, close)
        }
        else -> authority.substringBefore(':')
    }.trim().lowercase()
    if (host.isBlank()) return false
    if (scheme == "https") return true
    if (scheme != "http") return false
    return isLocalNetworkHost(host)
}

private fun isLocalNetworkHost(host: String): Boolean {
    if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) return true
    if (host == "::1") return true
    // IPv6 unique-local addresses use fc00::/7. Parsing is only attempted for a literal
    // containing ':'; this avoids doing DNS lookups for ordinary hostnames.
    if (host.contains(':')) {
        val address = runCatching { java.net.InetAddress.getByName(host) as? java.net.Inet6Address }.getOrNull()
        val firstOctet = address?.address?.firstOrNull()?.toInt()?.and(0xff)
        if (firstOctet != null && (firstOctet and 0xfe) == 0xfc) return true
    }
    val parts = host.split('.')
    if (parts.size != 4) return false
    val octets = parts.map { it.toIntOrNull() ?: return false }
    if (octets.any { it !in 0..255 }) return false
    return when {
        octets[0] == 10 -> true
        octets[0] == 127 -> true
        octets[0] == 192 && octets[1] == 168 -> true
        octets[0] == 172 && octets[1] in 16..31 -> true
        else -> false
    }
}

internal fun normalizePosterDensity(value: String): String = when (value.trim()) {
    "紧凑" -> "紧凑"
    "宽松" -> "宽松"
    else -> "标准"
}

internal fun parseHeaderMap(raw: String): Map<String, String> {
    if (raw.isBlank()) return emptyMap()
    val json = JSONObject(raw)
    val result = linkedMapOf<String, String>()
    val keys = json.keys()
    while (keys.hasNext()) {
        val key = keys.next().trim()
        val value = json.opt(key)?.toString().orEmpty()
        require(key.isNotBlank()) { "请求头名称不能为空" }
        require(!key.contains('\r') && !key.contains('\n') && !value.contains('\r') && !value.contains('\n')) { "请求头包含非法换行" }
        if (value.isNotBlank()) result[key] = value
    }
    return result
}

internal suspend fun fetchVideoEntries(source: VideoApiSource, keyword: String, page: Int = 1): List<VideoEntry> =
    when (source.kind) {
        "CMS" -> fetchAppleCmsEntries(source, keyword, page)
        "HTML" -> fetchHtmlEntries(source, keyword, page)
        YingtanVideoSources.KIND -> YingtanVideoSources.fetch(source, keyword, page)
        VideoCloudSources.KIND -> VideoCloudSources.fetch(source, keyword, page)
        else -> fetchJsonEntries(source, keyword, page)
    }

private fun fetchHtmlEntries(source: VideoApiSource, keyword: String, page: Int): List<VideoEntry> {
    require(isHttpUrl(source.endpoint)) { "接口地址无效：公开接口须使用 HTTPS，HTTP 仅允许本机/私有局域网地址" }
    val safePage = page.coerceIn(1, 1_000)
    val requestUrl = buildHtmlRequestUrl(source, keyword, safePage)
    val headers = parseHeaderMap(source.headersJson)
    val response = try {
        Jsoup.connect(requestUrl)
            .method(org.jsoup.Connection.Method.GET)
            .timeout(12_000)
            .maxBodySize(4 * 1024 * 1024)
            .followRedirects(false)
            .ignoreHttpErrors(true)
            .userAgent("QingfengVideo/1.0")
            .headers(headers)
            .execute()
    } catch (error: Exception) {
        throw IllegalStateException("HTML 请求失败：${error.message?.take(160) ?: "网络错误"}", error)
    }
    val code = response.statusCode()
    if (code in 300..399) error("HTML 页面返回重定向（HTTP $code）。已阻止自动跳转；请填写最终的 HTTPS URL。")
    if (code !in 200..299) error("HTML 页面返回 HTTP $code")
    val document = try {
        response.parse()
    } catch (error: Exception) {
        throw IllegalStateException("HTML 解析失败：${error.message?.take(160) ?: "页面不是有效 HTML"}", error)
    }
    val itemSelector = source.htmlItemSelector.trim()
    val items = try {
        document.select(itemSelector)
    } catch (error: Exception) {
        error("条目选择器无效：${error.message?.take(120) ?: itemSelector}")
    }.take(100)
    return buildList {
        for ((itemIndex, item) in items.withIndex()) {
            val titleElement = selectHtmlFirst(item, source.htmlTitleSelector)
            val title = (titleElement?.text() ?: item.text()).trim()
            if (title.isBlank()) continue
            val linkElement = selectHtmlFirst(item, source.htmlLinkSelector.ifBlank { "a" }) ?: item
            val link = htmlElementUrl(linkElement, item, source.endpoint) ?: continue
            if (!isHttpUrl(link)) continue
            val cover = selectHtmlFirst(item, source.htmlCoverSelector)
                ?.let { htmlElementUrl(it, item, source.endpoint, image = true) }
                .orEmpty()
            val description = selectHtmlFirst(item, source.htmlDescriptionSelector)?.text()?.trim().orEmpty()
            val episodeElements = if (source.htmlEpisodeSelector.isNotBlank()) {
                runCatching { item.select(source.htmlEpisodeSelector) }.getOrDefault(emptyList()).take(500)
            } else emptyList()
            val episodes = episodeElements.mapIndexedNotNull { episodeIndex, episodeElement ->
                val episodeUrl = htmlElementUrl(episodeElement, item, source.endpoint) ?: return@mapIndexedNotNull null
                if (!isHttpUrl(episodeUrl)) return@mapIndexedNotNull null
                VideoCmsEpisode(
                    index = episodeIndex + 1,
                    title = episodeElement.text().trim().ifBlank { "第${episodeIndex + 1}集" }.take(80),
                    url = episodeUrl,
                )
            }
            val lines = if (episodes.isNotEmpty()) listOf(VideoCmsLine(name = "HTML", episodes = episodes)) else emptyList()
            val playUrl = episodes.firstOrNull()?.url ?: link
            add(
                VideoEntry(
                    id = "${source.id}:html:$itemIndex:$playUrl",
                    title = title.take(180),
                    url = playUrl,
                    cover = cover.take(2048),
                    description = description.take(900),
                    local = false,
                    sourceId = source.id,
                    sourceLabel = source.name,
                    cmsLines = lines,
                    cmsSeriesTitle = if (lines.isNotEmpty()) title.take(180) else "",
                    cmsLineName = if (lines.isNotEmpty()) "HTML" else "",
                )
            )
        }
    }
}

private fun buildHtmlRequestUrl(source: VideoApiSource, keyword: String, page: Int): String {
    val encodedKeyword = URLEncoder.encode(keyword, StandardCharsets.UTF_8.name())
    val hasTemplate = source.endpoint.contains("{keyword}") || source.endpoint.contains("{page}")
    if (hasTemplate) {
        return source.endpoint
            .replace("{keyword}", encodedKeyword)
            .replace("{page}", page.toString())
    }
    val separator = if (source.endpoint.contains('?')) "&" else "?"
    return source.endpoint + separator +
        URLEncoder.encode(source.keywordParam.ifBlank { "q" }, StandardCharsets.UTF_8.name()) + "=" + encodedKeyword +
        "&" + URLEncoder.encode(source.pageParam.ifBlank { "page" }, StandardCharsets.UTF_8.name()) + "=" + page
}

private fun selectHtmlFirst(root: Element, selector: String): Element? {
    if (selector.isBlank()) return null
    return runCatching { root.selectFirst(selector) }.getOrNull()
}

private fun htmlElementUrl(element: Element, fallback: Element, endpoint: String, image: Boolean = false): String? {
    val attributes = if (image) {
        listOf("src", "data-src", "data-original", "data-lazy-src", "href")
    } else {
        listOf("href", "data-href", "data-url", "src", "data-src")
    }
    attributes.forEach { attribute ->
        val value = element.absUrl(attribute).ifBlank { element.attr(attribute) }.trim()
        if (value.isNotBlank() && isHttpUrl(value)) return value
    }
    // A few list pages put the playable URL on the item itself rather than the title anchor.
    if (fallback !== element) {
        attributes.forEach { attribute ->
            val value = fallback.absUrl(attribute).ifBlank { fallback.attr(attribute) }.trim()
            if (value.isNotBlank() && isHttpUrl(value)) return value
        }
    }
    return runCatching {
        val base = Uri.parse(endpoint)
        val raw = element.attr("href").ifBlank { element.attr("src") }
        if (raw.isBlank()) null
        else base.buildUpon().encodedPath(if (raw.startsWith("/")) raw else "/$raw").build().toString()
    }.getOrNull()
}

private fun fetchJsonEntries(source: VideoApiSource, keyword: String, page: Int): List<VideoEntry> {
    require(isHttpUrl(source.endpoint)) { "接口地址无效：公开接口须使用 HTTPS，HTTP 仅允许本机/私有局域网地址" }
    val safePage = page.coerceIn(1, 1_000)
    val headers = parseHeaderMap(source.headersJson)
    val requestUrl = if (source.method.equals("GET", true)) {
        val separator = if (source.endpoint.contains('?')) "&" else "?"
        source.endpoint + separator + URLEncoder.encode(source.keywordParam.ifBlank { "q" }, "UTF-8") + "=" + URLEncoder.encode(keyword, "UTF-8") + "&" + URLEncoder.encode(source.pageParam.ifBlank { "page" }, "UTF-8") + "=" + safePage
    } else source.endpoint
    val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 12_000
        requestMethod = if (source.method.equals("POST", true)) "POST" else "GET"
        instanceFollowRedirects = false
        headers.forEach { (key, value) -> setRequestProperty(key, value) }
        setRequestProperty("Accept", "application/json, text/plain;q=0.9, */*;q=0.8")
        if (source.method.equals("POST", true)) {
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
    }
    return try {
        if (source.method.equals("POST", true)) {
            val escapedKeyword = JSONObject.quote(keyword)
            val body = source.postBodyTemplate
                .replace("{keywordJson}", escapedKeyword)
                .replace("{keyword}", keyword.replace("\\", "\\\\").replace("\"", "\\\""))
                .replace("{page}", safePage.toString())
            JSONObject(body) // Validate after substitution to prevent malformed request bodies.
            connection.outputStream.use { output -> output.write(body.toByteArray(StandardCharsets.UTF_8)) }
        }
        val code = connection.responseCode
        if (code in 300..399) error("接口返回重定向（HTTP $code）。为避免请求头被转发到其他主机，已阻止自动跳转；请填写最终的 HTTPS URL。")
        val input = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = input?.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= 4 * 1024 * 1024) { "接口响应超过 4 MiB，已停止读取" }
                output.write(buffer, 0, count)
            }
            output.toString(StandardCharsets.UTF_8.name())
        }.orEmpty()
        if (code !in 200..299) error("HTTP $code：${response.take(180)}")
        val root = JSONObjectOrArray.parse(response)
        val listValue = if (source.listPath.isBlank()) root else jsonAtPath(root, source.listPath)
        val array = when (listValue) {
            is JSONArray -> listValue
            is JSONObject -> listValue.optJSONArray("list") ?: listValue.optJSONArray("items") ?: JSONArray()
            else -> JSONArray()
        }
        buildList {
            for (index in 0 until minOf(array.length(), 100)) {
                val item = array.optJSONObject(index) ?: continue
                val title = jsonAtPath(item, source.titlePath)?.toString()?.trim().orEmpty()
                val url = jsonAtPath(item, source.urlPath)?.toString()?.trim().orEmpty()
                if (title.isBlank() || !isHttpUrl(url)) continue
                val cover = jsonAtPath(item, source.coverPath)?.toString()?.trim().orEmpty()
                val description = jsonAtPath(item, source.descriptionPath)?.toString()?.trim().orEmpty()
                add(VideoEntry(id = "${source.id}:$index:$url", title = title.take(180), url = url, cover = cover.take(2048), description = description.take(500), local = false, sourceId = source.id, sourceLabel = source.name))
            }
        }
    } finally {
        connection.disconnect()
    }
}

/**
 * Apple CMS V10-compatible directory adapter. It only understands the documented JSON
 * fields and never evaluates response content. A source can return multiple play lines
 * and episodes in vod_play_url; the first absolute HTTP(S) URL is used for the list entry.
 */
private fun fetchAppleCmsEntries(source: VideoApiSource, keyword: String, page: Int): List<VideoEntry> {
    val safePage = page.coerceIn(1, 1_000)
    val query = "ac=videolist&wd=" + URLEncoder.encode(keyword, "UTF-8") + "&pg=" + safePage
    val raw = requestAppleCmsText(source, query)
    val root = parseJsonObjectOrArray(raw)
    val array = when (root) {
        is JSONArray -> root
        is JSONObject -> root.optJSONArray("list") ?: root.optJSONArray("data") ?: JSONArray()
        else -> JSONArray()
    }
    return buildList {
        for (index in 0 until minOf(array.length(), 100)) {
            val item = array.optJSONObject(index) ?: continue
            appleCmsEntry(item, source, index)?.let { add(it) }
        }
    }
}

internal fun firstAppleCmsPlayUrl(raw: String): String? {
    if (raw.isBlank()) return null
    val lines = if (raw.contains("$$$")) raw.split("$$$") else listOf(raw)
    for (line in lines) {
        for (part in line.split('#')) {
            val candidate = if (part.contains('$')) part.substringAfter('$').trim() else part.trim()
            if (isHttpUrl(candidate)) return candidate
        }
    }
    return null
}

internal fun resolveCmsAsset(endpoint: String, raw: String): String {
    val value = raw.trim()
    if (value.isBlank()) return ""
    if (isHttpUrl(value)) return value
    if (value.startsWith("//")) {
        val scheme = runCatching { Uri.parse(endpoint).scheme }.getOrNull().orEmpty().ifBlank { "https" }
        return "$scheme:$value"
    }
    return runCatching {
        val base = Uri.parse(endpoint)
        base.buildUpon()
            .encodedQuery(null)
            .encodedFragment(null)
            .encodedPath(if (value.startsWith("/")) value else "/" + value)
            .build()
            .toString()
    }.getOrDefault("")
}

private object JSONObjectOrArray {
    fun parse(raw: String): Any {
        val clean = raw.trim().removePrefix("\uFEFF")
        require(clean.isNotBlank()) { "接口返回内容为空" }
        return when (clean.first()) {
            '{' -> JSONObject(clean)
            '[' -> JSONArray(clean)
            else -> error("接口返回的不是 JSON 对象或数组")
        }
    }
}

private fun jsonAtPath(root: Any?, path: String): Any? {
    if (path.isBlank() || path == ".") return root
    var current: Any? = root
    path.split('.').filter { it.isNotBlank() }.forEach { segment ->
        current = when (val value = current) {
            is JSONObject -> value.opt(segment)
            is JSONArray -> segment.toIntOrNull()?.let { value.opt(it) }
            else -> null
        }
    }
    return when (current) {
        JSONObject.NULL -> null
        is JSONObject, is JSONArray -> current
        else -> current
    }
}
