package com.toolbox.allinone.ui.screens

import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.QfSurface

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.core.log.LogEntry
import com.toolbox.allinone.core.log.LogLevel
import com.toolbox.allinone.core.log.LogAnalyzer
import com.toolbox.allinone.core.log.LogcatBridge
import com.toolbox.allinone.core.log.LogExporter
import com.toolbox.allinone.core.log.LogGuard
import com.toolbox.allinone.core.log.QfLog
import com.toolbox.allinone.feel.HoldToConfirmButton
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import androidx.compose.runtime.snapshotFlow
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField



/**
 * 应用内 catlog：控制台（本进程 logcat）/ 应用日志 / 崩溃快照 / 设备信息。
 *
 * 性能约定：日志正文不进 State，靠 [QfLog.version] / [LogcatBridge.version] 的
 * 防抖订阅触发整块重取，避免每来一行就重组整棵 UI。
 */
@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun LogConsoleScreen(onBack: () -> Unit) {
    val context = LocalContext.current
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

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            QfTopAppBar(
                title = { Text("日志控制台", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = {
                        if (searching) {
                            searching = false
                            query = ""
                        } else {
                            searching = true
                        }
                    }) { Icon(Icons.Default.Search, "搜索") }
                    IconButton(onClick = { follow = !follow }) {
                        Icon(if (follow) Icons.Default.Pause else Icons.Default.PlayArrow, if (follow) "暂停跟随" else "继续跟随")
                    }
                    IconButton(onClick = { appTick = System.nanoTime(); catTick = System.nanoTime() }) {
                        Icon(Icons.Default.Refresh, "刷新")
                    }
                    IconButton(onClick = { exportZip.launch("qingfeng-logs.zip") }) { Icon(Icons.Default.Share, "导出") }
                    IconButton(onClick = { showClear = true }) { Icon(Icons.Default.DeleteSweep, "清空") }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(
                selectedTabIndex = tab,
                containerColor = Color.Transparent,
                edgePadding = 8.dp,
                divider = {}
            ) {
                listOf("控制台", "应用日志", "崩溃", "分析", "设备").forEachIndexed { index, title ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(title, fontSize = 13.sp, maxLines = 1) }
                    )
                }
            }

            if (tab <= 1) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(LogLevel.V, LogLevel.D, LogLevel.I, LogLevel.W, LogLevel.E).forEach { lv ->
                        MochiChip(
                            label = lv.letter,
                            selected = minLevel == lv,
                            onClick = { minLevel = lv },
                            modifier = Modifier.height(30.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        when (tab) {
                            0 -> "${LogcatBridge.lineCount()} 行"
                            else -> "${QfLog.size()} 条"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (searching) {
                    MochiTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        placeholder = "过滤 tag / 内容",
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                    )
                }
            }

            status?.let {
                Text(
                    it,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            when (tab) {
                0 -> ConsoleTab(minLevel, query, follow, catTick)
                1 -> AppLogTab(minLevel, query, follow, appTick)
                2 -> CrashTab()
                3 -> AnalysisTab(appTick)
                else -> DeviceTab()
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
private fun ConsoleTab(minLevel: LogLevel, query: String, follow: Boolean, tick: Long) {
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
        modifier = Modifier.fillMaxSize().background(Color(0x66000000)),
        contentPadding = PaddingValues(8.dp)
    ) {
        items(filtered) { line ->
            Text(
                text = line,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = logcatColor(line),
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppLogTab(minLevel: LogLevel, query: String, follow: Boolean, tick: Long) {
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
        modifier = Modifier.fillMaxSize().background(Color(0x66000000)),
        contentPadding = PaddingValues(8.dp)
    ) {
        items(entries, key = { it.id }) { entry -> AppLogRow(entry) }
    }
}

@Composable
private fun AppLogRow(entry: LogEntry) {
    Column(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
        Text(
            text = "${QfLog.formatTime(entry.timeMillis)} ${entry.level.letter} ${entry.tag}: ${entry.message}",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            color = levelColor(entry.level),
            maxLines = 8,
            overflow = TextOverflow.Ellipsis
        )
        if (entry.stackTrace != null) {
            Text(
                text = entry.stackTrace!!.lineSequence().take(10).joinToString("\n"),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                lineHeight = 12.sp,
                color = levelColor(entry.level).copy(alpha = 0.75f),
                maxLines = 10,
                overflow = TextOverflow.Ellipsis
            )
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
        items(files) { file ->
            val open = expanded == file.name
            QfSurface(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.BugReport, null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(file.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("${file.length() / 1024}KB", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { expanded = if (open) null else file.name }) {
                            Text(if (open) "收起" else "查看")
                        }
                    }
                    if (open) {
                        SelectionContainer {
                            Text(
                                text = content.take(20000),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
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
    }
}

@Composable
private fun AnalysisTab(tick: Long) {
    val context = LocalContext.current
    var manual by remember { mutableIntStateOf(0) }
    val summary = remember(tick, manual) { LogAnalyzer.summarize(QfLog.snapshot(limit = 4000)) }
    val text = remember(summary) { summary.toText() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("日志分析（近 ${summary.total} 条）", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        SelectionContainer {
            Text(text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { manual++ }) { Text("重新分析") }
            OutlinedButton(onClick = { copyToClipboard(context, text) }) { Text("复制结论") }
        }
        Spacer(Modifier.height(20.dp))
        Text("判定说明", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "· E/F 计数持续增长说明有确定性缺陷，优先看“崩溃”与最近错误原文。\n" +
                "· W 集中出现且伴随主线程卡顿，多为阻塞主线程的 I/O。\n" +
                "· 重复报错达到 3 次即列入条目，常见于网络、解码、文件权限。",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                report = QfLog.environmentReport(context) + "\n主线程最大卡顿: ${LogGuard.maxStall()}ms\n"
                maxStall = LogGuard.maxStall()
                copyToClipboard(context, report)
            }) { Text("刷新并复制") }
            OutlinedButton(onClick = { copyToClipboard(context, report) }) { Text("复制") }
        }
        Spacer(Modifier.height(12.dp))
        SelectionContainer {
            Text(report, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp)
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
        Text(title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(body, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun levelColor(level: LogLevel): Color = when (level) {
    LogLevel.V -> Color(0xFF9E9E9E)
    LogLevel.D -> Color(0xFF64B5F6)
    LogLevel.I -> Color(0xFF81C784)
    LogLevel.W -> Color(0xFFFFB74D)
    LogLevel.E, LogLevel.F -> Color(0xFFE57373)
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

private fun logcatColor(line: String): Color = levelColor(logcatLevel(line) ?: LogLevel.V)

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("qingfeng-log", text))
}