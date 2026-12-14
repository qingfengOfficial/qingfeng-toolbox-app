package com.toolbox.allinone.media.onlinecinema

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

data class CinemaFilm(
    val id: String,
    val identifier: String,
    val title: String,
    val description: String = "",
    val year: String = "",
    val poster: String = "",
    val licenseUrl: String = "",
    val provider: String = "Internet Archive",
)

data class CinemaPlayback(
    val film: CinemaFilm,
    val url: String,
)

data class IptvChannel(
    val id: String,
    val name: String,
    val url: String,
    val group: String = "未分组",
    val logo: String = "",
    val tvgId: String = "",
    /** 同一频道的备用直链；播放器失败时按顺序回退，不保存请求头或登录信息。 */
    val backupUrls: List<String> = emptyList(),
)

data class IptvPlaylist(
    val id: String,
    val name: String,
    val sourceUrl: String = "",
    val importedAt: Long = System.currentTimeMillis(),
    val channels: List<IptvChannel> = emptyList(),
)

data class IptvProbe(
    val ok: Boolean,
    val latencyMs: Long,
    val detail: String,
)

data class IptvHealth(
    val ok: Boolean,
    val latencyMs: Long,
    val detail: String = "",
    val checkedAt: Long = System.currentTimeMillis(),
)

/** Film favorites are separate from the existing video-center favorites so old shelf data stays untouched. */
class CinemaFavoriteStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(): List<CinemaFilm> = runCatching {
        val array = JSONArray(prefs.getString(KEY_FILMS, "[]") ?: "[]")
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val identifier = item.optString("identifier").trim()
                val title = item.optString("title").trim()
                if (identifier.isBlank() || title.isBlank()) continue
                add(
                    CinemaFilm(
                        id = item.optString("id", "archive:$identifier"),
                        identifier = identifier,
                        title = title.take(180),
                        description = item.optString("description").take(1400),
                        year = item.optString("year").take(4),
                        poster = item.optString("poster").take(2048),
                        licenseUrl = item.optString("licenseUrl").take(2048),
                        provider = item.optString("provider", "Internet Archive"),
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun contains(identifier: String): Boolean = all().any { it.identifier == identifier }

    fun toggle(film: CinemaFilm): Boolean {
        val current = all().toMutableList()
        val existing = current.indexOfFirst { it.identifier == film.identifier }
        val added = existing < 0
        if (added) current.add(0, film) else current.removeAt(existing)
        persist(current)
        return added
    }

    private fun persist(films: List<CinemaFilm>) {
        val array = JSONArray()
        films.take(MAX).forEach { film ->
            array.put(
                JSONObject()
                    .put("id", film.id)
                    .put("identifier", film.identifier)
                    .put("title", film.title)
                    .put("description", film.description)
                    .put("year", film.year)
                    .put("poster", film.poster)
                    .put("licenseUrl", film.licenseUrl)
                    .put("provider", film.provider)
            )
        }
        prefs.edit().putString(KEY_FILMS, array.toString()).apply()
    }

    private companion object {
        const val PREFS = "qf_online_cinema_v1"
        const val KEY_FILMS = "film_favorites"
        const val MAX = 200
    }
}

class IptvStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun playlists(): List<IptvPlaylist> = runCatching {
        val array = JSONArray(prefs.getString(KEY_PLAYLISTS, "[]") ?: "[]")
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                val name = item.optString("name").trim()
                if (id.isBlank() || name.isBlank()) continue
                val channelArray = item.optJSONArray("channels") ?: JSONArray()
                val channels = buildList {
                    for (channelIndex in 0 until minOf(channelArray.length(), OnlineCinemaRepository.MAX_CHANNELS)) {
                        val channel = channelArray.optJSONObject(channelIndex) ?: continue
                        val url = channel.optString("url").trim()
                        val channelName = channel.optString("name").trim()
                        if (!OnlineCinemaRepository.isHttpUrl(url) || channelName.isBlank()) continue
                        val backupArray = channel.optJSONArray("backupUrls") ?: JSONArray()
                        val backups = buildList {
                            for (backupIndex in 0 until minOf(backupArray.length(), OnlineCinemaRepository.MAX_CHANNEL_LINES - 1)) {
                                val backup = backupArray.optString(backupIndex).trim()
                                if (OnlineCinemaRepository.isHttpUrl(backup) && backup != url && backup !in this) {
                                    add(backup.take(2048))
                                }
                            }
                        }
                        add(
                            IptvChannel(
                                id = channel.optString("id").ifBlank { OnlineCinemaRepository.channelId(url) },
                                name = channelName.take(120),
                                url = url,
                                group = channel.optString("group", "未分组").ifBlank { "未分组" }.take(60),
                                logo = channel.optString("logo").take(2048),
                                tvgId = channel.optString("tvgId").take(120),
                                backupUrls = backups,
                            )
                        )
                    }
                }
                add(
                    IptvPlaylist(
                        id = id.take(80),
                        name = name.take(80),
                        sourceUrl = item.optString("sourceUrl").take(2048),
                        importedAt = item.optLong("importedAt", 0L),
                        channels = channels,
                    )
                )
            }
        }.sortedByDescending { it.importedAt }.take(MAX_PLAYLISTS)
    }.getOrDefault(emptyList())

    @Synchronized
    fun savePlaylist(playlist: IptvPlaylist) {
        val current = playlists().filterNot { it.id == playlist.id }.toMutableList()
        current.add(0, playlist.copy(channels = playlist.channels.take(OnlineCinemaRepository.MAX_CHANNELS)))
        persistPlaylists(current)
    }

    @Synchronized
    fun removePlaylist(id: String) {
        persistPlaylists(playlists().filterNot { it.id == id })
        val favorites = favorites().filterNot { it.startsWith("$id:") }.toSet()
        persistFavorites(favorites)
    }

    fun allChannels(): List<IptvChannel> {
        val merged = LinkedHashMap<String, IptvChannel>()
        playlists().forEach { playlist ->
            playlist.channels.forEach { source ->
                val channel = source.copy(id = "${playlist.id}:${source.id}")
                val key = OnlineCinemaRepository.channelKey(channel)
                val existing = merged[key]
                if (existing == null) {
                    merged[key] = channel
                } else {
                    val lines = (listOf(existing.url) + existing.backupUrls +
                        listOf(channel.url) + channel.backupUrls)
                        .filter(OnlineCinemaRepository::isHttpUrl)
                        .distinct()
                        .take(OnlineCinemaRepository.MAX_CHANNEL_LINES)
                    merged[key] = existing.copy(
                        logo = existing.logo.ifBlank { channel.logo },
                        tvgId = existing.tvgId.ifBlank { channel.tvgId },
                        backupUrls = lines.filterNot { it == existing.url },
                    )
                }
            }
        }
        return merged.values.toList()
    }

    fun favorites(): Set<String> = runCatching {
        val array = JSONArray(prefs.getString(KEY_FAVORITES, "[]") ?: "[]")
        buildSet { for (index in 0 until array.length()) array.optString(index).takeIf { it.isNotBlank() }?.let(::add) }
    }.getOrDefault(emptySet())

    fun toggleFavorite(channelId: String): Boolean {
        val current = favorites().toMutableSet()
        val added = current.add(channelId)
        if (!added) current.remove(channelId)
        persistFavorites(current)
        return added
    }

    fun epgUrl(): String = prefs.getString(KEY_EPG_URL, "").orEmpty()

    fun saveEpgUrl(url: String) {
        prefs.edit().putString(KEY_EPG_URL, url.trim().take(2048)).apply()
    }

    private fun persistPlaylists(playlists: List<IptvPlaylist>) {
        val array = JSONArray()
        playlists.take(MAX_PLAYLISTS).forEach { playlist ->
            val channels = JSONArray()
            playlist.channels.take(OnlineCinemaRepository.MAX_CHANNELS).forEach { channel ->
                channels.put(
                    JSONObject()
                        .put("id", channel.id)
                        .put("name", channel.name)
                        .put("url", channel.url)
                        .put("group", channel.group)
                        .put("logo", channel.logo)
                        .put("tvgId", channel.tvgId)
                        .put("backupUrls", JSONArray(channel.backupUrls.take(OnlineCinemaRepository.MAX_CHANNEL_LINES - 1)))
                )
            }
            array.put(
                JSONObject()
                    .put("id", playlist.id)
                    .put("name", playlist.name)
                    .put("sourceUrl", playlist.sourceUrl)
                    .put("importedAt", playlist.importedAt)
                    .put("channels", channels)
            )
        }
        prefs.edit().putString(KEY_PLAYLISTS, array.toString()).apply()
    }

    private fun persistFavorites(ids: Set<String>) {
        prefs.edit().putString(KEY_FAVORITES, JSONArray(ids.take(2000)).toString()).apply()
    }

    private companion object {
        const val PREFS = "qf_online_cinema_v1"
        const val KEY_PLAYLISTS = "iptv_playlists"
        const val KEY_FAVORITES = "iptv_favorites"
        const val KEY_EPG_URL = "iptv_epg_url"
        const val MAX_PLAYLISTS = 5
    }
}

/** 频道巡检结果按直链保存，最多 3000 条；只记录可用性、延迟和检测时间。 */
class IptvHealthStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun all(): Map<String, IptvHealth> = runCatching {
        val array = JSONArray(prefs.getString(KEY_HEALTH, "[]") ?: "[]")
        buildMap {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val url = item.optString("url").trim()
                if (!OnlineCinemaRepository.isHttpUrl(url)) continue
                put(
                    url,
                    IptvHealth(
                        ok = item.optBoolean("ok", false),
                        latencyMs = item.optLong("latencyMs", 0L).coerceAtLeast(0L),
                        detail = item.optString("detail").take(160),
                        checkedAt = item.optLong("checkedAt", 0L),
                    ),
                )
            }
        }
    }.getOrDefault(emptyMap())

    @Synchronized
    fun save(url: String, probe: IptvProbe) {
        val current = all().toMutableMap()
        current[url.take(2048)] = IptvHealth(
            ok = probe.ok,
            latencyMs = probe.latencyMs.coerceAtLeast(0L),
            detail = probe.detail.take(160),
            checkedAt = System.currentTimeMillis(),
        )
        persist(current)
    }

    @Synchronized
    fun saveAll(results: Map<String, IptvProbe>) {
        val current = all().toMutableMap()
        val now = System.currentTimeMillis()
        results.forEach { (url, probe) ->
            current[url.take(2048)] = IptvHealth(
                ok = probe.ok,
                latencyMs = probe.latencyMs.coerceAtLeast(0L),
                detail = probe.detail.take(160),
                checkedAt = now,
            )
        }
        persist(current)
    }

    @Synchronized
    fun clear() {
        prefs.edit().remove(KEY_HEALTH).apply()
    }

    private fun persist(results: Map<String, IptvHealth>) {
        val array = JSONArray()
        results.entries
            .sortedByDescending { it.value.checkedAt }
            .take(MAX_HEALTH)
            .forEach { (url, health) ->
                array.put(
                    JSONObject()
                        .put("url", url)
                        .put("ok", health.ok)
                        .put("latencyMs", health.latencyMs)
                        .put("detail", health.detail)
                        .put("checkedAt", health.checkedAt)
                )
            }
        prefs.edit().putString(KEY_HEALTH, array.toString()).apply()
    }

    private companion object {
        const val PREFS = "qf_online_cinema_v1"
        const val KEY_HEALTH = "iptv_health"
        const val MAX_HEALTH = 3000
    }
}
