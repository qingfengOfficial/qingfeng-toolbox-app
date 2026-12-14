package com.toolbox.allinone.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject

/**
 * 本地歌曲封面补全：无内嵌封面时按「歌手|标题」走 QQ 音乐搜索拿封面（album.mid → y.gtimg.cn 拼图）。
 * 双层缓存：进程内存 + SharedPreferences 持久化，避免列表滚动反复网络搜索。
 */
object LocalCoverResolver {
    private const val PREFS = "local_cover_cache"
    private const val KEY = "covers_json"
    private val memCache = ConcurrentHashMap<String, String>()

    /** 按歌曲信息查封面 URL（无则 null）。空结果也会缓存（存 ""），避免重复搜索。 */
    suspend fun coverFor(context: Context, title: String, artist: String): String? = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext null
        val key = "$artist|$title"
        memCache[key]?.let { return@withContext it.ifBlank { null } }
        loadPrefs(context)[key]?.let {
            memCache[key] = it
            return@withContext it.ifBlank { null }
        }
        val cover = runCatching { searchQqCover(title, artist) }.getOrNull()
        memCache[key] = cover ?: ""
        savePrefs(context, key, cover ?: "")
        cover
    }

    /** QQ musicu.fcg 搜索第一首，取 album.mid 拼封面。 */
    private fun searchQqCover(title: String, artist: String): String? {
        val data = JSONObject().put("req", JSONObject()
            .put("module", "music.search.SearchCgiService")
            .put("method", "DoSearchForQQMusicDesktop")
            .put("param", JSONObject()
                .put("query", if (artist.isNotBlank()) "$artist $title" else title)
                .put("num_per_page", 1)
                .put("page_num", 1)))
        val url = "https://u.y.qq.com/cgi-bin/musicu.fcg?format=json&data=" +
            java.net.URLEncoder.encode(data.toString(), "UTF-8")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            setRequestProperty("Referer", "https://y.qq.com/")
        }
        return runCatching {
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val body = JSONObject(text)
                .optJSONObject("req")?.optJSONObject("data")?.optJSONObject("body")
            val song = body?.optJSONObject("song")?.optJSONArray("list")?.optJSONObject(0) ?: return@runCatching null
            val albumMid = song.optJSONObject("album")?.optString("mid").orEmpty()
            if (albumMid.isBlank()) null else "https://y.gtimg.cn/music/photo_new/T002R300x300M000$albumMid.jpg"
        }.getOrNull().also { conn.disconnect() }
    }

    private fun loadPrefs(context: Context): Map<String, String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyMap()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                o.optString("k") to o.optString("v")
            }.toMap()
        }.getOrDefault(emptyMap())
    }

    /** 保存封面缓存（read-modify-write 加锁串行化，防并发丢更新——审查 P2 项） */
    @Synchronized
    private fun savePrefs(context: Context, key: String, value: String) {
        val arr = org.json.JSONArray()
        loadPrefs(context).toMutableMap().apply {
            put(key, value)
            // 最多保留 200 条
            if (size > 200) {
                keys.toList().dropLast(size - 200).forEach { remove(it) }
            }
        }.forEach { (k, v) ->
            arr.put(JSONObject().apply { put("k", k); put("v", v) })
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }
}