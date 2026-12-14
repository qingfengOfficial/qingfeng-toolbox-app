package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.LocalThemeDark
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.ui.QfRoutes
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

private class MusicDiscoverMemoryCache {
    var platformKey: String = ""
    var hot: List<OnlineSong> = emptyList()
    var news: List<OnlineSong> = emptyList()
    var playlists: List<OnlinePlaylist> = emptyList()
    var hotWords: List<String> = emptyList()
    var loadedAt: Long = 0L
}

/** 音乐发现页：频道胶囊 + 问候诗句 + TOP500 榜单卡片 + 推荐列表 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicDiscoverScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val playbackController = remember { MusicPlaybackController(context, container.media) }
    val scope = rememberCoroutineScope()
    var channel by remember { mutableIntStateOf(0) }
    // 各频道/搜索列表的滚动状态：LazyColumn 离开组合会丢 state，这里跨频道切换保持各自滚动位置
    val listStates = remember { (0..6).associateWith { LazyListState() } }
    var hotSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var newSongs by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<OnlinePlaylist>>(emptyList()) }
    var toplists by remember { mutableStateOf<List<NcmToplistInfo>>(emptyList()) }   // 官方排行榜列表（对齐 MobMusic）
    var dailyRecommendation by remember { mutableStateOf<MusicDailyRecommendation?>(null) }
    // 频道独立数据（热歌/新歌/飙升/原创各自拉取，避免数据同源）：index=1..5 对应 channels 下标
    var channelSongs by remember { mutableStateOf<Map<Int, List<OnlineSong>>>(emptyMap()) }
    var channelPlatformKey by remember { mutableStateOf(MusicSourceStore.searchPlatform(context).id) }
    var channelLoading by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // Voyage 刊头需要展示收藏数量；一次性异步读取，避免在组合期做 SharedPreferences 磁盘 I/O。
    var favoriteCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        favoriteCount = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { MusicFavorites.load(context).size }.getOrDefault(0)
        }
    }
    val voyageGreetingPair = rememberGreeting()
    val voyageGreeting = voyageGreetingPair.first
    val voyagePoem = voyageGreetingPair.second
    // ── 搜索状态 ──
    var query by remember { mutableStateOf("") }
    var searchType by remember { mutableStateOf(MusicSearchType.SONG) }
    var searching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<OnlineSong>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    var hotWords by remember { mutableStateOf<List<String>>(emptyList()) }
    var searchMessage by remember { mutableStateOf<String?>(null) }
    // 全局操作提示（播放失败/加载失败等，3 秒后自动消失）
    var actionMessage by remember { mutableStateOf<String?>(null) }
    // 下载设置：音质选择弹窗 + 系统文件管理器选择保存文件夹（SAF OpenDocumentTree）
    // 用 rememberSaveable 存基础字段（id/title/artist）：页面因数据加载/重建时不丢弹窗目标
    var downloadTargetId by rememberSaveable { mutableStateOf(0L) }
    var downloadTargetTitle by rememberSaveable { mutableStateOf("") }
    var downloadTargetArtist by rememberSaveable { mutableStateOf("") }
    // 【D】内嵌封面/歌词：弹窗确认时重建 OnlineSong 需要完整 album/coverUrl（之前硬编码 "" 导致封面丢失）
    var downloadTargetAlbum by rememberSaveable { mutableStateOf("") }
    var downloadTargetCover by rememberSaveable { mutableStateOf("") }
    var downloadQuality by remember { mutableStateOf("320k") }
    // 【下载目录·文件管理应用选择】OpenDocumentTree 选目录（SAF 持久授权，无需 MANAGE_EXTERNAL_STORAGE）
    val downloadPrefs = context.getSharedPreferences("music_download", Context.MODE_PRIVATE)
    val savedDirUri = remember { downloadPrefs.getString("dir_uri", null) }
    var downloadDirUri by remember { mutableStateOf(savedDirUri?.let { runCatching { Uri.parse(it) }.getOrNull() }) }
    var downloadDirName by remember { mutableStateOf(downloadPrefs.getString("dir_name", null) ?: "未选择文件夹") }
    val chooseDownloadDir = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        downloadDirUri = uri
        // 显示名：取 DocumentFile 名称；取不到用 uri 尾段
        val name = runCatching {
            androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri)?.name
        }.getOrNull()?.takeIf { it.isNotBlank() }
        downloadDirName = name ?: uri.lastPathSegment?.substringAfterLast(':') ?: "已选择文件夹"
        downloadPrefs.edit().putString("dir_uri", uri.toString()).putString("dir_name", downloadDirName).apply()
    }
    // 【C】下载歌词勾选（默认不勾）
    var downloadLyric by remember { mutableStateOf(false) }
    // 【下载通知权限】点下载时若未授权先弹系统框（权限仅影响下载完成通知，拒绝不拦截下载、不跳设置页）
    val downloadPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { /* 回调无需处理：无论授权与否都继续下载流程 */ }
// 发现页内存缓存必须跨 Compose 重组存活，否则每次重组都会丢失“秒显”缓存。
    val discoverCache = remember { MusicDiscoverMemoryCache() }

    val channels = listOf("推荐", "热歌", "新歌", "歌单", "飙升", "原创")
    // 平台切换/下拉刷新竞态：旧平台慢响应不能覆盖新平台内容。
    var loadSeq by remember { mutableIntStateOf(0) }
    fun load() {
        val generation = ++loadSeq
        // 1) 内存缓存秒显（3 分钟内直接用旧数据渲染首屏）
        val cached = discoverCache
        val platformKey = MusicSourceStore.searchPlatform(context).id
        if (cached.platformKey == platformKey && cached.loadedAt > 0L && System.currentTimeMillis() - cached.loadedAt < 3 * 60_000L) {
            hotSongs = cached.hot
            newSongs = cached.news
            playlists = cached.playlists
            hotWords = cached.hotWords
            loading = false
        } else {
            // 2) 磁盘缓存秒显（上次会话的数据，避免每次进入都白屏加载）
            val disk = MusicDiscoverCache.load(context, platformKey)
            if (disk != null) {
                hotSongs = disk.hot
                newSongs = disk.news
                playlists = disk.playlists
                hotWords = disk.hotWords
                toplists = disk.toplists
                discoverCache.hot = disk.hot
                discoverCache.news = disk.news
                discoverCache.playlists = disk.playlists
                discoverCache.hotWords = disk.hotWords
                discoverCache.loadedAt = disk.cachedAt
                loading = false
                MusicLog.d("discover", "磁盘缓存秒显 platform=$platformKey hot=${disk.hot.size} news=${disk.news.size}")
            } else {
                loading = true
            }
        }
        error = null
        scope.launch {
            // 关键：先恢复干净的通道（防止历史切换污染 baseUrl/sourceMode 导致加载失败）
            MusicApiClient.loadBase(context)
            MusicApiClient.loadMode(context)
            // 渐进式加载：先并行拉热歌+新歌（最快的数据源），一旦有数据立即显示，
            // 歌单/热搜后台补齐——首屏不等最慢接口（提速核心）
            // 热歌/新歌严格跟随用户选的平台；非网易云平台不回退网易云。
            // 每日推荐最先并发启动：它与热歌/新歌互不依赖，先发能少等一个 RTT。
            scope.launch {
                val daily = runCatching { MusicApiClient.dailyRecommendationsAny(50) }.getOrNull()
                if (generation == loadSeq && daily != null && daily.songs.isNotEmpty()) {
                    dailyRecommendation = daily
                }
            }
            val (hot, news) = kotlinx.coroutines.coroutineScope {
                val a1 = async { runCatching { MusicApiClient.discoverHotAny(60) }.getOrDefault(emptyList<OnlineSong>()) }
                val a2 = async { runCatching { MusicApiClient.discoverNewAny(50) }.getOrDefault(emptyList<OnlineSong>()) }
                a1.await() to a2.await()
            }
            if (generation != loadSeq) return@launch
            hotSongs = hot
            newSongs = news
            discoverCache.hot = hot
            discoverCache.news = news
            loading = false
            // 后台补齐歌单+热搜+榜单列表（不阻塞首屏）
            val (pls, words, tops) = kotlinx.coroutines.coroutineScope {
                val a3 = async { runCatching { MusicApiClient.personalizedPlaylistsAny(30) }.getOrDefault(emptyList<OnlinePlaylist>()) }
                val a4 = async { runCatching { MusicApiClient.hotSearchAny(8) }.getOrDefault(emptyList<String>()) }
                val a5 = async { runCatching { MusicApiClient.toplistListAny() }.getOrDefault(emptyList<NcmToplistInfo>()) }
                Triple(a3.await(), a4.await(), a5.await())
            }
            if (generation != loadSeq) return@launch
            playlists = pls
            hotWords = words
            toplists = tops
            discoverCache.platformKey = platformKey
            discoverCache.playlists = pls
            discoverCache.hotWords = words
            discoverCache.loadedAt = System.currentTimeMillis()
            // 磁盘缓存落盘（按平台隔离，下次进页秒显）
            MusicDiscoverCache.save(
                context, platformKey,
                MusicDiscoverCache.DiscoverData(
                    hot = hot, news = news, playlists = pls,
                    hotWords = words, toplists = tops,
                    cachedAt = System.currentTimeMillis(),
                )
            )
            if (generation != loadSeq) return@launch
            refreshing = false
            if (hot.isEmpty() && news.isEmpty() && pls.isEmpty()) {
                val p = MusicSourceStore.searchPlatform(context)
                error = if (p == MusicSourceStore.SearchPlatform.BILIBILI ||
                    p == MusicSourceStore.SearchPlatform.QISHUI
                ) {
                    "【${p.title}】当前仅支持账号歌单，公开搜索/榜单尚未接入\n请切换网易云、QQ、酷狗、酷我或聚合平台"
                } else {
                    "【${p.title}】暂时没有返回内容：热歌/新歌/歌单均为空\n请检查网络，或切换其它 API 平台后重试"
                }
                MusicLog.e("discover", "发现页全部加载失败 platform=$platformKey hot=${hot.size} news=${news.size} pls=${pls.size}")
            } else {
                // 部分失败也提示（不阻塞整页）；非网易云/聚合平台没有歌单广场，不算失败。
                val supportsPlaylistPlaza = platformKey == "netease" || platformKey == "aggregate"
                val failed = buildList {
                    if (hot.isEmpty()) add("热歌榜")
                    if (news.isEmpty()) add("新歌")
                    if (pls.isEmpty() && supportsPlaylistPlaza) add("歌单")
                }
                if (failed.isNotEmpty()) {
                    actionMessage = "部分数据未加载：${failed.joinToString("、")}"
                    delay(4000)
                    actionMessage = null
                }
            }
        }
    }

    var observedPlatformId by remember { mutableStateOf(MusicSourceStore.searchPlatform(context).id) }

    // 搜索竞态 token：每次发起搜索递增，响应返回时若 token 不是最新则丢弃（防止旧请求覆盖新结果）
    var searchSeq by remember { mutableIntStateOf(0) }

    fun doSearch() {
        if (query.isBlank()) return
        val myToken = ++searchSeq
        searching = true
        searched = true
        searchMessage = null
        scope.launch {
            // 统一走 searchAny：内部按搜索源分发
            // - LX 模式 → 脚本源（酷狗/QQ 真实平台）
            // - 酷狗/QQ → 真实平台 API（不再固定网易云代理）
            // - 聚合/网易云/其他 → 原网易云通道
            val currentPlatform = MusicSourceStore.searchPlatform(context)
            val results = runCatching { MusicApiClient.searchAny(query.trim(), searchType, 100) }
                .getOrElse { e ->
                    if (myToken != searchSeq) return@launch // 过期响应，丢弃
                    searchMessage = "【${currentPlatform.title}】搜索失败：${e.message ?: "网络异常"}，请检查网络或切换搜索源"
                    MusicLog.e("search", "搜索失败平台=${currentPlatform.title} err=${e.message ?: "网络异常"}")
                    searching = false
                    refreshing = false
                    return@launch
                }
            if (myToken != searchSeq) return@launch // 过期响应，丢弃（不覆盖新结果）
            searchResults = results
            searching = false
            refreshing = false
            if (results.isEmpty()) searchMessage = "【${currentPlatform.title}】没有找到“${query.trim()}”的${searchType.title}结果"
        }
    }

    // 输入即搜索（实时匹配）：query 变化后防抖 400ms 自动搜索，输入过程中下方实时出现匹配歌曲
    LaunchedEffect(query, searchType) {
        if (query.isBlank()) return@LaunchedEffect
        delay(400)
        // 防抖后触发搜索；若期间 query 又变，本协程已被取消，不会执行到这里
        doSearch()
    }

    /** 频道独立数据：热歌、新歌、飙升、原创均按当前选择的平台加载对应榜单。 */
    fun loadChannel(idx: Int, force: Boolean = false) {
        if (idx !in 1..5) return
        // 平台切换后清掉旧平台的频道缓存，防止标题已切换但列表仍显示旧平台歌曲。
        val selectedPlatformKey = MusicSourceStore.searchPlatform(context).id
        if (selectedPlatformKey != channelPlatformKey) {
            channelSongs = emptyMap()
            channelPlatformKey = selectedPlatformKey
        }
        // 已加载过则直接复用（切回秒显）；用户下拉刷新时强制重取。
        if (!force && channelSongs.containsKey(idx)) return
        channelLoading = true
        scope.launch {
            val songs = when (idx) {
                1 -> runCatching { MusicApiClient.rankingForCurrentPlatform(1, 60) }.getOrDefault(emptyList())
                2 -> runCatching { MusicApiClient.rankingForCurrentPlatform(2, 60) }.getOrDefault(emptyList())
                4 -> runCatching { MusicApiClient.rankingForCurrentPlatform(4, 60) }.getOrDefault(emptyList())
                5 -> runCatching { MusicApiClient.rankingForCurrentPlatform(5, 60) }.getOrDefault(emptyList())
                else -> emptyList()
            }
            channelSongs = channelSongs + (idx to songs)
            channelLoading = false
            refreshing = false
        }
    }

    /** 平台内容整体作废并重载；不负责写 Store，供切换按钮和返回前台时复用。 */
    fun reloadForPlatform(target: MusicSourceStore.SearchPlatform) {
        // 内存缓存按平台隔离；切换后旧热歌/新歌/歌单不能继续显示。
        discoverCache.platformKey = ""
        discoverCache.loadedAt = 0L
        hotSongs = emptyList()
        newSongs = emptyList()
        playlists = emptyList()
        toplists = emptyList()
        hotWords = emptyList()
        dailyRecommendation = null
        channelSongs = emptyMap()
        channelPlatformKey = target.id
        loading = true
        error = null
        if (channel in 1..5 && channel != 3) loadChannel(channel, force = true)
        if (query.isNotBlank()) doSearch()
        load()
    }

    /** 切换 API 平台：旧平台的榜单/歌单/每日推荐必须整体作废，不能只刷新当前频道。 */
    fun switchContentPlatform(target: MusicSourceStore.SearchPlatform) {
        if (MusicSourceStore.searchPlatform(context) == target) return
        MusicSourceStore.setSearchPlatform(context, target)
        observedPlatformId = target.id
        reloadForPlatform(target)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val current = MusicSourceStore.searchPlatform(context)
                if (current.id != observedPlatformId) {
                    observedPlatformId = current.id
                    // 外部切换平台：回到推荐页并清空旧平台数据，避免频道停留在旧榜单。
                    channel = 0
                    reloadForPlatform(current)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun refreshCurrentList() {
        refreshing = true
        when {
            searched && query.isNotBlank() -> doSearch()
            channel in setOf(1, 2, 4, 5) -> loadChannel(channel, force = true)
            else -> load()
        }
    }

    LaunchedEffect(Unit) { load() }

    fun playSong(song: OnlineSong, list: List<OnlineSong>) {
        scope.launch {
            // 【点歌加载提示】startSong 取链最长 12s，期间给用户可见反馈（不再"点了没反应"）
            actionMessage = "正在获取《${song.title}》播放地址…"
            val result = playbackController.startSong(
                song = song,
                list = list,
                preferredSource = MusicPlaybackPreferences.sourceName(context),
            )
            if (result == null) {
                actionMessage = "无法获取《${song.title}》的可播放音源，正在尝试其它音源"
                delay(3500)
                actionMessage = null
                return@launch
            }
            actionMessage = null
            navController.navigate(MediaPlayerRoute.create(android.net.Uri.parse(result.url))) { launchSingleTop = true }
        }
    }

    fun playAll(list: List<OnlineSong>, startIndex: Int = 0) {
        if (list.isEmpty()) return
        scope.launch {
            val target = list[startIndex.coerceIn(0, list.lastIndex)]
            // 【点歌加载提示】同上
            actionMessage = "正在获取《${target.title}》播放地址…"
            val result = playbackController.startSong(
                song = target,
                list = list,
                preferredSource = MusicPlaybackPreferences.sourceName(context),
            )
            if (result == null) {
                actionMessage = "当前列表暂时没有可播放音源"
                delay(3500)
                actionMessage = null
                return@launch
            }
            actionMessage = null
            navController.navigate(MediaPlayerRoute.create(android.net.Uri.parse(result.url))) { launchSingleTop = true }
        }
    }

    /** 下载在线歌曲：弹音质选择 + 保存文件夹（SAF 系统文件管理器选目录）。 */
    fun downloadSong(song: OnlineSong) {
        // 【下载通知权限】Android 13+ 未授权时先弹系统框（拒绝不拦截，仅影响下载完成通知）
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            downloadPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        MusicLog.d("download", "downloadSong 被调用 song=${song.id} ${song.title}")
        downloadTargetId = song.id
        downloadTargetTitle = song.title
        downloadTargetArtist = song.artist
        // 【D】存完整专辑/封面，供弹窗确认后重建 OnlineSong 内嵌封面使用
        downloadTargetAlbum = song.album
        downloadTargetCover = song.coverUrl
    }

    /** 真正执行下载（音质已选定）。保存到文件管理应用选择的 SAF 目录（OpenDocumentTree 持久授权）。 */
    fun doDownload(song: OnlineSong, quality: String, dirUri: Uri) {
        val key = "song_${song.id}_$quality"
        if (MusicDownloader.isDownloading(key)) {
            actionMessage = "《${song.title}》正在下载中…"
            return
        }
        val br = when (quality) {
            "128k" -> 128000
            "flac" -> 999000
            else -> 320000
        }
        val isHighQuality = quality != "128k" // 高品质（320k/flac）自动内嵌封面+歌词；128k 保持原流程
        scope.launch {
            val url = MusicApiClient.songUrlAny(song.id, br)
            if (url == null) {
                actionMessage = "无法获取《${song.title}》的播放地址，下载失败"
                delay(3000)
                actionMessage = null
                return@launch
            }
            actionMessage = "正在下载《${song.title}》($quality)…"
            val ok: Boolean
            var lyricOk = false
            if (isHighQuality) {
                // 【D】高品质：自动内嵌封面+歌词（jaudiotagger，写进音频文件本身），SAF 目录
                val payload = runCatching { MusicApiClient.lyricDetailedAny(song.id) }.getOrNull()
                val lrc = payload?.let { if (it.yrc.isNotBlank()) it.yrc else it.lrc }.orEmpty()
                val uri = MusicDownloader.downloadHighQualityToDir(
                    context = context,
                    url = url,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    coverUrl = song.coverUrl,
                    lyricContent = lrc.ifBlank { null },
                    key = key,
                    dirUri = dirUri,
                    requestedQuality = quality,
                )
                ok = uri != null
                lyricOk = lrc.isNotBlank() // 内嵌路径：只要拿到歌词就算成功（写入结果不强校验）
            } else {
                // 128k：SAF 目录（downloadToDir 内部走 writeViaSafDir）
                ok = MusicDownloader.downloadToDir(
                    context = context,
                    url = url,
                    title = song.title,
                    artist = song.artist,
                    key = key,
                    dirUri = dirUri,
                    requestedQuality = quality,
                ) != null
                // 【C】勾选了「下载歌词」：音频下载成功后，拉歌词写同名 .lrc 到同一 SAF 目录
                if (ok && downloadLyric) {
                    lyricOk = runCatching {
                        val payload = MusicApiClient.lyricDetailedAny(song.id)
                        val lrc = if (payload.yrc.isNotBlank()) payload.yrc else payload.lrc
                        lrc.isNotBlank() && MusicDownloader.downloadLyricToDir(
                            context = context,
                            dirUri = dirUri,
                            title = song.title,
                            lrcContent = lrc,
                        ) != null
                    }.getOrDefault(false)
                }
            }
            actionMessage = if (ok) {
                if (isHighQuality) "《${song.title}》已保存到所选文件夹（内嵌封面歌词）"
                else if (downloadLyric) "《${song.title}》已保存到所选文件夹" + if (lyricOk) "（含歌词）" else "（歌词获取失败）"
                else "《${song.title}》已保存到所选文件夹"
            } else "《${song.title}》下载失败"
            if (ok) {
                StatusNotifier.show(
                    context = context,
                    title = "音乐下载完成",
                    message = "《${song.title}》已保存到所选文件夹",
                    id = (song.id xor song.id.ushr(32)).toInt().coerceAtLeast(1),
                    feature = StatusNotifier.Feature.MUSIC,
                    route = QfRoutes.MUSIC_DOWNLOADS,
                )
            }
            delay(3000)
            actionMessage = null
        }
    }

    // 外层 Box：Scaffold 内容 + 底部浮动操作提示（覆盖在内容之上）
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color.Transparent,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // ── 下载音质选择弹窗（含自定义文件夹） ──
            if (downloadTargetId != 0L) {
                MusicLog.d("download", "AlertDialog 进入渲染分支 id=$downloadTargetId title=$downloadTargetTitle")
                val target = OnlineSong(
                    id = downloadTargetId,
                    title = downloadTargetTitle,
                    artist = downloadTargetArtist,
                    album = "",
                    durationMs = 0L,
                    coverUrl = "",
                    songUrl = null,
                )
                AlertDialog(
                    onDismissRequest = { downloadTargetId = 0L },
                    title = { Text("下载《${target.title}》") },
                    text = {
                        Column {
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
                            Text("保存文件夹：", style = MaterialTheme.typography.labelLarge)
                            // 【下载目录·文件管理应用选择】点击弹出系统文件管理器选目录（SAF 持久授权）
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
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
                                )
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "选择文件夹", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                            // 【C】下载歌词勾选项（默认不勾；勾选后音频下载完自动拉歌词写同名 .lrc）
                            Spacer(Modifier.height(8.dp))
                            Row(
                                Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                    .clickable { downloadLyric = !downloadLyric }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                androidx.compose.material3.Checkbox(
                                    checked = downloadLyric,
                                    onCheckedChange = { downloadLyric = it },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "同时下载歌词（.lrc）",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val s = if (downloadTargetId != 0L) OnlineSong(
                                id = downloadTargetId,
                                title = downloadTargetTitle,
                                artist = downloadTargetArtist,
                                album = downloadTargetAlbum,
                                durationMs = 0L,
                                coverUrl = downloadTargetCover,
                                songUrl = null,
                            ) else null
                            downloadTargetId = 0L
                            val dir = downloadDirUri
                            if (s != null && dir != null) doDownload(s, downloadQuality, dir)
                        },
                        enabled = downloadDirUri != null,
                    ) { Text("下载") }
                    },
                    dismissButton = { TextButton(onClick = { downloadTargetId = 0L }) { Text("取消") } },
                )
            }
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { refreshCurrentList() },
                modifier = Modifier.fillMaxSize(),
            ) {
            when {
                searched -> LazyColumn(state = listStates.getValue(6), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 116.dp, bottom = 200.dp)) {
                    // 搜索栏随列表滚动（不固定顶部）
                    item {
                        Spacer(Modifier.height(4.dp))
                        DiscoverSearchBar(
                            query = query,
                            searchType = searchType,
                            onType = { nextType ->
                                if (nextType != searchType) {
                                    searchSeq++
                                    searchResults = emptyList()
                                    searchMessage = null
                                    searching = query.isNotBlank()
                                    searchType = nextType
                                }
                            },
                            platform = MusicSourceStore.searchPlatform(context),
                            onPlatform = { p -> switchContentPlatform(p) },
                            onOpenSearch = { navController.navigate(com.toolbox.allinone.ui.QfRoutes.MUSIC_SEARCH) { launchSingleTop = true } },
                        )
                    }
                    if (searching) {
                        item { DiscoverListSkeleton(4) }
                    } else {
                        searchMessage?.let { msg ->
                            item { Text(msg, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
                        }
                        if (searchResults.isNotEmpty()) {
                            item {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("搜索结果（${searchResults.size}）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    if (searchType == MusicSearchType.SONG) {
                                        TextButton(onClick = { playAll(searchResults.filter { it.resultType == MusicSearchType.SONG }, 0) }) { Text("播放全部") }
                                    }
                                }
                            }
                            itemsIndexed(searchResults, key = { i, s -> "search_${s.resultType.name}_${i}_${s.id}" }) { _, result ->
                                if (result.resultType == MusicSearchType.SONG) {
                                    SongRow(
                                        result,
                                        sub = listOf(result.artist, result.album, formatDuration(result.durationMs)).filter { it.isNotBlank() }.joinToString(" · "),
                                        onClick = { playSong(result, searchResults.filter { it.resultType == MusicSearchType.SONG }) },
                                        onDownload = { downloadSong(result) },
                                    )
                                } else {
                                    // 目录搜索项不是可播放歌曲：打开对应详情，不显示下载/播放操作。
                                    Row(
                                        Modifier.fillMaxWidth().clickable {
                                            when (result.resultType) {
                                                MusicSearchType.ALBUM -> navController.navigate("music_album/${result.id}") { launchSingleTop = true }
                                                MusicSearchType.ARTIST -> navController.navigate("music_artist/${result.id}") { launchSingleTop = true }
                                                MusicSearchType.PLAYLIST -> navController.navigate("online_playlist/${result.id}") { launchSingleTop = true }
                                                MusicSearchType.SONG -> Unit
                                            }
                                        }.padding(horizontal = 16.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SongCoverImage(coverUrl = result.coverUrl, size = 48.dp)
                                        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(result.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val detail = listOf(result.artist, result.detailText).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                                            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(
                                            when (result.resultType) {
                                                MusicSearchType.ALBUM -> "专辑"
                                                MusicSearchType.ARTIST -> "歌手"
                                                MusicSearchType.PLAYLIST -> "歌单"
                                                MusicSearchType.SONG -> ""
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                loading -> Column(Modifier.fillMaxSize()) { DiscoverListSkeleton(6) }
                error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        androidx.compose.material3.OutlinedButton(onClick = { load() }) { Text("重试") }
                    }
                }
                else -> {
                    // 频道切换（channel 0=推荐 1=热歌 2=新歌 3=歌单 4=飙升 5=原创）
                    // 1/2/4/5 用独立榜单数据（loadChannel 拉取），0/3 用已有聚合数据
                    val channelList: List<OnlineSong> = when (channel) {
                        1, 2, 4, 5 -> channelSongs[channel].orEmpty()
                        else -> emptyList()
                    }
                    if (channel == 0 || channel == 3) {
                        // 推荐页：TOP500 + 热歌 + 新歌 + 歌单
                        LazyColumn(state = listStates.getValue(channel), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 116.dp, bottom = 200.dp)) {
                            // 顶部信息栏随列表滚动（不固定）
                            item {
                                if (MusicThemeState.isVoyage()) {
                                    MusicVoyageMasthead(
                                        greeting = voyageGreeting,
                                        poem = voyagePoem,
                                        songCount = hotSongs.size.coerceAtLeast(0),
                                        favoriteCount = favoriteCount,
                                        playlistCount = playlists.size,
                                        songLabel = "热歌",
                                        sourceLabel = MusicSourceStore.searchPlatform(context).title,
                                    )
                                    val heroSong = dailyRecommendation?.songs?.firstOrNull() ?: hotSongs.firstOrNull()
                                    if (channel == 0 && heroSong != null) {
                                        val heroQueue = dailyRecommendation?.songs?.takeIf { it.isNotEmpty() } ?: hotSongs
                                        val isDailyHero = dailyRecommendation?.songs?.any { it.id == heroSong.id } == true
                                        MusicVoyageHero(
                                            song = heroSong,
                                            onPlay = { playSong(heroSong, heroQueue) },
                                            onShuffle = { playAll(heroQueue, 0) },
                                            eyebrow = if (isDailyHero) "DAILY MIX · 今日推荐" else "EDITOR'S PICK · 今日热歌",
                                            supportingText = if (isDailyHero) {
                                                dailyRecommendation?.reasons?.get(heroSong.id).orEmpty()
                                            } else "",
                                        )
                                        Spacer(Modifier.height(10.dp))
                                    }
                                } else {
                                    Spacer(Modifier.height(6.dp))
                                }
                                ChannelCapsule(
                                    channels = channels,
                                    selected = channel,
                                    onSelect = { channel = it; loadChannel(it) },
                                    countMap = mapOf(
                                        "热歌" to hotSongs.size.coerceAtLeast(0),
                                        "新歌" to newSongs.size.coerceAtLeast(0),
                                        "歌单" to playlists.size.coerceAtLeast(0),
                                    ),
                                )
                                Spacer(Modifier.height(4.dp))
                                DiscoverSearchBar(
                                    query = query,
                                    searchType = searchType,
                                    onType = { searchType = it },
                                    platform = MusicSourceStore.searchPlatform(context),
                                    onPlatform = { p -> switchContentPlatform(p) },
                                    onOpenSearch = { navController.navigate(com.toolbox.allinone.ui.QfRoutes.MUSIC_SEARCH) { launchSingleTop = true } },
                                )
                                if (channel == 0) {
                                    dailyRecommendation?.let { daily ->
                                        MusicDailyShelf(
                                            daily = daily,
                                            onOpenSong = { song -> playSong(song, daily.songs) },
                                            onPlayAll = { playAll(daily.songs, 0) },
                                        )
                                    }
                                }
                            }
                            if (channel == 3 && playlists.isEmpty()) {
                                item {
                                    Text(
                                        "当前 API 平台暂未接入歌单广场；歌单仍按网易云/聚合平台显示，切回对应平台即可浏览。",
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            if (channel == 0) {
                                // 官方排行榜横排（对齐 MobMusic：封面+榜名+播放量+更新频率）
                                if (toplists.isNotEmpty()) {
                                    item {
                                        if (MusicThemeState.isVoyage()) {
                                            MusicChartShelf(
                                                charts = toplists,
                                                onOpen = { chart ->
                                                    navController.navigate("online_playlist/${chart.id}") { launchSingleTop = true }
                                                },
                                                onOpenAll = {
                                                    navController.navigate(QfRoutes.MUSIC_RANKINGS) { launchSingleTop = true }
                                                },
                                            )
                                        } else {
                                            ToplistSection(toplists, navController)
                                        }
                                    }
                                } else {
                                    item {
                                        val platformTitle = MusicSourceStore.searchPlatform(context).title
                                        TopListCard(
                                            title = if (platformTitle.contains("网易云")) "TOP500" else "$platformTitle 热歌",
                                            subtitle = if (platformTitle.contains("网易云")) "云音乐热歌榜 · 全网热门单曲" else "当前 API 平台的热歌榜",
                                            songCount = hotSongs.size.coerceAtLeast(0),
                                            onPlay = { playAll(hotSongs, 0) },
                                        )
                                    }
                                }
                            }
                            if (MusicThemeState.isVoyage() && channel == 0 && playlists.isNotEmpty()) {
                                item {
                                    MusicVoyagePlaylistShelf(
                                        playlists = playlists,
                                        onOpen = { playlist ->
                                            navController.navigate("online_playlist/${playlist.id}") { launchSingleTop = true }
                                        },
                                    )
                                }
                            }
                            if (channel == 0 && hotSongs.isNotEmpty()) {
                                item { SectionHeader("热歌榜", "实时榜单入口") { playAll(hotSongs, 0) } }
                                itemsIndexed(hotSongs, key = { i, s -> "hot_${i}_${s.id}" }) { index, song ->
                                    RankedSongRow(index + 1, song, onClick = { playSong(song, hotSongs) }, onDownload = { downloadSong(song) }, onFavorite = {})
                                }
                            }
                            if (channel == 0 && newSongs.isNotEmpty()) {
                                item { HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.surfaceVariant) }
                                item { SectionHeader("新歌速递", "最新上架歌曲") { playAll(newSongs, 0) } }
                                itemsIndexed(newSongs, key = { i, s -> "new_${i}_${s.id}" }) { _, song ->
                                    SongRow(song, onClick = { playSong(song, newSongs) }, onDownload = { downloadSong(song) })
                                }
                            }
                            // Voyage 推荐页已经有 MusicVoyagePlaylistShelf，避免同一批歌单再以 Material 列表重复出现。
                            if (playlists.isNotEmpty() && !(MusicThemeState.isVoyage() && channel == 0)) {
                                item { HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.surfaceVariant) }
                                item { SectionHeader(if (channel == 3) "歌单推荐大全" else "为你推荐歌单", if (channel == 3) "按风格与场景探索歌单" else "发现更多氛围与风格歌单") { navController.navigate(QfRoutes.MUSIC_RECOMMENDATIONS) { launchSingleTop = true } } }
                                itemsIndexed(playlists.take(if (channel == 3) 24 else 12), key = { i, pl -> "pl_${i}_${pl.id}" }) { i, playlist ->
                                    PlaylistRow(playlist) {
                                        navController.navigate("online_playlist/${playlist.id}") { launchSingleTop = true }
                                    }
                                }
                            }
                        }
                    } else {
                        // 热歌/新歌/飙升/原创：纯列表 + 标题
                        LazyColumn(state = listStates.getValue(channel), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 116.dp, bottom = 200.dp)) {
                            // 顶部信息栏随列表滚动（不固定）
                            item {
                                if (MusicThemeState.isVoyage()) {
                                    MusicVoyageMasthead(
                                        greeting = voyageGreeting,
                                        poem = voyagePoem,
                                        songCount = channelSongs[channel]?.size ?: 0,
                                        favoriteCount = favoriteCount,
                                        playlistCount = playlists.size,
                                        songLabel = "本榜",
                                    )
                                } else {
                                    Spacer(Modifier.height(6.dp))
                                }
                                ChannelCapsule(
                                    channels = channels,
                                    selected = channel,
                                    onSelect = { channel = it; loadChannel(it) },
                                    countMap = mapOf(
                                        "热歌" to hotSongs.size.coerceAtLeast(0),
                                        "新歌" to newSongs.size.coerceAtLeast(0),
                                        "歌单" to playlists.size.coerceAtLeast(0),
                                    ),
                                )
                                Spacer(Modifier.height(4.dp))
                                DiscoverSearchBar(
                                    query = query,
                                    searchType = searchType,
                                    onType = { searchType = it },
                                    platform = MusicSourceStore.searchPlatform(context),
                                    onPlatform = { p -> switchContentPlatform(p) },
                                    onOpenSearch = { navController.navigate(com.toolbox.allinone.ui.QfRoutes.MUSIC_SEARCH) { launchSingleTop = true } },
                                )
                            }
                            val title = channels.getOrElse(channel) { "推荐" }
                            val desc = when (channel) {
                                1 -> "实时热歌榜 · 全网热门单曲"
                                2 -> "最新上架 · 新歌速递"
                                4 -> "飙升榜 · 热门上升单曲"
                                else -> "原创音乐 · 最新发布"
                            }
                            item {
                                TopListCard(
                                    title = title,
                                    subtitle = desc,
                                    songCount = channelList.size.coerceAtLeast(0),
                                    onPlay = { if (channelList.isNotEmpty()) playAll(channelList, 0) },
                                )
                            }
                            if (channelList.isEmpty()) {
                                item {
                                    if (channelLoading) {
                                        DiscoverListSkeleton(5)
                                    } else {
                                        Text(
                                            "暂无数据，请检查网络或切换搜索源",
                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 24.dp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(channelList, key = { i, s -> "ch${channel}_${i}_${s.id}" }) { index, song ->
                                    if (channel == 1 || channel == 4) {
                                        RankedSongRow(index + 1, song, onClick = { playSong(song, channelList) }, onDownload = { downloadSong(song) }, onFavorite = {})
                                    } else {
                                        SongRow(song, sub = "${song.artist} · ${song.album} · ${formatDuration(song.durationMs)}", onClick = { playSong(song, channelList) }, onDownload = { downloadSong(song) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
    // ── 全局操作提示（播放失败等）浮动在底部，避开 MiniPlayer（96dp）+ 导航（约58dp）叠加区 ──
    actionMessage?.let { msg ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(bottom = 190.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
                shadowElevation = 6.dp,
            ) {
                Text(
                    msg,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
    }
}
/** 发现页骨架屏（Round14）：列表形脉冲占位，替代居中转圈，透明背景页面加载更体面 */
@Composable
internal fun DiscoverListSkeleton(rows: Int = 5) {
    val trans = rememberInfiniteTransition(label = "skeleton")
    val pulse by trans.animateFloat(
        initialValue = 0.28f, targetValue = 0.72f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 650), RepeatMode.Reverse),
        label = "pulse",
    )
    val blockColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = pulse)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        repeat(rows) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(blockColor))
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.fillMaxWidth(0.55f).height(13.dp).clip(RoundedCornerShape(4.dp)).background(blockColor))
                    Box(Modifier.fillMaxWidth(0.35f).height(11.dp).clip(RoundedCornerShape(4.dp)).background(blockColor))
                }
            }
        }
    }
}

/** 时长格式化 mm:ss */
private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return ""
    val totalSec = ms / 1000
    return "%d:%02d".format(Locale.getDefault(), totalSec / 60, totalSec % 60)
}

/** 发现页搜索栏：输入框 + 搜索平台 + 类型 + 热搜 */
@Composable
private fun DiscoverSearchBar(
    query: String,
    searchType: MusicSearchType,
    onType: (MusicSearchType) -> Unit,
    platform: MusicSourceStore.SearchPlatform,
    onPlatform: (MusicSourceStore.SearchPlatform) -> Unit,
    onOpenSearch: () -> Unit,
) {
    val voyage = MusicThemeState.isVoyage()
    val dark = LocalThemeDark.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        // 【搜索框交互修复】readOnly TextField 会消费点击事件，外层 clickable 经常不触发。
        // 改 Surface(onClick) 包伪输入框：点击整个区域（含图标/占位符）都直接进独立搜索页。
        Surface(
            onClick = { onOpenSearch() },
            shape = RoundedCornerShape(if (voyage) 14.dp else 16.dp),
            // Voyage：米纸卡片式搜索框；其它主题透明，直接透出氛围光
            color = if (voyage) MusicVoyage.card(dark).copy(alpha = 0.72f) else Color.Transparent,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (voyage) MusicVoyage.line(dark) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.Search, null,
                    modifier = Modifier.padding(end = 8.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "搜索歌曲、专辑、歌手、歌单",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // 音源选择：独立一行（默认只显示音源，不叠加搜索类型，避免两层标签视觉黏连）
        var platformMenu by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Surface(
                    onClick = { platformMenu = true },
                    shape = RoundedCornerShape(16.dp),
                    // 背景透明（不叠图块），文字/图标仍清晰
                    color = Color.Transparent,
                ) {
                    Row(
                        // 触控区扩大到 44dp 高，方便点击
                        Modifier
                            .height(44.dp)
                            .padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${platform.title}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                }
                DropdownMenu(expanded = platformMenu, onDismissRequest = { platformMenu = false }) {
                    MusicSourceStore.SearchPlatform.entries.forEach { p ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(p.title)
                                    Text(
                                        p.hint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = { platformMenu = false; onPlatform(p) },
                            leadingIcon = if (platform == p) {
                                { Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                        )
                    }
                }
            }
        }
        // 搜索类型（单曲/专辑/歌手/歌单）：仅在输入搜索词或已搜索时显示，避免与频道层重复
        if (query.isNotBlank() || searchType != MusicSearchType.SONG) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MusicSearchType.values().forEach { type ->
                    FilterChip(
                        selected = searchType == type,
                        onClick = { onType(type) },
                        label = { Text(type.title) },
                        modifier = Modifier.height(32.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberGreeting(): Pair<String, String> {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 6 -> "夜深了"
        hour < 9 -> "早上好"
        hour < 12 -> "上午好"
        hour < 14 -> "中午好"
        hour < 18 -> "下午好"
        else -> "晚上好"
    }
    val poem = when {
        hour < 6 -> "音乐伴你入眠，月色正好"
        hour < 9 -> "新的一天，让音乐唤醒你"
        hour < 12 -> "晨光与旋律，都是好心情"
        hour < 14 -> "午后小憩，听一首喜欢的歌"
        hour < 18 -> "午后时光，旋律轻扬"
        else -> "夜色温柔，让音乐陪你说晚安"
    }
    return greeting to poem
}

/** 顶部频道胶囊：横向滚动选择 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelCapsule(
    channels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    countMap: Map<String, Int> = emptyMap(),
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        channels.forEachIndexed { index, name ->
            val isSelected = index == selected
            // 标签：圆角统一 16dp；选中态：主色底 + 底部指示横线（主色调）
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .clickable { onSelect(index) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // 选中频道显示数据计数（借鉴 MobiMusic：顶部信息显示）
                    if (isSelected) {
                        val count = countMap[name] ?: 0
                        if (count > 0) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "$count",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.15f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
/** 播放量格式化（对齐 MobMusic：1.2万 / 356万 / 1.2亿） */
private fun formatPlayCount(count: Long): String = when {
    count >= 100_000_000L -> String.format(Locale.getDefault(), "%.1f亿", count / 100_000_000.0)
    count >= 10_000L -> String.format(Locale.getDefault(), "%.1f万", count / 10_000.0)
    else -> count.toString()
}

/** 官方榜单横排卡（对齐 MobMusic：封面 + 榜名 + 播放量 + 更新频率，点击进榜单详情）。 */
@Composable
private fun ToplistSection(
    toplists: List<NcmToplistInfo>,
    navController: NavController,
) {
    // Round17.1 紧凑化：封面 118→72dp，标题行收紧，整块高度 190→~125dp（释放列表可视区）
    Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("排行榜", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { navController.navigate(QfRoutes.MUSIC_RANKINGS) { launchSingleTop = true } }) {
                Text("全部榜单")
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, modifier = Modifier.size(16.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            toplists.forEach { t ->
                Column(
                    Modifier
                        .width(72.dp)
                        .clickable { navController.navigate("online_playlist/${t.id}") { launchSingleTop = true } }
                ) {
                    // 封面（带播放量角标，缩小适配紧凑布局）
                    Box(Modifier.width(72.dp).height(72.dp).clip(RoundedCornerShape(10.dp))) {
                        SongCoverImage(coverUrl = t.coverUrl.takeIf { it.startsWith("http") }, size = 72.dp, modifier = Modifier.width(72.dp).height(72.dp))
                        Row(
                            Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha = 0.4f)).padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Headphones, null, tint = Color.White, modifier = Modifier.size(9.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(formatPlayCount(t.playCount), color = Color.White, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(t.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                    Text(
                        t.updateFrequency.ifBlank { "${t.trackCount}首" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** TOP500 榜单大卡片 */
@Composable
private fun TopListCard(
    title: String,
    subtitle: String,
    songCount: Int,
    onPlay: () -> Unit,
) {
    val shape = RoundedCornerShape(if (MusicThemeState.isVoyage()) 18.dp else 22.dp)
    val isDark = LocalThemeDark.current
    val isIos = MusicThemeState.isIos()
    val isVoyage = MusicThemeState.isVoyage()
    // 固定卡片大小（不铺满整行）：外层 Box 撑满宽度并居中，卡片宽 300dp × 高 96dp
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Surface(
        onClick = onPlay,
        shape = shape,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 520.dp)
            .height(96.dp)
            .padding(vertical = 6.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    when {
                        // Voyage：陶土红纸卡，不再透出背景
                        isVoyage -> MusicVoyage.heroBrush(isDark)
                        // iOS：完全透明（透出氛围光）——用户明确要求卡片背景全部变透明，不叠任何图块
                        isIos -> Brush.linearGradient(
                            listOf(
                                Color.Transparent,
                                Color.Transparent,
                            )
                        )
                        // 原生：半透明主色渐变（保持原样，区别在无光斑背景）
                        else -> Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.20f),
                            )
                        )
                    }
                )
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Headphones, null,
                        tint = if (isVoyage) MusicVoyage.Cream else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = if (isVoyage) MusicVoyage.DisplayFamily else FontFamily.Default,
                        color = if (isVoyage) MusicVoyage.Cream else Color.Unspecified,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isVoyage) MusicVoyage.Cream.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "共 $songCount 首 · 点击播放",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isVoyage) MusicVoyage.Cream.copy(alpha = 0.82f) else MaterialTheme.colorScheme.primary,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.align(Alignment.CenterEnd).size(28.dp),
            )
        }
    }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String, onAction: () -> Unit) {
    // 标题+副标题 Column 与右侧操作按钮垂直居中对齐（titleLarge 层级，副标题 labelSmall 弱化）
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val voyage = MusicThemeState.isVoyage()
            val dark = LocalThemeDark.current
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                fontFamily = if (voyage) MusicVoyage.DisplayFamily else FontFamily.Default,
                color = if (voyage) MusicVoyage.ink(dark) else Color.Unspecified,
                maxLines = 1,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (voyage) MusicVoyage.muted(dark) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        TextButton(
            onClick = onAction,
            modifier = Modifier.height(36.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) { Text("播放全部") }
    }
}

@Composable
private fun RankedSongRow(rank: Int, song: OnlineSong, onClick: () -> Unit, onDownload: () -> Unit = {}, onFavorite: () -> Unit = {}) {
    val context = LocalContext.current
    val voyage = MusicThemeState.isVoyage()
    val dark = LocalThemeDark.current
    val rowShape = RoundedCornerShape(16.dp)
    var favorite by remember(song.id) { mutableStateOf(MusicFavorites.isFavorite(context, song.id)) }
    // 【动画】列表项进场：淡入 + 轻微上移（graphicsLayer 只走渲染层，不触发重布局）
    var entered by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(song.id) {
        kotlinx.coroutines.delay(40)
        entered = true
    }
    val appearAlpha by animateFloatAsState(if (entered) 1f else 0f, animationSpec = tween(320), label = "rankedRowAlpha")
    val appearOffsetY by animateFloatAsState(if (entered) 0f else 14f, animationSpec = tween(320), label = "rankedRowOffset")
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = appearAlpha; translationY = appearOffsetY }
            .padding(horizontal = if (voyage) 10.dp else 0.dp, vertical = if (voyage) 3.dp else 0.dp)
            .clip(rowShape)
            .background(if (voyage) MusicVoyage.card(dark).copy(alpha = if (dark) 0.88f else 0.74f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = if (voyage) 10.dp else 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            rank.toString().padStart(2, '0'),
            modifier = Modifier.width(if (voyage) 26.dp else 20.dp),
            color = if (voyage) MusicVoyage.accent(dark) else if (rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            fontSize = if (voyage) 15.sp else 13.sp,
            fontFamily = if (voyage) MusicVoyage.DisplayFamily else FontFamily.Default,
        )
        SongCoverImage(coverUrl = song.coverUrl, size = if (voyage) 48.dp else 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 平台徽标（借鉴 MobiMusic：来源平台角标，与 SongRow 一致）
                if (song.platformTag.isNotBlank()) {
                    Text(
                        song.platformTag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 3.dp, vertical = 1.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    song.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                    fontFamily = if (voyage) MusicVoyage.DisplayFamily else FontFamily.Default,
                    color = if (voyage) MusicVoyage.ink(dark) else Color.Unspecified,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${song.artist} · ${song.album}", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (song.qualityTag.isNotBlank()) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        song.qualityTag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 3.dp, vertical = 1.dp)
                    )
                }
            }
        }
        // 收藏 + 更多合并为单个"更多"菜单（减少行内操作位，行更紧凑）
        var menuExpanded by remember(song.id) { mutableStateOf(false) }
        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.MoreVert, "更多", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(if (favorite) "取消收藏" else "收藏") },
                    leadingIcon = { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null) },
                    onClick = { menuExpanded = false; favorite = MusicFavorites.toggle(context, song); onFavorite() },
                )
                DropdownMenuItem(
                    text = { Text("下载") },
                    onClick = { menuExpanded = false; onDownload() },
                    leadingIcon = { Icon(Icons.Default.Download, null) },
                )
            }
        }
    }
}
@Composable
private fun SongRow(song: OnlineSong, sub: String? = null, onClick: () -> Unit, onDownload: () -> Unit = {}, onFavorite: () -> Unit = {}) {
    val context = LocalContext.current
    val voyage = MusicThemeState.isVoyage()
    val dark = LocalThemeDark.current
    val rowShape = RoundedCornerShape(16.dp)
    var favorite by remember(song.id) { mutableStateOf(MusicFavorites.isFavorite(context, song.id)) }
    // 【动画】列表项进场：淡入 + 轻微上移（graphicsLayer 只走渲染层，不触发重布局）
    var entered by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(song.id) {
        kotlinx.coroutines.delay(40)
        entered = true
    }
    val appearAlpha by animateFloatAsState(if (entered) 1f else 0f, animationSpec = tween(320), label = "songRowAlpha")
    val appearOffsetY by animateFloatAsState(if (entered) 0f else 14f, animationSpec = tween(320), label = "songRowOffset")
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = appearAlpha; translationY = appearOffsetY }
            .padding(horizontal = if (voyage) 10.dp else 0.dp, vertical = if (voyage) 3.dp else 0.dp)
            .clip(rowShape)
            .background(if (voyage) MusicVoyage.card(dark).copy(alpha = if (dark) 0.88f else 0.74f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = if (voyage) 10.dp else 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongCoverImage(coverUrl = song.coverUrl, size = if (voyage) 48.dp else 40.dp)
        Spacer(Modifier.width(if (voyage) 12.dp else 11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 平台徽标（借鉴 MobiMusic：来源平台角标）
                if (song.platformTag.isNotBlank()) {
                    Text(
                        song.platformTag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 3.dp, vertical = 1.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    song.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                    fontFamily = if (voyage) MusicVoyage.DisplayFamily else FontFamily.Default,
                    color = if (voyage) MusicVoyage.ink(dark) else Color.Unspecified,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    sub ?: listOf(song.artist, song.album).filter { it.isNotBlank() }.joinToString(" · "),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (voyage) MusicVoyage.muted(dark) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (song.durationMs > 0L) {
                    Spacer(Modifier.width(5.dp))
                    Text(formatDiscoverDuration(song.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (song.qualityTag.isNotBlank()) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        song.qualityTag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 3.dp, vertical = 1.dp)
                    )
                }
            }
        }
        // 收藏 + 更多合并为单个"更多"菜单（减少行内操作位，行更紧凑）
        var menuExpanded by remember(song.id) { mutableStateOf(false) }
        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.MoreVert, "更多", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(if (favorite) "取消收藏" else "收藏") },
                    leadingIcon = { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null) },
                    onClick = { menuExpanded = false; favorite = MusicFavorites.toggle(context, song); onFavorite() },
                )
                DropdownMenuItem(
                    text = { Text("下载") },
                    onClick = { menuExpanded = false; onDownload() },
                    leadingIcon = { Icon(Icons.Default.Download, null) },
                )
            }
        }
    }
}
@Composable
private fun PlaylistRow(playlist: OnlinePlaylist, onClick: () -> Unit) {
    // 增加封面与文字区呼吸空间，歌单名/曲目数/播放量分层显示，避免长歌单名挤压统计信息。
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(18.dp),
            color = musicCardColor(LocalThemeDark.current),
            modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 520.dp).height(84.dp).padding(vertical = 4.dp),
        ) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SongCoverImage(coverUrl = playlist.coverUrl, size = 64.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(playlist.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (playlist.trackCount > 0) "${playlist.trackCount} 首歌曲" else "歌曲数量未知", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (playlist.playCount > 0L) {
                            Spacer(Modifier.width(7.dp))
                            Text("播放 ${formatDiscoverCount(playlist.playCount)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (playlist.creatorName.isNotBlank()) {
                        Text(
                            "by ${playlist.creatorName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(Icons.Default.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun formatDiscoverDuration(durationMs: Long): String {
    val seconds = (durationMs / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}

private fun formatDiscoverCount(value: Long): String = when {
    value >= 100_000_000L -> "%.1f 亿".format(value / 100_000_000.0)
    value >= 10_000L -> "%.1f 万".format(value / 10_000.0)
    else -> value.toString()
}
