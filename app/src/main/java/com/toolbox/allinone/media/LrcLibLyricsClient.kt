/*
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * The LrcLib lookup strategy (title cleanup, duration-aware query with a duration-less retry,
 * synced-lyrics only) and the placeholder-lyric list are adapted from MeloX-Android
 * (https://github.com/lladlam/MeloX-Android), files
 * android/app/src/main/kotlin/com/lladlam/melox/core/lyrics/LrcLibLyricsClient.kt and
 * LyricAvailability.kt. Copyright remains with the respective upstream authors/contributors.
 * Networking, caching and error handling are rewritten for Qingfeng Toolbox.
 */
package com.toolbox.allinone.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Last-resort synced lyrics from LrcLib (open, key-less database keyed by title/artist/duration).
 *
 * Only line-synchronized lyrics are used: plain text has no timeline and the lyric view is
 * time-driven. A miss is the ordinary case and always answers null instead of throwing.
 * Privacy: the request carries the song title, artist and duration to lrclib.net; see PRIVACY.md.
 */
object LrcLibLyricsClient {
    private const val ENDPOINT = "https://lrclib.net/api/get"
    private const val USER_AGENT = "QingFengToolbox/2.3 (Android; lyrics fallback)"
    private const val TIMEOUT_MS = 6_000
    private const val MAX_BODY_BYTES = 512 * 1024
    private const val MAX_CACHE = 64

    /** In-memory LRU (including negative results) so repeated opens of the same song don't re-request. */
    private val cache = object : LinkedHashMap<String, String>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > MAX_CACHE
    }

    suspend fun syncedLrc(title: String, artist: String, durationMs: Long): String? {
        val cleanTitle = title.substringBefore(" (").substringBefore("（").trim().ifBlank { title.trim() }
        val cleanArtist = artist.trim()
        if (cleanTitle.isBlank() || cleanArtist.isBlank()) return null
        val key = "${cleanTitle.lowercase()}|${cleanArtist.lowercase()}|${durationMs / 1000}"
        synchronized(cache) { cache[key] }?.let { return it.takeIf(String::isNotEmpty) }
        val found = withContext(Dispatchers.IO) {
            val body = get(url(cleanTitle, cleanArtist, durationMs.takeIf { it > 0L }))
                ?: get(url(cleanTitle, cleanArtist, null))
            body?.let { runCatching { JSONObject(it).optString("syncedLrc") }.getOrNull() }
                ?.takeIf { it.isNotBlank() }
        }
        synchronized(cache) { cache[key] = found.orEmpty() }
        return found
    }

    private fun url(title: String, artist: String, durationMs: Long?): String = buildString {
        append(ENDPOINT).append("?track_name=").append(URLEncoder.encode(title, "UTF-8"))
        append("&artist_name=").append(URLEncoder.encode(artist, "UTF-8"))
        if (durationMs != null) append("&duration=").append(durationMs / 1000)
    }

    /** Null on anything but a 200 (LrcLib answers 404 for "no match"), on oversized bodies, and on any I/O error. */
    private fun get(url: String): String? = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("User-Agent", USER_AGENT)
            if (conn.responseCode != 200) return@runCatching null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size > MAX_BODY_BYTES) null else bytes.toString(Charsets.UTF_8)
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

/** Provider status messages ("纯音乐，请欣赏", "暂无歌词") are not lyrics and must not stop cross-source fallback. */
object LyricPlaceholders {
    private val texts = setOf(
        "此歌曲为没有填词的纯音乐请您欣赏",
        "此歌曲为没有填词的纯音乐请欣赏",
        "此歌曲為沒有填詞的純音樂請您欣賞",
        "此歌曲為沒有填詞的純音樂請欣賞",
        "此歌曲为dj舞曲请您欣赏",
        "此歌曲为没有填词的dj舞曲请您欣赏",
        "纯音乐请欣赏", "纯音乐请您欣赏", "纯音乐",
        "純音樂請欣賞", "純音樂請您欣賞", "純音樂",
        "暂无歌词", "暫無歌詞", "此歌曲暂无歌词", "此歌曲暫無歌詞",
    )

    fun isPlaceholder(text: String): Boolean =
        text.filter { it.isLetterOrDigit() }.lowercase() in texts

    /** True when every non-blank line is a provider placeholder (an empty list is handled by the caller). */
    fun onlyPlaceholders(lines: List<LyricLine>): Boolean {
        val visible = lines.filter { it.text.isNotBlank() }
        return visible.isNotEmpty() && visible.all { isPlaceholder(it.text) }
    }
}
