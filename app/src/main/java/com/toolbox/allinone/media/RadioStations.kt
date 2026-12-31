package com.toolbox.allinone.media

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal data class RadioStation(
    val id: String,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String = "",
    val country: String = "",
    val language: String = "",
    val tags: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    val homepage: String = "",
    val isCustom: Boolean = false,
) {
    val metaLine: String
        get() = listOf(country, language, tags)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" · ")

    val qualityLine: String
        get() = listOf(
            codec.trim(),
            if (bitrate > 0) "$bitrate kbps" else "",
        ).filter { it.isNotEmpty() }.joinToString(" · ")
}

internal enum class RadioScope(val label: String) {
    DOMESTIC("国内"),
    INTERNATIONAL("国际"),
}

internal fun normalizeRadioStreamUrl(raw: String): String = raw.trim()

/** 仅接受 http/https 直播流，拒绝空白、javascript: 等非流地址。 */
internal fun isValidRadioStreamUrl(raw: String): Boolean {
    val url = normalizeRadioStreamUrl(raw)
    if (url.isEmpty() || url.any { it.isWhitespace() }) return false
    val lower = url.lowercase()
    return (lower.startsWith("http://") || lower.startsWith("https://")) && lower.length > 8
}

/**
 * R85：公开 Radio Browser 目录客户端（非 内置视频接口）。
 * 只读取公开电台元数据，不下载或缓存音频；音频由 ExoPlayer 直接播放直播流。
 */
internal object RadioCatalog {
    private val apiHosts = listOf(
        "https://de1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info",
        "https://at1.api.radio-browser.info",
    )

    suspend fun search(
        scope: RadioScope,
        query: String,
        limit: Int = 40,
    ): List<RadioStation> {
        val safeLimit = limit.coerceIn(1, 60)
        val path = buildString {
            append("/json/stations/search?hidebroken=true&order=clickcount&reverse=true")
            append("&limit=").append(safeLimit)
            if (scope == RadioScope.DOMESTIC) append("&countrycode=CN")
            val keyword = query.trim()
            if (keyword.isNotEmpty()) {
                append("&name=").append(URLEncoder.encode(keyword, "UTF-8"))
            }
        }
        return parseStations(fetchJson(path))
    }

    private suspend fun fetchJson(path: String): String = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (host in apiHosts) {
            val connection = (URL(host + path).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "QingFengToolbox/2.6 (Android)")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) error("HTTP $code")
                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                return@withContext body
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                lastError = t
            } finally {
                connection.disconnect()
            }
        }
        throw lastError ?: IllegalStateException("电台目录不可用")
    }

    internal fun parseStations(json: String): List<RadioStation> {
        val array = JSONArray(json)
        val stations = ArrayList<RadioStation>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val streamUrl = normalizeRadioStreamUrl(
                obj.optString("url_resolved").ifBlank { obj.optString("url") }
            )
            if (!isValidRadioStreamUrl(streamUrl)) continue
            val name = obj.optString("name").trim().ifBlank { "未命名电台" }
            val uuid = obj.optString("stationuuid").trim().ifBlank { streamUrl }
            stations += RadioStation(
                id = uuid,
                name = name,
                streamUrl = streamUrl,
                faviconUrl = obj.optString("favicon").trim(),
                country = obj.optString("country").trim(),
                language = obj.optString("language").trim(),
                tags = obj.optString("tags").trim(),
                codec = obj.optString("codec").trim(),
                bitrate = obj.optInt("bitrate", 0).coerceAtLeast(0),
                homepage = obj.optString("homepage").trim(),
            )
        }
        return stations.distinctBy { it.streamUrl }.take(60)
    }
}

/** 本机收藏、最近收听与自定义电台（最多 100 收藏 / 30 最近 / 50 自定义）。 */
internal class RadioStationStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun favorites(): List<RadioStation> = decode(prefs.getString(KEY_FAVORITES, null))

    fun recents(): List<RadioStation> = decode(prefs.getString(KEY_RECENTS, null))

    fun customStations(): List<RadioStation> = decode(prefs.getString(KEY_CUSTOM, null))

    fun toggleFavorite(station: RadioStation): Boolean {
        val current = favorites().toMutableList()
        val removed = current.removeAll { it.id == station.id || it.streamUrl == station.streamUrl }
        if (!removed) current.add(0, station)
        while (current.size > MAX_FAVORITES) current.removeAt(current.size - 1)
        prefs.edit().putString(KEY_FAVORITES, encode(current)).apply()
        return !removed
    }

    fun isFavorite(station: RadioStation): Boolean =
        favorites().any { it.id == station.id || it.streamUrl == station.streamUrl }

    fun recordRecent(station: RadioStation) {
        val current = recents()
            .filterNot { it.id == station.id || it.streamUrl == station.streamUrl }
            .toMutableList()
        current.add(0, station)
        while (current.size > MAX_RECENTS) current.removeAt(current.size - 1)
        prefs.edit().putString(KEY_RECENTS, encode(current)).apply()
    }

    fun saveCustom(station: RadioStation): Boolean {
        val name = station.name.trim()
        val streamUrl = normalizeRadioStreamUrl(station.streamUrl)
        if (name.isEmpty() || !isValidRadioStreamUrl(streamUrl)) return false
        val clean = station.copy(
            id = station.id.ifBlank { "custom-${System.currentTimeMillis()}" },
            name = name,
            streamUrl = streamUrl,
            tags = station.tags.trim(),
            isCustom = true,
        )
        val current = customStations().filterNot { it.id == clean.id }.toMutableList()
        current.add(0, clean)
        while (current.size > MAX_CUSTOM) current.removeAt(current.size - 1)
        prefs.edit().putString(KEY_CUSTOM, encode(current)).apply()
        return true
    }

    fun deleteCustom(id: String) {
        val current = customStations().filterNot { it.id == id }
        prefs.edit().putString(KEY_CUSTOM, encode(current)).apply()
    }

    private fun encode(list: List<RadioStation>): String {
        val array = JSONArray()
        list.forEach { station ->
            array.put(JSONObject().apply {
                put("id", station.id)
                put("name", station.name)
                put("streamUrl", station.streamUrl)
                put("faviconUrl", station.faviconUrl)
                put("country", station.country)
                put("language", station.language)
                put("tags", station.tags)
                put("codec", station.codec)
                put("bitrate", station.bitrate)
                put("homepage", station.homepage)
                put("isCustom", station.isCustom)
            })
        }
        return array.toString()
    }

    private fun decode(raw: String?): List<RadioStation> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val result = ArrayList<RadioStation>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val streamUrl = normalizeRadioStreamUrl(obj.optString("streamUrl"))
                if (!isValidRadioStreamUrl(streamUrl)) continue
                result += RadioStation(
                    id = obj.optString("id").trim().ifBlank { streamUrl },
                    name = obj.optString("name").trim().ifBlank { "未命名电台" },
                    streamUrl = streamUrl,
                    faviconUrl = obj.optString("faviconUrl").trim(),
                    country = obj.optString("country").trim(),
                    language = obj.optString("language").trim(),
                    tags = obj.optString("tags").trim(),
                    codec = obj.optString("codec").trim(),
                    bitrate = obj.optInt("bitrate", 0).coerceAtLeast(0),
                    homepage = obj.optString("homepage").trim(),
                    isCustom = obj.optBoolean("isCustom", false),
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val PREFS_NAME = "qf_radio_stations_v1"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_RECENTS = "recents"
        private const val KEY_CUSTOM = "custom"
        private const val MAX_FAVORITES = 100
        private const val MAX_RECENTS = 30
        private const val MAX_CUSTOM = 50
    }
}