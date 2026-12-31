package com.toolbox.allinone.media

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme

/** 最近播放页：历史列表（倒序）+ 搜索/时间筛选 + 点击播放 + 清空。 */
@Composable
fun MusicHistoryScreen(
    navController: NavController,
    container: AppContainer,
) {
    MochiMaterialTheme(useMochiControls = true) { MusicHistoryScreenContent(navController, container) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicHistoryScreenContent(
    navController: NavController,
    container: AppContainer,
) {
    val context = LocalContext.current
    var history by remember { mutableStateOf(PlayHistory.load(context)) }
    var query by remember { mutableStateOf("") }
    // 0 全部，1 今天，7 近 7 天，30 近 30 天
    var rangeDays by remember { mutableStateOf(0) }
    // recent=最近播放，frequent=最常播放，title=按歌名，duration=按时长
    var sortMode by remember { mutableStateOf("recent") }
    val now = System.currentTimeMillis()
    val filtered = remember(history, query, rangeDays, sortMode, now) {
        val keyword = query.trim()
        val minTime = when (rangeDays) {
            1 -> {
                val cal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                cal.timeInMillis
            }
            7 -> now - 7L * 86_400_000L
            30 -> now - 30L * 86_400_000L
            else -> Long.MIN_VALUE
        }
        val matched = history.filter { item ->
            item.playedAt >= minTime && (
                keyword.isBlank() ||
                    item.title.contains(keyword, ignoreCase = true) ||
                    item.artist.contains(keyword, ignoreCase = true) ||
                    item.album.contains(keyword, ignoreCase = true)
                )
        }
        when (sortMode) {
            "frequent" -> matched.sortedWith(
                compareByDescending<PlayHistory.HistoryItem> { it.playCount }
                    .thenByDescending { it.playedAt }
            )
            "title" -> matched.sortedWith(
                compareBy<PlayHistory.HistoryItem> { it.title.lowercase() }
                    .thenBy { it.artist.lowercase() }
            )
            "duration" -> matched.sortedWith(
                compareByDescending<PlayHistory.HistoryItem> { it.durationMs }
                    .thenByDescending { it.playedAt }
            )
            else -> matched.sortedByDescending { it.playedAt }
        }
    }
    val totalPlays = history.sumOf { it.playCount.coerceAtLeast(1) }
    val totalDurationMinutes = history.sumOf { it.durationMs.coerceAtLeast(0L) } / 60_000L

    fun playHistoryItem(item: PlayHistory.HistoryItem) {
        val uri = Uri.parse(item.uri)
        // 直接作为单曲播放（在线歌曲 uri 已是取链后的直链）
        container.media.setMedia(item.uri, item.title, "audio/*", item.artist, item.album)
        container.media.play()
        navController.navigate(MediaPlayerRoute.create(uri)) { launchSingleTop = true }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("最近播放", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { PlayHistory.clear(context); history = emptyList() }) {
                            Icon(Icons.Default.Delete, "清空", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("清空")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (history.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("还没有播放记录\n播放过的歌曲会出现在这里", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MochiTextField(
                        value = query,
                        onValueChange = { query = it.take(40) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "搜索歌曲、歌手或专辑",
                        singleLine = true,
                        leading = { Icon(Icons.Default.Search, null) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(0 to "全部", 1 to "今天", 7 to "近 7 天", 30 to "近 30 天").forEach { (days, label) ->
                            MochiChip(
                                label = label,
                                selected = rangeDays == days,
                                onClick = { rangeDays = days },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("排序", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        listOf("recent" to "最近播放", "frequent" to "最常播放", "title" to "按歌名", "duration" to "按时长").forEach { (mode, label) ->
                            MochiChip(
                                label = label,
                                selected = sortMode == mode,
                                onClick = { sortMode = mode },
                            )
                        }
                    }
                    Text(
                        buildString {
                            if (query.isNotBlank() || rangeDays != 0) append("筛选 ${filtered.size} 首 / 共 ${history.size} 首")
                            else append("共 ${history.size} 首 · 累计播放 $totalPlays 次")
                            if (totalDurationMinutes > 0) append(" · 总时长 $totalDurationMinutes 分钟")
                            append(" · 最多保留 100 条")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (filtered.isEmpty()) {
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("没有匹配的播放记录", style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text(
                            if (query.isNotBlank()) "换个关键词，或清除时间筛选后再试。" else "该时间范围内还没有播放记录，可切换到「全部」。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { query = ""; rangeDays = 0 }) { Text("重置筛选") }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(filtered, key = { it.uri }, contentType = { "music-history-row" }) { item ->
                            Row(
                                Modifier.fillMaxWidth().clickable { playHistoryItem(item) }.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SongCoverImage(uri = Uri.parse(item.uri), size = 44.dp)
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                                    Text(
                                        buildString {
                                            if (item.playCount > 1) append("播放 ${item.playCount} 次 · ")
                                            append(item.artist.ifBlank { "未知歌手" })
                                            if (item.album.isNotBlank()) append(" · ${item.album}")
                                            append(" · ${formatRelativeTime(item.playedAt)}")
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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

/** 相对时间：今天/昨天/前天/日期。 */
private fun formatRelativeTime(ts: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - ts
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
        diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
        diff < 172_800_000L -> "昨天"
        diff < 259_200_000L -> "前天"
        else -> {
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = ts }
            "%d-%02d-%02d".format(cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.DAY_OF_MONTH))
        }
    }
}