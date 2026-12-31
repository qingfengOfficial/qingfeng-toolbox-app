package com.toolbox.allinone.media.onlinecinema

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.TimeUnit

/** 取链阶段（对应 视频解析阶段）：解析播放页 → 嗅探网页资源 → 校验地址。 */
internal enum class CinemaResolveStage(val label: String) {
    PAGE("正在解析播放页"),
    SNIFF("正在嗅探网页资源"),
    VERIFY("正在校验播放地址"),
}

/** 最终播放地址的来源（对应 暖纸 StreamVia）。 */
internal enum class CinemaStreamVia(val label: String) {
    DIRECT("直链"),
    PAGE("页面解析"),
    SNIFFER("网页嗅探"),
}

internal data class CinemaResolvedStream(
    val url: String,
    val via: CinemaStreamVia,
    val kind: String,
    val headers: Map<String, String> = emptyMap(),
)

internal const val CINEMA_RESOLVER_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"

private const val MAX_PAGE_BYTES = 2 * 1024 * 1024
private const val MAX_CANDIDATES = 8

private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}

internal val CINEMA_STREAM_ABSOLUTE_REGEX =
    Regex("https?://[^\\s\"'<>()\\\\]+?\\.(?:m3u8|mp4|flv|mpd)(?:\\?[^\\s\"'<>()\\\\]*)?", RegexOption.IGNORE_CASE)
private val relativeStreamRegex =
    Regex("(?:url|src|source|video|file|playurl|play_url|playUrl|m3u8)\\s*[:=]\\s*[\"'](/[^\"'\\s<>]+?\\.(?:m3u8|mp4|flv|mpd)(?:\\?[^\"'\\s<>]*)?)[\"']", RegexOption.IGNORE_CASE)
private val iframeRegex = Regex("<iframe[^>]+src\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
private val adRegex = Regex(
    "(?i)(/ads?/|/adv/|advert|guanggao|/gg/|preroll|adjump|doubleclick|googlesyndication|cnzz|51\\.la|hm\\.baidu|notice\\.libvio\\.)"
)

internal fun isHttpStreamUrl(url: String): Boolean =
    url.startsWith("http://", true) || url.startsWith("https://", true)

/** 直链判定：路径以常见媒体扩展名结尾（允许 query）。暖纸 中对应 StreamVia.DIRECT。 */
internal fun isDirectCinemaStreamUrl(url: String): Boolean {
    val clean = url.trim()
    if (!isHttpStreamUrl(clean)) return false
    val path = runCatching { URI(clean).path }.getOrNull()?.lowercase()
        ?: clean.substringBefore('?').substringBefore('#').lowercase()
    return listOf(".m3u8", ".mp4", ".flv", ".mpd", ".mkv", ".webm", ".mov", ".m4v", ".ts")
        .any { path.endsWith(it) }
}

internal fun cinemaStreamKind(url: String): String {
    val path = runCatching { URI(url).path }.getOrNull()?.lowercase() ?: url.substringBefore('?').lowercase()
    return when {
        path.endsWith(".m3u8") -> "HLS"
        path.endsWith(".mpd") -> "DASH"
        else -> "PROGRESSIVE"
    }
}

internal data class CinemaStreamCandidate(val url: String, val via: CinemaStreamVia)

private fun normalizeEmbeddedHtml(html: String): String =
    html.replace("\\\\/", "/")
        .replace("\\u002F", "/")
        .replace("\\u002f", "/")
        .replace("&amp;", "&")

/** 从播放页 HTML 里按 暖纸 PlayResolver 的三组规则提取候选直链（纯函数，便于单测）。 */
internal fun extractCinemaStreamCandidates(html: String, pageUrl: String): List<CinemaStreamCandidate> {
    val text = normalizeEmbeddedHtml(html)
    val out = ArrayList<CinemaStreamCandidate>()
    val seen = HashSet<String>()
    fun add(url: String, via: CinemaStreamVia) {
        val clean = url.trim().replace("&amp;", "&")
        if (!isHttpStreamUrl(clean)) return
        if (adRegex.containsMatchIn(clean)) return
        if (seen.add(clean)) out += CinemaStreamCandidate(clean, via)
    }
    CINEMA_STREAM_ABSOLUTE_REGEX.findAll(text).forEach { add(it.value, CinemaStreamVia.PAGE) }
    relativeStreamRegex.findAll(text).forEach { match ->
        val rel = match.groupValues.getOrNull(1).orEmpty()
        if (rel.isNotBlank()) {
            runCatching { URI(pageUrl).resolve(rel).toString() }.getOrNull()?.let { add(it, CinemaStreamVia.PAGE) }
        }
    }
    return out.take(MAX_CANDIDATES)
}

internal fun extractCinemaIframes(html: String, pageUrl: String): List<String> {
    val text = normalizeEmbeddedHtml(html)
    return iframeRegex.findAll(text).mapNotNull { match ->
        val raw = match.groupValues.getOrNull(1)?.trim().orEmpty()
        if (raw.isBlank() || raw.startsWith("javascript:", true)) return@mapNotNull null
        runCatching { URI(pageUrl).resolve(raw).toString() }.getOrNull()
            ?.takeIf(::isHttpStreamUrl)
    }.distinct().take(3).toList()
}

private fun httpGetText(url: String, headers: Map<String, String> = emptyMap()): String {
    val builder = Request.Builder().url(url).get()
        .header("User-Agent", CINEMA_RESOLVER_UA)
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
    headers.forEach { (key, value) -> builder.header(key, value) }
    client.newCall(builder.build()).execute().use { response ->
        if (!response.isSuccessful) error("播放页返回 HTTP ${response.code}")
        val stream = response.body?.byteStream() ?: return ""
        val bytes = stream.use { it.readNBytes(MAX_PAGE_BYTES) }
        return String(bytes, Charsets.UTF_8)
    }
}

private fun probeCandidate(url: String, referer: String): Boolean = runCatching {
    val request = Request.Builder().url(url).get()
        .header("User-Agent", CINEMA_RESOLVER_UA)
        .header("Referer", referer)
        .header("Range", "bytes=0-0")
        .build()
    client.newCall(request).execute().use { response ->
        val code = response.code
        code in 200..399 || code == 403 || code == 405 || code == 416
    }
}.getOrDefault(false)

private fun originOf(url: String): String = runCatching {
    val uri = URI(url)
    val port = if (uri.port > 0) ":${uri.port}" else ""
    "${uri.scheme}://${uri.host}$port/"
}.getOrDefault("")

/**
 * 参考 暖纸 PlayResolver 的分阶段取链：
 * 直链直接返回；页面 URL 先抓 HTML 抽 m3u8/mp4/flv/mpd，再尝试 iframe，
 * 最后带 Range 探针校验候选地址，校验失败的候选排到后面。
 */
internal suspend fun resolveCinemaStream(url: String, referer: String = ""): CinemaResolvedStream =
    withContext(Dispatchers.IO) {
        val clean = url.trim()
        require(isHttpStreamUrl(clean)) { "播放地址不是 http/https：${clean.take(60)}" }
        if (isDirectCinemaStreamUrl(clean)) {
            return@withContext CinemaResolvedStream(clean, CinemaStreamVia.DIRECT, cinemaStreamKind(clean))
        }
        val headers = mapOf("Referer" to referer.ifBlank { originOf(clean) })
        val html = httpGetText(clean, headers)
        val directCandidates = extractCinemaStreamCandidates(html, clean).toMutableList()
        val sniffCandidates = ArrayList<CinemaStreamCandidate>()
        if (directCandidates.isEmpty()) {
            for (frame in extractCinemaIframes(html, clean)) {
                val frameHtml = runCatching { httpGetText(frame, headers + ("Referer" to clean)) }.getOrNull() ?: continue
                extractCinemaStreamCandidates(frameHtml, frame).forEach { candidate ->
                    if (sniffCandidates.none { it.url == candidate.url }) {
                        sniffCandidates += candidate.copy(via = CinemaStreamVia.SNIFFER)
                    }
                }
            }
        }
        val all = (directCandidates + sniffCandidates).distinctBy { it.url }.take(MAX_CANDIDATES)
        if (all.isEmpty()) error("播放页未找到 m3u8/mp4 直链，该片源需要外部解析器")
        val chosen = all.firstOrNull { probeCandidate(it.url, originOf(clean)) } ?: all.first()
        val chosenHeaders = headers + if (chosen.via == CinemaStreamVia.DIRECT) emptyMap() else mapOf("Referer" to clean)
        CinemaResolvedStream(chosen.url, chosen.via, cinemaStreamKind(chosen.url), chosenHeaders)
    }
