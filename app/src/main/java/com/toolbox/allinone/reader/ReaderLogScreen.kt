package com.toolbox.allinone.reader

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiTextField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 运行日志页：全屏展示 ReaderLog 中的书源运行日志。
 * 顶部：返回 + 标题 + 清空/复制/导出；
 * 中部：级别过滤 chips + 标签/关键词搜索；
 * 列表：新→旧，实时刷新；点击任意条目可复制该条完整日志。
 */
@Composable
fun ReaderLogScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    var filter by remember { mutableStateOf<ReaderLog.Level?>(null) }
    var query by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf(ReaderLog.entries()) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val written = runCatching {
                context.contentResolver.openOutputStream(uri, "w")?.use { out ->
                    out.write(ReaderLog.exportText().toByteArray(Charsets.UTF_8))
                } ?: error("无法打开目标文件")
            }
            Toast.makeText(
                context,
                if (written.isSuccess) "已导出 ${entries.size} 条日志" else "导出失败：${written.exceptionOrNull()?.message ?: "无法写入"}",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        entries = ReaderLog.entries()
        // 订阅新日志实时追加（自动保持倒序）
        val unsubscribe = ReaderLog.subscribe { newEntry ->
            entries = (listOf(newEntry) + entries).take(ReaderLog.MAX_ENTRIES)
        }
        try {
            kotlinx.coroutines.delay(Long.MAX_VALUE)
        } finally {
            unsubscribe()
        }
    }

    val filterOptions = listOf<ReaderLog.Level?>(null, ReaderLog.Level.DEBUG, ReaderLog.Level.INFO, ReaderLog.Level.WARN, ReaderLog.Level.ERROR)
    val keyword = query.trim()
    val filtered = remember(entries, filter, keyword) {
        entries.filter { entry ->
            (filter == null || entry.level == filter) &&
                (keyword.isBlank() || entry.tag.contains(keyword, true) || entry.message.contains(keyword, true))
        }
    }
    val errorCount = entries.count { it.level == ReaderLog.Level.ERROR }
    val warnCount = entries.count { it.level == ReaderLog.Level.WARN }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空全部日志？") },
            text = { Text("将清空当前 ${entries.size} 条运行日志，并同时删除本机持久化的日志文件；此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    ReaderLog.clear()
                    entries = emptyList()
                    showClearConfirm = false
                }) { Text("清空", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("取消") } },
        )
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("运行日志", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${entries.size} 条 · 错误 $errorCount · 警告 $warnCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { showClearConfirm = true }, enabled = entries.isNotEmpty()) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "清空",
                        tint = if (entries.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    )
                }
                IconButton(onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(ReaderLog.exportText()))
                    Toast.makeText(context, "已复制全部日志", Toast.LENGTH_SHORT).show()
                }, enabled = entries.isNotEmpty()) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "复制全部")
                }
                IconButton(onClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                    exportLauncher.launch("reader-log-$stamp.txt")
                }, enabled = entries.isNotEmpty()) {
                    Icon(Icons.Default.SaveAlt, contentDescription = "导出日志文件")
                }
            }

            // 级别过滤 chips + 搜索框
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MochiTextField(
                    value = query,
                    onValueChange = { query = it.take(60) },
                    modifier = Modifier.weight(1f),
                    placeholder = "搜索标签或日志内容",
                    singleLine = true,
                )
                if (query.isNotBlank()) {
                    TextButton(onClick = { query = "" }) { Text("清除") }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                filterOptions.forEach { level ->
                    val selected = filter == level
                    Surface(
                        onClick = { filter = level },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    ) {
                        Text(
                            when (level) {
                                null -> "全部"
                                ReaderLog.Level.DEBUG -> "D 调试"
                                ReaderLog.Level.INFO -> "I 信息"
                                ReaderLog.Level.WARN -> "W 警告"
                                ReaderLog.Level.ERROR -> "E 错误"
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (entries.isNotEmpty() && (keyword.isNotBlank() || filter != null)) {
                Text(
                    "筛选结果 ${filtered.size} / ${entries.size} 条（点击日志条目可复制单条）",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Spacer(Modifier.height(6.dp))
            }

            if (filtered.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        if (entries.isEmpty()) "暂无日志" else "没有匹配的日志",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (entries.isEmpty()) "去搜索一本书、导入书源或打开发现页后，这里会出现完整执行过程。"
                        else "换一个关键词，或把级别切回「全部」试试。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { "${it.timeMillis}-${it.hashCode()}" }) { entry ->
                        val color = when (entry.level) {
                            ReaderLog.Level.ERROR -> MaterialTheme.colorScheme.error
                            ReaderLog.Level.WARN -> MaterialTheme.colorScheme.tertiary
                            ReaderLog.Level.DEBUG -> MaterialTheme.colorScheme.onSurfaceVariant
                            ReaderLog.Level.INFO -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            onClick = {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(entry.lineText()))
                                Toast.makeText(context, "已复制该条日志", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.24f)),
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "${entry.timeText} ${entry.level.tag}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        entry.tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Text(
                                    entry.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
