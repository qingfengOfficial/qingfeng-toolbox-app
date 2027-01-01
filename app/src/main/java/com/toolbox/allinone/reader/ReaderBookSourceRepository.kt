package com.toolbox.allinone.reader

import android.content.Context
import android.net.Uri
import io.legado.app.data.entities.BaseBook
import io.legado.app.model.analyzeRule.AnalyzeRule
import io.legado.app.model.analyzeRule.RuleDataInterface
import io.legado.app.help.BookHelp
import io.legado.app.utils.StringUtils
import io.legado.app.utils.htmlFormat
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** 书源链路统一日志标签（文件级常量，Repository 与 Engine 共用） */
private val logTag = "Repo"


/** Per-operation Legado variables with a stable source namespace for CookieStore/CacheManager. */
private class ReaderSourceRuleData(private val sourceId: String) : RuleDataInterface, BaseBook {
    override val variableMap: HashMap<String, String> = hashMapOf()

    // AnalyzeRule 把 ruleData 当作 book 暴露给 JS；实现 BaseBook 后 book.name / book.bookUrl
    // 这类常见脚本才能取到值，而不是因为 book == null 直接失败。
    override var name: String = ""
    override var author: String = ""
    override var bookUrl: String = ""
    override var kind: String? = null
    override var wordCount: String? = null
    override var infoHtml: String? = null
    override var tocHtml: String? = null

    override fun putVariable(key: String, value: String?) {
        if (value == null) variableMap.remove(key) else variableMap[key] = value
    }

    override fun getUserNameSpace(): String = "qf-reader-source:$sourceId"
}

/**
 * Local book-source manager with a permissive Legado-compatible JSON import format.
 * Raw rules and unknown fields are preserved; rule evaluation is deferred until the user
 * invokes a source operation and runs through the bundled Legado AnalyzeRule runtime.
 */
class ReaderBookSourceRepository(context: Context) {
    internal val appContext = context.applicationContext
    internal val credentialStore = ReaderSourceCredentialStore(appContext)
    private val prefs = appContext.getSharedPreferences("reader_custom_book_sources_v1", Context.MODE_PRIVATE)
    private val cacheDirectory = java.io.File(appContext.filesDir, "reader-custom-source-cache").apply { mkdirs() }

    /**
     * `get(id)` is called by every search/detail/TOC/chapter operation. Re-reading and
     * re-parsing all imported sources (220 in the current library) on each call made the reader
     * unusable. Keep one immutable snapshot; persist() invalidates it.
     */
    @Volatile private var cachedSources: List<ReaderBookSource>? = null

    // 引擎池会按 LRU 淘汰，重新创建引擎时不应重新解析 Cookie 存储。
    private val cookieStores = java.util.concurrent.ConcurrentHashMap<String, ReaderPersistentCookieStore>()

    internal fun createCookieStore(sourceId: String): ReaderPersistentCookieStore =
        cookieStores.computeIfAbsent(sourceId) { ReaderPersistentCookieStore(appContext, it) }

    @Synchronized
    fun all(): List<ReaderBookSource> {
        cachedSources?.let { return it }
        val loaded = runCatching {
            val array = JSONArray(prefs.getString(KEY_SOURCES, "[]") ?: "[]")
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val raw = item.optString("rawJson")
                    val parsed = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                    // Keep the original source JSON, but use Legado's own model to expose both old and
                    // new source formats consistently. A malformed/incomplete source remains visible.
                    val storedId = item.optString("id").takeIf { it.isNotBlank() }
                    val storedUrl = item.optString("sourceUrl").trim()
                    val storedEnabled = if (item.has("enabled")) item.optBoolean("enabled") else null
                    val metadata = ReaderLegadoBookSourceAdapter.metadata(
                        rawJson = raw,
                        fallbackUrl = storedUrl,
                        fallbackName = parsed.optString("name"),
                        fallbackEnabled = storedEnabled,
                    )
                    val url = metadata.sourceUrl.ifBlank { storedId ?: "qf-imported-${i + 1}" }
                    val name = metadata.name.ifBlank { "未命名书源 ${i + 1}" }
                    add(
                        ReaderBookSource(
                            id = storedId ?: sourceId(url),
                            sourceUrl = url,
                            name = name,
                            group = metadata.group,
                            searchUrl = metadata.searchUrl,
                            enabled = metadata.enabled,
                            priority = item.optInt("priority", 0),
                            rawJson = raw,
                            features = ReaderLegadoBookSourceAdapter.featureRules(raw),
                        )
                    )
                }
            }.sortedWith(compareByDescending<ReaderBookSource> { it.priority }.thenBy { it.name.lowercase(Locale.ROOT) })
        }.getOrNull() ?: return emptyList()
        cachedSources = loaded
        return loaded
    }

    fun get(id: String): ReaderBookSource? = all().firstOrNull { it.id == id || it.sourceUrl == id }

    /** Import strategy for entries whose bookSourceUrl already exists. */
    enum class DuplicateMode { SKIP, UPDATE, KEEP }

    @Synchronized
    fun importText(input: String, duplicateMode: DuplicateMode = DuplicateMode.UPDATE): BookSourceImportResult {
        val text = input.trim().removePrefix("\uFEFF")
        if (text.isBlank()) return BookSourceImportResult(0, 0, listOf("内容为空"))
        val parsed = try {
            org.json.JSONTokener(text).nextValue()
        } catch (failure: Exception) {
            return BookSourceImportResult(0, 0, listOf("无法读取 JSON：${failure.message.orEmpty().take(120)}"))
        }
        val items = extractSourceObjects(parsed)
        if (items.isEmpty()) return BookSourceImportResult(0, 0, listOf("没有识别到可保存的 JSON 对象；原内容未修改"))

        val current = all().toMutableList()
        val existingByUrl = current.groupBy { it.sourceUrl }.toMutableMap()
        var imported = 0
        var updated = 0
        var skipped = 0
        val messages = mutableListOf<String>()
        items.forEachIndexed { index, raw ->
            val originalRaw = raw.toString()
            val metadata = ReaderLegadoBookSourceAdapter.metadata(originalRaw)
            val rawUrl = metadata.sourceUrl.trim().trimEnd('/')
            val url = rawUrl.ifBlank { "qf-imported://${java.util.UUID.randomUUID()}" }
            val oldMatches = existingByUrl[url].orEmpty()
            if (oldMatches.isNotEmpty() && duplicateMode == DuplicateMode.SKIP) {
                skipped++
                return@forEachIndexed
            }
            if (oldMatches.isNotEmpty() && duplicateMode == DuplicateMode.UPDATE) {
                val old = oldMatches.last()
                val replacement = old.copy(
                    sourceUrl = url,
                    name = metadata.name.ifBlank { "未命名书源 ${index + 1}" },
                    group = metadata.group,
                    searchUrl = metadata.searchUrl,
                    enabled = metadata.enabled,
                    rawJson = originalRaw,
                    features = ReaderLegadoBookSourceAdapter.featureRules(originalRaw),
                )
                val position = current.indexOfFirst { it.id == old.id }
                if (position >= 0) current[position] = replacement
                existingByUrl[url] = listOf(replacement)
                updated++
            } else {
                val id = if (oldMatches.isNotEmpty() || rawUrl.isBlank() || duplicateMode == DuplicateMode.KEEP) "${sourceId(url)}#${java.util.UUID.randomUUID()}" else sourceId(url)
                val addedSource = ReaderBookSource(
                    id = id,
                    sourceUrl = url,
                    name = metadata.name.ifBlank { "未命名书源 ${index + 1}" },
                    group = metadata.group,
                    searchUrl = metadata.searchUrl,
                    enabled = metadata.enabled,
                    priority = 0,
                    rawJson = originalRaw,
                    features = ReaderLegadoBookSourceAdapter.featureRules(originalRaw),
                )
                current += addedSource
                existingByUrl[url] = existingByUrl[url].orEmpty() + addedSource
                imported++
            }
        }
        persist(current)
        ReaderLog.i(logTag, "书源导入完成：新增 $imported / 更新 $updated / 跳过 $skipped")
        if (skipped > 0) messages += "跳过重复项 $skipped 个"
        messages += "未执行书源有效性校验；规则和未知字段按原始 JSON 保存，搜索时再处理。"
        return BookSourceImportResult(imported, updated, messages)
    }

    /** Parse common containers without requiring any particular source fields. */
    private fun extractSourceObjects(value: Any?): List<JSONObject> {
        val result = mutableListOf<JSONObject>()
        fun walk(node: Any?, nested: Boolean = false) {
            when (node) {
                is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i), true)
                is JSONObject -> {
                    val knownContainers = listOf("bookSources", "sources", "bookSourceList", "data", "list", "result", "items")
                    val containerValues = knownContainers.mapNotNull { key -> node.opt(key) }
                    val looksLikeSource = node.has("bookSourceUrl") || node.has("searchUrl") || node.has("ruleSearch") ||
                        node.has("ruleSearchUrl") || node.has("ruleSearchList") || node.has("bookSourceName") ||
                        node.has("ruleBookInfo") || node.has("ruleBookName") || node.has("ruleBookContent") ||
                        node.has("ruleContent") || node.has("ruleToc") || node.has("ruleChapterList")
                    if (looksLikeSource || containerValues.isEmpty()) result += node
                    if (containerValues.isNotEmpty()) containerValues.forEach { walk(it, true) }
                    if (!looksLikeSource && containerValues.isEmpty() && !nested) {
                        val keys = node.keys()
                        while (keys.hasNext()) {
                            val child = node.opt(keys.next())
                            if (child is JSONArray || child is JSONObject) walk(child, true)
                        }
                    }
                }
            }
        }
        walk(value)
        // Avoid repeated references in wrapper objects while preserving identical entries in arrays.
        return result
    }

    private fun firstNonBlank(source: JSONObject, vararg keys: String): String =
        keys.firstNotNullOfOrNull { key -> source.optString(key).trim().takeIf { it.isNotBlank() && it != "null" } }.orEmpty()

    fun previewImportText(input: String): BookSourceImportPreview {
        val text = input.trim().removePrefix("\uFEFF")
        if (text.isBlank()) return BookSourceImportPreview(0, emptyList(), 0, listOf("内容为空"))
        val parsed = try {
            org.json.JSONTokener(text).nextValue()
        } catch (failure: Exception) {
            return BookSourceImportPreview(0, emptyList(), 0, listOf("JSON 无法解析：${failure.message.orEmpty().take(120)}"))
        }
        val candidates = extractSourceObjects(parsed)
        if (candidates.isEmpty()) return BookSourceImportPreview(0, emptyList(), 0, listOf("未识别到 JSON 对象"))
        val current = all().groupBy { it.sourceUrl }
        val previews = candidates.mapIndexed { index, item ->
            val metadata = ReaderLegadoBookSourceAdapter.metadata(item.toString())
            val url = metadata.sourceUrl.ifBlank { "qf-imported://local/${index + 1}" }
            BookSourcePreviewItem(
                name = metadata.name.ifBlank { "未命名书源 ${index + 1}" },
                sourceUrl = url,
                group = metadata.group,
                searchUrl = metadata.searchUrl,
                features = ReaderLegadoBookSourceAdapter.featureRules(item.toString()),
            )
        }
        val added = previews.count { current[it.sourceUrl].isNullOrEmpty() }
        val updated = previews.size - added
        return BookSourceImportPreview(
            inputCount = candidates.size,
            validSources = previews,
            invalidCount = 0,
            messages = listOf("宽松导入模式：不检查必填字段或规则可用性；重复项处理方式可在下方选择。"),
            newCount = added,
            updateCount = updated,
        )
    }

    suspend fun fetchImportTextFromUrl(address: String, preferredUrls: List<String> = emptyList()): String = withContext(Dispatchers.IO) {
        val target = normalizeReaderBookSourceGithubUrl(address)
        require(target.length <= 2048 && (target.startsWith("https://", true) || target.startsWith("http://", true))) {
            "请输入有效的 HTTP/HTTPS 书源 JSON 地址"
        }
        // 依次尝试：加速探活排序后的线路（若有）→ 原地址 → 多镜像候选（jsdelivr 多子域），任一成功即返回；
        // 失败信息逐条累积，全部失败时抛出带明细的异常，便于 UI 展示到底哪个域名不通。
        val preferred = preferredUrls.map { it.trim() }.filter {
            it.length <= 2048 && (it.startsWith("https://", true) || it.startsWith("http://", true))
        }
        val candidates = (preferred.asSequence() + sequenceOf(target) + mirrorCandidates(target)).distinct().toList()
        ReaderLog.i(logTag, "书源导入地址探测：${candidates.size} 个候选（${if (preferred.isNotEmpty()) "加速排序+" else ""}原地址+镜像）")
        val failures = mutableListOf<String>()
        for (candidate in candidates) {
            try {
                val timeoutBase = candidate == target
                val text = fetchImportContent(
                    candidate,
                    connectTimeoutMs = if (timeoutBase || preferred.isNotEmpty()) 10_000 else 8_000,
                    readTimeoutMs = if (timeoutBase || preferred.isNotEmpty()) 12_000 else 10_000,
                )
                ReaderLog.i(logTag, "书源导入成功：$candidate（${text.length} 字符）")
                return@withContext text
            } catch (failure: Exception) {
                val host = runCatching { java.net.URI(candidate).host }.getOrDefault(candidate)
                ReaderLog.w(logTag, "书源导入失败：$host → ${failure.message.orEmpty().take(80)}")
                failures += "$host: ${failure.message.orEmpty().take(80)}"
            }
        }
        throw IllegalStateException("所有地址均不可达：" + failures.joinToString("；"))
    }

    /**
     * 云端书源：Yiove 公开书源库列表 / 搜索（仅读取元信息，不自动导入）。
     * 非官方接口，失败时由 UI 提示并保留内置精选书源与 URL 导入兜底。
     */
    suspend fun cloudBookSources(
        keyword: String,
        page: Int,
        pageSize: Int = READER_CLOUD_BOOK_SOURCE_PAGE_SIZE,
    ): ReaderCloudBookSourcePage = withContext(Dispatchers.IO) {
        val safePage = page.coerceIn(1, 5000)
        val safeSize = pageSize.coerceIn(1, 30)
        val query = keyword.trim().take(48)
        val address = if (query.isBlank()) {
            "$READER_CLOUD_BOOK_SOURCE_API/shuyuan/book-sources?page=$safePage&page_size=$safeSize"
        } else {
            "$READER_CLOUD_BOOK_SOURCE_API/shuyuan/search?search_key=" +
                URLEncoder.encode(query, "UTF-8") +
                "&search_type=book-sources&page=$safePage&page_size=$safeSize"
        }
        val text = fetchImportContent(address, connectTimeoutMs = 10_000, readTimeoutMs = 15_000)
        val root = runCatching { JSONObject(text) }.getOrElse { failure ->
            throw IllegalStateException("云端书源返回格式异常：${failure.message.orEmpty().take(80)}")
        }
        val array = root.optJSONArray("items") ?: JSONArray()
        val items = buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val itemId = obj.optString("id").trim()
                if (itemId.isBlank()) continue
                add(
                    ReaderCloudBookSourceItem(
                        id = itemId,
                        name = obj.optCloudText("name").ifBlank { "未命名书源" },
                        url = obj.optCloudText("url"),
                        description = obj.optCloudText("description"),
                        valid = obj.optBoolean("is_valid", true),
                        views = obj.optInt("view_total", 0),
                        addedText = formatReaderCloudBookSourceDate(obj.optLong("create_time", 0L)),
                    )
                )
            }
        }
        ReaderCloudBookSourcePage(
            items = items,
            total = root.optInt("total", items.size).coerceAtLeast(items.size),
            page = root.optInt("page", safePage).coerceAtLeast(1),
            size = safeSize,
            pages = root.optInt("pages", if (items.isEmpty()) 0 else safePage).coerceAtLeast(0),
        )
    }

    /** 云端书源：读取单条书源的导入 JSON；仍然只进入现有预览确认流程。 */
    suspend fun cloudBookSourceImportText(id: String): String = withContext(Dispatchers.IO) {
        val safeId = id.trim()
        require(safeId.length in 4..80 && safeId.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
            "无效的云端书源编号"
        }
        fetchImportTextFromUrl(readerCloudBookSourceImportUrl(safeId))
    }

    /**
     * 生成大陆可达的镜像候选：bitbucket / raw.githubusercontent → jsdelivr CDN 多子域。
     * 按可用性排序（fastly / gcore / cloudflare / cdn），避免单一域名被墙导致导入全断。
     */
    private fun mirrorCandidates(target: String): List<String> {
        val ghPath = when {
            target.startsWith("https://bitbucket.org/", true) -> {
                val rest = target.substring("https://bitbucket.org/".length)
                val parts = rest.split('/')
                // bitbucket.org/{owner}/{repo}/raw/{branch}/{path...}
                if (parts.size >= 4 && parts[2].equals("raw", true)) {
                    "${parts[0]}/${parts[1]}@${parts[3]}/${parts.drop(4).joinToString("/")}"
                } else null
            }
            target.startsWith("https://raw.githubusercontent.com/", true) -> {
                val rest = target.substring("https://raw.githubusercontent.com/".length)
                val parts = rest.split('/')
                // raw.githubusercontent.com/{owner}/{repo}/{branch}/{path...}
                if (parts.size >= 3) {
                    "${parts[0]}/${parts[1]}@${parts[2]}/${parts.drop(3).joinToString("/")}"
                } else null
            }
            else -> null
        }
        if (ghPath.isNullOrBlank()) return emptyList()
        // jsdelivr 多子域，任一可达即整体可用；顺序即探测优先级
        return listOf(
            "https://fastly.jsdelivr.net/gh/$ghPath",
            "https://gcore.jsdelivr.net/gh/$ghPath",
            "https://cloudflare.jsdelivr.net/gh/$ghPath",
            "https://cdn.jsdelivr.net/gh/$ghPath",
        )
    }

    suspend fun importFromUrl(address: String): BookSourceImportResult = withContext(Dispatchers.IO) {
        val target = address.trim()
        if (target.length > 2048 || !(target.startsWith("https://", true) || target.startsWith("http://", true))) {
            return@withContext BookSourceImportResult(0, 0, listOf("请输入有效的 HTTP/HTTPS 书源 JSON 地址"))
        }
        val body = try {
            fetchImportTextFromUrl(target)
        } catch (failure: Exception) {
            return@withContext BookSourceImportResult(0, 0, listOf("读取书源失败：${failure.message.orEmpty().take(120)}"))
        }
        importText(body)
    }

    @Synchronized
    fun updateRules(id: String, input: String): List<String> {
        val existing = get(id) ?: return listOf("找不到需要编辑的书源")
        val parsed = runCatching { org.json.JSONTokener(input.trim().removePrefix("\uFEFF")).nextValue() }.getOrNull()
        val raw = parsed as? JSONObject ?: return listOf("编辑器只接受单个 JSON 对象，请勿粘贴数组")
        // No source-rule validation: preserve incomplete and unfamiliar rules. Keep identity stable.
        val normalizedUrl = raw.optString("bookSourceUrl").trim().trimEnd('/').ifBlank { existing.sourceUrl }
        val normalized = JSONObject(raw.toString())
        if (!normalized.has("bookSourceUrl") && !existing.sourceUrl.startsWith("qf-imported://")) {
            normalized.put("bookSourceUrl", existing.sourceUrl)
        }
        val updated = existing.copy(
            sourceUrl = normalizedUrl,
            name = normalized.optString("bookSourceName").trim(),
            group = normalized.optString("bookSourceGroup").trim(),
            searchUrl = normalized.optString("searchUrl").trim(),
            rawJson = normalized.toString(),
            features = inspectFeatures(normalized),
        )
        persist(all().map { if (it.id == id) updated else it })
        return emptyList()
    }

    private fun fetchImportContent(
        address: String,
        connectTimeoutMs: Int = 10_000,
        readTimeoutMs: Int = 12_000,
    ): String {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            // 浏览器 UA + 常见 Referer，降低 CDN 边缘对非浏览器客户端的限速/拒绝概率
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
            setRequestProperty("Accept-Encoding", "identity")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("HTTP $code")
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (output.size() > 2_000_000) error("响应内容超过 2MB 安全上限")
                    output.write(buffer, 0, read)
                }
            }
            val charsetName = Regex("(?i)charset=([^; ]+)").find(connection.contentType.orEmpty())?.groupValues?.getOrNull(1)
            val charset = runCatching { if (charsetName.isNullOrBlank()) Charsets.UTF_8 else java.nio.charset.Charset.forName(charsetName.trim('\"', '\'')) }.getOrDefault(Charsets.UTF_8)
            val text = String(output.toByteArray(), charset)
            // 前置校验：必须是可解析的 JSON（数组或对象），否则直接报错，避免导入阶段才失败
            val trimmed = text.trim().removePrefix("\uFEFF")
            val parsed = runCatching { org.json.JSONTokener(trimmed).nextValue() }.getOrNull()
                ?: error("内容不是有效的 JSON（可能返回了 HTML 或错误页）")
            if (parsed !is org.json.JSONArray && parsed !is org.json.JSONObject) {
                error("内容不是书源 JSON（顶层既不是数组也不是对象）")
            }
            return text
        } finally {
            connection.disconnect()
        }
    }

    @Synchronized
    fun setEnabled(id: String, enabled: Boolean) = update(id) { it.copy(enabled = enabled) }

    @Synchronized
    fun setPriority(id: String) {
        val sorted = all().map { it.copy(priority = if (it.id == id) 100 else 0) }
        persist(sorted)
    }

    @Synchronized
    fun remove(id: String) = persist(all().filterNot { it.id == id })

    @Synchronized
    fun updateName(id: String, newName: String): Boolean {
        val safeName = newName.trim().take(80)
        if (safeName.isBlank()) return false
        val found = all().any { it.id == id }
        if (!found) return false
        val updated = all().map { source ->
            if (source.id != id) source else {
                val raw = JSONObject(source.rawJson).put("bookSourceName", safeName)
                source.copy(name = safeName, rawJson = raw.toString())
            }
        }
        persist(updated)
        return true
    }

    private fun update(id: String, transform: (ReaderBookSource) -> ReaderBookSource) {
        persist(all().map { if (it.id == id) transform(it) else it })
    }

    private fun persist(sources: List<ReaderBookSource>) {
        val arr = JSONArray()
        sources.forEach { source ->
            arr.put(JSONObject().apply {
                put("id", source.id)
                put("sourceUrl", source.sourceUrl)
                put("rawJson", source.rawJson)
                put("enabled", source.enabled)
                put("priority", source.priority)
            })
        }
        prefs.edit().putString(KEY_SOURCES, arr.toString()).apply()
        cachedSources = null
    }

    /**
     * Non-blocking source diagnosis. This deliberately reports runtime risks instead of
     * rejecting imported JSON: unfamiliar/missing fields must remain importable.
     */
    fun diagnoseSource(sourceId: String): ReaderSourceDiagnostics {
        val source = get(sourceId) ?: return ReaderSourceDiagnostics(
            sourceName = "未知书源",
            sourceUrl = sourceId,
            findings = listOf(ReaderSourceDiagnosticFinding("找不到书源", "该书源可能已删除；请刷新书源列表。", ReaderDiagnosticLevel.ERROR)),
        )
        val findings = mutableListOf<ReaderSourceDiagnosticFinding>()
        val rawConfig = runCatching { JSONObject(source.rawJson) }.getOrNull()
        if (rawConfig == null) {
            findings += ReaderSourceDiagnosticFinding("JSON 无法解析", "保存的原始数据不是有效 JSON。重新导入或编辑原始 JSON。", ReaderDiagnosticLevel.ERROR)
            return ReaderSourceDiagnostics(source.name, source.sourceUrl, findings)
        }
        // Diagnostics inspect the same normalized Legado model that runtime operations consume.
        // This recognizes legacy fields such as ruleSearchUrl/ruleSearchList without rewriting rawJson.
        val config = ReaderLegadoBookSourceAdapter.runtimeConfig(
            rawJson = source.rawJson,
            fallbackUrl = source.sourceUrl,
            fallbackName = source.name,
            fallbackEnabled = source.enabled,
            fallbackPriority = source.priority,
            sourceId = source.id,
        )

        val uri = runCatching { java.net.URI(source.sourceUrl) }.getOrNull()
        val urlUsable = uri != null && (uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) && !uri.host.isNullOrBlank()
        if (!urlUsable) {
            findings += ReaderSourceDiagnosticFinding("来源地址不完整", "当前地址不是可直接请求的 HTTP/HTTPS 地址；此项不影响导入，但搜索时可能失败。", ReaderDiagnosticLevel.ERROR)
        } else {
            findings += ReaderSourceDiagnosticFinding("来源地址格式正常", "已识别 HTTP/HTTPS 地址；这不代表站点当前可访问。", ReaderDiagnosticLevel.INFO)
        }
        if (!source.enabled) findings += ReaderSourceDiagnosticFinding("书源已停用", "先在书源卡片开启开关，再尝试搜索。", ReaderDiagnosticLevel.WARNING)

        val search = config.optJSONObject("ruleSearch")
        val searchUrl = source.searchUrl.ifBlank { search?.optString("url").orEmpty() }.trim()
        if (searchUrl.isBlank()) {
            findings += ReaderSourceDiagnosticFinding("未配置搜索入口", "searchUrl 或 ruleSearch.url 为空；可以导入和保存，但搜索通常无法启动。", ReaderDiagnosticLevel.ERROR)
        }
        if (search == null) {
            findings += ReaderSourceDiagnosticFinding("缺少搜索规则组", "没有 ruleSearch；如果当前来源只用于书籍详情/直链阅读，可忽略。", ReaderDiagnosticLevel.WARNING)
        } else {
            listOf("bookList" to "搜索结果列表", "name" to "书名提取", "bookUrl" to "书籍地址提取").forEach { (key, label) ->
                if (search.optString(key).isBlank()) {
                    findings += ReaderSourceDiagnosticFinding("缺少 $label 规则", "ruleSearch.$key 为空；对应搜索结果可能无法显示或打开。", ReaderDiagnosticLevel.WARNING)
                }
            }
        }
        val requestOptions = Regex(",\\s*(\\{[\\s\\S]*\\})\\s*$").find(searchUrl)?.groupValues?.getOrNull(1).orEmpty()
        if (Regex("(?i)['\"]webView['\"]\\s*:\\s*true").containsMatchIn(requestOptions)) {
            findings += ReaderSourceDiagnosticFinding("搜索依赖 WebView 模式", "该地址声明 webView=true；当前阅读搜索通过 HTTP 请求通道运行，不等价于完整浏览器执行环境。此来源可能依赖网页脚本或浏览器状态。", ReaderDiagnosticLevel.WARNING)
        }

        val toc = config.optJSONObject("ruleToc")
        if (toc == null) {
            findings += ReaderSourceDiagnosticFinding("没有目录规则组", "缺少 ruleToc；如果 ruleContent.content 能直接从详情页提取正文，仍可能支持单页阅读。", ReaderDiagnosticLevel.WARNING)
        } else {
            listOf("chapterList" to "章节列表", "chapterName" to "章节标题", "chapterUrl" to "章节地址").forEach { (key, label) ->
                if (toc.optString(key).isBlank()) {
                    findings += ReaderSourceDiagnosticFinding("缺少${label}规则", "ruleToc.$key 为空；目录/分章阅读可能不可用。", ReaderDiagnosticLevel.WARNING)
                }
            }
        }
        val content = config.optJSONObject("ruleContent")
        if (content?.optString("content").isNullOrBlank()) {
            findings += ReaderSourceDiagnosticFinding("缺少正文提取规则", "ruleContent.content 为空；即使搜索和目录成功，也可能读不到正文。", ReaderDiagnosticLevel.ERROR)
        }
        val raw = source.rawJson
        if (raw.contains("<js>", true) || Regex("(?i)@js:|\\b(webJs|sourceJs)\\b").containsMatchIn(raw)) {
            findings += ReaderSourceDiagnosticFinding("检测到脚本型规则", "阅读模块使用独立 Rhino 引擎执行书源 JavaScript，不与音乐 QuickJS 共用运行时。本项只识别脚本标记，不会预执行脚本；兼容性以实际操作结果和阅读日志为准。", ReaderDiagnosticLevel.INFO)
        }
        if (findings.none { it.level == ReaderDiagnosticLevel.ERROR || it.level == ReaderDiagnosticLevel.WARNING }) {
            findings += ReaderSourceDiagnosticFinding("静态检查通过", "主要规则字段已配置。仍需实际请求站点，才能确认页面结构和网络状态。", ReaderDiagnosticLevel.INFO)
        }
        return ReaderSourceDiagnostics(source.name, source.sourceUrl, findings)
    }

    /** Stable rule fingerprint so cached results cannot collide merely because String.hashCode() collides. */
    fun ruleSignature(rawSourceJson: String): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(rawSourceJson.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }

    fun contentCacheStats(): ReaderContentCacheStats {
        val files = cacheDirectory.listFiles()?.filter { it.isFile && it.extension == "txt" }.orEmpty()
        return ReaderContentCacheStats(fileCount = files.size, totalBytes = files.sumOf { it.length() })
    }

    /** Removes local chapter/TOC cache only; saved books, reading progress and bookmarks are untouched. */
    @Synchronized
    fun clearContentCache(): Int {
        val files = cacheDirectory.listFiles()?.filter { it.isFile && (it.extension == "txt" || it.name.endsWith(".tmp")) }.orEmpty()
        var removed = 0
        files.forEach { if (!it.exists() || it.delete()) removed++ }
        return removed
    }

    fun readCachedToc(sourceId: String, bookUrl: String, ruleSignature: String): List<ReaderSourceChapter>? {
        val raw = readCachedContent(sourceId, "toc::$bookUrl", ruleSignature) ?: return null
        val payload = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val savedAt = payload.optLong("savedAt", 0L)
        if (savedAt <= 0L || System.currentTimeMillis() - savedAt > TOC_CACHE_TTL_MS) return null
        val items = payload.optJSONArray("chapters") ?: return null
        val chapters = buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val title = item.optString("title").trim()
                val url = item.optString("url").trim()
                if (title.isNotBlank() && (url.startsWith("http://", true) || url.startsWith("https://", true))) {
                    add(ReaderSourceChapter(title, url))
                }
            }
        }
        return chapters.takeIf { it.isNotEmpty() }
    }

    fun cacheToc(sourceId: String, bookUrl: String, ruleSignature: String, chapters: List<ReaderSourceChapter>) {
        if (chapters.isEmpty() || chapters.size > MAX_CACHED_TOC_CHAPTERS) return
        val payload = JSONObject().apply {
            put("savedAt", System.currentTimeMillis())
            put("chapters", JSONArray().apply {
                chapters.forEach { chapter -> put(JSONObject().apply { put("title", chapter.title); put("url", chapter.url) }) }
            })
        }
        cacheContent(sourceId, "toc::$bookUrl", ruleSignature, payload.toString())
    }

    fun readCachedContent(sourceId: String, bookUrl: String, ruleSignature: String): String? {
        val file = contentCacheFile(sourceId, bookUrl, ruleSignature)
        if (!file.exists() || file.length() <= 0L || file.length() > MAX_CACHED_BOOK_BYTES) return null
        return runCatching { file.readText(Charsets.UTF_8).also { file.setLastModified(System.currentTimeMillis()) } }.getOrNull()
    }

    fun cacheContent(sourceId: String, bookUrl: String, ruleSignature: String, content: String) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty() || bytes.size > MAX_CACHED_BOOK_BYTES) return
        val target = contentCacheFile(sourceId, bookUrl, ruleSignature)
        val temporary = java.io.File(cacheDirectory, "${target.name}.tmp")
        runCatching {
            temporary.writeBytes(bytes)
            if (target.exists()) target.delete()
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
            pruneContentCache()
        }.onFailure { temporary.delete() }
    }

    private fun contentCacheFile(sourceId: String, bookUrl: String, ruleSignature: String): java.io.File {
        val value = "$sourceId|$bookUrl|$ruleSignature".toByteArray(Charsets.UTF_8)
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(value)
            .joinToString("") { byte -> "%02x".format(byte) }
        return java.io.File(cacheDirectory, "$digest.txt")
    }

    private fun pruneContentCache() {
        val files = cacheDirectory.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }.orEmpty()
            .sortedBy { it.lastModified() }.toMutableList()
        var totalBytes = files.sumOf { it.length() }
        while (files.size > MAX_CACHED_BOOK_COUNT || totalBytes > MAX_CONTENT_CACHE_BYTES) {
            val oldest = files.removeAt(0)
            totalBytes -= oldest.length()
            oldest.delete()
        }
        cacheDirectory.listFiles()?.filter { it.name.endsWith(".tmp") }?.forEach { it.delete() }
    }

    private fun inspectFeatures(source: JSONObject): List<String> =
        ReaderLegadoBookSourceAdapter.featureRules(source.toString())

    companion object {
        private const val KEY_SOURCES = "sources_json"
        private const val MAX_CACHED_BOOK_BYTES = 5 * 1024 * 1024L
        private const val MAX_CACHED_BOOK_COUNT = 30
        private const val MAX_CONTENT_CACHE_BYTES = 24 * 1024 * 1024L
        private const val TOC_CACHE_TTL_MS = 6L * 60L * 60L * 1000L
        private const val MAX_CACHED_TOC_CHAPTERS = 3_000
        fun sourceId(sourceUrl: String): String = sourceUrl.trim().trimEnd('/').lowercase(Locale.ROOT)
    }
}

data class ReaderBookSource(
    val id: String,
    val sourceUrl: String,
    val name: String,
    val group: String,
    val searchUrl: String,
    val enabled: Boolean,
    val priority: Int,
    val rawJson: String,
    val features: List<String>,
)

/**
 * 进程内书源健康度：聚合搜索时把最近成功过的书源排前、连续失败/超时的排后。
 * 只是排序提示，不做永久禁用；重启后重新学习。
 */
internal object ReaderSourceSearchHealth {
    private val failures = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val lastSuccessAt = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun score(sourceId: String): Long {
        val success = lastSuccessAt[sourceId] ?: 0L
        val failureCount = (failures[sourceId] ?: 0).coerceAtMost(6)
        return if (success > 0L) {
            1_000_000L + success / 60_000L - failureCount * 100_000L
        } else {
            -failureCount * 100_000L
        }
    }

    fun success(sourceId: String) {
        failures.remove(sourceId)
        lastSuccessAt[sourceId] = System.currentTimeMillis()
    }

    fun failure(sourceId: String) {
        failures.merge(sourceId, 1) { old, one -> old + one }
    }
}

enum class ReaderDiagnosticLevel { INFO, WARNING, ERROR }

data class ReaderSourceDiagnosticFinding(
    val title: String,
    val detail: String,
    val level: ReaderDiagnosticLevel,
)

data class ReaderSourceDiagnostics(
    val sourceName: String,
    val sourceUrl: String,
    val findings: List<ReaderSourceDiagnosticFinding>,
    val online: Boolean = false,
) {
    val errorCount: Int get() = findings.count { it.level == ReaderDiagnosticLevel.ERROR }
    val warningCount: Int get() = findings.count { it.level == ReaderDiagnosticLevel.WARNING }
}

data class ReaderContentCacheStats(val fileCount: Int, val totalBytes: Long) {
    val formattedSize: String get() = when {
        totalBytes < 1024L -> "$totalBytes B"
        totalBytes < 1024L * 1024L -> String.format(Locale.ROOT, "%.1f KB", totalBytes / 1024.0)
        else -> String.format(Locale.ROOT, "%.1f MB", totalBytes / (1024.0 * 1024.0))
    }
}

data class BookSourceImportResult(val imported: Int, val updated: Int, val messages: List<String>) {
    val successCount: Int get() = imported + updated
}

data class BookSourcePreviewItem(
    val name: String,
    val sourceUrl: String,
    val group: String,
    val searchUrl: String,
    val features: List<String>,
)

data class BookSourceImportPreview(
    val inputCount: Int,
    val validSources: List<BookSourcePreviewItem>,
    val invalidCount: Int,
    val messages: List<String>,
    val newCount: Int = 0,
    val updateCount: Int = 0,
)

/** A single remotely-addressed chapter. Only chapter metadata is fetched when building the table of contents. */
data class ReaderSourceChapter(
    val title: String,
    val url: String,
)

/** Book metadata resolved from the Legado ruleBookInfo group. */
data class ReaderSourceBookInfo(
    val title: String,
    val author: String,
    val intro: String = "",
    val kind: String = "",
    val wordCount: String = "",
    val latestChapterTitle: String = "",
    val updateTime: String = "",
    val coverUrl: String = "",
    val tocUrl: String = "",
)

data class ReaderLoadedBook(
    val info: ReaderSourceBookInfo,
    val chapters: List<ReaderSourceChapter>,
)

/**
 * Application-scoped per-source engine registry for the Reader module.
 *
 * A source's search → book → TOC → chapter steps share its own Reader Rhino runtime and
 * java.put session, while operations for that same source are serialized. Different sources
 * get independent RhinoScriptEngine instances and session stores.
 */
class ReaderBookSourceEnginePool(private val repository: ReaderBookSourceRepository) : AutoCloseable {
    private class Entry(val engine: ReaderBookSourceEngine) {
        val mutex = kotlinx.coroutines.sync.Mutex()
        // Guarded by the pool monitor. Includes callers waiting for the per-source mutex.
        var users: Int = 0
        var lastAccessNanos: Long = System.nanoTime()
    }

    private val monitor = Any()
    private val entries = mutableMapOf<String, Entry>()
    @Volatile private var closed = false

    private fun trimLocked(exclude: Entry? = null): List<Entry> {
        val evicted = mutableListOf<Entry>()
        while (entries.size > MAX_SOURCE_ENGINES) {
            val candidate = entries.entries
                .asSequence()
                .filter { it.value !== exclude && it.value.users == 0 }
                .minByOrNull { it.value.lastAccessNanos }
                ?: break // All remaining entries are active or queued; releaseEntry trims later.
            entries.remove(candidate.key)
            evicted += candidate.value
        }
        return evicted
    }

    private fun acquireEntry(sourceId: String): Entry {
        val (entry, evicted) = synchronized(monitor) {
            check(!closed) { "书源引擎池已关闭" }
            val current = entries.getOrPut(sourceId) { Entry(ReaderBookSourceEngine(repository, sourceId)) }
            current.users += 1
            current.lastAccessNanos = System.nanoTime()
            current to trimLocked(exclude = current)
        }
        // Close outside the monitor. A zero-user entry cannot be reacquired after removal.
        evicted.forEach { it.engine.close() }
        return entry
    }

    private fun releaseEntry(entry: Entry) {
        val toClose = synchronized(monitor) {
            entry.users = (entry.users - 1).coerceAtLeast(0)
            if (closed && entry.users == 0) {
                entries.entries.removeAll { it.value === entry }
                listOf(entry)
            } else {
                trimLocked()
            }
        }
        toClose.forEach { it.engine.close() }
    }

    private suspend fun <T> withSource(sourceId: String, action: suspend (ReaderBookSourceEngine) -> T): T {
        val entry = acquireEntry(sourceId)
        var locked = false
        try {
            entry.mutex.lock()
            locked = true
            synchronized(monitor) { check(!closed) { "书源引擎池已关闭" } }
            return action(entry.engine)
        } finally {
            if (locked) entry.mutex.unlock()
            // Reference count includes waiters, so LRU eviction can never close an engine
            // between acquisition and mutex entry, or while another operation is queued.
            releaseEntry(entry)
        }
    }

    suspend fun search(sourceId: String, query: String, maxPages: Int = 3): List<OnlineNovel> =
        withSource(sourceId) { engine ->
            try {
                engine.search(sourceId, query, maxPages).also { ReaderSourceSearchHealth.success(sourceId) }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                // 调用方用 withTimeout 做单源超时；这不是书源本身失败，不能污染健康度。
                throw cancelled
            } catch (failure: Exception) {
                ReaderSourceSearchHealth.failure(sourceId)
                throw failure
            }
        }

    suspend fun explore(sourceId: String): List<ExploreGroup> =
        withSource(sourceId) { it.explore(sourceId) }

    suspend fun getBookInfo(
        sourceId: String,
        bookUrl: String,
        fallbackTitle: String = "",
        fallbackAuthor: String = "",
        fallbackCoverUrl: String = "",
    ): ReaderSourceBookInfo = withSource(sourceId) {
        it.getBookInfo(sourceId, bookUrl, fallbackTitle, fallbackAuthor, fallbackCoverUrl)
    }

    /** One detail-page request produces both book metadata and the table of contents. */
    suspend fun loadBook(
        sourceId: String,
        bookUrl: String,
        fallbackTitle: String = "",
        fallbackAuthor: String = "",
        fallbackCoverUrl: String = "",
    ): ReaderLoadedBook = withSource(sourceId) {
        it.loadBook(sourceId, bookUrl, fallbackTitle, fallbackAuthor, fallbackCoverUrl)
    }

    suspend fun listChapters(sourceId: String, bookUrl: String): List<ReaderSourceChapter> =
        withSource(sourceId) { it.listChapters(sourceId, bookUrl) }

    suspend fun readChapter(
        sourceId: String,
        chapterUrl: String,
        chapterTitle: String = "",
        bookUrl: String = chapterUrl,
        bookTitle: String = "",
    ): String = withSource(sourceId) { it.readChapter(sourceId, chapterUrl, chapterTitle, bookUrl, bookTitle) }

    suspend fun login(
        sourceId: String,
        values: Map<String, String>,
        rememberCredentials: Boolean,
        actionScript: String? = null,
    ): ReaderSourceLoginResult =
        withSource(sourceId) { it.login(sourceId, values, rememberCredentials, actionScript) }

    suspend fun diagnoseOnline(sourceId: String): ReaderSourceDiagnostics =
        withSource(sourceId) { it.diagnoseOnline(sourceId) }

    /** Remove only the opted-in local login credentials; the source Cookie jar remains independent. */
    fun forgetCredentials(sourceId: String) = repository.credentialStore.remove(sourceId)

    override fun close() {
        val idle = synchronized(monitor) {
            if (closed) return
            closed = true
            entries.values.filter { it.users == 0 }.also { entries.clear() }
        }
        // Active and queued callers retain their Entry reference; releaseEntry closes it
        // once the final caller exits. Idle engines can be closed immediately.
        idle.forEach { it.engine.close() }
    }

    private companion object {
        // 聚合搜索并发 10 路；保留一点余量给详情/目录操作，避免运行中的引擎被 LRU 关掉。
        const val MAX_SOURCE_ENGINES = 14
    }
}

/** Executes source operations through the bundled Legado AnalyzeRule runtime with bounded HTTP responses. */
class ReaderBookSourceEngine(
    private val repository: ReaderBookSourceRepository,
    private val sourceId: String,
) : AutoCloseable {
    /** 每个书源拥有独立、持久化 Cookie jar 与 Rhino 实例；不接触音乐 QuickJS。 */
    private val cookieStore = repository.createCookieStore(sourceId)
    private val readerRhinoEngine = ReaderRhinoEngine(cookieStore)
    private val credentialStore = repository.credentialStore

    /** 最近一次登录校验通过时间，避免每个章节都跑一次 loginCheckJs。 */
    @Volatile private var authPassedAt = 0L

    override fun close() {
        readerRhinoEngine.close()
    }

    suspend fun login(
        sourceId: String,
        values: Map<String, String>,
        rememberCredentials: Boolean,
        actionScript: String? = null,
    ): ReaderSourceLoginResult = withContext(Dispatchers.IO) {
            val source = repository.get(sourceId) ?: return@withContext ReaderSourceLoginResult(false, "书源不存在", 0)
            val safeValues = values.entries.take(32).associate { it.key.take(80) to it.value.take(2048) }
            val result = executeLogin(source, safeValues, rememberCredentials, automatic = false, actionScript = actionScript)
            if (result.success) authPassedAt = System.currentTimeMillis()
            result
        }

    private fun loginRule(source: ReaderBookSource): String = runCatching {
        val raw = JSONObject(source.rawJson)
        raw.optString("loginUrl").ifBlank { raw.optString("loginJs") }.ifBlank { raw.optString("login") }.trim()
    }.getOrDefault("")

    private fun loginCheckRule(source: ReaderBookSource): String = runCatching {
        JSONObject(source.rawJson).optString("loginCheckJs").trim()
    }.getOrDefault("")

    private fun isLoginRuleScript(rule: String): Boolean =
        rule.startsWith("@js:", true) || rule.startsWith("js:", true) || rule.startsWith("<js>", true) ||
            (!rule.startsWith("http://", true) && !rule.startsWith("https://", true))

    private fun stripLoginWrapper(rule: String): String = rule.trim()
        .replace(Regex("^(?:@js:|js:|<js>)\\s*", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s*</js>\\s*$", RegexOption.IGNORE_CASE), "")

    private fun checkLogin(source: ReaderBookSource, values: Map<String, String>): Boolean? {
        val checkRule = loginCheckRule(source)
        if (checkRule.isBlank()) return null
        val result = readerRhinoEngine.executeLoginScript(stripLoginWrapper(checkRule), values, source.sourceUrl)?.trim().orEmpty()
        if (result.startsWith("[js-error]")) return false
        return when (result.lowercase(Locale.ROOT)) {
            "", "false", "0", "null", "undefined", "no", "未登录" -> false
            "true", "1", "yes", "ok", "已登录" -> true
            else -> true
        }
    }

    private fun executeLogin(
        source: ReaderBookSource,
        values: Map<String, String>,
        rememberCredentials: Boolean,
        automatic: Boolean,
        actionScript: String? = null,
    ): ReaderSourceLoginResult {
        val loginUrlRule = loginRule(source)
        if (loginUrlRule.isBlank() && actionScript.isNullOrBlank()) return ReaderSourceLoginResult(false, "该书源没有配置 loginUrl/loginJs 或登录按钮动作", cookieStore.cookieCount(), automatic)
        val beforeCount = cookieStore.cookieCount()
        val beforeFingerprint = cookieStore.sessionFingerprint()
        val actionResult = actionScript?.takeIf(String::isNotBlank)?.let {
            readerRhinoEngine.executeLoginScript(stripLoginWrapper(it), values, source.sourceUrl)
        }
        if (actionResult?.startsWith("[js-error]") == true) {
            return ReaderSourceLoginResult(false, "登录按钮动作失败：${actionResult.take(120)}", cookieStore.cookieCount(), automatic)
        }
        val scriptResult = when {
            !actionScript.isNullOrBlank() -> actionResult
            loginUrlRule.isBlank() -> actionResult
            isLoginRuleScript(loginUrlRule) -> readerRhinoEngine.executeLoginScript(stripLoginWrapper(loginUrlRule), values, source.sourceUrl)
            else -> {
                val expanded = Regex("\\{\\{([A-Za-z0-9_.-]+)}}").replace(loginUrlRule) { match ->
                    java.net.URLEncoder.encode(values[match.groupValues[1]].orEmpty(), "UTF-8")
                }
                readerRhinoEngine.ajax(expanded)
            }
        }
        if (scriptResult == null || scriptResult.startsWith("[js-error]")) {
            return ReaderSourceLoginResult(false, "登录脚本执行失败：${scriptResult?.take(120).orEmpty()}", cookieStore.cookieCount(), automatic)
        }
        val checked = checkLogin(source, values)
        val cookieCount = cookieStore.cookieCount()
        val explicitSuccess = scriptResult?.trim()?.lowercase(Locale.ROOT) in setOf("true", "ok", "success", "1", "已登录")
        val sessionChanged = cookieStore.sessionFingerprint() != beforeFingerprint
        val success = checked ?: (explicitSuccess || (sessionChanged && cookieCount > 0))
        if (success && rememberCredentials) credentialStore.save(source.id, values)
        else if (!rememberCredentials) credentialStore.remove(source.id)
        ReaderLog.i(logTag, "书源登录完成：${source.name} success=$success cookies=$cookieCount（cookie 内容不写入日志）")
        return ReaderSourceLoginResult(
            success = success,
            message = if (success) {
                if (automatic) "已使用保存的登录信息刷新会话" else "登录流程已执行"
            } else {
                "登录脚本已执行，但 loginCheckJs 未确认登录；请检查表单字段或脚本返回值（Cookie 数量 ${beforeCount} → $cookieCount）"
            },
            cookieCount = cookieCount,
            autoRefreshed = automatic && success,
        )
    }

    /** Cookie jar is restored from app-private storage. Check login state before every source stage;
     * expired sessions are refreshed only when the user explicitly opted into credential storage. */
    private fun ensureAuthentication(source: ReaderBookSource) {
        // loginCheckJs 往往是一次真实网络请求；正文每章都校验会平白多出一倍请求。
        if (System.currentTimeMillis() - authPassedAt < AUTH_CACHE_MS) return
        val checkRule = loginCheckRule(source)
        val savedCredentials = credentialStore.load(source.id)
        val shouldCheck = checkRule.isNotBlank()
        if (!shouldCheck && (savedCredentials.isEmpty() || cookieStore.cookieCount() > 0)) return
        val passed = if (shouldCheck) checkLogin(source, savedCredentials) == true else cookieStore.cookieCount() > 0
        if (passed) {
            authPassedAt = System.currentTimeMillis()
            return
        }
        if (savedCredentials.isEmpty()) {
            ReaderLog.w(logTag, "书源 ${source.name} 需要登录或会话已失效；未保存凭证，继续按公开访问尝试")
            authPassedAt = System.currentTimeMillis()
            return
        }
        val refreshed = executeLogin(source, savedCredentials, rememberCredentials = true, automatic = true)
        if (!refreshed.success) error("登录会话已失效，自动刷新失败：${refreshed.message}")
        authPassedAt = System.currentTimeMillis()
    }

    suspend fun diagnoseOnline(sourceId: String): ReaderSourceDiagnostics = withContext(Dispatchers.IO) {
        val source = repository.get(sourceId) ?: return@withContext repository.diagnoseSource(sourceId)
        val findings = repository.diagnoseSource(sourceId).findings.toMutableList()
        var stage = "搜索"
        var stageStartedAt = System.currentTimeMillis()
        try {
            val books = search(sourceId, "测试")
            if (books.isEmpty()) error("在线搜索完成，但没有提取到书目")
            findings += ReaderSourceDiagnosticFinding("在线搜索阶段通过", "测试关键词返回 ${books.size} 条书目；第一条为《${books.first().title.take(60)}》，耗时 ${System.currentTimeMillis() - stageStartedAt}ms。", ReaderDiagnosticLevel.INFO)
            val book = books.first()
            val bookUrl = (book.bookUrl ?: book.textUrl).takeIf(String::isNotBlank)
            if (bookUrl == null) {
                findings += ReaderSourceDiagnosticFinding("书籍详情阶段未执行", "搜索结果没有可用的书籍地址。", ReaderDiagnosticLevel.ERROR)
            } else {
                // loadBook intentionally exercises the same user-facing chain: detail metadata
                // first, then the TOC (reusing the detail response where possible).
                stage = "书籍详情与目录"
                stageStartedAt = System.currentTimeMillis()
                val loadedBook = loadBook(sourceId, bookUrl)
                val info = loadedBook.info
                val chainElapsed = System.currentTimeMillis() - stageStartedAt
                findings += ReaderSourceDiagnosticFinding(
                    "在线书籍详情阶段通过",
                    "识别为《${info.title.take(60)}》，作者：${info.author.take(40)}；封面${if (info.coverUrl.isBlank()) "未配置" else "已解析"}；详情+目录耗时 ${chainElapsed}ms。",
                    ReaderDiagnosticLevel.INFO,
                )
                val chapters = loadedBook.chapters
                findings += ReaderSourceDiagnosticFinding(
                    "在线目录阶段通过",
                    "《${info.title.take(50)}》返回 ${chapters.size} 个章节。",
                    ReaderDiagnosticLevel.INFO,
                )
                val firstChapter = chapters.firstOrNull()
                if (firstChapter == null) {
                    findings += ReaderSourceDiagnosticFinding("正文阶段未执行", "目录为空，无法请求正文。", ReaderDiagnosticLevel.ERROR)
                } else {
                    stage = "正文"
                    stageStartedAt = System.currentTimeMillis()
                    val text = readChapter(sourceId, firstChapter.url, firstChapter.title, bookUrl)
                    if (text.isBlank()) findings += ReaderSourceDiagnosticFinding("正文阶段为空", "章节规则执行成功，但正文没有文本。", ReaderDiagnosticLevel.ERROR)
                    else findings += ReaderSourceDiagnosticFinding("在线正文阶段通过", "首章「${firstChapter.title.take(60)}」提取 ${text.length} 个字符，耗时 ${System.currentTimeMillis() - stageStartedAt}ms。", ReaderDiagnosticLevel.INFO)
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            findings += ReaderSourceDiagnosticFinding("在线${stage}阶段失败", "${failure.javaClass.simpleName}: ${failure.message.orEmpty().take(220)}。", ReaderDiagnosticLevel.ERROR)
        }
        ReaderSourceDiagnostics(source.name, source.sourceUrl, findings, online = true)
    }

    /**
     * 单页搜索：只负责第 [page] 页的请求与解析。分页与合并由 [search] 统一处理，
     * 这样书源声明 `{{page}}` 时能翻到后续页，而不会只拿第一页当作“全部结果”。
     */
    private suspend fun searchPage(
        source: ReaderBookSource,
        config: JSONObject,
        query: String,
        page: Int,
    ): List<OnlineNovel> = withContext(Dispatchers.IO) {
        if (query.isBlank()) error("请输入书名或作者后再搜索")
        val searchStartedAt = System.currentTimeMillis()
        ReaderLog.i(logTag, "搜索开始：${source.name} 关键词=$query" + if (page > 1) " 第 $page 页" else "")
        // Each page's list rule runs in the source-wide bucket; row rules below activate
        // per-book buckets. Leaving the previous page's book bucket active would leak java.put
        // variables from the last result into the next page's list parsing.
        readerRhinoEngine.deactivateBookSession()
        val ruleData = ReaderSourceRuleData(source.id)
        val request = try {
            prepareSearchRequest(config, query, page)
        } catch (failure: Exception) {
            ReaderLog.e(logTag, "搜索地址构造失败（${source.name}）：${failure.message.orEmpty().take(160)}")
            throw failure
        }
        ReaderLog.d(logTag, "搜索请求：${request.method} ${request.url.take(180)}")
        val (body, finalUrl, contentType) = fetch(
            request.url,
            MAX_RESPONSE_BYTES,
            request.method,
            request.body,
            request.headers,
            connectTimeoutMs = SOURCE_SEARCH_TIMEOUT_MS,
            readTimeoutMs = SOURCE_SEARCH_TIMEOUT_MS,
            responseCharset = request.responseCharset,
            requestCharset = request.requestCharset,
        )
        val root = parseResponse(body, finalUrl, contentType)
        ReaderLog.d(logTag, "搜索响应：${source.name} 内容类型=${contentType} body=${body.take(120).replace('\n', ' ')}")
        ReaderLog.i(logTag, "搜索页面已下载：${source.name} 第 $page 页 ${body.length} 字符，耗时 ${System.currentTimeMillis() - searchStartedAt}ms")
        val rule = config.optJSONObject("ruleSearch") ?: error("书源缺少 ruleSearch")
        val listRule = rule.optString("bookList").trim().ifBlank { error("书源搜索规则缺少 bookList") }
        val nodes = try {
            extract(root, listRule, finalUrl, sourceJson = source.rawJson, seedUrl = request.jsSeedUrl, ruleData = ruleData)
        } catch (failure: Exception) {
            ReaderLog.e(logTag, "bookList 提取异常（${source.name}）：${failure.message.orEmpty().take(160)}")
            throw failure
        }
        ReaderLog.d(logTag, "bookList 提取：${source.name} 规则=$listRule 命中 ${nodes.size} 个节点")
        // 书源把 bookList 写成 `ul@li` 时，导航/分类/排行榜的 li 也会进来。
        // 优先保留“包含关键词的行最多”的那个父容器，通常就是真正的搜索结果列表。
        val selectedNodes = preferQueryGroup(nodes, query)
        val results = mutableListOf<OnlineNovel>()
        for ((nodeIndex, node) in selectedNodes.take(MAX_SEARCH_RESULTS).withIndex()) {
            try {
                if (node is Element && node.text().length > 400 && node.select("a[href]").size > 2) continue
                // Isolate each result row while resolving title/author/book URL. Once its canonical
                // URL is known, move that row's rule variables into the durable book session.
                readerRhinoEngine.activateBookSession(provisionalBookSessionKey(source.id, query, nodeIndex))
                val rowRuleData = ReaderSourceRuleData(source.id)
                // 一行只建一个 AnalyzeRule，标题/作者/地址/封面共用；原实现每字段重建一次，
                // 220 书源聚合搜索时会在解析器上消耗掉大部分时间。
                val rowAnalyzer = newAnalyzeRule(node, finalUrl, source.rawJson, request.jsSeedUrl, rowRuleData)
                fun rowValue(rawRule: String): String {
                    val clean = rawRule.trim()
                    if (clean.isBlank()) return ""
                    return runCatching { rowAnalyzer.getString(clean).trim() }.getOrDefault("")
                }
                var title = rowValue(rule.optString("name"))
                if (title.isBlank()) title = inferredResultTitle(node)
                title = normalizeResultTitle(title)
                if (title.isBlank() || isNoiseResultTitle(title)) continue
                rowRuleData.name = title
                val author = rowValue(rule.optString("author"))
                    .ifBlank { extractResultAuthor(node) }
                    .ifBlank { "未知作者" }
                rowRuleData.author = author
                val bookUrlRule = rule.optString("bookUrl").trim()
                var bookUrl = when {
                    bookUrlRule.isBlank() -> ""
                    looksLikeTemplateUrl(bookUrlRule) -> interpolate(bookUrlRule, node)
                    else -> rowValue(bookUrlRule)
                }
                if (bookUrl.isBlank()) {
                    bookUrl = nodeHref(node)
                        .ifBlank { rowValue("href") }
                        .ifBlank { rowValue("url") }
                        .ifBlank { rowValue("bookUrl") }
                }
                if (bookUrl.isBlank()) continue
                val normalizedBookUrl = resolveUrl(finalUrl, bookUrl)
                if (!normalizedBookUrl.startsWith("http://", true) && !normalizedBookUrl.startsWith("https://", true)) continue
                if (isNoiseBookUrl(normalizedBookUrl)) continue
                rowRuleData.bookUrl = normalizedBookUrl
                readerRhinoEngine.rekeyActiveBookSession(bookSessionKey(source.id, normalizedBookUrl))
                val coverRule = listOf("bookCoverUrl", "coverUrl", "cover", "picUrl", "coverImage", "imgUrl")
                    .firstNotNullOfOrNull { key -> rule.optString(key).trim().takeIf { it.isNotBlank() } }.orEmpty()
                val rawCover = coverRule.takeIf { it.isNotBlank() }?.let { rowValue(it) }.orEmpty()
                val normalizedCover = rawCover.takeIf { it.isNotBlank() }?.let { runCatching { resolveUrl(finalUrl, it) }.getOrDefault("") }.orEmpty()
                val stableId = (source.id + "|" + normalizedBookUrl).hashCode() and 0x7fffffff
                results += OnlineNovel(
                    id = stableId,
                    title = title.take(180),
                    author = author.take(120),
                    textUrl = normalizedBookUrl,
                    language = "zh",
                    downloads = 0,
                    source = ReaderOnlineRepository.SOURCE_CUSTOM,
                    webUrl = normalizedBookUrl,
                    customSourceId = source.id,
                    bookUrl = normalizedBookUrl,
                    coverUrl = normalizedCover,
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                ReaderLog.w(logTag, "搜索结果节点跳过：${source.name} index=$nodeIndex ${failure.message.orEmpty().take(100)}")
            }
        }
        if (results.isEmpty()) {
            val allSearchRules = rule.toString() + config.optString("searchUrl")
            if (allSearchRules.contains("<js>", true) || allSearchRules.contains("@js:", true)) {
                error("该书源使用了 JavaScript 规则但未能提取到书目。可能是脚本执行失败、站点反爬，或该书源在当前网络下不可达。")
            }
            error("没有提取到书目。请检查 searchUrl、ruleSearch.bookList/name/bookUrl，或确认站点是否已改版。")
        }
        ReaderLog.i(logTag, "搜索完成：${source.name} 第 $page 页命中 ${results.size} 条，耗时 ${System.currentTimeMillis() - searchStartedAt}ms")
        results
    }

    /**
     * 搜索入口：书源 searchUrl 含 `{{page}}` 时自动翻页（最多 [MAX_SEARCH_PAGES] 页），
     * 按书籍地址去重后合并。原实现固定 page=1，导致结果“只显示一部分”。
     */
    suspend fun search(sourceId: String, query: String, maxPagesRequested: Int = MAX_SEARCH_PAGES): List<OnlineNovel> = withContext(Dispatchers.IO) {
        val source = repository.get(sourceId) ?: error("找不到该自定义书源")
        if (!source.enabled) error("该书源已停用，请先启用")
        ensureAuthentication(source)
        if (query.isBlank()) error("请输入书名或作者后再搜索")
        // Search bootstrap/cookie state remains source-wide; opened books get independent overlays.
        readerRhinoEngine.deactivateBookSession()
        readerRhinoEngine.clearSourceSession()
        val config = runtimeConfig(source)
        val searchUrlRule = config.optString("searchUrl")
        // JS 搜索规则里常用变量 page / {{page}}，不能只看字符串模板。
        val paged = searchUrlRule.contains("{{page}}", ignoreCase = true) ||
            searchUrlRule.contains("{{page-1}}", ignoreCase = true) ||
            searchUrlRule.contains("{{page+1}}", ignoreCase = true) ||
            (readerRhinoEngine.isJsRule(searchUrlRule) && Regex("(?i)\\bpage\\b").containsMatchIn(searchUrlRule))
        val maxPages = if (paged) maxPagesRequested.coerceIn(1, MAX_SEARCH_PAGES) else 1
        val merged = LinkedHashMap<String, OnlineNovel>()
        var failure: Exception? = null
        var page = 1
        while (page <= maxPages) {
            val pageResults = try {
                searchPage(source, config, query, page)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failure = error
                break
            }
            var added = 0
            pageResults.forEach { novel ->
                val key = novel.bookUrl ?: novel.textUrl
                if (merged.putIfAbsent(key, novel) == null) added++
            }
            if (!paged || pageResults.isEmpty() || added == 0) break
            page++
        }
        if (merged.isEmpty()) throw failure ?: error("没有提取到书目")
        if (paged && page > 1) {
            ReaderLog.i(logTag, "搜索聚合完成：${source.name} 共 ${merged.size} 条（${page - 1} 页）")
        }
        merged.values.toList()
    }

    /**
     * 排行榜/发现页：解析书源的 exploreUrl（JSON 数组，每项 {title,url}），
     * 逐个拉取并按 ruleExplore 提取书目，返回分组列表。
     * 单个分组失败不影响其他分组（失败分组带 error 提示）。
     */
    suspend fun explore(sourceId: String): List<ExploreGroup> = withContext(Dispatchers.IO) {
        val source = repository.get(sourceId) ?: error("找不到该自定义书源")
        if (!source.enabled) error("该书源已停用，请先启用")
        ensureAuthentication(source)
        ReaderLog.i(logTag, "发现页加载：${source.name}")
        readerRhinoEngine.deactivateBookSession()
        readerRhinoEngine.clearSourceSession()
        val config = runtimeConfig(source)
        val exploreRaw = config.optString("exploreUrl").trim()
        if (exploreRaw.isBlank()) error("该书源没有配置发现页（exploreUrl / ruleFindUrl）")
        val items = parseExploreEntries(exploreRaw, source.sourceUrl)
        if (items.isEmpty()) error("没有识别到发现分类；请检查 exploreUrl / ruleFindUrl 的格式")
        val exploreRule = config.optJSONObject("ruleExplore") ?: JSONObject()
        val groups = mutableListOf<ExploreGroup>()
        for (item in items) {
            val title = item.title.trim().ifBlank { "未命名分类" }
            val url = item.url.trim()
            if (url.isBlank()) continue // 纯分组头（无 url），跳过
            groups += try {
                val group = fetchExploreGroup(source, config, exploreRule, title, url, ReaderSourceRuleData(source.id))
                ExploreGroup(title = title, books = group)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                ExploreGroup(title = title, books = emptyList(), error = failure.message.orEmpty().take(120))
            }
        }
        if (groups.isEmpty()) error("exploreUrl 中没有可加载的分类")
        ReaderLog.i(logTag, "发现页完成：${source.name} 分组 ${groups.size} 个（失败 ${groups.count { it.error != null }}）")
        groups
    }

    private suspend fun fetchExploreGroup(
        source: com.toolbox.allinone.reader.ReaderBookSource,
        config: JSONObject,
        exploreRule: JSONObject,
        title: String,
        url: String,
        ruleData: RuleDataInterface,
    ): List<OnlineNovel> {
        val fullUrl = resolveUrl(source.sourceUrl, url)
        ReaderLog.d(logTag, "发现分组「$title」请求：${fullUrl.take(160)}")
        val (body, finalUrl, contentType) = fetch(fullUrl, MAX_RESPONSE_BYTES, headers = headers(config))
        val root = parseResponse(body, finalUrl, contentType)
        val listRule = exploreRule.optString("bookList").trim()
        if (listRule.isBlank()) error("ruleExplore 缺少 bookList")
        val nodes = extract(root, listRule, finalUrl, sourceJson = source.rawJson, ruleData = ruleData)
        val results = mutableListOf<OnlineNovel>()
        for ((nodeIndex, node) in nodes.take(MAX_SEARCH_RESULTS).withIndex()) {
            try {
                readerRhinoEngine.activateBookSession(provisionalBookSessionKey(source.id, "explore:$title:$url", nodeIndex))
                val rowRuleData = ReaderSourceRuleData(source.id)
                val rowAnalyzer = newAnalyzeRule(node, finalUrl, source.rawJson, sharedRuleData = rowRuleData)
                fun rowValue(rawRule: String): String {
                    val clean = rawRule.trim()
                    if (clean.isBlank()) return ""
                    return runCatching { rowAnalyzer.getString(clean).trim() }.getOrDefault("")
                }
                val name = rowValue(exploreRule.optString("name")).ifBlank { inferredResultTitle(node) }
                if (name.isBlank()) continue
                rowRuleData.name = name
                val author = rowValue(exploreRule.optString("author")).ifBlank { "未知作者" }
                rowRuleData.author = author
                val bookUrlRule = exploreRule.optString("bookUrl").trim()
                var rawBookUrl = when {
                    bookUrlRule.isBlank() -> nodeHref(node)
                    else -> rowValue(bookUrlRule)
                }
                if (rawBookUrl.isBlank()) rawBookUrl = nodeHref(node)
                if (rawBookUrl.isBlank()) continue
                val normalizedBookUrl = resolveUrl(finalUrl, rawBookUrl)
                if (!normalizedBookUrl.startsWith("http://", true) && !normalizedBookUrl.startsWith("https://", true)) continue
                if (isNoiseBookUrl(normalizedBookUrl)) continue
                rowRuleData.bookUrl = normalizedBookUrl
                readerRhinoEngine.rekeyActiveBookSession(bookSessionKey(source.id, normalizedBookUrl))
                val coverRule = listOf("coverUrl", "bookCoverUrl", "cover", "picUrl", "imgUrl")
                    .firstNotNullOfOrNull { k -> exploreRule.optString(k).trim().takeIf { it.isNotBlank() } }.orEmpty()
                val rawCover = coverRule.takeIf { it.isNotBlank() }?.let { rowValue(it) }.orEmpty()
                val normalizedCover = rawCover.takeIf { it.isNotBlank() }?.let { runCatching { resolveUrl(finalUrl, it) }.getOrDefault("") }.orEmpty()
                val stableId = (source.id + "|" + title + "|" + normalizedBookUrl).hashCode() and 0x7fffffff
                results += OnlineNovel(
                    id = stableId,
                    title = name.take(180),
                    author = author.take(120),
                    textUrl = normalizedBookUrl,
                    language = "zh",
                    downloads = 0,
                    source = ReaderOnlineRepository.SOURCE_CUSTOM,
                    webUrl = normalizedBookUrl,
                    customSourceId = source.id,
                    bookUrl = normalizedBookUrl,
                    coverUrl = normalizedCover,
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                ReaderLog.w(logTag, "发现书目节点跳过：${source.name} group=$title index=$nodeIndex ${failure.message.orEmpty().take(100)}")
            }
        }
        if (results.isEmpty()) error("没有从「$title」提取到书目，可能是规则失效或站点改版")
        return results
    }

    /**
     * Load a bounded table of contents without downloading every chapter body. This keeps
     * large novels from triggering hundreds of sequential HTTP requests just by opening a book.
     */
    private data class BookInfoPage(
        val info: ReaderSourceBookInfo,
        val finalUrl: String,
        val root: Any,
        val ruleData: ReaderSourceRuleData,
    )

    /**
     * Fetches and parses a book's detail page through the same Legado AnalyzeRule + Reader Rhino
     * runtime used by search/TOC/content. Every metadata field is isolated so one optional broken
     * selector does not prevent the book from opening.
     */
    private suspend fun fetchBookInfoPage(
        source: ReaderBookSource,
        bookUrl: String,
        fallbackTitle: String = "",
        fallbackAuthor: String = "",
        fallbackCoverUrl: String = "",
    ): BookInfoPage {
        val detailStartedAt = System.currentTimeMillis()
        val config = runtimeConfig(source)
        val infoUrl = resolveUrl(source.sourceUrl, bookUrl)
        readerRhinoEngine.activateBookSession(bookSessionKey(source.id, infoUrl))
        val ruleData = ReaderSourceRuleData(source.id).apply {
            name = fallbackTitle
            author = fallbackAuthor
            this.bookUrl = infoUrl
        }
        val (body, finalUrl, contentType) = fetch(
            infoUrl,
            MAX_RESPONSE_BYTES,
            headers = headers(config),
        )
        val root = parseResponse(body, finalUrl, contentType)
        val rules = config.optJSONObject("ruleBookInfo") ?: JSONObject()
        val analyzer = newAnalyzeRule(root, infoUrl, source.rawJson, sharedRuleData = ruleData)
        analyzer.setRedirectUrl(finalUrl)

        val initRule = rules.optString("init").trim()
        if (initRule.isNotBlank()) {
            runCatching {
                analyzer.getElement(initRule)?.let { analyzer.setContent(it, finalUrl) }
            }.onFailure {
                ReaderLog.w(logTag, "详情初始化规则失败：${source.name} ${it.message.orEmpty().take(120)}")
            }
        }

        fun field(key: String, asUrl: Boolean = false): String {
            val rule = rules.optString(key).trim()
            if (rule.isBlank()) return ""
            return runCatching { analyzer.getString(rule, isUrl = asUrl).trim() }
                .onFailure { ReaderLog.w(logTag, "详情字段解析失败：${source.name}.$key ${it.message.orEmpty().take(100)}") }
                .getOrDefault("")
        }

        val title = BookHelp.formatBookName(field("name")).ifBlank { fallbackTitle.trim() }
        val author = BookHelp.formatBookAuthor(field("author")).ifBlank { fallbackAuthor.trim() }
        ruleData.name = title
        ruleData.author = author
        ruleData.infoHtml = when (root) {
            is Document -> root.outerHtml()
            is Element -> root.outerHtml()
            else -> ""
        }
        val kind = runCatching {
            val rule = rules.optString("kind").trim()
            if (rule.isBlank()) "" else analyzer.getStringList(rule)?.joinToString(",").orEmpty().trim()
        }.getOrDefault("")
        val intro = field("intro").htmlFormat()
        val wordCount = StringUtils.wordCountFormat(field("wordCount")).ifBlank { "" }
        val latestChapter = field("lastChapter")
        val updateTime = field("updateTime")
        val cover = field("coverUrl", asUrl = true).ifBlank { fallbackCoverUrl.trim() }
        val tocUrl = field("tocUrl", asUrl = true).ifBlank { finalUrl }

        val info = ReaderSourceBookInfo(
            title = title.ifBlank { "未命名书籍" },
            author = author.ifBlank { "未知作者" },
            intro = intro,
            kind = kind,
            wordCount = wordCount,
            latestChapterTitle = latestChapter,
            updateTime = updateTime,
            coverUrl = cover,
            tocUrl = tocUrl,
        )
        ReaderLog.i(logTag, "书籍详情完成：${source.name}《${info.title.take(50)}》作者=${info.author.take(30)} 目录=${info.tocUrl.take(120)}，耗时 ${System.currentTimeMillis() - detailStartedAt}ms")
        return BookInfoPage(info, finalUrl, root, ruleData)
    }

    suspend fun getBookInfo(
        sourceId: String,
        bookUrl: String,
        fallbackTitle: String = "",
        fallbackAuthor: String = "",
        fallbackCoverUrl: String = "",
    ): ReaderSourceBookInfo = withContext(Dispatchers.IO) {
        val source = repository.get(sourceId) ?: error("找不到该自定义书源")
        if (!source.enabled) error("该书源已停用，请先启用")
        ensureAuthentication(source)
        fetchBookInfoPage(source, bookUrl, fallbackTitle, fallbackAuthor, fallbackCoverUrl).info
    }

    /**
     * Core online chain: search result URL -> book detail metadata -> TOC. The detail page is
     * fetched once and reused for the TOC whenever both rules point to the same page.
     */
    suspend fun loadBook(
        sourceId: String,
        bookUrl: String,
        fallbackTitle: String = "",
        fallbackAuthor: String = "",
        fallbackCoverUrl: String = "",
    ): ReaderLoadedBook = withContext(Dispatchers.IO) {
        val source = repository.get(sourceId) ?: error("找不到该自定义书源")
        if (!source.enabled) error("该书源已停用，请先启用")
        val bookStartedAt = System.currentTimeMillis()
        ensureAuthentication(source)
        val infoUrl = resolveUrl(source.sourceUrl, bookUrl)
        val ruleSignature = repository.ruleSignature(source.rawJson)
        // 目录已经缓存过时直接开书：不再为同一本书重复请求详情页。
        // 首次打开仍走完整详情链路；后续翻页/重进几乎是瞬开。
        repository.readCachedToc(source.id, infoUrl, ruleSignature)?.takeIf { it.isNotEmpty() }?.let { cached ->
            ReaderLog.i(logTag, "目录命中缓存，跳过详情页：${source.name} ${cached.size} 章")
            return@withContext ReaderLoadedBook(
                ReaderSourceBookInfo(
                    title = fallbackTitle.ifBlank { "在线书籍" },
                    author = fallbackAuthor.ifBlank { "未知作者" },
                    coverUrl = fallbackCoverUrl,
                    tocUrl = bookUrl,
                ),
                cached,
            )
        }
        val page = fetchBookInfoPage(source, bookUrl, fallbackTitle, fallbackAuthor, fallbackCoverUrl)
        repository.readCachedToc(source.id, infoUrl, ruleSignature)?.let { cached ->
            ReaderLog.i(logTag, "目录命中缓存：${source.name} ${cached.size} 章")
            return@withContext ReaderLoadedBook(page.info, cached)
        }

        val tocUrl = page.info.tocUrl.ifBlank { page.finalUrl }
        val toc: Any
        val tocFinalUrl: String
        if (tocUrl.equals(page.finalUrl, ignoreCase = true) || tocUrl == infoUrl) {
            toc = page.root
            tocFinalUrl = page.finalUrl
        } else {
            val (tocBody, finalUrl, tocType) = fetch(tocUrl, MAX_RESPONSE_BYTES, headers = headers(runtimeConfig(source)))
            toc = parseResponse(tocBody, finalUrl, tocType)
            tocFinalUrl = finalUrl
        }
        val config = runtimeConfig(source)
        val contentRule = config.optJSONObject("ruleContent")?.optString("content").orEmpty().trim()
        val tocRules = config.optJSONObject("ruleToc") ?: JSONObject()
        val listRule = tocRules.optString("chapterList").trim()
        // Keep java.put variables produced during detail parsing available to the TOC rules.
        val ruleData = page.ruleData
        val nodes = if (listRule.isBlank()) emptyList() else extract(
            toc,
            listRule,
            tocFinalUrl,
            sourceJson = source.rawJson,
            ruleData = ruleData,
        )
        // Legado 的默认值：chapterName 取文本，chapterUrl 取 href。原实现缺省为空，
        // 于是“只写了 chapterList”的常见书源会把所有章节当成无地址而丢弃，最终只剩 1 节。
        val chapterNameRaw = tocRules.optString("chapterName").trim()
        val chapterNameRule = chapterNameRaw.ifBlank { "text" }
        val urlRuleRaw = tocRules.optString("chapterUrl").trim()
        val chapters = mutableListOf<ReaderSourceChapter>()
        ruleData.tocHtml = when (toc) {
            is Document -> toc.outerHtml()
            is Element -> toc.outerHtml()
            else -> ""
        }
        // 目录页只建一个 AnalyzeRule，逐章 setContent 到节点；原来每章每字段都重建，
        // 上千章会让 Jsoup 反复解析整张目录页，直接表现为“打开书很卡”。
        val tocAnalyzer = newAnalyzeRule(toc, tocFinalUrl, source.rawJson, sharedRuleData = ruleData)
        for ((nodeIndex, node) in nodes.take(MAX_TOC_CHAPTERS).withIndex()) {
            try {
                // chapterList 写成 "div" 时会把整块目录容器也选进来；这种节点里有多个链接、
                // 文本很长，误当成章节会产生一条指向错误地址的“章节”。直接跳过容器。
                if (node is Element && node.text().length > 240 && node.select("a[href]").size > 1) continue
                tocAnalyzer.setContent(node, tocFinalUrl)
                fun nodeValue(rawRule: String): String {
                    val clean = rawRule.trim()
                    if (clean.isBlank()) return ""
                    return runCatching { tocAnalyzer.getString(clean).trim() }.getOrDefault("")
                }
                val ruleTitle = nodeValue(chapterNameRule)
                // 书源显式写了 chapterName 却在该节点取不到标题，通常说明这个节点
                // 不是章节（例如 chapterList:"div" 把导航/相关推荐也选了进来）。
                // JS 规则可能是脚本失败而不是节点错误，保留兜底。
                val allowFallbackTitle = chapterNameRaw.isBlank() || readerRhinoEngine.isJsRule(chapterNameRaw)
                if (ruleTitle.isBlank() && !allowFallbackTitle) continue
                val chapterTitle = ruleTitle
                    .ifBlank { if (allowFallbackTitle) inferredChapterTitle(node) else "" }
                    .ifBlank { "第 ${chapters.size + 1} 章" }.trim().take(180)
                val urlRule = urlRuleRaw.ifBlank { "href" }
                var rawUrl = when {
                    urlRule.isBlank() -> ""
                    looksLikeTemplateUrl(urlRule) -> interpolate(urlRule, node)
                    else -> nodeValue(urlRule)
                }
                // 书源只写了 chapterList/chapterName，链接藏在章节行的 <a> 里。
                if (rawUrl.isBlank()) rawUrl = nodeHref(node)
                if (rawUrl.isBlank()) continue
                val chapterUrl = resolveUrl(tocFinalUrl, rawUrl)
                if (!chapterUrl.startsWith("https://", true) && !chapterUrl.startsWith("http://", true)) continue
                if (isNoiseBookUrl(chapterUrl)) continue
                if (chapters.none { it.url == chapterUrl && it.title == chapterTitle }) {
                    chapters += ReaderSourceChapter(chapterTitle, chapterUrl)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                ReaderLog.w(logTag, "目录节点跳过：${source.name} index=$nodeIndex ${failure.message.orEmpty().take(100)}")
            }
        }
        var resolvedChapters: List<ReaderSourceChapter> = chapters
        var tocGenericFallback = false
        if (resolvedChapters.size <= 1) {
            // 规则只解出一节（或零节）时，用通用目录启发式再试一次：很多站点目录是
            // 一组「第N章」链接，书源规则写法略有差异就会整组失效。
            val generic = extractGenericToc(toc, tocFinalUrl)
            if (generic.size > resolvedChapters.size) {
                ReaderLog.i(logTag, "目录规则命中 ${resolvedChapters.size} 节，通用解析补全为 ${generic.size} 节（${source.name}）")
                resolvedChapters = generic
                tocGenericFallback = true
            }
        }
        val result = if (resolvedChapters.isNotEmpty()) {
            resolvedChapters
        } else {
            val ruleBody = if (contentRule.isBlank()) "" else value(toc, contentRule, tocFinalUrl, source.rawJson, ruleData = ruleData)
                .ifBlank { if (contentRule.isBlank()) "" else value(page.root, contentRule, page.finalUrl, source.rawJson, ruleData = ruleData) }
            // 规则正文为空时，用通用正文启发式再试一次：单篇帖子型书源往往没有目录，
            // 正文容器也不完全符合 ruleContent.
            val fallbackBody = ruleBody.ifBlank { extractGenericContent(toc, tocFinalUrl) }
                .ifBlank { extractGenericContent(page.root, page.finalUrl) }
            if (fallbackBody.isBlank()) {
                error("没有识别到目录或正文。请检查 ruleToc.chapterList、chapterName、chapterUrl 和 ruleContent.content")
            }
            listOf(ReaderSourceChapter("正文", tocFinalUrl.ifBlank { page.finalUrl }))
        }
        repository.cacheToc(source.id, infoUrl, ruleSignature, result)
        ReaderLog.i(
            logTag,
            "书籍链路完成：${source.name}《${page.info.title.take(50)}》目录 ${result.size} 章" +
                (if (tocGenericFallback) "（通用目录兜底）" else "") +
                "，来自 $tocFinalUrl，耗时 ${System.currentTimeMillis() - bookStartedAt}ms",
        )
        ReaderLoadedBook(page.info, result)
    }

    suspend fun listChapters(sourceId: String, bookUrl: String): List<ReaderSourceChapter> =
        loadBook(sourceId, bookUrl).chapters

    /** Download just one chapter; successful results are cached by source rules + chapter URL. */
    suspend fun readChapter(
        sourceId: String,
        chapterUrl: String,
        chapterTitle: String = "",
        bookUrl: String = chapterUrl,
        bookTitle: String = "",
    ): String = withContext(Dispatchers.IO) {
        val source = repository.get(sourceId) ?: error("找不到原书源；请重新导入书源文件")
        if (!source.enabled) error("该书源已停用，请先启用")
        val chapterStartedAt = System.currentTimeMillis()
        ensureAuthentication(source)
        ReaderLog.i(logTag, "正文加载：${source.name} ${chapterTitle.take(40)}")
        val config = runtimeConfig(source)
        readerRhinoEngine.activateBookSession(bookSessionKey(source.id, bookUrl))
        val ruleData = ReaderSourceRuleData(source.id).apply {
            this.bookUrl = bookUrl
            name = bookTitle
        }
        val normalizedUrl = resolveUrl(source.sourceUrl, chapterUrl)
        // Cache version includes the renderer projection format. Older cache entries were
        // flattened with Jsoup.text(), so a version bump is required to refetch HTML semantics.
        val ruleSignature = readerContentRuleSignature(source.rawJson)
        val cacheKey = "$normalizedUrl#${chapterTitle.take(120)}"
        repository.readCachedContent(source.id, cacheKey, ruleSignature)?.let {
            ReaderLog.i(logTag, "正文命中缓存：${source.name} ${chapterTitle.take(40)} ${it.length} 字符")
            return@withContext it
        }
        val rules = config.optJSONObject("ruleContent") ?: JSONObject()
        // 允许 content 为空：少数书源只给了正文容器 class 之外的线索，交给下面的通用正文解析兜底。
        val contentRule = rules.optString("content").trim()
        val nextRule = rules.optString("nextContentUrl").trim()
        // 大量站点按 Referer 判断来源，缺失时直接返回 403/404。书源没写就补书籍页地址。
        val chapterHeaders = headers(config).toMutableMap()
        if (chapterHeaders.keys.none { it.equals("Referer", true) }) {
            putSafeHeader(chapterHeaders, "Referer", bookUrl)
        }
        val output = StringBuilder()
        val visited = linkedSetOf<String>()
        var currentUrl = normalizedUrl
        var pageCount = 0
        var lastDocument: Any? = null
        var lastDocumentUrl = normalizedUrl
        while (currentUrl.isNotBlank() && currentUrl !in visited && pageCount < MAX_CONTENT_PAGES) {
            visited += currentUrl
            val (body, finalUrl, type) = fetch(currentUrl, MAX_CHAPTER_BYTES, headers = chapterHeaders)
            val document = parseResponse(body, finalUrl, type)
            lastDocument = document
            lastDocumentUrl = finalUrl
            val pageAnalyzer = newAnalyzeRule(document, finalUrl, source.rawJson, sharedRuleData = ruleData)
            pageAnalyzer.chapter = io.legado.app.data.entities.BookChapter(
                url = currentUrl,
                title = chapterTitle,
                bookUrl = bookUrl,
                baseUrl = finalUrl,
                index = pageCount,
            )
            val chunk = if (contentRule.isBlank()) "" else
                runCatching { pageAnalyzer.getString(contentRule) }.getOrDefault("").trim()
            if (chunk.isNotBlank()) {
                if (output.isNotEmpty()) output.append("\n\n")
                output.append(cleanContentForReader(chunk, finalUrl))
            }
            pageCount++
            if (nextRule.isBlank() || output.length >= MAX_CHAPTER_TEXT_CHARS) break
            val nextRaw = runCatching { pageAnalyzer.getString(nextRule) }.getOrDefault("").trim()
            if (nextRaw.isBlank()) break
            val nextUrl = resolveUrl(finalUrl, nextRaw)
            if (!(nextUrl.startsWith("https://", true) || nextUrl.startsWith("http://", true))) break
            currentUrl = nextUrl
        }
        var text = output.toString().take(MAX_CHAPTER_TEXT_CHARS).trim()
        var contentGenericFallback = false
        val navHits = NAV_TEXT_MARKERS.count { text.contains(it) }
        if (text.length < 120 || navHits >= 4) {
            // 规则失配/站点改版兜底：找出页面里最大的一块正文。
            // 也覆盖“规则只抓到请登录/验证码提示”这类短文本，以及把整页导航一起抓进来的情况。
            val generic = extractGenericContent(lastDocument, lastDocumentUrl)
            if (generic.isNotBlank()) {
                val cleaned = cleanContentForReader(generic, lastDocumentUrl).take(MAX_CHAPTER_TEXT_CHARS).trim()
                if (cleaned.length > text.length + 80 || (navHits >= 4 && cleaned.length >= text.length / 2)) {
                    ReaderLog.i(logTag, "正文规则结果过短/含导航，通用正文解析补全：${source.name} ${chapterTitle.take(30)}")
                    text = cleaned
                    contentGenericFallback = true
                }
            }
        }
        if (text.isBlank()) error("没有提取到章节正文。请检查 ruleContent.content，或该书源站点是否已改版")
        repository.cacheContent(source.id, cacheKey, ruleSignature, text)
        ReaderLog.i(
            logTag,
            "正文链路完成：${source.name} ${chapterTitle.take(40)} ${text.length} 字符 / $pageCount 页" +
                (if (contentGenericFallback) "（通用正文兜底）" else "") +
                "，耗时 ${System.currentTimeMillis() - chapterStartedAt}ms",
        )
        text
    }

    suspend fun readBook(sourceId: String, bookUrl: String, title: String, author: String): String = withContext(Dispatchers.IO) {
        val source = repository.get(sourceId) ?: error("找不到原书源；请重新导入书源文件")
        val config = runtimeConfig(source)
        readerRhinoEngine.activateBookSession(bookSessionKey(source.id, bookUrl))
        val ruleData = ReaderSourceRuleData(source.id)
        repository.readCachedContent(source.id, bookUrl, readerContentRuleSignature(source.rawJson))?.let { return@withContext it }
        val infoUrl = resolveUrl(source.sourceUrl, bookUrl)
        val (infoBody, infoFinalUrl, infoType) = fetch(infoUrl, MAX_RESPONSE_BYTES, headers = headers(config))
        val info = parseResponse(infoBody, infoFinalUrl, infoType)
        val bookInfoRules = config.optJSONObject("ruleBookInfo") ?: JSONObject()
        val tocUrlRule = bookInfoRules.optString("tocUrl").trim()
        val tocValue = when {
            tocUrlRule.isBlank() -> infoFinalUrl
            looksLikeTemplateUrl(tocUrlRule) -> interpolate(tocUrlRule, info)
            else -> value(info, tocUrlRule, infoFinalUrl, source.rawJson, ruleData = ruleData).ifBlank { infoFinalUrl }
        }
        val tocUrl = if (tocUrlRule.isBlank()) infoFinalUrl else resolveUrl(infoFinalUrl, tocValue)
        val contentRules = config.optJSONObject("ruleContent") ?: error("书源缺少 ruleContent")
        val contentRule = contentRules.optString("content").trim().ifBlank { error("书源缺少正文提取规则 content") }

        if (tocUrl == infoFinalUrl) {
            val direct = value(info, contentRule, infoFinalUrl, source.rawJson, ruleData = ruleData)
            if (direct.isNotBlank()) {
                val cleaned = cleanContentForReader(direct, infoFinalUrl)
                repository.cacheContent(source.id, bookUrl, readerContentRuleSignature(source.rawJson), cleaned)
                return@withContext cleaned
            }
        }

        val (tocBody, tocFinalUrl, tocType) = if (tocUrl == infoFinalUrl) Triple(infoBody, infoFinalUrl, infoType) else fetch(tocUrl, MAX_RESPONSE_BYTES, headers = headers(config))
        val toc = parseResponse(tocBody, tocFinalUrl, tocType)
        val tocRules = config.optJSONObject("ruleToc") ?: JSONObject()
        val chapterListRule = tocRules.optString("chapterList").trim()
        val chapterNodes = if (chapterListRule.isBlank()) emptyList() else extract(toc, chapterListRule, tocFinalUrl, sourceJson = source.rawJson, ruleData = ruleData)
        if (chapterNodes.isEmpty()) {
            val direct = value(toc, contentRule, tocFinalUrl, source.rawJson, ruleData = ruleData)
            if (direct.isNotBlank()) {
                val cleaned = cleanContentForReader(direct, tocFinalUrl)
                repository.cacheContent(source.id, bookUrl, readerContentRuleSignature(source.rawJson), cleaned)
                return@withContext cleaned
            }
            error("目录规则未提取到章节。该书源可能使用了暂不支持的规则或需要登录")
        }

        val content = StringBuilder()
        var chapterCount = 0
        for (chapter in chapterNodes.take(MAX_CHAPTERS)) {
            val chapterName = value(chapter, tocRules.optString("chapterName"), tocFinalUrl, source.rawJson, ruleData = ruleData).ifBlank { "第 ${chapterCount + 1} 章" }
            val chapterUrlRule = tocRules.optString("chapterUrl").trim()
            val chapterUrlRaw = if (looksLikeTemplateUrl(chapterUrlRule)) interpolate(chapterUrlRule, chapter) else value(chapter, chapterUrlRule, tocFinalUrl, source.rawJson, ruleData = ruleData)
            if (chapterUrlRaw.isBlank()) continue
            val chapterUrl = resolveUrl(tocFinalUrl, chapterUrlRaw)
            val (chapterBody, chapterFinalUrl, chapterType) = if (chapterUrl == infoFinalUrl) Triple(infoBody, infoFinalUrl, infoType) else fetch(chapterUrl, MAX_CHAPTER_BYTES, headers = headers(config))
            val chapterDoc = parseResponse(chapterBody, chapterFinalUrl, chapterType)
            val chapterText = value(chapterDoc, contentRule, chapterFinalUrl, source.rawJson, ruleData = ruleData)
            if (chapterText.isBlank()) continue
            if (content.isNotEmpty()) content.append("\n\n")
            content.append(chapterName.trim()).append("\n\n").append(cleanContentForReader(chapterText, chapterFinalUrl))
            chapterCount++
            if (content.length >= MAX_BOOK_TEXT_CHARS) break
        }
        if (content.isEmpty()) error("已读取目录，但没有提取到正文。请检查 ruleContent.content 规则")
        val result = content.toString()
        val truncated = result.length > MAX_BOOK_TEXT_CHARS || chapterNodes.size > MAX_CHAPTERS
        val finalText = result.take(MAX_BOOK_TEXT_CHARS) + if (truncated) "\n\n（正文已达到本地读取上限，未加载的后续章节可稍后继续阅读。）" else ""
        repository.cacheContent(source.id, bookUrl, readerContentRuleSignature(source.rawJson), finalText)
        finalText
    }

    /**
     * 通用目录解析：不依赖书源规则，直接在一棵 HTML 文档里找“最大的一组章节链接”。
     *
     * 判定：链接文本命中常见章节命名（第N章/第N回/序章/番外/Chapter N/纯数字编号），
     * 且这些链接大多共享同一个父节点。命中不足 5 条视为非目录页，避免把导航菜单当章节。
     */
    /**
     * 通用正文解析：规则失配或站点改版时，找页面里“文字最多、链接占比最低”的正文容器。
     * 只处理 HTML 文档；JSON API 书源仍完全依赖规则。
     */
    private fun extractGenericContent(root: Any?, baseUrl: String): String {
        val document: Document = when (root) {
            is Document -> root
            is Element -> root.ownerDocument() ?: return ""
            else -> return ""
        }
        val body = document.body() ?: return ""
        val candidates = LinkedHashSet<Element>()
        GENERIC_CONTENT_SELECTORS.forEach { selector ->
            runCatching { document.select(selector).take(3) }
                .getOrDefault(emptyList())
                .forEach { candidates += it }
        }
        val scanned = document.select("div,section,article")
            .asSequence()
            .map { element -> element to element.text().length }
            .filter { (_, textLength) -> textLength in 300..400_000 }
            .sortedByDescending { (_, textLength) -> textLength }
            .take(24)
            .map { (element, _) -> element }
            .toList()
        candidates += scanned
        var best: Element? = null
        var bestScore = 0.0
        for (element in candidates) {
            if (element === body) continue
            val tag = element.tagName().lowercase(Locale.ROOT)
            if (tag in setOf("nav", "header", "footer", "aside", "form")) continue
            val text = element.text().trim()
            if (text.length < 200) continue
            val marker = (element.className() + " " + element.id()).lowercase(Locale.ROOT)
            if (GENERIC_CONTENT_NOISE_KEYS.any { marker.contains(it) }) continue
            val linkTextLength = element.select("a").sumOf { it.text().length }
            val linkRatio = linkTextLength.toDouble() / text.length.coerceAtLeast(1)
            if (linkRatio > 0.35) continue
            val paragraphs = element.select("p").size
            val score = text.length * (1.0 - linkRatio.coerceAtMost(0.9)) +
                paragraphs * 40.0 -
                element.select("script,style,nav,aside").size * 60.0
            if (score > bestScore) {
                bestScore = score
                best = element
            }
        }
        val chosen = best ?: return ""
        val html = chosen.html().trim()
        return if (html.length >= 200) html else chosen.text().trim().takeIf { it.length >= 200 }.orEmpty()
    }

    private fun extractGenericToc(root: Any, baseUrl: String): List<ReaderSourceChapter> {
        val document: Document = when (root) {
            is Document -> root
            is Element -> root.ownerDocument() ?: return emptyList()
            else -> return emptyList()
        }
        val anchors = document.select("a[href]").mapNotNull { a ->
            val text = a.text().trim().replace(Regex("\\s+"), " ")
            val href = a.attr("href").trim()
            if (text.isEmpty() || text.length > 80 || href.isEmpty()) return@mapNotNull null
            if (href.startsWith("javascript:", true) || href.startsWith("#")) return@mapNotNull null
            if (!CHAPTER_TITLE_PATTERN.containsMatchIn(text)) return@mapNotNull null
            val url = resolveUrl(baseUrl, href)
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return@mapNotNull null
            Triple(a.parent(), text, url)
        }
        if (anchors.size < 5) return emptyList()
        // 同一目录容器的链接占比最高，取该容器下的链接，过滤站点侧边栏等噪声。
        val bestParent = anchors.groupingBy { it.first }.eachCount().maxByOrNull { it.value } ?: return emptyList()
        if (bestParent.value < 5) return emptyList()
        val picked = anchors.filter { it.first == bestParent.key }
        return picked
            .distinctBy { it.third }
            .map { ReaderSourceChapter(it.second.take(180), it.third) }
    }

    private fun bookSessionKey(sourceId: String, bookUrl: String): String =
        "book:" + stableSessionHash("$sourceId|${canonicalBookIdentity(bookUrl)}")

    /** Stable identity across URL case/default-port/fragment variations, without dropping query IDs. */
    private fun canonicalBookIdentity(rawUrl: String): String = runCatching {
        val uri = java.net.URI(rawUrl.trim()).normalize()
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return@runCatching uri.toASCIIString()
        val host = uri.host?.lowercase(Locale.ROOT) ?: return@runCatching uri.toASCIIString()
        val defaultPort = (scheme == "http" && uri.port == 80) || (scheme == "https" && uri.port == 443)
        buildString {
            append(scheme).append("://")
            uri.rawUserInfo?.let { append(it).append('@') }
            if (host.contains(':')) append('[').append(host).append(']') else append(host)
            if (uri.port >= 0 && !defaultPort) append(':').append(uri.port)
            append(uri.rawPath.orEmpty())
            uri.rawQuery?.let { append('?').append(it) }
        }
    }.getOrDefault(rawUrl.trim())

    private fun provisionalBookSessionKey(sourceId: String, queryOrGroup: String, index: Int): String =
        "row:" + stableSessionHash("$sourceId|$queryOrGroup|$index")

    private fun stableSessionHash(value: String): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }

    private data class RequestSpec(
        val url: String,
        val method: String,
        val body: String?,
        val headers: Map<String, String>,
        val responseCharset: String? = null,
        val requestCharset: String = "UTF-8",
        /** JS 搜索地址求值后的原始 URL（含 options 文本），供书源脚本 java.get('url') 跨引擎读取 */
        val jsSeedUrl: String? = null,
    )

    private data class ParsedSearchOptions(
        val method: String = "GET",
        val body: String? = null,
        val charset: String? = null,
        val headers: Map<String, String> = emptyMap(),
        val webViewRequested: Boolean = false,
    )

    /**
     * Legado searchUrl options are commonly JSON-like objects with single-quoted keys/values.
     * Parse structured values first; keep a conservative regex fallback for older hand-written
     * sources. Unknown options are ignored (never evaluated as JavaScript).
     */
    private fun parseSearchOptions(optionsText: String): ParsedSearchOptions {
        if (optionsText.isBlank()) return ParsedSearchOptions()
        val parsed = runCatching { org.json.JSONTokener(optionsText).nextValue() as? JSONObject }.getOrNull()
        if (parsed == null) {
            val method = Regex("(?i)['\"]method['\"]\\s*:\\s*['\"](GET|POST)['\"]")
                .find(optionsText)?.groupValues?.getOrNull(1)?.uppercase(Locale.ROOT) ?: "GET"
            val body = Regex("(?i)['\"]body['\"]\\s*:\\s*(['\"])([\\s\\S]*?)\\1")
                .find(optionsText)?.groupValues?.getOrNull(2)
            val rawCharset = Regex("(?i)['\"]charset['\"]\\s*:\\s*['\"]([^'\"]+)['\"]")
                .find(optionsText)?.groupValues?.getOrNull(1)
            val charset = rawCharset?.takeIf { value -> runCatching { java.nio.charset.Charset.forName(value) }.isSuccess }
            val webViewRequested = Regex("(?i)['\"]webView['\"]\\s*:\\s*true").containsMatchIn(optionsText)
            val fallbackHeaders = linkedMapOf<String, String>()
            for (name in listOf("User-Agent", "Cookie", "Referer", "Origin", "Accept", "Content-Type")) {
                val value = Regex("(?i)['\"]${Regex.escape(name)}['\"]\\s*:\\s*(['\"])([\\s\\S]*?)\\1")
                    .find(optionsText)?.groupValues?.getOrNull(2)
                if (!value.isNullOrBlank()) putSafeHeader(fallbackHeaders, name, value)
            }
            Regex("(?i)['\"]([xX]-[A-Za-z0-9-]+)['\"]\\s*:\\s*(['\"])([\\s\\S]*?)\\2")
                .findAll(optionsText).forEach { match -> putSafeHeader(fallbackHeaders, match.groupValues[1], match.groupValues[3]) }
            return ParsedSearchOptions(method, body, charset, fallbackHeaders, webViewRequested)
        }

        fun fieldValue(obj: JSONObject, name: String): Any? {
            val actual = obj.keys().asSequence().firstOrNull { it.equals(name, ignoreCase = true) } ?: return null
            return obj.opt(actual).takeUnless { it == JSONObject.NULL }
        }
        fun textValue(obj: JSONObject, name: String): String? = fieldValue(obj, name)?.toString()
            ?.takeIf { it.isNotBlank() && !it.equals("null", true) }

        val method = textValue(parsed, "method")?.uppercase(Locale.ROOT)?.takeIf { it == "GET" || it == "POST" } ?: "GET"
        val body = textValue(parsed, "body")?.take(64 * 1024)
        val charset = textValue(parsed, "charset")?.takeIf { value ->
            runCatching { java.nio.charset.Charset.forName(value) }.isSuccess
        }
        val requestHeaders = linkedMapOf<String, String>()
        val nestedHeaders = fieldValue(parsed, "headers")
        val headerObject = when (nestedHeaders) {
            is JSONObject -> nestedHeaders
            is String -> runCatching { JSONObject(nestedHeaders) }.getOrNull()
            else -> null
        }
        headerObject?.keys()?.forEach { key ->
            val value = headerObject.opt(key)?.takeUnless { it == JSONObject.NULL }?.toString()
            if (value != null) putSafeHeader(requestHeaders, key, value)
        }
        // Some source packs place common HTTP headers directly beside method/body.
        val directHeaderNames = setOf("user-agent", "cookie", "referer", "origin", "accept", "accept-language", "content-type", "authorization")
        parsed.keys().forEach { key ->
            val normalized = key.lowercase(Locale.ROOT)
            if (normalized in directHeaderNames || normalized.startsWith("x-")) {
                val value = textValue(parsed, key)
                if (value != null) putSafeHeader(requestHeaders, key, value)
            }
        }
        val webViewRequested = textValue(parsed, "webView")?.equals("true", ignoreCase = true) == true
        return ParsedSearchOptions(method, body, charset, requestHeaders, webViewRequested)
    }

    /** Merge headers case-insensitively and reject invalid or hop-by-hop header injection. */
    private fun putSafeHeader(target: MutableMap<String, String>, rawName: String, rawValue: String) {
        val name = rawName.trim()
        val value = rawValue.trim()
        if (!name.matches(Regex("[A-Za-z0-9!#$%&'*+.^_`|~-]{1,80}"))) return
        if (name.equals("host", true) || name.equals("content-length", true) ||
            name.equals("connection", true) || name.equals("transfer-encoding", true) ||
            name.equals("upgrade", true) || name.equals("proxy-authorization", true)) return
        if (value.isBlank() || value.length > 2048 || value.any { it == '\r' || it == '\n' }) return
        target.keys.firstOrNull { it.equals(name, ignoreCase = true) }?.let(target::remove)
        target[name] = value
    }

    private fun prepareSearchRequest(config: JSONObject, query: String, page: Int = 1): RequestSpec {
        var jsSeedUrl: String? = null
        val sourceUrl = config.optString("bookSourceUrl").trim()
        var raw = config.optString("searchUrl").trim()
        if (raw.isBlank()) error("该书源没有配置搜索地址 searchUrl")
        // JS 搜索地址：@js: 规则执行后得到真实 URL（可能形如 url=baseUrl+"/so/{{key}}.html"）
        if (readerRhinoEngine.isJsRule(raw)) {
            val jsUrl = readerRhinoEngine.applyJsRule(
                rule = raw,
                result = query,
                baseUrl = sourceUrl,
                key = query,
                page = page,
            )
            if (jsUrl.isNullOrBlank()) error("JS 搜索地址求值失败")
            raw = jsUrl
            // 兼容 "url=..." 前缀（部分书源写法）
            if (raw.startsWith("url=", true)) raw = raw.substring(4)
            if (raw.startsWith("url :", true) || raw.startsWith("url:", true)) raw = raw.substringAfter(':')
            jsSeedUrl = jsUrl
        }
        // Legado commonly appends JSON-like request options: /search,{'method':'post','body':'key={{key}}'}.
        // Parse headers and scalar options without evaluating arbitrary source-provided code.
        val optionsMatch = Regex(",\\s*(\\{[\\s\\S]*\\})\\s*$").find(raw)
        val optionsText = optionsMatch?.groupValues?.getOrNull(1).orEmpty()
        val options = parseSearchOptions(optionsText)
        ReaderLog.d(logTag, "搜索地址解析：raw=${raw.take(120)} options=${optionsText.take(80)}")
        if (options.webViewRequested) {
            ReaderLog.w(logTag, "该书源搜索选项声明 webView=true；当前使用受限 HTTP 请求通道，不模拟完整浏览器脚本环境")
        }
        val requestCharset = options.charset ?: "UTF-8"
        var urlTemplate = if (optionsMatch != null) raw.substring(0, optionsMatch.range.first).trim() else raw
        val encoded = URLEncoder.encode(query, requestCharset)
        fun pageTokens(value: String): String = value
            .replace("{{page-1}}", (page - 1).coerceAtLeast(0).toString(), true)
            .replace("{{page+1}}", (page + 1).toString(), true)
            .replace("{{page}}", page.toString(), true)
        urlTemplate = pageTokens(urlTemplate).replace("{{key}}", encoded, true)
        val target = resolveUrl(sourceUrl, urlTemplate)
        val body = options.body?.let { pageTokens(it).replace("{{key}}", encoded, true) }
        val requestHeaders = headers(config).toMutableMap()
        options.headers.forEach { (key, value) ->
            putSafeHeader(requestHeaders, key, pageTokens(value).replace("{{key}}", encoded, true))
        }
        if (options.charset != null && requestHeaders.keys.none { it.equals("Accept-Charset", true) }) {
            putSafeHeader(requestHeaders, "Accept-Charset", options.charset)
        }
        return RequestSpec(
            url = target,
            method = options.method,
            body = body.takeIf { options.method == "POST" },
            headers = requestHeaders,
            responseCharset = options.charset,
            requestCharset = requestCharset,
            jsSeedUrl = jsSeedUrl,
        )
    }

    private data class ExploreEntry(val title: String, val url: String)

    /** Normalize legacy and modern source definitions through Legado's own BookSource parser. */
    private fun runtimeConfig(source: ReaderBookSource): JSONObject =
        ReaderLegadoBookSourceAdapter.runtimeConfigCached(
            rawJson = source.rawJson,
            fallbackUrl = source.sourceUrl,
            fallbackName = source.name,
            fallbackEnabled = source.enabled,
            fallbackPriority = source.priority,
            sourceId = source.id,
        )

    /**
     * Legado accepts exploreUrl as JSON as well as legacy `title::url` lines (including &&).
     * The legacy converter may also leave an @js:/<js> rule which returns either form.
     */
    private fun parseExploreEntries(rawRule: String, baseUrl: String): List<ExploreEntry> {
        val evaluated = if (readerRhinoEngine.isJsRule(rawRule)) {
            readerRhinoEngine.applyJsRule(rule = rawRule, result = "", baseUrl = baseUrl).orEmpty().trim()
        } else rawRule.trim()
        if (evaluated.isBlank()) return emptyList()

        val jsonValue = runCatching { org.json.JSONTokener(evaluated).nextValue() }.getOrNull()
        if (jsonValue is JSONArray) {
            return (0 until jsonValue.length()).mapNotNull { index ->
                val item = jsonValue.optJSONObject(index) ?: return@mapNotNull null
                val url = firstNonBlank(item, "url", "exploreUrl", "link").trim()
                if (url.isBlank()) return@mapNotNull null
                ExploreEntry(firstNonBlank(item, "title", "name", "group").ifBlank { "分类 ${index + 1}" }, url)
            }
        }
        if (jsonValue is JSONObject) {
            val directUrl = firstNonBlank(jsonValue, "url", "exploreUrl", "link").trim()
            if (directUrl.isNotBlank()) {
                return listOf(ExploreEntry(firstNonBlank(jsonValue, "title", "name").ifBlank { "发现" }, directUrl))
            }
            return jsonValue.keys().asSequence().mapNotNull { key ->
                val value = jsonValue.opt(key)?.toString()?.trim().orEmpty()
                value.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                    ?.let { ExploreEntry(key.trim().ifBlank { "发现" }, it) }
            }.toList()
        }

        return evaluated.split(Regex("(?:\\r?\\n|&&)+"))
            .mapNotNull { line ->
                val item = line.trim().trimEnd(';')
                if (item.isBlank()) return@mapNotNull null
                val separator = item.indexOf("::")
                val title = if (separator > 0) item.substring(0, separator).trim() else "发现分类"
                val url = if (separator > 0) item.substring(separator + 2).trim() else item
                if (url.isBlank()) null else ExploreEntry(title.ifBlank { "发现分类" }, url)
            }
    }

    private fun firstNonBlank(json: JSONObject, vararg keys: String): String =
        keys.firstNotNullOfOrNull { key ->
            json.optString(key).trim().takeIf { it.isNotBlank() && !it.equals("null", true) }
        }.orEmpty()

    private fun headers(config: JSONObject): Map<String, String> {
        val result = linkedMapOf(
            "User-Agent" to "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36",
            "Accept-Language" to "zh-CN,zh;q=0.9,en;q=0.6",
        )
        val rawRule = config.optString("header").trim()
        val raw = if (rawRule.isNotBlank() && readerRhinoEngine.isJsRule(rawRule)) {
            runCatching {
                readerRhinoEngine.applyJsRule(
                    rule = rawRule,
                    result = "",
                    baseUrl = config.optString("bookSourceUrl"),
                ).orEmpty().trim()
            }.getOrDefault("")
        } else rawRule
        runCatching { JSONObject(raw) }.getOrNull()?.let { obj ->
            obj.keys().forEach { key ->
                obj.opt(key)?.takeUnless { it == JSONObject.NULL }?.toString()?.let { putSafeHeader(result, key, it) }
            }
        }
        // 大量中文站点按 Referer 判断来源；书源没写时补站点首页，降低 403/防盗链概率。
        if (result.keys.none { it.equals("Referer", true) }) {
            config.optString("bookSourceUrl").trim().takeIf { it.startsWith("http") }?.let {
                putSafeHeader(result, "Referer", it.trimEnd('/') + "/")
            }
        }
        return result
    }

    /**
     * 书源链路统一请求入口：遇到网络抖动或临时性 HTTP 错误（408/425/429/5xx）自动退避重试，
     * 每次重试都写入运行日志，避免一次瞬时失败直接让搜索/目录/正文整条链路失败。
     */
    private fun fetch(
        address: String,
        maxBytes: Int,
        method: String = "GET",
        requestBody: String? = null,
        headers: Map<String, String> = emptyMap(),
        connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = READ_TIMEOUT_MS,
        responseCharset: String? = null,
        requestCharset: String = "UTF-8",
    ): Triple<String, String, String> {
        var attempt = 0
        while (true) {
            try {
                return fetchOnce(
                    address, maxBytes, method, requestBody, headers,
                    connectTimeoutMs, readTimeoutMs, responseCharset, requestCharset,
                )
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (attempt >= MAX_FETCH_RETRIES || !isRetryableFetchFailure(failure)) throw failure
                attempt++
                val delayMs = if (attempt == 1) 350L else 800L
                ReaderLog.w(
                    logTag,
                    "请求失败将重试（$attempt/$MAX_FETCH_RETRIES）：${failure.message.orEmpty().take(120).ifBlank { failure.javaClass.simpleName }}；${delayMs}ms 后重试",
                )
                // 使用 LockSupport 做短退避，避免阻塞检测把书源请求线程当成同步 sleep 热点。
                java.util.concurrent.locks.LockSupport.parkNanos(delayMs * 1_000_000L)
            }
        }
    }

    private fun isRetryableFetchFailure(failure: Throwable): Boolean {
        var cursor: Throwable? = failure
        while (cursor != null) {
            if (cursor is java.io.IOException) return true
            cursor = cursor.cause
        }
        return Regex("^HTTP (408|425|429|5\\d\\d)\\b").containsMatchIn(failure.message.orEmpty())
    }

    private fun fetchOnce(
        address: String,
        maxBytes: Int,
        method: String = "GET",
        requestBody: String? = null,
        headers: Map<String, String> = emptyMap(),
        connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = READ_TIMEOUT_MS,
        responseCharset: String? = null,
        requestCharset: String = "UTF-8",
    ): Triple<String, String, String> {
        var currentUrl = URL(address)
        require(currentUrl.protocol.equals("https", true) || currentUrl.protocol.equals("http", true)) { "仅允许 HTTP/HTTPS 地址" }
        val initialHost = currentUrl.host.lowercase(Locale.ROOT)
        var currentMethod = method.uppercase(Locale.ROOT)
        var currentBody = requestBody
        repeat(MAX_SOURCE_REDIRECTS + 1) { redirectIndex ->
            val sameHost = currentUrl.host.equals(initialHost, true)
            val connection = (currentUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = currentMethod
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json, text/html, text/plain, */*")
                setRequestProperty("User-Agent", "QingfengToolboxReader/2.3")
                if (headers.keys.none { it.equals("Accept-Encoding", true) }) {
                    setRequestProperty("Accept-Encoding", "gzip, deflate")
                }
                headers.forEach { (key, value) ->
                    if (sameHost || (!key.equals("Cookie", true) && !key.equals("Authorization", true))) {
                        setRequestProperty(key, value)
                    }
                }
                val cookieHeader = runCatching {
                    cookieStore.cookieManager.get(currentUrl.toURI(), emptyMap())
                        .entries.firstOrNull { it.key.equals("Cookie", true) }?.value.orEmpty().joinToString("; ")
                }.getOrDefault("")
                val explicitCookie = if (sameHost) headers.entries.firstOrNull { it.key.equals("Cookie", true) }?.value.orEmpty() else ""
                val allCookies = listOf(cookieHeader, explicitCookie).filter(String::isNotBlank).distinct().joinToString("; ")
                if (allCookies.isNotBlank()) setRequestProperty("Cookie", allCookies)
                if (currentMethod == "POST" && currentBody != null) {
                    doOutput = true
                    if (headers.keys.none { it.equals("Content-Type", true) }) {
                        setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=$requestCharset")
                    }
                }
            }
            try {
                if (currentMethod == "POST" && currentBody != null) {
                    val bodyCharset = runCatching { java.nio.charset.Charset.forName(requestCharset) }.getOrDefault(Charsets.UTF_8)
                    val bodyBytes = currentBody!!.toByteArray(bodyCharset)
                    require(bodyBytes.size <= MAX_REQUEST_BODY_BYTES) { "书源请求正文超过安全上限" }
                    connection.outputStream.use { it.write(bodyBytes) }
                }
                val code = connection.responseCode
                runCatching { cookieStore.receiveResponse(currentUrl.toURI(), connection.headerFields) }
                ReaderLog.i(logTag, "HTTP $currentMethod ${currentUrl.host}${currentUrl.path.take(80)} → $code (${connection.contentLength} B)")
                if (code in 300..399) {
                    require(redirectIndex < MAX_SOURCE_REDIRECTS) { "书源重定向次数超过限制" }
                    val location = connection.getHeaderField("Location") ?: error("重定向响应缺少 Location")
                    currentUrl = URL(currentUrl, location)
                    require(currentUrl.protocol.equals("https", true) || currentUrl.protocol.equals("http", true)) { "重定向目标协议不安全" }
                    if (code in listOf(301, 302, 303) && currentMethod == "POST") {
                        currentMethod = "GET"
                        currentBody = null
                    }
                    return@repeat
                }
                if (code !in 200..299) {
                    val where = currentUrl.host + currentUrl.path.orEmpty().take(80)
                    val hint = when (code) {
                        404 -> "，该地址在站点上不存在，多半是目录/章节规则生成的链接有误"
                        403 -> "，站点拒绝了该请求，通常是缺少 Referer/Cookie 或需要登录"
                        429 -> "，请求过于频繁，请稍后再试"
                        else -> ""
                    }
                    error("HTTP $code $where$hint")
                }
                val contentType = connection.contentType.orEmpty()
                val bytes = connection.inputStream.use { input ->
                    ReaderSourceResponseDecoder.readBoundedResponse(
                        input = input,
                        contentEncoding = connection.getHeaderField("Content-Encoding"),
                        maxBytes = maxBytes,
                    )
                }
                // Source-defined response charset is respected, while BOM / HTTP charset / HTML
                // meta declarations are detected for legacy Chinese sites that omit HTTP charset.
                val decoded = ReaderSourceResponseDecoder.decode(bytes, contentType, responseCharset)
                return Triple(decoded, connection.url.toString(), contentType)
            } finally { connection.disconnect() }
        }
        error("书源重定向后未返回有效内容")
    }

    private fun parseResponse(body: String, url: String, contentType: String): Any {
        val trimmed = body.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (contentType.contains("json", true) || trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return runCatching { org.json.JSONTokener(trimmed).nextValue() }.getOrElse { Jsoup.parse(body, url) }
        }
        return Jsoup.parse(body, url)
    }

    private fun extract(root: Any, expression: String, baseUrl: String, sourceJson: String? = null, seedUrl: String? = null, ruleData: RuleDataInterface? = null): List<Any> {
        val rule = expression.trim()
        if (rule.isBlank()) return emptyList()
        // 全面走 Legado 规则引擎（CSS 链 / JSONPath / XPath / JS / && || %% / ## 正则 / @put / {{}}）
        val start = System.currentTimeMillis()
        val result = try {
            newAnalyzeRule(root, baseUrl, sourceJson, seedUrl, ruleData).getElements(rule)
        } catch (failure: Exception) {
            ReaderLog.e(logTag, "extract 异常：rule=$rule err=${failure.message.orEmpty().take(120)}")
            throw failure
        }
        ReaderLog.d(logTag, "extract：rule=${rule.take(80)} 命中 ${result.size} 个（${System.currentTimeMillis() - start}ms）")
        return result
    }

    /**
     * 构造原版 Legado AnalyzeRule（全套运行时已随源码搬入）：
     *  - JS 求值注入该书源专属 RhinoScriptEngine，不走音乐 QuickJS
     *  - 网络请求受 Reader 端请求边界约束
     *  - java.get/put 走当前 ReaderSourceRuleData，并镜像到书源专属 Rhino 会话
     */
    private fun newAnalyzeRule(root: Any, baseUrl: String, sourceJson: String? = null, seedUrl: String? = null, sharedRuleData: RuleDataInterface? = null): AnalyzeRule {
        val ruleData = sharedRuleData ?: ReaderSourceRuleData(sourceJson?.let { runCatching { JSONObject(it).optString("bookSourceUrl") }.getOrDefault("reader") } ?: "reader")
        // 跨阶段 seed：searchUrl 的 @js: 由该书源专属 Rhino 实例求值得到原始 URL（含 options），
        // 存入当前 Reader RuleData，并由 ReaderRhinoEngine 同步到书源会话，供后续阶段读取。
        seedUrl?.let { ruleData.putVariable("url", it) }
        // 真实书源（source.getKey() 等脚本调用需要），由 rawJson 解析
        val bookSource = sourceJson?.let {
            runCatching { ReaderLegadoBookSourceAdapter.parseRawCached(it) }.getOrNull()
        }?.apply { setUserNameSpace(ruleData.getUserNameSpace()) }
        return AnalyzeRule(
            ruleData = ruleData,
            source = bookSource,
            debugLog = null,
            scriptEvaluator = readerRhinoEngine,
            ajaxOverride = readerRhinoEngine::ajax,
        ).setContent(root, baseUrl)
    }

    private fun extractRaw(root: Any, expression: String, baseUrl: String): List<Any> {
        val rule = expression.trim()
        if (rule.isBlank()) return emptyList()
        // JS 规则：整体交给 ReaderRhinoEngine，返回单个字符串结果作为单元素列表
        if (readerRhinoEngine.isJsRule(rule)) {
            val raw = scalarText(root)
            val jsResult = readerRhinoEngine.applyJsRule(
                rule = rule,
                result = raw,
                baseUrl = baseUrl,
                nodeHtml = if (root is Element) root.outerHtml() else "",
            )
            return if (jsResult.isNullOrBlank()) emptyList() else listOf(jsResult)
        }
        if (rule.equals("all", ignoreCase = true)) {
            return when (root) {
                is Document -> listOf(root.text())
                is Element -> listOf(root.text())
                is JSONObject, is JSONArray -> listOf(root.toString())
                else -> emptyList()
            }
        }
        if (root is JSONObject || root is JSONArray) {
            if (rule.startsWith("$") || rule.startsWith("{")) {
                val jsonRule = rule.removePrefix("{").removeSuffix("}")
                return jsonPath(root, jsonRule).mapNotNull { value -> if (value == JSONObject.NULL) null else value }
            }
            val value = jsonPath(root, "$.${rule.trim().trim('.')}")
            return value.filterNot { it == null || it == JSONObject.NULL }.filterNotNull()
        }
        if (root is Document || root is Element) {
            if (isLegacyHtmlRule(rule)) return extractLegacyHtmlRule(root, rule, baseUrl)
            val (selector, mode) = selectorParts(rule)
            if (selector.isBlank()) return listOf(root)
            return runCatching {
                val isXpath = selector.startsWith("//") || selector.startsWith("(") || selector.startsWith("./")
                val attributeMatch = if (isXpath) Regex("/\\s*@([A-Za-z_:][-A-Za-z0-9_:.]*)$").find(selector) else null
                val textNodeMatch = if (isXpath) Regex("/\\s*text\\(\\)$").find(selector) else null
                val elements = when {
                    attributeMatch != null -> {
                        val parentPath = selector.substring(0, attributeMatch.range.first)
                        val attr = attributeMatch.groupValues[1]
                        val selected = if (root is Element) root.selectXpath(parentPath) else (root as Document).selectXpath(parentPath)
                        return selected.map { element -> element.attr(attr) }
                    }
                    textNodeMatch != null -> {
                        val parentPath = selector.substring(0, textNodeMatch.range.first)
                        val selected = if (root is Element) root.selectXpath(parentPath) else (root as Document).selectXpath(parentPath)
                        return selected.map { element -> element.text() }
                    }
                    isXpath -> if (root is Element) root.selectXpath(selector) else (root as Document).selectXpath(selector)
                    else -> if (root is Element) root.select(selector) else (root as Document).select(selector)
                }
                elements.map { element -> when (mode) {
                    "text" -> element.text()
                    "owntext" -> element.ownText()
                    "html" -> element.html()
                    "href" -> element.attr("href")
                    "src" -> element.attr("src")
                    "content" -> element.attr("content")
                    "value" -> element.attr("value")
                    "element" -> element
                    else -> element.attr(mode)
                } }
            }.getOrElse { emptyList() }
        }
        return emptyList()
    }

    /** Detect the compact selector dialect used by many Legado/阅读 book-source JSON files. */
    private fun isLegacyHtmlRule(expression: String): Boolean {
        val trimmed = expression.trim()
        if (trimmed.startsWith("@css:", true) || trimmed.startsWith("@xpath:", true) ||
            trimmed.startsWith("//") || trimmed.startsWith("./") || trimmed.startsWith("(")) return false
        return Regex("(?i)(^|@)(class|tag|id)\\.").containsMatchIn(trimmed) ||
            Regex("(?i)(^|@)(text|owntext|html|href|src|content|value)(\\.|$)").containsMatchIn(trimmed) ||
            trimmed.contains("@tag.", true) || trimmed.contains("@class.", true) || trimmed.contains("@id.", true)
    }

    /**
     * Supports common legacy rules such as class.bookbox, tag.a.0@href and
     * class.item.0@tag.a.0@text. JS segments are routed through the Reader-owned Rhino engine.
     */
    private fun extractLegacyHtmlRule(root: Any, expression: String, baseUrl: String): List<Any> {
        val parts = expression.split('@').map { it.trim() }.filter { it.isNotBlank() }
        if (parts.isEmpty()) return emptyList()
        var current: List<Any> = listOf(root)
        for ((partIndex, rawPart) in parts.withIndex()) {
            val part = rawPart.trim()
            if (part.startsWith("js:", true) || part.startsWith("<js>", true) || part.contains("@js:", true)) {
                // 执行 JS：对当前节点（文本/HTML）求值，结果作为新的当前节点
                val nodeText = current.joinToString("\n") { scalarText(it) }
                val nodeHtml = current.filterIsInstance<Element>().joinToString("\n") { it.outerHtml() }
                val jsResult = readerRhinoEngine.applyJsRule(
                    rule = part,
                    result = nodeText,
                    baseUrl = baseUrl,
                    nodeHtml = nodeHtml,
                )
                if (jsResult.isNullOrBlank()) return emptyList()
                current = listOf(jsResult)
                continue
            }
            val atom = Regex("(?i)^(class|tag|id)\\.([A-Za-z0-9_-]+)(?:\\.(-?\\d+))?$", RegexOption.IGNORE_CASE).find(part)
            if (atom != null) {
                val kind = atom.groupValues[1].lowercase(Locale.ROOT)
                val name = atom.groupValues[2]
                val indexText = atom.groupValues[3]
                val selector = when (kind) {
                    "class" -> ".$name"
                    "id" -> "#$name"
                    else -> name
                }
                val selected = current.flatMap { node ->
                    when (node) {
                        is Document -> node.select(selector).toList()
                        is Element -> node.select(selector).toList()
                        else -> emptyList()
                    }
                }
                current = if (indexText.isNotBlank()) {
                    val requested = indexText.toIntOrNull() ?: 0
                    val indexed = if (requested < 0) selected.size + requested else requested
                    listOfNotNull(selected.getOrNull(indexed))
                } else selected
                continue
            }
            val indexedText = Regex("(?i)^(text|owntext|html|href|src|content|value)(?:\\.(-?\\d+))?$").find(part)
            if (indexedText != null) {
                val mode = indexedText.groupValues[1].lowercase(Locale.ROOT)
                val indexText = indexedText.groupValues[2]
                val values = current.mapNotNull { node ->
                    when (node) {
                        is Element -> when (mode) {
                            "text" -> node.text()
                            "owntext" -> node.ownText()
                            "html" -> node.html()
                            "href", "src", "content", "value" -> node.attr(mode)
                            else -> null
                        }
                        is Document -> when (mode) {
                            "text" -> node.text()
                            "html" -> node.html()
                            else -> null
                        }
                        else -> null
                    }
                }
                current = if (indexText.isNotBlank()) {
                    val requested = indexText.toIntOrNull() ?: 0
                    val indexed = if (requested < 0) values.size + requested else requested
                    listOfNotNull(values.getOrNull(indexed))
                } else values
                continue
            }
            // Permit a final bare attribute name after a selector, e.g. tag.a.0@href.
            if (part.matches(Regex("(?i)^(href|src|content|value|title|data-[a-z0-9_-]+)$"))) {
                current = current.mapNotNull { node -> (node as? Element)?.attr(part) }
                continue
            }
            // A plain CSS selector remains supported as a final segment.
            if (partIndex == 0 && (part.startsWith(".") || part.startsWith("#") || part.contains('>'))) {
                current = current.flatMap { node -> when (node) {
                    is Document -> node.select(part).toList()
                    is Element -> node.select(part).toList()
                    else -> emptyList()
                } }
            } else {
                return emptyList()
            }
        }
        return current
    }

    private fun selectorParts(expression: String): Pair<String, String> {
        var rule = expression.trim()
        val hadCssPrefix = rule.startsWith("@css:", ignoreCase = true)
        if (rule.startsWith("@css:", ignoreCase = true)) rule = rule.substringAfter(':')
        if (rule.startsWith("@xpath:", ignoreCase = true)) rule = rule.substringAfter(':')
        // XPath attribute/text expressions must remain intact, e.g. //a/@href or //p/text().
        // The generic CSS-style @href suffix parser would otherwise strip the XPath path itself.
        val xpathLike = !hadCssPrefix && (rule.startsWith("//") || rule.startsWith("./") || rule.startsWith("("))
        if (xpathLike) return rule.trim() to "element"
        val modeMatch = Regex("(?i)@(text|ownText|html|href|src|content|value|attr:[a-zA-Z_:][-a-zA-Z0-9_:.]*)$").find(rule)
        val modeRaw = modeMatch?.groupValues?.getOrNull(1).orEmpty()
        if (modeMatch != null) rule = rule.substring(0, modeMatch.range.first)
        val mode = when {
            modeRaw.startsWith("attr:", true) -> modeRaw.substringAfter(':').lowercase(Locale.ROOT)
            modeRaw.isBlank() -> "element"
            else -> modeRaw.lowercase(Locale.ROOT)
        }
        return rule.trim() to mode
    }

    private fun value(node: Any, rule: String, pageUrl: String, sourceJson: String? = null, seedUrl: String? = null, ruleData: RuleDataInterface? = null): String {
        val cleanRule = rule.trim()
        if (cleanRule.isBlank()) return ""
        // 原版 Legado AnalyzeRule（CSS链/JSONPath/XPath/JS/{{}}/##正则/@get 全语法）
        return newAnalyzeRule(node, pageUrl, sourceJson, seedUrl, ruleData).getString(cleanRule).trim()
    }

    /** 结果节点自身的链接：先看 href，再看节点里第一个 <a href>。 */
    private fun nodeHref(node: Any?): String = when (node) {
        is Element -> node.attr("href").trim().ifBlank {
            node.selectFirst("a[href]")?.attr("href").orEmpty().trim()
        }
        is JSONObject -> firstNonBlank(node, "bookUrl", "url", "href", "link")
        else -> ""
    }

    /**
     * 宽泛 bookList 选择器会同时命中导航、分类、排行榜。按父容器分组，
     * 保留“命中关键词比例足够高”的结果组；分组不明显时保持原样。
     */
    private fun preferQueryGroup(nodes: List<Any>, query: String): List<Any> {
        if (nodes.size < 4 || query.isBlank()) return nodes
        val elements = nodes.filterIsInstance<Element>()
        if (elements.size < 4) return nodes
        val groups = elements.groupBy { it.parent() ?: it }
        if (groups.size < 2) return nodes
        val selected = groups.values.filter { group ->
            val hits = group.count { it.text().contains(query, ignoreCase = true) }
            group.size >= 3 && hits >= maxOf(2, group.size / 5)
        }
        return if (selected.isNotEmpty()) selected.flatten() else nodes
    }

    /**
     * 书名规则失配时的兜底：取节点内首个链接文本或首行有效文本。
     * 只用于「有链接」的行，避免把导航/页脚当成书目。
     */
    private fun inferredResultTitle(node: Any?): String {
        val raw = when (node) {
            is Element -> node.selectFirst("a[href]")?.text().orEmpty().ifBlank { node.text() }
            is JSONObject -> firstNonBlank(node, "name", "title", "bookName")
            else -> ""
        }.trim().replace(Regex("\\s+"), " ")
        if (raw.isBlank()) return ""
        return raw.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty().take(180)
    }

    private fun isNoiseResultTitle(title: String): Boolean {
        val t = title.trim()
        if (t.length < 2) return true
        return t in NOISE_RESULT_TITLES
    }

    /** 搜索结果行常把简介/作者/字数一起吃进书名；只保留首行书名。 */
    private fun normalizeResultTitle(raw: String): String {
        var text = raw.replace(Regex("\\s+"), " ").trim()
        text = text.substringBefore("【作者：").substringBefore("作者：").substringBefore("作者:")
            .substringBefore("字数：").substringBefore("字数:")
            .trim()
        text = text.trimEnd('【', '[', '（', '(').trim()
        return text.take(180)
    }

    /** 书名规则没给作者时，从结果行文本里抓“作者：xxx”。 */
    private fun extractResultAuthor(node: Any?): String {
        val text = when (node) {
            is Element -> node.text()
            is JSONObject -> firstNonBlank(node, "author", "writer")
            else -> ""
        }
        return AUTHOR_PATTERN.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty().take(80)
    }

    /**
     * 搜索/发现规则写成 `ul@li` 这类宽泛选择器时，导航、分类、标签、登录链接也会被选中。
     * 这不是书名，预先丢掉，避免“搜出来全是分类和登录”。
     */
    private fun isNoiseBookUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return NOISE_BOOK_URL_KEYS.any { lower.contains(it) }
    }

    private fun inferredChapterTitle(node: Any?): String = when (node) {
        is Element -> node.selectFirst("a[href]")?.text().orEmpty()
            .ifBlank { node.attr("title") }
            .ifBlank { node.text() }
        else -> ""
    }.trim().replace(Regex("\\s+"), " ").take(180)

    private fun scalarText(value: Any?): String = when (value) {
        null, JSONObject.NULL -> ""
        is String -> value
        is Number, is Boolean -> value.toString()
        is JSONObject, is JSONArray -> value.toString()
        is Element -> value.text()
        else -> value.toString()
    }

    private fun jsonPath(root: Any, rawPath: String): List<Any?> {
        val path = rawPath.trim().removePrefix("{").removeSuffix("}").trim()
        if (!path.startsWith("$")) return propertyValues(root, path)
        if (path == "$") return listOf(root)
        val recursive = Regex("^\\$\\.\\.([A-Za-z0-9_-]+)(.*)$").find(path)
        if (recursive != null) {
            val found = mutableListOf<Any?>()
            findRecursive(root, recursive.groupValues[1], found)
            val suffix = recursive.groupValues[2]
            return if (suffix.isBlank()) found else found.flatMap { jsonPath(it ?: return@flatMap emptyList(), "$$suffix") }
        }
        var current: List<Any?> = listOf(root)
        val tokens = Regex("\\.([A-Za-z0-9_:-]+)|\\[(\\*|\\d+|'[^']+'|\"[^\"]+\")]").findAll(path.substring(1)).toList()
        for (token in tokens) {
            val key = token.groupValues[1]
            val bracket = token.groupValues[2]
            current = current.flatMap { value ->
                when {
                    key.isNotBlank() -> propertyValues(value, key)
                    bracket == "*" -> when (value) {
                        is JSONArray -> (0 until value.length()).map { value.opt(it) }
                        is List<*> -> value
                        else -> emptyList()
                    }
                    bracket.matches(Regex("\\d+")) -> when (value) {
                        is JSONArray -> listOf(value.opt(bracket.toInt()))
                        is List<*> -> listOf(value.getOrNull(bracket.toInt()))
                        else -> emptyList()
                    }
                    bracket.isNotBlank() -> propertyValues(value, bracket.trim('\'', '"'))
                    else -> emptyList()
                }
            }
        }
        return current
    }

    private fun propertyValues(value: Any?, key: String): List<Any?> = when (value) {
        is JSONObject -> if (value.has(key)) listOf(value.opt(key)) else emptyList()
        is Map<*, *> -> if (value.containsKey(key)) listOf(value[key]) else emptyList()
        else -> emptyList()
    }

    private fun findRecursive(value: Any?, key: String, results: MutableList<Any?>) {
        when (value) {
            is JSONObject -> {
                if (value.has(key)) results += value.opt(key)
                val keys = value.keys()
                while (keys.hasNext()) findRecursive(value.opt(keys.next()), key, results)
            }
            is JSONArray -> for (i in 0 until value.length()) findRecursive(value.opt(i), key, results)
        }
    }

    private fun interpolate(template: String, node: Any): String {
        var result = template
        val matches = Regex("\\{\\{?\\$[^{}]+\\}\\}?").findAll(template).toList()
        for (match in matches) {
            val expression = match.value.removePrefix("{{").removePrefix("{").removeSuffix("}}").removeSuffix("}")
            val replacement = when (node) {
                is JSONObject, is JSONArray -> scalarText(jsonPath(node, expression).firstOrNull())
                else -> ""
            }
            result = result.replace(match.value, replacement)
        }
        return result
    }

    private fun looksLikeTemplateUrl(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.startsWith("https://", true) || trimmed.startsWith("http://", true) ||
            trimmed.startsWith("/") || trimmed.startsWith("./") || trimmed.startsWith("../") ||
            trimmed.contains("{$") || trimmed.contains("{{$")
    }

    private fun resolveUrl(base: String, target: String): String {
        // 目录里常见 HTML 实体、换行与首尾引号，未清洗会把 "&amp;" 带进请求地址导致 404。
        val trimmed = target.trim()
            .trim('"', '\'', ' ')
            .replace("&amp;", "&")
            .replace("&#38;", "&")
            .replace("\r", "")
            .replace("\n", "")
        if (trimmed.startsWith("https://", true) || trimmed.startsWith("http://", true)) return trimmed
        if (trimmed.startsWith("//")) return "https:" + trimmed
        return runCatching { URL(URL(base), trimmed).toString() }.getOrElse { trimmed }
    }

    private fun readerContentRuleSignature(rawJson: String): String =
        repository.ruleSignature(rawJson) + ":reader-html-v2"

    /** Preserve safe semantic markup so the reader can paginate inline styles and images. */
    private fun cleanContentForReader(raw: String, baseUrl: String): String {
        // 有些站点/书源会把整段正文二次转义（&lt;p&gt;…），直接当纯文本排版就会
        // 把标签、样式代码原样显示出来。这里先解一层实体，再判断是不是 HTML。
        val trimmed = unescapeEntityOnce(raw.trim())
        val htmlLike = Regex("(?is)<(?:p|div|section|article|span|a|b|strong|em|i|u|s|strike|del|ins|cite|dfn|mark|h[1-6]|br|hr|img|ul|ol|li|blockquote|pre|table|thead|tbody|tfoot|tr|td|th|figure|figcaption|address|header|footer|ruby|rt|font|small|big|center|code|tt|kbd|samp|abbr|dl|dt|dd|sup|sub|details|summary|html|head|body|style)\\b[^>]*>")
            .containsMatchIn(trimmed)
        if (!htmlLike) return cleanContent(raw)
        val document = Jsoup.parseBodyFragment(trimmed, baseUrl)
        document.select("script,noscript,iframe,frame,frameset,object,embed,form,input,button,textarea,select,option,nav,svg,canvas,math,video,audio,source,track,meta,title,link").remove()
        document.select("style").forEach { style ->
            // 只保留真正含 CSS 声明的样式块，避免把空块/占位文本带进阅读页。
            if (!style.data().contains('{')) style.remove()
        }
        document.select("img").forEach { image ->
            if (image.attr("src").isBlank()) {
                sequenceOf("data-src", "data-original", "data-lazy-src", "data-echo", "data-url")
                    .map { image.attr(it).trim() }
                    .firstOrNull(String::isNotBlank)
                    ?.let { image.attr("src", it) }
            }
        }
        document.select("[src]").forEach { element ->
            val source = element.attr("src").trim()
            if (source.isNotBlank() && !source.startsWith("data:", true) && !source.startsWith("content:", true)) {
                element.absUrl("src").takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                    ?.let { element.attr("src", it) }
            }
        }
        document.select("a[href]").forEach { anchor ->
            val href = anchor.attr("href").trim()
            if (href.isNotBlank() && !href.startsWith("#") && !href.startsWith("javascript:", true)) {
                anchor.absUrl("href").takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                    ?.let { anchor.attr("href", it) }
            } else if (href.startsWith("javascript:", true)) anchor.removeAttr("href")
        }
        // Inline CSS in the document head is part of the chapter's presentation. Preserve it
        // as inert style text for the reader's bounded CSS mapper; linked external stylesheets
        // are intentionally not fetched from the book source page.
        val headStyles = document.select("head style").joinToString("\n") { it.data().ifBlank { it.html() } }
        val body = document.body().html().trim()
        val rendered = if (headStyles.isBlank()) body else "<style>$headStyles</style>\n$body"
        // 截断要落在标签边界上：从中间切断会把 "class=\"…" 这类残片当正文显示出来。
        val limited = if (rendered.length <= MAX_CHAPTER_TEXT_CHARS) {
            rendered
        } else {
            val cut = rendered.lastIndexOf('>', MAX_CHAPTER_TEXT_CHARS).takeIf { it > 0 } ?: MAX_CHAPTER_TEXT_CHARS
            rendered.substring(0, cut + 1)
        }
        return limited.ifBlank { cleanContent(raw) }
    }

    /** 仅解一层 HTML 实体；已解码的正文不会二次解码，避免破坏正常的 & 字符。 */
    private fun unescapeEntityOnce(text: String): String {
        if (!text.contains("&lt;", true) || !text.contains("&gt;", true)) return text
        return runCatching { org.jsoup.parser.Parser.unescapeEntities(text, false) }.getOrDefault(text)
    }

    private fun cleanContent(raw: String): String = raw
        .replace(Regex("(?is)<(script|style|svg|nav)\\b.*?</\\1>"), " ")
        .let { if (it.contains('<') && it.contains('>')) Jsoup.parse(it).text() else it }
        .replace("\u00a0", " ")
        .replace(Regex("[\\t ]+\\n"), "\n")
        .replace(Regex("\\n{4,}"), "\n\n\n")
        .trim()

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_SOURCE_REDIRECTS = 5
        private const val MAX_FETCH_RETRIES = 2
        private const val MAX_REQUEST_BODY_BYTES = 1 * 1024 * 1024
        private const val SOURCE_SEARCH_TIMEOUT_MS = 5_000
        private const val AUTH_CACHE_MS = 5 * 60_000L
        private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024
        private val CHAPTER_TITLE_PATTERN = Regex(
            "(第\\s*[0-9零一二三四五六七八九十百千两]+\\s*[章节回卷话集部篇]|序章|楔子|尾声|后记|番外|Chapter\\s+\\d+|^\\s*[0-9]{1,4}\\s*[.、])",
            RegexOption.IGNORE_CASE
        )

        private const val MAX_SEARCH_RESULTS = 60

        private val NOISE_RESULT_TITLES = setOf(
            "登录", "注册", "首页", "书架", "排行", "排行榜", "分类", "我的", "更多",
            "上一页", "下一页", "尾页", "返回首页", "全部分类", "搜索",
        )

        private val NAV_TEXT_MARKERS = listOf(
            "登录", "注册", "首页", "分类", "排行", "我的书架", "退出", "搜索",
        )

        private val AUTHOR_PATTERN = Regex("作者[：:]\\s*([^\\s，,、|]+)")

        private val NOISE_BOOK_URL_KEYS = listOf(
            "category.php", "/category/", "tag.php", "/tag/", "login", "register",
            "app=user", "/user/", "rank.php", "/rank/", "top.php", "bookcase", "bookshelf",
        )

        private val GENERIC_CONTENT_SELECTORS = listOf(
            "#content", "#chaptercontent", "#chapter-content", "#booktxt", "#TXT",
            "#article", ".content", ".chapter-content", ".read-content", ".article-content",
            ".showtxt", ".novel-content", ".entry-content", ".read-content", "article", "main",
        )

        private val GENERIC_CONTENT_NOISE_KEYS = listOf(
            "nav", "menu", "header", "footer", "sidebar", "comment", "recommend", "related",
            "copyright", "breadcrumb", "pagination", "pager", "advert", "banner", "toolbar",
            "booklist", "catalog", "rank",
        )

        /** 搜索自动翻页上限，避免一次搜索打满站点。 */
        private const val MAX_SEARCH_PAGES = 3
        private const val MAX_CONTENT_PAGES = 8
        private const val MAX_CHAPTER_TEXT_CHARS = 160_000
        private const val MAX_CHAPTER_BYTES = 1024 * 1024
        private const val MAX_CHAPTERS = 100
        private const val MAX_TOC_CHAPTERS = 3_000
        private const val MAX_BOOK_TEXT_CHARS = 1_200_000
    }
}
