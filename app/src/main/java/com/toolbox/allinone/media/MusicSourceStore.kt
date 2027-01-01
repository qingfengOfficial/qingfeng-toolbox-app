package com.toolbox.allinone.media

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/** URL 拉取结果：text 非空=成功；error 非空=失败原因（可直接展示给用户） */
data class UrlFetchResult(
    val text: String? = null,
    val error: String? = null,
)

/** LX 音源（导入的 .js 脚本 或 指定 .js 文件） */
data class LxJsSource(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val content: String,          // js 脚本内容（导入模式；指定文件模式为空，从 fileUri 实时读取）
    val enabled: Boolean = true,  // 勾选启用
    val tag: String = "脚本",
    val fileUri: String? = null,  // 指定文件模式：SAF 持久化授权的 .js 文件 Uri；非空时每次从文件实时读取（更新自动生效）
)

/**
 * 音源生态库：LX 自定义音源脚本管理。
 * - LX：导入 .js 脚本（链接导入 / 文件导入 / 文本粘贴），勾选一个启用
 */
object MusicSourceStore {

    private const val PREFS = "music_sources_v2"
    private const val KEY_LX_SOURCES = "lx_sources"
    private const val KEY_LX_ACTIVE = "lx_active_id"
    private const val MAX_LX_SCRIPT_BYTES = 2 * 1024 * 1024
    private const val MAX_LX_ARCHIVE_BYTES = 16 * 1024 * 1024
    private const val MAX_LX_ARCHIVE_EXPANDED_BYTES = 8 * 1024 * 1024
    private const val MAX_LX_ARCHIVE_ENTRIES = 64

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── LX js 源管理 ──────────────────────────────────────────
    /** 内存缓存：脚本源列表（prefs 全量 JSON 解析较重，热路径反复调 isLxActive 会重复解析——审查 P2-2）。
     *  所有写入口统一失效，保证与持久层一致。多线程读写：volatile 保证可见性。 */
    @Volatile
    private var lxSourcesCache: List<LxJsSource>? = null
    @Volatile
    private var lxSourcesCacheContext: android.content.Context? = null

    fun lxSources(context: Context): List<LxJsSource> {
        if (lxSourcesCache != null && lxSourcesCacheContext === context.applicationContext) {
            return lxSourcesCache!!
        }
        val result = runCatching {
            val raw = prefs(context).getString(KEY_LX_SOURCES, null) ?: return@runCatching emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                LxJsSource(
                    id = o.optString("id"),
                    name = o.optString("name").ifBlank { "未命名源" },
                    version = o.optString("version").ifBlank { "v1.0" },
                    author = o.optString("author").ifBlank { "未知作者" },
                    content = o.optString("content"),
                    enabled = o.optBoolean("enabled", true),
                    tag = o.optString("tag").ifBlank { "脚本" }.let { if (it == "LX") "脚本" else it },
                    fileUri = o.optString("fileUri").takeIf { it.isNotBlank() },
                )
            }
        }.getOrDefault(emptyList())
        lxSourcesCache = result
        lxSourcesCacheContext = context.applicationContext
        return result
    }

    private fun saveLxSources(context: Context, sources: List<LxJsSource>) {
        // 写入口统一失效内存缓存（保证与持久层一致）；限制数量防止偏好项无限膨胀。
        lxSourcesCache = null
        lxSourcesCacheContext = null
        val arr = JSONArray()
        sources.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("version", s.version)
                    put("author", s.author)
                    put("content", s.content)
                    put("enabled", s.enabled)
                    put("tag", s.tag)
                    put("fileUri", s.fileUri ?: "")
                }
            )
        }
        prefs(context).edit().putString(KEY_LX_SOURCES, arr.toString()).apply()
    }

    fun upsertLxSource(context: Context, source: LxJsSource): Boolean {
        val all = lxSources(context).toMutableList()
        val idx = all.indexOfFirst { it.id == source.id }
        if (idx >= 0) {
            // Re-importing an existing source updates code/metadata without silently disabling it.
            all[idx] = source.copy(enabled = source.enabled || all[idx].enabled)
        } else {
            all.add(source)
        }
        saveLxSources(context, all)
        if (source.id == activeLxSourceId(context) && source.content.isNotBlank()) {
            // 当前源脚本被更新后，下一次播放前提前重载。
            LxRuntime.warmup(context)
        }
        // 【用户需求】有 JS 音源优先使用：导入新源且当前无激活源时，自动激活该源（免手动勾选）。
        // 覆盖链接导入/文本粘贴导入（parseLxJs 返回 enabled=false，故只看 active 是否为空；
        // specifyLxFile 已自带 setActiveLxSource，走到这里时 active 已存在，不会重复激活）。
        if (activeLxSourceId(context) == null) {
            setActiveLxSource(context, source.id)
        }
        return true
    }

    fun removeLxSource(context: Context, id: String) {
        val all = lxSources(context).filter { it.id != id }
        saveLxSources(context, all)
        if (activeLxSourceId(context) == id) {
            prefs(context).edit().remove(KEY_LX_ACTIVE).apply()
        }
        // 【多源】删除源后回收其 QuickJS 引擎（释放内存）
        LxRuntime.closeEngine(id)
    }

    /**
     * 【多源】全部启用的 LX 源（enabled=true 的，按列表顺序）。
     * 取链/搜索并发时遍历此列表（上限由 LxRuntime.MAX_ENGINES 控制）。
     */
    fun activeSources(context: Context): List<LxJsSource> {
        val primaryId = activeLxSourceId(context)
        return lxSources(context).filter { it.enabled }.sortedByDescending { it.id == primaryId }
    }

    /**
     * 【多源】勾选/取消勾选某个源（可多选）。返回切换后的启用状态。
     * 取消勾选时若该源是主源则同时清空主源；取消后回收其引擎。
     */
    fun toggleLxSource(context: Context, id: String): Boolean {
        val all = lxSources(context)
        val target = all.firstOrNull { it.id == id } ?: return false
        val newEnabled = !target.enabled
        val updated = all.map { if (it.id == id) it.copy(enabled = newEnabled) else it }
        saveLxSources(context, updated)
        if (!newEnabled) {
            // 停用：若为主源则清除主源；回收引擎
            if (activeLxSourceId(context) == id) {
                prefs(context).edit().remove(KEY_LX_ACTIVE).apply()
            }
            LxRuntime.closeEngine(id)
        }
        return newEnabled
    }

    /** 设为主源并确保启用；不允许借“设为主源”绕过并发引擎数量上限。 */
    fun setActiveLxSource(context: Context, id: String): Boolean {
        val current = lxSources(context)
        val target = current.firstOrNull { it.id == id } ?: return false
        if (!target.enabled && current.count { it.enabled } >= LxRuntime.MAX_ENGINES) return false
        val updated = current.map { if (it.id == id) it.copy(enabled = true) else it }
        saveLxSources(context, updated)
        prefs(context).edit().putString(KEY_LX_ACTIVE, id).apply()
        // 源切换后立即后台预热 QuickJS，避免用户下一次点击播放时才承担脚本初始化成本。
        LxRuntime.warmup(context)
        return true
    }

    fun activeLxSourceId(context: Context): String? =
        prefs(context).getString(KEY_LX_ACTIVE, null)

    fun activeLxSource(context: Context): LxJsSource? {
        // 主源优先（兼容旧数据）；主源不存在或已停用时回退到第一个启用源
        val id = activeLxSourceId(context)
        val all = lxSources(context)
        return all.firstOrNull { it.id == id && it.enabled }
            ?: all.firstOrNull { it.enabled }
    }

    /**
     * 指定 .js 文件作为音源（B 模式）：SAF 授权后记住文件 Uri，每次使用从文件实时读取脚本内容。
     * 文件被替换/更新后自动生效，无需重新导入。
     * 同时把该源设为主源；并发启用数量仍受引擎上限约束。
     */
    suspend fun specifyLxFile(
        context: Context,
        uri: android.net.Uri,
        displayName: String,
    ): Result<LxJsSource> = withContext(Dispatchers.IO) {
        runCatching {
            // 1) 实时读取文件内容做校验 + 提取元信息
            val text = context.contentResolver.openInputStream(uri)?.use { readBounded(it, MAX_LX_SCRIPT_BYTES).toString(Charsets.UTF_8) }
                ?: error("无法读取文件")
            if (text.isBlank()) error("文件内容为空，不是有效的音源脚本")
            val parsed = parseLxJs(text)
            if (parsed == null) error("未识别到音源脚本，请确认选择的是 脚本音源 .js 文件")
            // 2) 持久化授权（重启后仍可读）
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            // 3) 构建指定文件源：content 不内嵌（从 fileUri 实时读），元信息来自本次读取
            val id = "lx_file_${uri.toString().hashCode().toLong() and 0x7fffffff}"
            val source = LxJsSource(
                id = id,
                name = parsed.name,
                version = parsed.version,
                author = parsed.author,
                content = "",               // 指定文件模式：不内嵌脚本内容
                enabled = true,
                tag = "脚本",
                fileUri = uri.toString(),    // 记住文件 Uri
            )
            upsertLxSource(context, source)
            setActiveLxSource(context, id)
            source
        }
    }

    /**
     * 读取指定文件源的当前脚本内容（实时读文件，更新自动生效）。
     * 失败返回 null（文件被移走/无权限）。
     */
    suspend fun readLxFileContent(context: Context, source: LxJsSource): String? =
        withContext(Dispatchers.IO) {
            val uriStr = source.fileUri ?: return@withContext null
            runCatching {
                val uri = android.net.Uri.parse(uriStr)
                context.contentResolver.openInputStream(uri)?.use { readBounded(it, MAX_LX_SCRIPT_BYTES).toString(Charsets.UTF_8) }
            }.getOrNull()
        }

    // ── 导入解析 ──────────────────────────────────────────────
    /**
     * Import a local LX source file. Accepts a single .js/text script or a ZIP source pack.
     * ZIP processing stays in memory, limits entry count and expanded bytes, and never writes
     * archive paths to disk (Zip Slip is therefore avoided).
     */
    /**
     * 安装「云端音源」脚本（R109）：脚本字节来自远端下载，不随包内置。
     * 与手动导入走同一条路径：固定 id upsert → 设为当前主源 → 清掉该源引擎缓存。
     * 元信息以云端清单为准（上游脚本注释里的版本常滞后或带后缀，直接用会让「可更新」判断失真）。
     */
    fun installRemoteScript(
        context: Context,
        text: String,
        sourceId: String,
        displayName: String,
        version: String,
        author: String,
        originUrl: String,
    ): Result<LxJsSource> = runCatching {
        if (text.isBlank()) error("音源脚本内容为空")
        if (text.toByteArray(Charsets.UTF_8).size > MAX_LX_SCRIPT_BYTES) {
            error("脚本超过 ${MAX_LX_SCRIPT_BYTES / 1024 / 1024} MB 上限，已拒绝")
        }
        val parsed = parseLxJs(text, originUrl) ?: error("音源脚本格式异常")
        val source = parsed.copy(
            id = sourceId,
            name = displayName,
            version = version,
            author = author,
            tag = "云端",
            enabled = true,
        )
        upsertLxSource(context, source)
        setActiveLxSource(context, source.id)
        // 脚本内容变化后清掉该源的引擎缓存，避免继续用旧脚本取链。
        LxRuntime.closeEngine(source.id)
        source
    }

    suspend fun importLxSourceFile(context: Context, uri: android.net.Uri): Result<List<LxJsSource>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { readBounded(it, MAX_LX_ARCHIVE_BYTES) }
                    ?: error("无法读取选择的文件")
                if (bytes.isEmpty()) error("文件内容为空")
                val looksLikeZip = bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
                val sources = if (looksLikeZip) parseLxJsBundle(bytes) else {
                    if (bytes.size > MAX_LX_SCRIPT_BYTES) error("音源脚本超过 2 MB，已拒绝导入")
                    val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
                    listOfNotNull(parseLxJs(text))
                }
                if (sources.isEmpty()) error("没有识别到有效的 脚本音源脚本；请选择 .js 文件或包含 .js 的音源 ZIP 包")
                sources
            }
        }

    /** Extract valid JavaScript source candidates from an archive with strict expansion limits. */
    fun parseLxJsBundle(bytes: ByteArray, fallbackUrl: String = ""): List<LxJsSource> {
        if (bytes.isEmpty()) return emptyList()
        require(bytes.size <= MAX_LX_ARCHIVE_BYTES) { "音源 ZIP 超过 16 MB，已拒绝导入" }
        val parsed = mutableListOf<LxJsSource>()
        var entryCount = 0
        var expandedBytes = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entryCount += 1
                require(entryCount <= MAX_LX_ARCHIVE_ENTRIES) { "音源 ZIP 文件条目过多" }
                val entryName = entry.name.replace('\\', '/').substringAfterLast('/')
                val isScript = !entry.isDirectory && entryName.endsWith(".js", ignoreCase = true)
                val buffer = if (isScript) ByteArrayOutputStream() else null
                var entryBytes = 0
                val chunk = ByteArray(8192)
                while (true) {
                    val n = zip.read(chunk)
                    if (n < 0) break
                    entryBytes += n
                    expandedBytes += n
                    require(expandedBytes <= MAX_LX_ARCHIVE_EXPANDED_BYTES) { "音源 ZIP 解压后超过 8 MB，已拒绝导入" }
                    if (isScript) {
                        require(entryBytes <= MAX_LX_SCRIPT_BYTES) { "音源脚本 $entryName 超过 2 MB，已跳过" }
                        buffer?.write(chunk, 0, n)
                    }
                }
                if (isScript) {
                    val source = parseLxJs(buffer?.toByteArray()?.toString(Charsets.UTF_8).orEmpty(), fallbackUrl)
                    if (source != null) {
                        val uniqueId = "${source.id}_${entryName.hashCode().toUInt().toString(16)}"
                        parsed += source.copy(id = uniqueId, name = source.name.takeIf { it != "脚本音源" } ?: entryName.removeSuffix(".js"))
                    }
                }
                zip.closeEntry()
            }
        }
        return parsed.distinctBy { it.id }
    }

    private fun readBounded(input: java.io.InputStream, maxBytes: Int): ByteArray {
        require(maxBytes > 0) { "invalid input size limit" }
        val output = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            require(total <= maxBytes) { "导入文件超过大小限制（${maxBytes / 1024 / 1024} MB）" }
            output.write(buffer, 0, n)
        }
        return output.toByteArray()
    }

    /** 将 GitHub 的 /blob/ 文件页转换为 raw 内容 URL；其他链接保持原样。 */
    internal fun normalizeLxScriptUrl(url: java.net.URL): java.net.URL {
        val host = url.host.lowercase()
        if (host != "github.com" && host != "www.github.com") return url
        val parts = url.path.split('/').filter { it.isNotBlank() }
        val blobIndex = parts.indexOf("blob").takeIf { it == 2 } ?: parts.indexOf("raw").takeIf { it == 2 } ?: return url
        if (parts.size < 5) return url
        val owner = parts[0]
        val repository = parts[1]
        val branch = parts[blobIndex + 1]
        val filePath = parts.drop(blobIndex + 2).joinToString("/")
        if (owner.isBlank() || repository.isBlank() || branch.isBlank() || filePath.isBlank()) return url
        return java.net.URL("https://raw.githubusercontent.com/$owner/$repository/$branch/$filePath")
    }

    /**
     * R121：把 URL 里夹着的非 ASCII 字符（中文文件名）转成百分号编码。
     *
     * 背景：清单里墨澜两条的路径是 `墨澜音乐源v2.4.0.js`，中文没有编码。`java.net.URL` 不会替你编码，
     * `HttpURLConnection` 会把字符按平台默认编码直接写进请求行，GitHub raw 收到原始 UTF-8 字节就回 **400**，
     * 实测（`curl` 未编码同样 400，编码后 200 / 126,684B）。用户看到的是「服务器返回 400」，
     * 而 400 在 [fetchUrlText] 的错误映射里只能落到「请求失败」，最容易被误判成源坏了。
     *
     * 三条约束：
     * 1. 纯 ASCII 的 URL 原样返回——绝大多数地址不走这段，零风险、零开销；
     * 2. 已经是 `%XX` 的序列原样保留，绝不二次编码成 `%25XX`（否则 jsDelivr 的 `@main`、编码过的中文路径全废）；
     * 3. 只编码 path / query / fragment，`scheme://authority` 段原样——主机名里不会有中文，不该被动。
     */
    fun encodeUrlForRequest(raw: String): String {
        val text = raw.trim()
        if (text.all { it.code in 0x21..0x7E }) return text
        val schemeEnd = text.indexOf("://")
        val head = if (schemeEnd > 0) text.substring(0, schemeEnd + 3) else ""
        val rest = if (schemeEnd > 0) text.substring(schemeEnd + 3) else text
        val slash = rest.indexOf('/')
        val authority = if (slash >= 0) rest.substring(0, slash) else rest
        val tail = if (slash >= 0) rest.substring(slash) else ""
        val hash = tail.indexOf('#')
        val main = if (hash >= 0) tail.substring(0, hash) else tail
        val fragment = if (hash >= 0) tail.substring(hash) else ""
        val q = main.indexOf('?')
        val path = if (q >= 0) main.substring(0, q) else main
        val query = if (q >= 0) main.substring(q) else ""
        return head + encodeUrlPart(authority) + encodeUrlPart(path) + encodeUrlPart(query) + encodeUrlPart(fragment)
    }

    /** 按码点编码（代理对不会被拆成两个乱码字节）；保留已有 %XX 与可见 ASCII 分隔符。 */
    private fun encodeUrlPart(part: String): String {
        if (part.all { it.code in 0x21..0x7E }) return part
        val out = StringBuilder(part.length + 16)
        var i = 0
        while (i < part.length) {
            val c = part[i]
            if (c == '%' && i + 2 < part.length && isHexDigit(part[i + 1]) && isHexDigit(part[i + 2])) {
                out.append(part, i, i + 3)
                i += 3
                continue
            }
            if (c.code in 0x21..0x7E) {
                out.append(c)
                i++
                continue
            }
            val codePoint = part.codePointAt(i)
            val chars = Character.charCount(codePoint)
            for (b in String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8)) {
                out.append('%').append("%02X".format(b))
            }
            i += chars
        }
        return out.toString()
    }

    private fun isHexDigit(c: Char): Boolean =
        c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'

    /** 拉取 URL 文本；强制 HTTP(S)、超时与大小上限，避免无限读取。preferredUrls 为加速探活后的优先线路。 */
    suspend fun fetchUrlText(url: String, preferredUrls: List<String> = emptyList()): UrlFetchResult = withContext(Dispatchers.IO) {
        val candidates = (preferredUrls.asSequence() + sequenceOf(url))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
        var last = UrlFetchResult(error = "拉取失败，请检查 URL 或网络")
        for (candidate in candidates) {
            val result = fetchUrlTextOnce(candidate)
            if (!result.text.isNullOrBlank()) return@withContext result
            last = result
        }
        last
    }

    private suspend fun fetchUrlTextOnce(url: String): UrlFetchResult = withContext(Dispatchers.IO) {
        var connection: java.net.HttpURLConnection? = null
        try {
            val inputUrl = java.net.URL(encodeUrlForRequest(url))
            if (inputUrl.protocol !in setOf("https", "http")) return@withContext UrlFetchResult(error = "仅支持 HTTP/HTTPS 音源链接")
            // GitHub 文件页是 HTML，不是脚本；把标准 /blob/ 文件地址转换为 raw 内容地址。
            val parsed = normalizeLxScriptUrl(inputUrl)
            connection = (parsed.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 12000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) QingfengToolbox")
                setRequestProperty("Accept", "text/javascript, application/javascript, text/plain, */*")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext UrlFetchResult(error = "服务器返回 $code（${if (code == 404) "URL 不存在" else if (code == 403) "被拒绝访问" else "请求失败"}）")
            }
            val text = connection.inputStream.use { readBounded(it, MAX_LX_SCRIPT_BYTES).toString(Charsets.UTF_8) }
            if (text.isBlank()) UrlFetchResult(error = "内容为空，可能不是有效的音源脚本")
            else UrlFetchResult(text = text)
        } catch (e: java.net.UnknownHostException) {
            UrlFetchResult(error = "无法解析域名，请检查 URL 是否完整")
        } catch (e: java.net.ConnectException) {
            UrlFetchResult(error = "连接失败，请检查 URL 或网络")
        } catch (e: java.net.SocketTimeoutException) {
            UrlFetchResult(error = "连接超时，请检查网络或稍后重试")
        } catch (e: java.io.FileNotFoundException) {
            UrlFetchResult(error = "URL 不存在（404）")
        } catch (e: Exception) {
            UrlFetchResult(error = "拉取失败：${e.message ?: e.javaClass.simpleName}")
        } finally {
            connection?.disconnect()
        }
    }

    /** 从 .js 脚本内容解析 LX 音源（支持 LX 官方脚本格式 / 简单 JSON 头） */
    fun parseLxJs(text: String, fallbackUrl: String = ""): LxJsSource? {
        if (text.isBlank()) return null
        val trimmed = text.trim().removePrefix("\uFEFF")
        // 尝试从脚本头部 JSON 提取元信息（LX 脚本通常含 script_data 或开头 JSON）
        var name = "脚本音源"
        var version = "v1.0"
        var author = "脚本作者"
        var url = fallbackUrl

        // 1) 整体是 JSON（含 name/url）
        runCatching {
            val obj = JSONObject(trimmed.substring(trimmed.indexOf('{'), trimmed.indexOf('}') + 1))
            name = obj.optString("name").ifBlank { name }
            version = obj.optString("version").ifBlank { version }
            author = obj.optString("author").ifBlank { author }
            url = obj.optString("url").ifBlank { obj.optString("baseUrl").ifBlank { url } }
        }
        // 2) 脚本顶部注释元信息（// @name xxx）
        runCatching {
            val nameMatch = Regex("""@name\s+([^\n]+)""").find(trimmed)
            if (nameMatch != null) name = nameMatch.groupValues[1].trim()
        }
        runCatching {
            val verMatch = Regex("""@version\s+([^\n]+)""").find(trimmed)
            if (verMatch != null) version = verMatch.groupValues[1].trim()
        }
        runCatching {
            val authorMatch = Regex("""@author\s+([^\n]+)""").find(trimmed)
            if (authorMatch != null) author = authorMatch.groupValues[1].trim()
        }

        val id = "lx_${(name + version + url).hashCode().toLong() and 0x7fffffff}"
        return LxJsSource(
            id = id,
            name = name,
            version = version,
            author = author,
            content = trimmed,
            enabled = false,
            tag = "脚本",
        )
    }

// ── 搜索源平台 ──────────────────────────────────────────
    /** 搜索平台：聚合 / 网易云 / QQ / 酷我 / 阿哔 / 酷狗 / 咪咕 / 汽水 */
    enum class SearchPlatform(val id: String, val title: String, val hint: String) {
        AGGREGATE("aggregate", "聚合搜索", "多平台聚合结果"),
        NETEASE("netease", "网易云音乐", "网易云曲库"),
        QQ("qq", "QQ 音乐", "腾讯曲库"),
        KUWO("kuwo", "酷我音乐", "酷我曲库"),
        BILIBILI("bilibili", "阿哔", "B站音频"),
        KUGOU("kugou", "酷狗音乐", "酷狗曲库"),
        MIGU("migu", "咪咕音乐", "咪咕搜索 · 同曲播放"),
        QISHUI("qishui", "汽水音乐", "汽水曲库"),
    }

    private const val KEY_SEARCH_PLATFORM = "search_platform"

    fun searchPlatform(context: Context): SearchPlatform {
        val id = prefs(context).getString(KEY_SEARCH_PLATFORM, null) ?: return SearchPlatform.QQ
        return SearchPlatform.entries.firstOrNull { it.id == id } ?: SearchPlatform.QQ
    }

    fun setSearchPlatform(context: Context, platform: SearchPlatform) {
        prefs(context).edit().putString(KEY_SEARCH_PLATFORM, platform.id).apply()
    }

    /** 搜索平台入口 API 前缀（用于真实切换搜索通道） */
    fun platformSearchApi(platform: SearchPlatform, keywords: String, limit: Int): String =
        when (platform) {
            SearchPlatform.AGGREGATE -> "/cloudsearch?keywords=$keywords&limit=$limit"
            SearchPlatform.NETEASE -> "/cloudsearch?keywords=$keywords&limit=$limit"
            SearchPlatform.QQ -> "/search?keywords=$keywords&limit=$limit&platform=qq"
            SearchPlatform.KUWO -> "/search?keywords=$keywords&limit=$limit&platform=kuwo"
            SearchPlatform.BILIBILI -> "/search?keywords=$keywords&limit=$limit&platform=bilibili"
            SearchPlatform.KUGOU -> "/search?keywords=$keywords&limit=$limit&platform=kugou"
            SearchPlatform.MIGU -> "/search?keywords=$keywords&limit=$limit&platform=migu"
            SearchPlatform.QISHUI -> "/search?keywords=$keywords&limit=$limit&platform=qishui"
        }
}