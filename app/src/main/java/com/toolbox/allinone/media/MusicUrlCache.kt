package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONObject

/** 短 TTL 的播放地址缓存：仅缓存 CDN URL 的短窗口，避免重复取链拖慢连续播放。 */
object MusicUrlCache {
    private const val PREFS = "music_url_cache_v2"
    private const val TTL_MS = 45_000L
    private const val MAX_ENTRIES = 256

    /** 时间回拨/异常未来时间戳不能延长签名播放地址的寿命。 */
    private fun isFresh(savedAt: Long, now: Long): Boolean =
        savedAt > 0L && savedAt <= now && now - savedAt <= TTL_MS
    private val hotCache = java.util.concurrent.ConcurrentHashMap<String, Entry>()
    data class Entry(
        val url: String,
        val source: String,
        val quality: String,
        val savedAt: Long,
    )
    private fun key(songId: Long, br: Int, source: String): String =
        "$songId|$br|${source.trim().ifBlank { MusicPlaybackPreferences.AUTO }}"
    fun get(context: Context, songId: Long, br: Int, source: String): Entry? {
        val cacheKey = key(songId, br, source)
        val now = System.currentTimeMillis()
        hotCache[cacheKey]?.let { hot ->
            if (isFresh(hot.savedAt, now) && hot.url.isNotBlank()) return hot
            hotCache.remove(cacheKey, hot)
        }
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(cacheKey, null) ?: return null
        val parsed = runCatching {
            val obj = JSONObject(raw)
            Entry(
                url = obj.optString("url"),
                source = obj.optString("source"),
                quality = obj.optString("quality"),
                savedAt = obj.optLong("savedAt"),
            )
        }.getOrNull() ?: return null
        if (parsed.url.isBlank() || !isFresh(parsed.savedAt, now)) {
            remove(context, songId, br, source)
            return null
        }
        hotCache[cacheKey] = parsed
        return parsed
    }
    fun put(context: Context, songId: Long, br: Int, source: String, result: MusicPlaybackResolver.Result) {
        // 时间戳只取一次：prefs 层与 hotCache 层必须共用同一 savedAt，否则两层 TTL 判定不一致
        val savedAt = System.currentTimeMillis()
        val obj = JSONObject().apply {
            put("url", result.url)
            put("source", result.source)
            put("quality", result.quality)
            put("savedAt", savedAt)
        }
        val cacheKey = key(songId, br, source)
        val entry = Entry(result.url, result.source, result.quality, savedAt)
        hotCache[cacheKey] = entry
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString(cacheKey, obj.toString()).apply()
        // 容量上限：超过 MAX_ENTRIES 时清扫过期键；仍超则删最旧（按 savedAt 排序）
        if (prefs.all.size > MAX_ENTRIES) sweep(context)
    }
    /** 清扫过期/超量缓存：删除所有 TTL 过期键；仍超上限则按 savedAt 删最旧。 */
    fun sweep(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val all = prefs.all
        val expired = all.filter { (_, v) ->
            val savedAt = runCatching { JSONObject(v.toString()).optLong("savedAt", 0L) }.getOrDefault(0L)
            !isFresh(savedAt, now)
        }.keys
        val editor = prefs.edit()
        expired.forEach { editor.remove(it) }
        // hotCache 与 prefs 必须同步清扫：否则已淘汰/过期条目在内存里残留，长期无界增长
        expired.forEach { hotCache.remove(it) }
        if (all.size - expired.size > MAX_ENTRIES) {
            // 按 savedAt 升序删最旧，直到 ≤ MAX_ENTRIES
            val sorted = all.filterKeys { it !in expired }.entries
                .sortedBy { (_, v) -> runCatching { JSONObject(v.toString()).optLong("savedAt", 0L) }.getOrDefault(0L) }
            val toRemove = sorted.take(sorted.size - MAX_ENTRIES).map { it.key }
            toRemove.forEach { editor.remove(it) }
            toRemove.forEach { hotCache.remove(it) }
        }
        editor.apply()
    }

    /**
     * 按 songId 整曲清缓存（所有 br/音源组合）。
     * 播放失败换源等场景必须用它：调用方算出的 br/音源键与写入时不一定一致，
     * 只删单键会漏掉真正的坏 URL（形成假重试）。
     */
    fun removeForSong(context: Context, songId: Long) {
        val prefix = "$songId|"
        hotCache.keys.filter { it.startsWith(prefix) }.forEach { hotCache.remove(it) }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
    }
    fun remove(context: Context, songId: Long, br: Int, source: String) {
        val cacheKey = key(songId, br, source)
        hotCache.remove(cacheKey)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(cacheKey).apply()
    }
    fun size(context: Context): Int = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.size
    fun clear(context: Context) {
        hotCache.clear()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
