package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONObject

/**
 * 记住“这首歌上次由哪个备用平台取链成功”，下次取链时优先探测它。
 *
 * 行为对照 LX Music Mobile：播放器把切源成功的歌曲信息存为 meta.toggleMusicInfo，下次取链先用它
 * （core/player/player.ts getMusicPlayUrl），原平台失效的歌曲就不必每次都把整条回退链从头跑一遍。
 * 这里只实现该行为，不含 LX 源码；只存平台标签（如“酷我”），不存播放地址。
 */
object MusicToggleSourceMemory {
    private const val PREFS = "music_toggle_source_memory"
    private const val KEY = "entries"
    private const val MAX_ENTRIES = 200

    // songId -> 平台标签；LinkedHashMap 按写入顺序淘汰最旧项。
    private val entries = LinkedHashMap<Long, String>()
    private var loaded = false

    @Synchronized
    fun get(context: Context, songId: Long): String? {
        ensureLoaded(context)
        return entries[songId]
    }

    @Synchronized
    fun remember(context: Context, songId: Long, label: String) {
        ensureLoaded(context)
        if (label.isBlank() || entries[songId] == label) return
        entries.remove(songId)
        entries[songId] = label
        while (entries.size > MAX_ENTRIES) entries.remove(entries.keys.first())
        persist(context)
    }

    /** 原平台重新可用（或备用平台不再可用）时清除，避免旧记忆长期偏置排序。 */
    @Synchronized
    fun forget(context: Context, songId: Long) {
        ensureLoaded(context)
        if (entries.remove(songId) != null) persist(context)
    }

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        runCatching {
            val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY, null) ?: return@runCatching
            val json = JSONObject(raw)
            json.keys().forEach { key ->
                val id = key.toLongOrNull() ?: return@forEach
                val label = json.optString(key)
                if (label.isNotBlank()) entries[id] = label
            }
        }
    }

    private fun persist(context: Context) {
        val json = JSONObject()
        entries.forEach { (id, label) -> json.put(id.toString(), label) }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, json.toString()).apply()
    }
}
