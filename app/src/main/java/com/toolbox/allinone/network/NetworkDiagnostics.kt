package com.toolbox.allinone.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/** One ping/DNS/TCP probe result. Kept plain so the Compose layer stays dumb. */
data class NetworkProbeResult(
    val target: String,
    val label: String,
    val success: Boolean,
    val latencyMs: Long?,
    val detail: String,
)

object NetworkDiagnostics {

    suspend fun ping(host: String): NetworkProbeResult = withContext(Dispatchers.IO) {
        val target = host.trim()
        if (target.isEmpty()) return@withContext NetworkProbeResult(target, target, false, null, "请输入主机名或 IP")
        val start = System.nanoTime()
        val shell = runCatching { pingWithSystemBinary(target) }.getOrNull()
        if (shell != null) {
            val elapsed = (System.nanoTime() - start) / 1_000_000
            return@withContext NetworkProbeResult(target, target, true, shell.first, shell.second)
        }
        // Some ROMs block the ping binary for apps. Fall back to a TCP handshake on 443/80.
        val tcp = runCatching { tcpFallback(target) }.getOrNull()
        if (tcp != null) {
            return@withContext NetworkProbeResult(target, target, true, tcp, "ping 不可用，已用 TCP 443 回退")
        }
        NetworkProbeResult(target, target, false, null, "超时或不可达")
    }

    suspend fun dns(host: String): NetworkProbeResult = withContext(Dispatchers.IO) {
        val target = host.trim()
        if (target.isEmpty()) return@withContext NetworkProbeResult(target, target, false, null, "请输入域名")
        val start = System.nanoTime()
        val addresses = runCatching { InetAddress.getAllByName(target) }.getOrNull()
        val elapsed = (System.nanoTime() - start) / 1_000_000
        val list = addresses?.mapNotNull { it.hostAddress }?.distinct().orEmpty()
        if (list.isEmpty()) {
            NetworkProbeResult(target, target, false, null, "解析失败")
        } else {
            val detail = buildString {
                append(list.take(4).joinToString("\n"))
                if (list.size > 4) append("\n等 ${list.size} 个地址")
            }
            NetworkProbeResult(target, target, true, elapsed, detail)
        }
    }

    suspend fun tcp(host: String, port: Int): NetworkProbeResult = withContext(Dispatchers.IO) {
        val target = host.trim()
        if (target.isEmpty()) return@withContext NetworkProbeResult(target, "$target:$port", false, null, "请输入主机名或 IP")
        if (port !in 1..65535) return@withContext NetworkProbeResult(target, "$target:$port", false, null, "端口需在 1–65535")
        val start = System.nanoTime()
        val ok = runCatching {
            Socket().use { socket -> socket.connect(InetSocketAddress(target, port), 3_000) }
        }.isSuccess
        val elapsed = (System.nanoTime() - start) / 1_000_000
        NetworkProbeResult(target, "$target:$port", ok, if (ok) elapsed else null, if (ok) "TCP 连接成功" else "连接失败或超时")
    }

    private fun pingWithSystemBinary(host: String): Pair<Long, String>? {
        val process = ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "2", host)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exit = process.waitFor()
        if (exit != 0) return null
        val match = Regex("time[=<]\\s*([0-9.]+)\\s*ms").find(output) ?: return null
        val time = match.groupValues.getOrNull(1)?.toDoubleOrNull() ?: return null
        return time.toLong() to "ICMP 可达"
    }

    private fun tcpFallback(host: String): Long? {
        for (port in intArrayOf(443, 80)) {
            val start = System.nanoTime()
            val ok = runCatching {
                Socket().use { it.connect(InetSocketAddress(host, port), 2_000) }
            }.isSuccess
            if (ok) return (System.nanoTime() - start) / 1_000_000
        }
        return null
    }
}

fun formatProbeLatency(value: Long?): String = when {
    value == null -> "—"
    value < 1 -> "<1 ms"
    else -> "${value.coerceAtLeast(0)} ms"
}
