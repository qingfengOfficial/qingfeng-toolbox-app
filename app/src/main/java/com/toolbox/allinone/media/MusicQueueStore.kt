package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * 播放列表（多播放队列）本机持久化：SharedPreferences + JSON，零依赖、不联网。
 * 数据键 qf_music_queues_v1/state_json 保存 activeId 与全部列表（含每首队列歌曲的完整字段）。
 */
object MusicQueueStore {
    private const val PREFS = "qf_music_queues_v1"
    private const val KEY_STATE = "state_json"

    fun newId(): String = "q_" + UUID.randomUUID().toString().take(12)

    fun load(
        context: Context,
        fallbackSongs: List<QueueSong> = emptyList(),
        fallbackIndex: Int = 0,
        now: Long = System.currentTimeMillis(),
    ): MusicQueuesState {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_STATE, null)
        val decoded = if (raw != null) decode(raw) else null
        return if (decoded != null) {
            MusicQueues.sanitize(decoded)
        } else {
            MusicQueues.defaultState(fallbackSongs, fallbackIndex, now)
        }
    }

    fun save(context: Context, state: MusicQueuesState) {
        val safe = MusicQueues.sanitize(state)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STATE, encode(safe))
            .apply()
    }

    fun encode(state: MusicQueuesState): String = JSONObject().apply {
        put("version", 1)
        put("activeId", state.activeId)
        put("queues", JSONArray().apply {
            state.queues.forEach { queue -> put(queueJson(queue)) }
        })
    }.toString()

    private fun queueJson(queue: MusicQueueProfile): JSONObject = JSONObject().apply {
        put("id", queue.id)
        put("name", queue.name)
        put("currentIndex", queue.currentIndex)
        put("updatedAt", queue.updatedAt)
        put("songs", JSONArray().apply {
            queue.songs.forEach { song ->
                put(JSONObject().apply {
                    put("uri", song.uri)
                    put("title", song.title)
                    put("artist", song.artist)
                    put("album", song.album)
                    put("durationMs", song.durationMs)
                    put("coverUrl", song.coverUrl)
                    put("playbackSource", song.playbackSource)
                    put("playbackQuality", song.playbackQuality)
                    if (song.onlineSongId > 0L) put("onlineSongId", song.onlineSongId)
                })
            }
        })
    }

    fun decode(raw: String): MusicQueuesState? = runCatching {
        val root = JSONObject(raw)
        val activeId = root.optString("activeId", MusicQueues.DEFAULT_ID)
        val array = root.optJSONArray("queues") ?: JSONArray()
        val queues = (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val id = obj.optString("id", "").trim()
            if (id.isEmpty()) return@mapNotNull null
            val songsArray = obj.optJSONArray("songs") ?: JSONArray()
            val songs = (0 until songsArray.length()).mapNotNull { j ->
                val song = songsArray.optJSONObject(j) ?: return@mapNotNull null
                val uri = song.optString("uri", "")
                if (uri.isBlank()) return@mapNotNull null
                QueueSong(
                    uri = uri,
                    title = song.optString("title", "未命名"),
                    artist = song.optString("artist", ""),
                    durationMs = song.optLong("durationMs", 0L),
                    coverUrl = song.optString("coverUrl", ""),
                    album = song.optString("album", ""),
                    playbackSource = song.optString("playbackSource", ""),
                    playbackQuality = song.optString("playbackQuality", ""),
                    onlineSongId = song.optLong("onlineSongId", 0L),
                )
            }
            MusicQueueProfile(
                id = id,
                name = obj.optString("name", "").trim(),
                songs = songs,
                currentIndex = obj.optInt("currentIndex", 0),
                updatedAt = obj.optLong("updatedAt", 0L),
            )
        }
        MusicQueuesState(activeId = activeId, queues = queues)
    }.getOrNull()
}