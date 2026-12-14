package com.toolbox.allinone.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import com.toolbox.allinone.ui.theme.LocalThemeDark
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.toolbox.allinone.media.MusicDownloader.Status
import kotlinx.coroutines.launch

@Composable
fun MusicDownloadScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tasks by MusicDownloader.tasks.collectAsStateWithLifecycle()
    val active = tasks.count { it.status == Status.DOWNLOADING || it.status == Status.QUEUED }
    val success = tasks.count { it.status == Status.COMPLETED }
    val failed = tasks.count { it.status == Status.FAILED }
    val finished = success + failed

    // edge-to-edge：整页避开状态栏/挖孔/导航条，返回键不被系统栏遮挡
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.Default.KeyboardArrowLeft, "返回")
            }
            Column(Modifier.weight(1f)) {
                Text("下载管理", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (active > 0) "$active 个任务进行中" else "管理最近下载任务",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (finished > 0) {
                IconButton(onClick = {
                    MusicDownloader.clearFinished()
                    // 【提示】清除已完成任务反馈
                    Toast.makeText(context, "已清除 ${finished} 个已完成任务", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Default.DeleteSweep, "清除已完成")
                }
            }
        }

        if (tasks.isNotEmpty()) {
            // 固定卡片大小（不铺满整行）：外层 Box 居中，卡片宽 300dp，背景透明
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                // 卡片背景透明（透出氛围光），不叠白色块
                color = musicCardColor(LocalThemeDark.current),
                modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 520.dp).padding(vertical = 4.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    DownloadSummary("进行中", active, MaterialTheme.colorScheme.primary, Icons.Default.Download)
                    DownloadSummary("已完成", success, MaterialTheme.colorScheme.primary, Icons.Default.CheckCircle)
                    DownloadSummary("失败", failed, MaterialTheme.colorScheme.error, Icons.Default.ErrorOutline)
                }
            }
            }
        }

        if (tasks.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Default.MusicNote, null, modifier = Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.primary)
                Text("暂无下载任务", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("从发现页下载歌曲后，任务会显示在这里。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                // 24dp 仅为列表底部呼吸位；导航条避让已由根 Column 的 safeDrawing inset 统一处理，避免双重留白
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(tasks, key = { it.key }) { task ->
                    DownloadTaskCard(task, context, scope)
                }
            }
        }
    }
}

@Composable
private fun DownloadTaskCard(
    task: MusicDownloader.Task,
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val statusText = when (task.status) {
        Status.QUEUED -> "等待下载"
        Status.DOWNLOADING -> "下载中 ${(task.progress * 100).toInt()}%"
        Status.COMPLETED -> "下载完成"
        Status.FAILED -> "下载失败${task.error?.let { "：$it" }.orEmpty()}"
    }
    val retryable = task.sourceUrl.isNotBlank() || (
        task.key.startsWith("song_") && task.key.removePrefix("song_").substringBeforeLast('_').toLongOrNull() != null
    )
    val statusIcon = when (task.status) {
        Status.COMPLETED -> Icons.Default.CheckCircle
        Status.FAILED -> Icons.Default.ErrorOutline
        else -> Icons.Default.MusicNote
    }
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        // 卡片背景透明（透出氛围光），不叠白色块
        color = musicCardColor(LocalThemeDark.current),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(statusIcon, null, tint = if (task.status == Status.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(task.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    Text(
                        listOf(task.artist.ifBlank { "未知歌手" }, task.quality).joinToString(" · "),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (task.status == Status.COMPLETED && task.uri != null) {
                    // 这里只保留保存结果展示，打开文件由系统文件管理器/媒体库负责；避免把任务卡变成第二套播放器。
                    Icon(Icons.Default.CheckCircle, "已保存", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(10.dp))
            when (task.status) {
                Status.QUEUED -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Status.DOWNLOADING -> LinearProgressIndicator(
                    progress = { com.toolbox.allinone.ui.animation.safeProgress(task.progress) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Status.COMPLETED -> LinearProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxWidth())
                Status.FAILED -> Text(statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (task.status != Status.FAILED && task.status != Status.COMPLETED) {
                Spacer(Modifier.height(5.dp))
                Text(statusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (task.status) {
                    Status.DOWNLOADING, Status.QUEUED -> {
                        IconButton(onClick = {
                            MusicDownloader.cancel(task.key)
                            // 【提示】取消下载反馈
                            Toast.makeText(context, "已取消《${task.title}》下载", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "取消下载")
                        }
                    }
                    Status.FAILED -> {
                        if (retryable) {
                            IconButton(onClick = {
                                scope.launch {
                                    val result = MusicDownloader.retry(context, task.key)
                                    if (result == null) Toast.makeText(context, "重试失败，请返回歌单重新获取音源。", Toast.LENGTH_SHORT).show()
                                    else Toast.makeText(context, "已重新提交《${task.title}》", Toast.LENGTH_SHORT).show()
                                }
                            }) {
                                Icon(Icons.Default.Refresh, contentDescription = "重新下载")
                            }
                        } else {
                            Text("返回歌单重新匹配", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Status.COMPLETED -> Unit
                }
            }
        }
    }
}


@Composable
private fun DownloadSummary(
    label: String,
    value: Int,
    tint: androidx.compose.ui.graphics.Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(value.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
