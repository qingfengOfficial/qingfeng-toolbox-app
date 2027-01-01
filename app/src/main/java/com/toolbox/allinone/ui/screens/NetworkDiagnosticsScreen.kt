package com.toolbox.allinone.ui.screens

import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfTintedSurface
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.navigation.NavController
import com.toolbox.allinone.network.DnsLookup
import com.toolbox.allinone.network.DnsQueryResult
import com.toolbox.allinone.network.DnsRecordType
import com.toolbox.allinone.network.DnsResolverChoice
import com.toolbox.allinone.network.IpSubnetCalculator
import com.toolbox.allinone.network.IpSubnetInfo
import com.toolbox.allinone.network.NetworkDiagnostics
import com.toolbox.allinone.network.NetworkProbeResult
import com.toolbox.allinone.network.WakeOnLan
import com.toolbox.allinone.network.formatProbeLatency
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.ui.theme.QfTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator



private enum class DiagMode(val label: String) {
    PING("Ping"),
    DNS("DNS"),
    TCP("TCP 端口"),
    SUBNET("IP 子网"),
    WOL("唤醒"),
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
    var mac by remember { mutableStateOf("") }
    var broadcast by remember { mutableStateOf(WakeOnLan.DEFAULT_BROADCAST) }
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<NetworkProbeResult>>(emptyList()) }
    var dnsRecordType by remember { mutableStateOf(DnsRecordType.A) }
    var dnsResolver by remember { mutableStateOf(DnsResolverChoice.SYSTEM) }
    var dnsResults by remember { mutableStateOf<List<DnsQueryResult>>(emptyList()) }
    var current by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun switchMode(next: DiagMode) {
        if (running) return
        mode = next
        error = null
        results = emptyList()
        dnsResults = emptyList()
        when (next) {
            DiagMode.PING -> host = pingPresets.first().host
            DiagMode.DNS -> host = dnsPresets.first().host
            DiagMode.TCP -> {
                host = tcpPresets.first().host
                port = tcpPresets.first().port?.toString() ?: "443"
            }
            DiagMode.SUBNET -> Unit
            DiagMode.WOL -> {
                mac = ""
                broadcast = WakeOnLan.DEFAULT_BROADCAST
            }
        }
    }

    fun start() {
        if (running || mode == DiagMode.SUBNET) return
        if (mode == DiagMode.WOL) {
            if (WakeOnLan.parseMac(mac) == null) {
                error = "MAC 地址格式不正确，例如 AA:BB:CC:DD:EE:FF"
                return
            }
            error = null
            running = true
            results = emptyList()
            job = scope.launch {
                current = "魔术包"
                val startedAt = System.currentTimeMillis()
                val result = WakeOnLan.send(mac, broadcast)
                val latency = System.currentTimeMillis() - startedAt
                val target = broadcast.trim().ifBlank { WakeOnLan.DEFAULT_BROADCAST }
                results = listOf(
                    NetworkProbeResult(
                        target = "$target:${WakeOnLan.DEFAULT_PORT}",
                        label = mac.trim().uppercase(),
                        success = result.isSuccess,
                        latencyMs = latency,
                        detail = result.getOrElse { it.message ?: "发送失败" },
                    )
                )
                running = false
                current = ""
                StatusNotifier.show(
                    context,
                    if (result.isSuccess) "唤醒包已发送" else "唤醒包发送失败",
                    result.getOrElse { it.message ?: "发送失败" },
                    7204,
                    StatusNotifier.Feature.SPEED,
                )
            }
            return
        }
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
        dnsResults = emptyList()
        job = scope.launch {
            val targets = when (mode) {
                DiagMode.PING -> pingPresets.map { it.host }.let { if (cleanHost in it) it else listOf(cleanHost) }
                DiagMode.DNS -> if (dnsRecordType == DnsRecordType.A && dnsResolver == DnsResolverChoice.SYSTEM) {
                    dnsPresets.map { it.host }.let { if (cleanHost in it) it else listOf(cleanHost) }
                } else {
                    listOf(cleanHost)
                }
                DiagMode.TCP -> listOf(cleanHost)
                DiagMode.SUBNET, DiagMode.WOL -> emptyList()
            }
            for ((index, target) in targets.withIndex()) {
                if (!isActive) break
                current = target
                val result = when (mode) {
                    DiagMode.PING -> NetworkDiagnostics.ping(target)
                    DiagMode.DNS -> {
                        val dns = withContext(Dispatchers.IO) {
                            DnsLookup.query(target, dnsRecordType, dnsResolver)
                        }
                        dnsResults = dnsResults + dns
                        NetworkProbeResult(
                            target = target,
                            label = "${dnsRecordType.label} · ${dnsResolver.label}",
                            success = dns.success,
                            latencyMs = dns.latencyMs,
                            detail = if (dns.success) {
                                dns.answers.joinToString("\n") { "${it.type} ${it.data} (TTL ${it.ttl})" }
                            } else {
                                dns.message
                            },
                        )
                    }
                    DiagMode.TCP -> NetworkDiagnostics.tcp(target, portValue ?: 443)
                    DiagMode.SUBNET -> NetworkProbeResult(target, target, false, null, "子网模式不执行网络探测")
                    DiagMode.WOL -> NetworkProbeResult(target, target, false, null, "唤醒模式独立发送")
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
                    IconButton(onClick = { results = emptyList(); dnsResults = emptyList(); error = null }) {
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
                                        DiagMode.SUBNET -> Icons.Default.Calculate
                                        DiagMode.WOL -> Icons.Default.PowerSettingsNew
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }
                }
            }

            if (mode == DiagMode.SUBNET) {
                item {
                    IpSubnetPanel()
                }
            } else if (mode == DiagMode.WOL) {
                item {
                    MochiTextField(
                        value = mac,
                        onValueChange = { mac = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "AA:BB:CC:DD:EE:FF",
                        singleLine = true,
                        leading = { Icon(Icons.Default.Memory, null) },
                    )
                }
                item {
                    MochiTextField(
                        value = broadcast,
                        onValueChange = { broadcast = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "广播地址",
                        singleLine = true,
                        leading = { Icon(Icons.Default.Wifi, null) },
                    )
                }
                item {
                    Text(
                        "发送 UDP 9 端口魔术包（102 字节）。手机与目标电脑需在同一局域网，且电脑 BIOS/网卡已开启 Wake on LAN；跨网段或路由器隔离时需填写对应子网广播地址。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
            item {
                MochiTextField(
                    value = host,
                    onValueChange = { host = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = if (mode == DiagMode.DNS) "域名" else "主机名或 IP",
                    singleLine = true,
                    leading = { Icon(Icons.Default.Language, null) },
                )
            }

            if (mode == DiagMode.TCP) {
                item {
                    MochiTextField(
                        value = port,
                        onValueChange = { port = it.filter { ch -> ch.isDigit() }.take(5) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "端口",
                        singleLine = true,
                        leading = { Icon(Icons.Default.Numbers, null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }

            if (mode == DiagMode.DNS) {
                item {
                    Text("记录类型", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DnsRecordType.entries.forEach { type ->
                            if (dnsRecordType == type) {
                                MochiChip(
                                    label = type.label,
                                    selected = false,
                                    onClick = { if (!running) dnsRecordType = type },
                                    leadingIcon = {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                )
                            } else {
                                MochiChip(
                                    label = type.label,
                                    selected = false,
                                    onClick = { if (!running) dnsRecordType = type },
                                )
                            }
                        }
                    }
                }
                item {
                    Text("DNS 解析器", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DnsResolverChoice.entries.forEach { choice ->
                            MochiChip(
                                label = choice.label,
                                selected = false,
                                onClick = { if (!running) dnsResolver = choice },
                            )
                        }
                    }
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
                        DiagMode.SUBNET, DiagMode.WOL -> emptyList()
                    }
                    presets.take(3).forEach { preset ->
                        MochiChip(
                            label = preset.label,
                            selected = false,
                            onClick = {
                                host = preset.host
                                preset.port?.let { port = it.toString() }
                            },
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
                            Text(if (mode == DiagMode.WOL) "发送中…" else "诊断中…")
                        } else {
                            Icon(if (mode == DiagMode.WOL) Icons.Default.PowerSettingsNew else Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (mode == DiagMode.WOL) "发送唤醒包" else "开始诊断")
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
                        when (mode) {
                            DiagMode.DNS -> "解析结果"
                            DiagMode.WOL -> "唤醒结果"
                            else -> "诊断结果"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (mode == DiagMode.DNS && dnsResults.isNotEmpty()) {
                    items(dnsResults) { dns ->
                        DnsResultCard(dns)
                    }
                } else {
                    items(results) { result ->
                        ResultCard(result)
                    }
                }
            } else if (!running) {
                item {
                    EmptyHint(mode)
                }
            }
            }
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    QfSurface(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ResultCard(result: NetworkProbeResult) {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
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
private fun DnsResultCard(dns: DnsQueryResult) {
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    dns.host,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${dns.type.label} · ${dns.latencyMs} ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                dns.resolver.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                dns.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (dns.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            if (dns.answers.isNotEmpty()) {
                dns.answers.forEach { answer ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${answer.type} · TTL ${answer.ttl}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                answer.data,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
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
                DiagMode.SUBNET -> Icons.Default.Calculate
                DiagMode.WOL -> Icons.Default.PowerSettingsNew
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
                DiagMode.SUBNET -> "输入 IPv4 / IPv6 地址或 CIDR 前缀，计算子网地址范围与可用主机数。"
                DiagMode.WOL -> "输入网卡 MAC 发送 Wake-on-LAN 魔术包，远程唤醒同一局域网内的电脑。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val subnetPresets = listOf(
    "192.168.1.10/24",
    "10.0.0.0/8",
    "172.16.5.9/20",
    "2001:db8::1/64",
)

private fun broadcastDisplay(info: IpSubnetInfo): String {
    info.broadcastAddress?.let { return it }
    return if (info.family == "IPv4") "无（点对点 / 单主机前缀不保留广播地址）" else "无（IPv6 不设广播地址）"
}

@Composable
private fun IpSubnetPanel() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf(subnetPresets.first()) }
    var info by remember { mutableStateOf(runCatching { IpSubnetCalculator.calculate(input) }.getOrNull()) }
    var error by remember { mutableStateOf<String?>(null) }

    fun calculate() {
        runCatching { IpSubnetCalculator.calculate(input) }
            .onSuccess { info = it; error = null }
            .onFailure { info = null; error = it.message ?: "无法解析该地址" }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MochiTextField(
            value = input,
            onValueChange = { input = it; error = null },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "例如 192.168.1.10/24",
            singleLine = true,
            supportingText = "支持 IPv4、IPv6 与 CIDR；不带前缀时按单主机 /32 或 /128 处理",
            leading = { Icon(Icons.Default.Language, null) },
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("示例", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                subnetPresets.forEach { preset ->
                    MochiChip(
                        label = preset,
                        selected = false,
                        onClick = {
                            input = preset
                            runCatching { IpSubnetCalculator.calculate(preset) }
                                .onSuccess { info = it; error = null }
                                .onFailure { info = null; error = it.message }
                        },
                    )
                }
            }
        }

        Button(
            onClick = ::calculate,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(Icons.Default.Calculate, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("计算子网")
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        info?.let { result ->
            val summary = buildString {
                appendLine("${result.family} ${result.networkCidr}")
                appendLine("地址类型：${result.category}")
                appendLine("网络地址：${result.networkAddress}")
                appendLine("广播地址：${broadcastDisplay(result)}")
                appendLine("可用主机范围：${result.firstUsable} – ${result.lastUsable}")
                appendLine("子网掩码：${result.netmask}")
                appendLine("反掩码：${result.hostMask}")
                appendLine("地址总数：${IpSubnetCalculator.formatCount(result.totalAddresses)}")
                appendLine("可用主机数：${IpSubnetCalculator.formatCount(result.usableAddresses)}")
            }.trim()
            QfTintedSurface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                result.networkCidr,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                "${result.family} · ${result.category}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(summary))
                            Toast.makeText(context, "已复制子网信息", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.ContentCopy, "复制子网信息", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryTile("地址族", result.family, Color(0xFF2196F3), Modifier.weight(1f))
                        SummaryTile("前缀长度", "/${result.prefixLength}", Color(0xFF4CAF50), Modifier.weight(1f))
                    }
                }
            }

            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("子网详情", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    SubnetDetailRow("网络地址", result.networkAddress)
                    SubnetDetailRow("广播地址", broadcastDisplay(result), mono = result.broadcastAddress != null)
                    SubnetDetailRow("可用主机范围", "${result.firstUsable} – ${result.lastUsable}")
                    SubnetDetailRow("子网掩码", result.netmask)
                    SubnetDetailRow("反掩码（通配符）", result.hostMask)
                    SubnetDetailRow("地址总数", "${IpSubnetCalculator.formatCount(result.totalAddresses)} 个")
                    SubnetDetailRow("可用主机数", "${IpSubnetCalculator.formatCount(result.usableAddresses)} 个")
                }
            }

            Text(
                "计算规则：IPv4 /31 按点对点链路保留 2 个可用地址，/32 为单主机；IPv6 不设广播地址，前缀的全零地址作为子网路由器任播，因此可用主机数比地址总数少 1。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SubnetDetailRow(label: String, value: String, mono: Boolean = true) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}
