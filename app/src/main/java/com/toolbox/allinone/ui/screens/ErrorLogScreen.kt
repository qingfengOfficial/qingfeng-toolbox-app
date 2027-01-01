package com.toolbox.allinone.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.core.AppLogger
import com.toolbox.allinone.feel.HoldToConfirmButton
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.QfShape
import com.toolbox.allinone.ui.theme.QfLoadingPanel
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.qfClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField




private data class DiagnosticLogEntry(
    val file: File,
    val name: String,
    val preview: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val errorCount: Int,
    val warnCount: Int,
    val isCrash: Boolean,
)

private const val PREVIEW_MAX_CHARS = 120_000

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ErrorLogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var entries by remember { mutableStateOf<List<DiagnosticLogEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("全部") }
    var selected by remember { mutableStateOf<DiagnosticLogEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<DiagnosticLogEntry?>(null) }
    var showClear by remember { mutableStateOf(false) }

    fun notify(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun reload() {
        scope.launch {
            loading = true
            entries = withContext(Dispatchers.IO) { loadLogEntries(context) }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        entries = withContext(Dispatchers.IO) { loadLogEntries(context) }
        loading = false
    }

    val exportAll = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        val text = buildString {
                            append(AppLogger.header()).append("\n\n")
                            entries.forEach { entry ->
                                append("===== ").append(entry.name).append(" =====\n")
                                append(AppLogger.read(entry.file)).append("\n")
                            }
                        }
                        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } ?: error("无法创建导出文件")
                    }
                }
                if (result.isSuccess) notify("诊断日志已导出") else notify("导出失败：${result.exceptionOrNull()?.message ?: "未知错误"}")
            }
        }
    }

    val totalErrors = entries.sumOf { it.errorCount }
    val totalWarns = entries.sumOf { it.warnCount }
    val filtered = remember(entries, query, filter) {
        val keyword = query.trim().lowercase(Locale.getDefault())
        entries.filter { entry ->
            val matchesType = when (filter) {
                "崩溃" -> entry.isCrash
                "含错误" -> entry.errorCount > 0
                "含警告" -> entry.warnCount > 0
                else -> true
            }
            val matchesQuery = keyword.isEmpty() ||
                entry.name.lowercase(Locale.getDefault()).contains(keyword) ||
                entry.preview.lowercase(Locale.getDefault()).contains(keyword)
            matchesType && matchesQuery
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除该日志？") },
            text = { Text("将删除「${entry.name}」，不影响应用其他功能。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val removed = runCatching { entry.file.delete() }.getOrDefault(false)
                        entries = entries.filterNot { it.file.absolutePath == entry.file.absolutePath }
                        pendingDelete = null
                        notify(if (removed) "已删除日志" else "删除失败，文件可能已不存在")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } }
        )
    }

    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text("清空诊断日志？") },
            text = { Text("清空后无法恢复，但不会影响应用功能。") },
            dismissButton = { TextButton(onClick = { showClear = false }) { Text("取消") } },
            confirmButton = {
                HoldToConfirmButton(
                    label = "按住清空",
                    modifier = Modifier.fillMaxWidth(),
                    onConfirm = {
                        val ok = AppLogger.clear(context)
                        entries = emptyList()
                        selected = null
                        showClear = false
                        notify(if (ok) "诊断日志已清空" else "清空失败")
                    },
                )
            }
        )
    }

    selected?.let { entry ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "约 ${formatSize(entry.sizeBytes)} · ${formatLogTime(entry.modifiedAt)}" +
                                if (entry.errorCount + entry.warnCount > 0) " · 错误 ${entry.errorCount} / 警告 ${entry.warnCount}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            scope.launch {
                                val fullText = withContext(Dispatchers.IO) { AppLogger.read(entry.file) }
                                clipboard.setText(AnnotatedString(fullText))
                                notify("已复制全部日志内容")
                            }
                        }) { Icon(Icons.Default.ContentCopy, "复制") }
                        IconButton(onClick = {
                            scope.launch {
                                val fullText = withContext(Dispatchers.IO) { AppLogger.read(entry.file) }
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, entry.name)
                                    putExtra(Intent.EXTRA_TEXT, fullText)
                                }
                                runCatching { context.startActivity(Intent.createChooser(send, "分享日志")) }
                                    .onFailure { notify("无法打开分享面板") }
                            }
                        }) { Icon(Icons.Default.Share, "分享") }
                    }
                    HorizontalDivider()
                    SelectionContainer {
                        Text(
                            entry.preview.ifBlank { "（空日志）" },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState())
                        )
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = { pendingDelete = entry; selected = null },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("删除") }
                    TextButton(onClick = { selected = null }) { Text("关闭") }
                }
            }
        )
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            QfTopAppBarBack(
                onBack = onBack,
                title = "错误与诊断日志",
                subtitle = if (entries.isEmpty()) "日志仅保存在本机" else "${entries.size} 个日志 · 错误 $totalErrors · 警告 $totalWarns",
                actions = {
                    IconButton(onClick = { reload() }) { Icon(Icons.Default.Refresh, "刷新") }
                    IconButton(onClick = { exportAll.launch("qingfeng-diagnostics.txt") }, enabled = entries.isNotEmpty()) { Icon(Icons.Default.FileUpload, "导出全部") }
                    IconButton(onClick = { showClear = true }, enabled = entries.isNotEmpty()) { Icon(Icons.Default.DeleteSweep, "清空") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (entries.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DiagnosticStatTile("日志", entries.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    DiagnosticStatTile("崩溃", entries.count { it.isCrash }.toString(), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    DiagnosticStatTile("错误", totalErrors.toString(), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    DiagnosticStatTile("警告", totalWarns.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                }
                MochiTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp),
                    placeholder = "搜索文件名或日志内容",
                    singleLine = true,
                    leading = { Icon(Icons.Default.Search, null) },
                    trailing = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "清空搜索") }
                        }
                    },
                    clearButton = false,
                    shape = QfShape.capsule,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val filters = listOf(
                        "全部" to entries.size,
                        "崩溃" to entries.count { it.isCrash },
                        "含错误" to entries.count { it.errorCount > 0 },
                        "含警告" to entries.count { it.warnCount > 0 }
                    )
                    filters.forEach { (label, count) ->
                        MochiChip(
                            label = "$label $count",
                            selected = filter == label,
                            onClick = { filter = label },
                        )
                    }
                }
            }

            when {
                loading -> QfLoadingPanel(message = "正在读取本机日志…", modifier = Modifier.padding(16.dp))
                entries.isEmpty() -> QfEmptyPanel(
                    title = "暂无日志",
                    message = "发生闪退或异常后重新打开应用，诊断信息会出现在这里；日志仅保存在本机。",
                    icon = Icons.Default.WarningAmber,
                    modifier = Modifier.padding(16.dp)
                )
                filtered.isEmpty() -> QfEmptyPanel(
                    title = "没有匹配的日志",
                    message = "换个关键词，或切换类型筛选后再试。",
                    icon = Icons.Default.Search,
                    actionLabel = "清空筛选",
                    onAction = { query = ""; filter = "全部" },
                    modifier = Modifier.padding(16.dp)
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    item {
                        Text(
                            "这里记录天气、闹钟、备忘录及全局未捕获异常。日志只保存在本机，不会上传；搜索支持文件名和内容预览。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    items(filtered, key = { it.file.absolutePath }) { entry ->
                        MochiListCard(
                            Modifier.fillMaxWidth().animateItem().qfClickable { selected = entry }
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.WarningAmber,
                                        null,
                                        tint = if (entry.isCrash || entry.errorCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        entry.name,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                                    )
                                    if (entry.isCrash) {
                                        LogBadge("崩溃", MaterialTheme.colorScheme.error)
                                    } else if (entry.errorCount > 0) {
                                        LogBadge("错误 ${entry.errorCount}", MaterialTheme.colorScheme.error)
                                    } else if (entry.warnCount > 0) {
                                        LogBadge("警告 ${entry.warnCount}", MaterialTheme.colorScheme.tertiary)
                                    }
                                }
                                Text(
                                    "约 ${formatSize(entry.sizeBytes)} · 修改于 ${formatLogTime(entry.modifiedAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val snippet = entry.preview.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
                                if (snippet.isNotEmpty()) {
                                    Text(
                                        snippet,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticStatTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = QfShape.medium,
        color = accent.copy(alpha = 0.10f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LogBadge(text: String, color: androidx.compose.ui.graphics.Color) {
    Surface(shape = QfShape.capsule, color = color.copy(alpha = 0.12f)) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

private fun loadLogEntries(context: Context): List<DiagnosticLogEntry> {
    return AppLogger.list(context).map { file ->
        val full = AppLogger.read(file)
        var errors = 0
        var warns = 0
        full.lineSequence().forEach { line ->
            val upper = line.uppercase(Locale.ROOT)
            if (upper.contains(" E/") || upper.contains("ERROR") || upper.contains("EXCEPTION") || upper.contains("FATAL")) errors++
            if (upper.contains(" W/") || upper.contains("WARN")) warns++
        }
        val preview = if (full.length > PREVIEW_MAX_CHARS) {
            full.take(PREVIEW_MAX_CHARS) + "\n…（预览已截断，复制或分享会读取完整日志）"
        } else {
            full
        }
        DiagnosticLogEntry(
            file = file,
            name = file.name,
            preview = preview,
            sizeBytes = file.length(),
            modifiedAt = file.lastModified(),
            errorCount = errors,
            warnCount = warns,
            isCrash = file.name.startsWith("crash-"),
        )
    }.sortedWith(compareByDescending<DiagnosticLogEntry> { it.isCrash }.thenByDescending { it.modifiedAt })
}

private fun formatSize(bytes: Long): String =
    if (bytes < 1024) "$bytes B" else String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)

private fun formatLogTime(ms: Long): String =
    if (ms <= 0L) "未知时间" else SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))