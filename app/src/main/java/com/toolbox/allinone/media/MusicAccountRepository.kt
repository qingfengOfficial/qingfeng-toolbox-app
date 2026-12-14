package com.toolbox.allinone.media

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Provider session and read-only playlist access. Secrets are encrypted with an Android Keystore AES-GCM key. */
enum class MusicAccountPlatform(
    val id: String,
    val title: String,
    val loginUrl: String,
    val hosts: List<String>,
    val hint: String,
) {
    NETEASE("netease", "网易云音乐", "https://music.163.com/", listOf("music.163.com"), "网易云账号歌单"),
    QQ("qq", "QQ 音乐", "https://y.qq.com/", listOf("y.qq.com", "c.y.qq.com", "u.y.qq.com", "qq.com"), "QQ 音乐创建与收藏歌单"),
    KUWO("kuwo", "酷我音乐", "https://www.kuwo.cn/", listOf("www.kuwo.cn", "kuwo.cn"), "酷我音乐个人歌单"),
    KUGOU("kugou", "酷狗音乐", "https://www.kugou.com/", listOf("www.kugou.com", "kugou.com"), "酷狗音乐个人歌单"),
    BILIBILI("bilibili", "哔哩哔哩音频", "https://passport.bilibili.com/login", listOf("www.bilibili.com", "passport.bilibili.com", "api.bilibili.com"), "B 站音频收藏夹"),
    QISHUI("qishui", "汽水音乐", "https://music.douyin.com/", listOf("music.douyin.com", "www.douyin.com", "douyin.com"), "汽水音乐个人歌单"),
}

data class MusicAccountSession(
    val platform: MusicAccountPlatform,
    val cookiesByHost: Map<String, String>,
    val savedAt: Long,
) {
    fun allCookies(): String = cookiesByHost.values
        .flatMap { it.split(';') }
        .map { it.trim() }
        .filter { it.contains('=') }
        .distinctBy { it.substringBefore('=').trim() }
        .joinToString("; ")

    fun cookieFor(host: String): String {
        val relevant = cookiesByHost.filterKeys { key ->
            val clean = key.removePrefix("www.")
            val target = host.removePrefix("www.")
            clean == target || clean.endsWith(".$target") || target.endsWith(".$clean")
        }.values
        return relevant.flatMap { it.split(';') }.map { it.trim() }
            .filter { it.contains('=') }.distinctBy { it.substringBefore('=').trim() }
            .joinToString("; ")
    }
}

data class MusicAccountPlaylist(
    val platformId: String,
    val id: String,
    val name: String,
    val coverUrl: String = "",
    val trackCount: Int = 0,
    val playCount: Long = 0L,
    val description: String = "",
)

data class MusicAccountTrack(
    val platformId: String,
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val coverUrl: String = "",
)

object MusicAccountRepository {
    private const val PREFS = "qf_music_platform_sessions"
    private const val BRIDGE_PREFS = "qf_music_account_bridge"
    private const val KEY_ALIAS = "qf.music.platform.session.aes.v1"
    private const val CONNECT_TIMEOUT = 8_000
    private const val READ_TIMEOUT = 12_000

    fun session(context: Context, platform: MusicAccountPlatform): MusicAccountSession? {
        val encrypted = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("session_${platform.id}", null) ?: return null
        return runCatching {
            val decoded = decrypt(encrypted)
            val root = JSONObject(decoded)
            val cookies = root.optJSONObject("cookies") ?: JSONObject()
            val map = buildMap {
                val keys = cookies.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    cookies.optString(key).takeIf { it.isNotBlank() }?.let { put(key, it) }
                }
            }
            if (map.isEmpty()) null else MusicAccountSession(platform, map, root.optLong("savedAt"))
        }.getOrNull()
    }

    fun isLoggedIn(context: Context, platform: MusicAccountPlatform): Boolean = session(context, platform) != null

    fun saveCookies(context: Context, platform: MusicAccountPlatform, cookiesByHost: Map<String, String>): Result<Unit> = runCatching {
        val cleaned = cookiesByHost.mapNotNull { (host, cookie) ->
            val hostKey = host.lowercase().replace(Regex("^https?://"), "").trimEnd('/')
            val hostForValidation = hostKey.removePrefix("www.")
            val allowedHosts = platform.hosts.map { it.lowercase().removePrefix("www.") }.toSet()
            require(hostForValidation in allowedHosts) { "拒绝保存不属于 ${platform.title} 的 Cookie 主机：$hostKey" }
            val value = cookie.split(';').map { it.trim() }.filter { it.contains('=') }
                .distinctBy { it.substringBefore('=').trim().lowercase() }.joinToString("; ")
            hostKey.takeIf { value.isNotBlank() }?.let { it to value }
        }.toMap()
        require(cleaned.isNotEmpty()) { "尚未获取到登录 Cookie。请在登录页完成登录后重试。" }
        val all = cleaned.values.joinToString("; ").lowercase()
        val markerOk = when (platform) {
            MusicAccountPlatform.NETEASE -> all.contains("music_u=") || all.contains("music_a=")
            MusicAccountPlatform.QQ -> (all.contains("qm_keyst=") || all.contains("qqmusic_key=")) && (all.contains("uin=") || all.contains("wxuin="))
            MusicAccountPlatform.KUWO -> all.contains("kw_token=") || all.contains("userid=") || all.contains("kuwo")
            MusicAccountPlatform.KUGOU -> all.contains("token=") || all.contains("userid=") || all.contains("kugou")
            MusicAccountPlatform.BILIBILI -> all.contains("sessdata=") && all.contains("dedeuserid=")
            MusicAccountPlatform.QISHUI -> all.contains("sessionid=") || all.contains("sid_guard=") || all.contains("odin_tt=")
        }
        require(markerOk) { "没有识别到 ${platform.title} 的登录态。可能尚未完成登录，或平台已调整登录方式。" }
        val obj = JSONObject().apply {
            put("savedAt", System.currentTimeMillis())
            put("cookies", JSONObject().apply { cleaned.forEach { (host, cookie) -> put(host, cookie) } })
        }
        val encrypted = encrypt(obj.toString())
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("session_${platform.id}", encrypted).apply()
    }

    fun logout(context: Context, platform: MusicAccountPlatform) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("session_${platform.id}").apply()
    }

    fun accountBridgeUrl(context: Context): String = context.getSharedPreferences(BRIDGE_PREFS, Context.MODE_PRIVATE)
        .getString("base_url", "").orEmpty()

    fun isTrustedBridgeAddress(value: String): Boolean = value.isBlank() || isTrustedBridgeUrl(value.trim().trimEnd('/'))

    fun saveAccountBridgeUrl(context: Context, url: String) {
        val cleaned = url.trim().trimEnd('/')
        require(isTrustedBridgeAddress(cleaned)) { "远程桥接地址必须使用 HTTPS；仅允许本机或局域网使用 HTTP。" }
        context.getSharedPreferences(BRIDGE_PREFS, Context.MODE_PRIVATE).edit()
            .putString("base_url", cleaned).apply()
    }

    suspend fun playlists(context: Context, platform: MusicAccountPlatform): List<MusicAccountPlaylist> = withContext(Dispatchers.IO) {
        val session = session(context, platform) ?: error("请先登录 ${platform.title}")
        when (platform) {
            MusicAccountPlatform.NETEASE -> neteasePlaylists(session)
            MusicAccountPlatform.QQ -> runCatching { qqPlaylists(session) }.getOrElse { directFailure ->
                runCatching { bridgePlaylists(context, session) }.getOrElse { bridgeFailure ->
                    throw IllegalStateException("QQ 音乐原生歌单接口暂不可用（${directFailure.message.orEmpty()}）；${bridgeFailure.message.orEmpty()}", bridgeFailure)
                }
            }
            MusicAccountPlatform.BILIBILI -> runCatching { bilibiliPlaylists(session) }.getOrElse { directFailure ->
                runCatching { bridgePlaylists(context, session) }.getOrElse { bridgeFailure ->
                    throw IllegalStateException("B 站音频歌单接口暂不可用（${directFailure.message.orEmpty()}）；${bridgeFailure.message.orEmpty()}", bridgeFailure)
                }
            }
            else -> bridgePlaylists(context, session)
        }
    }

    suspend fun tracks(context: Context, playlist: MusicAccountPlaylist): List<MusicAccountTrack> = withContext(Dispatchers.IO) {
        val platform = MusicAccountPlatform.entries.firstOrNull { it.id == playlist.platformId }
            ?: error("未知的平台类型")
        val session = session(context, platform) ?: error("登录已失效，请重新登录 ${platform.title}")
        when (platform) {
            MusicAccountPlatform.NETEASE -> neteaseTracks(session, playlist)
            MusicAccountPlatform.QQ -> runCatching { qqTracks(session, playlist) }.getOrElse { directFailure ->
                runCatching { bridgeTracks(context, session, playlist) }.getOrElse { bridgeFailure ->
                    throw IllegalStateException("QQ 歌单详情接口暂不可用（${directFailure.message.orEmpty()}）；${bridgeFailure.message.orEmpty()}", bridgeFailure)
                }
            }
            MusicAccountPlatform.BILIBILI -> runCatching { bilibiliTracks(session, playlist) }.getOrElse { directFailure ->
                runCatching { bridgeTracks(context, session, playlist) }.getOrElse { bridgeFailure ->
                    throw IllegalStateException("B 站歌单详情接口暂不可用（${directFailure.message.orEmpty()}）；${bridgeFailure.message.orEmpty()}", bridgeFailure)
                }
            }
            else -> bridgeTracks(context, session, playlist)
        }
    }

    private fun neteasePlaylists(session: MusicAccountSession): List<MusicAccountPlaylist> {
        // Cookie is sent only to the platform's own HTTPS host, never to the default public music API proxy.
        val cookie = session.allCookies()
        val status = requestJson("https://music.163.com/api/nuser/account/get", cookie, "https://music.163.com/")
        val data = status.optJSONObject("data") ?: status
        val profile = data.optJSONObject("profile") ?: status.optJSONObject("profile")
        val account = data.optJSONObject("account") ?: status.optJSONObject("account")
        val userId = profile?.optLong("userId")?.takeIf { it > 0L }
            ?: account?.optLong("id")?.takeIf { it > 0L }
            ?: data.optLong("userId").takeIf { it > 0L }
            ?: error("已保存网易云登录态，但官方账号接口未返回用户 ID。可能需要重新登录，或网易云接口已调整。")
        val json = requestJson("https://music.163.com/api/user/playlist/?uid=$userId&limit=100&offset=0", cookie, "https://music.163.com/")
        val dataObj = json.optJSONObject("data") ?: json
        val array = dataObj.optJSONArray("playlist") ?: dataObj.optJSONArray("playlists") ?: json.optJSONArray("playlist")
            ?: json.optJSONArray("playlists") ?: error("网易云官方歌单接口返回格式不受支持")
        return parsePlaylists(platformId = "netease", array = array)
    }

    private fun neteaseTracks(session: MusicAccountSession, playlist: MusicAccountPlaylist): List<MusicAccountTrack> {
        val json = requestJson("https://music.163.com/api/playlist/detail?id=${enc(playlist.id)}&n=1000", session.allCookies(), "https://music.163.com/")
        val detail = json.optJSONObject("playlist") ?: json.optJSONObject("data") ?: json
        val tracks = detail.optJSONArray("tracks") ?: detail.optJSONArray("songs") ?: json.optJSONArray("songs")
            ?: error("网易云歌单详情没有歌曲列表")
        return parseTracks("netease", tracks)
    }


    /** QQ Music browser-session adapter. Read-only endpoints only; bridge fallback handles upstream format changes. */
    private fun qqPlaylists(session: MusicAccountSession): List<MusicAccountPlaylist> {
        val cookie = session.allCookies()
        val uinRaw = Regex("(?:^|;\\s*)(?:uin|wxuin)=([^;]+)", RegexOption.IGNORE_CASE)
            .find(cookie)?.groupValues?.getOrNull(1).orEmpty()
        val uin = uinRaw.filter(Char::isDigit)
        require(uin.isNotBlank()) { "QQ 登录 Cookie 中没有识别到 uin/wxuin" }
        val gtk = qqGtk(cookie)
        val url = "https://c.y.qq.com/rsc/fcgi-bin/fcg_user_created_diss.fcg?hostuin=$uin&sin=0&size=100&g_tk=$gtk&loginUin=$uin&hostUin=$uin&format=jsonp&inCharset=utf8&outCharset=utf-8&notice=0&platform=yqq.json&needNewCode=0"
        val json = requestJson(url, cookie, "https://y.qq.com/")
        val data = json.optJSONObject("data") ?: json.optJSONObject("result") ?: json
        val array = data.optJSONArray("disslist") ?: data.optJSONArray("list") ?: data.optJSONArray("playlist")
            ?: error("QQ 音乐没有返回 disslist；若接口已升级，请配置兼容桥接地址")
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val id = firstText(item, "dissid", "tid", "id")
            if (id.isBlank()) return@mapNotNull null
            MusicAccountPlaylist("qq", id, firstText(item, "dissname", "title", "name").ifBlank { "未命名歌单" },
                firstText(item, "imgurl", "cover", "picUrl", "logo"),
                item.optInt("songnum", item.optInt("songNum", item.optInt("trackCount"))),
                item.optLong("listen_num", item.optLong("playcount", 0L)),
                firstText(item, "desc", "description", "intro"))
        }
    }

    private fun qqTracks(session: MusicAccountSession, playlist: MusicAccountPlaylist): List<MusicAccountTrack> {
        val cookie = session.allCookies()
        val uin = Regex("(?:^|;\\s*)(?:uin|wxuin)=([^;]+)", RegexOption.IGNORE_CASE)
            .find(cookie)?.groupValues?.getOrNull(1).orEmpty().filter(Char::isDigit)
        require(uin.isNotBlank()) { "QQ 登录 Cookie 中没有识别到账号标识" }
        val gtk = qqGtk(cookie)
        val url = "https://c.y.qq.com/qzone/fcg-bin/fcg_ucc_getcdinfo_byids_cp.fcg?type=1&json=1&utf8=1&onlysong=0&format=json&g_tk=$gtk&loginUin=$uin&hostUin=$uin&inCharset=utf8&outCharset=utf-8&notice=0&platform=yqq&needNewCode=0&disstid=${enc(playlist.id)}"
        val json = requestJson(url, cookie, "https://y.qq.com/")
        val firstPlaylist = json.optJSONArray("cdlist")?.optJSONObject(0)
            ?: json.optJSONObject("data")?.optJSONArray("cdlist")?.optJSONObject(0)
            ?: error("QQ 歌单详情没有返回 cdlist")
        val songs = firstPlaylist.optJSONArray("songlist") ?: firstPlaylist.optJSONArray("song")
            ?: error("QQ 歌单详情没有歌曲列表")
        return (0 until songs.length()).mapNotNull { i ->
            val item = songs.optJSONObject(i) ?: return@mapNotNull null
            val title = firstText(item, "songname", "name")
            if (title.isBlank()) return@mapNotNull null
            val singerArray = item.optJSONArray("singer")
            val artist = singerArray?.let { arr -> (0 until arr.length()).mapNotNull singerMap@{ j ->
                val singer = arr.optJSONObject(j) ?: return@singerMap null
                firstText(singer, "name", "title")
            }.filter { it.isNotBlank() }.joinToString("/") }.orEmpty()
            val albumMid = firstText(item.optJSONObject("album") ?: JSONObject(), "mid", "albummid")
            val cover = if (albumMid.isNotBlank()) "https://y.gtimg.cn/music/photo_new/T002R300x300M000$albumMid.jpg" else ""
            MusicAccountTrack("qq", firstText(item, "songmid", "id", "songid"), title, artist,
                firstText(item, "albumname").ifBlank { firstText(item.optJSONObject("album") ?: JSONObject(), "name", "title") },
                item.optLong("interval", 0L) * 1000L, cover)
        }
    }

    private fun qqGtk(cookie: String): Long {
        val key = Regex("(?:^|;\\s*)(?:qqmusic_key|qm_keyst|skey)=([^;]+)", RegexOption.IGNORE_CASE)
            .find(cookie)?.groupValues?.getOrNull(1).orEmpty()
        var hash = 5381L
        key.forEach { ch -> hash += (hash shl 5) + ch.code }
        return hash and 0x7fffffffL
    }

    private fun bilibiliPlaylists(session: MusicAccountSession): List<MusicAccountPlaylist> {
        val base = "https://www.bilibili.com/audio/music-service-c/web/collections/list?pn=1&ps=50"
        val json = requestJson(base, sessionCookieForBili(session), "https://www.bilibili.com/")
        if (json.optInt("code", -1) != 0) error(json.optString("message", json.optString("msg", "B 站音频歌单获取失败")))
        val data = json.optJSONObject("data") ?: error("B 站音频歌单响应缺少 data")
        val array = data.optJSONArray("data") ?: data.optJSONArray("list") ?: JSONArray()
        return (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val id = firstText(obj, "menuId", "id", "mlid", "sid")
            val name = firstText(obj, "title", "name").ifBlank { "未命名收藏夹" }
            if (id.isBlank()) return@mapNotNull null
            MusicAccountPlaylist("bilibili", id, name, firstText(obj, "cover", "coverUrl", "pic"),
                obj.optJSONObject("statistic")?.optInt("snum") ?: obj.optInt("song_count", obj.optInt("count")),
                obj.optJSONObject("statistic")?.optLong("play", 0L) ?: obj.optLong("playCount", 0L),
                firstText(obj, "intro", "description"))
        }
    }

    private fun bilibiliTracks(session: MusicAccountSession, playlist: MusicAccountPlaylist): List<MusicAccountTrack> {
        val json = requestJson("https://www.bilibili.com/audio/music-service-c/web/song/of-menu?sid=${enc(playlist.id)}&pn=1&ps=100", sessionCookieForBili(session), "https://www.bilibili.com/")
        if (json.optInt("code", -1) != 0) error(json.optString("msg", "B 站歌单歌曲获取失败"))
        val data = json.optJSONObject("data") ?: error("B 站歌曲响应缺少 data")
        val array = data.optJSONArray("data") ?: data.optJSONArray("list") ?: data.optJSONArray("songs") ?: JSONArray()
        return parseTracks("bilibili", array)
    }

    private fun bridgePlaylists(context: Context, session: MusicAccountSession): List<MusicAccountPlaylist> {
        val base = accountBridgeUrl(context).trimEnd('/')
        val source = bridgeSourceId(session.platform)
        require(isTrustedBridgeUrl(base)) {
            "${session.platform.title} 的歌单接口需要可信 API 桥接地址。仅允许 HTTPS 远程地址或本机/LAN 的 HTTP 地址；登录 Cookie 不会发送到默认公共音源代理。"
        }
        val paths = listOf(
            "/api/v1/playlist/user?source=$source&page=1&limit=50",
            "/api/v1/music/user_playlists?source=$source&page=1&limit=50",
            "/music/user_playlists?source=$source&page=1&limit=50",
        )
        var lastFailure: Throwable? = null
        for (path in paths) {
            try {
                val json = requestJson(base + path, session.allCookies(), "${session.platform.loginUrl}")
                val array = findArray(json, listOf("playlists", "playlist", "list", "data"))
                if (array != null) return parsePlaylists(session.platform.id, array)
                if (json.optInt("code", 0) != 0) error(json.optString("message", "歌单 API 返回错误"))
            } catch (t: Throwable) { lastFailure = t }
        }
        throw IllegalStateException("已登录 ${session.platform.title}，但账号桥接 API 无法返回歌单。请检查桥接服务是否提供 /api/v1/playlist/user 或 /api/v1/music/user_playlists。", lastFailure)
    }

    private fun bridgeTracks(context: Context, session: MusicAccountSession, playlist: MusicAccountPlaylist): List<MusicAccountTrack> {
        val base = accountBridgeUrl(context).trimEnd('/')
        val source = bridgeSourceId(session.platform)
        require(isTrustedBridgeUrl(base)) { "请先配置可信的 HTTPS / 本机 API 桥接地址" }
        val paths = listOf(
            "/api/v1/playlist/detail?source=$source&id=${enc(playlist.id)}",
            "/api/v1/music/playlist?source=$source&id=${enc(playlist.id)}",
            "/playlist/detail?source=$source&id=${enc(playlist.id)}",
        )
        var lastFailure: Throwable? = null
        for (path in paths) {
            try {
                val json = requestJson(base + path, session.allCookies(), session.platform.loginUrl)
                val array = findArray(json, listOf("tracks", "songs", "songlist", "list", "data"))
                if (array != null) return parseTracks(session.platform.id, array)
                if (json.optInt("code", 0) != 0) error(json.optString("message", "歌单歌曲接口返回错误"))
            } catch (t: Throwable) { lastFailure = t }
        }
        throw IllegalStateException("歌单详情暂不可用；请确认桥接 API 支持 /api/v1/playlist/detail。", lastFailure)
    }

    /** Common bridge naming: some unified music APIs call 汽水音乐 "soda". */
    private fun bridgeSourceId(platform: MusicAccountPlatform): String = when (platform) {
        MusicAccountPlatform.QISHUI -> "soda"
        else -> platform.id
    }

    private fun parsePlaylists(platformId: String, array: JSONArray): List<MusicAccountPlaylist> =
        (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val id = firstText(obj, "id", "playlistId", "playlist_id", "dissid", "disstid", "menuId", "sid", "global_collection_id")
            if (id.isBlank()) return@mapNotNull null
            val stats = obj.optJSONObject("statistic")
            MusicAccountPlaylist(
                platformId = platformId,
                id = id,
                name = firstText(obj, "name", "title", "dissname", "playlist_name", "playlistname").ifBlank { "未命名歌单" },
                coverUrl = firstText(obj, "coverUrl", "coverImgUrl", "cover", "picUrl", "pic", "imgUrl", "img"),
                trackCount = obj.optInt("trackCount", obj.optInt("track_count", obj.optInt("song_count", obj.optInt("count", stats?.optInt("snum") ?: 0)))),
                playCount = obj.optLong("playCount", obj.optLong("play_count", obj.optLong("listenCount", 0L))),
                description = firstText(obj, "description", "desc", "intro"),
            )
        }

    private fun parseTracks(platformId: String, array: JSONArray): List<MusicAccountTrack> =
        (0 until array.length()).mapNotNull { i ->
            var obj = array.optJSONObject(i) ?: return@mapNotNull null
            obj = obj.optJSONObject("song") ?: obj.optJSONObject("track") ?: obj.optJSONObject("audio") ?: obj
            val id = firstText(obj, "id", "songId", "song_id", "audio_id", "auid", "mid", "hash", "hashId")
            val title = firstText(obj, "name", "title", "songName", "songname")
            if (title.isBlank()) return@mapNotNull null
            val artists = obj.optJSONArray("artists") ?: obj.optJSONArray("ar") ?: obj.optJSONArray("singer")
            val artist = firstText(obj, "artist", "author", "singerName", "singername").ifBlank {
                artists?.let { a -> (0 until a.length()).mapNotNull artistMap@{ j ->
                    val item = a.optJSONObject(j) ?: return@artistMap null
                    firstText(item, "name", "title", "singername")
                }.filter { it.isNotBlank() }.joinToString("/") }.orEmpty()
            }
            val albumObj = obj.optJSONObject("album") ?: obj.optJSONObject("al")
            MusicAccountTrack(platformId, id, title, artist,
                firstText(obj, "album", "albumName", "albumname").ifBlank { firstText(albumObj ?: JSONObject(), "name", "title") },
                obj.optLong("durationMs", obj.optLong("duration", obj.optLong("dt", 0L))).let { if (it in 1..1000) it * 1000 else it },
                firstText(obj, "coverUrl", "cover", "picUrl", "pic").ifBlank { firstText(albumObj ?: JSONObject(), "picUrl", "coverUrl", "pic") })
        }

    private fun findArray(root: JSONObject, keys: List<String>): JSONArray? {
        val queue = ArrayDeque<JSONObject>()
        queue.add(root)
        var depth = 0
        while (queue.isNotEmpty() && depth++ < 30) {
            val current = queue.removeFirst()
            keys.forEach { key -> current.optJSONArray(key)?.let { return it } }
            listOf("data", "result", "response", "playlist", "info").forEach { key -> current.optJSONObject(key)?.let(queue::addLast) }
        }
        return null
    }

    private fun firstText(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = obj.opt(key) ?: continue
            if (value is JSONObject || value is JSONArray || value == JSONObject.NULL) continue
            val text = value.toString().trim()
            if (text.isNotBlank() && text != "null" && text != "0") return text
        }
        return ""
    }

    private fun sessionCookieForBili(session: MusicAccountSession): String = session.allCookies().ifBlank { error("B 站登录 Cookie 为空") }

    private fun requestJson(url: String, cookie: String, referer: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT
        connection.readTimeout = READ_TIMEOUT
        // Never forward account cookies through an HTTP redirect to a different host.
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36 QingFengToolbox")
        connection.setRequestProperty("Accept", "application/json, text/plain, */*")
        connection.setRequestProperty("Referer", referer)
        connection.setRequestProperty("Cookie", cookie)
        connection.setRequestProperty("Connection", "keep-alive")
        val text = try {
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
            body
        } finally { connection.disconnect() }
        val cleaned = text.trim().let { raw ->
            if (raw.startsWith("{") || raw.startsWith("[")) raw
            else {
                val start = raw.indexOf('{')
                val end = raw.lastIndexOf('}')
                if (start >= 0 && end > start) raw.substring(start, end + 1) else raw
            }
        }
        return if (cleaned.startsWith("[")) {
            JSONObject().put("data", JSONArray(cleaned))
        } else {
            JSONObject(cleaned)
        }
    }

    private fun isTrustedBridgeUrl(value: String): Boolean {
        if (value.startsWith("https://", ignoreCase = true)) return true
        if (!value.startsWith("http://", ignoreCase = true)) return false
        val host = runCatching { java.net.URI(value).host?.lowercase().orEmpty() }.getOrDefault("")
        if (host == "localhost" || host == "127.0.0.1" || host == "::1") return true
        if (host.startsWith("10.") || host.startsWith("192.168.")) return true
        val parts = host.split('.')
        return parts.size == 4 && parts[0] == "172" && parts[1].toIntOrNull() in 16..31
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val payload = cipher.iv + cipherText
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decrypt(payload: String): String {
        val bytes = Base64.decode(payload, Base64.NO_WRAP)
        require(bytes.size > 12) { "登录会话数据不完整" }
        val iv = bytes.copyOfRange(0, 12)
        val cipherText = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherText).toString(Charsets.UTF_8)
    }
}
