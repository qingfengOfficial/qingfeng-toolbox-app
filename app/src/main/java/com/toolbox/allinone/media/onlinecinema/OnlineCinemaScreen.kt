package com.toolbox.allinone.media.onlinecinema

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.toolbox.allinone.media.VideoEntry
import com.toolbox.allinone.media.VoyageVideoApiPresets
import com.toolbox.allinone.media.fetchAppleCmsDetail
import com.toolbox.allinone.media.mergeVideoSearchEntries
import com.toolbox.allinone.media.searchVideoSources
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.QfIconButton
import com.toolbox.allinone.ui.theme.qfClickable
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.Locale
import java.util.UUID
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfPopupDefaults


private data class CinemaLoadOutcome(
    val films: List<CinemaFilm>,
    val fromApi: Boolean,
    val notice: String = "",
    val archiveFailed: Boolean = false,
)

/** 聚合内置 CMS 接口；单个接口失败不影响其余接口，全部失败才抛出可读错误。 */
private suspend fun loadBuiltinCinemaFilms(query: String, page: Int): CinemaLoadOutcome {
    val sources = VoyageVideoApiPresets.sources()
    val search = searchVideoSources(sources, query.trim(), page)
    val successes = search.filter { it.ok }
    if (successes.isEmpty()) {
        val reasons = search.mapNotNull { it.error }.distinct().take(2).joinToString("；")
        error(if (reasons.isNotBlank()) "接口全部请求失败：$reasons" else "接口全部请求失败，请检查网络后重试")
    }
    val films = mergeVideoSearchEntries(successes.flatMap { it.entries }, query.trim()).map { it.toCinemaFilm() }
    return CinemaLoadOutcome(
        films = films,
        fromApi = true,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineCinemaScreen(
    navController: NavController,
    embedded: Boolean = false,
    // 嵌入视频中心时，外层已提供悬浮标题栏与底部胶囊导航；内容需要顶底内边距但自身必须铺满全屏，
    // 这样列表才能滚动到悬浮导航背后，不会在导航下方露出黑色底。
    embeddedContentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val context = LocalContext.current
    val readClipboardText: () -> String = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    }
    val scope = rememberCoroutineScope()
    val iptvStore = remember(context) { IptvStore(context) }
    val favoriteStore = remember(context) { CinemaFavoriteStore(context) }
    val watchStore = remember(context) { CinemaWatchStore(context) }
    val healthStore = remember(context) { IptvHealthStore(context) }

    var selectedChannelName by rememberSaveable { mutableStateOf(CinemaChannel.RECOMMEND.name) }
    val selectedChannel = runCatching { CinemaChannel.valueOf(selectedChannelName) }.getOrDefault(CinemaChannel.RECOMMEND)
    val isApiChannel = selectedChannel == CinemaChannel.API
    val tab = selectedChannel.tab
    var status by remember { mutableStateOf("") }
    var statusIsError by remember { mutableStateOf(false) }

    var category by rememberSaveable { mutableStateOf(CinemaCategory.FEATURE.name) }
    val selectedCategory = runCatching { CinemaCategory.valueOf(category) }.getOrDefault(CinemaCategory.FEATURE)
    var filmQuery by rememberSaveable { mutableStateOf("") }
    var films by remember { mutableStateOf<List<CinemaFilm>>(emptyList()) }
    var filmPage by remember { mutableIntStateOf(1) }
    var filmLoading by remember { mutableStateOf(false) }
    var filmRequestId by remember { mutableIntStateOf(0) }
    var filmError by remember { mutableStateOf<String?>(null) }
    var filmsAreApi by remember { mutableStateOf(false) }
    var archiveFallback by remember { mutableStateOf(false) }
    var archiveCount by remember { mutableStateOf(0) }
    var apiSourceKey by rememberSaveable { mutableStateOf("") }
    val apiPresets = remember { VoyageVideoApiPresets.presets() }
    val apiSourceOptions = remember(apiPresets) { apiPresets.map { CinemaApiSourceOption(it.key, it.name) } }
    var resolvingFilm by remember { mutableStateOf<CinemaFilm?>(null) }
    var favoriteFilms by remember { mutableStateOf(favoriteStore.all()) }
    var watchByFilm by remember { mutableStateOf(watchStore.byFilm()) }
    var watchRecords by remember { mutableStateOf(watchStore.all()) }
    var filmSnapshots by remember { mutableStateOf(watchStore.snapshots()) }
    var liveHistory by remember { mutableStateOf(watchStore.liveHistory()) }
    var detailFilm by remember { mutableStateOf<CinemaFilm?>(null) }
    var detailEnriching by remember { mutableStateOf(false) }
    var detailEnrichNote by remember { mutableStateOf("") }
    var showLiveTools by rememberSaveable { mutableStateOf(false) }
    var favoritePane by rememberSaveable { mutableStateOf("films") }
    var showWatchManager by remember { mutableStateOf(false) }
    var showClearWatchConfirm by remember { mutableStateOf(false) }
    var showClearLiveConfirm by remember { mutableStateOf(false) }

    fun refreshWatchState() {
        val records = watchStore.all()
        watchRecords = records
        watchByFilm = records.associateBy { it.filmIdentifier }
        filmSnapshots = watchStore.snapshots()
        liveHistory = watchStore.liveHistory()
    }

    // 跨频道「继续观看」：优先用当前已加载影片对象，其次用播放时保存的影片快照。
    val continueWatching = remember(films, watchByFilm, filmSnapshots) {
        continueWatchingAll(watchByFilm, filmSnapshots, films)
    }
    val continueWatchingFavorites = remember(favoriteFilms, watchByFilm) { continueWatchingFilms(favoriteFilms, watchByFilm) }

    // 从播放器返回片库/收藏时刷新追剧进度；播放器每 15 秒与退出时已写入本机存储。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshWatchState()
                favoriteFilms = favoriteStore.all()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var playlists by remember { mutableStateOf(iptvStore.playlists()) }
    var channels by remember { mutableStateOf(iptvStore.allChannels()) }
    var favoriteChannelIds by remember { mutableStateOf(iptvStore.favorites()) }
    var channelQuery by rememberSaveable { mutableStateOf("") }
    var channelGroup by rememberSaveable { mutableStateOf("全部") }
    var onlyFavoriteChannels by rememberSaveable { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var importUrl by remember { mutableStateOf("") }
    var importName by remember { mutableStateOf("") }
    var importBusy by remember { mutableStateOf(false) }
    var playlistToDelete by remember { mutableStateOf<IptvPlaylist?>(null) }
    var probingChannelId by remember { mutableStateOf<String?>(null) }
    var healthByUrl by remember { mutableStateOf(healthStore.all()) }
    var healthScanning by remember { mutableStateOf(false) }
    var healthProgress by remember { mutableIntStateOf(0) }
    var healthTotal by remember { mutableIntStateOf(0) }
    var onlyHealthy by rememberSaveable { mutableStateOf(false) }
    var epgUrl by remember { mutableStateOf(iptvStore.epgUrl()) }
    var epgChannels by remember { mutableStateOf<List<EpgChannel>>(emptyList()) }
    var epgLoading by remember { mutableStateOf(false) }
    var epgError by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            nowMs = System.currentTimeMillis()
        }
    }

    val epgIndex = remember(epgChannels) {
        buildMap<String, List<EpgProgram>> {
            epgChannels.forEach { channel ->
                listOf(channel.id, channel.name).forEach { key ->
                    val normalized = IptvEpg.normalizeKey(key)
                    if (normalized.isNotBlank()) put(normalized, channel.programs)
                }
            }
        }
    }

    fun channelPrograms(channel: IptvChannel): List<EpgProgram> {
        for (key in listOf(channel.tvgId, channel.name)) {
            val normalized = IptvEpg.normalizeKey(key)
            if (normalized.isBlank()) continue
            epgIndex[normalized]?.let { return it }
        }
        return emptyList()
    }

    fun nowNext(channel: IptvChannel): Pair<EpgProgram?, EpgProgram?> {
        val programs = channelPrograms(channel)
        val current = programs.firstOrNull { nowMs >= it.startMs && nowMs < it.endMs }
        val next = programs.firstOrNull { it.startMs > nowMs }
        return current to next
    }

    fun loadEpg() {
        val url = epgUrl.trim()
        if (!OnlineCinemaRepository.isHttpUrl(url)) {
            epgError = "请填写 http:// 或 https:// 的 XMLTV 地址"
            return
        }
        if (epgLoading) return
        epgLoading = true
        epgError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { IptvEpg.parse(OnlineCinemaRepository.fetchEpg(url)) }
            }
            epgLoading = false
            result.onSuccess { parsed ->
                if (parsed.isEmpty()) {
                    epgError = "没有解析到 XMLTV 频道或节目"
                    return@onSuccess
                }
                iptvStore.saveEpgUrl(url)
                epgUrl = url
                epgChannels = parsed
                statusIsError = false
                status = "已加载 EPG：${parsed.size} 个频道 · ${parsed.sumOf { it.programs.size }} 档节目"
            }.onFailure {
                epgError = "EPG 加载失败：${it.message.orEmpty().take(120)}"
            }
        }
    }

    fun scanHealth(targets: List<IptvChannel>) {
        if (healthScanning) return
        val jobs = targets.take(60)
        if (jobs.isEmpty()) {
            statusIsError = true
            status = "当前没有可巡检的频道"
            return
        }
        healthScanning = true
        healthProgress = 0
        healthTotal = jobs.size
        scope.launch {
            val results = mutableMapOf<String, IptvProbe>()
            try {
                jobs.chunked(4).forEach { chunk ->
                    val pairs = chunk.map { channel ->
                        async {
                            channel to withContext(Dispatchers.IO) {
                                OnlineCinemaRepository.probeChannel(channel.url)
                            }
                        }
                    }.awaitAll()
                    pairs.forEach { (channel, probe) -> results[channel.url] = probe }
                    healthStore.saveAll(results)
                    healthByUrl = healthStore.all()
                    healthProgress += chunk.size
                }
                val available = results.values.count { it.ok }
                statusIsError = available == 0
                status = "巡检完成：${jobs.size} 个频道 · 可用 $available 个"
            } finally {
                healthScanning = false
            }
        }
    }

    fun probe(channel: IptvChannel) {
        if (probingChannelId != null) return
        probingChannelId = channel.id
        status = ""
        statusIsError = false
        scope.launch {
            val probe = withContext(Dispatchers.IO) {
                OnlineCinemaRepository.probeChannel(channel.url)
            }
            probingChannelId = null
            healthStore.save(channel.url, probe)
            healthByUrl = healthStore.all()
            statusIsError = !probe.ok
            status = buildString {
                append(channel.name)
                append(if (probe.ok) "：线路可用" else "：线路不可用")
                append(" · ")
                append(probe.latencyMs)
                append(" ms")
                if (probe.detail.isNotBlank()) {
                    append(" · ")
                    append(probe.detail.take(100))
                }
            }
        }
    }

    fun refreshIptv() {
        playlists = iptvStore.playlists()
        channels = iptvStore.allChannels()
        favoriteChannelIds = iptvStore.favorites()
    }

    fun loadFilms(
        reset: Boolean,
        query: String = filmQuery,
        cat: CinemaCategory = selectedCategory,
        channel: CinemaChannel = selectedChannel,
    ) {
        if (filmLoading && !reset) return
        val targetPage = if (reset) 1 else filmPage + 1
        val requestId = ++filmRequestId
        filmLoading = true
        filmError = null
        val useBuiltinFirst = channel == CinemaChannel.RECOMMEND || archiveFallback
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (useBuiltinFirst) {
                        loadBuiltinCinemaFilms(query, targetPage)
                    } else {
                        try {
                            val loaded = OnlineCinemaRepository.searchFilms(query, cat, targetPage)
                            if (loaded.isEmpty() && query.isBlank() && targetPage == 1) {
                                loadBuiltinCinemaFilms(query, targetPage).copy(
                                    notice = "公版片库暂无结果，已切换内置视频接口",
                                )
                            } else {
                                CinemaLoadOutcome(films = loaded, fromApi = false)
                            }
                        } catch (error: kotlinx.coroutines.CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            loadBuiltinCinemaFilms(query, targetPage).copy(
                                notice = "公版片库连接失败，已切换内置视频接口",
                                archiveFailed = true,
                            )
                        }
                    }
                }
            }
            if (requestId != filmRequestId) return@launch
            filmLoading = false
            result.onSuccess { outcome ->
                filmsAreApi = outcome.fromApi
                if (outcome.archiveFailed) archiveFallback = true
                films = if (reset) outcome.films else (films + outcome.films).distinctBy { it.id }
                if (!outcome.fromApi) archiveCount = films.size
                filmPage = targetPage
                if (outcome.notice.isNotBlank()) {
                    status = outcome.notice
                    statusIsError = false
                }
                if (outcome.films.isEmpty() && reset) {
                    filmError = when {
                        outcome.fromApi && query.isBlank() -> "内置视频接口没有返回影片，试试搜索片名或切换接口。"
                        outcome.fromApi -> "接口没有找到「${query.trim()}」相关影片，换个关键词或切换接口。"
                        else -> "没有找到符合公版/CC 标注的影片，换个关键词或分类试试。"
                    }
                }
            }.onFailure {
                filmError = it.message ?: "片库加载失败"
            }
        }
    }

    // 参考 视频 CMSSource.detail：打开详情时按 ac=videolist&ids= 懒补全线路/简介/主演/导演/评分等。
    LaunchedEffect(detailFilm?.identifier, detailFilm?.cmsSourceId, detailFilm?.cmsVodId) {
        val film = detailFilm ?: run {
            detailEnriching = false
            detailEnrichNote = ""
            return@LaunchedEffect
        }
        if (!film.isCmsSource || film.cmsSourceId.isBlank() || film.cmsVodId.isBlank()) {
            detailEnriching = false
            detailEnrichNote = ""
            return@LaunchedEffect
        }
        val source = VoyageVideoApiPresets.sources().firstOrNull { it.id == film.cmsSourceId }
        if (source == null) {
            detailEnriching = false
            detailEnrichNote = ""
            return@LaunchedEffect
        }
        detailEnriching = true
        detailEnrichNote = ""
        val entry = withContext(Dispatchers.IO) { runCatching { fetchAppleCmsDetail(source, film.cmsVodId) }.getOrNull() }
        detailEnriching = false
        if (entry != null) {
            val mapped = entry.toCinemaFilm().copy(
                id = film.id,
                identifier = film.identifier,
                provider = film.provider.ifBlank { entry.sourceLabel },
                playUrls = film.playUrls,
            )
            val merged = mapped.copy(cmsLines = mapped.cmsLines.ifEmpty { film.cmsLines })
            if (detailFilm?.identifier == film.identifier) detailFilm = merged
            films = films.map { if (it.identifier == film.identifier) merged else it }
            runCatching { watchStore.rememberFilm(merged) }
            detailEnrichNote = if (merged.cmsLineCount > film.cmsLineCount) {
                "已补全 ${merged.cmsLineCount} 条线路 · ${merged.cmsEpisodeCount} 集"
            } else {
                "详情已更新"
            }
        } else {
            detailEnrichNote = "详情接口未返回更多信息，已保留搜索结果"
        }
    }

    fun loadApiFilms(reset: Boolean) {
        if (filmLoading && !reset) return
        val targetPage = if (reset) 1 else filmPage + 1
        val requestId = ++filmRequestId
        filmLoading = true
        filmError = null
        filmsAreApi = true
        val selectedSources = VoyageVideoApiPresets.sources().let { all ->
            if (apiSourceKey.isBlank()) all else all.filter { it.id == "voyage:$apiSourceKey" }
        }
        val keyword = filmQuery.trim()
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    check(selectedSources.isNotEmpty()) { "未找到对应的 内置视频接口" }
                    val search = searchVideoSources(selectedSources, keyword, targetPage)
                    val successes = search.filter { it.ok }
                    if (successes.isEmpty()) {
                        val reasons = search.mapNotNull { it.error }.distinct().take(2).joinToString("；")
                        error(if (reasons.isNotBlank()) "接口全部请求失败：$reasons" else "接口全部请求失败，请检查网络后重试")
                    }
                    mergeVideoSearchEntries(successes.flatMap { it.entries }, keyword).map { it.toCinemaFilm() }
                }
            }
            if (requestId != filmRequestId) return@launch
            filmLoading = false
            result.onSuccess { loaded ->
                films = if (reset) loaded else (films + loaded).distinctBy { it.id }
                filmPage = targetPage
                if (loaded.isEmpty() && reset) {
                    filmError = if (keyword.isBlank()) {
                        "内置视频接口没有返回影片，试试切换接口或稍后重试。"
                    } else {
                        "接口没有找到「$keyword」相关影片，换个关键词或切换接口。"
                    }
                }
            }.onFailure {
                filmError = it.message ?: "接口片库加载失败"
            }
        }
    }

    fun toggleFavoriteFilm(film: CinemaFilm) {
        favoriteStore.toggle(film)
        favoriteFilms = favoriteStore.all()
    }

    fun selectChannel(channel: CinemaChannel) {
        selectedChannelName = channel.name
        status = ""
        statusIsError = false
        if (channel == CinemaChannel.API) {
            films = emptyList()
            filmPage = 1
            filmError = null
            loadApiFilms(true)
            return
        }
        val target = channel.category ?: return
        val current = runCatching { CinemaCategory.valueOf(category) }.getOrDefault(CinemaCategory.FEATURE)
        val changed = target != current
        category = target.name
        if (changed || filmsAreApi) {
            films = emptyList()
            filmPage = 1
            filmError = null
            loadFilms(true, query = filmQuery, cat = target, channel = channel)
        } else if (films.isEmpty() && !filmLoading && filmError == null) {
            loadFilms(true, query = filmQuery, cat = target, channel = channel)
        }
    }

    LaunchedEffect(Unit) {
        if (selectedChannel == CinemaChannel.API) loadApiFilms(true) else loadFilms(true)
    }

    fun openPlayer(
        url: String,
        title: String,
        live: Boolean,
        seriesKey: String = "",
        watchFilm: String = "",
        watchKind: String = "",
        initialResumeMs: Long = 0L,
    ) {
        // Base64 URL-safe: keeps query markers and percent escapes out of the navigation route.
        val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        val urlToken = Base64.encodeToString(url.toByteArray(Charsets.UTF_8), flags)
        val titleToken = Base64.encodeToString(title.toByteArray(Charsets.UTF_8), flags)
        val seriesPart = if (seriesKey.isNotBlank()) "&series=$seriesKey" else ""
        val filmPart = if (watchFilm.isNotBlank()) {
            val filmToken = Base64.encodeToString(watchFilm.toByteArray(Charsets.UTF_8), flags)
            "&film=$filmToken&kind=${Uri.encode(watchKind.take(16))}"
        } else {
            ""
        }
        val resumePart = if (initialResumeMs > 0L) "&resume=$initialResumeMs" else ""
        navController.navigate(
            "${QfRoutes.ONLINE_CINEMA_PLAY}?token=$urlToken&title=$titleToken&live=$live$seriesPart$filmPart$resumePart"
        ) { launchSingleTop = true }
    }

    fun openChannel(channel: IptvChannel) {
        val urls = (listOf(channel.url) + channel.backupUrls)
            .filter(OnlineCinemaRepository::isHttpUrl)
            .distinct()
            .take(OnlineCinemaRepository.MAX_CHANNEL_LINES)
        if (urls.isEmpty()) {
            statusIsError = true
            status = "该频道没有可播放的 http/https 直链"
            return
        }
        val payload = if (urls.size == 1) urls.first() else JSONArray(urls).toString()
        runCatching { watchStore.recordLive(channel) }
        liveHistory = watchStore.liveHistory()
        openPlayer(payload, channel.name, live = true)
    }

    fun resumeTargetFor(film: CinemaFilm, requestedEpisode: CinemaCmsEpisode?): Pair<CinemaCmsEpisode?, Long> {
        val watch = watchForFilm(film, watchByFilm)
        if (requestedEpisode != null) {
            val resumeMs = watch?.takeIf { it.episodeUrl == requestedEpisode.url && !it.isCompleted }?.positionMs ?: 0L
            return requestedEpisode to resumeMs
        }
        if (!film.isCmsSource) {
            val resumeMs = watch
                ?.takeIf { it.sourceKind == film.sourceKind && !it.isCompleted && it.positionMs > 0L }
                ?.positionMs
                ?: 0L
            return null to resumeMs
        }
        if (watch == null) return null to 0L
        val target = resolveWatchTarget(film, watch) ?: return null to 0L
        val episode = film.cmsDisplayLines.getOrNull(target.lineIndex)?.episodes?.getOrNull(target.episodeIndex)
            ?: return null to 0L
        val resumeMs = if (episode.url == watch.episodeUrl && !watch.isCompleted) watch.positionMs else 0L
        return episode to resumeMs
    }

    fun launchCmsSession(film: CinemaFilm, session: CinemaPlaybackSession) {
        val directUrls = session.sourceFor()?.urls.orEmpty()
        if (directUrls.isEmpty()) {
            statusIsError = true
            status = "接口没有返回可播放地址，请换一个接口或影片重试"
            return
        }
        val payload = if (directUrls.size == 1) directUrls.first() else JSONArray(directUrls).toString()
        val seriesKey = CinemaPlaybackSessionStore.put(session)
        // 保存一份影片快照，默认公版推荐频道与重启后也能显示「继续观看」并恢复完整线路树。
        // 必须在 navigate 前同步写入：离开页面会取消 rememberCoroutineScope。
        runCatching { watchStore.rememberFilm(film) }
        val playerTitle = cinemaPlayerTitleFor(
            filmTitle = film.title,
            episode = session.activeEpisode,
            position = session.episodeIndex,
            episodeCount = session.activeLine?.episodes?.size ?: 0,
        )
        openPlayer(payload, playerTitle, live = false, seriesKey = seriesKey)
    }

    fun playFilm(film: CinemaFilm, episode: CinemaCmsEpisode? = null, initialPositionMs: Long = 0L) {
        if (film.isCmsSource) {
            val displayLines = film.cmsDisplayLines
            val activeLine = episode?.let { selected ->
                displayLines.firstOrNull { line -> line.episodes.any { it.url == selected.url } }
            } ?: displayLines.firstOrNull()
            val episodePosition = episode?.let { selected ->
                activeLine?.episodes?.indexOfFirst { it.url == selected.url }?.takeIf { it >= 0 }
            } ?: 0
            val activeLineIndex = activeLine?.let { displayLines.indexOf(it).coerceAtLeast(0) } ?: 0
            // Full episode catalogue travels through an in-memory session, not the nav route.
            val session = buildCinemaPlaybackSession(
                filmId = film.id,
                filmTitle = film.title,
                lines = displayLines,
                activeLineIndex = activeLineIndex,
                episodeIndex = episodePosition,
                filmIdentifier = film.identifier,
                resumePositionMs = initialPositionMs,
            )
            if (session == null) {
                statusIsError = true
                status = "接口没有返回可播放地址，请换一个接口或影片重试"
                return
            }
            val activeUrl = session.activeEpisode?.url.orEmpty()
            if (activeUrl.isNotBlank() && !isDirectCinemaStreamUrl(activeUrl)) {
                // 参考 视频解析阶段：非直链先走播放页解析/嗅探/校验，拿到直链后再进播放器。
                if (resolvingFilm != null) return
                resolvingFilm = film
                statusIsError = false
                status = "正在解析播放页并校验播放地址…"
                scope.launch {
                    val result = runCatching { resolveCinemaStream(activeUrl) }
                    resolvingFilm = null
                    result.onSuccess { stream ->
                        val updatedLines = session.lines.mapIndexed { lineIdx, line ->
                            if (lineIdx != session.activeLineIndex) line else line.copy(
                                episodes = line.episodes.mapIndexed { epIdx, ep ->
                                    if (epIdx == session.episodeIndex) ep.copy(url = stream.url) else ep
                                }
                            )
                        }
                        val resolvedSession = buildCinemaPlaybackSession(
                            filmId = film.id,
                            filmTitle = film.title,
                            lines = updatedLines,
                            activeLineIndex = session.activeLineIndex,
                            episodeIndex = session.episodeIndex,
                            filmIdentifier = film.identifier,
                            resumePositionMs = initialPositionMs,
                        ) ?: session
                        status = "已通过${stream.via.label}取得 ${stream.kind} 播放地址"
                        launchCmsSession(film, resolvedSession)
                    }.onFailure { error ->
                        statusIsError = true
                        status = "取链失败：${error.message.orEmpty().ifBlank { "播放页没有可解析的直链" }}"
                    }
                }
                return
            }
            launchCmsSession(film, session)
            return
        }
        if (resolvingFilm != null) return
        resolvingFilm = film
        status = ""
        statusIsError = false
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { OnlineCinemaRepository.resolveFilm(film) }
            }
            resolvingFilm = null
            result.onSuccess { playback ->
                withContext(Dispatchers.IO) { runCatching { watchStore.rememberFilm(playback.film) } }
                openPlayer(
                    url = playback.url,
                    title = playback.film.title,
                    live = false,
                    watchFilm = playback.film.identifier,
                    watchKind = playback.film.sourceKind,
                    initialResumeMs = initialPositionMs,
                )
            }.onFailure {
                statusIsError = true
                status = "无法播放《${film.title}》：${it.message.orEmpty()}"
            }
        }
    }

    fun playFilmWithWatch(film: CinemaFilm) {
        val (episode, positionMs) = resumeTargetFor(film, null)
        playFilm(film, episode, positionMs)
    }

    fun importPlaylistText(text: String, nameHint: String, sourceUrl: String) {
        val cleaned = text.trim().removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            statusIsError = true
            status = "播放列表内容为空"
            return
        }
        if (cleaned.length > 8 * 1024 * 1024) {
            statusIsError = true
            status = "播放列表超过 8 MB，已拒绝导入"
            return
        }
        if (OnlineCinemaRepository.isHlsMediaText(cleaned)) {
            statusIsError = true
            status = "这是 HLS 视频流内容，不是频道列表；请用「链接导入」填写该视频地址"
            return
        }
        if (importBusy) return
        importBusy = true
        statusIsError = false
        status = "正在解析播放列表…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val id = UUID.randomUUID().toString().take(8)
                    val parsed = OnlineCinemaRepository.parseM3u(cleaned, id)
                    check(parsed.isNotEmpty()) { "没有解析到 http/https 频道或链接，请检查 M3U / 链接列表格式" }
                    val name = importName.trim().ifBlank {
                        OnlineCinemaRepository.parsePlaylistName(cleaned, nameHint).ifBlank { "我的直播源" }
                    }
                    IptvPlaylist(id = id, name = name, sourceUrl = sourceUrl, channels = parsed)
                }
            }
            importBusy = false
            result.onSuccess { playlist ->
                iptvStore.savePlaylist(playlist)
                refreshIptv()
                showPasteDialog = false
                showUrlDialog = false
                pasteText = ""
                importUrl = ""
                importName = ""
                statusIsError = false
                status = "已导入「${playlist.name}」：${playlist.channels.size} 个频道"
            }.onFailure {
                statusIsError = true
                status = "导入失败：${it.message.orEmpty().ifBlank { "格式不正确" }}"
            }
        }
    }

    fun importPlaylistUrl(url: String) {
        val cleanedUrl = url.trim()
        if (cleanedUrl.isBlank()) {
            statusIsError = true
            status = "请先填写 M3U / M3U8 播放列表地址，或单个视频流链接"
            return
        }
        if (!OnlineCinemaRepository.isHttpUrl(cleanedUrl)) {
            statusIsError = true
            status = "链接必须是有效的 http:// 或 https:// 地址"
            return
        }
        if (importBusy) return
        importBusy = true
        statusIsError = false
        status = "正在读取视频链接…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val id = UUID.randomUUID().toString().take(8)
                    val hostFallback = runCatching { Uri.parse(cleanedUrl).host }.getOrNull()?.take(60) ?: "网络直播源"
                    val preferredName = importName.trim()
                    fun singleChannelPlaylist(): IptvPlaylist {
                        val channelName = OnlineCinemaRepository.defaultChannelName(cleanedUrl, preferredName.ifBlank { hostFallback })
                        val channel = IptvChannel(
                            id = OnlineCinemaRepository.channelId(cleanedUrl),
                            name = channelName,
                            url = cleanedUrl.take(2048),
                            group = "直播链接",
                        )
                        return IptvPlaylist(
                            id = id,
                            name = preferredName.ifBlank { channelName },
                            sourceUrl = "",
                            channels = listOf(channel),
                        )
                    }
                    if (OnlineCinemaRepository.isDirectStreamUrl(cleanedUrl)) {
                        singleChannelPlaylist()
                    } else {
                        val text = OnlineCinemaRepository.fetchPlaylist(cleanedUrl)
                        if (OnlineCinemaRepository.isHlsMediaText(text)) {
                            singleChannelPlaylist()
                        } else {
                            val parsed = OnlineCinemaRepository.parseM3u(text, id)
                            check(parsed.isNotEmpty()) { "没有解析到频道：地址既不是 M3U 频道列表也不是 HLS 视频流，请检查链接" }
                            IptvPlaylist(
                                id = id,
                                name = preferredName.ifBlank { OnlineCinemaRepository.parsePlaylistName(text, hostFallback) },
                                sourceUrl = cleanedUrl.take(2048),
                                channels = parsed,
                            )
                        }
                    }
                }
            }
            importBusy = false
            result.onSuccess { playlist ->
                iptvStore.savePlaylist(playlist)
                refreshIptv()
                val isSingleLink = playlist.channels.size == 1 && playlist.channels.firstOrNull()?.url == cleanedUrl
                showUrlDialog = false
                showPasteDialog = false
                importUrl = ""
                importName = ""
                pasteText = ""
                statusIsError = false
                status = if (isSingleLink) {
                    "已导入直播链接「${playlist.name}」，可在直播频道列表直接播放"
                } else {
                    "已导入「${playlist.name}」：${playlist.channels.size} 个频道"
                }
            }.onFailure {
                statusIsError = true
                status = "导入失败：${it.message.orEmpty().ifBlank { "无法读取该链接" }}"
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (importBusy) return@rememberLauncherForActivityResult
        importBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(16 * 1024)
                        val output = java.io.ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            require(total <= 8 * 1024 * 1024) { "文件超过 8 MB" }
                            output.write(buffer, 0, read)
                        }
                        output.toByteArray()
                    } ?: error("无法读取所选文件")
                    val text = OnlineCinemaRepository.decodePlaylistBytes(bytes)
                    check(!OnlineCinemaRepository.isHlsMediaText(text)) { "这是 HLS 视频流文件，不是频道列表；请直接导入该视频链接" }
                    val id = UUID.randomUUID().toString().take(8)
                    val parsed = OnlineCinemaRepository.parseM3u(text, id)
                    check(parsed.isNotEmpty()) { "文件里没有解析到 http/https 频道或链接" }
                    IptvPlaylist(
                        id = id,
                        name = importName.trim().ifBlank {
                            OnlineCinemaRepository.parsePlaylistName(text, uri.lastPathSegment?.substringAfterLast('/') ?: "本地直播源")
                        },
                        sourceUrl = "",
                        channels = parsed,
                    )
                }
            }
            importBusy = false
            result.onSuccess { playlist ->
                iptvStore.savePlaylist(playlist)
                refreshIptv()
                statusIsError = false
                status = "已导入「${playlist.name}」：${playlist.channels.size} 个频道"
            }.onFailure {
                statusIsError = true
                status = "导入失败：${it.message.orEmpty()}"
            }
        }
    }

    val groups = remember(channels) {
        listOf("全部") + channels.map { it.group.ifBlank { "未分组" } }.distinct().sorted().take(24)
    }
    val filteredChannels = remember(
        channels,
        channelQuery,
        channelGroup,
        onlyFavoriteChannels,
        onlyHealthy,
        favoriteChannelIds,
        healthByUrl,
    ) {
        channels.filter { channel ->
            val matchesQuery = channelQuery.isBlank() ||
                channel.name.contains(channelQuery, ignoreCase = true) ||
                channel.group.contains(channelQuery, ignoreCase = true)
            val matchesGroup = channelGroup == "全部" || channel.group.ifBlank { "未分组" } == channelGroup
            val matchesFavorite = !onlyFavoriteChannels || channel.id in favoriteChannelIds
            val matchesHealth = !onlyHealthy || healthByUrl[channel.url]?.ok == true
            matchesQuery && matchesGroup && matchesFavorite && matchesHealth
        }
    }
    val favoriteChannels = remember(channels, favoriteChannelIds) { channels.filter { it.id in favoriteChannelIds } }

    MaterialTheme(colorScheme = cinemaColorScheme(LocalThemeDark.current)) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // 嵌入模式：不重复消费系统栏 inset，由外层视频中心统一提供悬浮栏与内容内边距。
        contentWindowInsets = if (embedded) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (!embedded) {
                QfTopAppBar(
                    title = { Text("清风影厅") },
                    navigationIcon = {
                        QfIconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                        }
                    },
                    actions = {
                        QfIconButton(onClick = {
                            refreshIptv()
                            favoriteFilms = favoriteStore.all()
                            if (isApiChannel) {
                                loadApiFilms(true)
                                status = "已刷新 内置视频接口与收藏"
                            } else {
                                loadFilms(true)
                                status = "已刷新本地片单与收藏"
                            }
                            statusIsError = false
                        }) {
                            Icon(Icons.Default.Refresh, "刷新")
                        }
                    },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = if (embedded) embeddedContentPadding else PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        ) {
            item {
                CinemaHallMasthead(
                    selected = selectedChannel,
                    counts = mapOf(
                        CinemaChannel.RECOMMEND to if (selectedChannel == CinemaChannel.RECOMMEND) films.size else archiveCount,
                        CinemaChannel.API to apiPresets.size,
                        CinemaChannel.LIVE to channels.size,
                        CinemaChannel.FAVORITES to (favoriteFilms.size + favoriteChannelIds.size),
                    ),
                    dateLabel = cinemaDateLabel(),
                    onSelect = { selectChannel(it) },
                )
            }
            if (status.isNotBlank()) {
                item { CinemaNoticeBar(text = status, isError = statusIsError) }
            }
            when (tab) {
                CinemaHallTab.LIBRARY -> {
                    item {
                        CinemaSearchField(
                            value = filmQuery,
                            onValueChange = { filmQuery = it },
                            placeholder = if (isApiChannel || selectedChannel == CinemaChannel.RECOMMEND || filmsAreApi) {
                                "搜索片名 / 演员 / 年份"
                            } else {
                                "搜索公版片名 / 导演 / 年份"
                            },
                            onSearch = { if (isApiChannel) loadApiFilms(true) else loadFilms(true) },
                            searching = filmLoading,
                        )
                    }
                    if (isApiChannel) {
                        item {
                            CinemaApiSourceRail(
                                sources = apiSourceOptions,
                                selectedKey = apiSourceKey,
                                onSelect = { key ->
                                    if (apiSourceKey != key) {
                                        apiSourceKey = key
                                        films = emptyList()
                                        filmPage = 1
                                        filmError = null
                                        loadApiFilms(true)
                                    }
                                },
                                loading = filmLoading,
                            )
                        }
                    }
                    filmError?.let { error ->
                        item {
                            CinemaErrorCard(
                                message = error,
                                onRetry = { if (isApiChannel) loadApiFilms(true) else loadFilms(true) },
                                retrying = filmLoading,
                            )
                        }
                    }
                    if (filmLoading && films.isEmpty()) {
                        item { CinemaHeroSkeleton() }
                        item { CinemaSkeletonGrid(count = 6) }
                    }
                    if (!filmLoading && filmError == null && films.isEmpty()) {
                        item {
                            QfEmptyPanel(
                                title = if (isApiChannel || filmsAreApi) "接口暂时没有返回影片" else "片库暂时没有结果",
                                message = if (isApiChannel || filmsAreApi) {
                                    "换个关键词，或切换其他内置视频接口；片源由第三方 CMS 接口返回。"
                                } else {
                                    "换个关键词，或切到其他频道；片库只收录公版 / CC 标注影片。"
                                },
                                icon = if (isApiChannel || filmsAreApi) Icons.Default.SettingsEthernet else Icons.Default.Movie,
                                actionLabel = "重试",
                                onAction = { if (isApiChannel) loadApiFilms(true) else loadFilms(true) },
                            )
                        }
                    }
                    if (continueWatching.isNotEmpty()) {
                        item {
                            CinemaSectionHeader(
                                title = "继续观看",
                                subtitle = "${continueWatching.size} 部 · 从上次集数与进度续播",
                                actionLabel = "管理",
                                onAction = { showWatchManager = true },
                            )
                        }
                        item {
                            CinemaFilmRail(
                                films = continueWatching,
                                favoriteIds = favoriteFilms.map { it.identifier }.toSet(),
                                resolvingId = resolvingFilm?.identifier,
                                onFilmClick = { detailFilm = it },
                                onPlay = { playFilmWithWatch(it) },
                                onFavorite = { toggleFavoriteFilm(it) },
                                watchByFilm = watchByFilm,
                            )
                        }
                    }
                    if (films.isNotEmpty()) {
                        item {
                            CinemaFeaturedCarousel(
                                films = films.take(5),
                                favoriteIds = favoriteFilms.map { it.identifier }.toSet(),
                                resolvingId = resolvingFilm?.identifier,
                                onPlay = { playFilmWithWatch(it) },
                                onFavorite = { toggleFavoriteFilm(it) },
                                onDetails = { detailFilm = it },
                            )
                        }
                        if (selectedChannel == CinemaChannel.RECOMMEND && !filmsAreApi) {
                            item {
                                CinemaSectionHeader(
                                    title = "热门推荐",
                                    subtitle = "按热度排序 · 公版 / CC 标注",
                                )
                            }
                            item {
                                CinemaFilmRail(
                                    films = films.take(8),
                                    favoriteIds = favoriteFilms.map { it.identifier }.toSet(),
                                    resolvingId = resolvingFilm?.identifier,
                                    onFilmClick = { detailFilm = it },
                                    onPlay = { playFilmWithWatch(it) },
                                    onFavorite = { toggleFavoriteFilm(it) },
                                    watchByFilm = watchByFilm,
                                )
                            }
                        }
                        val selectedApiName = if (isApiChannel) apiPresets.firstOrNull { it.key == apiSourceKey }?.name else null
                        item {
                            CinemaSectionHeader(
                                title = when {
                                    selectedChannel == CinemaChannel.RECOMMEND -> "为你推荐"
                                    filmsAreApi -> "接口片库"
                                    else -> "${selectedChannel.label}片库"
                                },
                                subtitle = when {
                                    filmsAreApi && selectedApiName != null -> "已载入 ${films.size} 部 · $selectedApiName"
                                    filmsAreApi && selectedChannel == CinemaChannel.RECOMMEND -> "已载入 ${films.size} 部 · 聚合 ${apiPresets.size} 个内置视频接口"
                                    filmsAreApi -> "已载入 ${films.size} 部 · 全部 ${apiPresets.size} 个内置视频接口"
                                    else -> "已载入 ${films.size} 部 · 均为公版 / CC 标注"
                                },
                                actionLabel = if (filmLoading) "刷新中" else "刷新",
                                onAction = { if (isApiChannel) loadApiFilms(true) else loadFilms(true) },
                            )
                        }
                        items(films.chunked(2), key = { row -> row.joinToString("|") { it.id } }) { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { film ->
                                    CinemaFilmCard(
                                        film = film,
                                        favorite = favoriteFilms.any { it.identifier == film.identifier },
                                        resolving = resolvingFilm?.identifier == film.identifier,
                                        onClick = { detailFilm = film },
                                        onPlay = { playFilmWithWatch(film) },
                                        onFavorite = { toggleFavoriteFilm(film) },
                                        watch = watchForFilm(film, watchByFilm),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        item {
                            CinemaLoadMoreButton(
                                loading = filmLoading,
                                onClick = { if (isApiChannel) loadApiFilms(false) else loadFilms(false) },
                            )
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(12.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                if (isApiChannel || filmsAreApi) {
                                    "片源由第三方 CMS 接口返回，本应用不托管视频；请确认你有权访问该来源"
                                } else {
                                    "仅收录公版 / CC 标注影片，播放前请以来源页许可为准"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                CinemaHallTab.LIVE -> {
                    item {
                        CinemaLiveConsole(
                            playlistCount = playlists.size,
                            channelCount = channels.size,
                            importBusy = importBusy,
                            expanded = showLiveTools,
                            onToggleExpanded = { showLiveTools = !showLiveTools },
                            onImportUrl = { showUrlDialog = true },
                            onPaste = { showPasteDialog = true },
                            onPickFile = { filePicker.launch(arrayOf("text/*", "application/octet-stream", "application/x-mpegurl")) },
                            epgUrl = epgUrl,
                            onEpgUrlChange = { epgUrl = it },
                            epgLoading = epgLoading,
                            epgError = epgError,
                            epgChannelCount = epgChannels.size,
                            epgProgramCount = epgChannels.sumOf { it.programs.size },
                            onLoadEpg = { loadEpg() },
                            onClearEpg = {
                                epgUrl = ""
                                iptvStore.saveEpgUrl("")
                                epgChannels = emptyList()
                                epgError = null
                            },
                            healthScanning = healthScanning,
                            healthProgress = healthProgress,
                            healthTotal = healthTotal,
                            scanTargetCount = filteredChannels.size,
                            healthyCount = healthByUrl.values.count { it.ok },
                            recordedHealthCount = healthByUrl.size,
                            onScan = { scanHealth(filteredChannels) },
                        )
                    }
                    if (playlists.isNotEmpty()) {
                        item { CinemaPlaylistStrip(playlists = playlists, onDelete = { playlistToDelete = it }) }
                    }
                    if (liveHistory.isNotEmpty()) {
                        item {
                            CinemaSectionHeader(
                                title = "最近观看",
                                subtitle = "${liveHistory.size} 个直播频道 · 点按继续观看",
                                actionLabel = "清空",
                                onAction = { showClearLiveConfirm = true },
                            )
                        }
                        item {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                liveHistory.forEach { history ->
                                    CinemaLiveHistoryCard(
                                        history = history,
                                        nowMs = nowMs,
                                        onOpen = {
                                            val channel = channels.firstOrNull { it.id == history.channelId || it.url == history.url }
                                                ?: IptvChannel(
                                                    id = history.channelId,
                                                    name = history.name,
                                                    url = history.url,
                                                    group = history.group.ifBlank { "未分组" },
                                                    logo = history.logo,
                                                    tvgId = history.tvgId,
                                                    backupUrls = history.backupUrls,
                                                )
                                            openChannel(channel)
                                        },
                                        onRemove = {
                                            watchStore.removeLive(history.channelId)
                                            liveHistory = watchStore.liveHistory()
                                            statusIsError = false
                                            status = "已移除「${history.name}」的直播记录"
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        CinemaSearchField(
                            value = channelQuery,
                            onValueChange = { channelQuery = it },
                            placeholder = "搜索频道或分组",
                            onSearch = null,
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CinemaFilterChip(
                                label = "只看收藏",
                                selected = onlyFavoriteChannels,
                                icon = Icons.Default.Star,
                                onClick = { onlyFavoriteChannels = !onlyFavoriteChannels },
                            )
                            CinemaFilterChip(
                                label = "只看可用",
                                selected = onlyHealthy,
                                icon = Icons.Default.NetworkCheck,
                                onClick = { onlyHealthy = !onlyHealthy },
                            )
                            if (groups.size > 1) {
                                Box(Modifier.width(1.dp).height(18.dp).background(MaterialTheme.colorScheme.outlineVariant))
                                groups.forEach { group ->
                                    CinemaFilterChip(
                                        label = group,
                                        selected = channelGroup == group,
                                        onClick = { channelGroup = group },
                                    )
                                }
                            }
                        }
                    }
                    if (channels.isEmpty()) {
                        item {
                            QfEmptyPanel(
                                title = "还没有直播源",
                                message = "从链接导入、粘贴 M3U / 链接清单，或选本地文件导入你有权访问的片单；片单只保存在本机。",
                                icon = Icons.Default.LiveTv,
                                actionLabel = "链接导入",
                                onAction = { showUrlDialog = true },
                            )
                        }
                    } else if (filteredChannels.isEmpty()) {
                        item {
                            QfEmptyPanel(
                                title = "没有匹配的频道",
                                message = "换个关键词，或清除当前收藏 / 可用 / 分组筛选。",
                                icon = Icons.Default.SearchOff,
                                actionLabel = "清除筛选",
                                onAction = {
                                    channelQuery = ""
                                    channelGroup = "全部"
                                    onlyFavoriteChannels = false
                                    onlyHealthy = false
                                },
                            )
                        }
                    }
                    itemsIndexed(filteredChannels, key = { _, channel -> channel.id }) { index, channel ->
                        val (nowProgram, nextProgram) = nowNext(channel)
                        CinemaChannelCard(
                            channel = channel,
                            index = index,
                            favorite = channel.id in favoriteChannelIds,
                            probing = probingChannelId == channel.id,
                            health = healthByUrl[channel.url],
                            nowProgram = nowProgram,
                            nextProgram = nextProgram,
                            nowMs = nowMs,
                            onProbe = { probe(channel) },
                            onFavorite = {
                                iptvStore.toggleFavorite(channel.id)
                                favoriteChannelIds = iptvStore.favorites()
                            },
                            onOpen = { openChannel(channel) },
                        )
                    }
                }
                CinemaHallTab.FAVORITES -> {
                    item {
                        CinemaCollectionTabs(
                            selected = favoritePane,
                            filmCount = favoriteFilms.size,
                            channelCount = favoriteChannels.size,
                            onSelect = { favoritePane = it },
                        )
                    }
                    if (favoritePane == "films") {
                        if (favoriteFilms.isEmpty()) {
                            item {
                                QfEmptyPanel(
                                    title = "还没有收藏影片",
                                    message = "在片库点海报上的书签，就能加入自己的放映单。",
                                    icon = Icons.Default.BookmarkBorder,
                                    actionLabel = "去片库挑一部",
                                    onAction = { selectChannel(CinemaChannel.RECOMMEND) },
                                )
                            }
                        } else {
                            if (continueWatchingFavorites.isNotEmpty()) {
                                item {
                                    CinemaSectionHeader(
                                        title = "继续观看",
                                        subtitle = "${continueWatchingFavorites.size} 部 · 从上次集数与进度续播",
                                        actionLabel = "管理",
                                        onAction = { showWatchManager = true },
                                    )
                                }
                                item {
                                    CinemaFilmRail(
                                        films = continueWatchingFavorites,
                                        favoriteIds = favoriteFilms.map { it.identifier }.toSet(),
                                        resolvingId = resolvingFilm?.identifier,
                                        onFilmClick = { detailFilm = it },
                                        onPlay = { playFilmWithWatch(it) },
                                        onFavorite = { toggleFavoriteFilm(it) },
                                        watchByFilm = watchByFilm,
                                    )
                                }
                            }
                            item { CinemaSectionHeader(title = "收藏影片", subtitle = "${favoriteFilms.size} 部 · 保存在本机") }
                            items(favoriteFilms.chunked(2), key = { row -> row.joinToString("|") { it.id } }) { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    row.forEach { film ->
                                        CinemaFilmCard(
                                            film = film,
                                            favorite = true,
                                            resolving = resolvingFilm?.identifier == film.identifier,
                                            onClick = { detailFilm = film },
                                            onPlay = { playFilmWithWatch(film) },
                                            onFavorite = { toggleFavoriteFilm(film) },
                                            watch = watchForFilm(film, watchByFilm),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    } else {
                        if (favoriteChannels.isEmpty()) {
                            item {
                                QfEmptyPanel(
                                    title = "还没有收藏频道",
                                    message = "在直播频道行点星标，就能把常看的频道留在这里。",
                                    icon = Icons.Default.StarBorder,
                                    actionLabel = "去直播挑频道",
                                    onAction = { selectChannel(CinemaChannel.LIVE) },
                                )
                            }
                        } else {
                            item { CinemaSectionHeader(title = "收藏频道", subtitle = "${favoriteChannels.size} 个 · 保存在本机") }
                            itemsIndexed(favoriteChannels, key = { _, channel -> channel.id }) { index, channel ->
                                val (nowProgram, nextProgram) = nowNext(channel)
                                CinemaChannelCard(
                                    channel = channel,
                                    index = index,
                                    favorite = true,
                                    probing = probingChannelId == channel.id,
                                    health = healthByUrl[channel.url],
                                    nowProgram = nowProgram,
                                    nextProgram = nextProgram,
                                    nowMs = nowMs,
                                    onProbe = { probe(channel) },
                                    onFavorite = {
                                        iptvStore.toggleFavorite(channel.id)
                                        favoriteChannelIds = iptvStore.favorites()
                                    },
                                    onOpen = { openChannel(channel) },
                                )
                            }
                        }
                    }
                }
            }
        }
                    if (showPasteDialog) {
                        AlertDialog(
                            onDismissRequest = { if (!importBusy) showPasteDialog = false },
                            title = { Text("粘贴 M3U / 链接列表") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MochiTextField(
                                        value = importName,
                                        onValueChange = { importName = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = "片单名称（可选）",
                                        singleLine = true,
                                    )
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(onClick = { pasteText = readClipboardText() }, enabled = !importBusy) { Text("粘贴剪贴板") }
                                        TextButton(onClick = { pasteText = "" }, enabled = !importBusy) { Text("清空") }
                                    }
                                    MochiTextField(
                                        value = pasteText,
                                        onValueChange = { pasteText = it },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 300.dp),
                                        placeholder = "M3U / M3U8 内容，或每行一个 http/https 直播链接\n也支持：频道名,http://... 或 频道名|http://...",
                                        singleLine = false,
                                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                                    )
                                    if (importBusy) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
                                        Text("正在解析并导入，请稍候…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { importPlaylistText(pasteText, "我的直播源", "") }, enabled = !importBusy) { Text(if (importBusy) "导入中…" else "导入") }
                            },
                            dismissButton = { TextButton(onClick = { showPasteDialog = false }, enabled = !importBusy) { Text("取消") } },
                        )
                    }
                    if (showUrlDialog) {
                        AlertDialog(
                            onDismissRequest = { if (!importBusy) showUrlDialog = false },
                            title = { Text("链接导入直播源") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MochiTextField(
                                        value = importName,
                                        onValueChange = { importName = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = "片单 / 频道名称（可选）",
                                        singleLine = true,
                                    )
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(onClick = { importUrl = readClipboardText() }, enabled = !importBusy) { Text("粘贴剪贴板") }
                                        TextButton(onClick = { importUrl = "" }, enabled = !importBusy) { Text("清空") }
                                    }
                                    MochiTextField(
                                        value = importUrl,
                                        onValueChange = { importUrl = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = "https://example.com/playlist.m3u\n或 https://example.com/live/stream.m3u8",
                                        singleLine = false,
                                        maxLines = 3,
                                    )
                                    Text("支持 M3U / M3U8 频道列表、每行一个链接的清单，或直接粘贴单个视频流（.m3u8 / .mp4 等直链）；仅 http/https，最大 8 MB。只导入你有权访问的直播源。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                    if (importBusy) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)))
                                        Text("正在读取并解析链接，请稍候…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { importPlaylistUrl(importUrl) }, enabled = !importBusy) { Text(if (importBusy) "导入中…" else "导入") }
                            },
                            dismissButton = { TextButton(onClick = { showUrlDialog = false }, enabled = !importBusy) { Text("取消") } },
                        )
                    }
                    playlistToDelete?.let { playlist ->
                        AlertDialog(
                            onDismissRequest = { playlistToDelete = null },
                            title = { Text("删除片单？") },
                            text = { Text("将删除「${playlist.name}」及其 ${playlist.channels.size} 个频道配置；不会影响外部播放列表文件。") },
                            confirmButton = {
                                TextButton(onClick = {
                                    iptvStore.removePlaylist(playlist.id)
                                    playlistToDelete = null
                                    refreshIptv()
                                    statusIsError = false
                                    status = "已删除片单「${playlist.name}」"
                                }) { Text("删除") }
                            },
                            dismissButton = { TextButton(onClick = { playlistToDelete = null }) { Text("取消") } },
                        )
                    }
        }
        if (showWatchManager) {
            ModalBottomSheet(
                onDismissRequest = { showWatchManager = false },
                shape = QfPopupDefaults.sheetShape,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                CinemaWatchManagerContent(
                    records = watchRecords.filter { it.sourceKind != "live" },
                    onOpen = { record ->
                        val film = filmSnapshots[record.filmIdentifier] ?: watchToFilmSnapshot(record)
                        if (film != null) {
                            showWatchManager = false
                            playFilmWithWatch(film)
                        } else {
                            statusIsError = true
                            status = "观看记录缺少可播放信息，请从片库重新打开《${record.title}》"
                        }
                    },
                    onRemove = { record ->
                        watchStore.remove(record.filmIdentifier)
                        refreshWatchState()
                        statusIsError = false
                        status = "已移除《${record.title}》的观看记录"
                    },
                    onClear = { showClearWatchConfirm = true },
                    onDismiss = { showWatchManager = false },
                )
            }
        }
        if (showClearWatchConfirm) {
            AlertDialog(
                onDismissRequest = { showClearWatchConfirm = false },
                title = { Text("清空全部观看记录？") },
                text = { Text("将移除全部剧集与公版影片的观看进度、已看标记和影片快照；收藏、直播源与直播观看记录不受影响。") },
                confirmButton = {
                    TextButton(onClick = {
                        watchStore.clearWatchHistory()
                        refreshWatchState()
                        showClearWatchConfirm = false
                        showWatchManager = false
                        statusIsError = false
                        status = "已清空全部观看记录"
                    }) { Text("清空") }
                },
                dismissButton = { TextButton(onClick = { showClearWatchConfirm = false }) { Text("取消") } },
            )
        }
        if (showClearLiveConfirm) {
            AlertDialog(
                onDismissRequest = { showClearLiveConfirm = false },
                title = { Text("清空直播观看记录？") },
                text = { Text("只清空直播频道的「最近观看」历史，不会删除已导入的直播源、频道收藏与剧集观看进度。") },
                confirmButton = {
                    TextButton(onClick = {
                        watchStore.clearLiveHistory()
                        liveHistory = emptyList()
                        showClearLiveConfirm = false
                        statusIsError = false
                        status = "已清空直播观看记录"
                    }) { Text("清空") }
                },
                dismissButton = { TextButton(onClick = { showClearLiveConfirm = false }) { Text("取消") } },
            )
        }
        detailFilm?.let { film ->
            val relatedFilms = remember(films, film.id) {
                val baseYear = film.year.toIntOrNull()
                films.filter { it.id != film.id }.sortedBy { other ->
                    val otherYear = other.year.toIntOrNull()
                    if (baseYear != null && otherYear != null) kotlin.math.abs(baseYear - otherYear) else Int.MAX_VALUE
                }.take(6)
            }
            ModalBottomSheet(
                onDismissRequest = { detailFilm = null },
                shape = QfPopupDefaults.sheetShape,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                key(film.id) {
                    CinemaFilmDetailContent(
                        film = film,
                        favorite = favoriteFilms.any { it.identifier == film.identifier },
                        resolving = resolvingFilm?.identifier == film.identifier,
                        onPlay = { episode ->
                            detailFilm = null
                            val (_, resumeMs) = resumeTargetFor(film, episode)
                            playFilm(film, episode, resumeMs)
                        },
                        onFavorite = {
                            toggleFavoriteFilm(film)
                        },
                        onDismiss = { detailFilm = null },
                        relatedFilms = relatedFilms,
                        relatedFavoriteIds = favoriteFilms.map { it.identifier }.toSet(),
                        resolvingRelatedId = resolvingFilm?.identifier,
                        onRelatedClick = { detailFilm = it },
                        onRelatedPlay = {
                            detailFilm = null
                            playFilmWithWatch(it)
                        },
                        onRelatedFavorite = { toggleFavoriteFilm(it) },
                        watch = watchForFilm(film, watchByFilm),
                        relatedWatchByFilm = watchByFilm,
                        detailLoading = detailEnriching,
                        detailNote = detailEnrichNote,
                    )
                }
            }
        }
    }
}

/** 把 暖纸 / CMS 聚合搜索条目映射成清风影厅影片；保留线路与剧集树，供选集和换线使用。 */
private fun VideoEntry.toCinemaFilm(): CinemaFilm {
    val identifier = "cms:${sourceId.ifBlank { "voyage" }}:${Integer.toHexString(id.hashCode())}"
    val mappedLines = cmsLines.take(CinemaFavoriteStore.MAX_CMS_LINES).mapIndexedNotNull { lineIndex, line ->
        val episodes = line.episodes.mapIndexedNotNull { episodeIndex, episode ->
            val url = episode.url.trim()
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return@mapIndexedNotNull null
            CinemaCmsEpisode(
                index = episode.index.coerceAtLeast(1),
                title = episode.title.trim().take(80).ifBlank { "第${episodeIndex + 1}集" },
                url = url.take(2048),
            )
        }.distinctBy { it.url }
        if (episodes.isEmpty()) {
            null
        } else {
            CinemaCmsLine(
                name = line.name.trim().take(24).ifBlank { "线路 ${lineIndex + 1}" },
                episodes = episodes,
            )
        }
    }
    val directUrls = buildList {
        mappedLines.forEach { line -> line.episodes.firstOrNull()?.url?.let { add(it) } }
        if (url.isNotBlank()) add(url)
    }.filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
        .distinct()
        .take(OnlineCinemaRepository.MAX_CHANNEL_LINES)
    val metaPrefix = listOf(year.trim(), area.trim(), remarks.trim()).filter { it.isNotBlank() }.joinToString(" · ")
    val synopsis = description.removePrefix(metaPrefix).trim().ifBlank { description }.trim().take(1400)
    return CinemaFilm(
        id = identifier,
        identifier = identifier,
        title = cmsSeriesTitle.ifBlank { title }.trim().take(180),
        description = synopsis,
        year = year.trim().filter { it.isDigit() }.take(4),
        area = area.trim().take(24),
        category = category.trim().take(30),
        director = director.trim().take(80),
        actor = actor.trim().take(120),
        score = score.trim().take(6),
        remarks = remarks.trim().take(40),
        updatedAt = updatedAt.trim().take(32),
        cmsSourceId = sourceId.trim().take(80),
        cmsVodId = cmsVodId.trim().take(64),
        poster = cover.take(2048),
        licenseUrl = "",
        provider = sourceLabel.ifBlank { "内置视频接口" },
        sourceKind = "cms",
        playUrls = directUrls,
        cmsLines = mappedLines,
    )
}
