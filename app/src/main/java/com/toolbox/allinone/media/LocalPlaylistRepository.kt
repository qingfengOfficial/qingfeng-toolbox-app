package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 本地歌单数据（R91 起支持简介、封面与更新时间，旧数据字段自动回落默认值） */
data class LocalPlaylist(
    val id: String,
    val name: String,
    val songUris: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val description: String = "",
    val coverUri: String = "",
    val updatedAt: Long = createdAt,
)

/**
 * 本地歌单持久化（SharedPreferences + JSON 序列化，零依赖，不联网）。
 * 歌单按 ID 存储，曲目以 uri 字符串列表保存；提供创建/编辑/重命名/批量增删曲/排序/复制/删除/查询。
 * 旧版只含 name / createdAt / songs 的记录可无损读取。
 */
class LocalPlaylistRepository(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("local_playlists", Context.MODE_PRIVATE)
    private val keyPrefix = "playlist_"

    /** 全部歌单（按创建时间正序） */
    fun all(): List<LocalPlaylist> {
        val result = prefs.all.entries
            .filter { it.key.startsWith(keyPrefix) }
            .mapNotNull { (key, value) ->
                (value as? String)?.let { decode(key.removePrefix(keyPrefix), it) }
            }
            .sortedBy { it.createdAt }
        return result
    }

    fun get(id: String): LocalPlaylist? {
        val raw = prefs.getString(keyPrefix + id, null) ?: return null
        return decode(id, raw)
    }

    fun create(
        name: String,
        description: String = "",
        coverUri: String = "",
        songs: List<String> = emptyList(),
    ): LocalPlaylist {
        val id = "pl_" + System.currentTimeMillis().toString(16) + "_" + kotlin.math.abs(name.hashCode())
        val now = System.currentTimeMillis()
        val playlist = LocalPlaylist(
            id = id,
            name = name.trim().ifBlank { MusicPlaylistText.CREATE },
            songUris = songs.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            createdAt = now,
            description = description.trim(),
            coverUri = coverUri.trim(),
            updatedAt = now,
        )
        save(playlist)
        return playlist
    }

    fun rename(id: String, newName: String) {
        val p = get(id) ?: return
        save(p.copy(name = newName.trim().ifBlank { p.name }, updatedAt = System.currentTimeMillis()))
    }

    /** 保存歌单名称、简介与封面；名称为空时保留原名，歌单不存在返回 false。 */
    fun update(id: String, name: String, description: String, coverUri: String): Boolean {
        val p = get(id) ?: return false
        val next = p.copy(
            name = name.trim().ifBlank { p.name },
            description = description.trim(),
            coverUri = coverUri.trim(),
            updatedAt = System.currentTimeMillis(),
        )
        save(next)
        return true
    }

    fun delete(id: String) {
        prefs.edit().remove(keyPrefix + id).apply()
    }

    /** 添加歌曲（去重，uri 已在歌单中则忽略） */
    fun addSong(id: String, uri: String): Boolean {
        val p = get(id) ?: return false
        val cleaned = uri.trim()
        if (cleaned.isEmpty() || cleaned in p.songUris) return false
        save(p.copy(songUris = p.songUris + cleaned, updatedAt = System.currentTimeMillis()))
        return true
    }

    /** 批量添加有效且未重复的歌曲；歌单不存在返回 null，否则返回实际新增数量。 */
    fun addSongs(id: String, uris: List<String>): Int? {
        val p = get(id) ?: return null
        val (merged, added) = MusicPlaylistRules.addSongs(p.songUris, uris)
        if (added > 0) {
            save(p.copy(songUris = merged, updatedAt = System.currentTimeMillis()))
        }
        return added
    }

    /** 从歌单移除歌曲 */
    fun removeSong(id: String, uri: String): Boolean {
        val p = get(id) ?: return false
        if (uri !in p.songUris) return false
        save(p.copy(songUris = p.songUris - uri, updatedAt = System.currentTimeMillis()))
        return true
    }

    /** 批量移除歌曲；歌单不存在返回 null，否则返回实际移除数量。 */
    fun removeSongs(id: String, uris: Collection<String>): Int? {
        val p = get(id) ?: return null
        val (kept, removed) = MusicPlaylistRules.removeSongs(p.songUris, uris)
        if (removed > 0) {
            save(p.copy(songUris = kept, updatedAt = System.currentTimeMillis()))
        }
        return removed
    }

    /** 整体替换歌曲顺序（整理歌曲：上下移动/倒序）；歌单不存在返回 false。 */
    fun replaceSongs(id: String, songs: List<String>): Boolean {
        val p = get(id) ?: return false
        val cleaned = songs.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        save(p.copy(songUris = cleaned, updatedAt = System.currentTimeMillis()))
        return true
    }

    fun moveSong(id: String, from: Int, to: Int): Boolean {
        val p = get(id) ?: return false
        val moved = MusicPlaylistRules.reorder(p.songUris, from, to)
        if (moved == p.songUris) return false
        save(p.copy(songUris = moved, updatedAt = System.currentTimeMillis()))
        return true
    }

    fun reverseSongs(id: String): Boolean {
        val p = get(id) ?: return false
        val reversed = MusicPlaylistRules.reverse(p.songUris)
        if (reversed == p.songUris) return false
        save(p.copy(songUris = reversed, updatedAt = System.currentTimeMillis()))
        return true
    }

    /** 另存为新的自建歌单；名称留空时自动选择「歌单 N」。 */
    fun copy(id: String, newName: String = ""): LocalPlaylist? {
        val source = get(id) ?: return null
        val name = newName.trim().ifBlank { MusicPlaylistRules.defaultName(all().map { it.name }) }
        return create(
            name = name,
            description = source.description,
            coverUri = source.coverUri,
            songs = source.songUris,
        )
    }

    private fun save(p: LocalPlaylist) {
        prefs.edit().putString(keyPrefix + p.id, encode(p)).apply()
    }

    private fun encode(p: LocalPlaylist): String = JSONObject().apply {
        put("name", p.name)
        put("createdAt", p.createdAt)
        put("songs", JSONArray(p.songUris))
        put("description", p.description)
        put("coverUri", p.coverUri)
        put("updatedAt", p.updatedAt)
    }.toString()

    private fun decode(id: String, raw: String): LocalPlaylist? = runCatching {
        val o = JSONObject(raw)
        val songs = o.optJSONArray("songs")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        } ?: emptyList()
        val created = o.optLong("createdAt", 0L)
        LocalPlaylist(
            id = id,
            name = o.optString("name", "未命名歌单"),
            songUris = songs,
            createdAt = created,
            description = o.optString("description", ""),
            coverUri = o.optString("coverUri", ""),
            updatedAt = o.optLong("updatedAt", created),
        )
    }.getOrNull()
}