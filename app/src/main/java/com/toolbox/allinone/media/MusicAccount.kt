package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** R102：平台账号与歌单（music_account_*）纯规则：错误文案映射、Cookie 输入解析、登录方式与验证状态。 */
data class MusicAccountMethod(
    val id: String,
    val label: String,
    val hint: String,
    val supported: Boolean,
)

data class CookieParseResult(
    val cookiesByHost: Map<String, String> = emptyMap(),
    val error: String? = null,
) {
    val ok: Boolean get() = error == null && cookiesByHost.isNotEmpty()
}

data class MusicAccountVerifyState(
    val platformId: String,
    val status: String,
    val checkedAt: Long = 0L,
    val detail: String = "",
)

object MusicAccountRules {
    const val METHOD_WEB_ID = "web"
    const val METHOD_COOKIE_ID = "cookie"
    const val METHOD_APP_ID = "app"
    const val METHOD_LITE_ID = "lite"
    const val METHOD_QQ_ID = "qq"
    const val METHOD_WECHAT_ID = "wechat"

    fun errorMessage(raw: String?): String {
        val text = raw.orEmpty().trim()
        val lower = text.lowercase()
        return when {
            text.isBlank() -> MusicAccountText.ERROR_LOGIN
            lower.contains("设备") || lower.contains("device limit") -> MusicAccountText.ERROR_DEVICE_LIMIT
            lower.contains("频繁") || lower.contains("rate") || lower.contains("429") -> MusicAccountText.ERROR_RATE
            lower.contains("拦截") || lower.contains("blocked") || lower.contains("403") -> MusicAccountText.ERROR_QR_BLOCKED
            lower.contains("过期") || lower.contains("expired") -> MusicAccountText.ERROR_EXPIRED
            lower.contains("安全验证") || lower.contains("verify required") || lower.contains("captcha") -> MusicAccountText.ERROR_VERIFY_REQUIRED
            lower.contains("受限") || lower.contains("restricted") -> MusicAccountText.ERROR_RESTRICTED
            lower.contains("keystore") || lower.contains("storage") || lower.contains("安全保存") || lower.contains("加密") -> MusicAccountText.ERROR_STORAGE
            lower.contains("cookie") && (lower.contains("没有") || lower.contains("no cookie")) -> MusicAccountText.ERROR_NO_COOKIE
            lower.contains("尚未获取") || lower.contains("no cookie") -> MusicAccountText.ERROR_NO_COOKIE
            lower.contains("登录态") || lower.contains("没有登录") || lower.contains("no session") || lower.contains("尚未登录") -> MusicAccountText.ERROR_NO_SESSION
            lower.contains("不支持") || lower.contains("unsupported") -> MusicAccountText.ERROR_UNSUPPORTED
            lower.contains("歌单") || lower.contains("playlist") -> MusicAccountText.ERROR_PLAYLIST
            lower.contains("验证码不正确") || lower.contains("code wrong") -> MusicAccountText.ERROR_CODE_WRONG
            lower.contains("验证码发送失败") || lower.contains("code send") -> MusicAccountText.ERROR_CODE_SEND
            lower.contains("尚未收到短信") || lower.contains("sms pending") -> MusicAccountText.ERROR_UP_SMS_PENDING
            lower.contains("验证已过期") || lower.contains("verify expired") -> MusicAccountText.ERROR_VERIFY_EXPIRED
            lower.contains("失效") || lower.contains("invalid") -> MusicAccountText.ERROR_INVALID
            else -> MusicAccountText.ERROR_LOGIN
        }
    }

    fun errorMessage(error: Throwable?): String = errorMessage(error?.message)

    fun methods(platform: MusicAccountPlatform): List<MusicAccountMethod> {
        val all = listOf(
            MusicAccountMethod(METHOD_WEB_ID, MusicAccountText.METHOD_WEB, MusicAccountText.WEB_DESKTOP + " / " + MusicAccountText.WEB_MOBILE, true),
            MusicAccountMethod(METHOD_COOKIE_ID, MusicAccountText.METHOD_COOKIE, MusicAccountText.COOKIE_HINT, true),
            MusicAccountMethod(METHOD_APP_ID, MusicAccountText.METHOD_APP, MusicAccountText.QR_HINT_APP, false),
            MusicAccountMethod(METHOD_LITE_ID, MusicAccountText.METHOD_LITE, MusicAccountText.QR_HINT_LITE, false),
            MusicAccountMethod(METHOD_QQ_ID, MusicAccountText.METHOD_QQ, MusicAccountText.QR_HINT_QQ, false),
            MusicAccountMethod(METHOD_WECHAT_ID, MusicAccountText.METHOD_WECHAT, MusicAccountText.QR_HINT_WECHAT, false),
        )
        return when (platform) {
            MusicAccountPlatform.QQ -> all
            MusicAccountPlatform.QISHUI -> all
            else -> all.filter { it.id == METHOD_WEB_ID || it.id == METHOD_COOKIE_ID }
        }
    }

    fun supportedMethods(platform: MusicAccountPlatform): List<MusicAccountMethod> =
        methods(platform).filter { it.supported }

    fun methodLabel(id: String): String = when (id) {
        METHOD_APP_ID -> MusicAccountText.METHOD_APP
        METHOD_LITE_ID -> MusicAccountText.METHOD_LITE
        METHOD_QQ_ID -> MusicAccountText.METHOD_QQ
        METHOD_WECHAT_ID -> MusicAccountText.METHOD_WECHAT
        METHOD_COOKIE_ID -> MusicAccountText.METHOD_COOKIE
        else -> MusicAccountText.METHOD_WEB
    }

    fun qrHint(methodId: String): String = when (methodId) {
        METHOD_APP_ID -> MusicAccountText.QR_HINT_APP
        METHOD_LITE_ID -> MusicAccountText.QR_HINT_LITE
        METHOD_QQ_ID -> MusicAccountText.QR_HINT_QQ
        METHOD_WECHAT_ID -> MusicAccountText.QR_HINT_WECHAT
        METHOD_COOKIE_ID -> MusicAccountText.COOKIE_HINT
        else -> MusicAccountText.WEB_WAITING
    }

    fun qrStateText(code: Int): String = when (code) {
        1 -> MusicAccountText.QR_LOADING
        2 -> MusicAccountText.QR_SCANNED
        3 -> MusicAccountText.QR_EXPIRED
        4 -> MusicAccountText.ERROR_VERIFY_EXPIRED
        else -> MusicAccountText.QR_HINT_APP
    }

    fun verifyHint(phone: String): String =
        if (phone.isBlank()) MusicAccountText.VERIFY_HINT_PLAIN
        else MusicAccountText.VERIFY_HINT.replace("%1\$s", phone)

    fun verifyResend(seconds: Int): String =
        MusicAccountText.VERIFY_RESEND.replace("%1\$d", seconds.coerceAtLeast(0).toString())

    fun verifyUpHint(method: String, keyword: String, number: String): String = MusicAccountText.VERIFY_UP_HINT
        .replace("%1\$s", method).replace("%2\$s", keyword).replace("%3\$s", number)

    fun signedInToast(name: String): String =
        MusicAccountText.SIGNED_IN_TOAST.replace("%1\$s", name.ifBlank { MusicAccountText.SIGNED_IN })

    fun importProgress(done: Int, total: Int): String =
        MusicAccountText.IMPORT_PROGRESS.replace("%1\$d", done.coerceAtLeast(0).toString()).replace("%2\$d", total.coerceAtLeast(0).toString())

    fun importDone(count: Int): String =
        MusicAccountText.IMPORT_DONE.replace("%1\$d", count.coerceAtLeast(0).toString())

    fun importFailed(name: String): String =
        MusicAccountText.IMPORT_FAILED.replace("%1\$s", name.ifBlank { "—" })

    fun allowedHosts(platform: MusicAccountPlatform): List<String> =
        platform.hosts.map { it.lowercase().removePrefix("www.") }

    fun hostAllowed(platform: MusicAccountPlatform, host: String): Boolean {
        val clean = host.lowercase().replace(Regex("^https?://"), "").trimEnd('/').removePrefix("www.")
        if (clean.isBlank()) return false
        return allowedHosts(platform).any { allowed ->
            clean == allowed || clean.endsWith(".$allowed")
        }
    }

    fun hasLoginMarker(platform: MusicAccountPlatform, cookie: String): Boolean {
        val all = cookie.lowercase()
        return when (platform) {
            MusicAccountPlatform.NETEASE -> all.contains("music_u=") || all.contains("music_a=")
            MusicAccountPlatform.QQ -> (all.contains("qm_keyst=") || all.contains("qqmusic_key=")) && (all.contains("uin=") || all.contains("wxuin="))
            MusicAccountPlatform.KUWO -> all.contains("kw_token=") || all.contains("userid=") || all.contains("kuwo")
            MusicAccountPlatform.KUGOU -> all.contains("token=") || all.contains("userid=") || all.contains("kugou")
            MusicAccountPlatform.BILIBILI -> all.contains("sessdata=") && all.contains("dedeuserid=")
            MusicAccountPlatform.QISHUI -> all.contains("sessionid=") || all.contains("sid_guard=") || all.contains("odin_tt=")
        }
    }

    private fun cleanCookiePairs(raw: String): String {
        val pairs = raw.split(';').map { it.trim() }.filter { it.contains('=') }
            .map { it.substringBefore('=').trim().lowercase() to it }
            .filter { it.first.isNotBlank() }
        val seen = linkedSetOf<String>()
        val out = mutableListOf<String>()
        for ((name, pair) in pairs) {
            if (seen.add(name)) out.add(pair)
        }
        return out.joinToString("; ")
    }

    /** 支持 Cookie 请求头、cookies.txt、JSON 对象/数组三种输入；无法识别返回文案化错误。 */
    fun parseCookieInput(raw: String, platform: MusicAccountPlatform): CookieParseResult {
        val text = raw.trim()
        if (text.isBlank()) return CookieParseResult(error = MusicAccountText.ERROR_NO_COOKIE)
        val byHost = linkedMapOf<String, MutableList<String>>()
        fun put(host: String, pairs: String) {
            val cleanHost = host.lowercase().replace(Regex("^https?://"), "").trimEnd('/').removePrefix("www.")
            if (cleanHost.isBlank()) return
            byHost.getOrPut(cleanHost) { mutableListOf() }.add(pairs)
        }
        val firstHost = platform.hosts.first().removePrefix("www.")
        val startsJson = text.startsWith("{") || text.startsWith("[")
        if (startsJson) {
            val parsed = runCatching {
                if (text.startsWith("{")) parseCookieJsonObject(JSONObject(text), platform, firstHost)
                else parseCookieJsonArray(JSONArray(text), platform, firstHost)
            }.getOrNull()
            if (parsed == null || parsed.isEmpty()) {
                return CookieParseResult(error = MusicAccountText.ERROR_NO_COOKIE)
            }
            parsed.forEach { (host, cookie) -> put(host, cookie) }
        } else {
            val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
            val netscape = lines.filter { it.contains('\t') && it.split('\t').size >= 7 }
            if (netscape.isNotEmpty()) {
                netscape.forEach { line ->
                    val parts = line.split('\t')
                    val domain = parts[0].removePrefix("#HttpOnly_").trim()
                    val name = parts[5].trim()
                    val value = parts[6].trim()
                    if (name.isNotBlank()) put(domain, "$name=$value")
                }
            } else {
                val joined = lines.joinToString("; ")
                    .replace(Regex("(?i)^cookie\\s*:\\s*"), "")
                val pairs = cleanCookiePairs(joined)
                if (pairs.isBlank()) return CookieParseResult(error = MusicAccountText.ERROR_NO_COOKIE)
                put(firstHost, pairs)
            }
        }
        val cleaned = linkedMapOf<String, String>()
        for ((host, pieces) in byHost) {
            if (!hostAllowed(platform, host)) return CookieParseResult(error = MusicAccountText.ERROR_INVALID)
            val cookie = cleanCookiePairs(pieces.joinToString("; "))
            if (cookie.isNotBlank()) cleaned[host] = cookie
        }
        if (cleaned.isEmpty()) return CookieParseResult(error = MusicAccountText.ERROR_NO_COOKIE)
        val combined = cleaned.values.joinToString("; ")
        if (!hasLoginMarker(platform, combined)) return CookieParseResult(error = MusicAccountText.ERROR_NO_SESSION)
        return CookieParseResult(cookiesByHost = cleaned)
    }

    private fun parseCookieJsonObject(obj: JSONObject, platform: MusicAccountPlatform, firstHost: String): Map<String, String> {
        val out = linkedMapOf<String, String>()
        // 形态一：{"cookies": {"a": "b"}} 或 {"cookie": "a=b; c=d"}
        val nested = obj.optJSONObject("cookies")
        if (nested != null) {
            val pairs = mutableListOf<String>()
            val keys = nested.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = nested.optString(k)
                if (v.isNotBlank()) pairs.add("$k=$v")
            }
            if (pairs.isNotEmpty()) out[firstHost] = pairs.joinToString("; ")
            return out
        }
        obj.optString("cookie").takeIf { it.isNotBlank() }?.let { out[firstHost] = it }
        if (out.isNotEmpty()) return out
        val keys = obj.keys()
        var domainStyle = false
        while (keys.hasNext()) {
            val key = keys.next()
            if (key.contains('.') || key.equals("localhost", ignoreCase = true)) domainStyle = true
        }
        if (domainStyle) {
            val hostKeys = obj.keys()
            while (hostKeys.hasNext()) {
                val host = hostKeys.next()
                val value = obj.optString(host)
                if (value.isNotBlank()) out[host] = value
            }
        } else {
            val pairs = mutableListOf<String>()
            val nameKeys = obj.keys()
            while (nameKeys.hasNext()) {
                val name = nameKeys.next()
                val value = obj.optString(name)
                if (name.isNotBlank() && value.isNotBlank()) pairs.add("$name=$value")
            }
            if (pairs.isNotEmpty()) out[firstHost] = pairs.joinToString("; ")
        }
        return out
    }

    private fun parseCookieJsonArray(arr: JSONArray, platform: MusicAccountPlatform, firstHost: String): Map<String, String> {
        val out = linkedMapOf<String, MutableList<String>>()
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            when (item) {
                is JSONObject -> {
                    val name = item.optString("name").ifBlank { item.optString("key") }
                    val value = item.optString("value")
                    val domain = item.optString("domain").ifBlank { firstHost }
                    if (name.isNotBlank() && value.isNotBlank()) {
                        out.getOrPut(domain) { mutableListOf() }.add("$name=$value")
                    }
                }
                is String -> {
                    if (item.isNotBlank()) out.getOrPut(firstHost) { mutableListOf() }.add(item)
                }
            }
        }
        return out.mapValues { it.value.joinToString("; ") }
    }

    fun redactCookie(cookie: String): String = cookie.split(';').mapNotNull { pair ->
        val name = pair.substringBefore('=', "").trim()
        name.takeIf { it.isNotBlank() }?.let { "$it=***" }
    }.distinct().joinToString("; ")

    fun verifyStatusLabel(status: String): String = when (status) {
        "verified" -> MusicAccountText.VERIFIED
        "unverified" -> MusicAccountText.UNVERIFIED
        "expired" -> MusicAccountText.EXPIRED
        else -> MusicAccountText.SIGNED_OUT
    }

    fun verifyStatus(ok: Boolean): MusicAccountVerifyState = MusicAccountVerifyState(
        platformId = "",
        status = if (ok) "verified" else "unverified",
        checkedAt = System.currentTimeMillis(),
        detail = if (ok) MusicAccountText.VERIFIED else MusicAccountText.UNVERIFIED,
    )

    fun signedOutState(platformId: String): MusicAccountVerifyState = MusicAccountVerifyState(
        platformId = platformId,
        status = "signed_out",
        checkedAt = System.currentTimeMillis(),
        detail = MusicAccountText.SIGNED_OUT,
    )

    fun stateSummary(state: MusicAccountVerifyState?): String = when (state?.status) {
        "verified" -> MusicAccountText.VERIFIED
        "unverified" -> MusicAccountText.UNVERIFIED
        "expired" -> MusicAccountText.EXPIRED
        else -> MusicAccountText.SIGNED_OUT
    }
}

/** R102 持久化：qf_music_account（核实状态、首选登录方式；不存 Cookie 明文，Cookie 由仓库 Keystore 加密保存）。 */
object MusicAccountStore {
    private const val PREFS = "qf_music_account"
    private const val KEY_STATES = "verify_states"
    private const val KEY_METHODS = "methods"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun states(context: Context): Map<String, MusicAccountVerifyState> {
        val raw = prefs(context).getString(KEY_STATES, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = linkedMapOf<String, MusicAccountVerifyState>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val o = obj.optJSONObject(id) ?: continue
                out[id] = MusicAccountVerifyState(
                    platformId = id,
                    status = o.optString("status", "signed_out"),
                    checkedAt = o.optLong("checkedAt", 0L),
                    detail = o.optString("detail", ""),
                )
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun state(context: Context, platform: MusicAccountPlatform): MusicAccountVerifyState? =
        states(context)[platform.id]

    fun saveState(context: Context, state: MusicAccountVerifyState): MusicAccountVerifyState {
        val all = states(context).toMutableMap()
        all[state.platformId] = state
        val obj = JSONObject()
        all.forEach { (id, value) ->
            obj.put(id, JSONObject().apply {
                put("status", value.status)
                put("checkedAt", value.checkedAt)
                put("detail", value.detail)
            })
        }
        prefs(context).edit().putString(KEY_STATES, obj.toString()).apply()
        return state
    }

    fun preferredMethod(context: Context, platform: MusicAccountPlatform): String =
        preferredMethods(context)[platform.id] ?: MusicAccountRules.METHOD_WEB_ID

    fun preferredMethods(context: Context): Map<String, String> {
        val raw = prefs(context).getString(KEY_METHODS, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = linkedMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                out[id] = obj.optString(id, MusicAccountRules.METHOD_WEB_ID)
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun savePreferredMethod(context: Context, platform: MusicAccountPlatform, methodId: String): String {
        val all = preferredMethods(context).toMutableMap()
        all[platform.id] = methodId
        val obj = JSONObject()
        all.forEach { (id, method) -> obj.put(id, method) }
        prefs(context).edit().putString(KEY_METHODS, obj.toString()).apply()
        return methodId
    }
}

/** R102 控制器：核实登录（真实请求资料接口）、导入 Cookie、退出与错误文案映射。 */
object MusicAccountController {
    suspend fun verify(context: Context, platform: MusicAccountPlatform): MusicAccountVerifyState {
        val session = runCatching { MusicAccountRepository.session(context, platform) }.getOrNull()
        if (session == null) {
            return MusicAccountStore.saveState(context, MusicAccountRules.signedOutState(platform.id))
        }
        val profile = runCatching { MusicAccountRepository.forceRefreshProfile(context, platform) }.getOrNull()
        // QQ / 酷我 的头像资料接口不稳定，或部分平台没有公开资料接口；
        // 资料拉不到时，改用「真实请求一次个人歌单」验证登录态仍然有效。
        val playlistsOk = profile != null || runCatching { MusicAccountRepository.playlists(context, platform) }.isSuccess
        val state = MusicAccountRules.verifyStatus(playlistsOk).copy(platformId = platform.id)
        return MusicAccountStore.saveState(context, state)
    }

    fun importCookies(context: Context, platform: MusicAccountPlatform, raw: String): Result<MusicAccountVerifyState> {
        val parsed = MusicAccountRules.parseCookieInput(raw, platform)
        if (!parsed.ok) {
            val message = parsed.error ?: MusicAccountText.ERROR_NO_COOKIE
            return Result.failure(IllegalArgumentException(message))
        }
        val saved = runCatching { MusicAccountRepository.saveCookies(context, platform, parsed.cookiesByHost).getOrThrow() }
        if (saved.isFailure) {
            val rawMessage = saved.exceptionOrNull()?.message
            return Result.failure(IllegalArgumentException(MusicAccountRules.errorMessage(rawMessage)))
        }
        val state = MusicAccountVerifyState(
            platformId = platform.id,
            status = "unverified",
            checkedAt = System.currentTimeMillis(),
            detail = MusicAccountText.SAVED,
        )
        return Result.success(MusicAccountStore.saveState(context, state))
    }

    fun logout(context: Context, platform: MusicAccountPlatform): MusicAccountVerifyState {
        MusicAccountRepository.logout(context, platform)
        return MusicAccountStore.saveState(context, MusicAccountRules.signedOutState(platform.id))
    }

    fun errorText(error: Throwable?): String = MusicAccountRules.errorMessage(error)

    fun latestErrorText(raw: String?): String = MusicAccountRules.errorMessage(raw)
}
