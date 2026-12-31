@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.media

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.delay
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import androidx.compose.foundation.clickable




private enum class RadioTab(val label: String) {
    DOMESTIC("国内"),
    INTERNATIONAL("国际"),
    FAVORITES("收藏"),
    RECENTS("最近"),
    CUSTOM("自定义"),
}

/**
 * R85：参考版 电台模块 + 页面内电台悬浮球。
 * 目录来自公开 Radio Browser API，收藏 / 最近 / 自定义电台仅保存在本机；
 * 直播流由页面内单一 ExoPlayer 直接播放，离开页面即释放，不申请系统悬浮窗。
 */
@Composable
fun RadioScreen(navController: NavController) {
    val context = LocalContext.current
    val store = remember(context) { RadioStationStore(context) }
    val player = remember(context) { ExoPlayer.Builder(context).build() }
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current.coerceIn(0.7f, 1.35f)

    var tabName by rememberSaveable { mutableStateOf(RadioTab.DOMESTIC.name) }
    val tab = runCatching { RadioTab.valueOf(tabName) }.getOrDefault(RadioTab.DOMESTIC)
    var query by rememberSaveable { mutableStateOf("") }
    var submittedQuery by rememberSaveable { mutableStateOf("") }
    var remoteStations by remember { mutableStateOf<List<RadioStation>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshToken by remember { mutableIntStateOf(0) }

    var favorites by remember { mutableStateOf(store.favorites()) }
    var recents by remember { mutableStateOf(store.recents()) }
    var customStations by remember { mutableStateOf(store.customStations()) }

    var currentStation by remember { mutableStateOf<RadioStation?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var sleepMinutes by rememberSaveable { mutableIntStateOf(0) }
    var sleepEndAt by remember { mutableLongStateOf(0L) }
    var sleepRemainingMin by remember { mutableIntStateOf(0) }
    var radioFloatingBall by rememberSaveable { mutableStateOf(false) }
    var radioFloatingExpanded by rememberSaveable { mutableStateOf(false) }

    var showAddDialog by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }
    var customTags by remember { mutableStateOf("") }
    var customFormError by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<RadioStation?>(null) }

    fun switchTab(next: RadioTab) {
        if (tabName == next.name) return
        tabName = next.name
        error = null
        when (next) {
            RadioTab.FAVORITES -> favorites = store.favorites()
            RadioTab.RECENTS -> recents = store.recents()
            RadioTab.CUSTOM -> customStations = store.customStations()
            else -> Unit
        }
    }

    fun submitSearch() {
        submittedQuery = query.trim()
        refreshToken += 1
        if (tab != RadioTab.DOMESTIC && tab != RadioTab.INTERNATIONAL) {
            tabName = RadioTab.DOMESTIC.name
        }
    }

    fun togglePlayback() {
        val station = currentStation ?: return
        if (player.isPlaying) {
            player.pause()
            return
        }
        if (player.playbackState == Player.STATE_IDLE || playbackError != null) {
            playbackError = null
            isBuffering = true
            player.setMediaItem(MediaItem.fromUri(station.streamUrl))
            player.prepare()
        }
        player.playWhenReady = true
    }

    fun playStation(station: RadioStation) {
        val same = currentStation?.let { it.id == station.id && it.streamUrl == station.streamUrl } == true
        if (same) {
            togglePlayback()
            return
        }
        playbackError = null
        isBuffering = true
        isPlaying = false
        currentStation = station
        player.setMediaItem(MediaItem.fromUri(station.streamUrl))
        player.prepare()
        player.playWhenReady = true
        store.recordRecent(station)
        recents = store.recents()
    }

    fun toggleFavorite(station: RadioStation) {
        val nowFavorite = store.toggleFavorite(station)
        favorites = store.favorites()
        Toast.makeText(
            context,
            if (nowFavorite) "已收藏「${station.name}」" else "已取消收藏「${station.name}」",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun cycleSleepTimer() {
        val next = when (sleepMinutes) {
            0 -> 15
            15 -> 30
            30 -> 60
            else -> 0
        }
        sleepMinutes = next
        if (next == 0) {
            sleepEndAt = 0L
            sleepRemainingMin = 0
            Toast.makeText(context, "已取消定时关闭", Toast.LENGTH_SHORT).show()
        } else {
            sleepEndAt = System.currentTimeMillis() + next * 60_000L
            sleepRemainingMin = next
            Toast.makeText(context, "定时关闭：${next} 分钟后暂停", Toast.LENGTH_SHORT).show()
        }
    }

    fun closePlayer() {
        player.stop()
        currentStation = null
        isPlaying = false
        isBuffering = false
        playbackError = null
        radioFloatingBall = false
        radioFloatingExpanded = false
        sleepMinutes = 0
        sleepEndAt = 0L
        sleepRemainingMin = 0
    }

    fun openAddDialog() {
        customName = ""
        customUrl = ""
        customTags = ""
        customFormError = null
        showAddDialog = true
    }

    fun saveCustomFromForm() {
        val name = customName.trim()
        val url = customUrl.trim()
        val validation = when {
            name.isEmpty() -> "请填写电台名称"
            !isValidRadioStreamUrl(url) -> "请填写 http:// 或 https:// 开头的有效直播流地址"
            else -> null
        }
        if (validation != null) {
            customFormError = validation
            return
        }
        val saved = store.saveCustom(
            RadioStation(
                id = "custom-${System.currentTimeMillis()}",
                name = name,
                streamUrl = url,
                tags = customTags.trim(),
                isCustom = true,
            )
        )
        if (!saved) {
            customFormError = "保存失败，请检查名称与直播流地址"
            return
        }
        customStations = store.customStations()
        showAddDialog = false
        tabName = RadioTab.CUSTOM.name
        Toast.makeText(context, "已添加自定义电台", Toast.LENGTH_SHORT).show()
    }

    fun confirmDeleteCustom(station: RadioStation) {
        store.deleteCustom(station.id)
        customStations = store.customStations()
        pendingDelete = null
        Toast.makeText(context, "已删除自定义电台", Toast.LENGTH_SHORT).show()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                isPlaying = isPlayingNow
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) playbackError = null
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = "播放失败：流地址不可达或已下线"
                isBuffering = false
                isPlaying = false
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(tab, submittedQuery, refreshToken) {
        if (tab != RadioTab.DOMESTIC && tab != RadioTab.INTERNATIONAL) return@LaunchedEffect
        loading = true
        error = null
        try {
            val result = RadioCatalog.search(
                scope = if (tab == RadioTab.DOMESTIC) RadioScope.DOMESTIC else RadioScope.INTERNATIONAL,
                query = submittedQuery,
            )
            remoteStations = result
            if (result.isEmpty()) {
                error = if (submittedQuery.isBlank()) {
                    "暂无可用电台，请稍后重试"
                } else {
                    "没有找到“${submittedQuery}”相关电台，换个关键词试试"
                }
            }
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            error = "连接公开电台目录失败，请检查网络后重试"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(sleepEndAt) {
        if (sleepEndAt <= 0L) return@LaunchedEffect
        while (true) {
            val left = sleepEndAt - System.currentTimeMillis()
            if (left <= 0L) {
                player.pause()
                sleepMinutes = 0
                sleepEndAt = 0L
                sleepRemainingMin = 0
                Toast.makeText(context, "定时关闭已到，已暂停播放", Toast.LENGTH_SHORT).show()
                break
            }
            sleepRemainingMin = ((left + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
            delay(1_000L)
        }
    }

    fun handleRadioBack() {
        when {
            radioFloatingBall && radioFloatingExpanded -> radioFloatingExpanded = false
            radioFloatingBall -> radioFloatingBall = false
            else -> navController.popBackStack()
        }
    }

    BackHandler(enabled = true) { handleRadioBack() }

    val visibleStations = when (tab) {
        RadioTab.DOMESTIC, RadioTab.INTERNATIONAL -> remoteStations
        RadioTab.FAVORITES -> favorites
        RadioTab.RECENTS -> recents
        RadioTab.CUSTOM -> customStations
    }.distinctBy { "${it.id}|${it.streamUrl}" }
    val activeStation = currentStation
    val remoteTab = tab == RadioTab.DOMESTIC || tab == RadioTab.INTERNATIONAL

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            QfTopAppBarBack(
                onBack = { handleRadioBack() },
                title = "电台",
                subtitle = "公开电台目录 · 直播流 · 本机收藏与自定义",
                actions = {
                    IconButton(onClick = { openAddDialog() }) {
                        Icon(Icons.Default.Add, contentDescription = "添加自定义电台")
                    }
                },
            )

            if (remoteTab) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MochiTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        placeholder = if (tab == RadioTab.DOMESTIC) "搜索国内电台名称" else "搜索国际电台 / 呼号",
                        singleLine = true,
                        leading = { Icon(Icons.Default.Search, contentDescription = null) },
                        shape = RoundedCornerShape(14.dp),
                    )
                    Button(
                        onClick = { submitSearch() },
                        modifier = Modifier.height(56.dp),
                    ) { Text("搜索") }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioTab.values().forEach { item ->
                    MochiChip(
                        label = item.label,
                        selected = tab == item,
                        onClick = { switchTab(item) },
                    )
                }
            }

            Box(Modifier.fillMaxWidth().weight(1f)) {
                when {
                    remoteTab && loading && visibleStations.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "正在读取电台目录…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    visibleStations.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (error != null) {
                                Icon(
                                    Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    error ?: "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { refreshToken += 1 }) { Text("重试") }
                            } else {
                                Icon(
                                    when (tab) {
                                        RadioTab.FAVORITES -> Icons.Default.FavoriteBorder
                                        RadioTab.RECENTS -> Icons.Default.Timer
                                        RadioTab.CUSTOM -> Icons.Default.Add
                                        else -> Icons.Default.Radio
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    when (tab) {
                                        RadioTab.FAVORITES -> "还没有收藏的电台"
                                        RadioTab.RECENTS -> "还没有收听记录"
                                        RadioTab.CUSTOM -> "还没有自定义电台，点击右上角 + 添加"
                                        else -> "暂无可用电台"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                if (tab == RadioTab.CUSTOM) {
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = { openAddDialog() }) { Text("添加自定义电台") }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = if (activeStation != null) 132.dp else 28.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item(key = "radio_summary_${tab.name}_${submittedQuery}") {
                                val summary = when (tab) {
                                    RadioTab.DOMESTIC -> if (submittedQuery.isBlank()) {
                                        "国内热门电台 · ${visibleStations.size} 个"
                                    } else {
                                        "“${submittedQuery}”搜索结果 · ${visibleStations.size} 个"
                                    }
                                    RadioTab.INTERNATIONAL -> if (submittedQuery.isBlank()) {
                                        "国际热门电台 · ${visibleStations.size} 个"
                                    } else {
                                        "“${submittedQuery}”搜索结果 · ${visibleStations.size} 个"
                                    }
                                    RadioTab.FAVORITES -> "收藏 · ${visibleStations.size} 个"
                                    RadioTab.RECENTS -> "最近收听 · ${visibleStations.size} 个"
                                    RadioTab.CUSTOM -> "自定义电台 · ${visibleStations.size} 个"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        summary,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (remoteTab) {
                                        IconButton(
                                            onClick = { refreshToken += 1 },
                                            modifier = Modifier.size(44.dp),
                                        ) {
                                            Icon(
                                                Icons.Default.Refresh,
                                                contentDescription = "刷新电台目录",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (loading) {
                                item(key = "radio_loading") {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                    )
                                }
                            }
                            if (error != null) {
                                item(key = "radio_inline_error") {
                                    MochiListCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                Icons.Default.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                error ?: "",
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                            TextButton(onClick = { refreshToken += 1 }) { Text("重试") }
                                        }
                                    }
                                }
                            }
                            items(
                                items = visibleStations,
                                key = { "${it.id}|${it.streamUrl}" },
                            ) { station ->
                                val current = activeStation?.let {
                                    it.id == station.id && it.streamUrl == station.streamUrl
                                } == true
                                RadioStationCard(
                                    station = station,
                                    isCurrent = current,
                                    isPlaying = current && isPlaying,
                                    isBuffering = current && isBuffering,
                                    isFavorite = favorites.any {
                                        it.id == station.id || it.streamUrl == station.streamUrl
                                    },
                                    onPlay = { playStation(station) },
                                    onToggleFavorite = { toggleFavorite(station) },
                                    onDeleteCustom = if (station.isCustom || tab == RadioTab.CUSTOM) {
                                        { pendingDelete = station }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        val miniStation = activeStation
        AnimatedVisibility(
            visible = miniStation != null && !radioFloatingBall,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
            enter = if (motionEnabled) {
                val enterMs = (320 * motionScale).toInt().coerceAtLeast(120)
                slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = tween(enterMs, easing = FastOutSlowInEasing),
                ) + fadeIn(animationSpec = tween(enterMs))
            } else {
                EnterTransition.None
            },
            exit = if (motionEnabled) {
                val exitMs = (240 * motionScale).toInt().coerceAtLeast(100)
                slideOutVertically(
                    targetOffsetY = { it / 2 },
                    animationSpec = tween(exitMs, easing = FastOutSlowInEasing),
                ) + fadeOut(animationSpec = tween(exitMs))
            } else {
                ExitTransition.None
            },
        ) {
            if (miniStation != null) {
                RadioMiniPlayer(
                    station = miniStation,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    playbackError = playbackError,
                    sleepEndAt = sleepEndAt,
                    sleepRemainingMin = sleepRemainingMin,
                    onToggle = { togglePlayback() },
                    onCycleSleep = { cycleSleepTimer() },
                    onCollapse = {
                        radioFloatingExpanded = false
                        radioFloatingBall = true
                    },
                    onClose = { closePlayer() },
                )
            }
        }

        AnimatedVisibility(
            visible = miniStation != null && radioFloatingBall,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 24.dp),
            enter = if (motionEnabled) {
                val enterMs = (240 * motionScale).toInt().coerceAtLeast(100)
                fadeIn(tween(enterMs)) + scaleIn(initialScale = 0.84f, animationSpec = tween(enterMs))
            } else {
                EnterTransition.None
            },
            exit = if (motionEnabled) {
                val exitMs = (160 * motionScale).toInt().coerceAtLeast(80)
                fadeOut(tween(exitMs)) + scaleOut(targetScale = 0.84f, animationSpec = tween(exitMs))
            } else {
                ExitTransition.None
            },
        ) {
            if (miniStation != null) {
                RadioFloatingBall(
                    station = miniStation,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    expanded = radioFloatingExpanded,
                    onExpandedChange = { radioFloatingExpanded = it },
                    onToggle = { togglePlayback() },
                    onOpen = {
                        radioFloatingBall = false
                        radioFloatingExpanded = false
                    },
                    onClose = { closePlayer() },
                )
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("添加自定义电台") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiTextField(
                        value = customName,
                        onValueChange = {
                            customName = it
                            customFormError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "电台名称",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = customUrl,
                        onValueChange = {
                            customUrl = it
                            customFormError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "https://...",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = customTags,
                        onValueChange = { customTags = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "标签（可选）",
                        singleLine = true,
                    )
                    customFormError?.let { message ->
                        Text(
                            message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        "仅支持 http:// 或 https:// 的公开音频直播流；名称、地址与收藏仅保存在本机。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { saveCustomFromForm() }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("取消") }
            },
        )
    }

    pendingDelete?.let { station ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除自定义电台") },
            text = { Text("确定删除「${station.name}」吗？该操作只移除本机自定义记录。") },
            confirmButton = {
                TextButton(onClick = { confirmDeleteCustom(station) }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun RadioMiniPlayer(
    station: RadioStation,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackError: String?,
    sleepEndAt: Long,
    sleepRemainingMin: Int,
    onToggle: () -> Unit,
    onCycleSleep: () -> Unit,
    onCollapse: () -> Unit,
    onClose: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.padding(start = 12.dp, end = 6.dp, top = 9.dp, bottom = 9.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = accent,
                            )
                        } else {
                            Icon(
                                Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        station.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            playbackError != null -> "播放失败 · 点击播放重试"
                            isBuffering -> "正在缓冲…"
                            isPlaying -> "正在播放"
                            else -> "已暂停"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (playbackError != null) MaterialTheme.colorScheme.error else accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (sleepEndAt > 0L) {
                        Text(
                            "定时关闭 · 剩余 ${sleepRemainingMin.coerceAtLeast(1)} 分钟",
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onCycleSleep, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Timer,
                        contentDescription = "定时关闭",
                        tint = if (sleepEndAt > 0L) accent else muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onToggle, modifier = Modifier.size(44.dp)) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "暂停" else "播放",
                        tint = accent,
                        modifier = Modifier.size(23.dp),
                    )
                }
                IconButton(onClick = onCollapse, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = RADIO_FLOATING_BALL_COLLAPSE,
                        tint = muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "关闭电台",
                        tint = muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (playbackError != null) {
                Text(
                    playbackError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp, end = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun RadioStationCard(
    station: RadioStation,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeleteCustom: (() -> Unit)? = null,
) {
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    MochiListCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (isCurrent) accent.copy(alpha = 0.18f) else accent.copy(alpha = 0.10f),
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isCurrent && isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = accent,
                        )
                    } else {
                        Icon(
                            if (isCurrent && isPlaying) Icons.Default.GraphicEq else Icons.Default.Radio,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    station.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCurrent) accent else ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOf(station.metaLine, station.qualityLine)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(
                    meta.ifBlank { if (station.isCustom) "自定义直播流" else "在线直播" },
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isCurrent) {
                    Text(
                        when {
                            isBuffering -> "正在缓冲…"
                            isPlaying -> "正在播放"
                            else -> "已暂停"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                Icon(
                    if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) "取消收藏" else "收藏电台",
                    tint = if (isFavorite) accent else muted,
                    modifier = Modifier.size(19.dp),
                )
            }
            if (onDeleteCustom != null) {
                IconButton(onClick = onDeleteCustom, modifier = Modifier.size(44.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "删除自定义电台",
                        tint = muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}