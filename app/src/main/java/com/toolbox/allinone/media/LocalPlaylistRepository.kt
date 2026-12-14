package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 本地歌单数据 */
data class LocalPlaylist(
    val id: String,
    val name: String,
    val songUris: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * 本地歌单持久化（SharedPreferences + JSON 序列化，零依赖）。
 * 歌单按 ID 存储，曲目以 uri 字符串列表保存；提供创建/重命名/增删曲/删除/查询。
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

    fun create(name: String): LocalPlaylist {
        val id = "pl_" + System.currentTimeMillis().toString(16) + "_" + kotlin.math.abs(name.hashCode())
        val playlist = LocalPlaylist(id = id, name = name.ifBlank { "新建歌单" })
        save(playlist)
        return playlist
    }

    fun rename(id: String, newName: String) {
        val p = get(id) ?: return
        save(p.copy(name = newName.ifBlank { p.name }))
    }

    fun delete(id: String) {
        prefs.edit().remove(keyPrefix + id).apply()
    }

    /** 添加歌曲（去重，uri 已在歌单中则忽略） */
    fun addSong(id: String, uri: String): Boolean {
        val p = get(id) ?: return false
        if (uri in p.songUris) return false
        save(p.copy(songUris = p.songUris + uri))
        return true
    }

    /** 从歌单移除歌曲 */
    fun removeSong(id: String, uri: String): Boolean {
        val p = get(id) ?: return false
        if (uri !in p.songUris) return false
        save(p.copy(songUris = p.songUris - uri))
        return true
    }

    private fun save(p: LocalPlaylist) {
        prefs.edit().putString(keyPrefix + p.id, encode(p)).apply()
    }

    private fun encode(p: LocalPlaylist): String = JSONObject().apply {
        put("name", p.name)
        put("createdAt", p.createdAt)
        put("songs", JSONArray(p.songUris))
    }.toString()

    private fun decode(id: String, raw: String): LocalPlaylist? = runCatching {
        val o = JSONObject(raw)
        val songs = o.optJSONArray("songs")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        } ?: emptyList()
        LocalPlaylist(
            id = id,
            name = o.optString("name", "未命名歌单"),
            songUris = songs,
            createdAt = o.optLong("createdAt", 0L),
        )
    }.getOrNull()
}