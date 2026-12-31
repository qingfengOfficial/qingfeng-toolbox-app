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
import java.security.MessageDigest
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
    QQ("qq", "QQ 音乐", "https://y.qq.com/", listOf("y.qq.com", "c.y.qq.com", "u.y.qq.com", "i.y.qq.com", "qq.com", "ptlogin2.qq.com", "xui.ptlogin2.qq.com", "ssl.ptlogin2.qq.com"), "QQ 音乐创建、收藏与「我喜欢」歌单"),
    KUWO("kuwo", "酷我音乐", "https://www.kuwo.cn/", listOf("www.kuwo.cn", "kuwo.cn"), "酷我音乐个人歌单（需桥接）"),
    KUGOU("kugou", "酷狗音乐", "https://www.kugou.com/", listOf("www.kugou.com", "kugou.com", "login.kugou.com", "m.kugou.com"), "酷狗音乐个人歌单"),
    BILIBILI("bilibili", "哔哩哔哩音频", "https://passport.bilibili.com/login", listOf("www.bilibili.com", "passport.bilibili.com", "api.bilibili.com"), "B 站音频收藏夹"),
    QISHUI("qishui", "汽水音乐", "https://www.qishui.com/", listOf("www.qishui.com", "qishui.com", "api.qishui.com", "music.douyin.com", "www.douyin.com", "douyin.com"), "汽水音乐个人歌单"),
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

/** 账号公开资料：登录后用于账号卡片头像、昵称与会员标识；不保存密码或令牌明文。 */
data class MusicAccountProfile(
    val platform: MusicAccountPlatform,
    val userId: String = "",
    val nickname: String = "",
    val avatarUrl: String = "",
    val vip: Boolean = false,
    val vipLabel: String = "",
    val fetchedAt: Long = 0L,
)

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

private const val QQ_DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
private const val QQ_IPHONE_UA = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148"
private const val KUGOU_MOBILE_UA = "Mozilla/5.0 (iPhone; CPU iPhone OS 13_2_3 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/13.0.3 Mobile/15E148 Safari/604.1"
private const val KUGOU_DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
private const val KUGOU_LITE_SIGN = "LnT6xpN3khm36zse0QzvmgTZ3waWdRSA"
private const val KUGOU_LITE_APPID = "3116"
private const val KUGOU_LITE_VER = "11440"
private const val QISHUI_UA = "LunaPC/3.3.0(359450208)"
private const val DEFAULT_HTTP_UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36 QingFengToolbox"

object MusicAccountRepository {
    private const val PREFS = "qf_music_platform_sessions"
    private const val PROFILE_PREFS = "qf_music_platform_profiles"
    private const val BRIDGE_PREFS = "qf_music_account_bridge"
    private const val PROFILE_TTL_MS = 24 * 60 * 60 * 1000L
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
        fun hasCookie(name: String): Boolean = Regex("(?:^|;\\s*)" + Regex.escape(name.lowercase()) + "=").containsMatchIn(all)
        val markerOk = when (platform) {
            MusicAccountPlatform.NETEASE -> hasCookie("music_u") || hasCookie("music_a")
            MusicAccountPlatform.QQ -> (hasCookie("qm_keyst") || hasCookie("qqmusic_key") || hasCookie("qqmusic_key_h5")) && (hasCookie("uin") || hasCookie("wxuin"))
            MusicAccountPlatform.KUWO -> hasCookie("kw_token") || hasCookie("userid") || hasCookie("kwuname")
            MusicAccountPlatform.KUGOU -> (hasCookie("userid") || hasCookie("kugooid")) && (hasCookie("token") || hasCookie("t") || hasCookie("kugou_api_mid"))
            MusicAccountPlatform.BILIBILI -> hasCookie("sessdata") && hasCookie("dedeuserid")
            MusicAccountPlatform.QISHUI -> hasCookie("sessionid") || hasCookie("sessionid_ss") || hasCookie("sid_tt") || hasCookie("sid_guard") || hasCookie("odin_tt")
        }
        require(markerOk) { "没有识别到 ${platform.title} 的登录态。可能尚未完成登录，或平台已调整登录方式。" }
        val obj = JSONObject().apply {
            put("savedAt", System.currentTimeMillis())
            put("cookies", JSONObject().apply { cleaned.forEach { (host, cookie) -> put(host, cookie) } })
        }
        val encrypted = encrypt(obj.toString())
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("session_${platform.id}", encrypted).apply()
        // 新登录可能切换到另一个账号，旧资料缓存立即失效，避免短暂展示上一个账号的头像/会员。
        context.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE).edit().remove("profile_${platform.id}").apply()
    }

    fun logout(context: Context, platform: MusicAccountPlatform) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("session_${platform.id}").apply()
        context.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE).edit().remove("profile_${platform.id}").apply()
    }

    /** 读取本机缓存的账号头像/昵称/会员状态（不发起网络请求）。 */
    fun cachedProfile(context: Context, platform: MusicAccountPlatform): MusicAccountProfile? {
        val raw = context.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE)
            .getString("profile_${platform.id}", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            MusicAccountProfile(
                platform = platform,
                userId = obj.optString("userId"),
                nickname = obj.optString("nickname"),
                avatarUrl = normalizeAvatarUrl(obj.optString("avatarUrl")),
                vip = obj.optBoolean("vip", false),
                vipLabel = obj.optString("vipLabel"),
                fetchedAt = obj.optLong("fetchedAt", 0L),
            ).takeIf { it.nickname.isNotBlank() || it.avatarUrl.isNotBlank() || it.vip || it.userId.isNotBlank() }
        }.getOrNull()
    }

    private fun saveProfile(context: Context, profile: MusicAccountProfile) {
        val obj = JSONObject().apply {
            put("userId", profile.userId)
            put("nickname", profile.nickname)
            put("avatarUrl", profile.avatarUrl)
            put("vip", profile.vip)
            put("vipLabel", profile.vipLabel)
            put("fetchedAt", profile.fetchedAt)
        }
        context.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE).edit()
            .putString("profile_${profile.platform.id}", obj.toString()).apply()
    }

    /**
     * 刷新账号资料：网易云 / B 站走官方接口，QQ 及桥接平台尝试读取可信桥接的 /api/v1/user/profile。
     * 接口不可用时回退本机缓存或返回 null，界面继续显示平台品牌头像，不阻塞歌单与播放。
     */
    suspend fun refreshProfile(context: Context, platform: MusicAccountPlatform): MusicAccountProfile? = withContext(Dispatchers.IO) {
        val session = session(context, platform) ?: return@withContext null
        val cached = cachedProfile(context, platform)
        if (cached != null && cached.fetchedAt > 0L && System.currentTimeMillis() - cached.fetchedAt in 0..PROFILE_TTL_MS) {
            return@withContext cached
        }
        val fetched = runCatching {
            when (platform) {
                MusicAccountPlatform.NETEASE -> neteaseProfile(session)
                MusicAccountPlatform.BILIBILI -> bilibiliProfile(session)
                MusicAccountPlatform.KUGOU -> kugouProfile(session)
                MusicAccountPlatform.QISHUI -> qishuiProfile(session)
                else -> bridgeProfile(context, session)
            }
        }.getOrNull()
        if (fetched != null) {
            saveProfile(context, fetched)
            fetched
        } else {
            cached
        }
    }

    /** 强制刷新（忽略 24 小时缓存），用于账号页下拉/刷新按钮。 */
    suspend fun forceRefreshProfile(context: Context, platform: MusicAccountPlatform): MusicAccountProfile? = withContext(Dispatchers.IO) {
        val session = session(context, platform) ?: return@withContext null
        val fetched = runCatching {
            when (platform) {
                MusicAccountPlatform.NETEASE -> neteaseProfile(session)
                MusicAccountPlatform.BILIBILI -> bilibiliProfile(session)
                MusicAccountPlatform.KUGOU -> kugouProfile(session)
                MusicAccountPlatform.QISHUI -> qishuiProfile(session)
                else -> bridgeProfile(context, session)
            }
        }.getOrNull()
        if (fetched != null) saveProfile(context, fetched)
        fetched ?: cachedProfile(context, platform)
    }

    private fun neteaseProfile(session: MusicAccountSession): MusicAccountProfile {
        val status = requestJson("https://music.163.com/api/nuser/account/get", session.allCookies(), "https://music.163.com/")
        val payload = status.optJSONObject("data") ?: status
        val profile = payload.optJSONObject("profile") ?: status.optJSONObject("profile")
        val account = payload.optJSONObject("account") ?: status.optJSONObject("account")
        val userId = profile?.optLong("userId")?.takeIf { it > 0L } ?: account?.optLong("id")?.takeIf { it > 0L }
        val vipType = maxOf(account?.optInt("vipType", 0) ?: 0, profile?.optInt("vipType", 0) ?: 0)
        val nickname = firstText(profile ?: JSONObject(), "nickname", "userName")
        val avatar = normalizeAvatarUrl(firstText(profile ?: JSONObject(), "avatarUrl", "avatar"))
        val vip = vipType > 0
        if (nickname.isBlank() && avatar.isBlank() && !vip) error("网易云账号资料为空")
        return MusicAccountProfile(
            platform = MusicAccountPlatform.NETEASE,
            userId = userId?.toString().orEmpty(),
            nickname = nickname,
            avatarUrl = avatar,
            vip = vip,
            vipLabel = if (vip) "黑胶VIP" else "",
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun bilibiliProfile(session: MusicAccountSession): MusicAccountProfile {
        val json = requestJson("https://api.bilibili.com/x/web-interface/nav", session.allCookies(), "https://www.bilibili.com/")
        if (json.optInt("code", 0) != 0) error(json.optString("message", "B 站账号资料接口返回错误"))
        val data = json.optJSONObject("data") ?: error("B 站账号资料为空")
        if (data.optInt("isLogin", 1) == 0) error("B 站登录状态已失效")
        val vipStatus = data.optInt("vipStatus", 0)
        val vipType = data.optInt("vipType", 0)
        val vip = vipStatus == 1 || vipType > 0
        val nickname = firstText(data, "uname", "nickname")
        val avatar = normalizeAvatarUrl(firstText(data, "face", "avatar"))
        if (nickname.isBlank() && avatar.isBlank()) error("B 站账号资料为空")
        return MusicAccountProfile(
            platform = MusicAccountPlatform.BILIBILI,
            userId = data.optLong("mid", 0L).takeIf { it > 0L }?.toString().orEmpty(),
            nickname = nickname,
            avatarUrl = avatar,
            vip = vip,
            vipLabel = if (vip) "大会员" else "",
            fetchedAt = System.currentTimeMillis(),
        )
    }

    /** QQ、酷我、酷狗、汽水音乐没有统一公开资料协议；仅在配置了可信桥接时尝试读取，否则回退品牌头像。 */
    private fun bridgeProfile(context: Context, session: MusicAccountSession): MusicAccountProfile? {
        val base = accountBridgeUrl(context).trimEnd('/')
        if (base.isBlank() || !isTrustedBridgeUrl(base)) return null
        val source = bridgeSourceId(session.platform)
        val json = requestJson("$base/api/v1/user/profile?source=$source", session.allCookies(), session.platform.loginUrl)
        if (json.optInt("code", 0) != 0) return null
        val data = json.optJSONObject("data") ?: json.optJSONObject("user") ?: json.optJSONObject("profile") ?: json
        val nickname = firstText(data, "nickname", "name", "uname", "userName", "username")
        val avatar = normalizeAvatarUrl(firstText(data, "avatarUrl", "avatar", "face", "headimg", "headUrl", "pic"))
        val vip = data.optBoolean("isVip", data.optBoolean("is_vip", data.optBoolean("vip", false))) ||
            data.optInt("vipType", data.optInt("vip_type", data.optInt("vipStatus", 0))) > 0 ||
            firstText(data, "vipLabel", "vip_label").isNotBlank()
        val label = firstText(data, "vipLabel", "vip_label").ifBlank { if (vip) "会员" else "" }
        if (nickname.isBlank() && avatar.isBlank() && !vip) return null
        return MusicAccountProfile(
            platform = session.platform,
            userId = firstText(data, "userId", "uid", "id"),
            nickname = nickname,
            avatarUrl = avatar,
            vip = vip,
            vipLabel = label,
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun normalizeAvatarUrl(raw: String): String {
        val value = raw.trim()
        return when {
            value.startsWith("//") -> "https:$value"
            value.startsWith("http://", ignoreCase = true) -> "https://" + value.substring(7)
            else -> value
        }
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
            MusicAccountPlatform.QQ -> directOrBridge(context, session, "QQ 音乐原生歌单", { qqPlaylists(session) }, { bridgePlaylists(context, session) })
            MusicAccountPlatform.KUGOU -> directOrBridge(context, session, "酷狗音乐原生歌单", { kugouPlaylists(session) }, { bridgePlaylists(context, session) })
            MusicAccountPlatform.QISHUI -> directOrBridge(context, session, "汽水音乐原生歌单", { qishuiPlaylists(session) }, { bridgePlaylists(context, session) })
            MusicAccountPlatform.BILIBILI -> directOrBridge(context, session, "B 站音频歌单", { bilibiliPlaylists(session) }, { bridgePlaylists(context, session) })
            MusicAccountPlatform.KUWO -> bridgePlaylists(context, session)
        }
    }

    suspend fun tracks(context: Context, playlist: MusicAccountPlaylist): List<MusicAccountTrack> = withContext(Dispatchers.IO) {
        val platform = MusicAccountPlatform.entries.firstOrNull { it.id == playlist.platformId }
            ?: error("未知的平台类型")
        val session = session(context, platform) ?: error("登录已失效，请重新登录 ${platform.title}")
        when (platform) {
            MusicAccountPlatform.NETEASE -> neteaseTracks(session, playlist)
            MusicAccountPlatform.QQ -> directOrBridge(context, session, "QQ 歌单详情", { qqTracks(session, playlist) }, { bridgeTracks(context, session, playlist) })
            MusicAccountPlatform.KUGOU -> directOrBridge(context, session, "酷狗歌单详情", { kugouTracks(session, playlist) }, { bridgeTracks(context, session, playlist) })
            MusicAccountPlatform.QISHUI -> directOrBridge(context, session, "汽水歌单详情", { qishuiTracks(session, playlist) }, { bridgeTracks(context, session, playlist) })
            MusicAccountPlatform.BILIBILI -> directOrBridge(context, session, "B 站歌单详情", { bilibiliTracks(session, playlist) }, { bridgeTracks(context, session, playlist) })
            MusicAccountPlatform.KUWO -> bridgeTracks(context, session, playlist)
        }
    }

    private inline fun <T> directOrBridge(
        context: Context,
        session: MusicAccountSession,
        label: String,
        direct: () -> T,
        bridge: () -> T,
    ): T {
        val directResult = runCatching { direct() }
        if (directResult.isSuccess) return directResult.getOrThrow()
        val directFailure = directResult.exceptionOrNull()
        val bridgeResult = runCatching { bridge() }
        if (bridgeResult.isSuccess) return bridgeResult.getOrThrow()
        val bridgeMessage = bridgeResult.exceptionOrNull()?.message.orEmpty()
        val directMessage = directFailure?.message.orEmpty().ifBlank { directFailure?.javaClass?.simpleName.orEmpty() }
        throw IllegalStateException("${session.platform.title} $label 暂不可用（$directMessage）；桥接：$bridgeMessage", bridgeResult.exceptionOrNull())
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


    // ===== QQ 音乐：官方网页接口（创建歌单 + 收藏歌单 +「我喜欢」+ 目录歌单）=====
    private fun qqCookieValue(cookie: String, name: String): String {
        for (part in cookie.split(';')) {
            val idx = part.indexOf('=')
            if (idx <= 0) continue
            if (part.substring(0, idx).trim().equals(name, ignoreCase = true)) {
                return part.substring(idx + 1).trim()
            }
        }
        return ""
    }

    private fun qqUin(cookie: String): String {
        val names = listOf("wxuin", "uin", "ptui_loginuin", "luin", "pt2gguin", "superuin", "p_uin", "musicid", "userid")
        for (name in names) {
            val raw = qqCookieValue(cookie, name).trim()
            if (raw.isBlank()) continue
            val digits = raw.removePrefix("o").filter(Char::isDigit).trimStart('0')
            if (digits.isNotBlank()) return digits
        }
        return ""
    }

    private fun qqCover(albumMid: String): String =
        if (albumMid.isBlank()) "" else "https://y.gtimg.cn/music/photo_new/T002R300x300M000$albumMid.jpg"

    private fun qqArtistNames(item: JSONObject): String {
        val singers = item.optJSONArray("singer") ?: item.optJSONArray("singers") ?: item.optJSONArray("ar")
        val joined = singers?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                firstText(obj, "name", "title").takeIf { it.isNotBlank() }
            }.joinToString("/")
        }.orEmpty()
        return joined.ifBlank { firstText(item, "singername", "singerName", "artist") }
    }

    private fun qqAssetQuery(uin: String, reqType: String, offset: Int, limit: Int): String {
        return listOf(
            "format" to "json", "inCharset" to "utf8", "outCharset" to "utf-8", "platform" to "yqq.json",
            "needNewCode" to "0", "loginUin" to uin, "hostUin" to "0", "notice" to "0", "g_tk" to "5381",
            "ct" to "20", "cid" to "205360956", "userid" to uin, "reqtype" to reqType,
            "sin" to offset.toString(), "ein" to (offset + limit - 1).toString(),
        ).joinToString("&") { (k, v) -> "$k=${enc(v)}" }
    }

    private fun qqPlaylists(session: MusicAccountSession): List<MusicAccountPlaylist> {
        val cookie = session.cookieFor("c.y.qq.com").ifBlank { session.allCookies() }
        val uin = qqUin(cookie)
        require(uin.isNotBlank()) { "QQ 登录 Cookie 中没有识别到 uin/wxuin，请重新登录或粘贴完整 Cookie" }
        val out = LinkedHashMap<String, MusicAccountPlaylist>()
        var lastFailure: Throwable? = null
        fun add(list: List<MusicAccountPlaylist>) { list.forEach { item -> if (item.id.isNotBlank() && !out.containsKey(item.id)) out[item.id] = item } }
        runCatching { qqFavoriteSummary(cookie, uin) }
            .onSuccess { it?.let { item -> add(listOf(item)) } }
            .onFailure { lastFailure = it }
        runCatching { qqCreatedPlaylists(cookie, uin) }
            .onSuccess { add(it) }.onFailure { lastFailure = it }
        runCatching { qqCollectedPlaylists(cookie, uin) }
            .onSuccess { add(it) }.onFailure { lastFailure = it }
        if (out.isEmpty()) {
            throw IllegalStateException(lastFailure?.message?.takeIf { it.isNotBlank() } ?: "QQ 音乐没有返回任何歌单")
        }
        return out.values.toList()
    }

    private fun qqCreatedPlaylists(cookie: String, uin: String): List<MusicAccountPlaylist> {
        // 注意：正确路径是 fcg_user_created_diss（没有 .fcg 后缀），带 .fcg 会 404。
        val url = "https://c.y.qq.com/rsc/fcgi-bin/fcg_user_created_diss?" +
            "hostuin=$uin&sin=0&size=100&format=json&inCharset=utf8&outCharset=utf-8&notice=0&platform=yqq.json&needNewCode=0"
        val json = requestJson(url, cookie, "https://y.qq.com/", QQ_DESKTOP_UA)
        val data = json.optJSONObject("data") ?: JSONObject()
        val dissArray = data.optJSONArray("disslist")
        val listArray = data.optJSONArray("list")
        if (dissArray == null && listArray == null) {
            error("QQ 创建歌单接口未返回 disslist（code=${json.optInt("code", 0)} ${firstText(json, "message", "msg")}）")
        }
        val out = ArrayList<MusicAccountPlaylist>()
        dissArray?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val dissId = item.optLong("dissid", 0L)
                val tid = item.optLong("tid", 0L)
                val dirId = item.optLong("dirid", 0L)
                val id = when {
                    dissId > 0L -> dissId.toString()
                    tid > 0L -> tid.toString()
                    dirId > 0L -> "profile:dir:$dirId"
                    else -> firstText(item, "dissid", "tid", "id")
                }
                val name = firstText(item, "diss_name", "dissname", "title", "name")
                if (id.isBlank() || name.isBlank()) continue
                out.add(MusicAccountPlaylist(
                    platformId = "qq", id = id, name = name,
                    coverUrl = normalizeAvatarUrl(firstText(item, "diss_cover", "cover", "imgurl")),
                    trackCount = item.optInt("song_cnt", item.optInt("song_count", item.optInt("song_num", item.optInt("songnum", 0)))),
                    playCount = item.optLong("listen_num", item.optLong("visitnum", 0L)),
                    description = firstText(item, "diss_desc", "desc", "introduction"),
                ))
            }
        }
        listArray?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = firstText(item, "dissid", "diss_id", "id")
                val name = firstText(item, "dissname", "diss_name", "name")
                if (id.isBlank() || name.isBlank()) continue
                out.add(MusicAccountPlaylist(
                    platformId = "qq", id = id, name = name,
                    coverUrl = normalizeAvatarUrl(firstText(item, "imgurl", "cover", "logo")),
                    trackCount = item.optInt("song_count", item.optInt("song_num", item.optInt("songnum", 0))),
                    playCount = item.optLong("listen_num", item.optLong("listennum", 0L)),
                    description = firstText(item, "introduction", "desc"),
                ))
            }
        }
        return out
    }

    private fun qqFavoriteSummary(cookie: String, uin: String): MusicAccountPlaylist? {
        val url = "https://c.y.qq.com/fav/fcgi-bin/fcg_get_profile_order_asset.fcg?" + qqAssetQuery(uin, "1", 0, 1)
        val json = requestJson(url, cookie, "https://y.qq.com/", QQ_DESKTOP_UA)
        val data = json.optJSONObject("data") ?: return null
        val total = data.optInt("totalsong", 0)
        val songs = data.optJSONArray("songlist")
        val first = songs?.optJSONObject(0)?.let { it.optJSONObject("data") ?: it.optJSONObject("song") ?: it }
        if (total <= 0 && (songs == null || songs.length() == 0)) return null
        val albumMid = first?.let { firstText(it, "albummid", "albumMid") }.orEmpty()
        return MusicAccountPlaylist(
            platformId = "qq", id = "profile:favorites", name = "我喜欢的歌曲",
            coverUrl = qqCover(albumMid), trackCount = total, playCount = 0L, description = "QQ 音乐「我喜欢」",
        )
    }

    private fun qqCollectedPlaylists(cookie: String, uin: String): List<MusicAccountPlaylist> {
        val url = "https://c.y.qq.com/fav/fcgi-bin/fcg_get_profile_order_asset.fcg?" + qqAssetQuery(uin, "3", 0, 100)
        val json = requestJson(url, cookie, "https://y.qq.com/", QQ_DESKTOP_UA)
        if (json.optInt("code", 0) != 0) return emptyList()
        val arr = json.optJSONObject("data")?.optJSONArray("cdlist") ?: return emptyList()
        val out = ArrayList<MusicAccountPlaylist>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = firstText(item, "dissid", "disstid", "id")
            val name = firstText(item, "dissname", "name")
            if (id.isBlank() || name.isBlank()) continue
            out.add(MusicAccountPlaylist(
                platformId = "qq", id = id, name = name,
                coverUrl = normalizeAvatarUrl(firstText(item, "logo", "cover")),
                trackCount = item.optInt("songnum", item.optInt("song_num", 0)),
                playCount = item.optLong("listennum", item.optLong("listen_num", 0L)),
                description = firstText(item, "desc", "description"),
            ))
        }
        return out
    }

    private fun qqTrackFromObject(item: JSONObject): MusicAccountTrack? {
        val id = firstText(item, "songmid", "mid", "songMid")
        val fallbackId = firstText(item, "songid", "id")
        val title = firstText(item, "songname", "name", "title")
        if (title.isBlank()) return null
        val albumObj = item.optJSONObject("album") ?: item.optJSONObject("al")
        val albumMid = firstText(item, "albummid", "albumMid").ifBlank { firstText(albumObj ?: JSONObject(), "mid", "albumMid") }
        val album = firstText(item, "albumname", "albumName").ifBlank { firstText(albumObj ?: JSONObject(), "name", "title") }
        val rawDuration = item.optLong("interval", item.optLong("duration", 0L))
        val durationMs = when {
            rawDuration <= 0L -> 0L
            rawDuration < 10_000L -> rawDuration * 1000L
            else -> rawDuration
        }
        return MusicAccountTrack(
            platformId = "qq", id = id.ifBlank { fallbackId }, title = title, artist = qqArtistNames(item),
            album = album, durationMs = durationMs, coverUrl = qqCover(albumMid),
        )
    }

    private fun qqFavoriteTracks(cookie: String, uin: String): List<MusicAccountTrack> {
        val out = ArrayList<MusicAccountTrack>()
        val limit = 100
        var start = 0
        for (page in 0 until 30) {
            val json = requestJson(
                "https://c.y.qq.com/fav/fcgi-bin/fcg_get_profile_order_asset.fcg?" + qqAssetQuery(uin, "1", start, limit),
                cookie, "https://y.qq.com/", QQ_DESKTOP_UA,
            )
            val data = json.optJSONObject("data") ?: break
            val arr = data.optJSONArray("songlist") ?: break
            if (arr.length() == 0) break
            for (i in 0 until arr.length()) {
                val holder = arr.optJSONObject(i) ?: continue
                val song = holder.optJSONObject("data") ?: holder.optJSONObject("song") ?: holder
                qqTrackFromObject(song)?.let(out::add)
            }
            val total = data.optInt("totalsong", 0)
            start += arr.length()
            if (start >= total || arr.length() < limit) break
        }
        if (out.isEmpty()) error("QQ「我喜欢」没有返回歌曲")
        return out.distinctBy { it.id }
    }

    private fun qqDirTracks(cookie: String, uin: String, dirId: String): List<MusicAccountTrack> {
        val url = "http://s.plcloud.music.qq.com/fcgi-bin/fcg_musiclist_getinfo.fcg?" +
            "uin=$uin&dirid=${enc(dirId)}&new=0&dirinfo=1&miniportal=1&fromDir2Diss=1&mobile=1&from=0&to=500&format=json&g_tk=5381"
        val json = requestJson(url, cookie, "https://y.qq.com/w/myalbum.html", QQ_IPHONE_UA)
        val arr = json.optJSONArray("SongList") ?: json.optJSONArray("songlist") ?: error("QQ 目录歌单没有返回 SongList")
        val out = ArrayList<MusicAccountTrack>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val packed = item.optString("data").takeIf { it.contains("|") }
            if (packed != null) {
                val parts = packed.split("|")
                fun part(index: Int): String = parts.getOrNull(index)?.trim().orEmpty()
                val mid = part(0)
                val title = part(1)
                if (mid.isNotBlank() && title.isNotBlank()) {
                    val albumMid = part(4)
                    val seconds = part(7).toLongOrNull() ?: 0L
                    out.add(MusicAccountTrack("qq", mid, title, part(3), part(5), if (seconds > 0) seconds * 1000L else 0L, qqCover(albumMid)))
                    continue
                }
            }
            val mid = firstText(item, "songmid", "mid")
            val title = firstText(item, "songname", "name")
            if (mid.isBlank() || title.isBlank()) continue
            val albumMid = firstText(item, "albummid", "albumMid")
            val seconds = item.optLong("playtime", item.optLong("interval", 0L))
            out.add(MusicAccountTrack("qq", mid, title, firstText(item, "singername", "singer"), firstText(item, "albumname", "album"), if (seconds > 0) seconds * 1000L else 0L, qqCover(albumMid)))
        }
        return out.distinctBy { it.id }
    }

    private fun qqTracks(session: MusicAccountSession, playlist: MusicAccountPlaylist): List<MusicAccountTrack> {
        val cookie = session.cookieFor("c.y.qq.com").ifBlank { session.allCookies() }
        val uin = qqUin(cookie)
        when {
            playlist.id == "profile:favorites" -> {
                require(uin.isNotBlank()) { "QQ 登录 Cookie 中没有识别到 uin/wxuin" }
                return qqFavoriteTracks(cookie, uin)
            }
            playlist.id.startsWith("profile:dir:") -> {
                require(uin.isNotBlank()) { "QQ 登录 Cookie 中没有识别到 uin/wxuin" }
                return qqDirTracks(cookie, uin, playlist.id.removePrefix("profile:dir:"))
            }
        }
        val params = listOf(
            "type" to "1", "json" to "1", "utf8" to "1", "onlysong" to "0", "disstid" to playlist.id,
            "format" to "json", "g_tk" to "5381", "loginUin" to "0", "hostUin" to "0", "inCharset" to "utf8",
            "outCharset" to "utf-8", "notice" to "0", "platform" to "yqq", "needNewCode" to "0",
        ).joinToString("&") { (k, v) -> "$k=${enc(v)}" }
        val endpoints = listOf(
            "https://i.y.qq.com/qzone-music/fcg-bin/fcg_ucc_getcdinfo_byids_cp.fcg?$params",
            "https://c.y.qq.com/qzone/fcg-bin/fcg_ucc_getcdinfo_byids_cp.fcg?$params",
        )
        var lastFailure: Throwable? = null
        for (endpoint in endpoints) {
            try {
                val json = requestJson(endpoint, cookie, "https://y.qq.com/", QQ_DESKTOP_UA)
                val firstPlaylist = json.optJSONArray("cdlist")?.optJSONObject(0)
                    ?: json.optJSONObject("data")?.optJSONArray("cdlist")?.optJSONObject(0)
                    ?: error("QQ 歌单详情没有返回 cdlist")
                val songs = firstPlaylist.optJSONArray("songlist") ?: firstPlaylist.optJSONArray("song")
                    ?: error("QQ 歌单详情没有歌曲列表")
                val out = ArrayList<MusicAccountTrack>()
                for (i in 0 until songs.length()) {
                    val item = songs.optJSONObject(i) ?: continue
                    qqTrackFromObject(item)?.let(out::add)
                }
                return out.distinctBy { it.id }
            } catch (t: Throwable) { lastFailure = t }
        }
        throw IllegalStateException(lastFailure?.message ?: "QQ 歌单详情获取失败", lastFailure)
    }

    // ===== 酷狗音乐：网页个人歌单 + 公开/云歌单歌曲 =====
    private fun kugouCookieValue(cookie: String, name: String): String {
        for (part in cookie.split(';')) {
            val idx = part.indexOf('=')
            if (idx <= 0) continue
            if (part.substring(0, idx).trim().equals(name, ignoreCase = true)) return part.substring(idx + 1).trim()
        }
        return ""
    }

    private fun kugouUserId(cookie: String): String {
        val raw = listOf("userid", "KugooID", "kugouid")
            .firstNotNullOfOrNull { kugouCookieValue(cookie, it).takeIf { v -> v.any(Char::isDigit) } }.orEmpty()
        val digits = raw.filter(Char::isDigit).trimStart('0')
        return if (digits.isBlank()) "0" else digits
    }

    private fun kugouProfile(session: MusicAccountSession): MusicAccountProfile {
        val cookie = session.cookieFor("m.kugou.com").ifBlank { session.allCookies() }
        val uid = kugouUserId(cookie)
        require(uid.isNotBlank() && uid != "0") { "酷狗登录 Cookie 中没有识别到 userid" }
        val json = requestJson("https://m.kugou.com/plist/index/$uid?json=true&page=1&pagesize=1", cookie, "https://m.kugou.com/", KUGOU_MOBILE_UA)
        val first = json.optJSONObject("plist")?.optJSONObject("list")?.optJSONArray("info")?.optJSONObject(0)
            ?: json.optJSONObject("data")?.optJSONArray("info")?.optJSONObject(0)
        val ownerId = firstText(first ?: JSONObject(), "suid", "list_create_userid", "userid")
        val isOwn = ownerId.isNotBlank() && ownerId == uid
        val nickname = if (isOwn) firstText(first ?: JSONObject(), "nickname", "username", "list_create_username") else ""
        return MusicAccountProfile(
            platform = MusicAccountPlatform.KUGOU, userId = uid, nickname = nickname,
            avatarUrl = if (isOwn) normalizeAvatarUrl(firstText(first ?: JSONObject(), "user_avatar", "userpic", "create_user_pic", "avatar")) else "",
            vip = false, vipLabel = "", fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun kugouPlaylists(session: MusicAccountSession): List<MusicAccountPlaylist> {
        val cookie = session.cookieFor("m.kugou.com").ifBlank { session.allCookies() }
        val uid = kugouUserId(cookie)
        require(uid.isNotBlank() && uid != "0") { "酷狗登录 Cookie 中没有识别到 userid，请重新登录或粘贴完整 Cookie" }
        val json = requestJson("https://m.kugou.com/plist/index/$uid?json=true&page=1&pagesize=100", cookie, "https://m.kugou.com/", KUGOU_MOBILE_UA)
        val out = LinkedHashMap<String, MusicAccountPlaylist>()
        fun add(item: MusicAccountPlaylist) { if (item.id.isNotBlank() && !out.containsKey(item.id)) out[item.id] = item }
        fun parseArray(arr: JSONArray?, cloud: Boolean) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val listId = firstText(item, "listid", "list_id")
                val specialId = item.optLong("specialid", item.optLong("special_id", 0L)).takeIf { it > 0L }?.toString().orEmpty()
                val globalSpecial = firstText(item, "global_specialid", "global_collection_id")
                val id = when {
                    listId.isNotBlank() && listId != "0" -> "cloudlist:$listId"
                    specialId.isNotBlank() -> specialId
                    globalSpecial.isNotBlank() -> globalSpecial
                    else -> firstText(item, "id")
                }
                val name = firstText(item, "specialname", "name", "title", "listname")
                if (id.isBlank() || name.isBlank()) continue
                val cover = firstText(item, "imgurl", "pic", "cover").replace("{size}", "240")
                val count = firstText(item, "songcount", "count", "song_count").toIntOrNull() ?: item.optInt("songcount", 0)
                val play = item.optLong("playcount", item.optLong("play_count", 0L))
                add(MusicAccountPlaylist("kugou", id, name, normalizeAvatarUrl(cover), count, play, firstText(item, "intro", "description", "desc")))
            }
        }
        val plist = json.optJSONObject("plist")?.optJSONObject("list")
        parseArray(plist?.optJSONArray("info"), false)
        val data = json.optJSONObject("data")
        parseArray(data?.optJSONArray("info"), true)
        parseArray(data?.optJSONArray("list"), false)
        parseArray(json.optJSONArray("info"), false)
        if (out.isEmpty()) error("酷狗账号页没有返回歌单（可能需要重新登录）")
        return out.values.toList()
    }

    private fun kugouTrackFromItem(item: JSONObject): MusicAccountTrack? {
        val hash = firstText(item, "hash", "FileHash", "filehash")
        if (hash.isBlank()) return null
        val fileName = firstText(item, "filename", "FileName", "name")
        val singerArray = item.optJSONArray("singerinfo") ?: item.optJSONArray("singer") ?: item.optJSONArray("singers")
        var artist = singerArray?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val s = arr.optJSONObject(i) ?: return@mapNotNull null
                firstText(s, "name", "title").takeIf { it.isNotBlank() }
            }.joinToString("/")
        }.orEmpty().ifBlank { firstText(item, "singername", "singerName", "author") }
        var title = firstText(item, "songname", "song_name")
        if (title.isBlank()) title = firstText(item, "name")
        if (title.isBlank()) title = fileName
        if (artist.isBlank()) {
            val sep = fileName.indexOf(" - ")
            if (sep > 0) {
                artist = fileName.substring(0, sep).trim()
                if (firstText(item, "songname", "song_name").isBlank()) title = fileName.substring(sep + 3).trim()
            }
        }
        if (title.isBlank()) return null
        val albumObj = item.optJSONObject("albuminfo") ?: item.optJSONObject("album")
        val album = firstText(item, "album_name", "albumname").ifBlank { firstText(albumObj ?: JSONObject(), "name", "title") }
        val rawDuration = item.optLong("timelen", item.optLong("duration", 0L))
        val durationMs = when {
            rawDuration <= 0L -> 0L
            rawDuration < 10_000L -> rawDuration * 1000L
            else -> rawDuration
        }
        val trans = item.optJSONObject("trans_param")
        val cover = firstText(item, "cover", "imgurl", "album_cover").ifBlank {
            firstText(trans ?: JSONObject(), "union_cover", "album_cover")
        }.replace("{size}", "240")
        return MusicAccountTrack("kugou", hash, title, artist, album, durationMs, normalizeAvatarUrl(cover))
    }

    private fun kugouTracks(session: MusicAccountSession, playlist: MusicAccountPlaylist): List<MusicAccountTrack> {
        val cookie = session.cookieFor("gateway.kugou.com").ifBlank { session.allCookies() }
        if (playlist.id.startsWith("cloudlist:")) return kugouCloudTracks(cookie, playlist.id.removePrefix("cloudlist:"))
        val id = playlist.id.trim()
        if (id.matches(Regex("^[1-9][0-9]*$"))) {
            return try {
                kugouSpecialTracksMobile(id)
            } catch (primary: Throwable) {
                runCatching { kugouSpecialTracksGateway(id, "") }.getOrElse { fallback ->
                    throw IllegalStateException("酷狗歌单详情获取失败（${primary.message.orEmpty()}；${fallback.message.orEmpty()}）", fallback)
                }
            }
        }
        if (id.startsWith("collection_") || id.startsWith("gcid_")) {
            return kugouSpecialTracksGateway("", id)
        }
        throw IllegalArgumentException("无法识别的酷狗歌单 ID：${playlist.id}")
    }

    private fun kugouSpecialTracksMobile(specialId: String): List<MusicAccountTrack> {
        val out = ArrayList<MusicAccountTrack>()
        var total = Int.MAX_VALUE
        for (page in 1..30) {
            // mobilecdn 只支持 HTTP，且公开歌单无需账号 Cookie：这里绝不能附带登录态。
            val json = requestJson(
                "http://mobilecdn.kugou.com/api/v3/special/song?specialid=$specialId&page=$page&pagesize=100&version=9108",
                "", "http://m.kugou.com/", KUGOU_MOBILE_UA,
            )
            val data = json.optJSONObject("data") ?: error("酷狗歌单接口返回缺少 data")
            val info = data.optJSONArray("info") ?: error("酷狗歌单接口返回缺少 info")
            total = data.optInt("total", total)
            for (i in 0 until info.length()) {
                val item = info.optJSONObject(i) ?: continue
                kugouTrackFromItem(item)?.let(out::add)
            }
            if (info.length() < 100 || out.size >= total) break
        }
        if (out.isEmpty()) error("酷狗歌单没有返回歌曲")
        return out.distinctBy { it.id }
    }

    private fun kugouSignedUrl(base: String, params: Map<String, String>, body: String): String {
        val source = params.toSortedMap().entries.joinToString("") { "${it.key}=${it.value}" }
        val signature = md5Hex(KUGOU_LITE_SIGN + source + body + KUGOU_LITE_SIGN)
        val query = params.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
        return "$base?$query&signature=$signature"
    }

    private fun kugouGatewayHeaders(mid: String, dfid: String, clientTime: String, router: String): Map<String, String> = mapOf(
        "x-router" to router, "dfid" to dfid, "clienttime" to clientTime, "mid" to mid,
        "kg-rc" to "1", "kg-thash" to "5d816a0", "kg-rec" to "1", "kg-rf" to "B9EDA08A64250DEFFBCADDEE00F8F25F",
    )

    private fun kugouSpecialTracksGateway(specialId: String, collectionId: String): List<MusicAccountTrack> {
        val out = ArrayList<MusicAccountTrack>()
        var total = Int.MAX_VALUE
        for (page in 0..29) {
            val clientTime = (System.currentTimeMillis() / 1000L).toString()
            val params = linkedMapOf(
                "appid" to KUGOU_LITE_APPID, "clientver" to KUGOU_LITE_VER, "clienttime" to clientTime,
                "userid" to "0", "mid" to "-", "dfid" to "-", "uuid" to "-",
                "type" to "1", "mode" to "1", "plat" to "1", "area_code" to "1",
                "pagesize" to "100", "begin_idx" to (page * 100).toString(),
            )
            if (collectionId.isNotBlank()) params["global_collection_id"] = collectionId else params["specialid"] = specialId
            val url = kugouSignedUrl("https://gateway.kugou.com/pubsongs/v2/get_other_list_file_nofilt", params, "")
            val json = requestJson(url, "", "https://www.kugou.com/", KUGOU_DESKTOP_UA, headers = mapOf("x-router" to "pubsongs.kugou.com"))
            if (json.optInt("error_code", 0) != 0) error("酷狗签名接口错误 ${json.optInt("error_code", 0)} ${json.optString("errmsg")}")
            val data = json.optJSONObject("data") ?: error("酷狗签名接口缺少 data")
            val info = data.optJSONArray("info") ?: data.optJSONArray("songs") ?: error("酷狗签名接口缺少歌曲")
            total = data.optInt("count", total)
            for (i in 0 until info.length()) {
                val item = info.optJSONObject(i) ?: continue
                kugouTrackFromItem(item)?.let(out::add)
            }
            if (info.length() < 100 || out.size >= total) break
        }
        if (out.isEmpty()) error("酷狗签名接口没有返回歌曲")
        return out.distinctBy { it.id }
    }

    private fun kugouCloudTracks(cookie: String, listId: String): List<MusicAccountTrack> {
        val uid = kugouUserId(cookie)
        val token = kugouCookieValue(cookie, "token")
        val mid = kugouCookieValue(cookie, "kugou_api_mid").ifBlank { kugouCookieValue(cookie, "mid").ifBlank { "-" } }
        val dfid = kugouCookieValue(cookie, "dfid").ifBlank { "-" }
        require(uid.isNotBlank() && uid != "0" && token.isNotBlank() && mid != "-") {
            "酷狗云歌单需要 App 登录凭证（userid / token / KUGOU_API_MID），当前网页登录只含部分凭证；可改用酷狗收藏的普通歌单或配置桥接"
        }
        val out = ArrayList<MusicAccountTrack>()
        var total = Int.MAX_VALUE
        for (page in 1..30) {
            val clientTime = (System.currentTimeMillis() / 1000L).toString()
            val params = linkedMapOf(
                "dfid" to dfid, "mid" to mid, "uuid" to "-", "appid" to KUGOU_LITE_APPID,
                "clientver" to KUGOU_LITE_VER, "clienttime" to clientTime, "token" to token, "userid" to uid,
            )
            val body = JSONObject().apply {
                put("listid", listId); put("userid", uid); put("area_code", 1); put("show_relate_goods", 1)
                put("pagesize", 100); put("allplatform", 1); put("show_cover", 1); put("type", 0)
                put("token", token); put("page", page)
            }.toString()
            val url = kugouSignedUrl("https://gateway.kugou.com/v4/get_list_all_file", params, body)
            val headers = kugouGatewayHeaders(mid, dfid, clientTime, "cloudlist.service.kugou.com")
            val json = requestJson(url, cookie, "https://www.kugou.com/", KUGOU_DESKTOP_UA, method = "POST", body = body, headers = headers)
            if (json.optInt("status", 0) != 1 || json.optInt("error_code", 0) != 0 || json.optInt("errcode", 0) != 0) {
                error("酷狗云歌单接口错误 status=${json.optInt("status")} error_code=${json.optInt("error_code")} errcode=${json.optInt("errcode")}")
            }
            val data = json.optJSONObject("data") ?: error("酷狗云歌单缺少 data")
            val info = data.optJSONArray("info") ?: data.optJSONArray("songs") ?: error("酷狗云歌单缺少歌曲")
            total = data.optString("count").toIntOrNull() ?: total
            for (i in 0 until info.length()) {
                val item = info.optJSONObject(i) ?: continue
                kugouTrackFromItem(item)?.let(out::add)
            }
            if (info.length() < 100 || out.size >= total) break
        }
        if (out.isEmpty()) error("酷狗云歌单没有返回歌曲")
        return out.distinctBy { it.id }
    }

    // ===== 汽水音乐：Luna PC 接口（/luna/pc/me、user/playlist、playlist/detail）=====
    private fun qishuiQuery(extra: Map<String, String>): String {
        val now = System.currentTimeMillis()
        val params = linkedMapOf(
            "aid" to "386088", "app_name" to "luna_pc", "region" to "cn", "geo_region" to "cn", "os_region" to "cn",
            "sim_region" to "", "device_id" to now.toString(), "cdid" to "", "iid" to (now + 1).toString(),
            "version_name" to "3.3.0", "version_code" to "30030000", "channel" to "official", "build_mode" to "master",
            "network_carrier" to "", "ac" to "wifi", "tz_name" to "Asia/Shanghai", "resolution" to "",
            "device_platform" to "windows", "device_type" to "Windows", "os_version" to "Windows 11", "fp" to now.toString(),
        )
        params.putAll(extra)
        return params.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
    }

    private fun qishuiGet(session: MusicAccountSession, path: String, extra: Map<String, String> = emptyMap()): JSONObject {
        val json = requestJson(
            "https://api.qishui.com/luna/pc/$path?${qishuiQuery(extra)}",
            session.allCookies(), "https://www.qishui.com/", QISHUI_UA,
            headers = mapOf(
                "x-luna-background-type" to "foreground", "x-luna-is-background-req" to "0", "x-luna-is-local-user" to "1",
                "Accept" to "application/json, text/plain, */*",
            ),
        )
        val code = json.optInt("status_code", 0)
        if (code != 0) {
            val msg = firstText(json.optJSONObject("status_info") ?: JSONObject(), "status_msg").ifBlank { "汽水音乐接口错误（$code）" }
            error(msg)
        }
        return json
    }

    private fun qishuiMe(session: MusicAccountSession): JSONObject =
        qishuiGet(session, "me").optJSONObject("my_info") ?: error("汽水音乐账号接口未返回 my_info")

    private fun qishuiImageUrl(image: JSONObject?): String {
        if (image == null) return ""
        val urls = image.optJSONArray("urls")
        if (urls != null) {
            for (i in 0 until urls.length()) {
                val url = urls.optString(i).trim()
                if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("//")) return normalizeAvatarUrl(url)
            }
        }
        val prefix = image.optString("template_prefix").trim()
        val uri = image.optString("uri").trim()
        if (uri.startsWith("http")) return normalizeAvatarUrl(uri)
        if (prefix.isNotBlank() && uri.isNotBlank()) return normalizeAvatarUrl(prefix.trimEnd('/') + "/" + uri.trimStart('/'))
        return ""
    }

    private fun qishuiProfile(session: MusicAccountSession): MusicAccountProfile {
        val me = qishuiMe(session)
        val id = firstText(me, "id", "user_id", "uid")
        val nickname = firstText(me, "nickname", "public_name", "name")
        val avatar = qishuiImageUrl(me.optJSONObject("larger_avatar_url") ?: me.optJSONObject("avatar_url") ?: me.optJSONObject("avatar_thumb") ?: me.optJSONObject("avatar"))
        val vipInfo = me.optJSONObject("vip_info") ?: me.optJSONObject("vip")
        val vip = me.optBoolean("is_vip", false) || me.optBoolean("vip", false) ||
            (vipInfo != null && (vipInfo.optBoolean("is_vip", false) || vipInfo.optInt("status", 0) > 0 || vipInfo.optInt("vip_type", 0) > 0))
        if (id.isBlank() && nickname.isBlank() && avatar.isBlank()) error("汽水音乐账号资料为空")
        return MusicAccountProfile(
            platform = MusicAccountPlatform.QISHUI, userId = id, nickname = nickname, avatarUrl = avatar,
            vip = vip, vipLabel = if (vip) "汽水会员" else "", fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun qishuiPlaylists(session: MusicAccountSession): List<MusicAccountPlaylist> {
        val me = qishuiMe(session)
        val userId = firstText(me, "id", "user_id", "uid")
        require(userId.isNotBlank()) { "汽水音乐账号接口未返回用户 ID" }
        val out = LinkedHashMap<String, MusicAccountPlaylist>()
        var cursor = ""
        for (page in 0 until 10) {
            val json = qishuiGet(session, "user/playlist", linkedMapOf("user_id" to userId, "cursor" to cursor, "count" to "100"))
            val arr = json.optJSONArray("playlists") ?: json.optJSONObject("data")?.optJSONArray("playlists") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = firstText(item, "id", "playlist_id")
                val name = firstText(item, "title", "public_title", "name")
                if (id.isBlank() || name.isBlank()) continue
                val count = item.optInt("count_tracks", item.optJSONObject("resource_cnt")?.optInt("track_cnt", 0) ?: 0)
                val play = item.optLong("play_count", item.optJSONObject("stats")?.optLong("count_played", 0L) ?: 0L)
                if (!out.containsKey(id)) {
                    out[id] = MusicAccountPlaylist("qishui", id, name, qishuiImageUrl(item.optJSONObject("url_cover") ?: item.optJSONObject("cover")), count, play, firstText(item, "desc", "description"))
                }
            }
            val next = json.optString("next_cursor").trim()
            val hasMore = json.optBoolean("has_more", false)
            if (next.isBlank() || next == cursor) break
            if (!hasMore && arr.length() < 100) break
            cursor = next
        }
        if (out.isEmpty()) error("汽水音乐没有返回歌单")
        return out.values.toList()
    }

    private fun qishuiTracks(session: MusicAccountSession, playlist: MusicAccountPlaylist): List<MusicAccountTrack> {
        val out = ArrayList<MusicAccountTrack>()
        var cursor = ""
        for (page in 0 until 10) {
            val json = qishuiGet(session, "playlist/detail", linkedMapOf("playlist_id" to playlist.id, "cursor" to cursor, "count" to "100"))
            val arr = json.optJSONArray("media_resources") ?: json.optJSONObject("data")?.optJSONArray("media_resources") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val res = arr.optJSONObject(i) ?: continue
                if (firstText(res, "type") != "track") continue
                val track = res.optJSONObject("entity")?.optJSONObject("track_wrapper")?.optJSONObject("track") ?: continue
                val id = firstText(track, "id")
                val title = firstText(track, "name", "title")
                if (id.isBlank() || title.isBlank()) continue
                val artists = track.optJSONArray("artists")
                val artist = artists?.let { a ->
                    (0 until a.length()).mapNotNull { j -> firstText(a.optJSONObject(j) ?: JSONObject(), "name") }
                        .filter { it.isNotBlank() }.joinToString("/")
                }.orEmpty()
                val album = track.optJSONObject("album")
                val rawDuration = track.optLong("duration", 0L)
                val durationMs = when {
                    rawDuration <= 0L -> 0L
                    rawDuration < 10_000L -> rawDuration * 1000L
                    else -> rawDuration
                }
                out.add(MusicAccountTrack(
                    "qishui", id, title, artist, firstText(album ?: JSONObject(), "name"),
                    durationMs, qishuiImageUrl(album?.optJSONObject("url_cover") ?: album?.optJSONObject("cover")),
                ))
            }
            val next = json.optString("next_cursor").trim()
            if (next.isBlank() || next == cursor || arr.length() == 0) break
            cursor = next
        }
        if (out.isEmpty()) error("汽水音乐歌单没有返回歌曲")
        return out.distinctBy { it.id }
    }

    private fun md5Hex(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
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

    private fun requestJson(
        url: String,
        cookie: String,
        referer: String,
        userAgent: String = DEFAULT_HTTP_UA,
        method: String = "GET",
        body: String? = null,
        headers: Map<String, String> = emptyMap(),
    ): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT
        connection.readTimeout = READ_TIMEOUT
        // Never forward account cookies through an HTTP redirect to a different host.
        connection.instanceFollowRedirects = false
        connection.requestMethod = method
        connection.setRequestProperty("User-Agent", userAgent)
        connection.setRequestProperty("Accept", "application/json, text/plain, */*")
        connection.setRequestProperty("Referer", referer)
        if (cookie.isNotBlank()) connection.setRequestProperty("Cookie", cookie)
        connection.setRequestProperty("Connection", "keep-alive")
        headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        val text = try {
            if (body != null) connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
            raw
        } finally { connection.disconnect() }
        val cleaned = text.trim().removePrefix("\uFEFF").let { raw ->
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
