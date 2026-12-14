package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.ui.theme.QfButton as Button

data class PingResult(val host: String, val latency: Long, val success: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedScreen(navController: NavController) {
    val context = LocalContext.current
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(listOf<PingResult>()) }
    var currentHost by remember { mutableStateOf("") }
    var avgLatency by remember { mutableFloatStateOf(0f) }
    var minLatency by remember { mutableLongStateOf(Long.MAX_VALUE) }
    var maxLatency by remember { mutableLongStateOf(0L) }
    var history by remember { mutableStateOf(listOf<Long>()) }

    val testHosts = listOf(
        "www.baidu.com" to "百度",
        "www.qq.com" to "腾讯",
        "www.taobao.com" to "淘宝",
        "www.jd.com" to "京东",
        "www.bilibili.com" to "B站",
        "8.8.8.8" to "Google DNS",
        "1.1.1.1" to "Cloudflare",
    )

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        results = emptyList()
        history = emptyList()
        minLatency = Long.MAX_VALUE
        maxLatency = 0L

        for ((host, name) in testHosts) {
            if (!isActive) break
            currentHost = name
            val result = withContext(Dispatchers.IO) {
                pingHost(host)
            }
            results = results + result
            if (result.success) {
                history = history + result.latency
                if (result.latency < minLatency) minLatency = result.latency
                if (result.latency > maxLatency) maxLatency = result.latency
            }
            delay(300)
        }

        val successful = results.filter { it.success }
        avgLatency = if (successful.isNotEmpty()) successful.map { it.latency }.average().toFloat() else 0f
        running = false
        currentHost = ""
        if (successful.isNotEmpty()) StatusNotifier.show(context, "测速完成", "平均延迟 ${avgLatency.toInt()} ms，成功 ${successful.size}/${testHosts.size}", 7202, StatusNotifier.Feature.SPEED)
    }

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
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            // 主显示
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                val progress = if (results.isNotEmpty()) results.size.toFloat() / testHosts.size else 0f
                CircularProgressIndicator(
                    progress = com.toolbox.allinone.ui.animation.safeProgress(progress),
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 10.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (running) {
                        Text(currentHost, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("${results.size}/${testHosts.size}", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        Text("测试中...", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                    } else if (results.isNotEmpty()) {
                        Text("${avgLatency.toInt()}", fontSize = 48.sp, fontWeight = FontWeight.Bold)
                        Text("ms 平均延迟", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Icon(Icons.Default.Speed, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text("点击开始", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 统计
            if (results.isNotEmpty() && !running) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatCard("最快", "${if (minLatency == Long.MAX_VALUE) "-" else minLatency}ms", Color(0xFF4CAF50))
                    StatCard("平均", "${avgLatency.toInt()}ms", Color(0xFF2196F3))
                    StatCard("最慢", "${if (maxLatency == 0L) "-" else maxLatency}ms", Color(0xFFFF9800))
                }

                Spacer(Modifier.height(12.dp))

                // 延迟图
                ElevatedCard(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                        if (history.size < 2) return@Canvas
                        val maxVal = history.max().toFloat().coerceAtLeast(1f)
                        val step = size.width / (history.size - 1)
                        val path = Path()
                        history.forEachIndexed { i, v ->
                            val x = i * step
                            val y = size.height - (v / maxVal * size.height)
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = Color(0xFF2196F3), style = Stroke(3f, cap = StrokeCap.Round))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 结果列表
            if (results.isNotEmpty()) {
                Text("测试结果", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }

            results.forEach { result ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (result.success) Icons.Default.CheckCircle else Icons.Default.Error,
                        null, modifier = Modifier.size(18.dp),
                        tint = if (result.success) Color(0xFF4CAF50) else Color(0xFFF44336)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(result.host, modifier = Modifier.weight(1f), fontSize = 13.sp)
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

            Spacer(Modifier.weight(1f))

            // 控制按钮
            Button(
                onClick = { running = true },
                enabled = !running,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (running) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("测试中...")
                } else {
                    Icon(Icons.Default.Speed, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("开始测试")
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun pingHost(host: String): PingResult {
    return try {
        val socket = Socket()
        val start = System.currentTimeMillis()
        socket.connect(InetSocketAddress(host, 80), 3000)
        val latency = System.currentTimeMillis() - start
        socket.close()
        PingResult(host, latency, true)
    } catch (e: Exception) {
        PingResult(host, 0, false)
    }
}
