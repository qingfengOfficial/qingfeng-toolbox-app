package com.toolbox.allinone.filetools

import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.core.permission.PermissionCenter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderDelete
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.toolbox.allinone.feel.rememberCountUp
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.ui.animation.QfLoadingPulse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfCheckbox as Checkbox
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileCleanerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var summary by remember { mutableStateOf<ScanSummary?>(null) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var scanning by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var scanStage by remember { mutableStateOf("准备扫描") }
    var scanError by remember { mutableStateOf<String?>(null) }
    var lastScanAt by remember { mutableStateOf<Long?>(null) }
    var expandedCategory by remember { mutableStateOf<JunkCategory?>(null) }
    var showRiskConfirm by remember { mutableStateOf(false) }
    var selectedSafetyTab by remember { mutableIntStateOf(0) } // 0=安全项 1=风险项
    var sortDesc by remember { mutableStateOf(true) }
    var showReport by remember { mutableStateOf(false) }

    fun scan() {
        if (scanning || clearing) return
        scanning = true
        scanError = null
        message = null
        scope.launch {
            try {
                // 多阶段扫描提示（带动画节奏）
                scanStage = "正在识别缓存与临时文件…"
                delay(350)
                scanStage = "正在计算重复文件与旧安装包…"
                delay(350)
                scanStage = "正在统计分类大小…"
                val result = withContext(Dispatchers.IO) { FileCleanerScanner.scan(context) }
                summary = result
                selectedPaths = result.safeItems.map { it.file.absolutePath }.toSet()
                lastScanAt = System.currentTimeMillis()
                scanStage = "扫描完成 · 用时 ${result.durationMs}ms · 共 ${result.items.size} 项"
            } catch (t: Throwable) {
                scanError = t.message?.takeIf { it.isNotBlank() } ?: "扫描失败，请检查存储权限后重试"
                scanStage = "扫描未完成"
            } finally {
                scanning = false
            }
        }
    }

    LaunchedEffect(Unit) { scan() }

    val current = summary
    val selectedItems = current?.items?.filter { it.file.absolutePath in selectedPaths } ?: emptyList()
    val safeSelectedBytes = selectedItems.filter { it.category.safeDefault }.sumOf { it.size }
    val riskSelectedBytes = selectedItems.filter { !it.category.safeDefault }.sumOf { it.size }
    val safeBytes = current?.safeBytes ?: 0L
    val totalBytes = current?.reclaimableBytes ?: 0L
    // 进度环：已选占用占可回收总量比例（选满=满环），语义清晰
    val progress = animateFloatAsState(
        targetValue = if (totalBytes == 0L) 0f else (safeSelectedBytes + riskSelectedBytes).toFloat() / totalBytes.toFloat(),
        label = "cleanProgress"
    ).value
    var hasDeepAccess by remember {
        mutableStateOf(PermissionCenter.allFilesAccessAllowed(context))
    }
    val legacyStorageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        results.keys.forEach { PermissionCenter.markPermissionRequested(context, it) }
        hasDeepAccess = PermissionCenter.allFilesAccessAllowed(context)
        message = if (hasDeepAccess) "存储读写权限已授予，正在重新扫描" else "未授予存储读写权限，仅能扫描应用缓存"
        if (hasDeepAccess) scan()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasDeepAccess = PermissionCenter.allFilesAccessAllowed(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val openAllFilesSettings: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")))
            }.onFailure {
                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            val required = PermissionCenter.runtimePermissionsFor(PermissionCenter.Module.ALL_FILES, Build.VERSION.SDK_INT)
            val missing = required.filter { !PermissionCenter.isRuntimeGranted(context, it) }
            if (missing.isEmpty()) {
                hasDeepAccess = PermissionCenter.allFilesAccessAllowed(context)
                if (hasDeepAccess) scan()
            } else {
                required.forEach { PermissionCenter.markPermissionRequested(context, it) }
                if (missing.any { PermissionCenter.isPermanentlyDenied(context, it) }) {
                    message = "系统已禁止再次弹出存储权限，请在应用设置中手动开启"
                    PermissionCenter.openAppSettings(context)
                } else {
                    legacyStorageLauncher.launch(missing.toTypedArray())
                }
            }
        }
    }
    val allSafeSelected = current?.safeItems?.isNotEmpty() == true && current.safeItems.all { it.file.absolutePath in selectedPaths }
    val categoryOrder = listOf(
        JunkCategory.CACHE, JunkCategory.TEMP, JunkCategory.THUMBNAIL, JunkCategory.DOWNLOAD_CACHE,
        JunkCategory.LOG, JunkCategory.AD_CACHE, JunkCategory.INSTALLER, JunkCategory.OLD_APK,
        JunkCategory.OLD_FILE, JunkCategory.DUPLICATE, JunkCategory.EMPTY_DIR, JunkCategory.LARGE
    )
    val visibleCategories = current?.let { s -> categoryOrder.filter { c -> s.countFor(c) > 0 } } ?: emptyList()
    val displayCategories = visibleCategories.filter { c -> if (selectedSafetyTab == 0) c.safeDefault else !c.safeDefault }
    val maxCatBytes = visibleCategories.maxOfOrNull { c -> current?.bytesFor(c) ?: 0L } ?: 1L
    val storage = remember(current, lastScanAt) { readStorageSnapshot() }
    val riskBytes = (totalBytes - safeBytes).coerceAtLeast(0L)
    val safeCount = current?.safeItems?.size ?: 0
    val riskCount = (current?.items?.size ?: 0) - safeCount
    val topItems = remember(current) { current?.items?.sortedByDescending { it.size }?.take(6).orEmpty() }
    val emptySummary = current?.takeIf { it.items.isEmpty() }
    val lastScanLabel = lastScanAt?.let { formatClock(it) } ?: "尚未完成扫描"
    val reportText = remember(current, storage, lastScanAt, hasDeepAccess) {
        current?.let { buildCleanerReport(it, storage, lastScanAt, hasDeepAccess) }.orEmpty()
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "垃圾清理",
                subtitle = "扫描本机缓存与残留文件",
                actions = {
                    IconButton(onClick = { scan() }) { Icon(Icons.Default.Refresh, "重新扫描") }
                    IconButton(onClick = { showReport = true }, enabled = current != null) {
                        Icon(Icons.Default.Share, "清理报告")
                    }
                }
            )
        },
        bottomBar = {
            // 底部固定清理栏：始终可见，不用滚到底部才能删
            AnimatedVisibility(visible = selectedItems.isNotEmpty(), enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "已选 ${selectedItems.size} 项",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                buildString {
                                    if (safeSelectedBytes > 0) append(formatBytes(safeSelectedBytes)).append(" 安全")
                                    if (safeSelectedBytes > 0 && riskSelectedBytes > 0) append(" + ")
                                    if (riskSelectedBytes > 0) append(formatBytes(riskSelectedBytes)).append(" 复核")
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val hasReview = selectedItems.any { !it.category.safeDefault }
                        Button(
                            onClick = {
                                if (hasReview) {
                                    showRiskConfirm = true
                                } else {
                                    if (clearing) return@Button
                                    clearing = true
                                    scope.launch {
                                        val candidates = selectedItems
                                        val result = withContext(Dispatchers.IO) { FileCleanerScanner.delete(candidates) }
                                        clearing = false
                                        message = "已清理 ${result.first} 项，释放 ${formatBytes(result.second)}"
                                        StatusNotifier.show(context, "垃圾清理完成", "释放 ${formatBytes(result.second)} 存储空间", 7301, StatusNotifier.Feature.CLEAN)
                                        scan()
                                    }
                                }
                            },
                            enabled = !scanning && !clearing,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            if (clearing) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text("清理中…")
                            } else {
                                Icon(Icons.Default.DeleteSweep, null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (hasReview) "确认清理 ${formatBytes(safeSelectedBytes + riskSelectedBytes)}" else "一键清理 ${formatBytes(safeSelectedBytes)}")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = scanning,
            onRefresh = { if (!scanning && !clearing) scan() },
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(150.dp)) {
                            // 扫描中：环形流光动画；扫描后：绿色完成环
                            val ringProgress = if (scanning) 0.72f else 1f
                            CircularProgressIndicator(
                                progress = { com.toolbox.allinone.ui.animation.safeProgress(ringProgress) },
                                strokeWidth = 10.dp,
                                modifier = Modifier.fillMaxSize().alpha(if (scanning) 0.9f else 0.35f),
                            )
                            if (!scanning) {
                                CircularProgressIndicator(
                                    progress = { com.toolbox.allinone.ui.animation.safeProgress(progress) },
                                    strokeWidth = 10.dp,
                                    modifier = Modifier.fillMaxSize().alpha(0.85f),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    if (scanning) Icons.Default.CleaningServices else Icons.Default.CheckCircle,
                                    null,
                                    modifier = Modifier.size(30.dp),
                                    tint = if (scanning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary
                                )
                                if (scanning) {
                                    Text("扫描中…", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                } else {
                                    Text(formatBytes(safeSelectedBytes + riskSelectedBytes), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                    Text("当前已选", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        // 扫描阶段提示 + 状态动画
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (scanning) QfLoadingPulse(Modifier.size(14.dp))
                            Text(
                                if (scanning) scanStage else "共 ${current?.items?.size ?: 0} 项 · 可回收 ${formatBytes(current?.reclaimableBytes ?: 0L)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            CleanerMetric(
                                label = "安全可清",
                                bytes = safeBytes,
                                detail = "$safeCount 项",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            CleanerMetric(
                                label = "需复核",
                                bytes = riskBytes,
                                detail = "$riskCount 项",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            CleanerMetric(
                                label = "已扫描",
                                bytes = current?.scannedBytes ?: 0L,
                                detail = "${current?.durationMs ?: 0} ms",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { scan() }, enabled = !scanning && !clearing, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(6.dp)); Text(if (scanning) "扫描中" else "重新扫描")
                            }
                            Button(onClick = { selectedPaths = if (allSafeSelected) emptySet() else current?.safeItems?.map { it.file.absolutePath }?.toSet().orEmpty() }, enabled = current?.safeItems?.isNotEmpty() == true && !scanning && !clearing, modifier = Modifier.weight(1f)) {
                                Text(if (allSafeSelected) "取消安全项" else "全选安全项")
                            }
                        }
                    }
                }
            }

            item {
                CleanerStorageCard(
                    storage = storage,
                    hasDeepAccess = hasDeepAccess,
                    lastScanLabel = lastScanLabel,
                    summary = current
                )
            }

            // ── 扫描前信息展示（含动画）：可立即看到清理收益说明 ──
            if (scanning || current == null) {
                item {
                    AnimatedVisibility(visible = true, enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically()) {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("扫描说明", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                listOf(
                                    "• 缓存：应用临时缓存，可安全清理",
                                    "• 缩略图 / 下载残留：图片与下载遗留，可安全清理",
                                    "• 日志 / 广告缓存：手动复核后清理",
                                    "• 安装包 / 重复文件 / 大文件：建议确认后再删",
                                    "• 照片、视频、音乐、文档默认受保护",
                                ).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
            }

            current?.takeIf { it.items.isNotEmpty() }?.let { s ->
                // 容量概览：可回收总量 + 占比条
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.DonutLarge, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("垃圾构成分析", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { showReport = true }) { Text("报告") }
                            }
                            // 占比堆叠条
                            if (visibleCategories.isNotEmpty()) {
                                Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
                                    visibleCategories.forEach { c ->
                                        val frac = (s.bytesFor(c).toFloat() / s.reclaimableBytes.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                        if (frac > 0.005f) {
                                            Box(Modifier.weight(frac).fillMaxHeight().background(categoryColor(c)))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                            // 图例：按大小排序类别
                            visibleCategories.sortedByDescending { s.bytesFor(it) }.take(6).forEach { c ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(categoryColor(c)))
                                    Spacer(Modifier.width(8.dp))
                                    Text(c.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "${((s.bytesFor(c) * 100.0 / s.reclaimableBytes.coerceAtLeast(1L)).toInt()).coerceIn(0, 100)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(formatBytes(s.bytesFor(c)), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                }
                            }
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("安全项 ${formatBytes(s.safeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.weight(1f))
                                Text("需复核 ${formatBytes((s.reclaimableBytes - s.safeBytes).coerceAtLeast(0L))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("共发现", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                Text("${s.items.size} 项 · ${s.safeItems.size} 项安全", fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Text("可回收 ${formatBytes(s.reclaimableBytes)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                if (topItems.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Storage, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("重点文件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text("按体积排序 · 前 ${topItems.size} 项", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    item {
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                topItems.forEachIndexed { index, item ->
                                    TopFileRow(
                                        item = item,
                                        selected = item.file.absolutePath in selectedPaths,
                                        onToggle = {
                                            selectedPaths = if (item.file.absolutePath in selectedPaths) {
                                                selectedPaths - item.file.absolutePath
                                            } else {
                                                selectedPaths + item.file.absolutePath
                                            }
                                        }
                                    )
                                    if (index != topItems.lastIndex) HorizontalDivider(Modifier.padding(start = 56.dp))
                                }
                            }
                        }
                    }
                }

                // 安全 / 风险筛选 Tab
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0 to "安全项", 1 to "风险复核项").forEach { (idx, label) ->
                            val selected = selectedSafetyTab == idx
                            Surface(
                                onClick = { selectedSafetyTab = idx },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (selected) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                                        null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "$label (${if (idx == 0) s.safeItems.size else s.items.size - s.safeItems.size})",
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                // 排序切换（按大小/按数量）
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("分类明细", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { sortDesc = !sortDesc }) {
                            Text(if (sortDesc) "大小 ↓" else "大小 ↑")
                        }
                    }
                }

                if (displayCategories.isEmpty()) {
                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (selectedSafetyTab == 0) "没有发现可安全清理的项目，可以切到“风险复核项”看看。" else "没有需要复核的项目，当前分类很干净。",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                val ordered = if (sortDesc) displayCategories.sortedByDescending { s.bytesFor(it) } else displayCategories.sortedBy { s.bytesFor(it) }
                items(ordered, key = { it.name }) { category ->
                    val count = s.countFor(category)
                    if (count == 0) return@items
                    val bytes = s.bytesFor(category)
                    val selectedCount = s.items.count { it.category == category && it.file.absolutePath in selectedPaths }
                    val allCatSelected = selectedCount == count
                    val accent = categoryColor(category)
                    ElevatedCard(onClick = { expandedCategory = if (expandedCategory == category) null else category }) {
                        Column {
                            ListItem(
                                leadingContent = {
                                    Box(
                                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) { Icon(categoryIcon(category), null, tint = accent) }
                                },
                                headlineContent = { Text(category.title, fontWeight = FontWeight.SemiBold) },
                                supportingContent = {
                                    val largest = s.items.filter { it.category == category }.maxByOrNull { it.size }
                                    val share = (bytes * 100.0 / s.reclaimableBytes.coerceAtLeast(1L)).toInt().coerceIn(0, 100)
                                    Column {
                                        Text("$count 项 · ${formatBytes(bytes)} · 占可回收 $share%")
                                        Text(
                                            buildString {
                                                append(if (category.safeDefault) "可安全清理" else "需二次复核")
                                                append(" · 最大 ")
                                                append(largest?.file?.name ?: "—")
                                                append(" (")
                                                append(formatBytes(largest?.size ?: 0L))
                                                append(")")
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        // 类别内占比条
                                        val frac = (bytes.toFloat() / maxCatBytes.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                        Spacer(Modifier.height(4.dp))
                                        Box(Modifier.fillMaxWidth(frac).height(3.dp).clip(RoundedCornerShape(2.dp)).background(accent.copy(alpha = 0.6f)))
                                    }
                                },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.12f)) {
                                            Text("$selectedCount/$count", modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = accent)
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        // 整类全选/取消
                                        Checkbox(
                                            checked = allCatSelected,
                                            onCheckedChange = { checked ->
                                                val catPaths = s.items.filter { it.category == category }.map { it.file.absolutePath }.toSet()
                                                selectedPaths = if (checked) selectedPaths + catPaths else selectedPaths - catPaths
                                            }
                                        )
                                    }
                                }
                            )
                            AnimatedVisibility(visible = expandedCategory == category) {
                                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    // 类别内排序：大文件优先
                                    val catItems = s.items.filter { it.category == category }.sortedByDescending { it.size }.take(80)
                                    catItems.forEach { item ->
                                        val selected = item.file.absolutePath in selectedPaths
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                            Checkbox(checked = selected, onCheckedChange = { checked ->
                                                selectedPaths = if (checked) selectedPaths + item.file.absolutePath else selectedPaths - item.file.absolutePath
                                            })
                                            Column(Modifier.weight(1f)) {
                                                Text(item.file.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    item.file.parent ?: "未知路径",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${item.reason} · ${formatBytes(item.size)} · ${formatDate(item.file.lastModified())}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    if (s.countFor(category) > 80) Text("仅展示前 80 项，其他文件仍计入总量。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 48.dp, bottom = 8.dp))
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("风险说明", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("安全清理：应用缓存、临时文件、缩略图、下载残留。手动复核：日志、广告缓存、安装包、旧文件、重复文件、大文件和空目录。", style = MaterialTheme.typography.bodySmall)
                            Text("照片、视频、音乐、文档以及 Android/data、Android/obb、Android/media 默认受保护；手动复核项只有在二次确认后才会删除。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (!scanning && emptySummary != null) {
                item {
                    CleanerEmptyCard(
                        summary = emptySummary,
                        onRescan = { scan() }
                    )
                }
            }

            scanError?.let { error ->
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.WarningAmber, null, tint = MaterialTheme.colorScheme.error)
                            Column(Modifier.weight(1f)) {
                                Text("扫描未完成", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { scan() }) { Text("重试") }
                        }
                    }
                }
            }

            if (!hasDeepAccess) {
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("开启深度清理", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                                    "Android 11+ 未开启「所有文件访问」时，仅能可靠扫描本应用缓存。"
                                else "Android 10 未授予存储读写权限时，仅能可靠扫描本应用缓存。",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            OutlinedButton(onClick = openAllFilesSettings, modifier = Modifier.fillMaxWidth()) {
                                Text(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "开启深度扫描权限" else "授予存储读写权限")
                            }
                        }
                    }
                }
            }

            message?.let { msg -> item { Text(msg, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium) } }
        }
        }
    }

    if (showReport) {
        AlertDialog(
            onDismissRequest = { showReport = false },
            title = { Text("清理报告") },
            text = {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        reportText.ifBlank { "暂无可导出的扫描结果，请先扫描。" },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("清风工具箱清理报告", reportText))
                        message = "清理报告已复制到剪贴板"
                        showReport = false
                    }) { Text("复制") }
                    TextButton(onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "清风工具箱 · 垃圾清理报告")
                            putExtra(Intent.EXTRA_TEXT, reportText)
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(share, "分享清理报告"))
                        }.onFailure {
                            message = "没有找到可用的分享应用"
                        }
                        showReport = false
                    }) { Text("分享") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showReport = false }) { Text("关闭") }
            }
        )
    }

    if (showRiskConfirm) {
        AlertDialog(
            onDismissRequest = { showRiskConfirm = false },
            title = { Text("确认删除复核项") },
            text = {
                Text("当前选中项包含安装包、重复文件、日志、大文件或长期未使用文件等非安全项。删除后无法自动恢复，请确认这些文件确实不再需要。")
            },
            confirmButton = {
                TextButton(onClick = {
                    showRiskConfirm = false
                    clearing = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { FileCleanerScanner.delete(selectedItems, forceReviewItems = true) }
                        clearing = false
                        message = "已清理 ${result.first} 项，释放 ${formatBytes(result.second)}"
                        StatusNotifier.show(context, "深度清理完成", "释放 ${formatBytes(result.second)} 存储空间", 7302, StatusNotifier.Feature.CLEAN)
                        scan()
                    }
                }) { Text("确认删除") }
            },
            dismissButton = { TextButton(onClick = { showRiskConfirm = false }) { Text("取消") } }
        )
    }
}


private fun buildCleanerReport(
    summary: ScanSummary,
    storage: StorageSnapshot,
    lastScanAt: Long?,
    hasDeepAccess: Boolean
): String {
    val generatedAt = lastScanAt ?: System.currentTimeMillis()
    val riskBytes = (summary.reclaimableBytes - summary.safeBytes).coerceAtLeast(0L)
    val percentBase = summary.reclaimableBytes.coerceAtLeast(1L)
    return buildString {
        appendLine("清风工具箱 · 垃圾清理报告")
        appendLine("生成时间：${formatDate(generatedAt)}")
        appendLine("存储：已用 ${formatBytes(storage.usedBytes)} / 可用 ${formatBytes(storage.freeBytes)} / 总计 ${formatBytes(storage.totalBytes)}")
        appendLine("扫描：覆盖 ${formatBytes(summary.scannedBytes)} · ${summary.items.size} 项 · 用时 ${summary.durationMs} ms")
        appendLine("可回收：${formatBytes(summary.reclaimableBytes)}（安全 ${formatBytes(summary.safeBytes)} / 复核 ${formatBytes(riskBytes)}）")
        appendLine("深度扫描：${if (hasDeepAccess) "已开启" else "未开启，仅可靠扫描应用缓存"}")
        appendLine()
        appendLine("分类构成：")
        summary.items
            .groupBy { it.category }
            .toList()
            .sortedByDescending { (_, items) -> items.sumOf { it.size } }
            .forEach { (category, items) ->
                val bytes = items.sumOf { it.size }
                val percent = (bytes * 100.0 / percentBase).toInt().coerceIn(0, 100)
                appendLine("· ${category.title}：${formatBytes(bytes)} · ${items.size} 项 · 占 $percent% · ${if (category.safeDefault) "安全项" else "需复核"}")
            }
        appendLine()
        appendLine("重点文件（按体积，前 6 项）：")
        summary.items.sortedByDescending { it.size }.take(6).forEachIndexed { index, item ->
            appendLine("${index + 1}. ${item.file.name} · ${formatBytes(item.size)} · ${item.category.title} · ${if (item.category.safeDefault) "安全" else "复核"}")
            appendLine("   ${item.file.parent ?: "未知路径"} · ${formatDate(item.file.lastModified())}")
        }
        appendLine()
        appendLine("说明：安全项可直接清理；复核项需二次确认。Android/data、Android/obb、Android/media 默认受保护，不计入清理项。")
    }.trimEnd()
}

private data class StorageSnapshot(
    val totalBytes: Long,
    val freeBytes: Long
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFraction: Float
        get() = if (totalBytes <= 0L) 0f else (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
}

private fun readStorageSnapshot(): StorageSnapshot = runCatching {
    val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
    StorageSnapshot(
        totalBytes = stat.blockCountLong * stat.blockSizeLong,
        freeBytes = stat.availableBlocksLong * stat.blockSizeLong
    )
}.getOrElse {
    runCatching {
        val stat = StatFs(Environment.getDataDirectory().absolutePath)
        StorageSnapshot(
            totalBytes = stat.blockCountLong * stat.blockSizeLong,
            freeBytes = stat.availableBlocksLong * stat.blockSizeLong
        )
    }.getOrDefault(StorageSnapshot(0L, 0L))
}

private fun formatClock(ms: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ms))

private fun formatDate(ms: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))

@Composable
private fun CleanerMetric(
    label: String,
    bytes: Long,
    detail: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.08f)
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
            Text(
                formatBytes(rememberCountUp(bytes.toFloat()).toLong().coerceAtLeast(0L)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CleanerStorageCard(
    storage: StorageSnapshot,
    hasDeepAccess: Boolean,
    lastScanLabel: String,
    summary: ScanSummary?
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Storage, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("存储与扫描范围", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("共享存储", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // 容量条：已用 / 总容量，剩余部分用轨道色表示
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(storage.usedFraction)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                StorageValue("已用", formatBytes(storage.usedBytes), Modifier.weight(1f))
                StorageValue("可用", formatBytes(storage.freeBytes), Modifier.weight(1f))
                StorageValue("总计", formatBytes(storage.totalBytes), Modifier.weight(1f))
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text("最近扫描 $lastScanLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(
                    if (hasDeepAccess) "深度扫描已开启" else "仅应用缓存",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasDeepAccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Text(
                "范围：下载、文档、相册、图片、视频、音乐及浏览器缓存；Android/data、Android/obb、Android/media 默认跳过。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            summary?.let {
                Text(
                    "本次扫描 ${formatBytes(it.scannedBytes)} · ${it.items.size} 项 · 用时 ${it.durationMs} ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun StorageValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun TopFileRow(
    item: JunkItem,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val accent = categoryColor(item.category)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = selected, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(
                item.file.parent ?: "未知路径",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(shape = RoundedCornerShape(50), color = accent.copy(alpha = 0.12f)) {
                    Text(
                        item.category.title,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                Text(
                    formatDate(item.file.lastModified()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(formatBytes(item.size), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(
                if (item.category.safeDefault) "安全" else "复核",
                style = MaterialTheme.typography.labelSmall,
                color = if (item.category.safeDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun CleanerEmptyCard(summary: ScanSummary, onRescan: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
            Text("扫描完成，没有发现垃圾", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "已扫描 ${formatBytes(summary.scannedBytes)} · 用时 ${summary.durationMs} ms。受保护目录没有计入清理项。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            OutlinedButton(onClick = onRescan) {
                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("再扫一次")
            }
        }
    }
}

private fun categoryColor(category: JunkCategory): Color = when (category) {
    JunkCategory.CACHE -> Color(0xFF1E88E5)
    JunkCategory.TEMP -> Color(0xFF00ACC1)
    JunkCategory.THUMBNAIL -> Color(0xFF43A047)
    JunkCategory.DOWNLOAD_CACHE -> Color(0xFFE53935)
    JunkCategory.LOG -> Color(0xFF757575)
    JunkCategory.AD_CACHE -> Color(0xFFFB8C00)
    JunkCategory.INSTALLER -> Color(0xFF8E24AA)
    JunkCategory.OLD_APK -> Color(0xFF3949AB)
    JunkCategory.OLD_FILE -> Color(0xFF5E6B7A)
    JunkCategory.DUPLICATE -> Color(0xFF7E57C2)
    JunkCategory.EMPTY_DIR -> Color(0xFF6D4C41)
    JunkCategory.LARGE -> Color(0xFFF4511E)
}

private fun categoryIcon(category: JunkCategory): androidx.compose.ui.graphics.vector.ImageVector = when (category) {
    JunkCategory.CACHE -> Icons.Default.Storage
    JunkCategory.TEMP -> Icons.Default.InsertDriveFile
    JunkCategory.THUMBNAIL -> Icons.Default.Image
    JunkCategory.DOWNLOAD_CACHE -> Icons.Default.Download
    JunkCategory.LOG -> Icons.Default.InsertDriveFile
    JunkCategory.AD_CACHE -> Icons.Default.Public
    JunkCategory.INSTALLER -> Icons.Default.InstallMobile
    JunkCategory.OLD_APK -> Icons.Default.Android
    JunkCategory.OLD_FILE -> Icons.Default.History
    JunkCategory.DUPLICATE -> Icons.Default.ContentCopy
    JunkCategory.EMPTY_DIR -> Icons.Default.FolderDelete
    JunkCategory.LARGE -> Icons.Default.WarningAmber
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = -1
    do { value /= 1024.0; index++ } while (value >= 1024 && index < units.lastIndex)
    return String.format(Locale.getDefault(), "%.1f %s", value, units[index])
}