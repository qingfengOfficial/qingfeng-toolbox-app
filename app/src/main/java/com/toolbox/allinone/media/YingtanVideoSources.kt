package com.toolbox.allinone.media

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 适配《影探4K-终极融合版.py》的一级视频源。
 *
 * 脚本共 9 个默认源，其中片帝4K（PDSpider）使用标准 HTTPS + HMAC 签名 JSON 接口，
 * 已在 Android 端完整落地：搜索、详情、线路/剧集树、线路解析（resolve→resolve-line）、
 * 中继兜底。其余 8 个源分别依赖私有 T3/ECDH/Protobuf/AES/JS 混淆或第三方解析站，
 * 无法用现有 AppleCMS/JSON/HTML 适配器直接接入，本文件不伪造其可用性。
 */
internal object YingtanVideoSources {
    const val KIND = "YINGTAN"
    const val PD_SOURCE_ID = "yingtan:pd"
    private const val PLAY_SCHEME = "yingtan"
    private const val PD_SIGN_KEY = "8b9a908a05eac640e1ee06f52acaa741bfe4ba9e004eeffdbeb635e532e06666"
    private const val PD_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/151.0.0.0 Safari/537.36"
    private const val PD_RELAY = "https://ag.fakage.com/pdline"
    private val pdPool: List<String> = buildList {
        add("https://dongpian17.com")
        for (n in 1..30) if (n != 17) add("https://dongpian$n.com")
    }
    @Volatile private var preferredPdHost: String = pdPool.first()

    /** 适配自脚本且当前可实际检索/播放的源；只列出真实可用的，不把未适配源伪装成可选项。 */
    fun builtInSources(): List<VideoApiSource> = listOf(
        VideoApiSource(
            id = PD_SOURCE_ID,
            name = "影探·片帝4K",
            kind = KIND,
            endpoint = "yingtan://pd",
            listPath = "cards",
            titlePath = "title",
            urlPath = "id",
            coverPath = "poster_url",
            descriptionPath = "description",
        ),
    )

    fun isDeferredUrl(raw: String): Boolean =
        raw.startsWith("$PLAY_SCHEME://play/", ignoreCase = true)

    suspend fun fetch(source: VideoApiSource, keyword: String, page: Int = 1): List<VideoEntry> =
        withContext(Dispatchers.IO) {
            when {
                source.id == PD_SOURCE_ID || source.endpoint.endsWith("://pd", ignoreCase = true) -> fetchPd(keyword, page)
                else -> throw IllegalStateException("该影探源尚未完成协议适配：${source.name}")
            }
        }

    suspend fun resolvePlaybackUrl(raw: String): String? = withContext(Dispatchers.IO) {
        if (!isDeferredUrl(raw)) {
            val direct = raw.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                ?: return@withContext null
            return@withContext direct.takeIf { probePdUrl(it) }
        }
        val uri = Uri.parse(raw)
        val token = uri.getQueryParameter("token").orEmpty()
        val lineId = uri.getQueryParameter("line").orEmpty()
        when (uri.host?.lowercase()) {
            "pd" -> if (token.isBlank()) null else resolvePdPlay(token, lineId)
            else -> null
        }
    }

    /** 影视取链探测：带片帝 UA/Referer 做 Range 预检，探测不通过不返回该线路。 */
    private suspend fun probePdUrl(url: String): Boolean {
        val uri = Uri.parse(url)
        val headers = JSONObject().put("User-Agent", PD_UA).apply {
            val scheme = uri.scheme
            val authority = uri.authority
            if (!scheme.isNullOrBlank() && !authority.isNullOrBlank()) {
                put("Referer", "$scheme://$authority/")
            }
        }.toString()
        val probe = LinkProbe.probe(
            url = url,
            headersJson = headers,
            targetBytes = 4 * 1024,
            timeoutMs = 4_500L,
            expectHls = url.substringBefore('#').substringBefore('?').endsWith(".m3u8", true),
        )
        return probe.ok
    }

    // ==================== 片帝4K（PDSpider） ====================

    private suspend fun fetchPd(keyword: String, page: Int): List<VideoEntry> {
        val safePage = page.coerceIn(1, 100)
        val keywordQuery = if (keyword.isBlank()) {
            "sort=trending&window=week&page=$safePage&limit=12"
        } else {
            "q=${enc(keyword)}&page=$safePage&limit=12"
        }
        val root = pdGet("/v1/browse/catalog?$keywordQuery")
        val cards = root.optJSONArray("cards") ?: return emptyList()
        val cardList = (0 until minOf(cards.length(), 10)).mapNotNull { cards.optJSONObject(it) }
        if (cardList.isEmpty()) return emptyList()
        // 详情页需要完整剧集树和线路名：并行补全前 10 条，单条失败不影响整页结果。
        val entries = coroutineScope {
            cardList.map { card ->
                async(Dispatchers.IO) { runCatching { buildPdEntry(card) }.getOrNull() }
            }.awaitAll()
        }
        return entries.filterNotNull()
    }

    private fun buildPdEntry(card: JSONObject): VideoEntry? {
        val id = card.optString("id").trim()
        val title = cleanText(card.optString("title").ifBlank { card.optString("normalized_title") })
        if (id.isBlank() || title.isBlank()) return null
        val cover = normalizedImage(card.optString("poster_url").ifBlank { card.optString("backdrop_url") })
        val detail = runCatching { pdGet("/v1/catalog/${enc(id)}") }.getOrNull()
        val detailCard = detail?.optJSONObject("card") ?: detail ?: card
        val episodes = collectPdEpisodes(id, detailCard)
        val lineEpisodes = buildList {
            val firstToken = episodes.firstOrNull()?.optString("token").orEmpty()
            val firstLineOptions = if (firstToken.isNotBlank()) {
                runCatching { pdResolveLines(firstToken) }.getOrDefault(emptyList())
            } else emptyList()
            val official = firstLineOptions.filter { isOfficialLine(it) }
            val chosen = (official.ifEmpty { firstLineOptions })
                .sortedBy { if (it.optString("label").contains("4K", true)) 0 else 1 }
                .take(6)
            for (line in chosen) {
                val lineId = line.optString("id").trim()
                if (lineId.isBlank()) continue
                val name = cleanText(line.optString("label").ifBlank { line.optString("provider_id") })
                    .ifBlank { "线路 ${size + 1}" }.take(24)
                val list = episodes.mapIndexedNotNull { index, ep ->
                    val token = ep.optString("token").trim()
                    if (token.isBlank()) return@mapIndexedNotNull null
                    VideoCmsEpisode(
                        index = index + 1,
                        title = cleanText(ep.optString("title").ifBlank { ep.optString("display_name") })
                            .ifBlank { "第${ep.optInt("number", index + 1)}集" }.take(80),
                        url = pdPlayUrl(token, lineId),
                    )
                }
                if (list.isNotEmpty()) add(VideoCmsLine(name = name, episodes = list.take(500)))
            }
            if (isEmpty() && episodes.isNotEmpty()) {
                val list = episodes.mapIndexedNotNull { index, ep ->
                    val token = ep.optString("token").trim()
                    if (token.isBlank()) return@mapIndexedNotNull null
                    VideoCmsEpisode(
                        index = index + 1,
                        title = cleanText(ep.optString("title")).ifBlank { "第${index + 1}集" }.take(80),
                        url = pdPlayUrl(token, ""),
                    )
                }
                if (list.isNotEmpty()) add(VideoCmsLine(name = "片帝4K", episodes = list.take(500)))
            }
        }
        val firstUrl = lineEpisodes.firstOrNull()?.episodes?.firstOrNull()?.url
            ?: return null
        val description = cleanText(
            detailCard.optString("description").ifBlank { card.optString("description") }
        ).take(500)
        return VideoEntry(
            id = "yingtan:pd:$id",
            title = title.take(120),
            url = firstUrl,
            cover = cover,
            description = description,
            sourceId = PD_SOURCE_ID,
            sourceLabel = "影探·片帝4K",
            cmsLines = lineEpisodes,
            cmsSeriesTitle = title.take(120),
            cmsLineName = lineEpisodes.firstOrNull()?.name.orEmpty(),
            year = card.optString("year").take(4),
            area = cleanText(card.optString("area")),
            remarks = cleanText(card.optString("remarks")),
            sourceCount = 1,
        )
    }

    private fun collectPdEpisodes(videoId: String, detailCard: JSONObject): List<JSONObject> {
        val out = ArrayList<JSONObject>()
        detailCard.optJSONArray("episodes")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out.add(it) }
        }
        var offset = out.size
        val need = detailCard.optInt("episode_count", 0)
        val pagination = detailCard.optJSONObject("episode_pagination")
        var hasMore = pagination?.optBoolean("has_more", false) ?: (need > out.size && out.isNotEmpty())
        var guard = 0
        while (hasMore && guard < 6 && out.size < 500) {
            guard++
            val more = runCatching {
                pdGet("/v1/catalog/${enc(videoId)}/episodes?limit=48&offset=$offset")
            }.getOrNull() ?: break
            val arr = more.optJSONArray("episodes") ?: break
            if (arr.length() == 0) break
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { out.add(it) }
                if (out.size >= 500) break
            }
            offset = out.size
            hasMore = more.optJSONObject("episode_pagination")?.optBoolean("has_more", false) ?: false
        }
        return out
    }

    private fun pdPlayUrl(token: String, lineId: String): String =
        "$PLAY_SCHEME://play/pd?token=${enc(token)}" + if (lineId.isBlank()) "" else "&line=${enc(lineId)}"

    private fun pdResolveLines(token: String): List<JSONObject> {
        val root = pdGet("/v1/playback/resolve/${enc(token)}?view=compact")
        val arr = root.optJSONArray("line_options") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    private suspend fun resolvePdPlay(token: String, lineId: String): String? {
        val lines = runCatching { pdResolveLines(token) }.getOrDefault(emptyList())
        val preferred = if (lineId.isNotBlank()) lines.firstOrNull { it.optString("id") == lineId } else null
        val official = lines.filter { isOfficialLine(it) }.sortedBy { if (it.optString("label").contains("4K", true)) 0 else 1 }
        // 去重：preferred 通常同时存在于 official / lines，否则同一条坏线路会被重复探测多次。
        val candidates = buildList {
            preferred?.let { add(it) }
            addAll(official)
            addAll(lines)
        }.distinctBy { it.optString("id") + "|" + it.optString("url") }
        for (line in candidates) {
            var url = line.optString("url").trim()
            if (url.startsWith("resolve://", true)) {
                val ticket = url.substring("resolve://".length)
                url = runCatching { pdResolveLineTicket(ticket) }.getOrDefault("")
            }
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                if (probePdUrl(url)) return url
                // 探测不通过就继续尝试同集的下一条线路，不把坏地址交给播放器。
            }
        }
        // 中继兜底
        val relay = runCatching {
            httpText("$PD_RELAY/?token=${enc(token)}", mapOf("User-Agent" to PD_UA), timeoutMs = 8_000)
        }.getOrNull()
        if (!relay.isNullOrBlank()) {
            runCatching { JSONObject(relay).optString("url") }.getOrNull()
                ?.takeIf { it.startsWith("http", true) }
                ?.takeIf { probePdUrl(it) }
                ?.let { return it }
        }
        return null
    }

    private fun pdResolveLineTicket(ticket: String): String {
        val root = pdPost("/v1/playback/resolve-line?view=compact", JSONObject().put("ticket", ticket))
        val candidates = listOfNotNull(
            root.optJSONObject("line"),
            root.optJSONObject("data")?.optJSONObject("line"),
            root,
        )
        for (line in candidates) {
            val url = line.optString("url").trim()
            if (url.startsWith("http://", true) || url.startsWith("https://", true)) return url
        }
        return ""
    }

    private fun isOfficialLine(line: JSONObject): Boolean {
        val label = line.optString("label")
        val provider = line.optString("provider_id").lowercase()
        return label.contains("官方") || provider.startsWith("official") || provider.startsWith("bytevod")
    }

    private fun pdGet(pathAndQuery: String): JSONObject = pdRequest("GET", pathAndQuery, null)

    private fun pdPost(pathAndQuery: String, body: JSONObject): JSONObject = pdRequest("POST", pathAndQuery, body)

    private fun pdRequest(method: String, pathAndQuery: String, body: JSONObject?): JSONObject {
        val current = preferredPdHost
        val hosts = (listOf(current) + pdPool.filter { it != current }).distinct()
        var lastError = "片帝接口无响应"
        // 先用最近成功的域名，失败再轮换域名池（每次最多试 3 个，避免搜索首屏被拖死）。
        for (host in hosts.take(3)) {
            val started = System.nanoTime()
            val ts = System.currentTimeMillis().toString()
            val nonce = randomHex(16)
            val msg = "$method\n$pathAndQuery\n$ts\n$nonce"
            val signature = hmacSha256Hex(PD_SIGN_KEY, msg)
            val headers = linkedMapOf(
                "User-Agent" to PD_UA,
                "Accept" to "application/json",
                "x-ai-movie-client-name" to "movie-search-frontend",
                "x-ai-movie-client-version" to "1.0.0",
                "x-ai-movie-build-version" to "dongpiandi-v2026.10.04.1-episode-resume-efd9a7f2e87e-web",
                "x-ai-movie-protocol-version" to "2026-07-05.library-v2.playback-v1",
                "x-ai-movie-timestamp" to ts,
                "x-ai-movie-nonce" to nonce,
                "x-ai-movie-signature" to signature,
            )
            val text = runCatching {
                httpText(
                    host + pathAndQuery,
                    headers,
                    method = method,
                    bodyBytes = body?.toString()?.toByteArray(Charsets.UTF_8),
                    timeoutMs = 4_500,
                )
            }.getOrElse {
                lastError = it.message?.take(80) ?: "网络错误"
                null
            }
            if (text.isNullOrBlank()) continue
            val parsed = runCatching { JSONObject(text) }.getOrNull()
            if (parsed == null) { lastError = "片帝返回了非 JSON 内容"; continue }
            preferredPdHost = host
            return parsed
        }
        throw IllegalStateException("片帝4K 请求失败：$lastError")
    }

    // ==================== 通用 HTTP / 加密工具 ====================

    private fun httpText(
        url: String,
        headers: Map<String, String> = emptyMap(),
        method: String = "GET",
        bodyBytes: ByteArray? = null,
        timeoutMs: Int = 6_000,
    ): String {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = minOf(timeoutMs, 4_000)
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                useCaches = false
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (bodyBytes != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    outputStream.use { it.write(bodyBytes) }
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { reader: BufferedReader ->
                val sb = StringBuilder()
                val buffer = CharArray(8_192)
                while (true) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    sb.append(buffer, 0, read)
                    if (sb.length > 4 * 1024 * 1024) break
                }
                sb.toString()
            }.orEmpty()
            if (code !in 200..299) error("HTTP $code")
            return text
        } finally {
            connection?.disconnect()
        }
    }

    private fun hmacSha256Hex(key: String, message: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val bytes = mac.doFinal(message.toByteArray(Charsets.UTF_8))
        val hex = CharArray(bytes.size * 2)
        val digits = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            hex[i * 2] = digits[v ushr 4]
            hex[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hex)
    }

    private val secureRandom = SecureRandom()
    private fun randomHex(bytes: Int): String {
        val data = ByteArray(bytes)
        secureRandom.nextBytes(data)
        return data.joinToString("") { "%02x".format(it) }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun normalizedImage(raw: String): String {
        val value = raw.trim()
        return when {
            value.startsWith("//") -> "https:$value"
            value.startsWith("http://") -> value.replaceFirst("http://", "https://")
            else -> value
        }
    }

    private fun cleanText(raw: String): String =
        raw.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
}