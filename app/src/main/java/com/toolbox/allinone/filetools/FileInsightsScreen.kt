package com.toolbox.allinone.filetools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Close
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.documentfile.provider.DocumentFile
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.material3.MochiMaterialTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private data class ScannedFile(val name: String, val uri: android.net.Uri, val size: Long, val digest: String?)
private data class FileScanResult(
    val files: List<ScannedFile>,
    val duplicateGroups: List<List<ScannedFile>>,
    val totalBytes: Long,
    val skippedHashFiles: Int,
    val reachedFileLimit: Boolean,
)
private const val MAX_SCANNED_FILES = 5_000
private const val MAX_HASHED_FILE_BYTES = 128L * 1024 * 1024
private const val MAX_TOTAL_HASH_BYTES = 512L * 1024 * 1024

@Composable
fun FileInsightsScreen(navController: NavController) {
    MochiMaterialTheme(useMochiControls = true) { FileInsightsScreenContent(navController) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileInsightsScreenContent(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf("选择一个文件夹开始分析") }
    var files by remember { mutableStateOf<List<ScannedFile>>(emptyList()) }
    var duplicateGroups by remember { mutableStateOf<List<List<ScannedFile>>>(emptyList()) }
    var largest by remember { mutableStateOf<List<ScannedFile>>(emptyList()) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var totalBytes by remember { mutableStateOf(0L) }
    var skippedHashFiles by remember { mutableIntStateOf(0) }
    var scanGeneration by remember { mutableIntStateOf(0) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        scanJob?.cancel()
        scanGeneration++
        val generation = scanGeneration
        scanning = true
        summary = "正在扫描所选文件夹…"
        scanJob = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { scanTree(context, uri) }
                files = result.files
                duplicateGroups = result.duplicateGroups
                largest = result.files.sortedByDescending { it.size }.take(20)
                totalBytes = result.totalBytes
                skippedHashFiles = result.skippedHashFiles
                summary = buildString {
                    append("扫描 ${result.files.size} 个文件 · 总计 ${formatBytes(result.totalBytes)} · 发现 ${result.duplicateGroups.size} 组重复文件")
                    if (result.reachedFileLimit) append(" · 已达到 ${MAX_SCANNED_FILES} 个文件的扫描上限")
                    if (result.skippedHashFiles > 0) append(" · ${result.skippedHashFiles} 个大文件/超预算文件未参与重复校验")
                }
            } catch (cancelled: CancellationException) {
                if (generation == scanGeneration) summary = "扫描已取消；已展示上一轮完整结果。"
                throw cancelled
            } catch (error: Exception) {
                if (generation == scanGeneration) summary = "扫描失败：${error.message ?: "无法读取所选目录"}"
            } finally {
                if (generation == scanGeneration) scanning = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("文件分析") },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    if (scanning) IconButton(onClick = { scanGeneration++; scanJob?.cancel(); scanning = false; summary = "扫描已取消" }) { Icon(Icons.Default.Close, "取消扫描") }
                    IconButton(onClick = { launcher.launch(null) }) { Icon(Icons.Default.Refresh, "重新选择") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Analytics, null, tint = MaterialTheme.colorScheme.primary)
                            Text("本地文件分析", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
                        }
                        Text("只分析你主动选择的文件夹，不扫描未授权位置；不会上传文件内容。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { launcher.launch(null) }, modifier = Modifier.fillMaxWidth(), enabled = !scanning) {
                            Icon(Icons.Default.FolderOpen, null)
                            Text(if (scanning) "正在分析" else "选择文件夹")
                        }
                        if (scanning) CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                        Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (files.isNotEmpty()) {
                            Text("文件 ${files.size} 个 · 总大小 ${formatBytes(totalBytes)} · 已找到重复组 ${duplicateGroups.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            if (largest.isNotEmpty()) {
                item { Text("最大文件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(largest, key = { it.uri.toString() }) { file ->
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(file.name, maxLines = 2)
                                Text(formatBytes(file.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("可分析", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            if (skippedHashFiles > 0) {
                item {
                    Text("重复校验说明：为避免长时间占用存储设备，单个超过 128 MiB 或累计超过 512 MiB 的候选文件会跳过 SHA-256 校验。它们仍计入文件数量和总大小，但可能导致重复文件结果不完整。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (duplicateGroups.isNotEmpty()) {
                item { Text("重复文件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(duplicateGroups, key = { group -> group.joinToString { it.uri.toString() } }) { group ->
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("重复 ${group.size} 个 · ${formatBytes(group.first().size)}", fontWeight = FontWeight.SemiBold)
                            group.take(4).forEach { Text(it.name, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { launcher.launch(null) }, modifier = Modifier.fillMaxWidth(), enabled = !scanning) { Text("重新分析其他文件夹") }
            }
        }
    }
}

private suspend fun scanTree(context: android.content.Context, treeUri: android.net.Uri): FileScanResult {
    val root = DocumentFile.fromTreeUri(context, treeUri)
        ?: return FileScanResult(emptyList(), emptyList(), 0L, 0, false)
    val output = ArrayList<ScannedFile>(512)
    val queue = ArrayDeque<DocumentFile>()
    queue.add(root)
    var reachedFileLimit = false
    while (queue.isNotEmpty()) {
        currentCoroutineContext().ensureActive()
        val current = queue.removeFirst()
        for (child in current.listFiles()) {
            currentCoroutineContext().ensureActive()
            if (child.isDirectory) queue.addLast(child)
            else if (child.isFile) output += ScannedFile(child.name ?: "未命名文件", child.uri, child.length().coerceAtLeast(0L), null)
            if (output.size >= MAX_SCANNED_FILES) {
                reachedFileLimit = true
                break
            }
        }
        if (output.size >= MAX_SCANNED_FILES) break
    }

    val totalBytes = output.sumOf { it.size.coerceAtLeast(0L) }
    val sizeGroups = output.filter { it.size > 0L }.groupBy { it.size }.values.filter { it.size > 1 }
    val duplicateGroups = ArrayList<List<ScannedFile>>()
    var hashedBytes = 0L
    var skippedHashFiles = 0
    for (group in sizeGroups) {
        currentCoroutineContext().ensureActive()
        val byDigest = LinkedHashMap<String, MutableList<ScannedFile>>()
        group.forEach candidateLoop@ { file ->
            currentCoroutineContext().ensureActive()
            if (file.size > MAX_HASHED_FILE_BYTES || hashedBytes + file.size > MAX_TOTAL_HASH_BYTES) {
                skippedHashFiles++
                return@candidateLoop
            }
            val digest = hashUri(context, file) ?: return@candidateLoop
            hashedBytes += file.size
            byDigest.getOrPut(digest) { ArrayList() }.add(file.copy(digest = digest))
        }
        duplicateGroups += byDigest.values.filter { it.size > 1 }
    }
    return FileScanResult(
        files = output,
        duplicateGroups = duplicateGroups,
        totalBytes = totalBytes,
        skippedHashFiles = skippedHashFiles,
        reachedFileLimit = reachedFileLimit,
    )
}

private suspend fun hashUri(context: android.content.Context, file: ScannedFile): String? {
    return try {
        val digest = MessageDigest.getInstance("SHA-256")
        val stream = context.contentResolver.openInputStream(file.uri) ?: return null
        stream.use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "${bytes} B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
    else -> "%.1f GB".format(bytes.toDouble() / (1024 * 1024 * 1024))
}
