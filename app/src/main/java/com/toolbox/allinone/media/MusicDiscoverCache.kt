package com.toolbox.allinone.media
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
/**
 * 发现页音乐数据磁盘缓存（SharedPreferences + JSON，无三方依赖）。
 *
 * 解决“每次进发现页都要重新加载”的问题：
 * 刷新成功后把热歌/新歌/歌单/热搜/榜单序列化落盘，下次进页先读缓存秒显（再后台刷新），
 * 网络失败/离线时也有上次的数据可看。缓存按平台隔离，避免换音源后读到旧平台数据。
 */
object MusicDiscoverCache {
    private const val PREFS = "music_discover_cache"
    // v2: 榜单封面改为 HTTPS、歌单元数据扩展；旧缓存里可能有空封面/错字段，直接隔离。
    private const val CACHE_VERSION = 2
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    data class DiscoverData(
        val hot: List<OnlineSong>,
        val news: List<OnlineSong>,
        val playlists: List<OnlinePlaylist>,
        val hotWords: List<String>,
        val toplists: List<NcmToplistInfo>,
        val cachedAt: Long,
    )

    private fun songToJson(s: OnlineSong) = JSONObject().apply {
        put("id", s.id)
        put("title", s.title)
        put("artist", s.artist)
        put("album", s.album)
        put("durationMs", s.durationMs)
        put("coverUrl", s.coverUrl)
        put("songUrl", s.songUrl ?: "")
        put("qualityTag", s.qualityTag)
        put("platformTag", s.platformTag)
    }

    private fun songFromJson(o: JSONObject): OnlineSong = OnlineSong(
        id = o.optLong("id"),
        title = o.optString("title"),
        artist = o.optString("artist"),
        album = o.optString("album"),
        durationMs = o.optLong("durationMs"),
        coverUrl = normalizeMusicImageUrl(o.optString("coverUrl")),
        songUrl = o.optString("songUrl").ifBlank { null },
        qualityTag = o.optString("qualityTag"),
        platformTag = o.optString("platformTag"),
    )

    private fun playlistToJson(p: OnlinePlaylist) = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("coverUrl", p.coverUrl)
        put("trackCount", p.trackCount)
        put("playCount", p.playCount)
        put("description", p.description)
        put("creatorName", p.creatorName)
        put("creatorAvatarUrl", p.creatorAvatarUrl)
        put("tags", JSONArray().apply { p.tags.forEach { put(it) } })
        put("updateTime", p.updateTime)
        put("subscribedCount", p.subscribedCount)
        put("official", p.official)
    }

    private fun playlistFromJson(o: JSONObject): OnlinePlaylist = OnlinePlaylist(
        id = o.optLong("id"),
        name = o.optString("name"),
        coverUrl = normalizeMusicImageUrl(o.optString("coverUrl")),
        trackCount = o.optInt("trackCount"),
        playCount = o.optLong("playCount"),
        description = o.optString("description"),
        creatorName = o.optString("creatorName"),
        creatorAvatarUrl = normalizeMusicImageUrl(o.optString("creatorAvatarUrl")),
        tags = (o.optJSONArray("tags")?.let { arr -> (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf(String::isNotBlank) } } ?: emptyList()),
        updateTime = o.optLong("updateTime"),
        subscribedCount = o.optLong("subscribedCount"),
        official = o.optBoolean("official"),
    )

    private fun toplistToJson(t: NcmToplistInfo) = JSONObject().apply {
        put("id", t.id)
        put("name", t.name)
        put("description", t.description)
        put("coverUrl", t.coverUrl)
        put("updateFrequency", t.updateFrequency)
        put("trackCount", t.trackCount)
        put("playCount", t.playCount)
        put("updateTime", t.updateTime)
        put("type", t.type)
        put("copywriter", t.copywriter)
        put("creatorName", t.creatorName)
    }

    private fun toplistFromJson(o: JSONObject): NcmToplistInfo = NcmToplistInfo(
        id = o.optLong("id"),
        name = o.optString("name"),
        description = o.optString("description"),
        coverUrl = normalizeMusicImageUrl(o.optString("coverUrl")),
        updateFrequency = o.optString("updateFrequency"),
        trackCount = o.optInt("trackCount"),
        playCount = o.optLong("playCount"),
        updateTime = o.optLong("updateTime"),
        type = o.optString("type"),
        copywriter = o.optString("copywriter"),
        creatorName = o.optString("creatorName"),
    )

    /** 保存（同步，数据量小毫秒级）。platformKey 用于按平台隔离。 */
    fun save(context: Context, platformKey: String, data: DiscoverData) {
        val obj = JSONObject().apply {
            put("hot", JSONArray().apply { data.hot.forEach { put(songToJson(it)) } })
            put("news", JSONArray().apply { data.news.forEach { put(songToJson(it)) } })
            put("playlists", JSONArray().apply { data.playlists.forEach { put(playlistToJson(it)) } })
            put("hotWords", JSONArray().apply { data.hotWords.forEach { put(it) } })
            put("toplists", JSONArray().apply { data.toplists.forEach { put(toplistToJson(it)) } })
            put("cachedAt", data.cachedAt)
        }
        prefs(context).edit().putString("data_v${CACHE_VERSION}_$platformKey", obj.toString()).apply()
    }

    /** 读取（无缓存返回 null）。 */
    fun load(context: Context, platformKey: String): DiscoverData? {
        val raw = prefs(context).getString("data_v${CACHE_VERSION}_$platformKey", null) ?: return null
        return try {
            val o = JSONObject(raw)
            DiscoverData(
                hot = (o.optJSONArray("hot")?.let { arr -> (0 until arr.length()).mapNotNull { i -> songFromJson(arr.optJSONObject(i)) } } ?: emptyList()),
                news = (o.optJSONArray("news")?.let { arr -> (0 until arr.length()).mapNotNull { i -> songFromJson(arr.optJSONObject(i)) } } ?: emptyList()),
                playlists = (o.optJSONArray("playlists")?.let { arr -> (0 until arr.length()).mapNotNull { i -> playlistFromJson(arr.optJSONObject(i)) } } ?: emptyList()),
                hotWords = (o.optJSONArray("hotWords")?.let { arr -> (0 until arr.length()).mapNotNull { i -> arr.optString(i) } } ?: emptyList()),
                toplists = (o.optJSONArray("toplists")?.let { arr -> (0 until arr.length()).mapNotNull { i -> toplistFromJson(arr.optJSONObject(i)) } } ?: emptyList()),
                cachedAt = o.optLong("cachedAt"),
            )
        } catch (e: Throwable) { null }
    }
}
