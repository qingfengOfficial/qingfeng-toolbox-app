package com.toolbox.allinone.media

import com.toolbox.allinone.ui.theme.QfWavyLoadingProgress
import com.toolbox.allinone.ui.theme.QfWavyProgress
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.Download
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONObject
import ui.feice.mochi.basic.MochiChip


internal data class VideoDownloadTask(
    val downloadId: Long,
    val title: String,
    val url: String,
    val fileName: String,
    val relativePath: String,
    val state: String = STATE_PENDING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val bytesPerSecond: Long = 0L,
    val etaSeconds: Long = 0L,
    val error: String = "",
    val localUri: String = "",
    val kind: String = KIND_PROGRESSIVE,
    val offlineId: String = "",
) {
    companion object {
        const val KIND_PROGRESSIVE = "PROGRESSIVE"
        const val KIND_OFFLINE = "OFFLINE"
        const val STATE_PENDING = "PENDING"
        const val STATE_RUNNING = "RUNNING"
        const val STATE_PAUSED = "PAUSED"
        const val STATE_DONE = "DONE"
        const val STATE_FAILED = "FAILED"
    }
}

/**
 * Small metadata queue around Android DownloadManager. DownloadManager owns the actual
 * transfer; this store keeps the user-visible queue and the mapping needed to import a
 * completed file into the local library. It never persists request headers or cookies.
 */
internal object VideoDownloadStore {
    private const val PREFS = "qf_video_downloads_v1"
    private const val KEY = "tasks"
    private const val MAX_TASKS = 100

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun list(context: Context): List<VideoDownloadTask> = runCatching {
        val array = JSONArray(prefs(context).getString(KEY, "[]").orEmpty())
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optLong("downloadId", 0L)
                val title = item.optString("title").trim()
                val url = item.optString("url").trim()
                if (id <= 0L || title.isBlank() || url.isBlank()) continue
                add(
                    VideoDownloadTask(
                        downloadId = id,
                        title = title.take(180),
                        url = url.take(8192),
                        fileName = item.optString("fileName").take(180),
                        relativePath = item.optString("relativePath").take(300),
                        state = item.optString("state", VideoDownloadTask.STATE_PENDING)
                            .takeIf { it in setOf(VideoDownloadTask.STATE_PENDING, VideoDownloadTask.STATE_RUNNING, VideoDownloadTask.STATE_PAUSED, VideoDownloadTask.STATE_DONE, VideoDownloadTask.STATE_FAILED) }
                            ?: VideoDownloadTask.STATE_PENDING,
                        createdAt = item.optLong("createdAt", 0L).coerceAtLeast(0L),
                        updatedAt = item.optLong("updatedAt", 0L).coerceAtLeast(0L),
                        bytesDownloaded = item.optLong("bytesDownloaded", 0L).coerceAtLeast(0L),
                        totalBytes = item.optLong("totalBytes", 0L).coerceAtLeast(0L),
                        bytesPerSecond = item.optLong("bytesPerSecond", 0L).coerceAtLeast(0L),
                        etaSeconds = item.optLong("etaSeconds", 0L).coerceAtLeast(0L),
                        error = item.optString("error").take(240),
                        localUri = item.optString("localUri").take(4096),
                        kind = item.optString("kind", VideoDownloadTask.KIND_PROGRESSIVE)
                            .takeIf { it == VideoDownloadTask.KIND_OFFLINE }
                            ?: VideoDownloadTask.KIND_PROGRESSIVE,
                        offlineId = item.optString("offlineId").take(120),
                    )
                )
            }
        }.sortedByDescending { it.createdAt }.take(MAX_TASKS)
    }.getOrDefault(emptyList())

    fun upsert(context: Context, task: VideoDownloadTask): List<VideoDownloadTask> {
        val updated = (listOf(task) + list(context).filterNot { it.downloadId == task.downloadId })
            .take(MAX_TASKS)
        save(context, updated)
        return updated
    }

    fun remove(context: Context, downloadId: Long): List<VideoDownloadTask> {
        val updated = list(context).filterNot { it.downloadId == downloadId }
        save(context, updated)
        return updated
    }

    fun save(context: Context, tasks: List<VideoDownloadTask>) {
        val array = JSONArray()
        tasks.take(MAX_TASKS).forEach { task ->
            array.put(
                JSONObject()
                    .put("downloadId", task.downloadId)
                    .put("title", task.title.take(180))
                    .put("url", task.url.take(8192))
                    .put("fileName", task.fileName.take(180))
                    .put("relativePath", task.relativePath.take(300))
                    .put("state", task.state)
                    .put("createdAt", task.createdAt.coerceAtLeast(0L))
                    .put("updatedAt", task.updatedAt.coerceAtLeast(0L))
                    .put("bytesDownloaded", task.bytesDownloaded.coerceAtLeast(0L))
                    .put("totalBytes", task.totalBytes.coerceAtLeast(0L))
                    .put("bytesPerSecond", task.bytesPerSecond.coerceAtLeast(0L))
                    .put("etaSeconds", task.etaSeconds.coerceAtLeast(0L))
                    .put("error", task.error.take(240))
                    .put("localUri", task.localUri.take(4096))
                    .put("kind", task.kind)
                    .put("offlineId", task.offlineId.take(120))
            )
        }
        prefs(context).edit().putString(KEY, array.toString()).apply()
    }
}

internal data class VideoDownloadRefresh(
    val tasks: List<VideoDownloadTask>,
    val imported: List<VideoEntry>,
    val offlineCacheBytes: Long = 0L,
)

internal fun cancelVideoDownload(context: Context, task: VideoDownloadTask): List<VideoDownloadTask> {
    if (task.kind == VideoDownloadTask.KIND_OFFLINE && task.offlineId.isNotBlank()) {
        runCatching { VideoOfflineDownloads.remove(context, task.offlineId) }
    } else {
        val manager = context.applicationContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        runCatching { manager?.remove(task.downloadId) }
    }
    return VideoDownloadStore.remove(context, task.downloadId)
}

internal fun forgetVideoDownload(context: Context, task: VideoDownloadTask): List<VideoDownloadTask> {
    if (task.kind == VideoDownloadTask.KIND_OFFLINE && task.offlineId.isNotBlank()) {
        runCatching { VideoOfflineDownloads.remove(context, task.offlineId) }
        runCatching { VideoOfflineDownloads.removeFromCache(context, task.offlineId) }
    }
    return VideoDownloadStore.remove(context, task.downloadId)
}

/** Remove finished/failed records in one write. Single files stay in Movies; offline caches are deleted. */
internal fun clearFinishedVideoDownloads(context: Context): List<VideoDownloadTask> {
    val tasks = VideoDownloadStore.list(context)
    val finished = tasks.filter {
        it.state == VideoDownloadTask.STATE_DONE || it.state == VideoDownloadTask.STATE_FAILED
    }
    finished.filter { it.kind == VideoDownloadTask.KIND_OFFLINE && it.offlineId.isNotBlank() }.forEach { task ->
        runCatching { VideoOfflineDownloads.remove(context, task.offlineId) }
        runCatching { VideoOfflineDownloads.removeFromCache(context, task.offlineId) }
    }
    val finishedIds = finished.map { it.downloadId }.toSet()
    val remaining = tasks.filterNot { it.downloadId in finishedIds }
    VideoDownloadStore.save(context, remaining)
    return remaining
}

/**
 * Refresh queue states from DownloadManager and import finished files into the local
 * library. This is intentionally explicit (button/tab entry) so it never runs on the
 * main thread or silently changes the local library while the player is active.
 */
internal fun refreshVideoDownloads(context: Context): VideoDownloadRefresh {
    val tasks = VideoDownloadStore.list(context)
    if (tasks.isEmpty()) return VideoDownloadRefresh(emptyList(), emptyList())
    val manager = context.applicationContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
    val progressiveTasks = tasks.filter { it.kind != VideoDownloadTask.KIND_OFFLINE }
    val ids = progressiveTasks.map { it.downloadId }.toLongArray()
    val rows = mutableMapOf<Long, DownloadRow>()
    if (ids.isNotEmpty()) {
        runCatching {
            manager?.query(DownloadManager.Query().setFilterById(*ids))?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                    rows[id] = DownloadRow(
                        status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                        bytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)).coerceAtLeast(0L),
                        total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)).coerceAtLeast(0L),
                        localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)).orEmpty(),
                    )
                }
            }
        }
    }
    val offlineStates = if (tasks.any { it.kind == VideoDownloadTask.KIND_OFFLINE }) {
        VideoOfflineDownloads.states(context).associateBy { it.offlineId }
    } else {
        emptyMap()
    }
    val now = System.currentTimeMillis()
    val updated = tasks.map { task ->
        if (task.kind == VideoDownloadTask.KIND_OFFLINE) {
            val state = offlineStates[task.offlineId]
            when {
                state == null -> task.copy(
                    state = VideoDownloadTask.STATE_FAILED,
                    error = "离线缓存记录不存在；可能已被清理。",
                    updatedAt = now,
                )
                state.state == Download.STATE_COMPLETED -> task.copy(
                    state = VideoDownloadTask.STATE_DONE,
                    bytesDownloaded = state.contentLength.takeIf { it > 0L } ?: state.bytesDownloaded,
                    totalBytes = state.contentLength,
                    localUri = "${VideoOfflineDownloads.SCHEME}${task.offlineId}",
                    error = "",
                    updatedAt = now,
                )
                state.state == Download.STATE_FAILED -> task.copy(
                    state = VideoDownloadTask.STATE_FAILED,
                    bytesDownloaded = state.bytesDownloaded,
                    totalBytes = state.contentLength,
                    error = "离线缓存失败；请检查网络、存储空间、清单是否过期，或是否为直播流。",
                    updatedAt = now,
                )
                state.state == Download.STATE_DOWNLOADING -> task.copy(
                    state = VideoDownloadTask.STATE_RUNNING,
                    bytesDownloaded = state.bytesDownloaded,
                    totalBytes = state.contentLength,
                    updatedAt = now,
                )
                state.state == Download.STATE_STOPPED -> task.copy(
                    state = VideoDownloadTask.STATE_PAUSED,
                    bytesDownloaded = state.bytesDownloaded,
                    totalBytes = state.contentLength,
                    updatedAt = now,
                )
                state.state == Download.STATE_REMOVING -> task.copy(
                    state = VideoDownloadTask.STATE_FAILED,
                    bytesDownloaded = state.bytesDownloaded,
                    totalBytes = state.contentLength,
                    error = "缓存正在移除。",
                    updatedAt = now,
                )
                else -> task.copy(
                    state = VideoDownloadTask.STATE_PENDING,
                    bytesDownloaded = state.bytesDownloaded,
                    totalBytes = state.contentLength,
                    updatedAt = now,
                )
            }
        } else {
            val row = rows[task.downloadId]
            when {
                row == null -> task.copy(
                    state = VideoDownloadTask.STATE_FAILED,
                    error = "系统下载记录不存在；可能已被清理。",
                    updatedAt = now,
                )
                row.status == DownloadManager.STATUS_SUCCESSFUL -> {
                    val uri = runCatching { manager?.getUriForDownloadedFile(task.downloadId)?.toString() }
                        .getOrNull()
                        .orEmpty()
                        .ifBlank { row.localUri }
                    task.copy(
                        state = VideoDownloadTask.STATE_DONE,
                        bytesDownloaded = if (row.total > 0L) row.total else row.bytes,
                        totalBytes = row.total,
                        localUri = uri,
                        error = "",
                        updatedAt = now,
                    )
                }
                row.status == DownloadManager.STATUS_FAILED -> task.copy(
                    state = VideoDownloadTask.STATE_FAILED,
                    bytesDownloaded = row.bytes,
                    totalBytes = row.total,
                    error = "系统下载失败；请检查网络、存储空间或直链是否过期。",
                    updatedAt = now,
                )
                row.status == DownloadManager.STATUS_PAUSED -> task.copy(
                    state = VideoDownloadTask.STATE_PAUSED,
                    bytesDownloaded = row.bytes,
                    totalBytes = row.total,
                    updatedAt = now,
                )
                row.status == DownloadManager.STATUS_RUNNING -> task.copy(
                    state = VideoDownloadTask.STATE_RUNNING,
                    bytesDownloaded = row.bytes,
                    totalBytes = row.total,
                    updatedAt = now,
                )
                else -> task.copy(
                    state = VideoDownloadTask.STATE_PENDING,
                    bytesDownloaded = row.bytes,
                    totalBytes = row.total,
                    updatedAt = now,
                )
            }
        }
    }
    // Speed is a sampled estimate, not a system-wide network counter. The first refresh
    // after enqueue has no previous sample, so it deliberately reports 0 instead of a lie.
    val previousById = tasks.associateBy { it.downloadId }
    val withTransferStats = updated.map { task ->
        val previous = previousById[task.downloadId]
        val elapsedSeconds = previous?.takeIf { it.updatedAt > 0L }?.let {
            ((now - it.updatedAt).coerceAtLeast(0L)) / 1_000.0
        } ?: 0.0
        val deltaBytes = previous?.let {
            (task.bytesDownloaded - it.bytesDownloaded).coerceAtLeast(0L)
        } ?: 0L
        val speed = if (
            task.state == VideoDownloadTask.STATE_RUNNING &&
            elapsedSeconds >= 1.0 &&
            deltaBytes > 0L
        ) {
            (deltaBytes / elapsedSeconds).toLong().coerceAtLeast(0L)
        } else {
            0L
        }
        val remainingBytes = (task.totalBytes - task.bytesDownloaded).coerceAtLeast(0L)
        val eta = if (speed > 0L && remainingBytes > 0L) {
            (remainingBytes / speed).coerceAtLeast(0L)
        } else {
            0L
        }
        task.copy(bytesPerSecond = speed, etaSeconds = eta)
    }
    VideoDownloadStore.save(context, withTransferStats)
    val imported = mutableListOf<VideoEntry>()
    withTransferStats.filter { it.state == VideoDownloadTask.STATE_DONE && it.localUri.startsWith("content:") }.forEach { task ->
        val entry = VideoEntry(
            id = "download:${task.downloadId}",
            title = task.title,
            url = task.localUri,
            description = "离线下载 · ${task.relativePath}".take(900),
            local = true,
            sourceId = "local",
            sourceLabel = "离线下载",
        )
        runCatching { VideoCenterStore.addLocalMedia(context, entry) }.onSuccess { imported += entry }
    }
    val offlineCacheBytes = VideoOfflineDownloads.cacheSizeBytes(context)
    return VideoDownloadRefresh(withTransferStats, imported, offlineCacheBytes)
}

private data class DownloadRow(
    val status: Int,
    val bytes: Long,
    val total: Long,
    val localUri: String,
)

@Composable
internal fun VideoDownloadQueueSection(
    tasks: List<VideoDownloadTask>,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onCancel: (VideoDownloadTask) -> Unit,
    onRemove: (VideoDownloadTask) -> Unit,
    onPlay: (VideoDownloadTask) -> Unit,
    onPauseAll: () -> Unit = {},
    onResumeAll: () -> Unit = {},
    offlineCacheBytes: Long = 0L,
    onClearFinished: () -> Unit = {},
) {
    var detailTask by remember { mutableStateOf<VideoDownloadTask?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(DownloadSort.NEWEST) }
    val context = LocalContext.current
    val active = tasks.count { it.state in setOf(VideoDownloadTask.STATE_PENDING, VideoDownloadTask.STATE_RUNNING, VideoDownloadTask.STATE_PAUSED) }
    val offlineTasks = tasks.filter { it.kind == VideoDownloadTask.KIND_OFFLINE }
    val finishedCount = tasks.count {
        it.state == VideoDownloadTask.STATE_DONE || it.state == VideoDownloadTask.STATE_FAILED
    }
    val orderedTasks = when (sortMode) {
        DownloadSort.NEWEST -> tasks.sortedByDescending { it.createdAt }
        DownloadSort.LARGEST -> tasks.sortedWith(
            compareByDescending<VideoDownloadTask> { it.totalBytes }
                .thenByDescending { it.createdAt }
        )
        DownloadSort.STATUS -> tasks.sortedWith(
            compareBy<VideoDownloadTask> { downloadStatusRank(it) }
                .thenByDescending { it.createdAt }
        )
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(34.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Download, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("离线下载", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (tasks.isEmpty()) "播放页点“下载到本机”后在这里排队"
                        else buildString {
                            append("${tasks.size} 个任务 · ${active} 个进行中")
                            if (offlineTasks.isNotEmpty()) {
                                append(" · 缓存 ${formatDownloadBytes(offlineCacheBytes)}")
                            } else {
                                append(" · 完成后自动加入本地片库")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onRefresh, enabled = !refreshing) {
                    if (refreshing) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                        Text("刷新", Modifier.padding(start = 3.dp))
                    }
                }
            }
            // Media3 1.5.1 只有全局暂停/继续，不提供单任务暂停；按钮必须写“全部”。
            if (offlineTasks.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = onPauseAll,
                        enabled = offlineTasks.any {
                            it.state == VideoDownloadTask.STATE_PENDING ||
                                it.state == VideoDownloadTask.STATE_RUNNING
                        },
                    ) { Text("暂停全部清单") }
                    TextButton(
                        onClick = onResumeAll,
                        enabled = offlineTasks.any { it.state == VideoDownloadTask.STATE_PAUSED },
                    ) { Text("继续全部清单") }
                }
            }
            if (tasks.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiChip(
                        label = "最新",
                        selected = sortMode == DownloadSort.NEWEST,
                        onClick = { sortMode = DownloadSort.NEWEST },
                    )
                    MochiChip(
                        label = "最大",
                        selected = sortMode == DownloadSort.LARGEST,
                        onClick = { sortMode = DownloadSort.LARGEST },
                    )
                    MochiChip(
                        label = "状态",
                        selected = sortMode == DownloadSort.STATUS,
                        onClick = { sortMode = DownloadSort.STATUS },
                    )
                    if (finishedCount > 0) {
                        TextButton(onClick = { showClearConfirm = true }) {
                            Text("清理完成/失败 $finishedCount")
                        }
                    }
                }
            }
            if (tasks.isEmpty()) {
                Text(
                    "支持 MP4、MKV、MOV、WebM、AVI、TS 单文件直链，以及 HLS/DASH 清单；单文件保存到 Download/清风工具箱/video，HLS/DASH 缓存在应用私有空间，可直接在队列播放。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                orderedTasks.take(8).forEach { task ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { detailTask = task },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${if (task.kind == VideoDownloadTask.KIND_OFFLINE) "HLS/DASH 缓存" else "单文件下载"} · ${downloadStateLabel(task.state)} · ${downloadBytesLabel(task)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (task.state == VideoDownloadTask.STATE_FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { detailTask = task }) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = "任务详情",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                when (task.state) {
                                    VideoDownloadTask.STATE_DONE -> Button(
                                        onClick = { onPlay(task) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(15.dp))
                                        Text("播放", Modifier.padding(start = 2.dp))
                                    }
                                    VideoDownloadTask.STATE_FAILED -> TextButton(onClick = { onRemove(task) }) { Text("移除记录") }
                                    else -> TextButton(onClick = { onCancel(task) }) { Text("取消") }
                                }
                                if (task.state == VideoDownloadTask.STATE_DONE) {
                                    TextButton(onClick = { onRemove(task) }) {
                                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            if (task.state == VideoDownloadTask.STATE_RUNNING || task.state == VideoDownloadTask.STATE_PENDING || task.state == VideoDownloadTask.STATE_PAUSED) {
                                val progress = if (task.totalBytes > 0L) (task.bytesDownloaded.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f) else null
                                if (progress != null) {
                                    QfWavyProgress(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth().height(14.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    )
                                } else {
                                    QfWavyLoadingProgress(modifier = Modifier.fillMaxWidth().height(14.dp))
                                }
                            }
                            if (task.error.isNotBlank()) {
                                Text(task.error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            if (task.relativePath.isNotBlank() && task.state == VideoDownloadTask.STATE_DONE) {
                                Text(task.relativePath, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (tasks.size > 8) {
                    Text("另有 ${tasks.size - 8} 个任务；清理旧记录后可在这里查看。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    detailTask?.let { task ->
        AlertDialog(
            onDismissRequest = { detailTask = null },
            title = { Text("离线任务详情") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DownloadDetailLine(
                        "类型",
                        if (task.kind == VideoDownloadTask.KIND_OFFLINE) "HLS/DASH 离线缓存" else "单文件下载",
                    )
                    DownloadDetailLine("状态", downloadStateLabel(task.state))
                    DownloadDetailLine("进度", downloadBytesLabel(task))
                    DownloadDetailLine(
                        "速度",
                        if (task.bytesPerSecond > 0L) "${formatDownloadBytes(task.bytesPerSecond)}/s" else "—",
                    )
                    DownloadDetailLine(
                        "剩余时间",
                        if (task.etaSeconds > 0L) formatEta(task.etaSeconds) else "—",
                    )
                    DownloadDetailLine(
                        "创建时间",
                        if (task.createdAt > 0L) {
                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(task.createdAt))
                        } else {
                            "未知"
                        },
                    )
                    if (task.relativePath.isNotBlank()) {
                        DownloadDetailLine("保存位置", task.relativePath)
                    }
                    if (task.url.isNotBlank()) {
                        DownloadDetailLine("地址", task.url.take(2048), maxLines = 4)
                        TextButton(
                            onClick = {
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                clipboard?.setPrimaryClip(ClipData.newPlainText("视频地址", task.url))
                            },
                        ) { Text("复制地址") }
                    }
                    if (task.error.isNotBlank()) {
                        DownloadDetailLine("错误", task.error, isError = true)
                    }
                    if (task.state == VideoDownloadTask.STATE_DONE) {
                        TextButton(
                            onClick = {
                                onRemove(task)
                                detailTask = null
                            },
                        ) { Text("移除缓存记录") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detailTask = null }) { Text("关闭") }
            },
            dismissButton = {
                when (task.state) {
                    VideoDownloadTask.STATE_DONE -> Button(
                        onClick = {
                            onPlay(task)
                            detailTask = null
                        },
                        shape = RoundedCornerShape(10.dp),
                    ) { Text("播放") }
                    VideoDownloadTask.STATE_FAILED -> TextButton(
                        onClick = {
                            onRemove(task)
                            detailTask = null
                        },
                    ) { Text("移除记录") }
                    else -> TextButton(
                        onClick = {
                            onCancel(task)
                            detailTask = null
                        },
                    ) { Text("取消任务") }
                }
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清理已完成/失败任务？") },
            text = {
                Text(
                    "将移除 $finishedCount 条记录。HLS/DASH 缓存会被删除；单文件不会删除 Download/清风工具箱/video 中的文件。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearFinished()
                    },
                ) { Text("清理") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun DownloadDetailLine(
    label: String,
    value: String,
    isError: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            modifier = Modifier.width(64.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private enum class DownloadSort { NEWEST, LARGEST, STATUS }

private fun downloadStatusRank(task: VideoDownloadTask): Int = when (task.state) {
    VideoDownloadTask.STATE_RUNNING -> 0
    VideoDownloadTask.STATE_PENDING -> 1
    VideoDownloadTask.STATE_PAUSED -> 2
    VideoDownloadTask.STATE_FAILED -> 3
    VideoDownloadTask.STATE_DONE -> 4
    else -> 5
}

private fun downloadStateLabel(state: String): String = when (state) {
    VideoDownloadTask.STATE_PENDING -> "排队中"
    VideoDownloadTask.STATE_RUNNING -> "下载中"
    VideoDownloadTask.STATE_PAUSED -> "已暂停"
    VideoDownloadTask.STATE_DONE -> "已离线"
    VideoDownloadTask.STATE_FAILED -> "失败"
    else -> "未知"
}

private fun downloadBytesLabel(task: VideoDownloadTask): String {
    val transfer = buildList {
        if (task.bytesPerSecond > 0L) add("${formatDownloadBytes(task.bytesPerSecond)}/s")
        if (task.etaSeconds > 0L) add("剩余 ${formatEta(task.etaSeconds)}")
    }.joinToString(" · ")
    val base = if (task.totalBytes > 0L) {
        val percent = (task.bytesDownloaded.toFloat() / task.totalBytes.toFloat() * 100f).toInt().coerceIn(0, 100)
        "$percent% · ${formatDownloadBytes(task.bytesDownloaded)} / ${formatDownloadBytes(task.totalBytes)}"
    } else if (task.bytesDownloaded > 0L) {
        formatDownloadBytes(task.bytesDownloaded)
    } else if (task.kind == VideoDownloadTask.KIND_OFFLINE) {
        "等待缓存服务"
    } else {
        "等待系统下载器"
    }
    return if (transfer.isBlank()) base else "$base · $transfer"
}

private fun formatEta(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    if (safe < 60L) return "${safe} 秒"
    val minutes = safe / 60L
    if (minutes < 60L) return "${minutes} 分 ${safe % 60L} 秒"
    val hours = minutes / 60L
    return "${hours} 小时 ${minutes % 60L} 分"
}

private fun formatDownloadBytes(value: Long): String {
    if (value < 1024L) return "$value B"
    val kb = value / 1024.0
    if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(java.util.Locale.US, "%.1f MB", mb)
    return String.format(java.util.Locale.US, "%.2f GB", mb / 1024.0)
}
