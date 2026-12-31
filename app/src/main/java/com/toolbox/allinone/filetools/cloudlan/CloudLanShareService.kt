package com.toolbox.allinone.filetools.cloudlan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.app.NotificationCompat
import com.toolbox.allinone.MainActivity
import com.toolbox.allinone.filetools.LanShareTlsIdentity
import com.toolbox.allinone.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import javax.net.ssl.SSLServerSocket
import java.net.URLEncoder
import java.util.Base64
import java.security.MessageDigest
import java.util.Collections
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min

/** Read-only, SAF-scoped native-app LAN directory host. Independent of FastShare file transfers. */
class CloudLanShareService : Service() {
    companion object {
    const val ACTION_START = "com.toolbox.allinone.cloudlan.START"
    const val ACTION_STOP = "com.toolbox.allinone.cloudlan.STOP"
    const val EXTRA_TREE_URI = "tree_uri"
    private const val CHANNEL_ID = "qf_cloud_lan_share"
    private const val NOTIFICATION_ID = 9415
    private const val PREFS = "qf_cloud_lan_share"
    private const val MAX_HEADER_BYTES = 16 * 1024
    private const val MAX_LIST_ITEMS = 2000
    private const val MAX_REGISTRY_ITEMS = 12000
    }

    private val alive = AtomicBoolean(false)
    private val generation = AtomicLong(0L)
    private val activeSockets = ConcurrentHashMap.newKeySet<Socket>()
    private val registry = ConcurrentHashMap<String, Uri>()
    private val lifecycleLock = Any()
    private val workers: ExecutorService = Executors.newFixedThreadPool(7)
    /** 浏览器可访问的明文 HTTP 端口；TLS 通道要求客户端校验自签证书，浏览器无法直接打开。 */
    @Volatile private var webServer: java.net.ServerSocket? = null
    @Volatile private var server: SSLServerSocket? = null
    @Volatile private var treeUri: Uri? = null
    @Volatile private var token: String = ""
    @Volatile private var rootKey: String = ""
    /** 云枢页面每次刷新都会拉 `/files`；SAF 枚举较慢，按目录规模做 8 秒短缓存。 */
    @Volatile private var yunshuFilesCache: Triple<Int, Long, String>? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSharing(); return START_NOT_STICKY }
            ACTION_START -> {
                val raw = intent.getStringExtra(EXTRA_TREE_URI)
                if (raw.isNullOrBlank()) { stopSelf(startId); return START_NOT_STICKY }
                startForeground(NOTIFICATION_ID, buildNotification("正在启动局域网共享…"))
                startSharing(Uri.parse(raw))
            }
        }
        return START_NOT_STICKY
    }

    private fun startSharing(uri: Uri) {
        val runGeneration: Long
        synchronized(lifecycleLock) {
            if (alive.get()) stopSharingInternalLocked()
            runGeneration = generation.incrementAndGet()
            alive.set(true)
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("running", false)
                .putBoolean("starting", true)
                .remove("last_error")
                .apply()
        }
        // AndroidKeyStore may generate an RSA key on first use; do not block the service main thread.
        workers.execute { startSharingOnWorker(uri, runGeneration) }
    }

    private fun startSharingOnWorker(uri: Uri, runGeneration: Long) {
        try {
            if (!isCurrentRun(runGeneration)) return
            treeUri = uri
            val treeId = DocumentsContract.getTreeDocumentId(uri)
            val rootDocument = DocumentsContract.buildDocumentUriUsingTree(uri, treeId)
            rootKey = keyFor(rootDocument)
            registry.clear()
            registry[rootKey] = rootDocument
            token = randomToken()
            val bindAddress = findWifiLanAddress() ?: throw IllegalStateException("未找到可用的 Wi-Fi / 局域网 IPv4 地址，请先连接同一局域网")
            val tlsIdentity = LanShareTlsIdentity(this)
            tlsIdentity.warmUp()
            if (!isCurrentRun(runGeneration)) return
            val certificateFingerprint = tlsIdentity.identity().fingerprintSha256
            val socket = tlsIdentity.createSelfSignedMutualTlsServerSocketUnbound()
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(bindAddress, 0), 32)
            // 网页通道：同一目录、同一访问码，明文 HTTP，扫码即可在浏览器打开。
            val web = java.net.ServerSocket()
            web.reuseAddress = true
            web.bind(InetSocketAddress(bindAddress, 0), 32)
            val registered = synchronized(lifecycleLock) {
                if (!alive.get() || generation.get() != runGeneration) {
                    false
                } else {
                    server = socket
                    webServer = web
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putBoolean("running", true)
                        .putBoolean("starting", false)
                        .putInt("port", socket.localPort)
                        .putInt("web_port", web.localPort)
                        .putString("host_address", bindAddress.hostAddress.orEmpty())
                        .putString("token", token)
                        .putString("server_fingerprint", certificateFingerprint)
                        .putString("tree_uri", uri.toString())
                        .putString("root_key", rootKey)
                        .apply()
                    true
                }
            }
            if (!registered) {
                runCatching { socket.close() }
                runCatching { web.close() }
                return
            }
            synchronized(lifecycleLock) {
                if (alive.get() && generation.get() == runGeneration) {
                    val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ToolboxApp:CloudLanShare").apply {
                        setReferenceCounted(false)
                        acquire()
                    }
                }
            }
            if (!isCurrentRun(runGeneration)) return
            updateNotification("局域网共享已开启 · 原生客户端 + 网页访问 · 只读")
            workers.execute { acceptLoop(socket, runGeneration) }
            workers.execute { webAcceptLoop(web, runGeneration) }
        } catch (t: Throwable) {
            val wasCurrent = synchronized(lifecycleLock) {
                if (alive.get() && generation.get() == runGeneration) {
                    stopSharingInternalLocked()
                    true
                } else false
            }
            if (wasCurrent) {
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("last_error", t.message ?: "启动失败").apply()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun isCurrentRun(runGeneration: Long): Boolean =
        alive.get() && generation.get() == runGeneration

    private fun acceptLoop(socket: SSLServerSocket, runGeneration: Long) {
        while (alive.get() && generation.get() == runGeneration) {
            try {
                val client = socket.accept()
                client.tcpNoDelay = true
                client.soTimeout = 20_000
                activeSockets.add(client)
                workers.execute {
                    try { handleClient(client) } finally { activeSockets.remove(client) }
                }
            } catch (_: Exception) {
                if (alive.get() && generation.get() == runGeneration) continue else break
            }
        }
    }

    private fun webAcceptLoop(socket: java.net.ServerSocket, runGeneration: Long) {
        while (alive.get() && generation.get() == runGeneration) {
            try {
                val client = socket.accept()
                client.tcpNoDelay = true
                client.soTimeout = 20_000
                activeSockets.add(client)
                workers.execute {
                    try { handleWebClient(client) } finally { activeSockets.remove(client) }
                }
            } catch (_: Exception) {
                if (alive.get() && generation.get() == runGeneration) continue else break
            }
        }
    }

    /**
     * 浏览器通道：GET /index.html 返回可交互页面，/api/list 列表，/download 下载。
     * 访问码允许出现在查询参数，因为浏览器无法像原生客户端那样附带 Bearer 头。
     */
    private fun handleWebClient(client: Socket) {
        client.use { socket ->
            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())
            try {
                val requestLine = readLine(input, 4096) ?: return
                val parts = requestLine.split(' ', limit = 3)
                if (parts.size < 2) { respond(output, 400, "Bad Request", "text/plain", "Bad request".toByteArray()); return }
                val method = parts[0].uppercase(Locale.ROOT)
                val target = parts[1]
                val headers = LinkedHashMap<String, String>()
                var total = requestLine.length
                while (true) {
                    val line = readLine(input, MAX_HEADER_BYTES) ?: break
                    total += line.length
                    if (total > MAX_HEADER_BYTES) { respond(output, 431, "Request Header Fields Too Large", "text/plain", byteArrayOf()); return }
                    if (line.isEmpty()) break
                    val index = line.indexOf(':')
                    if (index > 0) headers[line.substring(0, index).trim().lowercase(Locale.ROOT)] = line.substring(index + 1).trim()
                }
                val uri = Uri.parse("http://localhost$target")
                val path = uri.path ?: "/"
                if (method != "GET" && method != "HEAD") {
                    // 云枢页面的文件夹打包走 POST /zip；只读分享不做压缩包，
                    // 返回 JSON 让页面 toast 显示可读原因，而不是一句 HTTP 405。
                    if (method == "POST" && path == "/zip") {
                        respond(
                            output, 501, "Not Implemented", "application/json; charset=utf-8",
                            jsonError("只读分享暂不支持打包下载，请逐个文件下载"),
                            mapOf("Cache-Control" to "no-store"),
                        )
                    } else if (method == "POST" && path == "/downloads") {
                        respond(
                            output, 501, "Not Implemented", "application/json; charset=utf-8",
                            jsonError("只读分享没有离线下载队列，请直接下载文件"),
                            mapOf("Cache-Control" to "no-store"),
                        )
                    } else {
                        respond(output, 405, "Method Not Allowed", "text/plain", "Read-only server".toByteArray(), mapOf("Allow" to "GET, HEAD"))
                    }
                    return
                }
                // 二维码里用短链 /s/<token>，扫进来直接落到页面。
                if (path.startsWith("/s/")) {
                    val shortToken = path.removePrefix("/s/").trim()
                    val location = "/index.html?t=" + URLEncoder.encode(shortToken, "UTF-8")
                    respond(output, 302, "Found", "text/plain; charset=utf-8", byteArrayOf(), mapOf("Location" to location, "Cache-Control" to "no-store"))
                    return
                }
                // 页面里的 <img>/<video>/<a download> 走浏览器原生请求，带不上 fetch 补丁，
                // 所以页面响应同时种一个 HttpOnly Cookie，让这些请求也能通过访问码校验。
                val cookieToken = headers["cookie"].orEmpty().split(';')
                    .firstOrNull { it.trim().startsWith("qf_share=") }
                    ?.substringAfter('=')?.trim()
                    ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                    .orEmpty()
                val supplied = (uri.getQueryParameter("t") ?: uri.getQueryParameter("token")
                    ?: headers["x-share-token"]
                    ?: headers["authorization"]?.takeIf { it.startsWith("Bearer ", true) }?.substringAfter(' '))
                    .orEmpty().trim().ifBlank { cookieToken }
                val publicAsset = path == "/manifest.json" || path == "/icon.svg" || path == "/favicon.ico" || path == "/sw.js"
                if (!publicAsset && !constantTimeEquals(token, supplied)) {
                    // 和云枢页面同一套纸本配色，避免扫码失败时看到一页突兀的黑底提示。
                    val body = "<!doctype html><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
                        "<body style=\"margin:0;font-family:-apple-system,'PingFang SC','Microsoft YaHei',serif;background:#faf6ed;color:#2b2622;display:flex;min-height:100vh;align-items:center;justify-content:center\">" +
                        "<main style=\"max-width:340px;padding:28px;border:1px solid #e4dccd;background:#fffdf7\">" +
                        "<div style=\"font-size:12px;letter-spacing:.24em;color:#b4472e\">云枢 · 只读分享</div>" +
                        "<h3 style=\"margin:10px 0 8px;font-size:19px\">访问码无效或已过期</h3>" +
                        "<p style=\"margin:0;color:#7a7168;font-size:13px;line-height:1.7\">请在共享主机上重新生成二维码，或让分享人把带访问码的完整链接重新发给你。</p>" +
                        "</main></body>"
                    respond(output, 401, "Unauthorized", "text/html; charset=utf-8", body.toByteArray(Charsets.UTF_8), mapOf("Cache-Control" to "no-store"))
                    return
                }
                // 云枢 YUNSHU 页面协议适配：页面在 publicMode 下会请求同源的 /files。
                if (path == "/files" || path == "/files/") {
                    val payload = buildYunshuFilesJson().toByteArray(Charsets.UTF_8)
                    respond(
                        output, 200, "OK", "application/json; charset=utf-8", payload,
                        mapOf("Cache-Control" to "no-store", "Set-Cookie" to shareCookieHeader()),
                    )
                    return
                }
                val segments = uri.pathSegments
                if (segments.size == 3 && segments[0] == "files" && segments[2] == "content") {
                    // pathSegments 已经做过一次百分号解码，id 是 Base64URL，不再二次 decode。
                    val fileUri = registry[segments[1]]
                    if (fileUri == null || !isDocumentFile(fileUri)) {
                        respond(output, 404, "Not Found", "application/json", jsonError("文件不存在或已过期"))
                        return
                    }
                    val download = uri.getQueryParameter("download") == "1" || uri.getQueryParameter("download") == "true"
                    streamDocument(output, fileUri, headers["range"], !download, method == "HEAD", withDigest = false)
                    return
                }
                if (segments.size == 3 && segments[0] == "files" && segments[2] == "preview") {
                    // 新版页面（E11/E22/E61）把 /preview 当 JSON 元数据接口，再由 contentUrl 加载媒体；
                    // 文本类直接返回开头 64 KB，其余类型返回 other 让页面显示「下载原文件」。
                    val id = segments[1]
                    val fileUri = registry[id]
                    if (fileUri == null || !isDocumentFile(fileUri)) {
                        respond(output, 404, "Not Found", "application/json", jsonError("文件不存在或已过期"))
                        return
                    }
                    val payload = yunshuPreviewJson(id, fileUri).toByteArray(Charsets.UTF_8)
                    respond(output, 200, "OK", "application/json; charset=utf-8", if (method == "HEAD") byteArrayOf() else payload, mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (segments.size == 3 && segments[0] == "files" && segments[2] == "zip") {
                    // 页面里的压缩包 / 文件夹打包读取；只读分享不做压缩包，返回 JSON 让页面 toast 可读原因。
                    respond(
                        output, 501, "Not Implemented", "application/json; charset=utf-8",
                        jsonError("只读分享暂不支持打包下载，请逐个文件下载"),
                        mapOf("Cache-Control" to "no-store"),
                    )
                    return
                }
                if (segments.size == 3 && segments[0] == "files" && segments[2] == "versions") {
                    // 新版 E16/E62 在每次打开详情时都会拉历史版本；只读分享没有版本历史，
                    // 返回合法空结构（而不是 404），否则 E62 的 MutationObserver 会反复重试。
                    val id = segments[1]
                    val fileUri = registry[id]
                    if (fileUri == null || !isDocumentFile(fileUri)) {
                        respond(output, 404, "Not Found", "application/json", jsonError("文件不存在或已过期"))
                        return
                    }
                    val (name, size, mime) = queryMeta(fileUri)
                    val payload = JSONObject()
                        .put("enabled", false)
                        .put("versions", JSONArray())
                        .put("totalBytes", 0)
                        .put("current", JSONObject().put("id", id).put("name", name).put("size", size).put("mime", mime))
                        .put("policy", JSONObject().put("maxCount", 0).put("maxDays", 0))
                        .put("globalMax", 0)
                        .toString().toByteArray(Charsets.UTF_8)
                    respond(output, 200, "OK", "application/json; charset=utf-8", if (method == "HEAD") byteArrayOf() else payload, mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (segments.size == 3 && segments[0] == "files" && segments[2] == "download") {
                    val id = segments[1]
                    val fileUri = registry[id]
                    if (fileUri == null || !isDocumentFile(fileUri)) {
                        respond(output, 404, "Not Found", "application/json", jsonError("文件不存在或已过期"))
                        return
                    }
                    streamDocument(output, fileUri, headers["range"], false, method == "HEAD", withDigest = false)
                    return
                }
                if (path == "/me") {
                    // 页面用它读配额；只读分享没有配额概念，返回 0 让它沿用页面默认值。
                    val payload = JSONObject().put("name", "清风云枢 · 只读分享")
                        .put("quota", 0).put("used", 0).put("readOnly", true)
                        .toString().toByteArray(Charsets.UTF_8)
                    respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (path == "/downloads" && method == "GET") {
                    // 离线下载队列在共享端不可用，返回空列表让页面正常渲染而不是报错。
                    val payload = JSONObject().put("jobs", JSONArray()).toString().toByteArray(Charsets.UTF_8)
                    respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (path == "/health") {
                    val payload = JSONObject().put("ok", true).put("version", 1).put("readOnly", true)
                        .toString().toByteArray(Charsets.UTF_8)
                    respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (path == "/search") {
                    // E10/E45 的云端内容搜索：只读分享按文件/文件夹名称匹配，返回页面期望的分页结构。
                    val query = uri.getQueryParameter("q").orEmpty().trim().lowercase(Locale.ROOT)
                    val limit = (uri.getQueryParameter("limit")?.toIntOrNull() ?: 100).coerceIn(1, 200)
                    val offset = (uri.getQueryParameter("offset")?.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val all = runCatching { JSONArray(buildYunshuFilesJson()) }.getOrDefault(JSONArray())
                    val matched = JSONArray()
                    if (query.isNotEmpty()) {
                        for (index in 0 until all.length()) {
                            val row = all.optJSONObject(index) ?: continue
                            if (row.optString("name").lowercase(Locale.ROOT).contains(query)) matched.put(row)
                        }
                    }
                    val page = JSONArray()
                    val from = min(offset, matched.length())
                    val to = min(matched.length(), from + limit)
                    for (index in from until to) page.put(matched.optJSONObject(index) ?: continue)
                    val payload = JSONObject()
                        .put("results", page)
                        .put("total", matched.length())
                        .put("offset", offset)
                        .put("limit", limit)
                        .put("hasMore", to < matched.length())
                        .toString().toByteArray(Charsets.UTF_8)
                    respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (path == "/sw.js") {
                    // 新版页面启动时会注册 /sw.js；共享页不缓存离线副本，只返回一个最小空 Worker，
                    // 避免控制台 404 与 E69 离线状态条误判。
                    val script = "self.addEventListener('install',function(){self.skipWaiting()});" +
                        "self.addEventListener('activate',function(e){e.waitUntil(self.clients.claim())});"
                    respond(output, 200, "OK", "application/javascript; charset=utf-8", script.toByteArray(Charsets.UTF_8), mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (path == "/tags") {
                    val payload = JSONObject().put("tags", JSONArray()).toString().toByteArray(Charsets.UTF_8)
                    respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (path == "/shares" || path == "/auth/announcements" || path == "/trash" || path == "/approvals") {
                    // 新版模块进入页面就会静默拉取这些账户级数据；只读分享没有对应概念，统一返回空结构。
                    val payload = when (path) {
                        "/shares" -> JSONArray().toString()
                        "/auth/announcements" -> JSONObject().put("announcements", JSONArray()).toString()
                        "/trash" -> JSONObject().put("summary", JSONObject().put("total", 0)).put("items", JSONArray()).put("total", 0).toString()
                        else -> JSONObject().put("summary", JSONObject().put("todo", 0).put("total", 0)).put("items", JSONArray()).put("total", 0).toString()
                    }.toByteArray(Charsets.UTF_8)
                    respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (path == "/manifest.json") {
                    val payload = JSONObject().put("name", "清风云枢 · 网盘分享").put("short_name", "云枢")
                        .put("start_url", "/index.html").put("display", "standalone")
                        .toString().toByteArray(Charsets.UTF_8)
                    respond(output, 200, "OK", "application/manifest+json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    return
                }
                if (path == "/icon.svg") {
                    respond(output, 204, "No Content", "image/svg+xml", byteArrayOf())
                    return
                }
                when (path) {
                    "/", "/index.html", "/web" -> {
                        val html = YunshuShareWebPage.render(this, token).toByteArray(Charsets.UTF_8)
                        respond(
                            output, 200, "OK", "text/html; charset=utf-8",
                            if (method == "HEAD") byteArrayOf() else html,
                            mapOf(
                                "Cache-Control" to "no-store",
                                "Set-Cookie" to shareCookieHeader(),
                            ),
                            html.size.toLong()
                        )
                    }
                    "/api/list" -> {
                        val parentKey = uri.getQueryParameter("parent").orEmpty().ifBlank { rootKey }
                        val parent = registry[parentKey]
                        if (parent == null) { respond(output, 404, "Not Found", "application/json", jsonError("目录不存在或已过期")); return }
                        val payload = listChildren(parent).toString().toByteArray(Charsets.UTF_8)
                        respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    }
                    "/api/info" -> {
                        val payload = JSONObject()
                            .put("name", "清风云枢局域网共享")
                            .put("protocol", "qingfeng-cloud-share")
                            .put("version", 1)
                            .put("readOnly", true)
                            .put("web", true)
                            .put("root", rootKey)
                            .toString().toByteArray(Charsets.UTF_8)
                        respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    }
                    "/download" -> {
                        val id = uri.getQueryParameter("id")
                        val fileUri = id?.let { registry[it] }
                        if (fileUri == null || !isDocumentFile(fileUri)) { respond(output, 404, "Not Found", "text/plain", "文件不存在".toByteArray()); return }
                        streamDocument(output, fileUri, headers["range"], true, method == "HEAD", withDigest = false)
                    }
                    "/favicon.ico" -> respond(output, 204, "No Content", "image/x-icon", byteArrayOf())
                    else -> respond(output, 404, "Not Found", "text/plain; charset=utf-8", "页面不存在".toByteArray(Charsets.UTF_8))
                }
            } catch (_: Throwable) {
                runCatching { respond(output, 500, "Internal Server Error", "text/plain", "请求处理失败".toByteArray()) }
            }
        }
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())
            try {
                val requestLine = readLine(input, 4096) ?: return
                val parts = requestLine.split(' ', limit = 3)
                if (parts.size < 2) { respond(output, 400, "Bad Request", "text/plain", "Bad request".toByteArray()); return }
                val method = parts[0].uppercase(Locale.ROOT)
                val target = parts[1]
                val headers = LinkedHashMap<String, String>()
                var total = requestLine.length
                while (true) {
                    val line = readLine(input, MAX_HEADER_BYTES) ?: break
                    total += line.length
                    if (total > MAX_HEADER_BYTES) { respond(output, 431, "Request Header Fields Too Large", "text/plain", byteArrayOf()); return }
                    if (line.isEmpty()) break
                    val index = line.indexOf(':')
                    if (index > 0) headers[line.substring(0, index).trim().lowercase(Locale.ROOT)] = line.substring(index + 1).trim()
                }
                if (method != "GET" && method != "HEAD") { respond(output, 405, "Method Not Allowed", "text/plain", "Read-only server".toByteArray(), mapOf("Allow" to "GET, HEAD")); return }
                val uri = Uri.parse("http://localhost$target")
                val path = uri.path ?: "/"
                val authorization = headers["authorization"].orEmpty()
                // 原生客户端用 Bearer；浏览器走 HTTPS 时没有自定义头，允许 query 访问码，
                // 与明文通道保持同一套口令规则。Cookie 只在 TLS 页面响应里种，兼容图片/下载。
                val cookieToken = headers["cookie"].orEmpty().split(';')
                    .firstOrNull { it.trim().startsWith("qf_share=") }
                    ?.substringAfter('=')?.trim()
                    ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                    .orEmpty()
                val bearer = authorization.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
                    ?.substringAfter(' ')?.trim()?.takeIf { it.isNotBlank() }
                val supplied = (bearer
                    ?: uri.getQueryParameter("t")
                    ?: uri.getQueryParameter("token")
                    ?: cookieToken)
                    .orEmpty().trim()
                val authorized = constantTimeEquals(token, supplied)
                if (!authorized) { respond(output, 401, "Unauthorized", "text/plain; charset=utf-8", "访问码无效或已失效".toByteArray(), mapOf("Cache-Control" to "no-store")); return }
                when (path) {
                    "/", "/index.html" -> {
                        val html = CloudLanWebPage.render().toByteArray(Charsets.UTF_8)
                        respond(output, 200, "OK", "text/html; charset=utf-8", if (method == "HEAD") byteArrayOf() else html, mapOf("Cache-Control" to "no-store"), html.size.toLong())
                    }
                    "/api/list" -> {
                        val parentKey = uri.getQueryParameter("parent").orEmpty().ifBlank { rootKey }
                        val parent = registry[parentKey]
                        if (parent == null) { respond(output, 404, "Not Found", "application/json", jsonError("目录不存在或已过期")); return }
                        val payload = listChildren(parent).toString().toByteArray(Charsets.UTF_8)
                        respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    }
                    "/api/info" -> {
                        val payload = JSONObject()
                            .put("name", "清风云枢局域网共享")
                            .put("protocol", "qingfeng-cloud-share")
                            .put("version", 1)
                            .put("readOnly", true)
                            .put("root", rootKey)
                            .put("certificateFingerprint", getSharedPreferences(PREFS, MODE_PRIVATE).getString("server_fingerprint", ""))
                            .toString().toByteArray(Charsets.UTF_8)
                        respond(output, 200, "OK", "application/json; charset=utf-8", payload, mapOf("Cache-Control" to "no-store"))
                    }
                    "/download" -> {
                        val id = uri.getQueryParameter("id")
                        val fileUri = id?.let { registry[it] }
                        if (fileUri == null || !isDocumentFile(fileUri)) { respond(output, 404, "Not Found", "text/plain", "文件不存在".toByteArray()); return }
                        // 原生客户端依赖 X-Content-SHA256 做完整性校验，TLS 通道必须继续计算。
                        streamDocument(output, fileUri, headers["range"], false, method == "HEAD", withDigest = true)
                    }
                    else -> respond(output, 404, "Not Found", "text/plain", "Not found".toByteArray())
                }
            } catch (_: Throwable) {
                runCatching { respond(output, 500, "Internal Server Error", "text/plain", "请求处理失败".toByteArray()) }
            }
        }
    }

    private fun listChildren(parent: Uri): JSONObject {
        val resolver = contentResolver
        val docId = DocumentsContract.getDocumentId(parent)
        val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri!!, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val rows = JSONArray()
        val cursor = resolver.query(childUri, projection, null, null, null)
        cursor?.use { c ->
            var count = 0
            while (c.moveToNext() && count < MAX_LIST_ITEMS && registry.size < MAX_REGISTRY_ITEMS) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: "未命名文件"
                val mime = c.getString(2) ?: "application/octet-stream"
                val size = if (c.isNull(3)) -1L else c.getLong(3)
                val modified = if (c.isNull(4)) 0L else c.getLong(4)
                val child = DocumentsContract.buildDocumentUriUsingTree(treeUri!!, id)
                val key = keyFor(child)
                registry[key] = child
                val directory = mime == DocumentsContract.Document.MIME_TYPE_DIR
                rows.put(JSONObject().put("id", key).put("name", name).put("mime", mime)
                    .put("size", size).put("modified", modified).put("directory", directory)
                    .put("category", categoryFor(name, mime)))
                count++
            }
        }
        return JSONObject().put("parent", keyFor(parent)).put("items", rows).put("readOnly", true)
    }

    /**
     * 把 SAF 目录树拍平成云枢页面认识的 `files` 数组。
     * 页面按 `parent` 组装层级，`hasContent` 为真的条目才会去拉 `/files/<id>/content`。
     * 只读、单次构建、最多 900 项 / 200 个目录，避免大目录把浏览器拖死。
     */
    private fun buildYunshuFilesJson(): String {
        // 缓存直接存序列化后的字符串：JSONArray 在多线程同时 toString 并不保证安全，
        // 存字符串也让并发的浏览器请求共用同一份结果，不再重复序列化。
        val now = System.currentTimeMillis()
        yunshuFilesCache?.let { cached ->
            val signature = registry.size * 31 + rootKey.hashCode()
            if (cached.first == signature && now - cached.second < 8_000L) return cached.third
        }
        val out = JSONArray()
        if (rootKey.isBlank()) return out.toString()
        val queue = java.util.ArrayDeque<Pair<String, String>>()
        val seen = HashSet<String>()
        queue.add(rootKey to "root")
        seen.add(rootKey)
        var visitedDirs = 0
        while (queue.isNotEmpty() && out.length() < 900 && visitedDirs < 200) {
            val (key, parentId) = queue.removeFirst()
            val directory = registry[key] ?: continue
            visitedDirs++
            val children = listChildren(directory).optJSONArray("items") ?: continue
            for (index in 0 until children.length()) {
                if (out.length() >= 900) break
                val row = children.optJSONObject(index) ?: continue
                val id = row.optString("id")
                if (id.isBlank()) continue
                val isDir = row.optBoolean("directory")
                // 目录按 id 防环；文件按「父目录 + id」去重，同一文件出现在两个目录时两边都要显示。
                val seenKey = if (isDir) id else parentId + "|" + id
                if (!seen.add(seenKey)) continue
                val item = JSONObject()
                    .put("id", id)
                    .put("name", row.optString("name"))
                    .put("kind", if (isDir) "folder" else "file")
                    .put("parent", parentId)
                    .put("size", row.optLong("size", -1L))
                    .put("mime", row.optString("mime"))
                    .put("hasContent", !isDir)
                    .put("trashed", false)
                    .put("shared", JSONArray())
                // 0 会被前端 new Date(0) 显示成 1970，没有时间就别写这个字段。
                val modified = row.optLong("modified", 0L)
                if (modified > 0L) item.put("modified", modified)
                out.put(item)
                if (isDir) queue.add(id to id)
            }
        }
        val payload = out.toString()
        // 用构建结束后的 registry 规模做签名：listChildren 在遍历时会补登记条目，
        // 若用构建前的规模，下一次请求签名必然不同，缓存永远不会命中。
        yunshuFilesCache = Triple(registry.size * 31 + rootKey.hashCode(), now, payload)
        return payload
    }

    /** 新版云枢的 /files/<id>/preview 返回 JSON；媒体给 contentUrl，文本直接带开头 64 KB。 */
    private fun yunshuPreviewJson(id: String, uri: Uri): String {
        val (name, size, mime) = queryMeta(uri)
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val base = JSONObject().put("name", name).put("mime", mime).put("size", size)
        val mediaExt = setOf(
            "png", "jpg", "jpeg", "gif", "webp", "bmp", "svg", "avif",
            "mp4", "webm", "mov", "mkv", "m4v",
            "mp3", "wav", "ogg", "oga", "m4a", "flac", "aac", "pdf",
        )
        if (mime.startsWith("image/") || mime.startsWith("video/") || mime.startsWith("audio/") ||
            mime == "application/pdf" || ext in mediaExt) {
            return base.put("previewKind", "media").put("contentUrl", "/files/$id/content").toString()
        }
        val textExt = setOf(
            "txt", "md", "markdown", "json", "xml", "csv", "tsv", "yaml", "yml", "log", "ini", "conf", "cfg",
            "js", "mjs", "cjs", "ts", "jsx", "tsx", "vue", "kt", "kts", "java", "py", "c", "cc", "cpp", "h", "hpp",
            "cs", "go", "rs", "php", "html", "htm", "css", "scss", "sass", "less", "sh", "bash", "zsh", "bat", "cmd",
            "ps1", "sql", "properties", "gradle", "toml", "srt", "vtt", "lrc", "env", "gitignore", "editorconfig",
        )
        val isText = mime.startsWith("text/") || ext in textExt || mime in setOf(
            "application/json", "application/xml", "application/javascript", "application/x-javascript",
            "application/x-yaml", "application/yaml", "application/x-sh", "application/sql", "application/toml",
        )
        if (isText) {
            val cap = 64 * 1024
            val buffer = ByteArray(cap)
            var total = 0
            var truncated = false
            runCatching {
                contentResolver.openInputStream(uri)?.use { input ->
                    while (total < cap) {
                        val read = input.read(buffer, total, cap - total)
                        if (read < 0) break
                        total += read
                    }
                    if (total >= cap && input.read() >= 0) truncated = true
                }
            }
            val text = if (total > 0) String(buffer, 0, total, Charsets.UTF_8) else ""
            return base.put("previewKind", "text").put("text", text).put("truncated", truncated).toString()
        }
        return base.put("previewKind", "other").toString()
    }

    private fun streamDocument(
        output: BufferedOutputStream,
        uri: Uri,
        rangeHeader: String?,
        inline: Boolean,
        headOnly: Boolean,
        withDigest: Boolean = true,
    ) {
        val meta = queryMeta(uri)
        val length = meta.second
        val mime = meta.third
        val name = meta.first
        // 浏览器页面只需要内容，不必为每个缩略图/视频分片把整文件读一遍算 SHA-256；
        // 原生客户端仍要校验头，走 TLS 通道时保持 withDigest = true。
        val sha256 = if (withDigest) sha256Document(uri) else ""
        if (length < 0) {
            val digestHeader = if (sha256.isNotBlank()) "X-Content-SHA256: $sha256\r\n" else ""
            output.write((
                "HTTP/1.1 200 OK\r\nContent-Type: $mime\r\nTransfer-Encoding: chunked\r\nConnection: close\r\n" +
                    "Content-Disposition: ${contentDisposition(name, inline)}\r\nX-Content-Type-Options: nosniff\r\n" +
                    "Cache-Control: no-store\r\n" + digestHeader + "\r\n"
                ).toByteArray())
            if (!headOnly) {
                contentResolver.openInputStream(uri)?.use { source ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        output.write(Integer.toHexString(read).toByteArray())
                        output.write("\r\n".toByteArray())
                        output.write(buffer, 0, read)
                        output.write("\r\n".toByteArray())
                    }
                } ?: throw IllegalStateException("无法打开文件")
                output.write("0\r\n\r\n".toByteArray())
            }
            output.flush()
            return
        }
        var start = 0L
        var end = length - 1
        var status = 200
        if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
            val pair = rangeHeader.removePrefix("bytes=").substringBefore(',').split('-', limit = 2)
            val requestedStart = pair.getOrNull(0)?.toLongOrNull()
            val requestedEnd = pair.getOrNull(1)?.toLongOrNull()
            if (requestedStart == null && requestedEnd == null) { respond(output, 416, "Range Not Satisfiable", "text/plain", byteArrayOf(), mapOf("Content-Range" to "bytes */$length")); return }
            if (requestedStart == null) {
                val suffix = (requestedEnd ?: 0).coerceAtLeast(0)
                start = (length - suffix).coerceAtLeast(0)
            } else {
                start = requestedStart
                end = (requestedEnd ?: end).coerceAtMost(end)
            }
            if (start >= length || end < start) { respond(output, 416, "Range Not Satisfiable", "text/plain", byteArrayOf(), mapOf("Content-Range" to "bytes */$length")); return }
            status = 206
        }
        val count = end - start + 1
        val headers = linkedMapOf<String, String>(
            "Content-Disposition" to contentDisposition(name, inline),
            "Accept-Ranges" to "bytes",
            "X-Content-Type-Options" to "nosniff",
            "Cache-Control" to "no-store",
        )
        if (sha256.isNotBlank()) headers["X-Content-SHA256"] = sha256
        if (status == 206) headers["Content-Range"] = "bytes $start-$end/$length"
        output.write("HTTP/1.1 $status ${if (status == 206) "Partial Content" else "OK"}\r\n".toByteArray())
        output.write("Content-Type: $mime\r\nContent-Length: $count\r\nConnection: close\r\n".toByteArray())
        headers.forEach { (k, v) -> output.write("$k: $v\r\n".toByteArray()) }
        output.write("\r\n".toByteArray())
        if (!headOnly) {
            contentResolver.openInputStream(uri)?.use { source ->
                skipFully(source, start)
                val buffer = ByteArray(64 * 1024)
                var remaining = count
                while (remaining > 0) {
                    val read = source.read(buffer, 0, min(buffer.size.toLong(), remaining).toInt())
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    remaining -= read
                }
            } ?: throw IllegalStateException("无法打开文件")
        }
        output.flush()
    }

    /** Hash the SAF document before sending headers so the client can verify the exact payload. */
    private fun sha256Document(uri: Uri): String {
        val digest = MessageDigest.getInstance("SHA-256")
        contentResolver.openInputStream(uri)?.use { source ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = source.read(buffer)
                if (read < 0) break
                if (read > 0) digest.update(buffer, 0, read)
            }
        } ?: throw IllegalStateException("无法读取文件以计算完整性校验")
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun queryMeta(uri: Uri): Triple<String, Long, String> {
        var name = "download"
        var size = -1L
        val mimeRaw = contentResolver.getType(uri) ?: "application/octet-stream"
        val mime = mimeRaw.takeIf { it.matches(Regex("[A-Za-z0-9!#$&^_.+\\-/]+")) } ?: "application/octet-stream"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                name = c.getString(0) ?: name
                if (!c.isNull(1)) size = c.getLong(1)
            }
        }
        return Triple(name, size, mime)
    }

    private fun isDocumentFile(uri: Uri): Boolean = uri.scheme == ContentResolver.SCHEME_CONTENT && uri.authority == treeUri?.authority

    private fun categoryFor(name: String, mime: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when {
            mime == DocumentsContract.Document.MIME_TYPE_DIR -> "folder"
            mime.startsWith("image/") -> "image"
            mime.startsWith("video/") -> "video"
            mime.startsWith("audio/") -> "audio"
            ext in setOf("apk", "apks", "xapk") -> "app"
            mime.contains("pdf") || mime.contains("document") || ext in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md") -> "document"
            ext in setOf("zip", "7z", "rar", "tar", "gz") -> "archive"
            else -> "other"
        }
    }

    private fun respond(out: BufferedOutputStream, code: Int, reason: String, mime: String, body: ByteArray, extra: Map<String, String> = emptyMap(), declaredLength: Long = body.size.toLong()) {
        out.write("HTTP/1.1 $code $reason\r\n".toByteArray())
        out.write("Content-Type: $mime\r\nContent-Length: $declaredLength\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\n".toByteArray())
        extra.forEach { (k, v) -> out.write("$k: $v\r\n".toByteArray()) }
        out.write("\r\n".toByteArray()); if (body.isNotEmpty()) out.write(body); out.flush()
    }

    private fun readLine(input: InputStream, max: Int): String? {
        val bytes = ArrayList<Byte>(128)
        while (bytes.size < max) {
            val b = input.read(); if (b < 0) return if (bytes.isEmpty()) null else bytes.toByteArray().toString(Charsets.UTF_8)
            if (b == 10) break
            if (b != 13) bytes.add(b.toByte())
        }
        if (bytes.size >= max) throw IllegalArgumentException("HTTP header too large")
        return bytes.toByteArray().toString(Charsets.UTF_8)
    }

    private fun findWifiLanAddress(): InetAddress? = runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
        Collections.list(interfaces).asSequence()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .filter { it.name.startsWith("wlan", true) || it.name.startsWith("wifi", true) || it.name.startsWith("ap", true) || it.name.startsWith("swlan", true) || it.name.startsWith("eth", true) || it.name.startsWith("en", true) }
            .flatMap { Collections.list(it.inetAddresses).asSequence() }
            .filter { it is Inet4Address && it.isSiteLocalAddress && !it.isLoopbackAddress && !it.isLinkLocalAddress }
            .firstOrNull()
    }.getOrNull()

    private fun keyFor(uri: Uri): String = Base64.getUrlEncoder().withoutPadding().encodeToString(uri.toString().toByteArray(Charsets.UTF_8))
    private fun randomToken(): String = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "")
    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        var diff = a.length xor b.length
        val n = maxOf(a.length, b.length)
        for (i in 0 until n) diff = diff or ((if (i < a.length) a[i].code else 0) xor (if (i < b.length) b[i].code else 0))
        return diff == 0
    }
    private fun shareCookieHeader(): String {
        val safe = URLEncoder.encode(token, "UTF-8").replace("+", "%20")
        return "qf_share=$safe; Path=/; HttpOnly; SameSite=Strict"
    }

    private fun jsonError(message: String) = JSONObject().put("error", message).toString().toByteArray()
    private fun contentDisposition(name: String, inline: Boolean): String {
        val safe = name.replace("\r", "").replace("\n", "").replace("\"", "'")
        return "${if (inline) "inline" else "attachment"}; filename=\"download\"; filename*=UTF-8''${URLEncoder.encode(safe, "UTF-8").replace("+", "%20")}"
    }
    private fun skipFully(input: InputStream, count: Long) {
        var left = count
        while (left > 0) { val skipped = input.skip(left); if (skipped > 0) left -= skipped else { if (input.read() < 0) throw IllegalStateException("文件读取提前结束"); left-- } }
    }
    private fun buildNotification(text: String): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "云枢局域网共享", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 9416, Intent(this, CloudLanShareService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 9417, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID).setSmallIcon(R.drawable.ic_notification).setContentTitle("云枢局域网共享")
            .setContentText(text).setContentIntent(open).setOngoing(true).addAction(0, "停止共享", stop).setOnlyAlertOnce(true).build()
    }
    private fun updateNotification(text: String) { getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text)) }

    private fun stopSharing() { stopSharingInternal(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
    private fun stopSharingInternal() {
        synchronized(lifecycleLock) { stopSharingInternalLocked() }
    }

    private fun stopSharingInternalLocked() {
        generation.incrementAndGet()
        alive.set(false)
        activeSockets.toList().forEach { runCatching { it.close() } }
        activeSockets.clear()
        runCatching { server?.close() }; server = null
        runCatching { webServer?.close() }; webServer = null
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }; wakeLock = null
        registry.clear(); token = ""; treeUri = null
        // Keep the SAF tree grant and selected directory so the user can restart sharing later.
        // Session token and endpoint are revoked immediately when the service stops.
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putBoolean("running", false)
            .putBoolean("starting", false)
            .remove("token")
            .remove("root_key")
            .remove("host_address")
            .remove("server_fingerprint")
            .remove("port")
            .remove("web_port")
            .apply()
    }
    override fun onDestroy() { stopSharingInternal(); workers.shutdownNow(); super.onDestroy() }
}
