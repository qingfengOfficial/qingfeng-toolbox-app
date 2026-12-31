package com.toolbox.allinone.media

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/**
 * 播放历史：记录最近播放的歌曲（本地/在线通用，持久化到 SharedPreferences）。
 * 播放器每次切歌时调用 [record] 记录，历史按时间倒序，最多保留 100 条。
 */
object PlayHistory {
    private const val PREFS = "music_play_history"
    private const val KEY = "history_json"

    /** 一条播放历史。 */
    data class HistoryItem(
        val uri: String,
        val title: String,
        val artist: String = "",
        val album: String = "",
        val durationMs: Long = 0L,
        val playedAt: Long = System.currentTimeMillis(),
        /** R65：同 uri 的累计播放次数（旧记录缺省按 1 次处理）。 */
        val playCount: Int = 1,
    )

    /** 记录一条（去重：同 uri 移到最前并累加播放次数；最多 100 条）。 */
    @Synchronized
    fun record(context: Context, item: HistoryItem) {
        val list = load(context).toMutableList()
        val previousCount = list.firstOrNull { it.uri == item.uri }?.playCount ?: 0
        list.removeAll { it.uri == item.uri }
        list.add(0, item.copy(playCount = previousCount + 1))
        save(context, list.take(100))
    }

    /** 记录一条（便捷重载）。 */
    fun record(context: Context, uri: Uri, title: String, artist: String = "", album: String = "", durationMs: Long = 0L) =
        record(context, HistoryItem(uri.toString(), title, artist, album, durationMs))

    fun load(context: Context): List<HistoryItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                HistoryItem(
                    uri = o.optString("uri"),
                    title = o.optString("title"),
                    artist = o.optString("artist"),
                    album = o.optString("album"),
                    durationMs = o.optLong("durationMs"),
                    playedAt = o.optLong("playedAt"),
                    playCount = o.optInt("playCount", 1).coerceAtLeast(1),
                )
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }

    private fun save(context: Context, list: List<HistoryItem>) {
        val arr = JSONArray()
        list.forEach { h ->
            arr.put(
                JSONObject().apply {
                    put("uri", h.uri)
                    put("title", h.title)
                    put("artist", h.artist)
                    put("album", h.album)
                    put("durationMs", h.durationMs)
                    put("playedAt", h.playedAt)
                    put("playCount", h.playCount.coerceAtLeast(1))
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }
}