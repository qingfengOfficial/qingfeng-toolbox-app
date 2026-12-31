package com.toolbox.allinone.media

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiChip


private fun dailyAudioPermissionName(): String =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

private fun hasDailyAudioPermission(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= 33 ->
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
    Build.VERSION.SDK_INT >= 23 ->
        context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    else -> true
}

/** 发现页与我的页统一的每日推荐入口；受「在首页显示」开关控制。 */
@Composable
fun MusicDailyHomeBanner(onOpen: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by remember { mutableStateOf(MusicDailyStore.load(context).enabled) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = MusicDailyStore.load(context).enabled
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (!enabled) return
    val dark = LocalThemeDark.current
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        color = musicUiCard(dark, if (dark) 0.90f else 0.78f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(musicUiAccent(dark).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.AutoAwesome, null, tint = musicUiAccent(dark), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    MusicDailyText.TITLE,
                    color = musicUiInk(dark),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                Text(
                    "${MusicDailyText.DEFAULT_SUBTITLE} · 本地口味画像",
                    color = musicUiMuted(dark),
                    fontSize = 11.sp,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                "打开每日推荐",
                tint = musicUiMuted(dark),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun DailyTag(text: String, tint: Color) {
    Surface(shape = RoundedCornerShape(50), color = tint.copy(alpha = 0.12f)) {
        Text(
            text,
            color = tint,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun DailySectionHeader(kicker: String, title: String, subtitle: String = "") {
    val dark = LocalThemeDark.current
    Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
        Text(
            kicker,
            color = musicUiAccent(dark),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            title,
            color = musicUiInk(dark),
            fontFamily = musicUiDisplayFamily(),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = musicUiMuted(dark), fontSize = 10.sp)
        }
    }
}

@Composable
private fun DailyMetricRow(label: String, value: String, dark: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(label, color = musicUiMuted(dark), fontSize = 11.sp, modifier = Modifier.width(76.dp))
        Text(
            value,
            color = musicUiInk(dark),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DailySourceRow(label: String, value: String, dark: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(label, color = musicUiMuted(dark), fontSize = 11.sp, modifier = Modifier.width(76.dp))
        Text(value, color = musicUiInk(dark), fontSize = 11.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DailyPickRow(
    pick: DailyPick,
    dark: Boolean,
    onPlay: () -> Unit,
    onDislikeTrack: () -> Unit,
    onDislikeArtist: () -> Unit,
    onDislikeStyle: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val accent = musicUiAccent(dark)
    val ink = musicUiInk(dark)
    val muted = musicUiMuted(dark)
    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(18.dp),
        color = musicUiCard(dark, if (dark) 0.90f else 0.80f),
        border = BorderStroke(1.dp, musicUiLine(dark)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (pick.explore) Icons.Default.AutoAwesome else Icons.Default.PlayArrow,
                    null,
                    tint = accent,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    pick.title,
                    color = ink,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    listOf(pick.artist, pick.album).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "未知歌手" },
                    color = muted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.12f)) {
                        Text(
                            pick.reason,
                            color = accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (!pick.style.isNullOrBlank()) {
                        Text(pick.style.orEmpty(), color = muted, fontSize = 9.5.sp)
                    }
                }
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.MoreVert, "更多", tint = muted, modifier = Modifier.size(18.dp))
                }
                MusicDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(MusicDailyText.DISLIKE_TRACK) },
                        onClick = {
                            menu = false
                            onDislikeTrack()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(MusicDailyText.DISLIKE_ARTIST) },
                        onClick = {
                            menu = false
                            onDislikeArtist()
                        },
                    )
                    val style = pick.style
                    if (!style.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text(formatDailyDislikeStyle(style.orEmpty())) },
                            onClick = {
                                menu = false
                                onDislikeStyle(style.orEmpty())
                            },
                        )
                    }
                }
            }
        }
    }
}

/** 音乐每日推荐：本地口味画像 + 今日歌曲 + 反馈与偏好设置。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicDailyScreen(
    navController: NavController,
    container: AppContainer,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playbackController = remember { MusicPlaybackController(context, container.media) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val dark = LocalThemeDark.current
    val accent = musicUiAccent(dark)
    val ink = musicUiInk(dark)
    val muted = musicUiMuted(dark)

    var prefs by remember { mutableStateOf(MusicDailyStore.load(context)) }
    var history by remember { mutableStateOf(PlayHistory.load(context)) }
    var favorites by remember { mutableStateOf(MusicFavorites.load(context)) }
    var library by remember { mutableStateOf<List<LibrarySong>>(emptyList()) }
    var libraryLoaded by remember { mutableStateOf(false) }
    var permissionGranted by remember { mutableStateOf(hasDailyAudioPermission(context)) }
    var message by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var tasteSettings by remember { mutableStateOf(MusicTasteStore.load(context)) }
    var tasteOnboarding by remember { mutableStateOf(!tasteSettings.onboardingDone) }
    var showTasteSheet by remember { mutableStateOf(!tasteSettings.onboardingDone) }
    var pendingDislike by remember { mutableStateOf<DislikeTarget?>(null) }
    var showFeedbackSheet by remember { mutableStateOf(false) }
    var feedbackRecords by remember { mutableStateOf(MusicFeedbackStore.load(context)) }
    var recognizing by remember { mutableStateOf(false) }
    var recognizedSummary by remember { mutableStateOf<String?>(null) }
    val dayKey = remember { dailyDayKey() }

    fun reloadLibrary() {
        scope.launch {
            val granted = hasDailyAudioPermission(context)
            permissionGranted = granted
            if (granted) {
                library = runCatching { scanAudioLibrary(context) }.getOrDefault(emptyList())
            }
            libraryLoaded = true
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted || hasDailyAudioPermission(context)
        if (permissionGranted) reloadLibrary()
    }

    LaunchedEffect(Unit) {
        reloadLibrary()
        val reconciled = MusicFeedbackController.reconcile(context, MusicDailyStore.load(context))
        prefs = reconciled.prefs
        feedbackRecords = reconciled.records
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                history = PlayHistory.load(context)
                favorites = MusicFavorites.load(context)
                val reconciled = MusicFeedbackController.reconcile(context, MusicDailyStore.load(context))
                prefs = reconciled.prefs
                feedbackRecords = reconciled.records
                tasteSettings = MusicTasteStore.load(context)
                if (hasDailyAudioPermission(context)) reloadLibrary()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(message) {
        if (message != null) {
            delay(2600)
            message = null
        }
    }

    val taste = remember(history, library, favorites, prefs) {
        buildDailyTaste(history, library, favorites, prefs)
    }
    val candidates = remember(library, favorites, history) {
        buildDailyCandidates(library, favorites, history)
    }
    val artistCandidates = remember(history, library, favorites) {
        MusicTasteRules.candidateArtists(history, library, favorites)
    }
    val picks = remember(candidates, history, prefs, dayKey) {
        generateDailyPicks(candidates, history, prefs, dayKey, avoidKeys = prefs.lastKeys)
    }

    fun updatePrefs(next: DailyPreferences) {
        val safe = next.sanitized()
        prefs = safe
        MusicDailyStore.save(context, safe)
    }

    fun applyTaste(next: MusicTasteSettings): Boolean {
        val saved = next.sanitized()
        if (!MusicTasteStore.save(context, saved)) return false
        tasteSettings = saved
        val merged = MusicTasteRules.mergeIntoDaily(prefs, saved)
        prefs = merged
        return MusicDailyStore.save(context, merged)
    }

    fun openTasteSettings() {
        tasteOnboarding = false
        showTasteSheet = true
    }

    fun refreshPicks() {
        val next = prefs.copy(
            refreshSalt = prefs.refreshSalt + 1,
            lastDay = dayKey,
            lastKeys = picks.map { it.key }.toSet(),
        ).sanitized()
        updatePrefs(next)
        message = if (picks.isEmpty()) MusicDailyText.EMPTY else MusicDailyText.REFRESH
    }

    fun toggleStyle(style: String) {
        val next = when {
            style in prefs.likedStyles -> prefs.copy(
                likedStyles = prefs.likedStyles - style,
                blockedStyles = prefs.blockedStyles + style,
            )
            style in prefs.blockedStyles -> prefs.copy(
                blockedStyles = prefs.blockedStyles - style,
            )
            else -> prefs.copy(
                likedStyles = prefs.likedStyles + style,
                blockedStyles = prefs.blockedStyles - style,
            )
        }
        updatePrefs(next)
    }

    fun dislikeStyle(style: String) {
        updatePrefs(
            prefs.copy(
                blockedStyles = prefs.blockedStyles + style,
                likedStyles = prefs.likedStyles - style,
            )
        )
        message = MusicDailyText.DISLIKED
    }

    fun applyDislike(target: DislikeTarget, reason: MusicDislikeReason) {
        val actualType = if (target.type == MusicFeedbackType.TRACK && reason == MusicDislikeReason.ARTIST) {
            MusicFeedbackType.ARTIST
        } else {
            target.type
        }
        val key = if (actualType == MusicFeedbackType.ARTIST) target.artist.trim() else target.key.trim()
        val label = if (actualType == MusicFeedbackType.ARTIST) target.artist.trim() else target.label.trim()
        if (key.isBlank() || label.isBlank()) return
        val record = MusicDislikeRules.newRecord(actualType, key, label, reason)
        if (MusicFeedbackController.add(context, record)) {
            prefs = MusicDailyStore.load(context)
            tasteSettings = MusicTasteStore.load(context)
            feedbackRecords = MusicFeedbackStore.load(context)
            message = MusicDislikeText.DONE
        }
    }

    fun undoFeedback(record: MusicFeedbackRecord): Boolean {
        val ok = MusicFeedbackController.undo(context, record)
        if (ok) {
            prefs = MusicDailyStore.load(context)
            tasteSettings = MusicTasteStore.load(context)
            feedbackRecords = MusicFeedbackStore.load(context)
        }
        return ok
    }

    fun removeBlockedArtist(name: String) {
        updatePrefs(prefs.copy(blockedArtists = prefs.blockedArtists - name))
    }

    fun clearLearning() {
        PlayHistory.clear(context)
        history = emptyList()
        MusicFeedbackStore.clear(context)
        feedbackRecords = emptyList()
        val fresh = MusicDailyStore.reset(context, keepEnabled = prefs.enabled)
        val merged = MusicTasteRules.mergeIntoDaily(fresh, tasteSettings)
        prefs = merged
        MusicDailyStore.save(context, merged)
        showClearConfirm = false
        message = MusicDailyText.CLEARED
    }

    fun runStyleRecognition() {
        if (recognizing) return
        recognizing = true
        recognizedSummary = null
        scope.launch {
            try {
                if (!hasDailyAudioPermission(context)) {
                    permissionGranted = false
                    recognizedSummary = "未授权读取本地音乐"
                    message = MusicDailyText.AUDIO_FAILED
                    return@launch
                }
                val songs = scanAudioLibrary(context)
                library = songs
                libraryLoaded = true
                permissionGranted = true
                val styleCounts = songs.mapNotNull { inferDailyStyle(it.title, it.artist, it.album) }
                    .groupingBy { it }
                    .eachCount()
                val recognized = styleCounts.values.sum()
                updatePrefs(
                    prefs.copy(
                        lastRecognizedAt = System.currentTimeMillis(),
                        lastRecognizedCount = recognized,
                    )
                )
                if (styleCounts.isEmpty()) {
                    recognizedSummary = MusicDailyText.AUDIO_NONE
                    message = MusicDailyText.AUDIO_NONE
                } else {
                    val top = styleCounts.entries
                        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                        .take(4)
                        .joinToString(" · ") { "${it.key} ${it.value}" }
                    recognizedSummary = "${MusicDailyText.AUDIO_DONE} · ${recognized}/${songs.size} 首：$top"
                    message = MusicDailyText.AUDIO_DONE
                }
            } catch (_: Throwable) {
                message = MusicDailyText.AUDIO_FAILED
            } finally {
                recognizing = false
            }
        }
    }

    fun playPick(pick: DailyPick) {
        val online = pick.onlineSong
        if (pick.uri.isBlank() && online != null) {
            scope.launch {
                message = "正在获取《${pick.title}》播放地址…"
                val result = runCatching {
                    playbackController.startSong(
                        song = online,
                        list = favorites,
                        preferredSource = MusicPlaybackPreferences.sourceName(context),
                    )
                }.getOrNull()
                if (result == null) {
                    message = "无法获取《${pick.title}》的播放地址，请检查网络后重试"
                } else {
                    message = null
                    navController.navigate(MediaPlayerRoute.create(Uri.parse(result.url))) { launchSingleTop = true }
                }
            }
            return
        }
        val locals = picks.filter { it.uri.isNotBlank() }
        if (locals.isEmpty()) return
        val index = locals.indexOfFirst { it.key == pick.key }.coerceAtLeast(0)
        val queue = locals.map {
            QueueSong(
                uri = it.uri,
                title = it.title,
                artist = it.artist,
                durationMs = it.durationMs,
                album = it.album,
            )
        }
        container.media.setQueue(queue, index)
        container.media.play()
        navController.navigate(MediaPlayerRoute.create(Uri.parse(pick.uri))) { launchSingleTop = true }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = MusicDailyText.TITLE,
                subtitle = "本地口味画像 · 不联网",
                actions = {
                    IconButton(onClick = { refreshPicks() }) {
                        Icon(Icons.Default.Refresh, MusicDailyText.REFRESH)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            message?.let { text ->
                item(key = "message_$text") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text,
                            color = ink,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            item(key = "hero") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = musicUiCard(dark, 0.90f),
                    border = BorderStroke(1.dp, musicUiLine(dark)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Text(
                            "DAILY PICKS · ${MusicDailyText.TITLE}",
                            color = accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            taste.headline,
                            color = ink,
                            fontFamily = musicUiDisplayFamily(),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(taste.subtitle, color = muted, fontSize = 11.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DailyTag("${picks.size} 首", accent)
                            DailyTag(
                                if (taste.activePeriod == "暂无") "${MusicDailyText.SCENES} 日常"
                                else "${MusicDailyText.SCENES} ${taste.activePeriod}",
                                accent,
                            )
                            DailyTag(formatDailyHoursValue(taste.estimatedHours), accent)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MusicVoyagePrimaryButton(
                                text = MusicDailyText.PLAY,
                                icon = Icons.Default.PlayArrow,
                                onClick = { picks.firstOrNull()?.let { playPick(it) } },
                            )
                            TextButton(onClick = { refreshPicks() }) {
                                Text(MusicDailyText.REFRESH)
                            }
                        }
                        if (!taste.hasListening) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${MusicDailyText.TASTE_EMPTY}：播放几首歌后，推荐会更贴近你的口味。",
                                color = muted,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }

            if (picks.isEmpty()) {
                item(key = "empty") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = musicUiCard(dark, if (dark) 0.90f else 0.80f),
                        border = BorderStroke(1.dp, musicUiLine(dark)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (!permissionGranted) {
                            MusicVoyageEmptyState(
                                icon = Icons.Default.AutoAwesome,
                                title = MusicDailyText.EMPTY,
                                subtitle = "授权读取本地音乐，或先播放、收藏几首歌曲，再回来看看。",
                                action = {
                                    MusicVoyagePrimaryButton(
                                        text = "授权读取本地音乐",
                                        onClick = { permissionLauncher.launch(dailyAudioPermissionName()) },
                                    )
                                },
                            )
                        } else {
                            MusicVoyageEmptyState(
                                icon = Icons.Default.AutoAwesome,
                                title = MusicDailyText.EMPTY,
                                subtitle = "当前可推荐的歌曲都被过滤了，可移除不推荐的歌手或调整风格偏好。",
                                action = {
                                    MusicVoyagePrimaryButton(
                                        text = MusicDailyText.REFRESH,
                                        onClick = { refreshPicks() },
                                    )
                                },
                            )
                        }
                    }
                }
            } else {
                items(picks, key = { it.key }) { pick ->
                    DailyPickRow(
                        pick = pick,
                        dark = dark,
                        onPlay = { playPick(pick) },
                        onDislikeTrack = {
                            pendingDislike = DislikeTarget(
                                type = MusicFeedbackType.TRACK,
                                key = pick.key,
                                label = pick.title,
                                artist = pick.artist,
                            )
                        },
                        onDislikeArtist = {
                            if (pick.artist.isNotBlank()) {
                                pendingDislike = DislikeTarget(
                                    type = MusicFeedbackType.ARTIST,
                                    key = pick.artist.trim(),
                                    label = pick.artist.trim(),
                                    artist = pick.artist.trim(),
                                )
                            }
                        },
                        onDislikeStyle = { style -> dislikeStyle(style) },
                    )
                }
            }

            item(key = "taste_header") {
                DailySectionHeader(
                    kicker = "TASTE · ${MusicDailyText.TASTE}",
                    title = "看懂你的听歌习惯",
                    subtitle = "只统计本机播放历史、收藏与偏好，不上传任何听歌数据。",
                )
            }
            item(key = "taste_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = musicUiCard(dark, if (dark) 0.90f else 0.80f),
                    border = BorderStroke(1.dp, musicUiLine(dark)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DailyMetricRow(
                            MusicDailyText.TASTE_ARTISTS,
                            taste.topArtists.take(3).joinToString(" / ").ifBlank { MusicDailyText.TASTE_EMPTY },
                            dark,
                        )
                        DailyMetricRow(
                            MusicTasteText.ARTISTS,
                            MusicTasteRules.selectedArtistsSummary(tasteSettings),
                            dark,
                        )
                        DailyMetricRow(
                            MusicTasteText.LANGUAGES,
                            MusicTasteRules.selectedLanguagesSummary(tasteSettings),
                            dark,
                        )
                        DailyMetricRow(
                            MusicDailyText.TASTE_STYLES,
                            taste.topStyles.take(4).joinToString(" / ").ifBlank { "—" },
                            dark,
                        )
                        DailyMetricRow(MusicDailyText.TASTE_LISTENS, "${taste.totalPlays} 次", dark)
                        DailyMetricRow(
                            MusicDailyText.TASTE_HOURS,
                            "${formatDailyHoursValue(taste.estimatedHours)}（按完整播放估算）",
                            dark,
                        )
                        DailyMetricRow(
                            MusicDailyText.TASTE_TIME,
                            if (taste.activePeriod == "暂无") "—" else taste.activePeriod,
                            dark,
                        )
                        DailyMetricRow(
                            MusicDailyText.LEARNING,
                            if (taste.learnedDays == 0) "0 天" else "${taste.learnedDays} 天",
                            dark,
                        )
                        DailyMetricRow(MusicDailyText.TASTE_FINISH, MusicDailyText.TASTE_FINISH_UNKNOWN, dark)
                        DailyMetricRow(
                            MusicDailyText.BLOCKED_ARTISTS,
                            if (prefs.blockedArtists.isEmpty()) MusicDailyText.BLOCKED_NONE
                            else prefs.blockedArtists.joinToString(" / "),
                            dark,
                        )
                        DailyMetricRow(
                            MusicFeedbackText.SUPPRESSED,
                            "${feedbackRecords.size} 项",
                            dark,
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(onClick = { openTasteSettings() }) {
                                Text(MusicTasteText.TITLE)
                            }
                            TextButton(onClick = { showFeedbackSheet = true }) {
                                Text(MusicFeedbackText.TITLE)
                            }
                        }
                        if (prefs.blockedArtists.isNotEmpty()) {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                prefs.blockedArtists.forEach { artist ->
                                    Surface(
                                        onClick = { removeBlockedArtist(artist) },
                                        shape = RoundedCornerShape(50),
                                        color = accent.copy(alpha = 0.10f),
                                    ) {
                                        Text(
                                            "移除 $artist",
                                            color = accent,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "style_header") {
                DailySectionHeader(
                    kicker = "STYLE · ${MusicDailyText.STYLES}",
                    title = "喜欢什么，直接告诉推荐",
                    subtitle = MusicDailyText.STYLES_DESC,
                )
            }
            item(key = "style_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = musicUiCard(dark, if (dark) 0.90f else 0.80f),
                    border = BorderStroke(1.dp, musicUiLine(dark)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(MusicDailyText.AUDIO_ESTIMATE_NOTE, color = muted, fontSize = 10.sp)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DAILY_STYLES.forEach { style ->
                                val liked = style in prefs.likedStyles
                                val blocked = style in prefs.blockedStyles
                                val label = when {
                                    liked -> "${MusicDailyText.STYLE_LIKED} · $style"
                                    blocked -> "${MusicDailyText.STYLE_BLOCKED} · $style"
                                    else -> style
                                }
                                val fg = when {
                                    liked -> accent
                                    blocked -> MaterialTheme.colorScheme.error
                                    else -> ink
                                }
                                val bg = when {
                                    liked -> accent.copy(alpha = 0.18f)
                                    blocked -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                                    else -> musicUiLine(dark).copy(alpha = 0.25f)
                                }
                                Surface(
                                    onClick = { toggleStyle(style) },
                                    shape = RoundedCornerShape(50),
                                    color = bg,
                                    border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
                                ) {
                                    Text(
                                        label,
                                        color = fg,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    MusicDailyText.AUDIO,
                                    color = ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    formatDailyLastRecognized(prefs.lastRecognizedAt) +
                                        if (prefs.lastRecognizedCount > 0) " · ${prefs.lastRecognizedCount} 首" else "",
                                    color = muted,
                                    fontSize = 10.sp,
                                )
                            }
                            TextButton(onClick = { runStyleRecognition() }, enabled = !recognizing) {
                                Text(
                                    if (recognizing) MusicDailyText.AUDIO_RUNNING else MusicDailyText.AUDIO_RUN
                                )
                            }
                        }
                        recognizedSummary?.let { summary ->
                            Text(summary, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                        if (!permissionGranted && libraryLoaded) {
                            Text(
                                "未授权读取本地音乐：授权后可扫描本地歌曲并估算风格。",
                                color = muted,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }

            item(key = "settings_header") {
                DailySectionHeader(
                    kicker = "SETTINGS · ${MusicDailyText.SETTINGS}",
                    title = "推荐设置",
                    subtitle = "本地生成、不联网；插件来源未启用。",
                )
            }
            item(key = "settings_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = musicUiCard(dark, if (dark) 0.90f else 0.80f),
                    border = BorderStroke(1.dp, musicUiLine(dark)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    MusicDailyText.ENABLED,
                                    color = ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(MusicDailyText.ENABLED_DESC, color = muted, fontSize = 10.sp)
                            }
                            Switch(
                                checked = prefs.enabled,
                                onCheckedChange = { enabled -> updatePrefs(prefs.copy(enabled = enabled)) },
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(MusicDailyText.COUNT, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DAILY_COUNTS.forEach { count ->
                                    MochiChip(
                                        label = "$count 首",
                                        selected = prefs.count == count,
                                        onClick = { updatePrefs(prefs.copy(count = count)) },
                                    )
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(MusicDailyText.EXPLORE, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DAILY_EXPLORE_OPTIONS.forEach { percent ->
                                    MochiChip(
                                        label = "$percent%",
                                        selected = prefs.explorePercent == percent,
                                        onClick = { updatePrefs(prefs.copy(explorePercent = percent)) },
                                    )
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(MusicDailyText.PLATFORMS, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            DailySourceRow(
                                "本地曲库",
                                when {
                                    !permissionGranted && libraryLoaded -> "未授权读取本地音乐"
                                    !libraryLoaded -> "正在扫描…"
                                    else -> "${library.size} 首"
                                },
                                dark,
                            )
                            DailySourceRow("收藏", "${favorites.size} 首", dark)
                            DailySourceRow("最近播放", "${history.size} 条", dark)
                            DailySourceRow(
                                "在线插件",
                                "${MusicDailyText.PLUGIN_OFF}（本期仅使用本地曲库、收藏与最近播放）",
                                dark,
                            )
                        }
                        TextButton(onClick = { openTasteSettings() }) {
                            Text(MusicTasteText.TITLE)
                        }
                        TextButton(onClick = { showClearConfirm = true }) {
                            Text(MusicDailyText.CLEAR, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(MusicDailyText.CLEAR) },
            text = {
                Text("${MusicDailyText.CLEAR_CONFIRM}\n会清空最近播放与每日推荐偏好，保留收藏和本地音乐文件。")
            },
            confirmButton = {
                TextButton(onClick = { clearLearning() }) {
                    Text(MusicDailyText.CLEAR_ACTION, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            },
        )
    }
    if (showTasteSheet) {
        MusicTasteSheet(
            taste = tasteSettings,
            candidates = artistCandidates,
            onboarding = tasteOnboarding,
            onSave = { applyTaste(it) },
            onSkip = {
                tasteSettings = MusicTasteStore.markOnboardingDone(context, tasteSettings)
                message = MusicOnboardingText.DONE
            },
            onOpenTasteData = {
                navController.navigateTyped(QfTypedRoute.MusicProfile) { launchSingleTop = true }
            },
            onDismiss = { showTasteSheet = false },
        )
    }
    pendingDislike?.let { target ->
        MusicDislikeDialog(
            target = target,
            onConfirm = { reason -> applyDislike(target, reason) },
            onDismiss = { pendingDislike = null },
        )
    }
    if (showFeedbackSheet) {
        MusicFeedbackSheet(
            records = feedbackRecords,
            onUndo = { record -> undoFeedback(record) },
            onDismiss = { showFeedbackSheet = false },
        )
    }
}