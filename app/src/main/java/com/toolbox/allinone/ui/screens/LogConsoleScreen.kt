package com.toolbox.allinone.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.core.log.LogAnalyzer
import com.toolbox.allinone.core.log.LogEntry
import com.toolbox.allinone.core.log.LogLevel
import com.toolbox.allinone.core.log.LogcatBridge
import com.toolbox.allinone.core.log.LogExporter
import com.toolbox.allinone.core.log.LogGuard
import com.toolbox.allinone.core.log.QfLog
import com.toolbox.allinone.feel.HoldToConfirmButton
import com.toolbox.allinone.feel.QfAccordionDefaults
import com.toolbox.allinone.feel.QfAccordionItem
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfShape
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField

/**
 * 应用内 catlog：控制台（本进程 logcat）/ 应用日志 / 崩溃快照 / 分析 / 设备信息。
 *
 * 性能约定：日志正文不进 State，靠 [QfLog.version] / [LogcatBridge.version] 的
 * 防抖订阅触发整块重取，避免每来一行就重组整棵 UI。
 */
@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun LogConsoleScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val dark = LocalThemeDark.current
    var tab by remember { mutableIntStateOf(0) }
    var minLevel by remember { mutableStateOf(LogLevel.V) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var follow by remember { mutableStateOf(true) }
    var appTick by remember { mutableLongStateOf(0L) }
    var catTick by remember { mutableLongStateOf(0L) }
    var showClear by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        snapshotFlow { QfLog.version.value }.debounce(220).collect { appTick = it }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { LogcatBridge.version.value }.debounce(220).collect { catTick = it }
    }

    fun refreshTicks() {
        appTick = System.nanoTime()
        catTick = System.nanoTime()
    }

    val scope = rememberCoroutineScope()
    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        status = "正在打包日志…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bundle = LogExporter.buildBundle(context)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bundle.inputStream().use { it.copyTo(out) }
                    }
                    bundle.name to bundle.length()
                }
            }
            status = result.fold(
                onSuccess = { (name, size) -> "已导出 $name（${size / 1024}KB）" },
                onFailure = { "导出失败：${it.message}" }
            )
        }
    }

    BackHandler(enabled = searching) {
        searching = false
        query = ""
    }
    val handleBack: () -> Unit = {
        if (searching) {
            searching = false
            query = ""
        } else {
            onBack()
        }
    }

    val tabTitles = listOf("控制台", "应用日志", "崩溃", "分析", "设备")
    val lineCount = if (tab == 0) LogcatBridge.lineCount() else QfLog.size()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            QfTopAppBarBack(
                onBack = handleBack,
                title = "日志控制台",
                subtitle = "本机实时诊断 · 数据不会上传",
                actions = {
                    if (tab <= 1) {
                        IconButton(onClick = {
                            if (searching) {
                                searching = false
                                query = ""
                            } else {
                                searching = true
                            }
                        }) { Icon(Icons.Default.Search, if (searching) "关闭搜索" else "搜索") }
                    }
                    IconButton(onClick = { exportZip.launch("qingfeng-logs.zip") }) { Icon(Icons.Default.Share, "导出") }
                    IconButton(onClick = { showClear = true }) { Icon(Icons.Default.DeleteSweep, "清空") }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // 顶部工作台：状态、刷新/暂停、分类切换、等级筛选与搜索统一收进一张卡片。
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                shape = QfShape.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .background(
                                    if (follow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    CircleShape,
                                )
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                if (follow) "实时跟随中" else "已暂停跟随",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                when (tab) {
                                    0 -> "$lineCount 行 logcat"
                                    1 -> "$lineCount 条应用日志"
                                    2 -> "崩溃现场快照"
                                    3 -> "近 4000 条智能摘要"
                                    else -> "运行环境与线程卡顿"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LogActionPill(
                            icon = Icons.Default.Refresh,
                            label = "刷新",
                            onClick = { refreshTicks() },
                        )
                        LogActionPill(
                            icon = if (follow) Icons.Default.Pause else Icons.Default.PlayArrow,
                            label = if (follow) "暂停" else "继续",
                            onClick = { follow = !follow },
                            emphasized = !follow,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        tabTitles.forEachIndexed { index, title ->
                            val selected = tab == index
                            Surface(
                                onClick = { tab = index },
                                shape = QfShape.capsule,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            ) {
                                Text(
                                    title,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (tab <= 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(LogLevel.V, LogLevel.D, LogLevel.I, LogLevel.W, LogLevel.E).forEach { lv ->
                                    MochiChip(
                                        label = lv.letter,
                                        selected = minLevel == lv,
                                        onClick = { minLevel = lv },
                                        modifier = Modifier.height(32.dp),
                                    )
                                }
                            }
                            Text(
                                if (tab == 0) "${LogcatBridge.lineCount()} 行" else "${QfLog.size()} 条",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (searching) {
                            MochiTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = "过滤 tag / 内容",
                                singleLine = true,
                                shape = QfShape.capsule,
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                ),
                            )
                        }
                    }
                }
            }

            status?.let {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                    shape = QfShape.capsule,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                ) {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
                shape = QfShape.large,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)),
            ) {
                when (tab) {
                    0 -> ConsoleTab(minLevel, query, follow, catTick, dark)
                    1 -> AppLogTab(minLevel, query, follow, appTick, dark)
                    2 -> CrashTab()
                    3 -> AnalysisTab(appTick, dark)
                    else -> DeviceTab()
                }
            }
        }
    }

    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text("清空日志") },
            text = { Text("将清空内存缓冲、落盘的运行日志与 logcat 缓冲（崩溃快照保留）。") },
            confirmButton = {
                HoldToConfirmButton(
                    label = "按住清空",
                    modifier = Modifier.fillMaxWidth(),
                    onConfirm = {
                        QfLog.clearAll()
                        LogcatBridge.clear()
                        appTick = System.nanoTime()
                        catTick = System.nanoTime()
                        showClear = false
                        status = "已清空"
                    },
                )
            },
            dismissButton = { TextButton(onClick = { showClear = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun LogActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    emphasized: Boolean = false,
) {
    Surface(
        onClick = onClick,
        shape = QfShape.capsule,
        color = if (emphasized) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        contentColor = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 38.dp).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun ConsoleTab(minLevel: LogLevel, query: String, follow: Boolean, tick: Long, dark: Boolean) {
    val filtered = remember(tick, minLevel, query) {
        val q = query.trim()
        LogcatBridge.snapshot(3000).filter { line ->
            val lv = logcatLevel(line)
            (lv == null || lv.weight >= minLevel.weight) && (q.isEmpty() || line.contains(q, true))
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(filtered.size, follow) {
        if (follow && filtered.isNotEmpty()) listState.scrollToItem(filtered.lastIndex)
    }

    if (!LogcatBridge.isRunning && filtered.isEmpty()) {
        EmptyHint(
            title = "logcat 未运行",
            body = LogcatBridge.lastError ?: "当前 ROM 可能限制了按 pid 读取 logcat，请改用“应用日志”标签。"
        )
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    ) {
        if (filtered.isEmpty()) {
            item {
                EmptyHint(
                    title = "暂无匹配日志",
                    body = "没有符合当前等级或关键词的 logcat 行，试试调低筛选等级或清空搜索词。"
                )
            }
        }
        items(filtered) { line ->
            Text(
                text = line,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = logcatColor(line, dark),
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun AppLogTab(minLevel: LogLevel, query: String, follow: Boolean, tick: Long, dark: Boolean) {
    val entries = remember(tick, minLevel, query) {
        QfLog.snapshot(
            levels = LogLevel.entries.filter { it.weight >= minLevel.weight }.toSet(),
            query = query,
            limit = 2000
        )
    }
    val listState = rememberLazyListState()
    LaunchedEffect(entries.size, follow) {
        if (follow && entries.isNotEmpty()) listState.scrollToItem(entries.lastIndex)
    }
    if (entries.isEmpty()) {
        EmptyHint("暂无日志", "操作应用后这里会实时出现；崩溃会额外写入“崩溃”标签。")
        return
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(entries, key = { it.id }) { entry -> AppLogRow(entry, dark) }
    }
}

@Composable
private fun AppLogRow(entry: LogEntry, dark: Boolean) {
    val accent = levelColor(entry.level, dark)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (dark) 0.11f else 0.07f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = QfShape.capsule,
                color = accent.copy(alpha = if (dark) 0.20f else 0.14f),
            ) {
                Text(
                    entry.level.letter,
                    modifier = Modifier.widthIn(min = 24.dp).padding(horizontal = 6.dp, vertical = 4.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    textAlign = TextAlign.Center,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        entry.tag,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        QfLog.formatTime(entry.timeMillis),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = entry.message,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                )
                val trace = entry.stackTrace
                if (trace != null) {
                    Text(
                        text = trace.lineSequence().take(10).joinToString("\n"),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = accent.copy(alpha = 0.82f),
                        maxLines = 10,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CrashTab() {
    val context = LocalContext.current
    var files by remember { mutableStateOf(QfLog.listFiles(context).filter { it.name.startsWith("crash-") }) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var content by remember { mutableStateOf("") }
    LaunchedEffect(expanded) {
        val name = expanded
        content = if (name == null) "" else withContext(Dispatchers.IO) {
            runCatching { File(QfLog.logDir(context), name).readText() }.getOrDefault("读取失败")
        }
    }
    if (files.isEmpty()) {
        EmptyHint("没有崩溃记录", "未捕获异常会在这里生成完整现场：环境、全部线程栈、最近日志与 logcat。")
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(QfAccordionDefaults.Gap),
    ) {
        items(files) { file ->
            val open = expanded == file.name
            QfAccordionItem(
                title = file.name,
                subtitle = "${file.length() / 1024}KB",
                expanded = open,
                onToggle = { expanded = if (open) null else file.name },
                leadingIcon = Icons.Default.BugReport,
                leadingIconTint = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SelectionContainer {
                    Text(
                        text = content.take(20000),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())
                    )
                }
                Row {
                    TextButton(onClick = { copyToClipboard(context, content) }) { Text("复制") }
                    TextButton(onClick = { files = QfLog.listFiles(context).filter { it.name.startsWith("crash-") } }) { Text("刷新") }
                }
            }
        }
    }
}

@Composable
private fun AnalysisTab(tick: Long, dark: Boolean) {
    val context = LocalContext.current
    var manual by remember { mutableIntStateOf(0) }
    val summary = remember(tick, manual) { LogAnalyzer.summarize(QfLog.snapshot(limit = 4000)) }
    val text = remember(summary) { summary.toText() }
    val errors = (summary.byLevel[LogLevel.E] ?: 0) + (summary.byLevel[LogLevel.F] ?: 0)
    val warns = summary.byLevel[LogLevel.W] ?: 0
    val topTag = summary.topTags.firstOrNull()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AnalysisMetric("样本", summary.total.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            AnalysisMetric("错误", errors.toString(), levelColor(LogLevel.E, dark), Modifier.weight(1f))
            AnalysisMetric("警告", warns.toString(), levelColor(LogLevel.W, dark), Modifier.weight(1f))
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = QfShape.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "高频 Tag" + (topTag?.let { " · ${it.first} ×${it.second}" } ?: ""),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SelectionContainer {
                    Text(text, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 17.sp)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { manual++ }) { Text("重新分析") }
            OutlinedButton(onClick = { copyToClipboard(context, text) }) { Text("复制结论") }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = QfShape.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.26f),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("判定说明", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(
                    "· E/F 计数持续增长说明有确定性缺陷，优先看“崩溃”与最近错误原文。\n" +
                        "· W 集中出现且伴随主线程卡顿，多为阻塞主线程的 I/O。\n" +
                        "· 重复报错达到 3 次即列入条目，常见于网络、解码、文件权限。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AnalysisMetric(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = QfShape.medium,
        color = accent.copy(alpha = 0.10f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DeviceTab() {
    val context = LocalContext.current
    var report by remember { mutableStateOf("") }
    var maxStall by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        report = QfLog.environmentReport(context) + "\n主线程最大卡顿: ${LogGuard.maxStall()}ms\n"
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                report = QfLog.environmentReport(context) + "\n主线程最大卡顿: ${LogGuard.maxStall()}ms\n"
                maxStall = LogGuard.maxStall()
                copyToClipboard(context, report)
            }) { Text("刷新并复制") }
            OutlinedButton(onClick = { copyToClipboard(context, report) }) { Text("复制") }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = QfShape.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        ) {
            SelectionContainer {
                Text(
                    report,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyHint(title: String, body: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
            Icon(
                Icons.Default.Search,
                null,
                modifier = Modifier.padding(12.dp).size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            body,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun levelColor(level: LogLevel, dark: Boolean = false): Color {
    if (dark) {
        return when (level) {
            LogLevel.V -> Color(0xFF9E9E9E)
            LogLevel.D -> Color(0xFF64B5F6)
            LogLevel.I -> Color(0xFF81C784)
            LogLevel.W -> Color(0xFFFFB74D)
            LogLevel.E, LogLevel.F -> Color(0xFFE57373)
        }
    }
    return when (level) {
        LogLevel.V -> Color(0xFF6B7280)
        LogLevel.D -> Color(0xFF2563EB)
        LogLevel.I -> Color(0xFF15803D)
        LogLevel.W -> Color(0xFFB45309)
        LogLevel.E, LogLevel.F -> Color(0xFFB91C1C)
    }
}

private fun logcatLevel(line: String): LogLevel? {
    // threadtime: "12-05 13:00:00.123  1234  1250 I Tag: msg"
    val parts = line.split(' ')
    for (p in parts) {
        if (p.length == 1) {
            val lv = LogLevel.entries.firstOrNull { it.letter == p }
            if (lv != null) return lv
        }
    }
    return null
}

private fun logcatColor(line: String, dark: Boolean = false): Color = levelColor(logcatLevel(line) ?: LogLevel.V, dark)

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("qingfeng-log", text))
}
