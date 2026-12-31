package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONObject
import java.util.Locale

/**
 * R87 歌词偏移持久化（参考 参考版 music_lyrics_offset_* 文案语义，自有 Kotlin 实现）。
 *
 * 两层偏移：
 * - 全部歌曲偏移 globalMs：对所有歌曲生效；
 * - 单曲偏移 trackOffsets[trackKey]：在全局偏移上叠加，仅对本曲生效。
 *
 * 全部数据只保存在本机 SharedPreferences，不联网、不上传。
 */
object LyricsOffsetText {
    const val TRACK = "调整歌词时间"
    const val EARLIER = "歌词提前"
    const val EARLIER_VALUE = "提前 %1\$s 秒"
    const val LATER = "歌词延后"
    const val LATER_VALUE = "延后 %1\$s 秒"
    const val GLOBAL = "全部歌曲偏移"
    const val TRACKS = "单曲偏移"
    const val TRACKS_COUNT = "已调整 %1\$d 首"
    const val NONE = "未调整"
    const val CLEAR_CONFIRM = "清除全部单曲偏移？"
    const val CLEAR = "清除全部单曲偏移"
    const val CLEAR_ACTION = "清除"
    const val CANCEL = "取消"
    const val DONE = "完成"
    const val SETTINGS = "偏移设置"
    const val RESET = "归零"
    const val STEP_HINT = "正值让歌词延后，负值让歌词提前；单曲偏移会叠加在全部歌曲偏移上。"
    const val CLEAR_HINT = "仅清除全部单曲偏移，全部歌曲偏移会保留。"
}

/** 歌词偏移本地设置。所有毫秒值限制在 ±10 秒内，避免误操作导致歌词完全错位。 */
data class LyricsOffsetSettings(
    val globalMs: Int = 0,
    val trackOffsets: Map<String, Int> = emptyMap(),
) {
    fun trackOffset(key: String): Int = trackOffsets[key] ?: 0

    fun effectiveOffset(key: String): Int =
        (globalMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS) + trackOffset(key).coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS))
            .coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)

    val adjustedTrackCount: Int
        get() = trackOffsets.count { it.value != 0 }

    fun sanitized(): LyricsOffsetSettings {
        val cleanTracks = linkedMapOf<String, Int>()
        for ((rawKey, rawMs) in trackOffsets) {
            val key = rawKey.trim().take(MAX_KEY_LENGTH)
            if (key.isBlank()) continue
            val ms = rawMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)
            if (ms == 0) continue
            cleanTracks[key] = ms
            if (cleanTracks.size >= MAX_TRACKS) break
        }
        return LyricsOffsetSettings(
            globalMs = globalMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS),
            trackOffsets = cleanTracks,
        )
    }

    fun withGlobal(ms: Int): LyricsOffsetSettings =
        copy(globalMs = ms.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)).sanitized()

    fun adjustGlobal(deltaMs: Int): LyricsOffsetSettings =
        withGlobal(globalMs.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS) + deltaMs)

    fun withTrack(key: String, ms: Int): LyricsOffsetSettings {
        val safeKey = key.trim().take(MAX_KEY_LENGTH)
        if (safeKey.isBlank()) return sanitized()
        val next = linkedMapOf<String, Int>()
        next.putAll(trackOffsets)
        val clamped = ms.coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)
        if (clamped == 0) next.remove(safeKey) else next[safeKey] = clamped
        return copy(trackOffsets = next).sanitized()
    }

    fun adjustTrack(key: String, deltaMs: Int): LyricsOffsetSettings {
        val safeKey = key.trim().take(MAX_KEY_LENGTH)
        return withTrack(safeKey, trackOffset(safeKey).coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS) + deltaMs)
    }

    fun clearTrack(key: String): LyricsOffsetSettings =
        withTrack(key, 0)

    fun clearAllTracks(): LyricsOffsetSettings =
        copy(trackOffsets = emptyMap()).sanitized()

    companion object {
        const val MAX_OFFSET_MS = 10_000
        const val STEP_MS = 200
        const val MAX_TRACKS = 500
        const val MAX_KEY_LENGTH = 512
    }
}

/**
 * 单曲定位键：
 * - 本地 content:// 与 file:// 曲目用 URI（文件稳定，且不依赖可能晚到的标题/歌手元数据）；
 * - 在线曲目优选用「歌手 + 歌名」归一化键，同一首歌跨音源也能共享单曲偏移；
 * - 标题为空时回退 URI，再回退 unknown。
 */
fun lyricsTrackKey(uri: String?, title: String, artist: String): String {
    val rawUri = uri?.trim().orEmpty()
    if (rawUri.startsWith("content://") || rawUri.startsWith("file://")) {
        return "uri:$rawUri"
    }
    val normalizedTitle = title.trim().lowercase(Locale.ROOT)
    val normalizedArtist = artist.trim().lowercase(Locale.ROOT)
    if (normalizedTitle.isNotBlank()) return "song:$normalizedTitle|$normalizedArtist"
    if (rawUri.isNotBlank()) return "uri:$rawUri"
    return "unknown"
}

fun formatLyricsOffsetSeconds(ms: Int): String =
    String.format(Locale.US, "%.1f", kotlin.math.abs(ms) / 1000f)

fun formatLyricsOffsetSigned(ms: Int): String {
    val sign = if (ms > 0) "+" else if (ms < 0) "-" else ""
    return "$sign${formatLyricsOffsetSeconds(ms)}s"
}

/** 0 → 未调整；正 → 歌词延后；负 → 歌词提前（与 暖纸 music_lyrics_offset_* 语义一致）。 */
fun formatLyricsOffsetLabel(ms: Int): String = when {
    ms == 0 -> LyricsOffsetText.NONE
    ms > 0 -> String.format(Locale.ROOT, LyricsOffsetText.LATER_VALUE, formatLyricsOffsetSeconds(ms))
    else -> String.format(Locale.ROOT, LyricsOffsetText.EARLIER_VALUE, formatLyricsOffsetSeconds(ms))
}

fun formatLyricsOffsetTracksCount(count: Int): String =
    String.format(Locale.ROOT, LyricsOffsetText.TRACKS_COUNT, count.coerceAtLeast(0))

object LyricsOffsetStore {
    const val PREFS = "qf_lyrics_offset_v1"
    const val KEY = "offsets_json"

    fun load(context: Context): LyricsOffsetSettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null) ?: return LyricsOffsetSettings()
        return runCatching { decode(raw) }.getOrDefault(LyricsOffsetSettings())
    }

    fun save(context: Context, settings: LyricsOffsetSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, encode(settings))
            .apply()
    }

    fun encode(settings: LyricsOffsetSettings): String {
        val safe = settings.sanitized()
        val tracks = JSONObject()
        safe.trackOffsets.forEach { (key, value) -> tracks.put(key, value) }
        return JSONObject()
            .put("globalMs", safe.globalMs)
            .put("trackOffsets", tracks)
            .toString()
    }

    fun decode(raw: String): LyricsOffsetSettings {
        val obj = JSONObject(raw)
        val global = obj.optInt("globalMs", 0)
        val tracksObj = obj.optJSONObject("trackOffsets")
        val tracks = linkedMapOf<String, Int>()
        if (tracksObj != null) {
            val keys = tracksObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = tracksObj.optInt(key, 0)
                if (value != 0) tracks[key] = value
            }
        }
        return LyricsOffsetSettings(globalMs = global, trackOffsets = tracks).sanitized()
    }
}