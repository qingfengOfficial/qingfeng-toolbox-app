package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** R99：本机音乐设置持久化（qf_music_local），只保存本机偏好与扫描/补全统计，不上传。 */
object MusicLocalStore {
    private const val PREFS = "qf_music_local"
    private const val KEY_JSON = "settings"

    fun load(context: Context): MusicLocalSettings {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null)
        if (raw.isNullOrBlank()) return MusicLocalSettings()
        return runCatching {
            val obj = JSONObject(raw)
            val hidden = obj.optJSONArray("hiddenFolders")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
            }.orEmpty()
            MusicLocalSettings(
                autoScan = obj.optBoolean("autoScan", true),
                scanMediaStore = obj.optBoolean("scanMediaStore", true),
                minDurationSec = obj.optInt("minDurationSec", 30).let { sec ->
                    if (MusicLocalRules.minDurationOptions().contains(sec)) sec else 30
                },
                hiddenFolders = hidden.distinct(),
                lastScanAt = obj.optLong("lastScanAt", 0L),
                lastScanCount = obj.optInt("lastScanCount", 0),
                enrichMatched = obj.optInt("enrichMatched", 0),
                enrichMissing = obj.optInt("enrichMissing", 0),
                overwriteExisting = obj.optBoolean("overwriteExisting", false),
                writeTagsAfter = obj.optBoolean("writeTagsAfter", false),
            )
        }.getOrDefault(MusicLocalSettings())
    }

    fun save(context: Context, settings: MusicLocalSettings): MusicLocalSettings {
        val options = MusicLocalRules.minDurationOptions()
        val safe = settings.copy(
            minDurationSec = settings.minDurationSec.takeIf { options.contains(it) } ?: 30,
            hiddenFolders = settings.hiddenFolders
                .map { it.trim().replace('\\', '/').trim('/') }
                .filter { it.isNotBlank() }
                .distinct()
                .take(64),
            lastScanCount = settings.lastScanCount.coerceAtLeast(0),
            enrichMatched = settings.enrichMatched.coerceAtLeast(0),
            enrichMissing = settings.enrichMissing.coerceAtLeast(0),
        )
        val arr = JSONArray().apply { safe.hiddenFolders.forEach { put(it) } }
        val json = JSONObject().apply {
            put("autoScan", safe.autoScan)
            put("scanMediaStore", safe.scanMediaStore)
            put("minDurationSec", safe.minDurationSec)
            put("hiddenFolders", arr)
            put("lastScanAt", safe.lastScanAt)
            put("lastScanCount", safe.lastScanCount)
            put("enrichMatched", safe.enrichMatched)
            put("enrichMissing", safe.enrichMissing)
            put("overwriteExisting", safe.overwriteExisting)
            put("writeTagsAfter", safe.writeTagsAfter)
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_JSON, json.toString()).apply()
        return safe
    }

    fun recordScan(context: Context, count: Int, at: Long = System.currentTimeMillis()): MusicLocalSettings =
        save(context, load(context).copy(lastScanAt = at, lastScanCount = count.coerceAtLeast(0)))

    fun hideFolder(context: Context, folder: String): MusicLocalSettings {
        val path = MusicLocalRules.normalizeFolder(folder)
        if (path.isBlank()) return load(context)
        val current = load(context)
        if (current.hiddenFolders.any { MusicLocalRules.normalizeFolder(it) == path }) return current
        return save(context, current.copy(hiddenFolders = current.hiddenFolders + path))
    }

    fun unhideFolder(context: Context, folder: String): MusicLocalSettings {
        val path = MusicLocalRules.normalizeFolder(folder)
        val current = load(context)
        return save(context, current.copy(hiddenFolders = current.hiddenFolders.filterNot { MusicLocalRules.normalizeFolder(it) == path }))
    }

    fun recordEnrich(context: Context, matched: Int, missing: Int): MusicLocalSettings =
        save(context, load(context).copy(enrichMatched = matched.coerceAtLeast(0), enrichMissing = missing.coerceAtLeast(0)))
}
