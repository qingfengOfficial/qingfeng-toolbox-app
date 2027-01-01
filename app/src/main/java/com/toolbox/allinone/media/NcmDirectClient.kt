package com.toolbox.allinone.media

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * 网易云官方接口直连客户端（weapi + linuxapi 加密，零依赖）。
 *
 * 区别于 [MusicApiClient]（走第三方代理 baseUrl），本客户端直连 music.163.com：
 * - 搜索：weapi /weapi/search/get
 * - 播放 URL：linuxapi /api/linux/forward → 内层 /api/song/enhance/player/url
 * - 歌词：weapi /weapi/song/lyric
 *
 * 沙箱出口 IP 会被风控（weapi 空 body / linuxapi code:400），手机端真实网络可用。
 * 默认请求头带 os=pc 与游客 Cookie 前缀，模拟 PC 客户端。
 */
object NcmDirectClient {

    private const val BASE = "https://music.163.com"
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    private const val COOKIE = "os=pc; appver=2.9.7"

    /** 已登录账号 Cookie 只用于 music.163.com 原生接口；游客参数保留但让账号键覆盖同名键。 */
    private fun cookieHeader(accountCookie: String?): String {
        val account = accountCookie?.trim().orEmpty()
        if (account.isBlank()) return COOKIE
        return "$COOKIE; $account"
    }

    /** 兼容 br/bri/privilege.maxbr 三套字段；没有码率时返回 0，UI 不显示音质角标。 */
    private fun JSONObject.musicBr(): Int = optInt(
        "br",
        optInt("bri", optJSONObject("privilege")?.optInt("maxbr", 0) ?: 0),
    )

    /** 统一解析老版 (artists/album/duration) 与新版 (ar/al/dt) 字段。 */
    private fun JSONObject.toNcmOnlineSong(): OnlineSong? {
        val id = optLong("id")
        if (id <= 0L) return null
        val artists = optJSONArray("ar") ?: optJSONArray("artists")
        val artist = artists?.let { arr ->
            (0 until arr.length()).joinToString("/") { arr.optJSONObject(it)?.optString("name").orEmpty() }
        }.orEmpty()
        val albumObj = optJSONObject("al") ?: optJSONObject("album")
        val artistArray = artists
        return OnlineSong(
            id = id,
            title = optString("name", "未知歌曲"),
            artist = artist.ifBlank { "未知歌手" },
            album = albumObj?.optString("name").orEmpty(),
            durationMs = optLong("dt", optLong("duration", 0L)),
            coverUrl = normalizeMusicImageUrl(albumObj?.optString("picUrl")),
            songUrl = null,
            platformTag = "网易云",
            qualityTag = musicQualityTagForBr(musicBr()),
            albumId = albumObj?.optLong("id", 0L) ?: 0L,
            artistIds = if (artistArray == null) emptyList() else (0 until artistArray.length()).mapNotNull {
                artistArray.optJSONObject(it)?.optLong("id")?.takeIf { value -> value > 0L }
            },
            publishTime = optLong("publishTime", 0L),
            popularity = optInt("pop", optInt("popularity", 0)),
            playCount = optLong("playCount", optLong("play_count", optLong("listenCount", 0L))),
            fee = optInt("fee", 0),
            mvId = optLong("mv", 0L),
            alias = (optJSONArray("alia") ?: optJSONArray("tns"))?.let { array ->
                (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }.joinToString(" / ")
            }.orEmpty(),
        )
    }

    /** POST weapi（表单 params/encSecKey） */
    fun postWeapi(path: String, payload: Map<String, Any?>, timeoutMs: Int = 15_000): JSONObject =
        postForm(path, NcmCrypto.weapiParams(payload), timeoutMs)

    /** POST linuxapi（表单 eparams） */
    fun postLinuxapi(
        method: String,
        url: String,
        params: Map<String, Any?>,
        timeoutMs: Int = 15_000,
        accountCookie: String? = null,
    ): JSONObject =
        postForm("/api/linux/forward", NcmCrypto.linuxapiParams(method, url, params), timeoutMs, accountCookie)

    private fun postForm(path: String, form: Map<String, String>, timeoutMs: Int, accountCookie: String? = null): JSONObject {
        val sb = StringBuilder()
        form.forEach { (k, v) -> sb.append(k).append('=').append(java.net.URLEncoder.encode(v, "UTF-8")).append('&') }
        val conn = URL(BASE + path).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.doOutput = true
        conn.setRequestProperty("User-Agent", UA)
        conn.setRequestProperty("Referer", "https://music.163.com/")
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        conn.setRequestProperty("Accept", "application/json, text/plain, */*")
        conn.setRequestProperty("Cookie", cookieHeader(accountCookie))
        conn.setRequestProperty("os", "pc")
        try {
            conn.outputStream.use { it.write(sb.toString().trimEnd('&').toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode in 200..299) {
                val text = BufferedReader(conn.inputStream.reader(Charsets.UTF_8)).use { it.readText() }
                if (text.isBlank()) error("empty body (risk control?)")
                return JSONObject(text)
            } else {
                error("HTTP ${conn.responseCode}")
            }
        } finally {
            conn.disconnect()
        }
    }

    // ===================== r31: 老版 GET 直连通道（沙箱实测全可用，免加密免会员） =====================
    // 证据(2026-10-02 沙箱实测): enhance/player/url 返回 320k 直链(code:200, br:320000)；
    // search/get/web / song/lyric / playlist/detail 均返回完整 JSON。weapi/linuxapi 在沙箱被风控空 body。

    /** GET 请求返回 JSONObject；失败抛异常。注意：不调 disconnect() 以复用 keep-alive 连接（大幅提速）。 */
    private fun get(path: String, params: Map<String, Any?>, timeoutMs: Int = 8_000, accountCookie: String? = null): JSONObject {
        val sb = StringBuilder(BASE + path)
        if (params.isNotEmpty()) {
            sb.append('?')
            params.forEach { (k, v) ->
                sb.append(java.net.URLEncoder.encode(k, "UTF-8")).append('=')
                    .append(java.net.URLEncoder.encode(v.toString(), "UTF-8")).append('&')
            }
        }
        val conn = URL(sb.toString().trimEnd('&')).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.setRequestProperty("User-Agent", UA)
        conn.setRequestProperty("Referer", "https://music.163.com/")
        conn.setRequestProperty("Cookie", cookieHeader(accountCookie))
        conn.setRequestProperty("Connection", "keep-alive")
        return try {
            if (conn.responseCode in 200..299) {
                val text = BufferedReader(conn.inputStream.reader(Charsets.UTF_8)).use { it.readText() }
                if (text.isBlank()) error("empty body (risk control?)")
                JSONObject(text)
            } else {
                error("HTTP ${conn.responseCode}")
            }
        } finally {
            // 不调 conn.disconnect()：保持连接池复用，避免每次新建 TLS 握手
        }
    }

    /** 新版 GET 搜索：/api/cloudsearch/pc，字段 ar/al/dt 更完整。 */
    suspend fun searchCloudGet(keywords: String, limit: Int = 30): List<OnlineSong> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val json = get(
                    "/api/cloudsearch/pc",
                    mapOf("s" to keywords, "type" to 1, "limit" to limit, "offset" to 0),
                )
                val songs = json.optJSONObject("result")?.optJSONArray("songs")
                    ?: return@withContext emptyList()
                (0 until minOf(limit, songs.length())).mapNotNull { i ->
                    songs.optJSONObject(i)?.toNcmOnlineSong()
                }
            }.getOrDefault(emptyList())
        }

    /** 老版 GET 搜索：/api/search/get/web，作为新版失败后的兜底。 */
    suspend fun searchGet(keywords: String, limit: Int = 30): List<OnlineSong> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val json = get("/api/search/get/web",
                    mapOf("s" to keywords, "type" to 1, "limit" to limit, "offset" to 0))
                val songs = json.optJSONObject("result")?.optJSONArray("songs")
                    ?: return@withContext emptyList()
                (0 until minOf(limit, songs.length())).mapNotNull { i ->
                    songs.optJSONObject(i)?.toNcmOnlineSong()
                }
            }.getOrDefault(emptyList())
        }

    private fun ncmLevel(br: Int): String = when {
        br >= 900_000 -> "lossless"
        br >= 320_000 -> "exhigh"
        br >= 192_000 -> "higher"
        else -> "standard"
    }

    /** 只接受完整版 URL：网易云对 VIP/非会员返回 freeTrialInfo != null 的 30 秒试听链接，直接判废。 */
    private fun firstSongUrl(json: JSONObject?): String? {
        val data = json?.optJSONArray("data") ?: return null
        for (i in 0 until data.length()) {
            val song = data.optJSONObject(i) ?: continue
            val trial = song.opt("freeTrialInfo")
            if (trial != null && trial != JSONObject.NULL) continue
            val url = song.optString("url")
            if (url.isNotBlank() && url != "null") return url
        }
        return null
    }

    /**
     * 播放 URL：新版 GET /api/song/enhance/player/url/v1（带 encodeType=mp3）优先，
     * 老 /api/song/enhance/player/url 兜底。
     * 版权不在网易云的曲目返回 url=null/code:-110，属正常。
     */
    suspend fun songUrlGet(songId: Long, br: Int = 320000, accountCookie: String? = null): String? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                for (tryBr in listOf(br, 320000, 128000)) {
                    val modern = runCatching {
                        get(
                            "/api/song/enhance/player/url/v1",
                            mapOf(
                                "ids" to "[$songId]",
                                "level" to ncmLevel(tryBr),
                                "encodeType" to if (tryBr >= 900_000) "flac" else "mp3",
                            ),
                            accountCookie = accountCookie,
                        )
                    }.getOrNull()
                    firstSongUrl(modern)?.let { return@withContext it }

                    val legacy = runCatching {
                        get(
                            "/api/song/enhance/player/url",
                            mapOf("id" to songId, "ids" to "[$songId]", "br" to tryBr),
                            accountCookie = accountCookie,
                        )
                    }.getOrNull()
                    firstSongUrl(legacy)?.let { return@withContext it }
                }
                null
            }.getOrNull()
        }

    /**
     * 播放取链（账号优先）：已登录网易云时先携带账号 Cookie 请求 v1/linuxapi，
     * 会员账号可解锁对应会员曲目与高音质；账号链路无结果再回退游客接口。
     */
    suspend fun songUrlAccountOrGuest(songId: Long, br: Int = 320000, accountCookie: String? = null): String? {
        if (!accountCookie.isNullOrBlank()) {
            songUrlGet(songId, br, accountCookie)?.let { return it }
            songUrl(songId, br, accountCookie)?.let { return it }
        }
        songUrlGet(songId, br)?.let { return it }
        return songUrl(songId, br)
    }

    /** 歌词（老版 GET /api/song/lyric），完整保留 YRC/翻译字段。 */
    suspend fun lyricGetDetailed(songId: Long): MusicLyricPayload =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val json = get("/api/song/lyric", mapOf("id" to songId, "lv" to -1, "kv" to -1, "tv" to -1))
                MusicLyricPayload(
                    lrc = json.optJSONObject("lrc")?.optString("lyric").orEmpty(),
                    translation = json.optJSONObject("tlyric")?.optString("lyric").orEmpty(),
                    yrc = json.optJSONObject("yrc")?.optString("lyric").orEmpty(),
                    roman = json.optJSONObject("romalrc")?.optString("lyric").orEmpty(),
                )
            }.getOrDefault(MusicLyricPayload())
        }

    suspend fun lyricGet(songId: Long): String = lyricGetDetailed(songId).lrc

    /** 官方榜单列表：/api/toplist，供音乐首页榜单区使用。 */
    suspend fun toplistListGet(): List<NcmToplistInfo> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val json = runCatching { get("/api/toplist", emptyMap()) }
                    .getOrElse { get("/toplist", emptyMap()) }
                val array = json.optJSONArray("list")
                    ?: json.optJSONObject("data")?.optJSONArray("list")
                    ?: json.optJSONObject("result")?.optJSONArray("list")
                    ?: return@withContext emptyList()
                (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    val id = item.optLong("id")
                    val name = item.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    if (id <= 0L) return@mapNotNull null
                    NcmToplistInfo(
                        id = id,
                        name = name,
                        description = item.optString("description"),
                        coverUrl = normalizeMusicImageUrl(
                            item.optString("coverImgUrl")
                                .ifBlank { item.optString("coverUrl") }
                                .ifBlank { item.optString("picUrl") }
                        ),
                        playCount = item.optLong("playCount"),
                        subscribedCount = item.optLong("subscribedCount"),
                        trackCount = item.optInt("trackCount"),
                        updateFrequency = item.optString("updateFrequency"),
                        type = item.optString("ToplistType"),
                        copywriter = item.optString("copywriter"),
                        creatorName = item.optJSONObject("creator")?.optString("nickname").orEmpty(),
                        updateTime = item.optLong("updateTime", item.optLong("trackUpdateTime", 0L)),
                    )
                }
            }.getOrDefault(emptyList())
        }

    /** 歌手榜原始 JSON：/api/toplist/artist，由 MusicApiClient 统一解析。 */
    suspend fun topArtistListGet(): JSONObject? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { get("/api/toplist/artist", emptyMap()) }.getOrNull()
        }

    /** 歌单详情 GET 直连：新版 /api/v6/playlist/detail 优先，老接口兜底。 */
    suspend fun playlistDetailGet(id: Long, limit: Int = 50): List<OnlineSong> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                // Legacy first: it returns the full playlist (100 tracks); v6 guest responses
                // only expose a 10-track preview. Do not issue the second request when legacy
                // already gave us tracks — detail pages were paying two TLS round-trips.
                fun tracksOf(json: JSONObject?): JSONArray? {
                    val playlist = json?.optJSONObject("playlist") ?: json?.optJSONObject("result")
                    return playlist?.optJSONArray("tracks")
                }
                val legacyTracks = runCatching { get("/api/playlist/detail", mapOf("id" to id)) }
                    .getOrNull()?.let(::tracksOf)
                val tracks = legacyTracks?.takeIf { it.length() > 0 }
                    ?: runCatching { get("/api/v6/playlist/detail", mapOf("id" to id)) }
                        .getOrNull()?.let(::tracksOf)
                    ?: return@withContext emptyList()
                (0 until minOf(limit, tracks.length())).mapNotNull { index ->
                    tracks.optJSONObject(index)?.toNcmOnlineSong()
                }
            }.getOrDefault(emptyList())
        }

    /** Playlist metadata only (cover/description/creator/tags/stats). */
    suspend fun playlistInfoGet(id: Long): OnlinePlaylist? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val legacy = runCatching { get("/api/playlist/detail", mapOf("id" to id)) }.getOrNull()
                val legacyPlaylist = legacy?.optJSONObject("playlist") ?: legacy?.optJSONObject("result")
                parseOnlinePlaylist(legacyPlaylist ?: return@runCatching null)?.let { return@runCatching it }
                val modern = runCatching { get("/api/v6/playlist/detail", mapOf("id" to id)) }.getOrNull()
                val modernPlaylist = modern?.optJSONObject("playlist") ?: modern?.optJSONObject("result")
                    ?: return@runCatching null
                parseOnlinePlaylist(modernPlaylist)
            }.getOrNull()
        }

    /** Daily recommendation songs + reasons from the guest-accessible v3 discovery endpoint. */
    suspend fun dailyRecommendations(limit: Int = 40): MusicDailyRecommendation =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val safeLimit = limit.coerceIn(1, 100)
                val json = get("/api/v3/discovery/recommend/songs", emptyMap())
                val data = json.optJSONObject("data") ?: json.optJSONObject("recommend") ?: json
                val songsArray = data.optJSONArray("dailySongs")
                    ?: data.optJSONArray("recommend")
                    ?: data.optJSONArray("songs")
                    ?: return@withContext MusicDailyRecommendation(musicDailyDateLabel())
                val songs = (0 until minOf(safeLimit, songsArray.length())).mapNotNull { index ->
                    songsArray.optJSONObject(index)?.toNcmOnlineSong()
                }
                val reasons = mutableMapOf<Long, String>()
                data.optJSONArray("recommendReasons")?.let { array ->
                    for (index in 0 until array.length()) {
                        val reason = array.optJSONObject(index) ?: continue
                        val songId = reason.optLong("songId", 0L)
                        val text = reason.optString("reason").ifBlank { reason.optString("reasonText") }
                        if (songId > 0L && text.isNotBlank()) reasons[songId] = text
                    }
                }
                MusicDailyRecommendation(musicDailyDateLabel(), songs, reasons)
            }.getOrDefault(MusicDailyRecommendation(musicDailyDateLabel()))
        }

    /** 排行榜：新版 /api/v6/playlist/detail 优先，老 /api/playlist/detail 兜底；offset 用于榜单翻页。 */
    suspend fun toplistGet(idx: Int = 0, limit: Int = 20, offset: Int = 0): List<OnlineSong> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val safeLimit = limit.coerceIn(1, 100)
                val safeOffset = offset.coerceAtLeast(0)
                val ids = longArrayOf(19723756L, 3779629L, 3778678L, 2884035L)
                val pid = if (idx in ids.indices) ids[idx] else ids[0]
                // Use the legacy playlist endpoint first: it returns the full chart (100 tracks),
                // while /api/v6/playlist/detail only returns a 10-track preview on guest requests.
                fun tracksOf(json: JSONObject?): JSONArray? {
                    val playlist = json?.optJSONObject("playlist") ?: json?.optJSONObject("result")
                    return playlist?.optJSONArray("tracks")
                }
                val legacyTracks = runCatching { get("/api/playlist/detail", mapOf("id" to pid)) }
                    .getOrNull()?.let(::tracksOf)
                val tracks = legacyTracks?.takeIf { it.length() > 0 }
                    ?: runCatching { get("/api/v6/playlist/detail", mapOf("id" to pid)) }
                        .getOrNull()?.let(::tracksOf)
                    ?: return@withContext emptyList()
                val end = minOf(safeOffset + safeLimit, tracks.length())
                if (safeOffset >= end) emptyList()
                else (safeOffset until end).mapNotNull { i ->
                    tracks.optJSONObject(i)?.toNcmOnlineSong()
                }
            }.getOrDefault(emptyList())
        }

    /** 搜索（weapi）：新版 /weapi/cloudsearch/get/web，失败回退老 /weapi/search/get。 */
    suspend fun search(keywords: String, limit: Int = 30): List<OnlineSong> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val modern = runCatching {
                    postWeapi("/weapi/cloudsearch/get/web",
                        mapOf("s" to keywords, "type" to 1, "limit" to limit, "offset" to 0))
                }.getOrNull()
                val modernSongs = modern?.optJSONObject("result")?.optJSONArray("songs")
                val songs = modernSongs ?: runCatching {
                    postWeapi("/weapi/search/get",
                        mapOf("s" to keywords, "type" to 1, "limit" to limit, "offset" to 0))
                }.getOrNull()?.optJSONObject("result")?.optJSONArray("songs")
                    ?: return@withContext emptyList()
                (0 until minOf(limit, songs.length())).mapNotNull { i ->
                    songs.optJSONObject(i)?.toNcmOnlineSong()
                }
            }.getOrDefault(emptyList())
        }

    /** 播放 URL（linuxapi，v3 增强路径；br 由 level 映射，取 320k 需会员时回退更低） */
    suspend fun songUrl(songId: Long, br: Int = 320000, accountCookie: String? = null): String? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                for (tryBr in listOf(br, 128000)) {
                    val json = postLinuxapi(
                        "POST",
                        "https://music.163.com/api/v3/song/enhance/player/url",
                        mapOf("ids" to "[$songId]", "br" to tryBr, "csrf_token" to ""),
                        accountCookie = accountCookie,
                    )
                    firstSongUrl(json)?.let { return@withContext it }
                }
                null
            }.getOrNull()
        }

    /** 歌词（weapi），保留 YRC / 翻译 / 罗马音字段供逐字渲染。 */
    suspend fun lyricDetailed(songId: Long): MusicLyricPayload =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val json = postWeapi("/weapi/song/lyric", mapOf("id" to songId, "lv" to -1, "kv" to -1, "tv" to -1))
                MusicLyricPayload(
                    lrc = json.optJSONObject("lrc")?.optString("lyric").orEmpty(),
                    translation = json.optJSONObject("tlyric")?.optString("lyric").orEmpty(),
                    yrc = json.optJSONObject("yrc")?.optString("lyric").orEmpty(),
                    roman = json.optJSONObject("romalrc")?.optString("lyric").orEmpty(),
                )
            }.getOrDefault(MusicLyricPayload())
        }

    suspend fun lyric(songId: Long): String = lyricDetailed(songId).lrc

    /** 排行榜（weapi /weapi/toplist）。idx: 0=云音乐热歌榜 1=新歌榜 2=飙升榜 3=原创榜；offset 用于翻页。 */
    suspend fun toplist(idx: Int = 0, limit: Int = 20, offset: Int = 0): List<OnlineSong> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val safeLimit = limit.coerceIn(1, 100)
                val safeOffset = offset.coerceAtLeast(0)
                val fetchLimit = (safeOffset + safeLimit).coerceAtMost(100)
                val json = postWeapi("/weapi/toplist", mapOf("idx" to idx, "limit" to fetchLimit))
                val songs = json.optJSONArray("list") ?: return@withContext emptyList()
                val end = minOf(safeOffset + safeLimit, songs.length())
                if (safeOffset >= end) emptyList()
                else (safeOffset until end).mapNotNull { i ->
                    val s = songs.optJSONObject(i) ?: return@mapNotNull null
                    OnlineSong(
                        id = s.optLong("id"),
                        title = s.optString("name", "未知歌曲"),
                        artist = s.optJSONArray("artists")?.let { arr ->
                            (0 until arr.length()).joinToString("/") { arr.optJSONObject(it)?.optString("name") ?: "" }
                        } ?: "",
                        album = s.optJSONObject("album")?.optString("name") ?: "",
                        durationMs = s.optLong("duration"),
                        coverUrl = normalizeMusicImageUrl(s.optJSONObject("album")?.optString("picUrl")),
                        platformTag = "网易云",
                        qualityTag = musicQualityTagForBr(s.musicBr()),
                        songUrl = null,
                    )
                }
            }.getOrDefault(emptyList())
        }

    /** 推荐歌单（weapi /weapi/personalized/playlist） */
    suspend fun personalizedPlaylists(limit: Int = 10): List<OnlinePlaylist> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val json = postWeapi("/weapi/personalized/playlist",
                    mapOf("limit" to limit, "n" to limit))
                val result = json.optJSONObject("result") ?: return@withContext emptyList()
                val list = result.optJSONArray("playlists") ?: return@withContext emptyList()
                (0 until list.length()).mapNotNull { i ->
                    parseOnlinePlaylist(list.optJSONObject(i) ?: return@mapNotNull null)
                }
            }.getOrDefault(emptyList())
        }

    /** 类别歌单：直连标准热门分类列表，避免把“精品歌单”误当成所有分类的完整结果。 */
    suspend fun playlistCategory(category: String, limit: Int = 40): List<OnlinePlaylist> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val safeLimit = limit.coerceIn(1, 100)
                val json = get(
                    "/api/playlist/list",
                    mapOf("cat" to category, "order" to "hot", "total" to "true", "limit" to safeLimit, "offset" to 0),
                )
                val list = json.optJSONArray("playlists")
                    ?: json.optJSONObject("result")?.optJSONArray("playlists")
                    ?: json.optJSONObject("data")?.optJSONArray("playlists")
                    ?: return@withContext emptyList()
                (0 until minOf(list.length(), safeLimit)).mapNotNull { index ->
                    parseOnlinePlaylist(list.optJSONObject(index) ?: return@mapNotNull null)
                }
            }.getOrDefault(emptyList())
        }

    /** 歌单详情（weapi /weapi/v6/playlist/detail） */
    suspend fun playlistDetail(id: Long, limit: Int = 50): List<OnlineSong> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val json = postWeapi("/weapi/v6/playlist/detail", mapOf("id" to id, "n" to 100000))
                val tracks = json.optJSONObject("playlist")?.optJSONArray("tracks") ?: return@withContext emptyList()
                (0 until tracks.length().coerceAtMost(limit)).mapNotNull { i ->
                    val t = tracks.optJSONObject(i) ?: return@mapNotNull null
                    OnlineSong(
                        id = t.optLong("id"),
                        title = t.optString("name", "未知"),
                        artist = t.optJSONArray("ar")?.let { arr ->
                            (0 until arr.length()).joinToString("/") { arr.optJSONObject(it)?.optString("name") ?: "" }
                        } ?: "",
                        album = t.optJSONObject("al")?.optString("name") ?: "",
                        durationMs = t.optLong("dt"),
                        coverUrl = normalizeMusicImageUrl(t.optJSONObject("al")?.optString("picUrl")),
                        songUrl = null,
                        platformTag = "网易云",
                        qualityTag = musicQualityTagForBr(t.musicBr()),
                    )
                }
            }.getOrDefault(emptyList())
        }
}