package com.toolbox.allinone.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** R96：导入歌单本机持久化（qf_music_imports，JSON 数组；最多 30 个歌单，每个最多 500 首）。 */
object MusicImportStore {
    private const val PREFS = "qf_music_imports"
    private const val KEY_LIST = "playlists"
    private const val MAX_PLAYLISTS = 30
    private const val MAX_TRACKS = 500

    fun all(context: Context): List<MusicImportPlaylist> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LIST, null)
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { decode(it) }
            }
        }.getOrDefault(emptyList())
    }

    fun get(context: Context, platformId: String, playlistId: String): MusicImportPlaylist? =
        all(context).firstOrNull { it.platformId == platformId && it.playlistId == playlistId }

    fun save(context: Context, playlist: MusicImportPlaylist): MusicImportPlaylist {
        val now = System.currentTimeMillis()
        val existing = get(context, playlist.platformId, playlist.playlistId)
        val normalized = playlist.copy(
            platformId = playlist.platformId.trim(),
            playlistId = playlist.playlistId.trim(),
            name = playlist.name.trim().ifBlank { "导入歌单" },
            tracks = playlist.tracks
                .map { it.copy(title = it.title.trim(), artist = it.artist.trim()) }
                .filter { it.id.isNotBlank() && it.title.isNotBlank() }
                .distinctBy { "${it.platformId}:${it.id}" }
                .take(MAX_TRACKS),
            importedAt = existing?.importedAt ?: now,
            updatedAt = now,
        )
        val rest = all(context).filterNot { it.key == normalized.key }.toMutableList()
        rest.add(0, normalized)
        persist(context, rest.take(MAX_PLAYLISTS))
        return normalized
    }

    fun remove(context: Context, platformId: String, playlistId: String) {
        persist(context, all(context).filterNot { it.platformId == platformId && it.playlistId == playlistId })
    }

    private fun persist(context: Context, playlists: List<MusicImportPlaylist>) {
        val array = JSONArray()
        playlists.forEach { array.put(encode(it)) }
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, array.toString())
            .apply()
    }

    private fun encode(playlist: MusicImportPlaylist): JSONObject = JSONObject().apply {
        put("platformId", playlist.platformId)
        put("playlistId", playlist.playlistId)
        put("name", playlist.name)
        put("coverUrl", playlist.coverUrl)
        put("description", playlist.description)
        put("importedAt", playlist.importedAt)
        put("updatedAt", playlist.updatedAt)
        val tracks = JSONArray()
        playlist.tracks.forEach { track ->
            tracks.put(JSONObject().apply {
                put("platformId", track.platformId)
                put("id", track.id)
                put("title", track.title)
                put("artist", track.artist)
                put("album", track.album)
                put("durationMs", track.durationMs)
                put("coverUrl", track.coverUrl)
            })
        }
        put("tracks", tracks)
    }

    private fun decode(obj: JSONObject): MusicImportPlaylist? {
        val platformId = obj.optString("platformId").trim()
        val playlistId = obj.optString("playlistId").trim()
        if (platformId.isEmpty() || playlistId.isEmpty()) return null
        val tracksArray = obj.optJSONArray("tracks") ?: JSONArray()
        val tracks = (0 until tracksArray.length()).mapNotNull { index ->
            val item = tracksArray.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id").trim()
            val title = item.optString("title").trim()
            if (id.isEmpty() || title.isEmpty()) return@mapNotNull null
            MusicImportTrack(
                platformId = item.optString("platformId").ifBlank { platformId },
                id = id,
                title = title,
                artist = item.optString("artist"),
                album = item.optString("album"),
                durationMs = item.optLong("durationMs", 0L),
                coverUrl = item.optString("coverUrl"),
            )
        }
        return MusicImportPlaylist(
            platformId = platformId,
            playlistId = playlistId,
            name = obj.optString("name").ifBlank { "导入歌单" },
            coverUrl = obj.optString("coverUrl"),
            description = obj.optString("description"),
            tracks = tracks,
            importedAt = obj.optLong("importedAt", 0L),
            updatedAt = obj.optLong("updatedAt", 0L),
        )
    }
}

data class MusicImportFetchResult(
    val playlist: MusicImportPlaylist? = null,
    val error: String? = null,
)

/** R96：跨平台歌单识别取数；网易云走公开歌单接口，其它平台复用既有账号登录与桥接曲目读取。 */
object MusicImportRepository {
    suspend fun fetch(
        context: Context,
        query: MusicImportQuery,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): MusicImportFetchResult = withContext(Dispatchers.IO) {
        try {
            if (query.platform == MusicImportPlatform.NETEASE) {
                fetchNetease(query, onProgress)
            } else {
                fetchAccount(context, query, onProgress)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            MusicImportFetchResult(error = MusicImportText.ERROR_PLAYLIST)
        }
    }

    private suspend fun fetchNetease(
        query: MusicImportQuery,
        onProgress: (Int, Int) -> Unit,
    ): MusicImportFetchResult {
        val id = query.playlistId.toLongOrNull()
            ?: return MusicImportFetchResult(error = MusicImportText.ERROR_LINK)
        val detail = runCatching { MusicApiClient.playlistDetailPageAny(id, 200) }.getOrNull()
            ?: return MusicImportFetchResult(error = MusicImportText.ERROR_PLAYLIST)
        val songs = detail.songs
        if (songs.isEmpty()) return MusicImportFetchResult(error = MusicImportText.ERROR_PLAYLIST)
        val total = maxOf(detail.playlist.trackCount, songs.size)
        onProgress(songs.size, total)
        val tracks = songs.map { song ->
            MusicImportTrack(
                platformId = MusicImportPlatform.NETEASE.id,
                id = song.id.toString(),
                title = song.title,
                artist = song.artist,
                album = song.album,
                durationMs = song.durationMs,
                coverUrl = song.coverUrl,
            )
        }
        return MusicImportFetchResult(
            playlist = MusicImportPlaylist(
                platformId = MusicImportPlatform.NETEASE.id,
                playlistId = query.playlistId,
                name = detail.playlist.name.trim().ifBlank { "歌单" },
                coverUrl = detail.playlist.coverUrl,
                description = detail.playlist.description,
                tracks = tracks,
            )
        )
    }

    private suspend fun fetchAccount(
        context: Context,
        query: MusicImportQuery,
        onProgress: (Int, Int) -> Unit,
    ): MusicImportFetchResult {
        val accountPlatform = accountPlatformOf(query.platform)
            ?: return MusicImportFetchResult(error = MusicImportText.ERROR_PLAYLIST)
        if (MusicAccountRepository.session(context, accountPlatform) == null) {
            return MusicImportFetchResult(error = MusicImportText.ERROR_PLAYLIST)
        }
        val found = runCatching {
            MusicAccountRepository.playlists(context, accountPlatform)
                .firstOrNull { it.id == query.playlistId }
        }.getOrNull()
        val playlist = MusicAccountPlaylist(
            platformId = accountPlatform.id,
            id = query.playlistId,
            name = found?.name ?: "${query.platform.title}歌单 ${query.playlistId}",
            coverUrl = found?.coverUrl.orEmpty(),
            trackCount = found?.trackCount ?: 0,
            playCount = found?.playCount ?: 0L,
            description = found?.description.orEmpty(),
        )
        val sourceTracks = runCatching { MusicAccountRepository.tracks(context, playlist) }
            .getOrNull()
            .orEmpty()
        if (sourceTracks.isEmpty()) return MusicImportFetchResult(error = MusicImportText.ERROR_PLAYLIST)
        val total = maxOf(found?.trackCount ?: 0, sourceTracks.size)
        onProgress(sourceTracks.size, total)
        val tracks = sourceTracks.map { track ->
            MusicImportTrack(
                platformId = accountPlatform.id,
                id = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                coverUrl = track.coverUrl,
            )
        }
        return MusicImportFetchResult(
            playlist = MusicImportPlaylist(
                platformId = accountPlatform.id,
                playlistId = query.playlistId,
                name = playlist.name.trim().ifBlank { "歌单" },
                coverUrl = playlist.coverUrl,
                description = playlist.description,
                tracks = tracks,
            )
        )
    }

    fun accountPlatformOf(platform: MusicImportPlatform): MusicAccountPlatform? = when (platform) {
        MusicImportPlatform.NETEASE -> MusicAccountPlatform.NETEASE
        MusicImportPlatform.QQ -> MusicAccountPlatform.QQ
        MusicImportPlatform.KUWO -> MusicAccountPlatform.KUWO
        MusicImportPlatform.KUGOU -> MusicAccountPlatform.KUGOU
        MusicImportPlatform.BILIBILI -> MusicAccountPlatform.BILIBILI
        MusicImportPlatform.QISHUI -> MusicAccountPlatform.QISHUI
    }

    /** 将导入曲目解析为可播放的在线歌曲：优先账号原生 ID，其次按歌名+歌手搜索并做归一化标题匹配。 */
    suspend fun resolvePlayable(context: Context, track: MusicImportTrack): OnlineSong? = withContext(Dispatchers.IO) {
        val accountTrack = MusicAccountTrack(
            platformId = track.platformId,
            id = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            coverUrl = track.coverUrl,
        )
        MusicApiClient.rememberAccountTrack(context, accountTrack)?.let { return@withContext it }
        val query = listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" ")
        if (query.isBlank()) return@withContext null
        val candidates = runCatching { MusicApiClient.searchAny(query, 8) }.getOrNull().orEmpty()
        val targetTitle = normalizeTitle(track.title)
        val targetArtist = normalizeTitle(track.artist)
        candidates.firstOrNull { candidate ->
            normalizeTitle(candidate.title) == targetTitle &&
                (targetArtist.isBlank() || artistMatches(targetArtist, normalizeTitle(candidate.artist)))
        } ?: candidates.firstOrNull { normalizeTitle(it.title) == targetTitle }
    }

    private fun normalizeTitle(value: String): String =
        value.lowercase().replace(Regex("[\\s\\p{Punct}（）()《》·【】\\[\\]]"), "")

    private fun artistMatches(target: String, candidate: String): Boolean {
        if (target.isBlank() || candidate.isBlank()) return true
        val targetParts = target.split('/', '、', ',', '&').filter { it.isNotBlank() }
        val candidateParts = candidate.split('/', '、', ',', '&').filter { it.isNotBlank() }
        return targetParts.any { part ->
            candidateParts.any { other -> part == other || part.contains(other) || other.contains(part) }
        }
    }
}