package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.content.Context
import android.net.wifi.WifiManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

/**
 * Minimal DLNA/UPnP MediaRenderer controller.
 *
 * It deliberately does not implement a generic UPnP browser: only SSDP discovery,
 * AVTransport SetAVTransportURI and Play are used. The renderer must be on the same
 * LAN as the phone; the media URL must be an HTTP(S) direct URL because a TV cannot
 * receive the app's custom request headers.
 */
internal data class DlnaDevice(
    val id: String,
    val name: String,
    val location: String,
    val controlUrl: String,
    val serviceType: String,
    val model: String = "",
)

internal object DlnaCast {
    private const val SSDP_ADDRESS = "239.255.255.250"
    private const val SSDP_PORT = 1900
    private const val MAX_DESCRIPTION_BYTES = 512 * 1024
    private const val MAX_SOAP_BYTES = 64 * 1024

    suspend fun discover(context: Context, timeoutMs: Long = 2_800L): List<DlnaDevice> =
        withContext(Dispatchers.IO) {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val lock = wifi?.createMulticastLock("qf_dlna_discovery")?.apply {
                setReferenceCounted(false)
                runCatching { acquire() }
            }
            try {
                discoverOnLan(timeoutMs)
            } finally {
                if (lock?.isHeld == true) runCatching { lock.release() }
            }
        }

    fun cast(device: DlnaDevice, videoUrl: String, title: String): Result<Unit> = runCatching {
        require(isHttpUrl(videoUrl)) { "投屏只支持 HTTP(S) 视频直链；本地文件或需要请求头的视频无法直接投屏。" }
        val safeTitle = title.trim().ifBlank { "清风影厅" }.take(120)
        val metadata = didlMetadata(safeTitle, videoUrl)
        // Some renderers reject DIDL metadata even though they accept the bare URI. Try the
        // richer form first, then retry with empty metadata so older TVs still work.
        val setResult = runCatching {
            soap(
                device.controlUrl,
                device.serviceType,
                "SetAVTransportURI",
                "<InstanceID>0</InstanceID><CurrentURI>${escapeXml(videoUrl)}</CurrentURI>" +
                    "<CurrentURIMetaData>${escapeXml(metadata)}</CurrentURIMetaData>",
            )
        }
        if (setResult.isFailure) {
            soap(
                device.controlUrl,
                device.serviceType,
                "SetAVTransportURI",
                "<InstanceID>0</InstanceID><CurrentURI>${escapeXml(videoUrl)}</CurrentURI><CurrentURIMetaData></CurrentURIMetaData>",
            )
        }
        soap(
            device.controlUrl,
            device.serviceType,
            "Play",
            "<InstanceID>0</InstanceID><Speed>1</Speed>",
        )
    }

    fun stop(device: DlnaDevice): Result<Unit> = runCatching {
        soap(device.controlUrl, device.serviceType, "Stop", "<InstanceID>0</InstanceID>")
    }

    private fun discoverOnLan(timeoutMs: Long): List<DlnaDevice> {
        val socket = DatagramSocket().apply { soTimeout = 700 }
        val group = InetAddress.getByName(SSDP_ADDRESS)
        val request = buildString {
            append("M-SEARCH * HTTP/1.1\r\n")
            append("HOST: $SSDP_ADDRESS:$SSDP_PORT\r\n")
            append("MAN: \"ssdp:discover\"\r\n")
            append("MX: 2\r\n")
            append("ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n")
            append("\r\n")
        }.toByteArray(StandardCharsets.UTF_8)
        val deadline = System.currentTimeMillis() + timeoutMs.coerceIn(1_000L, 6_000L)
        val seen = linkedSetOf<String>()
        val devices = mutableListOf<DlnaDevice>()
        try {
            repeat(2) {
                runCatching { socket.send(DatagramPacket(request, request.size, group, SSDP_PORT)) }
            }
            while (System.currentTimeMillis() < deadline) {
                val buffer = ByteArray(8 * 1024)
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (_: Exception) {
                    break
                }
                val raw = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                val headers = parseHeaders(raw)
                val location = headers["location"].orEmpty().trim()
                if (location.isBlank() || !seen.add(location)) continue
                val device = runCatching { describe(location) }.getOrNull() ?: continue
                devices += device
                if (devices.size >= 20) break
            }
        } finally {
            runCatching { socket.close() }
        }
        return devices.distinctBy { it.controlUrl }.sortedBy { it.name.lowercase() }
    }

    private fun describe(location: String): DlnaDevice? {
        if (!isHttpUrl(location)) return null
        val connection = (URL(location).openConnection() as HttpURLConnection).apply {
            connectTimeout = 2_000
            readTimeout = 2_500
            requestMethod = "GET"
            instanceFollowRedirects = false
            setRequestProperty("Accept", "text/xml, application/xml;q=0.9, */*;q=0.8")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) return null
            val xml = connection.inputStream.use { readLimited(it, MAX_DESCRIPTION_BYTES) }
            val doc = parseXml(xml)
            val friendlyName = firstText(doc, "friendlyName").ifBlank { "DLNA 设备" }.take(80)
            val model = firstText(doc, "modelName").take(60)
            val urlBase = firstText(doc, "URLBase")
            val base = urlBase.ifBlank { location }
            var controlUrl = ""
            var serviceType = ""
            val services = doc.getElementsByTagNameNS("*", "service")
            for (index in 0 until services.length) {
                val service = services.item(index) as? Element ?: continue
                val type = childText(service, "serviceType")
                if (!type.contains("AVTransport", ignoreCase = true)) continue
                val control = childText(service, "controlURL")
                if (control.isBlank()) continue
                controlUrl = resolveUrl(base, control)
                serviceType = type
                break
            }
            if (controlUrl.isBlank() || serviceType.isBlank()) return null
            DlnaDevice(
                id = digest(location),
                name = friendlyName,
                location = location,
                controlUrl = controlUrl,
                serviceType = serviceType,
                model = model,
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun soap(controlUrl: String, serviceType: String, action: String, body: String): String {
        require(isHttpUrl(controlUrl)) { "电视控制地址无效。" }
        val envelope = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:$action xmlns:u="${escapeXml(serviceType)}">$body</u:$action>
  </s:Body>
</s:Envelope>"""
        val connection = (URL(controlUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 2_500
            readTimeout = 4_000
            requestMethod = "POST"
            doOutput = true
            instanceFollowRedirects = false
            setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
            setRequestProperty("SOAPACTION", "\"$serviceType#$action\"")
            setRequestProperty("Connection", "close")
        }
        return try {
            connection.outputStream.use { output ->
                output.write(envelope.toByteArray(StandardCharsets.UTF_8))
            }
            val code = connection.responseCode
            val input = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = input?.use { readLimited(it, MAX_SOAP_BYTES) }.orEmpty()
            if (code !in 200..299) {
                error("电视拒绝操作（HTTP $code）${response.take(120).let { if (it.isBlank()) "" else "：$it" }}")
            }
            response
        } finally {
            connection.disconnect()
        }
    }

    private fun didlMetadata(title: String, videoUrl: String): String =
        """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">
<item id="0" parentID="-1" restricted="1">
<dc:title>${escapeXml(title)}</dc:title>
<upnp:class>object.item.videoItem</upnp:class>
<res protocolInfo="http-get:*:video/*:*">${escapeXml(videoUrl)}</res>
</item>
</DIDL-Lite>"""

    private fun parseHeaders(raw: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        raw.lineSequence().drop(1).forEach { line ->
            val separator = line.indexOf(':')
            if (separator > 0) {
                val key = line.substring(0, separator).trim().lowercase()
                val value = line.substring(separator + 1).trim()
                if (key.isNotBlank() && value.isNotBlank()) result[key] = value
            }
        }
        return result
    }

    private fun parseXml(raw: String): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { isExpandEntityReferences = false }
        }
        return factory.newDocumentBuilder().parse(InputSource(raw.reader()))
    }

    private fun firstText(doc: Document, tag: String): String {
        val nodes = doc.getElementsByTagNameNS("*", tag)
        if (nodes.length > 0) return nodes.item(0)?.textContent.orEmpty().trim()
        return doc.getElementsByTagName(tag).item(0)?.textContent.orEmpty().trim()
    }

    private fun childText(parent: Element, tag: String): String {
        val nodes = parent.getElementsByTagNameNS("*", tag)
        if (nodes.length > 0) return nodes.item(0)?.textContent.orEmpty().trim()
        return parent.getElementsByTagName(tag).item(0)?.textContent.orEmpty().trim()
    }

    private fun resolveUrl(base: String, relative: String): String {
        val value = relative.trim()
        if (value.isBlank()) return ""
        return runCatching {
            if (value.startsWith("http://", true) || value.startsWith("https://", true)) value
            else URL(URL(base), value).toString()
        }.getOrDefault("")
    }

    private fun readLimited(input: InputStream, limit: Int): String {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= limit) { "电视返回内容超过限制。" }
            output.write(buffer, 0, count)
        }
        return output.toString(StandardCharsets.UTF_8.name())
    }

    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }.take(24)

    private fun escapeXml(value: String): String = buildString(value.length + 16) {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DlnaCastSheet(
    videoUrl: String,
    title: String,
    onDismiss: () -> Unit,
    onCast: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var devices by remember { mutableStateOf<List<DlnaDevice>>(emptyList()) }
    var scanning by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var castingId by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }

    fun refresh() {
        if (scanning) return
        scanning = true
        error = ""
        message = ""
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { DlnaCast.discover(context) } }
                .onSuccess { devices = it }
                .onFailure { error = it.message?.take(160) ?: "搜索电视失败。" }
            scanning = false
        }
    }

    LaunchedEffect(Unit) {
        runCatching { withContext(Dispatchers.IO) { DlnaCast.discover(context) } }
            .onSuccess { devices = it }
            .onFailure { error = it.message?.take(160) ?: "搜索电视失败。" }
        scanning = false
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Tv, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                }
                Column(Modifier.weight(1f)) {
                    Text("投屏到电视", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("同一 Wi-Fi 下的 DLNA / UPnP 电视", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = { refresh() }, enabled = !scanning) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(17.dp))
                    Text("刷新", Modifier.padding(start = 4.dp))
                }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title.ifBlank { "当前视频" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (videoUrl.isBlank()) "当前没有可投屏的视频地址。" else "只发送视频直链，不发送请求头、Cookie 或登录信息。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when {
                scanning -> {
                    Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("正在搜索同一局域网内的电视…", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                error.isNotBlank() -> Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                devices.isEmpty() -> {
                    Text("没有发现可用的电视。请确认电视已开机、与手机在同一 Wi-Fi，并开启 DLNA/投屏功能。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> {
                    devices.forEach { device ->
                        val casting = castingId == device.id
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(device.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(device.model.ifBlank { "DLNA MediaRenderer" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                                if (casting) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else {
                                    Button(onClick = {
                                        if (videoUrl.isBlank()) {
                                            message = "当前视频没有可投屏的地址。"
                                            return@Button
                                        }
                                        castingId = device.id
                                        message = ""
                                        scope.launch {
                                            val result = withContext(Dispatchers.IO) { DlnaCast.cast(device, videoUrl, title) }
                                            castingId = null
                                            message = result.fold(
                                                onSuccess = {
                                                    // 投屏成功后让调用方暂停本机播放，避免手机和电视同时出声。
                                                    onCast?.invoke()
                                                    "已发送到 ${device.name}。"
                                                },
                                                onFailure = { it.message?.take(180) ?: "投屏失败。" },
                                            )
                                        }
                                    }, shape = RoundedCornerShape(11.dp)) { Text("投屏") }
                                }
                            }
                        }
                    }
                }
            }

            if (message.isNotBlank()) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (message.startsWith("已发送")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            Text(
                "投屏只依赖电视自带的 DLNA 播放器；电视必须能直接访问视频直链。若视频需要登录、跳转或私有请求头，请在电视端安装对应应用后播放。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("完成") }
        }
    }
}
