package com.toolbox.allinone.media

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.concurrent.TimeUnit

/**
 * Home-level summary of configured video interfaces. It deliberately exposes only the
 * sanitized host/path and the latest local health check; endpoint query parameters and
 * request headers are never rendered here.
 */
@Composable
internal fun VideoApiHomeCard(
    sources: List<VideoApiSource>,
    statuses: List<VideoCenterStore.SourceStatus>,
    selectedSourceId: String,
    testingSourceId: String?,
    onManage: () -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
    onBulkImport: () -> Unit,
    onUse: (VideoApiSource) -> Unit,
    onTest: (VideoApiSource) -> Unit,
    onInfo: (VideoApiSource) -> Unit,
) {
    val active = sources.firstOrNull { it.id == selectedSourceId } ?: sources.firstOrNull()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.SettingsEthernet, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(21.dp))
                    }
                }
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("视频接口", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (sources.isEmpty()) "还没有配置接口"
                        else "${sources.size} 个接口 · 默认 ${active?.name.orEmpty()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onManage) { Text("管理") }
            }

            if (sources.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(17.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("添加后可在这里看到接口地址、类型和最近测试状态。", style = MaterialTheme.typography.bodyMedium)
                        Text("支持普通 JSON 目录、CMS V10，以及静态 HTML/CSS 规则源（不执行网页脚本）。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("导入视频源支持在线地址、本地 .py / .json / .zip 文件与直接粘贴，和音乐音源导入一致；内置接口模板可在导入面板中一键填入。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onAdd, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(13.dp)) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(5.dp)); Text("添加接口")
                    }
                    OutlinedButton(onClick = onBulkImport, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(13.dp)) { Text("导入视频源") }
                }
                TextButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("本地文件导入（.py / .json / .zip）") }
            } else {
                sources.take(3).forEach { source ->
                    val status = statuses.firstOrNull { it.sourceId == source.id }
                    val testing = testingSourceId == source.id
                    Surface(
                        onClick = { onUse(source) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(17.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f), modifier = Modifier.size(36.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(19.dp))
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(source.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    ApiPill(when (source.kind) { "CMS" -> "CMS"; "HTML" -> "HTML"; else -> "JSON" })
                                    if (source.id == active?.id) ApiPill("默认", primary = true)
                                }
                                Text(sourceEndpointLabel(source.endpoint), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Box(Modifier.size(6.dp).background(statusColor(status, testing), CircleShape))
                                    Text(statusLabel(status, testing), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (testing) {
                                CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.dp)
                            } else {
                                TextButton(onClick = { onTest(source) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text("测试") }
                            }
                            IconButton(onClick = { onInfo(source) }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Default.Info, contentDescription = "接口信息", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (sources.size > 3) Text("另有 ${sources.size - 3} 个接口，在「接口管理」中查看。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("状态仅保存在本机；接口内容由你自行确认授权。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = onBulkImport, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 3.dp)) { Text("导入") }
                    TextButton(onClick = onAdd, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 3.dp)) { Text("添加") }
                }
            }
        }
    }
}

@Composable
internal fun VideoApiInfoDialog(
    source: VideoApiSource,
    status: VideoCenterStore.SourceStatus?,
    onDismiss: () -> Unit,
    onUse: () -> Unit,
    onTest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("接口信息") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(source.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ApiPill(
                        when (source.kind) {
                            "CMS" -> "CMS V10"
                            "HTML" -> "HTML 规则源"
                            else -> "JSON 目录"
                        },
                        primary = true,
                    )
                    ApiPill(if (source.kind == "HTML") "GET" else source.method.uppercase())
                }
                InfoLine("接口地址", sourceEndpointLabel(source.endpoint))
                if (source.kind == "CMS") {
                    InfoLine("请求结构", "GET  ?ac=videolist&wd={关键词}&pg={页码}")
                    InfoLine("解析字段", "vod_name · vod_pic · vod_play_url · vod_content")
                } else if (source.kind == "HTML") {
                    InfoLine("请求结构", "GET  静态 HTML · {keyword} / {page} 占位符")
                    InfoLine("列表规则", source.htmlItemSelector.ifBlank { "未设置" })
                    InfoLine("字段规则", "标题 ${source.htmlTitleSelector} · 链接 ${source.htmlLinkSelector.ifBlank { "条目本身" }} · 封面 ${source.htmlCoverSelector.ifBlank { "无" }}")
                    InfoLine("选集规则", source.htmlEpisodeSelector.ifBlank { "按单条直链处理" })
                } else {
                    InfoLine("请求结构", "${source.method.uppercase()}  ${sourceEndpointLabel(source.endpoint)}")
                    InfoLine("列表路径", source.listPath.ifBlank { "根数组" })
                    InfoLine("字段映射", "标题 ${source.titlePath} · 地址 ${source.urlPath} · 封面 ${source.coverPath.ifBlank { "无" }}")
                }
                InfoLine(
                    "最近测试",
                    when {
                        status == null -> "尚未测试"
                        status.ok -> "可用 · ${status.itemCount} 条${if (status.latencyMs > 0) " · ${status.latencyMs}ms" else ""} · ${relativeTime(status.checkedAt)}"
                        else -> "失败 · ${relativeTime(status.checkedAt)}${if (status.failureStreak > 0) " · 连续 ${status.failureStreak} 次" else ""}${if (status.message.isNotBlank()) " · ${status.message.take(100)}" else ""}"
                    },
                )
                Text("只展示脱敏后的主机和路径；请求头、查询参数不会在首页明文展示。请只添加你有权访问的接口。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onTest) { Text("测试") }
                Button(onClick = onUse, shape = RoundedCornerShape(12.dp)) { Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("去搜索") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Text(value.ifBlank { "未设置" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ApiPill(text: String, primary: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (primary) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun statusColor(status: VideoCenterStore.SourceStatus?, testing: Boolean): Color = when {
    testing -> Color(0xFF6C7AFF)
    status == null -> Color(0xFF9A9AA5)
    status.ok -> Color(0xFF2E9D63)
    else -> Color(0xFFD84B4B)
}

private fun statusLabel(status: VideoCenterStore.SourceStatus?, testing: Boolean): String = when {
    testing -> "正在测试…"
    status == null -> "尚未测试"
    status.ok -> "可用 · ${status.itemCount} 条${if (status.latencyMs > 0) " · ${status.latencyMs}ms" else ""} · ${relativeTime(status.checkedAt)}"
    else -> "不可用${if (status.failureStreak > 0) " · 连续 ${status.failureStreak} 次" else ""} · ${relativeTime(status.checkedAt)}"
}

private fun relativeTime(timestamp: Long): String {
    if (timestamp <= 0L) return "未知时间"
    val delta = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
    return when {
        delta < 60_000L -> "刚刚"
        delta < 3_600_000L -> "${TimeUnit.MILLISECONDS.toMinutes(delta)} 分钟前"
        delta < 86_400_000L -> "${TimeUnit.MILLISECONDS.toHours(delta)} 小时前"
        else -> "${TimeUnit.MILLISECONDS.toDays(delta)} 天前"
    }
}
