package com.toolbox.allinone.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject

/**
 * 歌曲封面补全：无封面或封面地址缺失时按「歌手|标题」依次查询 QQ 音乐、网易云音乐、iTunes Search。
 * 酷狗/汽水等平台接口没有返回封面时，也能通过其它平台补到封面。
 * 双层缓存：进程内存 + SharedPreferences 持久化，避免列表滚动反复网络搜索。
 */
object LocalCoverResolver {
    private const val PREFS = "local_cover_cache"
    private const val KEY = "covers_json"
    private val memCache = ConcurrentHashMap<String, String>()

    /** 按歌曲信息查封面 URL（无则 null）。仅缓存成功结果，失败不持久化，便于下次自动重试。 */
    suspend fun coverFor(context: Context, title: String, artist: String): String? = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext null
        val key = "$artist|$title"
        memCache[key]?.takeIf { it.isNotBlank() }?.let { return@withContext it }
        loadPrefs(context)[key]?.takeIf { it.isNotBlank() }?.let {
            memCache[key] = it
            return@withContext it
        }
        // 已缓存封面离线也能用；未命中缓存时遵守应用的联网策略，离线/省流模式不发起封面搜索。
        if (!MusicNetworkPolicy.canUseOnline(context)) return@withContext null
        var cover: String? = null
        val providers: List<(String, String) -> String?> = listOf(
            { t, a -> searchQqCover(t, a) },
            { t, a -> searchNeteaseCover(t, a) },
            { t, a -> searchItunesCover(t, a) },
        )
        for (provider in providers) {
            cover = runCatching { provider(title, artist) }.getOrNull()?.takeIf { it.startsWith("http", true) }
            if (cover != null) break
        }
        // 只缓存成功结果，不把一次网络失败持久化；否则该歌曲会永久停在占位封面。
        if (cover != null) {
            memCache[key] = cover
            savePrefs(context, key, cover)
        } else {
            memCache.remove(key)
        }
        cover
    }

    private fun queryText(title: String, artist: String): String =
        if (artist.isNotBlank() && !artist.equals("未知歌手", true)) "$artist $title" else title

    private fun getJson(url: String, headers: Map<String, String>): JSONObject? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return runCatching {
            val code = conn.responseCode
            if (code !in 200..299) return@runCatching null
            JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        }.getOrNull().also { conn.disconnect() }
    }

    /** 网易云音乐公开搜索：result.songs[].al.picUrl；若仅返回 picId 则查详情接口补全。 */
    private fun searchNeteaseCover(title: String, artist: String): String? {
        val enc = java.net.URLEncoder.encode(queryText(title, artist), "UTF-8")
        // 2026-12 实测 cloudsearch/pc 直接返回 al.picUrl；旧的 search/get/web 只返回 album.picId。
        val url = "https://music.163.com/api/cloudsearch/pc?s=$enc&type=1&offset=0&limit=5"
        val json = getJson(url, mapOf(
            "User-Agent" to "Mozilla/5.0 (Linux; Android 13)",
            "Referer" to "https://music.163.com/",
        )) ?: return null
        val songs = json.optJSONObject("result")?.optJSONArray("songs") ?: return null
        val pick = songs.optJSONObject(0) ?: return null
        var pic = pick.optJSONObject("al")?.optString("picUrl").orEmpty()
            .ifBlank { pick.optJSONObject("album")?.optString("picUrl").orEmpty() }
        if (pic.isBlank()) {
            // 2026-12 实测 web 搜索接口只返回 album.picId 不返回 picUrl；用歌曲 id 查详情接口拿真实封面地址。
            val songId = pick.optString("id").takeIf { it.isNotBlank() && it != "0" }
            if (songId != null) {
                val detail = getJson(
                    "https://music.163.com/api/song/detail/?id=$songId&ids=%5B$songId%5D",
                    mapOf(
                        "User-Agent" to "Mozilla/5.0 (Linux; Android 13)",
                        "Referer" to "https://music.163.com/",
                    ),
                )
                val ds = detail?.optJSONArray("songs")?.optJSONObject(0)
                pic = ds?.optJSONObject("album")?.optString("picUrl").orEmpty()
                    .ifBlank { ds?.optJSONObject("al")?.optString("picUrl").orEmpty() }
            }
        }
        if (pic.isBlank()) return null
        val secure = pic.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
        return if (secure.contains("?")) secure else "$secure?param=300y300"
    }

    /** iTunes Search 公开接口：不绑定账号、无需 Cookie，作为 QQ/网易云之外的第三个封面源。 */
    private fun searchItunesCover(title: String, artist: String): String? {
        val enc = java.net.URLEncoder.encode(queryText(title, artist), "UTF-8")
        val url = "https://itunes.apple.com/search?term=$enc&media=music&entity=song&limit=5&country=CN"
        val json = getJson(url, mapOf("User-Agent" to "Mozilla/5.0 (Linux; Android 13)")) ?: return null
        val results = json.optJSONArray("results") ?: return null
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val raw = item.optString("artworkUrl100").ifBlank { item.optString("artworkUrl60") }
            if (raw.isNotBlank()) {
                return raw.replace("100x100bb", "300x300bb").replace("60x60bb", "300x300bb")
            }
        }
        return null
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