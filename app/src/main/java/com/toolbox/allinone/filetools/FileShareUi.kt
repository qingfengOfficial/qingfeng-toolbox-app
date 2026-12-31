package com.toolbox.allinone.filetools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UploadFile
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Divider
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfWavyLoadingProgress
import com.toolbox.allinone.ui.theme.QfWavyProgress
import com.toolbox.allinone.ui.theme.qfClickable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip



internal enum class ShareTab { SEND, RECEIVE, HISTORY }

internal enum class HistoryFilter(val label: String) {
    ALL("全部"),
    RECEIVED("已接收"),
    SENT("已发送"),
    FAILED("失败"),
}

internal data class ActiveReceiveProgress(
    val name: String,
    val writtenBytes: Long,
    val totalBytes: Long,
    val startedAtMs: Long,
)

internal fun formatShareBytes(bytes: Long): String {
    if (bytes < 0L) return "大小未知"
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = -1
    do {
        value /= 1024.0
        index++
    } while (value >= 1024 && index < units.lastIndex)
    return String.format(Locale.getDefault(), "%.1f %s", value, units[index])
}

internal fun formatShareTimestamp(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    return runCatching { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp)) }.getOrDefault("")
}

internal fun LanShareService.TransferResult.isSentResult(): Boolean =
    direction == LanShareService.DIRECTION_SENT

internal fun LanShareService.TransferResult.isReceivedResult(): Boolean = !isSentResult()

internal fun LanShareService.TransferResult.resendUri(): String =
    if (isSentResult()) sourceUri else savedUri

internal fun LanShareService.TransferResult.savedLocationLabel(): String {
    val folder = relativeFolder.trim().trim('/')
    return if (folder.isBlank() || isSentResult() || savedUri.isBlank()) "下载/清风工具箱/files/清风快传"
    else "下载/清风工具箱/files/清风快传/$folder"
}

@Composable
internal fun ShareHeroCard(
    host: LanShareService.HostInfo?,
    status: String,
    discovering: Boolean,
    receivedCount: Int,
    peerCount: Int,
    onCopyAddress: () -> Unit,
    onDiscover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.surface)))
    ) {
        Box(
            Modifier
                .size(190.dp)
                .align(Alignment.TopEnd)
                .offset(x = 64.dp, y = (-72).dp)
                .background(Brush.radialGradient(listOf(scheme.primary.copy(alpha = 0.18f), Color.Transparent)), CircleShape)
        )
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.primary.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.22f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.SettingsEthernet, null, tint = scheme.primary, modifier = Modifier.size(26.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("局域网快传", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
                    Text("设备互传 · 无需登录 · 同一 Wi-Fi 即连", style = MaterialTheme.typography.labelMedium, color = scheme.onPrimaryContainer.copy(alpha = 0.70f))
                }
                Surface(shape = RoundedCornerShape(50), color = scheme.surface.copy(alpha = 0.78f)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (host != null) Icons.Default.Lock else Icons.Default.Sync, null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (host != null) "TLS 就绪" else "启动中", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = scheme.surface.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.36f)),
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("本机设备传输地址", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        if (host != null) {
                            Text("${host.address}:${host.port}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("已在局域网广播，附近设备可发现本机", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(7.dp))
                                Text("正在启动设备服务…", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (host != null) {
                        IconButton(onClick = onCopyAddress, modifier = Modifier.size(42.dp)) {
                            Icon(Icons.Default.ContentCopy, "复制本机地址", tint = scheme.primary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroMetric("附近设备", peerCount.toString(), "台", Icons.Default.DevicesOther, Modifier.weight(1f))
                HeroMetric("已接收", receivedCount.toString(), "项", Icons.Default.DownloadDone, Modifier.weight(1f))
                HeroMetric("传输通道", "TLS", "加密", Icons.Default.Lock, Modifier.weight(1f))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(if (discovering) scheme.primary else scheme.onPrimaryContainer.copy(alpha = 0.55f), CircleShape)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    status,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onDiscover,
                    modifier = Modifier.height(38.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("发现设备", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(label: String, value: String, unit: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = scheme.surface.copy(alpha = 0.60f)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                Spacer(Modifier.width(3.dp))
                Text(unit, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
    }
}

@Composable
internal fun ShareProtocolStrip(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    MochiListCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProtocolPill("TLS 1.2/1.3", Icons.Default.Lock, Modifier.weight(1f))
                ProtocolPill("分块校验", Icons.Default.Speed, Modifier.weight(1f))
                ProtocolPill("断点续传", Icons.Default.Sync, Modifier.weight(1f))
            }
            Text(
                "设备发现走 UDP 广播，文件通过独立 TLS 直连传输；接收端逐文件校验 SHA-256 后写入「下载/清风工具箱/files/清风快传」，支持多文件目录结构。",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProtocolPill(label: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = modifier, shape = RoundedCornerShape(14.dp), color = scheme.surfaceVariant.copy(alpha = 0.38f)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
internal fun ShareTabSelector(
    selected: ShareTab,
    sendCount: Int,
    historyCount: Int,
    receiving: Boolean,
    onSelect: (ShareTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tabs = listOf(
        Triple(ShareTab.SEND, "发送", Icons.Default.Send),
        Triple(ShareTab.RECEIVE, "接收", Icons.Default.DownloadDone),
        Triple(ShareTab.HISTORY, "记录", Icons.Default.History),
    )
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tabs.forEach { (tab, label, icon) ->
            val active = tab == selected
            val badge = when (tab) {
                ShareTab.SEND -> sendCount.takeIf { it > 0 }?.toString()
                ShareTab.RECEIVE -> if (receiving) "•" else null
                ShareTab.HISTORY -> historyCount.takeIf { it > 0 }?.toString()
            }
            val contentColor = if (active) scheme.onPrimary else scheme.onSurfaceVariant
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .qfClickable { onSelect(tab) },
                shape = RoundedCornerShape(16.dp),
                color = if (active) scheme.primary else scheme.surface,
                border = BorderStroke(1.dp, if (active) Color.Transparent else scheme.outlineVariant.copy(alpha = 0.50f)),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, null, tint = contentColor, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = contentColor)
                    if (badge != null) {
                        Spacer(Modifier.width(5.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (active) scheme.onPrimary.copy(alpha = 0.18f) else scheme.primary.copy(alpha = 0.12f),
                        ) {
                            Text(
                                badge,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) scheme.onPrimary else scheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ShareSectionCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    MochiListCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShareHaloIcon(icon)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (!subtitle.isNullOrBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
internal fun ShareHaloIcon(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 38.dp) {
    val tint = MaterialTheme.colorScheme.primary
    Surface(modifier = modifier.size(size), shape = CircleShape, color = tint.copy(alpha = 0.11f)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.52f))
        }
    }
}

@Composable
internal fun FileTypeBadge(name: String, mimeType: String = "", size: Dp = 42.dp) {
    val category = classifyBrowserFile(name, false)
    val scheme = MaterialTheme.colorScheme
    val tint = when (category) {
        BrowserFileCategory.IMAGE -> scheme.tertiary
        BrowserFileCategory.VIDEO -> scheme.primary
        BrowserFileCategory.AUDIO -> scheme.secondary
        BrowserFileCategory.ARCHIVE -> scheme.tertiary
        BrowserFileCategory.APK -> scheme.primary
        BrowserFileCategory.DOCUMENT -> scheme.primary
        BrowserFileCategory.CODE -> scheme.secondary
        BrowserFileCategory.FONT -> scheme.secondary
        else -> when {
            mimeType.startsWith("image/") -> scheme.tertiary
            mimeType.startsWith("video/") -> scheme.primary
            mimeType.startsWith("audio/") -> scheme.secondary
            mimeType == "application/pdf" || mimeType.startsWith("text/") -> scheme.primary
            else -> scheme.onSurfaceVariant
        }
    }
    val icon = when (category) {
        BrowserFileCategory.DIRECTORY -> Icons.Default.Folder
        BrowserFileCategory.IMAGE -> Icons.Default.Image
        BrowserFileCategory.VIDEO -> Icons.Default.Movie
        BrowserFileCategory.AUDIO -> Icons.Default.MusicNote
        BrowserFileCategory.ARCHIVE -> Icons.Default.FolderZip
        BrowserFileCategory.APK -> Icons.Default.InstallMobile
        BrowserFileCategory.DOCUMENT -> Icons.Default.Description
        BrowserFileCategory.CODE -> Icons.Default.Code
        BrowserFileCategory.FONT -> Icons.Default.TextFields
        else -> Icons.Default.InsertDriveFile
    }
    Surface(
        modifier = Modifier.size(size),
        shape = RoundedCornerShape(13.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.16f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.48f))
        }
    }
}

@Composable
internal fun ShareSelectedFileRow(
    index: Int,
    name: String,
    size: Long,
    mimeType: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FileTypeBadge(name, mimeType, size = 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(
                "${formatShareBytes(size)} · 第 ${index + 1} 个",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Default.Delete, "移除", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ShareFolderSummaryRow(
    count: Int,
    bytes: Long,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = scheme.primaryContainer.copy(alpha = 0.36f),
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.14f)),
    ) {
        Row(Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(36.dp), shape = RoundedCornerShape(12.dp), color = scheme.primary.copy(alpha = 0.12f)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.FolderZip, null, tint = scheme.primary, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("文件夹内容已加入", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "$count 个文件 · ${formatShareBytes(bytes)} · 保留目录结构",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                Text("移除", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
internal fun ShareEmptyHint(
    title: String,
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = scheme.surfaceVariant.copy(alpha = 0.34f)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(Modifier.size(46.dp), shape = CircleShape, color = scheme.primary.copy(alpha = 0.10f)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(23.dp))
                }
            }
            Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
            Text(message, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun ShareDeviceRow(
    peer: LanShareService.Peer,
    selected: Boolean,
    favorite: Boolean,
    onSelect: () -> Unit,
    onFavorite: () -> Unit,
    onDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).qfClickable(onSelect),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) scheme.primaryContainer.copy(alpha = 0.70f) else scheme.surfaceVariant.copy(alpha = 0.38f),
        border = BorderStroke(1.dp, if (selected) scheme.primary.copy(alpha = 0.42f) else scheme.outlineVariant.copy(alpha = 0.34f)),
    ) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(42.dp), shape = CircleShape, color = scheme.surface) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.DevicesOther, null, tint = scheme.primary, modifier = Modifier.size(21.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(peer.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${peer.address}:${peer.port} · ${peer.deviceModel.ifBlank { peer.deviceType }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, null, tint = scheme.primary, modifier = Modifier.size(11.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("直连 TLS · ${peer.protocol.uppercase(Locale.ROOT)}", style = MaterialTheme.typography.labelSmall, color = scheme.primary, fontWeight = FontWeight.Medium)
                }
            }
            IconButton(onClick = onFavorite, modifier = Modifier.size(40.dp)) {
                Icon(
                    if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                    if (favorite) "取消收藏" else "收藏设备",
                    tint = if (favorite) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onDetail, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Security, "设备信息", tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            if (selected) {
                Icon(Icons.Default.CheckCircle, null, tint = scheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}

@Composable
internal fun ShareHistoryFilterRow(
    selected: HistoryFilter,
    counts: Map<HistoryFilter, Int>,
    onSelect: (HistoryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HistoryFilter.entries.forEach { filter ->
            val count = counts[filter] ?: 0
            MochiChip(
                label = "${filter.label.removePrefix("已")} $count",
                selected = selected == filter,
                onClick = { onSelect(filter) },
            )
        }
    }
}

@Composable
private fun HistoryBadge(item: LanShareService.TransferResult) {
    val scheme = MaterialTheme.colorScheme
    val failed = !item.success
    val sent = item.isSentResult()
    val accent = when {
        failed -> scheme.error
        sent -> scheme.primary
        else -> scheme.tertiary
    }
    val label = when {
        failed && sent -> "发送失败"
        failed -> "接收失败"
        sent -> "已发送"
        else -> "已接收"
    }
    Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.12f)) {
        Row(Modifier.padding(horizontal = 7.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).background(accent, CircleShape))
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = accent)
        }
    }
}

@Composable
private fun ShareActionButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(12.dp))
            .qfClickable(onClick),
        shape = RoundedCornerShape(12.dp),
        color = scheme.primary.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.16f)),
    ) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = scheme.primary)
        }
    }
}

@Composable
internal fun ShareHistoryRow(
    item: LanShareService.TransferResult,
    onCopyTrace: (String) -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onResend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val canOpen = item.success && item.isReceivedResult() && item.savedUri.isNotBlank()
    val canShare = item.success && item.savedUri.isNotBlank()
    val canResend = item.resendUri().isNotBlank()
    MochiListCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileTypeBadge(item.name, item.mimeType, size = 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HistoryBadge(item)
                        Text(formatShareBytes(item.bytes), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                        val time = formatShareTimestamp(item.timestamp)
                        if (time.isNotBlank()) Text(time, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
                if (item.traceId.isNotBlank()) {
                    IconButton(onClick = { onCopyTrace(item.traceId) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.ContentCopy, "复制 Trace ID", modifier = Modifier.size(16.dp), tint = scheme.primary)
                    }
                }
            }
            if (item.message.isNotBlank()) {
                Text(item.message, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val meta = when {
                item.peerName.isNotBlank() && item.isSentResult() -> "发送至 ${item.peerName}"
                item.peerName.isNotBlank() -> "来自 ${item.peerName} · 保存至 ${item.savedLocationLabel()}"
                item.success && item.isReceivedResult() -> "保存至 ${item.savedLocationLabel()}"
                else -> ""
            }
            if (meta.isNotBlank()) {
                Text(meta, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (canOpen || canShare || canResend) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (canOpen) {
                        ShareActionButton("打开", Icons.Default.OpenInNew, onOpen)
                        Spacer(Modifier.width(8.dp))
                    }
                    if (canShare) {
                        ShareActionButton("分享", Icons.Default.Share, onShare)
                        Spacer(Modifier.width(8.dp))
                    }
                    if (canResend) {
                        ShareActionButton("再发送", Icons.Default.Send, onResend)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReceivedFileCard(
    item: LanShareService.TransferResult,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onResend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = scheme.primaryContainer.copy(alpha = 0.32f),
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.16f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FileTypeBadge(item.name, item.mimeType, size = 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("最近接收", style = MaterialTheme.typography.labelSmall, color = scheme.primary, fontWeight = FontWeight.SemiBold)
                    Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${formatShareBytes(item.bytes)} · 已保存至 ${item.savedLocationLabel()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier.weight(1f).height(42.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                    Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("打开", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier.weight(1f).height(42.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("分享", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onResend,
                    modifier = Modifier.weight(1f).height(42.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                    Icon(Icons.Default.Send, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("再发送", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = modifier, shape = RoundedCornerShape(50), color = scheme.surfaceVariant.copy(alpha = 0.46f)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ShareProgressCard(progress: ActiveReceiveProgress, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = scheme.primaryContainer.copy(alpha = 0.34f)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DownloadDone, null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("正在接收 ${progress.name}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (progress.totalBytes > 0L) {
                val percent = ((progress.writtenBytes * 100L) / progress.totalBytes).toInt().coerceIn(0, 100)
                QfWavyProgress(
                    progress = { com.toolbox.allinone.ui.animation.safeProgress(percent / 100f) },
                    modifier = Modifier.fillMaxWidth().height(16.dp),
                )
                val elapsedMs = (System.currentTimeMillis() - progress.startedAtMs).coerceAtLeast(1L)
                val speed = progress.writtenBytes * 1000L / elapsedMs
                Text(
                    "$percent% · ${formatShareBytes(progress.writtenBytes)} / ${formatShareBytes(progress.totalBytes)} · ${formatShareBytes(speed)}/s",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                QfWavyLoadingProgress(modifier = Modifier.fillMaxWidth().height(16.dp))
                Text(
                    "${formatShareBytes(progress.writtenBytes)} · 大小未知，正在写入…",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun ShareReceivePanel(
    host: LanShareService.HostInfo?,
    autoReceive: Boolean,
    onCopy: (String) -> Unit,
    onSettings: () -> Unit,
    receiveProgress: ActiveReceiveProgress? = null,
    selfTestRunning: Boolean = false,
    selfTestResult: String? = null,
    onSelfTest: () -> Unit = {},
    onRestart: () -> Unit = {},
    latestReceived: LanShareService.TransferResult? = null,
    onOpenReceived: (LanShareService.TransferResult) -> Unit = {},
    onShareReceived: (LanShareService.TransferResult) -> Unit = {},
    onResendReceived: (LanShareService.TransferResult) -> Unit = {},
    onShowHistory: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    ShareSectionCard(
        title = "接收中心",
        subtitle = "监听局域网请求 · 自动存入下载目录",
        icon = Icons.Default.DownloadDone,
        modifier = modifier,
        trailing = { TextButton(onClick = onRestart) { Text("重启") } },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill(if (autoReceive) "自动接收" else "手动确认", if (autoReceive) Icons.Default.CheckCircle else Icons.Default.DevicesOther)
            StatusPill("TLS 加密", Icons.Default.Lock)
            if (host != null) StatusPill("服务在线", Icons.Default.Security)
        }
        Surface(shape = RoundedCornerShape(18.dp), color = scheme.surfaceVariant.copy(alpha = 0.38f)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("本机设备信息", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        Text(host?.let { "${it.address}:${it.port}" } ?: "服务启动中…", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                    }
                    if (host != null) {
                        TextButton(onClick = { onCopy("${host.address}:${host.port}") }) { Text("复制地址") }
                    }
                }
                if ((host?.tlsPort ?: 0) > 0) {
                    Text("直连端口：${host?.tlsPort} · 发现端口：39772", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    Text("TLS 证书指纹（SHA-256）", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    Text(
                        host?.tlsCertificateFingerprint.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(
                        onClick = { host?.tlsCertificateFingerprint?.takeIf { it.isNotBlank() }?.let(onCopy) },
                        enabled = !host?.tlsCertificateFingerprint.isNullOrBlank(),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                    ) { Text("复制 TLS 指纹") }
                }
            }
        }
        if (receiveProgress != null) {
            ShareProgressCard(receiveProgress)
        }
        if (latestReceived != null) {
            ReceivedFileCard(
                item = latestReceived,
                onOpen = { onOpenReceived(latestReceived) },
                onShare = { onShareReceived(latestReceived) },
                onResend = { onResendReceived(latestReceived) },
            )
        }
        if (latestReceived != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onShowHistory, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
                    Text("查看全部传输记录")
                }
            }
        }
        Divider(color = scheme.outlineVariant.copy(alpha = 0.45f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShareHaloIcon(Icons.Default.SettingsEthernet, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("底层协议自检", fontWeight = FontWeight.Medium)
                Text(
                    "检查 TLS 设备身份、局域网地址和直连端口；不需要第二台设备。",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                if (selfTestResult != null) {
                    Text(selfTestResult, style = MaterialTheme.typography.labelSmall, color = scheme.primary)
                }
            }
            TextButton(onClick = onSelfTest, enabled = !selfTestRunning) {
                Text(if (selfTestRunning) "自检中…" else "运行")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShareHaloIcon(Icons.Default.DevicesOther, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("接收确认", fontWeight = FontWeight.Medium)
                Text(
                    if (autoReceive) "自动接收已开启；文件仍逐个校验 SHA-256" else "每次接收前弹出设备与文件确认",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onSettings) { Text("设置") }
        }
    }
}