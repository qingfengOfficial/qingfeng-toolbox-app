package com.toolbox.allinone.media

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Online lyrics cache: bounded in-memory hot cache + persistent SharedPreferences cache.
 *
 * Disk JSON parsing and writes are always dispatched to IO. The legacy synchronous [get]
 * intentionally only checks memory; callers that need a persisted hit after process restart
 * must use [getAsync]. Writes are serialized so two concurrent lyric requests cannot overwrite
 * each other's entries. A generation counter also prevents a queued write from resurrecting
 * data after [clear] was requested.
 */
object MusicLyricsCache {
    private const val PREFS = "music_lyrics_cache"
    private const val KEY = "lyrics_json"
    private const val TTL_MS = 24 * 60 * 60_000L
    private const val MAX_DISK = 200
    private const val MAX_MEMORY = 64

    private data class Entry(val payload: MusicLyricPayload, val savedAt: Long, val generation: Long)

    @Volatile private var appContext: Context? = null
    @Volatile private var diskCount = 0
    private val entries = ConcurrentHashMap<Long, Entry>()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val diskMutex = Mutex()
    private val generation = AtomicLong(0L)
    @Volatile private var persistedGeneration = 0L

    /** Must be called once from Application.onCreate. */
    fun init(context: Context) {
        appContext = context.applicationContext
        val expectedGeneration = generation.get()
        ioScope.launch {
            diskMutex.withLock {
                if (expectedGeneration != generation.get()) return@withLock
                val contextNow = appContext ?: return@withLock
                prepareDiskGeneration(contextNow)
                val loaded = loadDisk(contextNow, expectedGeneration)
                if (expectedGeneration != generation.get()) {
                    prepareDiskGeneration(contextNow)
                    return@withLock
                }
                persistedGeneration = expectedGeneration
                loaded.forEach { (id, entry) -> entries.putIfAbsent(id, entry) }
                trimMemory()
                diskCount = loaded.size
            }
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun loadDisk(context: Context, entryGeneration: Long): Map<Long, Entry> {
        val raw = prefs(context).getString(KEY, null) ?: return emptyMap()
        val now = System.currentTimeMillis()
        return runCatching {
            val arr = JSONArray(raw)
            val map = LinkedHashMap<Long, Entry>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optLong("id")
                val savedAt = item.optLong("savedAt")
                if (id == 0L || savedAt <= 0L || now - savedAt > TTL_MS || savedAt > now + 60_000L) continue
                val payload = MusicLyricPayload(
                    lrc = item.optString("lrc"),
                    translation = item.optString("translation"),
                    yrc = item.optString("yrc"),
                    roman = item.optString("roman"),
                )
                if (payload.lrc.isBlank() && payload.yrc.isBlank() && payload.translation.isBlank() && payload.roman.isBlank()) continue
                map[id] = Entry(payload, savedAt, entryGeneration)
            }
            map
        }.getOrDefault(emptyMap())
    }

    /** Ensures a requested clear is applied before reading or merging the old disk snapshot. */
    private fun prepareDiskGeneration(context: Context) {
        val latestGeneration = generation.get()
        if (persistedGeneration < latestGeneration) {
            prefs(context).edit().remove(KEY).commit()
            persistedGeneration = latestGeneration
            diskCount = 0
        }
    }

    private fun saveDisk(context: Context, disk: Map<Long, Entry>) {
        val arr = JSONArray()
        disk.entries.sortedBy { it.value.savedAt }.takeLast(MAX_DISK).forEach { (id, entry) ->
            arr.put(JSONObject().apply {
                put("id", id)
                put("savedAt", entry.savedAt)
                put("lrc", entry.payload.lrc)
                put("translation", entry.payload.translation)
                put("yrc", entry.payload.yrc)
                put("roman", entry.payload.roman)
            })
        }
        prefs(context).edit().putString(KEY, arr.toString()).apply()
    }

    private fun trimMemory() {
        while (entries.size > MAX_MEMORY) {
            val oldest = entries.minByOrNull { it.value.savedAt }?.key ?: return
            entries.remove(oldest)
        }
    }

    private fun cachedEntry(songId: Long): Entry? {
        val entry = entries[songId] ?: return null
        if (entry.generation != generation.get()) {
            entries.remove(songId, entry)
            return null
        }
        val now = System.currentTimeMillis()
        if (now - entry.savedAt in 0..TTL_MS) return entry
        entries.remove(songId, entry)
        return null
    }

    /** Fast, non-blocking memory-only lookup. */
    fun get(songId: Long): MusicLyricPayload? = cachedEntry(songId)?.payload

    /** Reads the persisted cache on IO if the in-memory cache misses. */
    suspend fun getAsync(songId: Long): MusicLyricPayload? {
        cachedEntry(songId)?.let { return it.payload }
        val context = appContext ?: return null
        return withContext(Dispatchers.IO) {
            diskMutex.withLock {
                prepareDiskGeneration(context)
                // Another coroutine may have populated the in-memory layer while this one waited.
                cachedEntry(songId)?.let { return@withLock it.payload }
                val readGeneration = generation.get()
                val disk = loadDisk(context, readGeneration)
                if (readGeneration != generation.get()) {
                    prepareDiskGeneration(context)
                    return@withLock cachedEntry(songId)?.payload
                }
                diskCount = disk.size
                disk.forEach { (id, entry) -> entries.putIfAbsent(id, entry) }
                trimMemory()
                cachedEntry(songId)?.payload ?: disk[songId]?.payload
            }
        }
    }

    /** Updates memory immediately; serializes persistent merge/write on IO. */
    fun put(songId: Long, payload: MusicLyricPayload) {
        if (songId == 0L || (payload.lrc.isBlank() && payload.yrc.isBlank() && payload.translation.isBlank() && payload.roman.isBlank())) return
        val operationGeneration = generation.get()
        val entry = Entry(payload, System.currentTimeMillis(), operationGeneration)
        entries[songId] = entry
        trimMemory()
        val context = appContext ?: return
        ioScope.launch {
            diskMutex.withLock {
                if (operationGeneration != generation.get()) return@withLock
                prepareDiskGeneration(context)
                val merged = loadDisk(context, operationGeneration).toMutableMap()
                if (operationGeneration != generation.get()) return@withLock
                // Keep only current-generation in-memory values that have not yet been persisted.
                entries.forEach { (id, current) ->
                    if (current.generation != operationGeneration) return@forEach
                    val old = merged[id]
                    if (old == null || current.savedAt >= old.savedAt) merged[id] = current
                }
                merged[songId] = entry
                if (operationGeneration != generation.get()) return@withLock
                saveDisk(context, merged)
                // Do not mark a newer generation as persisted merely because clear() raced
                // with this write. The write belongs to operationGeneration only.
                persistedGeneration = operationGeneration
                if (operationGeneration != generation.get()) {
                    // clear() may have advanced the generation after the pre-write check.
                    // We still own diskMutex, so remove the just-written stale snapshot now.
                    prepareDiskGeneration(context)
                } else {
                    diskCount = merged.size.coerceAtMost(MAX_DISK)
                }
            }
        }
    }

    /** Returns an inexpensive count; disk count is refreshed during initialization/read/write. */
    fun size(): Int {
        val currentGeneration = generation.get()
        val memorySize = entries.values.count { it.generation == currentGeneration }
        val persistentSize = if (persistedGeneration == currentGeneration) diskCount else 0
        return maxOf(memorySize, persistentSize)
    }

    /** Clears both cache layers without blocking the caller. */
    fun clear() {
        generation.incrementAndGet()
        entries.clear()
        diskCount = 0
        val context = appContext ?: return
        ioScope.launch {
            diskMutex.withLock {
                // Clear may run before a newer put job. The next read/write also calls
                // prepareDiskGeneration(), so a stale disk snapshot cannot repopulate memory.
                prepareDiskGeneration(context)
            }
        }
    }
}
