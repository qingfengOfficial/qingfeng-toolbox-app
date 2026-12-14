package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import org.json.JSONObject

/**
 * 本地音乐展示信息的手动覆盖层。
 *
 * 不写入音频文件本身，避免破坏原文件、绕过 MediaStore 或引入私有标签格式；
 * 只把用户编辑的标题/歌手/专辑/标签/封面按稳定 content:// 或 file:// URI 持久化。
 * 在线流 URL 会过期，不参与覆盖，避免下次取链后错配。
 */
object MusicMetadataOverrides {
    private const val PREFS = "music_metadata_overrides_v1"
    private const val KEY = "items"
    private const val MAX_ENTRIES = 200
    private const val MAX_TEXT = 160

    private var cachedRaw: String? = null
    private var cached: Map<String, Edit> = emptyMap()

    data class Edit(
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val coverUri: String = "",
        val albumArtist: String = "",
        val year: String = "",
        val genre: String = "",
        val trackNumber: String = "",
        val composer: String = "",
        val updatedAt: Long = 0L,
    ) {
        val isEmpty: Boolean
            get() = listOf(title, artist, album, coverUri, albumArtist, year, genre, trackNumber, composer)
                .all { it.isBlank() }
    }

    data class Applied(
        val title: String,
        val artist: String,
        val album: String,
        val coverUrl: String,
        val tagInfo: MusicTagInfo,
    )

    fun supports(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return when (Uri.parse(uriString).scheme?.lowercase()) {
            "content", "file", null -> true
            else -> false
        }
    }

    @Synchronized
    fun loadAll(context: Context): Map<String, Edit> {
        val raw = runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY, "{}")
        }.getOrNull().orEmpty()
        if (raw == cachedRaw) return cached
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        val out = linkedMapOf<String, Edit>()
        root.keys().forEach { key ->
            val obj = root.optJSONObject(key) ?: return@forEach
            val edit = Edit(
                title = obj.optString("title", ""),
                artist = obj.optString("artist", ""),
                album = obj.optString("album", ""),
                coverUri = obj.optString("coverUri", ""),
                albumArtist = obj.optString("albumArtist", ""),
                year = obj.optString("year", ""),
                genre = obj.optString("genre", ""),
                trackNumber = obj.optString("trackNumber", ""),
                composer = obj.optString("composer", ""),
                updatedAt = obj.optLong("updatedAt", 0L),
            )
            if (!edit.isEmpty) out[key] = edit
        }
        cachedRaw = raw
        cached = out
        return out
    }

    fun load(context: Context, uri: Uri): Edit? = load(context, uri.toString())

    fun load(context: Context, uriString: String?): Edit? {
        if (!supports(uriString)) return null
        return loadAll(context)[uriString!!]
    }

    fun save(context: Context, uri: Uri, edit: Edit) = save(context, uri.toString(), edit)

    @Synchronized
    fun save(context: Context, uriString: String?, edit: Edit) {
        if (!supports(uriString)) return
        val key = uriString!!
        val map = loadAll(context).toMutableMap()
        val normalized = edit.copy(
            title = edit.title.trim().take(MAX_TEXT),
            artist = edit.artist.trim().take(MAX_TEXT),
            album = edit.album.trim().take(MAX_TEXT),
            coverUri = edit.coverUri.trim(),
            albumArtist = edit.albumArtist.trim().take(MAX_TEXT),
            year = edit.year.trim().take(16),
            genre = edit.genre.trim().take(MAX_TEXT),
            trackNumber = edit.trackNumber.trim().take(32),
            composer = edit.composer.trim().take(MAX_TEXT),
            updatedAt = System.currentTimeMillis(),
        )
        if (normalized.isEmpty) map.remove(key) else map[key] = normalized
        val limited = map.entries
            .sortedByDescending { it.value.updatedAt }
            .take(MAX_ENTRIES)
            .associate { it.key to it.value }
        val root = JSONObject()
        limited.forEach { (uriKey, item) ->
            root.put(uriKey, JSONObject().apply {
                put("title", item.title)
                put("artist", item.artist)
                put("album", item.album)
                put("coverUri", item.coverUri)
                put("albumArtist", item.albumArtist)
                put("year", item.year)
                put("genre", item.genre)
                put("trackNumber", item.trackNumber)
                put("composer", item.composer)
                put("updatedAt", item.updatedAt)
            })
        }
        val encoded = root.toString()
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, encoded).apply()
        }
        cachedRaw = encoded
        cached = limited
    }

    fun mergeTagInfo(context: Context, uriString: String?, base: MusicTagInfo): MusicTagInfo {
        val edit = load(context, uriString) ?: return base
        return base.copy(
            albumArtist = edit.albumArtist.ifBlank { base.albumArtist },
            year = edit.year.ifBlank { base.year },
            genre = edit.genre.ifBlank { base.genre },
            trackNumber = edit.trackNumber.ifBlank { base.trackNumber },
            composer = edit.composer.ifBlank { base.composer },
        )
    }

    fun applyTo(
        context: Context,
        uriString: String,
        title: String,
        artist: String,
        album: String,
        coverUrl: String,
        tagInfo: MusicTagInfo,
    ): Applied {
        val edit = load(context, uriString)
        return Applied(
            title = edit?.title?.takeIf { it.isNotBlank() } ?: title,
            artist = edit?.artist?.takeIf { it.isNotBlank() } ?: artist,
            album = edit?.album?.takeIf { it.isNotBlank() } ?: album,
            coverUrl = edit?.coverUri?.takeIf { it.isNotBlank() } ?: coverUrl,
            tagInfo = mergeTagInfo(context, uriString, tagInfo),
        )
    }

    fun applyTo(context: Context, song: QueueSong): QueueSong {
        val applied = applyTo(
            context = context,
            uriString = song.uri,
            title = song.title,
            artist = song.artist,
            album = song.album,
            coverUrl = song.coverUrl,
            tagInfo = MusicTagInfo(),
        )
        return song.copy(
            title = applied.title,
            artist = applied.artist,
            album = applied.album,
            coverUrl = applied.coverUrl,
        )
    }
}
