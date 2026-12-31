package com.toolbox.allinone.media.onlinecinema

import android.net.Uri
import com.toolbox.allinone.media.LinkProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

enum class CinemaCategory(val label: String, val extraQuery: String) {
    FEATURE("电影", "mediatype:movies"),
    ANIMATION("动画", "mediatype:movies AND (subject:animation OR collection:animationandcartoons)"),
    DOCUMENTARY("纪录片", "mediatype:movies AND (subject:documentary OR collection:documentaryfilms)"),
    TV("剧集", "mediatype:movies AND (collection:classic_tv OR subject:television)"),
}

/**
 * Legal-first online cinema repository:
 * - the built-in catalogue only queries Internet Archive items with a recognised public-domain or
 *   Creative Commons licence, and re-checks that licence before returning a playable MP4;
 * - IPTV playlists are supplied by the user and are never bundled with the app.
 */
object OnlineCinemaRepository {
    const val MAX_CHANNELS = 3000
    const val MAX_CHANNEL_LINES = 5
    private const val MAX_PLAYLIST_BYTES = 8 * 1024 * 1024
    private const val MAX_EPG_BYTES = 8 * 1024 * 1024
    private const val USER_AGENT = "QingfengToolbox/2.9 OnlineCinema"

    suspend fun searchFilms(
        query: String,
        category: CinemaCategory,
        page: Int = 1,
    ): List<CinemaFilm> = withContext(Dispatchers.IO) {
        val license = "(licenseurl:http*creativecommons.org* OR licenseurl:http*publicdomain*)"
        val safeQuery = query.trim()
            .replace(Regex("[^\\p{L}\\p{N}\\s.-]"), " ")
            .replace(Regex("\\s+"), " ")
            .take(80)
        val titleQuery = if (safeQuery.isBlank()) "" else " AND title:\"$safeQuery\""
        val fullQuery = "${category.extraQuery} AND $license$titleQuery"
        val safePage = page.coerceIn(1, 20)
        val url = "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(fullQuery, "UTF-8")}" +
            "&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=year&fl%5B%5D=description&fl%5B%5D=licenseurl" +
            "&sort%5B%5D=downloads%20desc&rows=24&page=$safePage&output=json"
        val root = JSONObject(getText(url, 4 * 1024 * 1024))
        val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: JSONArray()
        buildList {
            for (index in 0 until minOf(docs.length(), 24)) {
                val item = docs.optJSONObject(index) ?: continue
                val identifier = item.optString("identifier").trim()
                val title = item.optString("title").trim()
                val licenseUrl = item.optString("licenseurl").trim()
                if (!identifier.matches(Regex("[A-Za-z0-9._-]{1,180}")) || title.isBlank()) continue
                if (!isRecognizedOpenLicense(licenseUrl)) continue
                val description = item.optString("description")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                add(
                    CinemaFilm(
                        id = "archive:$identifier",
                        identifier = identifier,
                        title = title.take(180),
                        description = description.take(1400),
                        year = item.optString("year").take(4),
                        poster = "https://archive.org/services/img/$identifier",
                        licenseUrl = licenseUrl,
                        provider = "Internet Archive · 公版 / CC 标注",
                    )
                )
            }
        }
    }

    suspend fun resolveFilm(film: CinemaFilm): CinemaPlayback = withContext(Dispatchers.IO) {
        require(film.identifier.matches(Regex("[A-Za-z0-9._-]{1,180}"))) { "无效的 Internet Archive 标识符" }
        val root = JSONObject(getText("https://archive.org/metadata/${film.identifier}", 4 * 1024 * 1024))
        val metadata = root.optJSONObject("metadata") ?: error("条目没有元数据")
        val license = metadata.optString("licenseurl")
        require(isRecognizedOpenLicense(license)) { "该条目没有公版 / Creative Commons 许可标注，已阻止播放" }
        val files = root.optJSONArray("files") ?: error("条目没有文件列表")
        val candidates = buildList {
            for (index in 0 until minOf(files.length(), 1000)) {
                val file = files.optJSONObject(index) ?: continue
                val name = file.optString("name")
                val format = file.optString("format")
                if (name.isBlank() || file.optString("private") == "true") continue
                if (!name.endsWith(".mp4", true)) continue
                if (name.contains("__ia_thumb") || name.contains("sample", true)) continue
                add(name to format)
            }
        }
        if (candidates.isEmpty()) error("此条目没有可直接播放的 MP4 文件")
        // MPEG4 格式优先，其余候选在后；逐个探测，探测通过的首个地址才返回。
        val ordered = candidates.sortedByDescending { (_, format) ->
            format.contains("MPEG4", true) || format.contains("MP4", true)
        }
        var lastProbe: LinkProbe.Result? = null
        for ((name, _) in ordered.take(4)) {
            val filePath = Uri.encode(name, "-_.!~'()*")
            val candidateUrl = "https://archive.org/download/${film.identifier}/$filePath"
            val probe = LinkProbe.probe(candidateUrl, targetBytes = 2 * 1024, timeoutMs = 4_500L)
            if (probe.ok) {
                return@withContext CinemaPlayback(
                    film = film.copy(
                        title = metadata.optString("title").ifBlank { film.title }.take(180),
                        description = metadata.optString("description")
                            .replace(Regex("<[^>]+>"), " ")
                            .replace(Regex("\\s+"), " ")
                            .trim().take(1400),
                        licenseUrl = license,
                    ),
                    url = candidateUrl,
                )
            }
            lastProbe = probe
        }
        error("找到的 MP4 地址探测失败（${LinkProbe.failureLabel(lastProbe ?: LinkProbe.Result(false, -1, "", 0L, 0, "status", ""))}）")
    }

    suspend fun fetchPlaylist(url: String): String = withContext(Dispatchers.IO) {
        require(isHttpUrl(url)) { "播放列表地址必须是 http:// 或 https://" }
        getText(url, MAX_PLAYLIST_BYTES, accept = "audio/x-mpegurl, application/vnd.apple.mpegurl, text/plain, */*")
    }

    suspend fun fetchEpg(url: String): String = withContext(Dispatchers.IO) {
        require(isHttpUrl(url)) { "EPG 地址必须是 http:// 或 https://" }
        getText(url, MAX_EPG_BYTES, accept = "application/xml, text/xml, application/xhtml+xml, */*")
    }

    fun parseM3u(text: String, playlistId: String): List<IptvChannel> {
        val pending = ArrayList<IptvChannel>(64)
        var current: PendingChannel? = null
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim().removePrefix("\uFEFF")
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    current = parseExtInf(line)
                }
                line.startsWith("#EXTGRP", ignoreCase = true) -> {
                    current?.let { info ->
                        val group = line.substringAfter(':', "").trim()
                        if (group.isNotBlank()) info.group = group.take(60)
                    }
                }
                line.isBlank() || line.startsWith("#") -> Unit
                current != null && isHttpUrl(line) -> {
                    val info = current
                    val name = info.name.ifBlank { info.tvgName }.ifBlank { "未命名频道" }.take(120)
                    val channel = IptvChannel(
                        id = channelId(line),
                        name = name,
                        url = line.take(2048),
                        group = info.group.ifBlank { "未分组" }.take(60),
                        logo = info.logo.takeIf(::isHttpUrl).orEmpty().take(2048),
                        tvgId = info.tvgId.take(120),
                    )
                    val existingIndex = pending.indexOfFirst { channelKey(it) == channelKey(channel) }
                    if (existingIndex >= 0) {
                        val existing = pending[existingIndex]
                        val lines = (listOf(existing.url) + existing.backupUrls + channel.url)
                            .filter(::isHttpUrl)
                            .distinct()
                            .take(MAX_CHANNEL_LINES)
                        pending[existingIndex] = existing.copy(
                            logo = existing.logo.ifBlank { channel.logo },
                            backupUrls = lines.filterNot { it == existing.url },
                        )
                    } else {
                        pending += channel
                    }
                    current = null
                }
                else -> Unit
            }
            if (pending.size >= MAX_CHANNELS) return buildList { addAll(pending) }
        }
        return pending.take(MAX_CHANNELS)
    }

    fun channelId(url: String): String = "ch_" + Integer.toHexString(url.hashCode())

    /** Prefer tvg-id; fall back to name + group so same-name channels in different groups do not merge. */
    fun channelKey(channel: IptvChannel): String {
        val tvgId = channel.tvgId.trim().lowercase(Locale.ROOT)
        if (tvgId.isNotBlank()) return "id:$tvgId"
        val name = channel.name.trim().lowercase(Locale.ROOT)
        val group = channel.group.trim().lowercase(Locale.ROOT)
        return "name:$name|group:$group"
    }

    fun parsePlaylistName(text: String, fallback: String): String {
        val firstInfo = text.lineSequence().firstOrNull { it.trim().startsWith("#EXTINF", true) }
        val tvgName = firstInfo?.let { parseExtInf(it).tvgName }.orEmpty()
        return tvgName.takeIf { it.isNotBlank() }?.take(60) ?: fallback.take(60)
    }

    suspend fun probeChannel(url: String): IptvProbe = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Range", "bytes=0-2047")
            }
            try {
                val code = connection.responseCode
                val contentType = connection.contentType.orEmpty()
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val bytes = stream?.use { input ->
                    val buffer = ByteArray(2048)
                    val read = input.read(buffer)
                    if (read <= 0) ByteArray(0) else buffer.copyOf(read)
                } ?: ByteArray(0)
                val head = String(bytes, StandardCharsets.UTF_8).trimStart()
                val isHls = head.startsWith("#EXTM3U")
                val ok = code in 200..399 && (isHls || contentType.contains("video", true) || contentType.contains("mpegurl", true) || bytes.isNotEmpty())
                IptvProbe(ok, System.currentTimeMillis() - started, "HTTP $code · ${if (isHls) "HLS" else contentType.ifBlank { "未知类型" }}")
            } finally {
                connection.disconnect()
            }
        }.getOrElse { IptvProbe(false, System.currentTimeMillis() - started, it.message ?: "连接失败") }
    }

    fun isHttpUrl(value: String): Boolean {
        val text = value.trim()
        if (!text.startsWith("http://", true) && !text.startsWith("https://", true)) return false
        val uri = runCatching { java.net.URI(text) }.getOrNull() ?: return false
        return (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) && !uri.host.isNullOrBlank()
    }

    private fun parseExtInf(line: String): PendingChannel {
        val attributes = line.substringBefore(',').let { head ->
            Regex("([A-Za-z0-9_-]+)=\"([^\"]*)\"").findAll(head).associate { it.groupValues[1].lowercase(Locale.ROOT) to it.groupValues[2] }
        }
        val displayName = line.substringAfter(',', "").trim()
        return PendingChannel(
            name = displayName,
            tvgName = attributes["tvg-name"].orEmpty(),
            tvgId = attributes["tvg-id"].orEmpty(),
            logo = attributes["tvg-logo"].orEmpty(),
            group = attributes["group-title"].orEmpty(),
        )
    }

    private fun isRecognizedOpenLicense(value: String): Boolean {
        val uri = runCatching { Uri.parse(value.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        val path = uri.path?.lowercase(Locale.ROOT).orEmpty()
        return scheme in setOf("http", "https") &&
            host in setOf("creativecommons.org", "www.creativecommons.org") &&
            (path.startsWith("/licenses/") || path.startsWith("/publicdomain/"))
    }

    private fun getText(url: String, maxBytes: Int, accept: String = "application/json, text/plain, */*"): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val bytes = stream?.use { readBounded(it, maxBytes) } ?: ByteArray(0)
            if (code !in 200..299) error("HTTP $code：${String(bytes, StandardCharsets.UTF_8).take(140)}")
            String(bytes, StandardCharsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    private fun readBounded(input: java.io.InputStream, maxBytes: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            require(total <= maxBytes) { "响应超过 ${maxBytes / 1024} KB 限制" }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private data class PendingChannel(
        val name: String = "",
        val tvgName: String = "",
        val tvgId: String = "",
        val logo: String = "",
        var group: String = "",
    )
}
