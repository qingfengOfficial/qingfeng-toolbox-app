package com.toolbox.allinone.filetools

import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Transform
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfQuickAction
import com.toolbox.allinone.ui.theme.QfQuickActionRail
import com.toolbox.allinone.ui.theme.QfMetricGrid
import com.toolbox.allinone.ui.theme.QfMetricItem
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton

private data class FileToolAction(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val route: String
)

private fun storageText(bytes: Long): String = when {
    bytes < 1024L -> "${bytes} B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    bytes < 1024L * 1024L * 1024L -> "${bytes / (1024L * 1024L)} MB"
    else -> String.format(Locale.getDefault(), "%.1f GB", bytes.toDouble() / (1024L * 1024L * 1024L))
}

private fun storageSummary(): Triple<Long, Long, Boolean> {
    return runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        Triple(stat.totalBytes, stat.availableBytes, false)
    }.getOrElse { Triple(0L, 0L, true) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileToolsScreen(
    navController: NavController,
    initialUri: Uri? = null,
    initialUriToken: Long? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var recentVersion by remember { mutableIntStateOf(0) }
    var recent by remember { mutableStateOf<List<Pair<Uri, String>>>(emptyList()) }
    var recentLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(recentVersion) {
        recent = withContext(Dispatchers.IO) { FileViewerSupport.recent(context, 8) }
        recentLoaded = true
    }
    var handledInitial by rememberSaveable(initialUriToken) { mutableStateOf(false) }
    var storageRevision by remember { mutableIntStateOf(0) }
    var storage by remember { mutableStateOf(Triple(0L, 0L, false)) }
    var storageLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(storageRevision) {
        storage = withContext(Dispatchers.IO) { storageSummary() }
        storageLoaded = true
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        com.toolbox.allinone.core.UriPermissionSupport.persist(
            context,
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        navController.navigate(FileViewerRoute.create(uri))
    }

    LaunchedEffect(initialUri, initialUriToken) {
        val uri = initialUri ?: return@LaunchedEffect
        if (handledInitial) return@LaunchedEffect
        handledInitial = true
        FileViewerSupport.addRecent(context, uri, uri.lastPathSegment.orEmpty().ifBlank { "外部文件" })
        recentVersion++
        navController.navigate(FileViewerRoute.create(uri))
    }

    val actions = remember {
        listOf(
            FileToolAction("文件浏览", "复制 · 移动 · 删除 · 重命名", Icons.Default.FolderOpen, "file_browser"),
            FileToolAction("PDF 工具箱", "合并 · 拆分 · 互转 · 裁剪 · 页码 · 水印 · 重绘 · 加解密", Icons.Default.PictureAsPdf, QfRoutes.PDF_TOOLBOX),
            FileToolAction("图片工具箱", "裁剪 · 证件照 · 拼图 · 长图 · 水印 · EXIF", Icons.Default.PhotoLibrary, QfRoutes.IMAGE_TOOLBOX),
            FileToolAction("Excel 转 PDF", "多工作表 · 合并单元格 · 纸张分页", Icons.Default.TableChart, QfRoutes.EXCEL_PDF),
            FileToolAction("文档扫描", "多页导入 · 增强 · 去边 · 合成 PDF", Icons.Default.Description, QfRoutes.DOC_SCAN),
            FileToolAction("万能预览", "文本 · 图片 · PDF · 音视频", Icons.Default.Preview, "file_preview_open"),
            FileToolAction("格式转换", "图片 · 文档 · 音视频", Icons.Default.Transform, QfRoutes.CONVERSION_TASKS),
            FileToolAction("批量处理", "多选 · ZIP · 批量任务", Icons.Default.MoreTime, "batch_tasks"),
            FileToolAction("文件分析", "大文件 · 重复文件", Icons.Default.Analytics, "file_insights"),
            FileToolAction("垃圾清理", "缓存 · 临时文件 · 残留", Icons.Default.CleaningServices, "file_cleaner"),
            FileToolAction("局域网传输中心", "快传协议应用内发送、接收 · 支持文件与文件夹", Icons.Default.Share, QfRoutes.FILE_SHARE),
            FileToolAction("网盘解析", "分享链接、提取码、网盘账号与下载工作台", Icons.Default.CloudDownload, QfRoutes.PAN_RESOLVER),
            FileToolAction("转换任务", "后台队列与状态", Icons.Default.Refresh, "conversion_tasks")
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("文件与文档", fontWeight = FontWeight.Bold)
                        Text("浏览 · 管理 · 文档 · 转换 · 清理", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, contentDescription = "返回") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FeatureHero(
                    title = "一个独立的文件与文档工作台",
                    subtitle = "把原有文件能力拆成真正独立的工具入口，浏览、预览、转换、清理互不依赖。",
                    icon = Icons.Default.FolderOpen,
                    eyebrow = "文件工具"
                )
            }
            item { QfCapabilityPanel(listOf("SAF 浏览", "万能预览", "批处理", "格式转换", "清理分析", "快传设备发现", "应用内发送接收", "目录与多文件传输"), status = "本机文件管理与局域网快传统一入口") }
            item {
                val total = storage.first.coerceAtLeast(1L)
                val used = (storage.first - storage.second).coerceAtLeast(0L)
                val usedPercent = if (storage.third) 0.0 else ((used.toDouble() / total.toDouble()) * 100.0).coerceIn(0.0, 100.0)
                if (!storageLoaded) {
                    Text("正在读取存储空间…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (storage.third) {
                    com.toolbox.allinone.ui.theme.QfStatePanel(
                        title = "存储信息不可用",
                        message = "系统未返回数据目录容量；文件浏览与打开仍可正常使用。",
                        icon = Icons.Default.Storage,
                        actionLabel = "重新读取",
                        onAction = { storageRevision++ },
                    )
                } else {
                    QfMetricGrid(
                        listOf(
                            QfMetricItem("已使用", storageText(used), Icons.Default.Storage, String.format(Locale.getDefault(), "%.1f%%", usedPercent)),
                            QfMetricItem("可用空间", storageText(storage.second), Icons.Default.SdStorage, "设备存储"),
                            QfMetricItem("最近文件", recent.size.toString(), Icons.Default.History, "快速恢复"),
                            QfMetricItem("工具入口", actions.size.toString(), Icons.Default.Build, "浏览到快传")
                        )
                    )
                }
            }
            item {
                QfQuickActionRail(
                    actions = listOf(
                        QfQuickAction("浏览", Icons.Default.FolderOpen) { navController.navigate(QfRoutes.FILE_BROWSER) },
                        QfQuickAction("预览", Icons.Default.Preview) { openFile.launch(arrayOf("*/*")) },
                        QfQuickAction("PDF", Icons.Default.PictureAsPdf) { navController.navigate(QfRoutes.PDF_TOOLBOX) },
                        QfQuickAction("图片", Icons.Default.PhotoLibrary) { navController.navigate(QfRoutes.IMAGE_TOOLBOX) },
                        QfQuickAction("转换", Icons.Default.Transform) { navController.navigate(QfRoutes.TOOL_CONVERTER) },
                        QfQuickAction("批处理", Icons.Default.MoreTime) { navController.navigate(QfRoutes.BATCH_TASKS) },
                        QfQuickAction("清理", Icons.Default.CleaningServices) { navController.navigate(QfRoutes.FILE_CLEANER) },
                        QfQuickAction("局域网传输", Icons.Default.Share) { navController.navigate(QfRoutes.FILE_SHARE) },
                        QfQuickAction("网盘解析", Icons.Default.CloudDownload) { navController.navigate(QfRoutes.PAN_RESOLVER) }
                    ),
                    title = "文件工作流"
                )
            }
            item {
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text("万能文件打开", fontWeight = FontWeight.Bold)
                                Text("自动识别类型并进入对应阅读器/播放器", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Button(onClick = { openFile.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.FolderOpen, null)
                            Spacer(Modifier.width(4.dp))
                            Text("选择文件")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { openFile.launch(arrayOf("text/*", "application/pdf", "application/json", "application/xml")) }, modifier = Modifier.weight(1f)) { Text("文档") }
                            OutlinedButton(onClick = { openFile.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f)) { Text("图片") }
                            OutlinedButton(onClick = { openFile.launch(arrayOf("audio/*", "video/*")) }, modifier = Modifier.weight(1f)) { Text("音视频") }
                        }
                    }
                }
            }
            item {
                val used = (storage.first - storage.second).coerceAtLeast(0L)
                val ratio = if (storage.first > 0L) (used.toDouble() / storage.first.toDouble()).coerceIn(0.0, 1.0) else 0.0
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("设备存储", fontWeight = FontWeight.SemiBold)
                        Text("已用 ${storageText(used)} · 可用 ${storageText(storage.second)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { com.toolbox.allinone.ui.animation.safeProgress(ratio.toFloat()) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            item {
                com.toolbox.allinone.ui.theme.QfSectionHeader("文件能力", "按场景选择，减少重复入口")
            }
            items(actions, key = { it.route }) { action ->
                NativeSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (action.route == "file_preview_open") openFile.launch(arrayOf("*/*"))
                        else navController.navigate(action.route)
                    }
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(action.icon, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(action.title, fontWeight = FontWeight.SemiBold)
                            Text(action.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Default.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("最近打开", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (recent.isNotEmpty()) {
                        androidx.compose.material3.TextButton(onClick = { FileViewerSupport.clearRecent(context); recentVersion++ }) { Text("清空") }
                    }
                }
            }
            if (!recentLoaded) {
                item {
                    Text("正在读取最近文件…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else if (recent.isEmpty()) {
                item {
                    com.toolbox.allinone.ui.theme.QfStatePanel(
                        title = "还没有最近文件",
                        message = "选择一次文件后，会自动记录在这里，方便下次快速打开。",
                        icon = Icons.Default.History,
                        actionLabel = "选择文件",
                        onAction = { openFile.launch(arrayOf("*/*")) },
                    )
                }
            }
            if (recent.isNotEmpty()) {
                items(recent, key = { it.first.toString() }) { (uri, name) ->
                    NativeSurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { navController.navigate(FileViewerRoute.create(uri)) }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary)
                            Text(name.ifBlank { "文件" }, modifier = Modifier.weight(1f).padding(horizontal = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Default.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
