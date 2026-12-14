package com.toolbox.allinone.media.onlinecinema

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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.qfClickable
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
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip

private enum class CinemaTab(val label: String) {
    LIBRARY("公版片库"), LIVE("IPTV 直播"), FAVORITES("我的收藏")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineCinemaScreen(navController: NavController, embedded: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val iptvStore = remember(context) { IptvStore(context) }
    val favoriteStore = remember(context) { CinemaFavoriteStore(context) }
    val healthStore = remember(context) { IptvHealthStore(context) }

    var selectedTab by rememberSaveable { mutableStateOf(CinemaTab.LIBRARY.name) }
    val tab = runCatching { CinemaTab.valueOf(selectedTab) }.getOrDefault(CinemaTab.LIBRARY)
    var status by remember { mutableStateOf("") }
    var statusIsError by remember { mutableStateOf(false) }

    var category by rememberSaveable { mutableStateOf(CinemaCategory.FEATURE.name) }
    val selectedCategory = runCatching { CinemaCategory.valueOf(category) }.getOrDefault(CinemaCategory.FEATURE)
    var filmQuery by rememberSaveable { mutableStateOf("") }
    var films by remember { mutableStateOf<List<CinemaFilm>>(emptyList()) }
    var filmPage by remember { mutableIntStateOf(1) }
    var filmLoading by remember { mutableStateOf(false) }
    var filmError by remember { mutableStateOf<String?>(null) }
    var resolvingFilm by remember { mutableStateOf<CinemaFilm?>(null) }
    var favoriteFilms by remember { mutableStateOf(favoriteStore.all()) }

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
    ) {
        if (filmLoading) return
        val targetPage = if (reset) 1 else filmPage + 1
        filmLoading = true
        filmError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { OnlineCinemaRepository.searchFilms(query, cat, targetPage) }
            }
            filmLoading = false
            result.onSuccess { loaded ->
                films = if (reset) loaded else (films + loaded).distinctBy { it.id }
                filmPage = targetPage
                if (loaded.isEmpty() && reset) filmError = "没有找到符合公版/CC 标注的影片，换个关键词或分类试试。"
            }.onFailure {
                filmError = it.message ?: "片库加载失败"
            }
        }
    }

    LaunchedEffect(Unit) { loadFilms(true) }

    fun openPlayer(url: String, title: String, live: Boolean) {
        // Base64 URL-safe: keeps query markers and percent escapes out of the navigation route.
        val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        val urlToken = Base64.encodeToString(url.toByteArray(Charsets.UTF_8), flags)
        val titleToken = Base64.encodeToString(title.toByteArray(Charsets.UTF_8), flags)
        navController.navigate(
            "${QfRoutes.ONLINE_CINEMA_PLAY}?token=$urlToken&title=$titleToken&live=$live"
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
        openPlayer(payload, channel.name, live = true)
    }

    fun playFilm(film: CinemaFilm) {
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
                openPlayer(playback.url, playback.film.title, live = false)
            }.onFailure {
                statusIsError = true
                status = "无法播放《${film.title}》：${it.message.orEmpty()}"
            }
        }
    }

    fun importPlaylistText(text: String, nameHint: String, sourceUrl: String) {
        if (text.isBlank()) {
            statusIsError = true
            status = "播放列表内容为空"
            return
        }
        if (text.length > 8 * 1024 * 1024) {
            statusIsError = true
            status = "播放列表超过 8 MB，已拒绝导入"
            return
        }
        importBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val id = UUID.randomUUID().toString().take(8)
                    val parsed = OnlineCinemaRepository.parseM3u(text, id)
                    check(parsed.isNotEmpty()) { "没有解析到 http/https 频道，请检查 M3U 格式" }
                    val name = importName.trim().ifBlank {
                        OnlineCinemaRepository.parsePlaylistName(text, nameHint).ifBlank { "我的直播源" }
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
                status = "导入失败：${it.message.orEmpty()}"
            }
        }
    }

    fun importPlaylistUrl(url: String) {
        if (url.isBlank()) {
            statusIsError = true
            status = "请先填写 M3U / M3U8 播放列表地址"
            return
        }
        if (importBusy) return
        importBusy = true
        status = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = OnlineCinemaRepository.fetchPlaylist(url)
                    val fallback = runCatching { Uri.parse(url).host }.getOrNull()?.take(60) ?: "网络直播源"
                    val id = UUID.randomUUID().toString().take(8)
                    val parsed = OnlineCinemaRepository.parseM3u(text, id)
                    check(parsed.isNotEmpty()) { "没有解析到频道，请确认地址返回 M3U/M3U8 文本" }
                    IptvPlaylist(
                        id = id,
                        name = importName.trim().ifBlank { OnlineCinemaRepository.parsePlaylistName(text, fallback) },
                        sourceUrl = url.take(2048),
                        channels = parsed,
                    )
                }
            }
            importBusy = false
            result.onSuccess { playlist ->
                iptvStore.savePlaylist(playlist)
                refreshIptv()
                showUrlDialog = false
                importUrl = ""
                importName = ""
                statusIsError = false
                status = "已导入「${playlist.name}」：${playlist.channels.size} 个频道"
            }.onFailure {
                statusIsError = true
                status = "导入失败：${it.message.orEmpty()}"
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
                    val text = context.contentResolver.openInputStream(uri)?.use { input ->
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
                        String(output.toByteArray(), Charsets.UTF_8)
                    } ?: error("无法读取所选文件")
                    val id = UUID.randomUUID().toString().take(8)
                    val parsed = OnlineCinemaRepository.parseM3u(text, id)
                    check(parsed.isNotEmpty()) { "文件里没有解析到 http/https 频道" }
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

    Scaffold(
        topBar = {
            if (!embedded) {
                QfTopAppBar(
                    title = { Text("在线影视") },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.Default.ArrowBack, "返回")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            refreshIptv()
                            favoriteFilms = favoriteStore.all()
                            statusIsError = false
                            status = "已刷新本地片单与收藏"
                        }) {
                            Icon(Icons.Default.Refresh, "刷新")
                        }
                    },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Movie, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "仅公版 / CC 影片，播放前核验许可；IPTV 源需自行导入",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            item {
                TabRow(selectedTabIndex = tab.ordinal) {
                    CinemaTab.entries.forEach { item ->
                        Tab(selected = tab == item, onClick = { selectedTab = item.name }, text = { Text(item.label, maxLines = 1) })
                    }
                }
            }
            if (status.isNotBlank()) {
                item {
                    Text(
                        status,
                        color = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            when (tab) {
                CinemaTab.LIBRARY -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = filmQuery,
                                onValueChange = { filmQuery = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                placeholder = { Text("搜索公版片名") },
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { loadFilms(true) }),
                            )
                            Button(onClick = { loadFilms(true) }, enabled = !filmLoading) { Text("搜索") }
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CinemaCategory.entries.forEach { item ->
                                FilterChip(
                                    selected = selectedCategory == item,
                                    onClick = {
                                        category = item.name
                                        films = emptyList()
                                        filmPage = 1
                                        filmError = null
                                        loadFilms(true, query = filmQuery, cat = item)
                                    },
                                    label = { Text(item.label) },
                                )
                            }
                        }
                    }
                    if (filmLoading && films.isEmpty()) {
                        item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                    }
                    filmError?.let { error ->
                        item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ErrorOutline, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    error,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                TextButton(onClick = { loadFilms(true) }, enabled = !filmLoading) { Text("重试") }
                            }
                        }
                    }
                    if (!filmLoading && filmError == null && films.isEmpty()) {
                        item {
                            QfEmptyPanel(
                                title = "片库暂时没有结果",
                                message = "换个关键词，或切到其他分类；片库只收录公版 / CC 标注入门影片。",
                                icon = Icons.Default.Movie,
                                actionLabel = "重试",
                                onAction = { loadFilms(true) },
                            )
                        }
                    }
                    items(films.chunked(2), key = { row -> row.joinToString("|") { it.id } }) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { film ->
                                FilmCard(
                                    film = film,
                                    favorite = favoriteFilms.any { it.identifier == film.identifier },
                                    resolving = resolvingFilm?.identifier == film.identifier,
                                    onOpen = { playFilm(film) },
                                    onFavorite = {
                                        favoriteStore.toggle(film)
                                        favoriteFilms = favoriteStore.all()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    if (films.isNotEmpty()) {
                        item {
                            OutlinedButton(
                                onClick = { loadFilms(false) },
                                enabled = !filmLoading,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (filmLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Default.ExpandMore, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (filmLoading) "加载中" else "加载更多")
                            }
                        }
                    }
                }

                CinemaTab.LIVE -> {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LiveTv, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("直播源", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text("${playlists.size}/5 个片单", fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
                                }
                                Text("支持 M3U / M3U8 文本、URL 或本地文件；片单只保存在本机。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Button(onClick = { showUrlDialog = true }, enabled = !importBusy, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Link, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("URL 导入")
                                    }
                                    OutlinedButton(onClick = { showPasteDialog = true }, enabled = !importBusy, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.ContentPaste, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("粘贴 M3U")
                                    }
                                    OutlinedButton(onClick = { filePicker.launch(arrayOf("text/*", "application/octet-stream", "application/x-mpegurl")) }, enabled = !importBusy, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("文件")
                                    }
                                }
                                if (importBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Schedule, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("EPG 节目单", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text("XMLTV", fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
                                }
                                Text("导入你有权访问的 XMLTV 地址；频道优先按 tvg-id 匹配，没有 tvg-id 时按频道名称匹配。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedTextField(
                                    value = epgUrl,
                                    onValueChange = { epgUrl = it },
                                    label = { Text("XMLTV 地址") },
                                    placeholder = { Text("https://example.com/epg.xml") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    trailingIcon = {
                                        if (epgUrl.isNotBlank()) {
                                            IconButton(onClick = {
                                                epgUrl = ""
                                                iptvStore.saveEpgUrl("")
                                            }) { Icon(Icons.Default.Close, "清空 EPG 地址") }
                                        }
                                    },
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Button(onClick = { loadEpg() }, enabled = !epgLoading, modifier = Modifier.weight(1f)) {
                                        if (epgLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        else Icon(Icons.Default.Download, null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(if (epgLoading) "加载中" else "加载节目单")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            epgChannels = emptyList()
                                            epgError = null
                                        },
                                        enabled = !epgLoading && (epgChannels.isNotEmpty() || epgError != null),
                                    ) { Text("清除") }
                                }
                                epgError?.let {
                                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                                if (epgChannels.isNotEmpty()) {
                                    Text(
                                        "已加载 ${epgChannels.size} 个频道 · ${epgChannels.sumOf { it.programs.size }} 档节目",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.NetworkCheck, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("频道巡检", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Text("本机保存", fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
                                }
                                Text("对当前筛选结果最多巡检 60 个频道，4 路并发，只探测响应头/首段字节，不启动播放。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { scanHealth(filteredChannels) },
                                        enabled = !healthScanning && filteredChannels.isNotEmpty(),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        if (healthScanning) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        else Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(if (healthScanning) "巡检中 ${healthProgress}/${healthTotal}" else "巡检当前 ${filteredChannels.size} 个")
                                    }
                                    Text(
                                        "可用 ${healthByUrl.values.count { it.ok }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (healthScanning) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    items(playlists, key = { it.id }) { playlist ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PlaylistPlay, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(9.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(playlist.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${playlist.channels.size} 个频道" + if (playlist.sourceUrl.isNotBlank()) " · ${playlist.sourceUrl.take(42)}" else " · 本地/粘贴",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { playlistToDelete = playlist }) {
                                    Icon(Icons.Default.DeleteOutline, "删除片单", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = channelQuery,
                            onValueChange = { channelQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("搜索频道或分组") },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            trailingIcon = {
                                IconButton(onClick = { onlyFavoriteChannels = !onlyFavoriteChannels }) {
                                    Icon(if (onlyFavoriteChannels) Icons.Default.Star else Icons.Default.StarBorder, "只看收藏", tint = if (onlyFavoriteChannels) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                        )
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = onlyHealthy,
                                onClick = { onlyHealthy = !onlyHealthy },
                                label = { Text("只看巡检可用") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.NetworkCheck,
                                        null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                            Text(
                                "已记录 ${healthByUrl.size} 条巡检结果",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                    if (groups.size > 1) {
                        item {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                groups.forEach { group ->
                                    FilterChip(selected = channelGroup == group, onClick = { channelGroup = group }, label = { Text(group, maxLines = 1) })
                                }
                            }
                        }
                    }
                    if (channels.isEmpty()) {
                        item {
                            QfEmptyPanel(
                                title = "还没有直播源",
                                message = "从 URL、M3U 文本或本地文件导入你有权访问的片单。",
                                icon = Icons.Default.LiveTv,
                            )
                        }
                    }
                    items(filteredChannels, key = { it.id }) { channel ->
                        val (nowProgram, nextProgram) = nowNext(channel)
                        ChannelRow(
                            channel = channel,
                            favorite = channel.id in favoriteChannelIds,
                            probing = probingChannelId == channel.id,
                            health = healthByUrl[channel.url],
                            nowProgram = nowProgram,
                            nextProgram = nextProgram,
                            onProbe = { probe(channel) },
                            onFavorite = {
                                iptvStore.toggleFavorite(channel.id)
                                favoriteChannelIds = iptvStore.favorites()
                            },
                            onOpen = { openChannel(channel) },
                        )
                    }
                }

                CinemaTab.FAVORITES -> {
                    item { Text("收藏影片", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
                    if (favoriteFilms.isEmpty()) {
                        item { QfEmptyPanel("还没有收藏影片", "在公版片库点星标即可加入。", Icons.Default.StarBorder) }
                    } else {
                        items(favoriteFilms.chunked(2), key = { row -> row.joinToString("|") { it.id } }) { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { film ->
                                    FilmCard(
                                        film = film,
                                        favorite = true,
                                        resolving = resolvingFilm?.identifier == film.identifier,
                                        onOpen = { playFilm(film) },
                                        onFavorite = {
                                            favoriteStore.toggle(film)
                                            favoriteFilms = favoriteStore.all()
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    item { Text("收藏频道", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp)) }
                    if (favoriteChannels.isEmpty()) {
                        item { QfEmptyPanel("还没有收藏频道", "在 IPTV 频道行点星标即可加入。", Icons.Default.StarBorder) }
                    } else {
                        items(favoriteChannels, key = { it.id }) { channel ->
                            val (nowProgram, nextProgram) = nowNext(channel)
                            ChannelRow(
                                channel = channel,
                                favorite = true,
                                probing = probingChannelId == channel.id,
                                health = healthByUrl[channel.url],
                                nowProgram = nowProgram,
                                nextProgram = nextProgram,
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
                    if (showPasteDialog) {
                        AlertDialog(
                            onDismissRequest = { if (!importBusy) showPasteDialog = false },
                            title = { Text("粘贴 M3U / M3U8") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = importName,
                                        onValueChange = { importName = it },
                                        label = { Text("片单名称（可选）") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = pasteText,
                                        onValueChange = { pasteText = it },
                                        label = { Text("M3U 内容") },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 300.dp),
                                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { importPlaylistText(pasteText, "粘贴直播源", "") }, enabled = !importBusy) { Text("导入") }
                            },
                            dismissButton = { TextButton(onClick = { showPasteDialog = false }, enabled = !importBusy) { Text("取消") } },
                        )
                    }
                    if (showUrlDialog) {
                        AlertDialog(
                            onDismissRequest = { if (!importBusy) showUrlDialog = false },
                            title = { Text("从 URL 导入直播源") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = importName,
                                        onValueChange = { importName = it },
                                        label = { Text("片单名称（可选）") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = importUrl,
                                        onValueChange = { importUrl = it },
                                        label = { Text("M3U / M3U8 地址") },
                                        placeholder = { Text("https://example.com/playlist.m3u") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text("仅支持 http/https，最大 8 MB；只导入你有权访问的直播源。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { importPlaylistUrl(importUrl) }, enabled = !importBusy) { Text("导入") }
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
}

@Composable
private fun FilmCard(
    film: CinemaFilm,
    favorite: Boolean,
    resolving: Boolean,
    onOpen: () -> Unit,
    onFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.clip(RoundedCornerShape(14.dp)).qfClickable(onOpen)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = film.poster,
                contentDescription = film.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            if (resolving) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }
            Surface(
                onClick = onFavorite,
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        "收藏",
                        tint = if (favorite) Color(0xFFFFC857) else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Text(film.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Text(
            listOf(film.year.takeIf { it.isNotBlank() }, "公版/CC").filterNotNull().joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun formatEpgClock(ms: Long): String =
    java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(java.util.Date(ms))

@Composable
private fun ChannelRow(    channel: IptvChannel,
    favorite: Boolean,
    probing: Boolean,
    health: IptvHealth?,
    nowProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    onProbe: () -> Unit,
    onFavorite: () -> Unit,
    onOpen: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = channel.logo,
                contentDescription = null,
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(channel.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    channel.group + if (channel.backupUrls.isNotEmpty()) " · ${channel.backupUrls.size + 1} 线路" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                health?.let {
                    Text(
                        if (it.ok) "巡检可用 · ${it.latencyMs} ms" else "巡检不可用",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (it.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        maxLines = 1,
                    )
                }
                nowProgram?.let {
                    Text(
                        "${formatEpgClock(it.startMs)}-${formatEpgClock(it.endMs)} ${it.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                nextProgram?.let {
                    Text(
                        "下一档 ${formatEpgClock(it.startMs)} ${it.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onProbe, enabled = !probing) {
                if (probing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Default.NetworkCheck,
                        "检测线路",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                    "收藏频道",
                    tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Default.PlayCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
        }
    }
}
