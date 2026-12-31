package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfTopAppBar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.ui.theme.QfButton as Button
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import kotlin.math.abs
import kotlin.math.max
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator



data class PingResult(val host: String, val latency: Long, val success: Boolean)

private val latencyTargets = listOf(
    "www.baidu.com" to "国内站点 1",
    "www.qq.com" to "国内站点 2",
    "www.taobao.com" to "国内站点 3",
    "www.jd.com" to "国内站点 4",
    "www.bilibili.com" to "国内站点 5",
    "8.8.8.8" to "公共解析 A",
    "1.1.1.1" to "公共解析 B",
)

private fun targetLabel(host: String): String =
    latencyTargets.firstOrNull { it.first == host }?.second ?: "测速节点"

private data class DownloadOutcome(
    val bytes: Long,
    val avgMbps: Float,
    val elapsedMs: Long,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedScreen(navController: NavController) {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("网速测试") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text("延迟与抖动") },
                    icon = { Icon(Icons.Default.NetworkCheck, null, Modifier.size(18.dp)) }
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text("下载测速") },
                    icon = { Icon(Icons.Default.Download, null, Modifier.size(18.dp)) }
                )
            }
            if (tab == 0) LatencyTestTab() else DownloadTestTab()
        }
    }
}

@Composable
private fun LatencyTestTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(listOf<PingResult>()) }
    var currentHost by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    val successful = results.filter { it.success }
    val avg = if (successful.isNotEmpty()) successful.map { it.latency }.average().toFloat() else 0f
    val fastest = successful.minOfOrNull { it.latency } ?: 0L
    val slowest = successful.maxOfOrNull { it.latency } ?: 0L
    val jitter = if (successful.size >= 2) {
        successful.zipWithNext { a, b -> abs(a.latency - b.latency) }.average().toFloat()
    } else 0f
    val lossPercent = if (results.isEmpty()) 0f else (results.size - successful.size) * 100f / results.size

    fun start() {
        if (running) return
        results = emptyList()
        currentHost = ""
        running = true
        job = scope.launch {
            try {
                for ((host, _) in latencyTargets) {
                    if (!isActive) break
                    currentHost = host
                    val result = withContext(Dispatchers.IO) { probeTcp(host) }
                    results = results + result
                    if (isActive) delay(260)
                }
                if (isActive && results.isNotEmpty()) {
                    val ok = results.filter { it.success }
                    if (ok.isNotEmpty()) {
                        val mean = ok.map { it.latency }.average().toInt()
                        StatusNotifier.show(
                            context,
                            "延迟测试完成",
                            "平均 ${mean} ms，成功 ${ok.size}/${results.size}",
                            7202,
                            StatusNotifier.Feature.SPEED
                        )
                    }
                }
            } finally {
                running = false
                currentHost = ""
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        running = false
        currentHost = ""
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            when {
                                running -> "${results.size}/${latencyTargets.size}"
                                results.isNotEmpty() -> "${avg.toInt()} ms"
                                else -> "— ms"
                            },
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            when {
                                running -> "正在测试 ${targetLabel(currentHost)}"
                                results.isNotEmpty() -> "平均连接延迟 · 抖动 ${jitter.toInt()} ms · 丢包 ${lossPercent.toInt()}%"
                                else -> "依次测试国内站点与公共解析节点的连接耗时"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = { if (latencyTargets.isEmpty()) 0f else results.size.toFloat() / latencyTargets.size },
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        )
                    }
                }
            }

            if (results.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatCard("最快", if (fastest == 0L) "-" else "${fastest}ms", Color(0xFF4CAF50))
                        StatCard("平均", "${avg.toInt()}ms", Color(0xFF2196F3))
                        StatCard("抖动", "${jitter.toInt()}ms", Color(0xFF9C27B0))
                        StatCard("丢包", "${lossPercent.toInt()}%", if (lossPercent > 0f) Color(0xFFF44336) else Color(0xFF4CAF50))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "最慢 ${if (slowest == 0L) "-" else "${slowest}ms"} · 成功 ${successful.size}/${results.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (successful.size >= 2) {
                item {
                    QfSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text("延迟趋势", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            LatencyChart(
                                values = successful.map { it.latency },
                                modifier = Modifier.fillMaxWidth().height(110.dp)
                            )
                        }
                    }
                }
            }

            if (results.isEmpty()) {
                item {
                    Text(
                        "测试会对每个节点建立一次 TCP 连接并统计耗时，结果只反映当前网络状况；点击下方按钮开始。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(results, key = { it.host }) { result ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (result.success) Icons.Default.CheckCircle else Icons.Default.Error,
                            null,
                            modifier = Modifier.size(18.dp),
                            tint = if (result.success) Color(0xFF4CAF50) else Color(0xFFF44336)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(targetLabel(result.host), modifier = Modifier.weight(1f), fontSize = 13.sp)
                        Text(
                            if (result.success) "${result.latency}ms" else "超时",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = when {
                                !result.success -> Color(0xFFF44336)
                                result.latency < 100 -> Color(0xFF4CAF50)
                                result.latency < 300 -> Color(0xFFFFC107)
                                else -> Color(0xFFFF9800)
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { if (running) stop() else start() },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            if (running) {
                Icon(Icons.Default.Stop, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("停止测试")
            } else {
                Icon(Icons.Default.Speed, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("开始延迟测试")
            }
        }
    }
}

@Composable
private fun DownloadTestTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sizeOptions = listOf(2, 5, 10)
    var sizeMB by remember { mutableIntStateOf(5) }
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloaded by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var avgMbps by remember { mutableFloatStateOf(0f) }
    var currentMbps by remember { mutableFloatStateOf(0f) }
    var peakMbps by remember { mutableFloatStateOf(0f) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    var samples by remember { mutableStateOf(listOf<Float>()) }
    var job by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    fun reset() {
        progress = 0f
        downloaded = 0L
        totalBytes = 0L
        avgMbps = 0f
        currentMbps = 0f
        peakMbps = 0f
        elapsedMs = 0L
        error = null
        samples = emptyList()
    }

    fun start() {
        if (running) return
        reset()
        val bytes = sizeMB * 1024L * 1024L
        totalBytes = bytes
        running = true
        job = scope.launch {
            var connection: HttpURLConnection? = null
            try {
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        val conn = (URL("https://speed.cloudflare.com/__down?bytes=$bytes").openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 8000
                            readTimeout = 12000
                            setRequestProperty("Accept-Encoding", "identity")
                            setRequestProperty("Cache-Control", "no-cache")
                        }
                        connection = conn
                        conn.connect()
                        val code = conn.responseCode
                        if (code !in 200..299) error("HTTP $code")
                        val buffer = ByteArray(64 * 1024)
                        var readTotal = 0L
                        val startNs = System.nanoTime()
                        var lastReportNs = startNs
                        var lastBytes = 0L
                        conn.inputStream.use { input ->
                            while (isActive) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                readTotal += n
                                val now = System.nanoTime()
                                val dt = now - lastReportNs
                                if (dt >= 120_000_000L || readTotal >= bytes) {
                                    val totalSec = (now - startNs) / 1_000_000_000.0
                                    val instSec = dt / 1_000_000_000.0
                                    val avg = if (totalSec > 0.0) (readTotal * 8.0 / totalSec / 1_000_000.0).toFloat() else 0f
                                    val inst = if (instSec > 0.0) ((readTotal - lastBytes) * 8.0 / instSec / 1_000_000.0).toFloat() else 0f
                                    withContext(Dispatchers.Main.immediate) {
                                        downloaded = readTotal
                                        progress = (readTotal.toFloat() / bytes).coerceIn(0f, 1f)
                                        avgMbps = avg
                                        currentMbps = inst
                                        if (inst > peakMbps) peakMbps = inst
                                        elapsedMs = (totalSec * 1000).toLong()
                                        if (samples.size < 80) samples = samples + inst
                                    }
                                    lastReportNs = now
                                    lastBytes = readTotal
                                }
                            }
                        }
                        conn.disconnect()
                        connection = null
                        val totalSec = (System.nanoTime() - startNs) / 1_000_000_000.0
                        val finalAvg = if (totalSec > 0.0) (readTotal * 8.0 / totalSec / 1_000_000.0).toFloat() else 0f
                        DownloadOutcome(readTotal, finalAvg, (totalSec * 1000).toLong())
                    }.also { result ->
                        result.exceptionOrNull()?.let { e ->
                            if (e is CancellationException) throw e
                        }
                    }
                }
                outcome.onSuccess { done ->
                    if (isActive) {
                        downloaded = done.bytes
                        progress = 1f
                        avgMbps = done.avgMbps
                        currentMbps = done.avgMbps
                        peakMbps = max(peakMbps, done.avgMbps)
                        elapsedMs = done.elapsedMs
                        if (done.bytes > 0) {
                            StatusNotifier.show(
                                context,
                                "下载测速完成",
                                "平均 ${"%.1f".format(done.avgMbps)} Mbps · ${sizeMB} MB",
                                7202,
                                StatusNotifier.Feature.SPEED
                            )
                        }
                    }
                }.onFailure { e ->
                    if (e !is CancellationException) {
                        error = "测速节点不可用，请检查网络后重试"
                    }
                }
            } finally {
                runCatching { connection?.disconnect() }
                withContext(NonCancellable) {
                    withContext(Dispatchers.Main.immediate) { running = false }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        running = false
        currentMbps = 0f
    }

    val stopped = !running && downloaded > 0L && progress < 1f

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("测试大小", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            sizeOptions.forEach { option ->
                                MochiChip(
                                    label = "${option} MB",
                                    selected = sizeMB == option,
                                    onClick = { if (!running) { sizeMB = option; reset() } },
                                    enabled = !running,
                                )
                            }
                        }
                        Text(
                            "通过持续下载临时数据测量带宽，会消耗所选大小的流量；建议在 Wi-Fi 或流量充足时使用。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            if (avgMbps > 0f) "%.1f".format(avgMbps) else "—",
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Mbps · 平均下载速度",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (running) "实时 %.1f Mbps".format(currentMbps)
                                else if (stopped) "测速已停止"
                                else if (error != null) "测速失败"
                                else "等待开始",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${"%.1f".format(downloaded / 1048576.0)} / ${if (totalBytes > 0) "%.0f".format(totalBytes / 1048576.0) else sizeMB.toString()} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatCard("当前", if (running) "%.1f".format(currentMbps) else "—", Color(0xFF2196F3))
                    StatCard("峰值", if (peakMbps > 0f) "%.1f".format(peakMbps) else "—", Color(0xFF4CAF50))
                    StatCard("用时", if (elapsedMs > 0L) "%.1f".format(elapsedMs / 1000.0) + "s" else "—", Color(0xFFFF9800))
                }
            }
            if (samples.size >= 2) {
                item {
                    QfSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text("速度曲线 (Mbps)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            SpeedChart(
                                values = samples,
                                modifier = Modifier.fillMaxWidth().height(110.dp)
                            )
                        }
                    }
                }
            }
            if (samples.isEmpty() && !running) {
                item {
                    Text(
                        "下载过程中会显示实时速度、平均速度、峰值速度与速度曲线；停止后保留本次已测得的数据。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { if (running) stop() else start() },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            if (running) {
                Icon(Icons.Default.Stop, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("停止测速")
            } else {
                Icon(Icons.Default.Download, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("开始下载测速")
            }
        }
    }
}

@Composable
private fun LatencyChart(values: List<Long>, modifier: Modifier = Modifier) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline
    Canvas(modifier = modifier.padding(4.dp)) {
        if (values.size < 2) return@Canvas
        val maxValue = values.max().toFloat().coerceAtLeast(1f)
        val minValue = values.min().toFloat()
        val span = (maxValue - minValue).coerceAtLeast(1f)
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = index * step
            val y = size.height - ((value - minValue) / span) * (size.height * 0.85f) - size.height * 0.075f
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawLine(gridColor.copy(alpha = 0.2f), Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 1f)
        drawPath(path, color = lineColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        values.forEachIndexed { index, value ->
            val x = index * step
            val y = size.height - ((value - minValue) / span) * (size.height * 0.85f) - size.height * 0.075f
            drawCircle(lineColor, radius = 3.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
private fun SpeedChart(values: List<Float>, modifier: Modifier = Modifier) {
    val lineColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outline
    Canvas(modifier = modifier.padding(4.dp)) {
        if (values.size < 2) return@Canvas
        val maxValue = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { index, value ->
            val x = index * step
            val y = size.height - (value / maxValue) * (size.height * 0.85f) - size.height * 0.075f
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawLine(gridColor.copy(alpha = 0.2f), Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 1f)
        drawPath(path, color = lineColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        values.forEachIndexed { index, value ->
            val x = index * step
            val y = size.height - (value / maxValue) * (size.height * 0.85f) - size.height * 0.075f
            drawCircle(lineColor, radius = 2.5.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
fun StatCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun probeTcp(host: String): PingResult {
    var socket: Socket? = null
    return try {
        socket = Socket()
        val start = System.nanoTime()
        socket.connect(InetSocketAddress(host, 443), 3000)
        val latency = (((System.nanoTime() - start) / 1_000_000.0).toLong()).coerceAtLeast(1L)
        PingResult(host, latency, true)
    } catch (_: Exception) {
        PingResult(host, 0, false)
    } finally {
        runCatching { socket?.close() }
    }
}