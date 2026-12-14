package com.toolbox.allinone.reader

import com.script.SimpleBindings
import com.script.javascript.RhinoScriptEngine
import io.legado.app.model.analyzeRule.RuleScriptEvaluator
import org.jsoup.Jsoup
import org.json.JSONObject
import org.jsoup.nodes.Element
import java.util.concurrent.ConcurrentHashMap

/**
 * Reader-only JS execution runtime.
 *
 * The reader executes Legado book-source rules with its own RhinoScriptEngine instance;
 * it does not import or share the music module's separate JavaScript runtime, native context, JS bridge,
 * thread, request state, or source model. A separate ReaderRhinoEngine is created per book source.
 *
 * The Rhino implementation follows the scripting engine already used by the bundled Legado
 * AnalyzeRule code. Search URL rules, legacy CSS/JS combinations and normal Legado JS rules
 * are all injected with this same per-source evaluator.
 */
class ReaderRhinoEngine(
    private val cookieStore: ReaderPersistentCookieStore? = null,
) : AutoCloseable, RuleScriptEvaluator {

    private val cookieManager: java.net.CookieManager? get() = cookieStore?.cookieManager

    // 只有真正遇到 JS 规则时才创建 Rhino 上下文。220 个书源里大多数是纯 CSS/JSON 规则，
    // 预先给每个书源建一个 Rhino 运行时既拖慢聚合搜索，也会把内存顶高。
    private val rhino by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { RhinoScriptEngine() }
    private val executionLock = Any()
    @Volatile private var closed = false

    /** Source-wide fallback state (notably cookies and search bootstrap variables). */
    private val sourceSessionStore = ConcurrentHashMap<String, Any>()
    /** Book-specific variables. The source pool serializes operations for this engine. */
    private val bookSessionStores = LinkedHashMap<String, ConcurrentHashMap<String, Any>>(16, 0.75f, true)
    private val bookSessionLock = Any()
    @Volatile private var activeBookSessionKey: String? = null
    private val sessionStore: ConcurrentHashMap<String, Any>
        get() = activeBookSessionKey?.let(::bookSessionStore) ?: sourceSessionStore
    private object NullSessionValue

    /** Current element snapshot for java.getString/getElement legacy CSS lookup. */
    @Volatile private var nodeHtml: String = ""

    /** Execute Legado's prepared bindings with this source's private Rhino engine. */
    override fun eval(script: String, bindings: SimpleBindings): Any? {
        if (closed) throw IllegalStateException("阅读书源 JS 引擎已关闭")
        require(script.length <= MAX_SCRIPT_CHARS) { "书源脚本超过长度上限" }
        synchronized(executionLock) {
            check(!closed) { "阅读书源 JS 引擎已关闭" }
            // AnalyzeRule 默认给的是 Legado 全局 CookieStore；Reader 的 HTTP 层用的是每个书源
            // 独立的加密 Cookie jar。替换绑定后 cookie.getCookie/removeCookie 才能看到同一份 Cookie。
            bindings["cookie"] = ReaderRhinoCookieBridge(cookieStore)
            return rhino.eval(script, bindings)
        }
    }

    /** Evaluate a standalone @js:/js:/<js> rule with the Reader-only bridge. */
    fun evaluate(
        script: String,
        result: String = "",
        baseUrl: String = "",
        book: Map<String, String>? = null,
        key: String = "",
        nodeHtml: String = "",
        loginInfo: Map<String, String> = emptyMap(),
        page: Int = 1,
    ): String? {
        if (closed || script.isBlank() || script.length > MAX_SCRIPT_CHARS) return null
        val bindings = SimpleBindings().apply {
            put("result", result)
            put("baseUrl", baseUrl)
            put("pageUrl", baseUrl)
            put("key", key)
            put("__qf_book__", book ?: emptyMap<String, String>())
            put("__qf_login__", loginInfo)
            put("url", "")
            put("java", ReaderRhinoJavaBridge(this@ReaderRhinoEngine))
        }
        val wrapped = buildString {
            append("(function() {")
            append("var result = ").append(jsString(result)).append(";")
            append("var baseUrl = ").append(jsString(baseUrl)).append(";")
            append("var pageUrl = baseUrl;")
            append("var key = ").append(jsString(key)).append(";")
            append("var page = ").append(page.coerceAtLeast(1)).append(";")
            append("var book = __qf_book__;")
            // Legado 脚本常见入口：source.getKey()/source.bookSourceUrl、cookie.removeCookie()。
            append("var source = { bookSourceUrl: baseUrl, bookSourceName: '', getKey: function(){ return this.bookSourceUrl; },")
            append(" getVariable: function(k){ return java.getString(String(k)); }, setVariable: function(k,v){ java.put(String(k), v); } };")
            append("var cookie = { getCookie: function(u){ return java.getCookie(String(u)); },")
            append(" setCookie: function(u,v){ java.setCookie(String(u), String(v)); }, removeCookie: function(u){ java.removeCookie(String(u)); } };")
            append("var loginInfo = __qf_login__; var login = loginInfo; var input = loginInfo;")
            append("var url = '';")
            append("try {")
            // Direct eval preserves Legado's expression-result behavior (e.g. `result.title`
            // or `java.getString('key')`) while still allowing statement scripts to mutate
            // the local result/url variables supplied by the Reader wrapper.
            append("var __script = ").append(jsString(prepareJsScript(script, key, page))).append(";")
            append("var __r = eval(__script);")
            append("var __v = (__r !== null && typeof __r !== 'undefined') ? __r : ((typeof url !== 'undefined' && url !== '') ? url : ((typeof result !== 'undefined') ? result : ''));")
            append("if (__v === null || typeof __v === 'undefined') return ''; ")
            append("if (typeof __v === 'object') { try { var __json = JSON.stringify(__v); if (__json && __json.charAt(0) === '\"') return JSON.parse(__json); if (__json !== undefined) return __json; } catch (e) {} }")
            append("return String(__v);")
            append("} catch (e) { return '[js-error] ' + (e && e.message ? e.message : String(e)); }")
            append("})()")
        }
        val startedAt = System.currentTimeMillis()
        return runCatching {
            synchronized(executionLock) {
                check(!closed) { "阅读书源 JS 引擎已关闭" }
                this.nodeHtml = nodeHtml
                rhino.eval(wrapped, bindings)?.toString()
            }
        }.onFailure { ReaderLog.e("JS", "Rhino 书源脚本异常：${it.message.orEmpty().take(160)}") }
            .getOrNull()
            .also { value ->
                val elapsed = System.currentTimeMillis() - startedAt
                if (value == null || value.startsWith("[js-error]")) {
                    ReaderLog.w("JS", "Rhino 书源脚本无结果：${elapsed}ms ${script.take(60)}")
                } else {
                    ReaderLog.d("JS", "Rhino 书源脚本完成：${elapsed}ms 结果=${value.take(80)}")
                }
            }
    }

    private data class ReaderAjaxOptions(
        val method: String = "GET",
        val body: String? = null,
        val headers: Map<String, String> = emptyMap(),
        val charset: java.nio.charset.Charset = Charsets.UTF_8,
    )

    /** Convert plain JS option objects without evaluating source-provided text as code. */
    private fun parseAjaxOptions(raw: Any?): ReaderAjaxOptions {
        if (raw == null) return ReaderAjaxOptions()
        val values = linkedMapOf<String, Any?>()
        when (raw) {
            is JSONObject -> raw.keys().forEach { key -> values[key] = raw.opt(key) }
            is Map<*, *> -> raw.forEach { (key, value) -> if (key is String) values[key] = value }
            is String -> runCatching { JSONObject(raw) }.getOrNull()?.let { obj ->
                obj.keys().forEach { key -> values[key] = obj.opt(key) }
            }
            is org.mozilla.javascript.Scriptable -> {
                raw.ids.forEach { id ->
                    if (id is String) values[id] = org.mozilla.javascript.ScriptableObject.getProperty(raw, id)
                }
            }
        }
        fun text(key: String): String? = values.entries.firstOrNull { it.key.equals(key, true) }
            ?.value?.takeUnless { it == org.mozilla.javascript.Undefined.instance || it == JSONObject.NULL }
            ?.toString()
        val method = text("method")?.uppercase(java.util.Locale.ROOT)?.takeIf { it in setOf("GET", "POST") } ?: "GET"
        val body = text("body")?.take(64 * 1024)
        val charset = text("charset")?.let { name -> runCatching { java.nio.charset.Charset.forName(name) }.getOrNull() } ?: Charsets.UTF_8
        val headers = linkedMapOf<String, String>()
        val headerValue = values.entries.firstOrNull { it.key.equals("headers", true) }?.value
        when (headerValue) {
            is JSONObject -> headerValue.keys().forEach { key -> putSafeAjaxHeader(headers, key, headerValue.opt(key)?.toString().orEmpty()) }
            is Map<*, *> -> headerValue.forEach { (key, value) -> if (key is String && value != null) putSafeAjaxHeader(headers, key, value.toString()) }
            is org.mozilla.javascript.Scriptable -> headerValue.ids.forEach { id ->
                if (id is String) putSafeAjaxHeader(headers, id, org.mozilla.javascript.ScriptableObject.getProperty(headerValue, id)?.toString().orEmpty())
            }
        }
        return ReaderAjaxOptions(method, body, headers, charset)
    }

    private fun putSafeAjaxHeader(target: MutableMap<String, String>, rawName: String, rawValue: String) {
        val name = rawName.trim()
        val value = rawValue.trim()
        if (!name.matches(Regex("[A-Za-z0-9!#$%&'*+.^_`|~-]{1,80}"))) return
        if (name.equals("host", true) || name.equals("content-length", true) || name.equals("connection", true) ||
            name.equals("transfer-encoding", true) || name.equals("upgrade", true) || name.equals("proxy-authorization", true)) return
        if (value.isBlank() || value.length > 2048 || value.any { it == '\r' || it == '\n' }) return
        target.keys.firstOrNull { it.equals(name, true) }?.let(target::remove)
        target[name] = value
    }

    private fun readerAjax(rawUrl: String, rawOptions: Any? = null): String? {
        var current = runCatching { java.net.URL(rawUrl) }.getOrNull() ?: return null
        val options = parseAjaxOptions(rawOptions)
        val initialHost = current.host.lowercase(java.util.Locale.ROOT)
        var currentMethod = options.method
        var currentBody = options.body
        repeat(MAX_REDIRECTS + 1) { redirectIndex ->
            if (!isAllowedReaderUrl(current)) return null
            val connection = runCatching { current.openConnection() as? java.net.HttpURLConnection }.getOrNull() ?: return null
            try {
                connection.connectTimeout = NETWORK_TIMEOUT_MS
                connection.readTimeout = NETWORK_TIMEOUT_MS
                connection.instanceFollowRedirects = false
                connection.requestMethod = currentMethod
                connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                connection.setRequestProperty("Accept", "text/html, application/json, */*")
                if (options.headers.keys.none { it.equals("Accept-Encoding", true) }) {
                    connection.setRequestProperty("Accept-Encoding", "gzip, deflate")
                }
                val hostKey = current.host.lowercase(java.util.Locale.ROOT)
                val sameOriginHost = hostKey == initialHost
                options.headers.forEach { (name, value) ->
                    // Never forward explicit credentials/cookies when a redirect changes host.
                    if (sameOriginHost || (!name.equals("Cookie", true) && !name.equals("Authorization", true))) {
                        connection.setRequestProperty(name, value)
                    }
                }
                // Persistent, source-isolated CookieManager handles domain/path/secure/expiry.
                // Explicit credentials are only sent to the original host across redirects.
                val persistedCookies = runCatching {
                    cookieManager?.get(current.toURI(), emptyMap())?.entries
                        ?.firstOrNull { it.key.equals("Cookie", true) }?.value.orEmpty().joinToString("; ")
                }.getOrDefault("")
                val explicitCookie = if (sameOriginHost) options.headers.entries.firstOrNull { it.key.equals("Cookie", true) }?.value.orEmpty() else ""
                val combinedCookie = listOf(persistedCookies, explicitCookie).filter { it.isNotBlank() }.distinct().joinToString("; ")
                if (combinedCookie.isNotBlank()) connection.setRequestProperty("Cookie", combinedCookie)
                if (currentMethod == "POST" && currentBody != null && sameOriginHost) {
                    connection.doOutput = true
                    if (options.headers.keys.none { it.equals("Content-Type", true) }) {
                        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=${options.charset.name()}")
                    }
                    val requestBytes = currentBody!!.toByteArray(options.charset)
                    if (requestBytes.size > MAX_AJAX_REQUEST_BYTES) return null
                    connection.outputStream.use { it.write(requestBytes) }
                }
                val code = connection.responseCode
                runCatching { cookieStore?.receiveResponse(current.toURI(), connection.headerFields) }
                if (code in 300..399) {
                    if (redirectIndex >= MAX_REDIRECTS) return null
                    val location = connection.getHeaderField("Location") ?: return null
                    current = runCatching { java.net.URL(current, location) }.getOrNull() ?: return null
                    if (code in listOf(301, 302, 303) && currentMethod == "POST") {
                        currentMethod = "GET"
                        currentBody = null
                    }
                    return@repeat
                }
                if (code !in 200..299) return null
                val bytes = connection.inputStream.use { input ->
                    ReaderSourceResponseDecoder.readBoundedResponse(
                        input = input,
                        contentEncoding = connection.getHeaderField("Content-Encoding"),
                        maxBytes = MAX_AJAX_RESPONSE_BYTES,
                    )
                }
                val preferredCharset = options.charset.name().takeUnless { options.charset == Charsets.UTF_8 }
                val decoded = decodeReaderResponse(bytes, connection.contentType)
                return if (preferredCharset == null) decoded else {
                    ReaderSourceResponseDecoder.decode(bytes, connection.contentType, preferredCharset)
                }
            } catch (failure: Exception) {
                ReaderLog.w("JS", "java.ajax 请求失败：${failure.message.orEmpty().take(120)}")
                return null
            } finally {
                connection.disconnect()
            }
        }
        return null
    }

    private fun isAllowedReaderUrl(url: java.net.URL): Boolean {
        val scheme = url.protocol.lowercase()
        if (scheme != "https" && scheme != "http") return false
        if (url.userInfo != null) return false
        if ((scheme == "https" && url.port !in listOf(-1, 443)) ||
            (scheme == "http" && url.port !in listOf(-1, 80))) return false
        val host = url.host.lowercase().trimEnd('.')
        if (host.isBlank() || host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") || host.endsWith(".internal")) return false
        val addresses = runCatching { java.net.InetAddress.getAllByName(host) }.getOrNull() ?: return false
        if (addresses.isEmpty()) return false
        return addresses.none { address -> isNonPublicAddress(address) }
    }

    private fun isNonPublicAddress(address: java.net.InetAddress): Boolean {
        val bytes = address.address
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress) return true
        if (bytes.size == 4) {
            val a = bytes[0].toInt() and 0xFF
            val b = bytes[1].toInt() and 0xFF
            val c = bytes[2].toInt() and 0xFF
            return a == 0 || a == 10 || a == 127 || a >= 224 ||
                (a == 100 && b in 64..127) ||
                (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) ||
                (a == 192 && (b == 0 || b == 168)) ||
                (a == 192 && b == 0 && c == 2) ||
                (a == 198 && b in 18..19) ||
                (a == 198 && b == 51 && c == 100) ||
                (a == 203 && b == 0 && c == 113)
        }
        val uniqueLocalV6 = bytes.size == 16 && (bytes[0].toInt() and 0xFE) == 0xFC
        val documentationV6 = bytes.size == 16 &&
            (bytes[0].toInt() and 0xFF) == 0x20 && (bytes[1].toInt() and 0xFF) == 0x01 &&
            (bytes[2].toInt() and 0xFF) == 0x0D && (bytes[3].toInt() and 0xFF) == 0xB8
        return uniqueLocalV6 || documentationV6
    }

    /** Select the state bucket for one book; calls are serialized by ReaderBookSourceEnginePool. */
    fun activateBookSession(bookKey: String) {
        val normalized = bookKey.trim().take(256)
        require(normalized.isNotBlank()) { "书目会话标识不能为空" }
        activeBookSessionKey = normalized
        bookSessionStore(normalized)
    }

    /** Move the provisional search-row bucket onto its canonical book URL after URL extraction. */
    fun rekeyActiveBookSession(bookKey: String) {
        val targetKey = bookKey.trim().take(256)
        require(targetKey.isNotBlank()) { "书目会话标识不能为空" }
        val oldKey = activeBookSessionKey ?: run { activateBookSession(targetKey); return }
        if (oldKey == targetKey) return
        synchronized(bookSessionLock) {
            val oldStore = bookSessionStores[oldKey] ?: ConcurrentHashMap()
            val targetStore = bookSessionStores.getOrPut(targetKey) { ConcurrentHashMap() }
            // New search-derived values take precedence, while earlier book-only values remain.
            oldStore.forEach { (key, value) -> targetStore[key] = value }
            bookSessionStores.remove(oldKey)
            activeBookSessionKey = targetKey
            trimBookSessionsLocked()
        }
    }

    fun deactivateBookSession() {
        activeBookSessionKey = null
    }

    private fun bookSessionStore(key: String): ConcurrentHashMap<String, Any> = synchronized(bookSessionLock) {
        val store = bookSessionStores.getOrPut(key) { ConcurrentHashMap() }
        trimBookSessionsLocked()
        store
    }

    private fun trimBookSessionsLocked() {
        while (bookSessionStores.size > MAX_BOOK_SESSIONS) {
            val victim = bookSessionStores.keys.firstOrNull { it != activeBookSessionKey } ?: break
            bookSessionStores.remove(victim)
        }
    }

    /** Legado java.put/get writes to the active book bucket; source-wide state is a read fallback. */
    override fun putSessionValue(key: String, value: String?) {
        val target = sessionStore
        if (value == null) target.remove(key) else storeSessionValue(target, key, value, MAX_SESSION_VALUE_CHARS)
    }

    /** Keep per-source state bounded so malformed rules cannot grow an unbounded map. */
    private fun storeSessionValue(
        target: ConcurrentHashMap<String, Any>,
        key: String,
        value: Any?,
        maxChars: Int = MAX_SESSION_VALUE_CHARS,
    ) {
        if (key.isBlank() || key.length > MAX_SESSION_KEY_CHARS) return
        val normalized: Any = value?.toString()?.take(maxChars) ?: NullSessionValue
        synchronized(target) {
            val entryLimit = if (target === sourceSessionStore) MAX_SESSION_ENTRIES else MAX_BOOK_SESSION_ENTRIES
            if (!target.containsKey(key) && target.size >= entryLimit) {
                // Prefer evicting transient values; keep cookie state when possible.
                val victim = target.keys().asSequence()
                    .firstOrNull { it != CONTENT_SESSION_KEY && !it.startsWith(COOKIE_SESSION_PREFIX) }
                    ?: target.keys().asSequence().firstOrNull { it != CONTENT_SESSION_KEY }
                    ?: return
                target.remove(victim)
            }
            target[key] = normalized
        }
    }

    override fun getSessionValue(key: String): String? = get(key)

    internal fun lookupForBridge(key: String): String? = lookupString(key)

    private fun lookupString(key: String): String? {
        val active = sessionStore
        val storedValue = if (active.containsKey(key)) active[key] else sourceSessionStore[key]
        storedValue?.let { stored ->
            if (stored === NullSessionValue) return null
            return stored.toString()
        }
        // 兜底：把 key 当作最小 CSS/legacy 规则（如 tag.h3.0@tag.a.1@href）对节点 HTML 提取
        val html = nodeHtml
        if (html.isNotBlank() && (key.contains('@') || key.contains("tag.") || key.contains("class.") || key.contains("id."))) {
            return runCatching { extractLegacyRule(html, key) }.getOrNull()
        }
        return null
    }

    /** 最小 legacy 规则提取：class.x / tag.x / id.x + 可选 .index + @text/@href/@src ... */
    private fun extractLegacyRule(html: String, rule: String): String? {
        val doc = Jsoup.parse(html)
        val parts = rule.split('@').map { it.trim() }.filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        var current: List<Any> = listOf(doc)
        for (part in parts) {
            val atom = Regex("(?i)^(class|tag|id)\\.([A-Za-z0-9_-]+)(?:\\.(-?\\d+))?$").find(part)
            if (atom != null) {
                val kind = atom.groupValues[1].lowercase()
                val name = atom.groupValues[2]
                val idxText = atom.groupValues[3]
                val selector = when (kind) {
                    "class" -> ".$name"
                    "id" -> "#$name"
                    else -> name
                }
                val selected = current.flatMap { n ->
                    when (n) {
                        is Element -> n.select(selector).toList()
                        else -> emptyList()
                    }
                }
                current = if (idxText.isNotBlank()) {
                    val idx = idxText.toIntOrNull() ?: 0
                    val real = if (idx < 0) selected.size + idx else idx
                    listOfNotNull(selected.getOrNull(real))
                } else selected
                continue
            }
            val attr = Regex("(?i)^(text|owntext|html|href|src|content|value|title)(?:\\.(-?\\d+))?$").find(part)
            if (attr != null) {
                val mode = attr.groupValues[1].lowercase()
                val idxText = attr.groupValues[2]
                val values = current.mapNotNull { n ->
                    when (n) {
                        is Element -> when (mode) {
                            "text" -> n.text()
                            "owntext" -> n.ownText()
                            "html" -> n.html()
                            else -> n.attr(mode)
                        }
                        is String -> n
                        else -> null
                    }
                }
                current = if (idxText.isNotBlank()) {
                    val idx = idxText.toIntOrNull() ?: 0
                    val real = if (idx < 0) values.size + idx else idx
                    listOfNotNull(values.getOrNull(real))
                } else values
                continue
            }
            // 裸属性名
            if (part.matches(Regex("(?i)^(href|src|content|value|title)$"))) {
                current = current.mapNotNull { n ->
                    when (n) {
                        is Element -> n.attr(part).takeIf { it.isNotBlank() }
                        else -> null
                    }
                }
                continue
            }
            if (part.startsWith(".") || part.startsWith("#")) {
                current = current.flatMap { n ->
                    when (n) {
                        is Element -> n.select(part).toList()
                        else -> emptyList()
                    }
                }
                continue
            }
            return null
        }
        return current.firstOrNull()?.let {
            when (it) {
                is Element -> it.text()
                else -> it.toString()
            }
        }?.trim()?.takeIf { v -> v.isNotBlank() }
    }

    /** Scoped bridge used only by Reader's Rhino scope; no music/native bridge is involved. */
    fun ajax(url: String, options: Any? = null): String? = readerAjax(url, options)

    /** Login scripts receive a dedicated loginInfo map in this same source-scoped Rhino runtime. */
    fun executeLoginScript(script: String, values: Map<String, String>, baseUrl: String): String? =
        evaluate(script = script, result = "", baseUrl = baseUrl, key = "login", loginInfo = values)

    fun persistentCookieCount(): Int = runCatching { cookieStore?.cookieCount() ?: 0 }.getOrDefault(0)

    /** Write/read values shared by rules of this source only. */
    fun put(key: String, value: Any?) {
        storeSessionValue(sessionStore, key, value, MAX_SESSION_VALUE_CHARS)
    }

    fun get(key: String): String? {
        val active = sessionStore
        val value = if (active.containsKey(key)) active[key] else sourceSessionStore[key]
        return value?.takeUnless { it === NullSessionValue }?.toString()
    }

    fun getCookie(key: String): String = sourceSessionStore["cookie:$key"]
        ?.takeUnless { it === NullSessionValue }?.toString().orEmpty()

    fun setCookie(key: String, value: String) {
        storeSessionValue(sourceSessionStore, "cookie:$key", value, MAX_COOKIE_VALUE_CHARS)
    }

    fun removeCookie(key: String) {
        sourceSessionStore.remove("cookie:$key")
        sourceSessionStore.remove(key)
    }

    fun setContent(value: String) {
        storeSessionValue(sessionStore, CONTENT_SESSION_KEY, value, MAX_SESSION_CONTENT_CHARS)
    }

    fun getContent(): String = sessionStore["@content"]
        ?.takeUnless { it === NullSessionValue }?.toString().orEmpty()

    fun getVerificationCode(): String = ""

    fun isJsRule(rule: String): Boolean {
        val r = rule.trim()
        return r.startsWith("@js:", true) || r.startsWith("js:", true) || r.startsWith("<js>", true)
    }

    /** 剥离 Legado JS 规则包装；前后缀大小写不敏感，兼容旧书源导出的 @JS:/<JS>。 */
    fun stripJsPrefix(rule: String): String {
        val trimmed = rule.trim()
        val withoutPrefix = JS_RULE_PREFIX.replaceFirst(trimmed, "")
        return JS_RULE_SUFFIX.replace(withoutPrefix, "").trim()
    }

    /** Read JS ajax responses using BOM / HTTP charset / HTML meta charset before UTF-8 fallback. */
    internal fun decodeReaderResponse(bytes: ByteArray, contentType: String?): String =
        ReaderSourceResponseDecoder.decode(bytes, contentType)

    /** Execute one reader-specific JS rule. */
    fun applyJsRule(
        rule: String,
        result: String = "",
        baseUrl: String = "",
        book: Map<String, String>? = null,
        key: String = "",
        nodeHtml: String = "",
        page: Int = 1,
    ): String? {
        if (!isJsRule(rule)) return null
        val value = evaluate(stripJsPrefix(rule), result, baseUrl, book, key, nodeHtml, page = page)
        return value?.takeIf { !it.startsWith("[js-error]") }
    }

    /** Clear source-wide search/bootstrap variables but retain the source CookieStore jar. */
    fun clearSourceSession() {
        sourceSessionStore.keys.forEach { key ->
            if (!key.startsWith(COOKIE_SESSION_PREFIX)) sourceSessionStore.remove(key)
        }
        nodeHtml = ""
    }

    /** Backward-compatible clear: clear the currently active bucket. */
    fun clearSession() {
        sessionStore.clear()
        nodeHtml = ""
    }

    override fun close() {
        if (closed) return
        synchronized(executionLock) {
            if (closed) return
            closed = true
            sourceSessionStore.clear()
            synchronized(bookSessionLock) { bookSessionStores.clear() }
            activeBookSessionKey = null
            nodeHtml = ""
        }
    }

    private fun jsString(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(char)
            }
        }
        append('"')
    }

    /** Legado placeholders; the wrapper's outer `url` variable supports historical assignments. */
    private fun prepareJsScript(script: String, key: String, page: Int): String {
        var prepared = script
        if (key.isNotBlank()) prepared = prepared.replace("{{key}}", key, ignoreCase = true)
        prepared = prepared
            .replace("{{page-1}}", (page - 1).coerceAtLeast(0).toString(), ignoreCase = true)
            .replace("{{page+1}}", (page + 1).toString(), ignoreCase = true)
            .replace("{{page}}", page.coerceAtLeast(1).toString(), ignoreCase = true)
        return prepared
    }

    companion object {
        private val JS_RULE_PREFIX = Regex("^(?:@js:|js:|<js>)\\s*", RegexOption.IGNORE_CASE)
        private val JS_RULE_SUFFIX = Regex("\\s*</js>\\s*$", RegexOption.IGNORE_CASE)
        private const val MAX_SCRIPT_CHARS = 256 * 1024
        private const val NETWORK_TIMEOUT_MS = 5_000
        private const val MAX_REDIRECTS = 3
        private const val MAX_AJAX_RESPONSE_BYTES = 4 * 1024 * 1024
        private const val MAX_AJAX_REQUEST_BYTES = 256 * 1024
        private const val MAX_SESSION_KEY_CHARS = 256
        private const val MAX_SESSION_VALUE_CHARS = 64 * 1024
        private const val MAX_COOKIE_VALUE_CHARS = 16 * 1024
        private const val MAX_SESSION_CONTENT_CHARS = 4 * 1024 * 1024
        private const val MAX_SESSION_ENTRIES = 256
        private const val MAX_BOOK_SESSION_ENTRIES = 128
        private const val MAX_BOOK_SESSIONS = 32
        private const val CONTENT_SESSION_KEY = "@content"
        private const val COOKIE_SESSION_PREFIX = "cookie:"
    }
}

/** Public JVM bridge type so Rhino can invoke only the explicitly exposed Reader methods. */
class ReaderRhinoJavaBridge internal constructor(private val engine: ReaderRhinoEngine) {
    fun put(key: String, value: Any?) = engine.put(key, value)
    fun getString(key: String): String? = engine.get(key) ?: engine.lookupForBridge(key)
    fun getElement(key: String): String? = engine.get(key) ?: engine.lookupForBridge(key)
    fun getCookie(key: String): String = engine.getCookie(key)
    fun setCookie(key: String, value: String) = engine.setCookie(key, value)
    fun removeCookie(key: String) = engine.removeCookie(key)
    fun getVerificationCode(): String = engine.getVerificationCode()
    fun setContent(value: String) = engine.setContent(value)
    fun getContent(): String = engine.getContent()
    fun ajax(url: String): String? = engine.ajax(url)
    fun ajax(url: String, options: Any?): String? = engine.ajax(url, options)

    /** Legado 脚本里常见的 java.encodeURI(key, charset)。 */
    fun encodeURI(value: String): String = encodeURI(value, "UTF-8")

    fun encodeURI(value: String, charset: String): String {
        val charsetName = runCatching { java.nio.charset.Charset.forName(charset).name() }.getOrDefault("UTF-8")
        return java.net.URLEncoder.encode(value, charsetName)
    }
}

/** 把 Reader 的持久 Cookie jar 暴露成 Legado 脚本里的 cookie.getCookie/removeCookie。 */
class ReaderRhinoCookieBridge internal constructor(private val store: ReaderPersistentCookieStore?) {
    fun getCookie(url: String): String = runCatching {
        val uri = java.net.URI(url)
        store?.get(uri)?.joinToString("; ") { "${it.name}=${it.value}" }.orEmpty()
    }.getOrDefault("")

    fun setCookie(url: String, cookie: String) {
        runCatching {
            val uri = java.net.URI(url)
            cookie.split(';').mapNotNull { part ->
                val index = part.indexOf('=')
                if (index <= 0) null else java.net.HttpCookie(part.substring(0, index).trim(), part.substring(index + 1).trim())
            }.forEach { store?.add(uri, it) }
        }
    }

    fun removeCookie(url: String) {
        runCatching {
            val uri = java.net.URI(url)
            store?.get(uri)?.toList()?.forEach { store?.remove(uri, it) }
        }
    }
}
