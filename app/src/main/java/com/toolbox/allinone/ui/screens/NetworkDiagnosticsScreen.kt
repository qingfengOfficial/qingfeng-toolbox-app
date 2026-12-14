package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.network.NetworkDiagnostics
import com.toolbox.allinone.network.NetworkProbeResult
import com.toolbox.allinone.network.formatProbeLatency
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.ui.theme.QfTopAppBar
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton

private enum class DiagMode(val label: String) {
    PING("Ping"),
    DNS("DNS"),
    TCP("TCP 端口"),
}

private data class TargetPreset(val label: String, val host: String, val port: Int? = null)

private val pingPresets = listOf(
    TargetPreset("百度", "www.baidu.com"),
    TargetPreset("腾讯", "www.qq.com"),
    TargetPreset("淘宝", "www.taobao.com"),
    TargetPreset("京东", "www.jd.com"),
    TargetPreset("B站", "www.bilibili.com"),
    TargetPreset("Google DNS", "8.8.8.8"),
    TargetPreset("Cloudflare", "1.1.1.1"),
)

private val dnsPresets = listOf(
    TargetPreset("百度", "www.baidu.com"),
    TargetPreset("腾讯", "www.qq.com"),
    TargetPreset("GitHub", "github.com"),
    TargetPreset("Cloudflare", "cloudflare.com"),
    TargetPreset("Google", "www.google.com"),
)

private val tcpPresets = listOf(
    TargetPreset("百度 443", "www.baidu.com", 443),
    TargetPreset("腾讯 443", "www.qq.com", 443),
    TargetPreset("GitHub 443", "github.com", 443),
    TargetPreset("Google DNS 53", "8.8.8.8", 53),
    TargetPreset("Cloudflare 53", "1.1.1.1", 53),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkDiagnosticsScreen(navController: NavController) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(DiagMode.PING) }
    var host by remember { mutableStateOf(pingPresets.first().host) }
    var port by remember { mutableStateOf("443") }
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<NetworkProbeResult>>(emptyList()) }
    var current by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun switchMode(next: DiagMode) {
        if (running) return
        mode = next
        error = null
        results = emptyList()
        when (next) {
            DiagMode.PING -> host = pingPresets.first().host
            DiagMode.DNS -> host = dnsPresets.first().host
            DiagMode.TCP -> {
                host = tcpPresets.first().host
                port = tcpPresets.first().port?.toString() ?: "443"
            }
        }
    }

    fun start() {
        if (running) return
        val cleanHost = host.trim().removePrefix("http://").removePrefix("https://").substringBefore('/')
        if (cleanHost.isBlank()) {
            error = "请输入主机名或 IP"
            return
        }
        val portValue = if (mode == DiagMode.TCP) port.toIntOrNull() else null
        if (mode == DiagMode.TCP && (portValue == null || portValue !in 1..65535)) {
            error = "端口需为 1–65535 的数字"
            return
        }
        error = null
        running = true
        results = emptyList()
        job = scope.launch {
            val targets = when (mode) {
                DiagMode.PING -> pingPresets.map { it.host }.let { if (cleanHost in it) it else listOf(cleanHost) }
                DiagMode.DNS -> dnsPresets.map { it.host }.let { if (cleanHost in it) it else listOf(cleanHost) }
                DiagMode.TCP -> listOf(cleanHost)
            }
            for ((index, target) in targets.withIndex()) {
                if (!isActive) break
                current = target
                val result = when (mode) {
                    DiagMode.PING -> NetworkDiagnostics.ping(target)
                    DiagMode.DNS -> NetworkDiagnostics.dns(target)
                    DiagMode.TCP -> NetworkDiagnostics.tcp(target, portValue ?: 443)
                }
                results = results + result
                if (index < targets.lastIndex) delay(220)
            }
            running = false
            current = ""
            val success = results.count { it.success }
            if (results.isNotEmpty()) {
                StatusNotifier.show(
                    context,
                    "网络诊断完成",
                    "成功 $success/${results.size}，模式 ${mode.label}",
                    7203,
                    StatusNotifier.Feature.SPEED,
                )
            }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("网络诊断") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { results = emptyList(); error = null }) {
                        Icon(Icons.Default.Refresh, "清空结果")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                TabRow(selectedTabIndex = mode.ordinal) {
                    DiagMode.entries.forEach { item ->
                        Tab(
                            selected = mode == item,
                            onClick = { switchMode(item) },
                            text = { Text(item.label) },
                            icon = {
                                Icon(
                                    when (item) {
                                        DiagMode.PING -> Icons.Default.NetworkCheck
                                        DiagMode.DNS -> Icons.Default.Dns
                                        DiagMode.TCP -> Icons.Default.Lan
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text(if (mode == DiagMode.DNS) "域名" else "主机名或 IP") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Language, null) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (mode == DiagMode.TCP) {
                item {
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("端口") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        leadingIcon = { Icon(Icons.Default.Numbers, null) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                Text("常用目标", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val presets = when (mode) {
                        DiagMode.PING -> pingPresets
                        DiagMode.DNS -> dnsPresets
                        DiagMode.TCP -> tcpPresets
                    }
                    presets.take(3).forEach { preset ->
                        AssistChip(
                            onClick = {
                                host = preset.host
                                preset.port?.let { port = it.toString() }
                            },
                            label = { Text(preset.label) },
                        )
                    }
                }
            }

            item {
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = ::start,
                        enabled = !running,
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        if (running) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("诊断中…")
                        } else {
                            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("开始诊断")
                        }
                    }
                    if (running) {
                        OutlinedButton(onClick = { job?.cancel(); job = null; running = false; current = "" }, modifier = Modifier.height(48.dp)) {
                            Icon(Icons.Default.Stop, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("停止")
                        }
                    }
                }
            }

            if (running) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        "正在测试 ${current.ifBlank { "…" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            if (results.isNotEmpty()) {
                item {
                    val ok = results.count { it.success }
                    val latencies = results.mapNotNull { it.latencyMs }
                    val avg = if (latencies.isEmpty()) null else latencies.average().toLong()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SummaryTile("成功", "$ok/${results.size}", Color(0xFF4CAF50), Modifier.weight(1f))
                        SummaryTile("平均延迟", formatProbeLatency(avg), Color(0xFF2196F3), Modifier.weight(1f))
                        SummaryTile("模式", mode.label, Color(0xFF9C27B0), Modifier.weight(1f))
                    }
                }
                item {
                    Text(
                        if (mode == DiagMode.DNS) "解析结果" else "诊断结果",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(results) { result ->
                    ResultCard(result)
                }
            } else if (!running) {
                item {
                    EmptyHint(mode)
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ResultCard(result: NetworkProbeResult) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(
                if (result.success) Icons.Default.CheckCircle else Icons.Default.Error,
                null,
                tint = if (result.success) Color(0xFF4CAF50) else Color(0xFFF44336),
                modifier = Modifier.size(20.dp).padding(top = 2.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(result.target, fontWeight = FontWeight.Medium, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(
                        formatProbeLatency(result.latencyMs),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            !result.success -> Color(0xFFF44336)
                            (result.latencyMs ?: 999) < 100 -> Color(0xFF4CAF50)
                            (result.latencyMs ?: 999) < 300 -> Color(0xFFFFC107)
                            else -> Color(0xFFFF9800)
                        },
                    )
                }
                Text(result.detail, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

@Composable
private fun EmptyHint(mode: DiagMode) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            when (mode) {
                DiagMode.PING -> Icons.Default.NetworkCheck
                DiagMode.DNS -> Icons.Default.Dns
                DiagMode.TCP -> Icons.Default.Lan
            },
            null,
            modifier = Modifier.size(46.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            when (mode) {
                DiagMode.PING -> "向多个目标发送 ICMP / TCP 回退探测，查看延迟与连通性。"
                DiagMode.DNS -> "解析域名并列出返回的 IP 地址与耗时。"
                DiagMode.TCP -> "检测目标主机的指定端口是否可以建立 TCP 连接。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
