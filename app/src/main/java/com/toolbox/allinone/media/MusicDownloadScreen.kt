package com.toolbox.allinone.media

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.toolbox.allinone.core.storage.AppStorage
import com.toolbox.allinone.feel.AnimatedNumberText
import com.toolbox.allinone.ui.theme.QfCardDefaults
import com.toolbox.allinone.ui.theme.QfEmptyState
import com.toolbox.allinone.ui.theme.QfErrorColor
import com.toolbox.allinone.ui.theme.QfFilterChip
import com.toolbox.allinone.ui.theme.QfFilledTonalButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfOutlinedButton
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfSuccessColor
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfTextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.launch

/**
 * R139 音乐下载中心改版：
 *  - 顶部改为主题化的摘要卡（进行中数量 / 总进度 / 固定保存目录），不再是一句裸文本；
 *  - 任务按「全部 / 进行中 / 已完成 / 失败」筛选，带封面、音质角标、状态、进度与取消/重试；
 *  - 所有入口统一保存到 `Download/清风工具箱/music`，页面上明确显示保存路径；
 *  - 采用 Qf 组件（QfSurface / QfFilterChip / QfLinearProgressIndicator / QfEmptyState），
 *    随 iOS、液态玻璃、Google、暖纸与原生主题切换外观。
 */
@Composable
fun MusicDownloadScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tasks by MusicDownloader.tasks.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(DownloadFilter.ALL) }
    var retryingKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var message by remember { mutableStateOf<String?>(null) }

    val active = remember(tasks) { tasks.filter { it.status == MusicDownloader.Status.QUEUED || it.status == MusicDownloader.Status.DOWNLOADING } }
    val completed = remember(tasks) { tasks.filter { it.status == MusicDownloader.Status.COMPLETED } }
    val failed = remember(tasks) { tasks.filter { it.status == MusicDownloader.Status.FAILED } }
    val visible = remember(tasks, filter) {
        when (filter) {
            DownloadFilter.ALL -> tasks
            DownloadFilter.ACTIVE -> active
            DownloadFilter.COMPLETED -> completed
            DownloadFilter.FAILED -> failed
        }
    }
    val activeProgress = active.map { it.progress.coerceIn(0f, 1f) }.average().toFloat().takeIf { !it.isNaN() } ?: 0f
    val animatedProgress by animateFloatAsState(activeProgress, label = "musicDownloadSummaryProgress")

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "音乐下载",
                subtitle = "保存到 ${MusicDownloadQuality.folderFile()}",
                actions = {
                    if (completed.isNotEmpty() || failed.isNotEmpty()) {
                        QfTextButton(onClick = {
                            MusicDownloader.clearFinished()
                            message = "已清理已完成与失败记录"
                        }) { Text("清理记录") }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { DownloadSummaryCard(activeCount = active.size, completedCount = completed.size, failedCount = failed.size, progress = animatedProgress) }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DownloadFilter.entries.forEach { item ->
                        QfFilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text("${item.label} ${item.count(tasks)}") },
                        )
                    }
                }
            }
            message?.let { text ->
                item {
                    Surface(
                        shape = QfCardDefaults.shape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (visible.isEmpty()) {
                item {
                    QfEmptyState(
                        title = when (filter) {
                            DownloadFilter.ALL -> "还没有下载任务"
                            DownloadFilter.ACTIVE -> "当前没有正在下载的歌曲"
                            DownloadFilter.COMPLETED -> "还没有已完成的下载"
                            DownloadFilter.FAILED -> "没有失败的下载"
                        },
                        message = "在歌曲、播放器、歌单或账号歌单里点「下载」，选择标准 / 高品 / 无损，文件统一保存到 Download/清风工具箱/music。",
                        icon = Icons.Default.Download,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                item {
                    QfSectionHeader(
                        title = when (filter) {
                            DownloadFilter.ALL -> "全部任务"
                            DownloadFilter.ACTIVE -> "正在下载"
                            DownloadFilter.COMPLETED -> "已完成"
                            DownloadFilter.FAILED -> "失败任务"
                        },
                        subtitle = "保存目录：${MusicDownloadQuality.folderDisplayName()}",
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(visible, key = { it.key }) { task ->
                    DownloadTaskCard(
                        task = task,
                        retrying = retryingKeys.contains(task.key),
                        onCancel = { MusicDownloader.cancel(task.key) },
                        onRetry = {
                            if (!retryingKeys.contains(task.key)) {
                                retryingKeys = retryingKeys + task.key
                                scope.launch {
                                    val uri = runCatching { MusicDownloader.retry(context, task.key) }.getOrNull()
                                    retryingKeys = retryingKeys - task.key
                                    message = if (uri != null) "《${task.title}》已重新下载并保存到 ${MusicDownloadQuality.folderFile()}"
                                    else "《${task.title}》重试失败，请检查音源或存储空间"
                                }
                            }
                        },
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private enum class DownloadFilter(val label: String) {
    ALL("全部"),
    ACTIVE("进行中"),
    COMPLETED("已完成"),
    FAILED("失败");

    fun count(tasks: List<MusicDownloader.Task>): Int = when (this) {
        ALL -> tasks.size
        ACTIVE -> tasks.count { it.status == MusicDownloader.Status.QUEUED || it.status == MusicDownloader.Status.DOWNLOADING }
        COMPLETED -> tasks.count { it.status == MusicDownloader.Status.COMPLETED }
        FAILED -> tasks.count { it.status == MusicDownloader.Status.FAILED }
    }
}

@Composable
private fun DownloadSummaryCard(
    activeCount: Int,
    completedCount: Int,
    failedCount: Int,
    progress: Float,
) {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (activeCount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("正在下载 ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            AnimatedNumberText(
                                value = activeCount.toFloat(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(" 首", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            "音乐下载中心",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Text(
                            MusicDownloadQuality.folderDisplayName(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                    Text(
                        AppStorage.ROOT,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DownloadStatPill("进行中", activeCount, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                DownloadStatPill("已完成", completedCount, QfSuccessColor, Modifier.weight(1f))
                DownloadStatPill("失败", failedCount, QfErrorColor, Modifier.weight(1f))
            }
            if (activeCount > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    QfLinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp))
                    Text(
                        "总进度 ${(progress * 100).toInt().coerceIn(0, 100)}% · 下载中可在本页取消，完成后在 清风工具箱/music 查看",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    "下载文件统一归类到 清风工具箱/music，320k / 无损会自动尝试内嵌封面与歌词",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DownloadStatPill(label: String, count: Int, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = QfCardDefaults.shape,
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedNumberText(
                value = count.toFloat(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: MusicDownloader.Task,
    retrying: Boolean,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    val statusColor = when (task.status) {
        MusicDownloader.Status.QUEUED, MusicDownloader.Status.DOWNLOADING -> MaterialTheme.colorScheme.primary
        MusicDownloader.Status.COMPLETED -> QfSuccessColor
        MusicDownloader.Status.FAILED -> QfErrorColor
    }
    val statusLabel = when (task.status) {
        MusicDownloader.Status.QUEUED -> "排队中"
        MusicDownloader.Status.DOWNLOADING -> "下载中 ${(task.progress.coerceIn(0f, 1f) * 100).toInt()}%"
        MusicDownloader.Status.COMPLETED -> "已完成"
        MusicDownloader.Status.FAILED -> task.error?.takeIf { it.isNotBlank() } ?: "下载失败"
    }
    val qualityLabel = MusicDownloadQuality.label(task.quality)

    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Box(modifier = Modifier.size(52.dp)) {
                    SongCoverImage(
                        coverUrl = task.coverUrl,
                        size = 52.dp,
                        title = task.title,
                        artist = task.artist,
                        corner = 14.dp,
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.align(Alignment.BottomEnd).size(20.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                when (task.status) {
                                    MusicDownloader.Status.COMPLETED -> Icons.Default.CheckCircle
                                    MusicDownloader.Status.FAILED -> Icons.Default.ErrorOutline
                                    else -> Icons.Default.Download
                                },
                                null,
                                tint = if (task.status == MusicDownloader.Status.COMPLETED) QfSuccessColor else Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        task.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        task.artist.ifBlank { "未知歌手" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
                        ) {
                            Text(
                                qualityLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            MusicDownloadQuality.folderFile(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                when (task.status) {
                    MusicDownloader.Status.QUEUED, MusicDownloader.Status.DOWNLOADING -> {
                        QfOutlinedButton(
                            onClick = onCancel,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("取消", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    MusicDownloader.Status.FAILED -> {
                        QfFilledTonalButton(
                            onClick = onRetry,
                            enabled = !retrying,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(if (retrying) "重试中" else "重试", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    MusicDownloader.Status.COMPLETED -> {
                        Surface(shape = CircleShape, color = QfSuccessColor.copy(alpha = 0.12f)) {
                            Text(
                                "已保存",
                                style = MaterialTheme.typography.labelSmall,
                                color = QfSuccessColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
            when (task.status) {
                MusicDownloader.Status.QUEUED, MusicDownloader.Status.DOWNLOADING -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        QfLinearProgressIndicator(
                            progress = { task.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                        )
                        Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = statusColor)
                    }
                }
                MusicDownloader.Status.FAILED -> {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.ErrorOutline, null, tint = QfErrorColor, modifier = Modifier.size(15.dp))
                        Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = QfErrorColor, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
                MusicDownloader.Status.COMPLETED -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.CheckCircle, null, tint = QfSuccessColor, modifier = Modifier.size(15.dp))
                        Text("已保存到 ${MusicDownloadQuality.folderDisplayName()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
