package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * R106 听歌画像：基于本机 Room 播放会话聚合活跃天数、连续天数、完播率、时段/星期分布、音源与 Top 榜单。
 * 不伪造登录态；清除仅影响本机播放会话、最近播放、不感兴趣记录并重置每日推荐偏好。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicProfileScreen(
    navController: NavController,
    container: AppContainer,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val dark = LocalThemeDark.current
    val accent = musicUiAccent(dark)
    val ink = musicUiInk(dark)
    val muted = musicUiMuted(dark)
    var portrait by remember { mutableStateOf<MusicPortrait?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reloadTick by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        var firstResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (firstResume) {
                    firstResume = false
                } else {
                    reloadTick += 1
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(reloadTick) {
        loading = true
        val loaded = runCatching {
            val endMs = System.currentTimeMillis()
            val rows = withContext(Dispatchers.IO) {
                container.previewUsage.mediaSessions(0L, endMs)
            }
            val history = withContext(Dispatchers.IO) { PlayHistory.load(context) }
            val historyByUri = history.associateBy { it.uri }
            val artistByTitle = history
                .filter { it.title.isNotBlank() && it.artist.isNotBlank() }
                .groupBy { it.title.trim().lowercase(Locale.ROOT) }
                .mapValues { (_, items) ->
                    items.map { it.artist.trim() }.distinct().singleOrNull().orEmpty()
                }
            val sessions = rows.map { row ->
                val hit = historyByUri[row.uri]
                val title = hit?.title?.takeIf { it.isNotBlank() } ?: row.fileName
                val artist = hit?.artist?.takeIf { it.isNotBlank() }
                    ?: artistByTitle[row.fileName.trim().lowercase(Locale.ROOT)].orEmpty()
                MusicReportSession(
                    uri = row.uri,
                    title = title,
                    artist = artist,
                    durationMs = row.durationMs,
                    startedAt = row.startedAt,
                    endedAt = row.endedAt,
                    completed = row.completed,
                )
            }
            MusicProfileRules.build(sessions, endMs)
        }.getOrDefault(MusicPortrait())
        portrait = loaded
        loading = false
    }

    fun clearListeningData() {
        if (clearing) return
        clearing = true
        scope.launch {
            val ok = runCatching {
                val cleared = withContext(Dispatchers.IO) { container.previewUsage.clearMediaSessions() }
                if (!cleared) error("preview_usage clear failed")
                withContext(Dispatchers.IO) { PlayHistory.clear(context) }
                MusicFeedbackStore.clear(context)
                val daily = MusicDailyStore.load(context)
                MusicDailyStore.reset(context, keepEnabled = daily.enabled)
                val taste = MusicTasteStore.load(context)
                MusicTasteStore.save(
                    context,
                    taste.copy(likedArtists = emptySet(), likedLanguages = emptySet()).sanitized(),
                )
                true
            }.getOrDefault(false)
            clearing = false
            showClearConfirm = false
            if (ok) {
                message = MusicProfileText.CLEARED
                reloadTick += 1
            } else {
                message = MusicProfileText.CLEAR_FAILED
            }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = MusicProfileText.TITLE,
                subtitle = "本机听歌数据 · 无需登录",
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val current = portrait
        if (loading && current == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                message?.let { text ->
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text,
                                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = ink,
                            )
                        }
                    }
                }
                if (current == null || !current.hasData) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                Modifier.padding(vertical = 36.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    MusicProfileText.EMPTY,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ink,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    MusicProfileText.EMPTY_DETAIL,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = muted,
                                )
                            }
                        }
                    }
                } else {
                    item {
                        ProfileMetricsGrid(current, accent, ink, muted)
                    }
                    item {
                        ProfileSummaryCard(current, accent, ink, muted)
                    }
                    item {
                        ProfileRankCard(MusicProfileText.TOP_ARTISTS, current.topArtists.map { it.name to it.plays }, ink, muted, accent)
                    }
                    item {
                        ProfileRankCard(MusicProfileText.TOP_TRACKS, current.topTracks.map { it.name to it.plays }, ink, muted, accent)
                    }
                    item {
                        ProfileBucketsCard(MusicProfileText.SOURCES, current.sourceBuckets, ink, muted, accent)
                    }
                    item {
                        ProfileBucketsCard(MusicProfileText.WEEKDAYS, current.weekdayBuckets, ink, muted, accent)
                    }
                }
                item {
                    Text(
                        "数据来自本机播放会话；未登录、未上报，清除只影响本机记录。",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                    )
                }
                item {
                    TextButton(
                        onClick = { showClearConfirm = true },
                        enabled = !clearing && (current?.hasData == true),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(MusicProfileText.CLEAR) }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { if (!clearing) showClearConfirm = false },
            title = { Text(MusicProfileText.CLEAR) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(MusicProfileText.CLEAR_CONFIRM)
                    Text(
                        "当前为无登录的本机模式：不会请求服务器，只清除本机播放会话、最近播放、不感兴趣记录，并重置每日推荐偏好与喜欢的歌手/语种。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { clearListeningData() },
                    enabled = !clearing,
                ) { Text(MusicProfileText.CLEAR_ACTION) }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!clearing) showClearConfirm = false },
                    enabled = !clearing,
                ) { Text("取消") }
            },
        )
    }
}

@Composable
private fun ProfileMetricsGrid(
    portrait: MusicPortrait,
    accent: androidx.compose.ui.graphics.Color,
    ink: androidx.compose.ui.graphics.Color,
    muted: androidx.compose.ui.graphics.Color,
) {
    val metrics = listOf(
        MusicProfileText.METRIC_ACTIVE_DAYS to MusicProfileRules.formatDays(portrait.activeDays),
        MusicProfileText.METRIC_STREAK to MusicProfileRules.formatDays(portrait.longestStreak),
        MusicProfileText.METRIC_PLAYS to MusicProfileRules.formatPlays(portrait.plays),
        MusicProfileText.METRIC_MINUTES to MusicProfileRules.formatMinutes(portrait.minutes),
        MusicProfileText.METRIC_COMPLETION to "${portrait.completionRate}%",
        MusicProfileText.METRIC_SKIP to "${portrait.skipRate}%",
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        metrics.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value) ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.18f)),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = muted)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                value,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSummaryCard(
    portrait: MusicPortrait,
    accent: androidx.compose.ui.graphics.Color,
    ink: androidx.compose.ui.graphics.Color,
    muted: androidx.compose.ui.graphics.Color,
) {
    val peak = MusicProfileRules.formatPeak(portrait.peakHour)
    if (peak.isNullOrBlank()) return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(peak, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink)
            Spacer(Modifier.height(2.dp))
            Text(
                "根据本机播放会话的开始时间统计",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )
        }
    }
}

@Composable
private fun ProfileRankCard(
    title: String,
    items: List<Pair<String, Int>>,
    ink: androidx.compose.ui.graphics.Color,
    muted: androidx.compose.ui.graphics.Color,
    accent: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.26f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink)
            Spacer(Modifier.height(6.dp))
            if (items.isEmpty()) {
                Text(MusicProfileText.EMPTY, style = MaterialTheme.typography.bodySmall, color = muted)
            } else {
                items.forEachIndexed { index, (name, plays) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (index < 3) accent else muted,
                            modifier = Modifier.width(22.dp),
                        )
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            MusicProfileRules.formatPlays(plays),
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileBucketsCard(
    title: String,
    buckets: List<MusicProfileBucket>,
    ink: androidx.compose.ui.graphics.Color,
    muted: androidx.compose.ui.graphics.Color,
    accent: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.26f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink)
            Spacer(Modifier.height(6.dp))
            if (buckets.isEmpty()) {
                Text(MusicProfileText.EMPTY, style = MaterialTheme.typography.bodySmall, color = muted)
            } else {
                buckets.forEach { bucket ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            bucket.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(96.dp),
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(bucket.ratio.coerceIn(0f, 1f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent.copy(alpha = 0.78f)),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            MusicProfileRules.formatPlays(bucket.count),
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                        )
                    }
                }
            }
        }
    }
}