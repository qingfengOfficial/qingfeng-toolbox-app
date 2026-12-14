package com.toolbox.allinone.reader

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * 运行日志页：全屏展示 ReaderLog 环形缓冲中的书源运行日志。
 * 顶部：返回 + 标题 + 清空/复制；
 * 中部：级别过滤 chips（全部/D/I/W/E）；
 * 列表：新→旧，实时刷新（订阅 ReaderLog）。
 */
@Composable
fun ReaderLogScreen(onClose: () -> Unit) {
    var filter by remember { mutableStateOf<ReaderLog.Level?>(null) }
    var entries by remember { mutableStateOf(ReaderLog.entries(filter)) }
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(filter) {
        entries = ReaderLog.entries(filter)
        // 订阅新日志实时追加（自动保持倒序）
        val unsubscribe = ReaderLog.subscribe { newEntry ->
            if (filter == null || newEntry.level == filter) {
                entries = listOf(newEntry) + entries
            }
        }
        try {
            // 保持订阅直到页面销毁
            kotlinx.coroutines.delay(Long.MAX_VALUE)
        } finally {
            unsubscribe()
        }
    }

    val filterOptions = listOf<ReaderLog.Level?>(null, ReaderLog.Level.DEBUG, ReaderLog.Level.INFO, ReaderLog.Level.WARN, ReaderLog.Level.ERROR)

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
                        "${entries.size} 条 · 搜索/导入/网络/JS 全程留痕",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = {
                    ReaderLog.clear()
                    entries = emptyList()
                }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "清空", tint = MaterialTheme.colorScheme.error)
                }
                IconButton(onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(ReaderLog.exportText()))
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "复制")
                }
            }

            // 级别过滤 chips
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
                                ReaderLog.Level.DEBUG -> "D"
                                ReaderLog.Level.INFO -> "I"
                                ReaderLog.Level.WARN -> "W"
                                ReaderLog.Level.ERROR -> "E"
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            if (entries.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("暂无日志", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "去搜索一本书、导入书源或打开发现页后，这里会出现完整执行过程。",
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
                    items(entries, key = { "${it.timeMillis}-${it.hashCode()}" }) { entry ->
                        val color = when (entry.level) {
                            ReaderLog.Level.ERROR -> MaterialTheme.colorScheme.error
                            ReaderLog.Level.WARN -> MaterialTheme.colorScheme.tertiary
                            ReaderLog.Level.DEBUG -> MaterialTheme.colorScheme.onSurfaceVariant
                            ReaderLog.Level.INFO -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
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