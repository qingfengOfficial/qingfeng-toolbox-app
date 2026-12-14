package com.toolbox.allinone.reader

import android.util.LruCache
import io.legado.app.data.entities.BookSource
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import org.json.JSONObject

/**
 * The Reader module stores the original JSON (including unknown upstream fields), but delegates
 * interpretation of Legado source formats to Legado's own SourceAnalyzer/BookSource model.
 *
 * Import intentionally remains permissive: a source that cannot yet be interpreted is still
 * retained as raw JSON and can be edited/re-imported. Runtime operations are the point at which
 * missing capabilities are reported.
 */
internal object ReaderLegadoBookSourceAdapter {

    // 220 个书源时，逐字段重新解析会让搜索/目录/正文链路多花数秒。这里只缓存
    // 「原始 JSON -> Legado 模型」与「运行时规则视图」，条目很少且不可变。
    private const val MAX_PARSE_CACHE = 48
    private val parseCache = object : LruCache<String, BookSource>(MAX_PARSE_CACHE) {}
    private val runtimeCache = object : LruCache<String, JSONObject>(MAX_PARSE_CACHE) {}

    data class Metadata(
        val sourceUrl: String,
        val name: String,
        val group: String,
        val searchUrl: String,
        val enabled: Boolean,
    )

    fun parseRaw(
        rawJson: String,
        fallbackUrl: String = "",
        fallbackName: String = "",
        fallbackEnabled: Boolean? = null,
        fallbackPriority: Int? = null,
        sourceId: String? = null,
    ): BookSource? {
        val normalized = normalizeLegacyFields(rawJson)
        val source = BookSource.fromJson(normalized).getOrNull()
            ?: GSON.fromJsonObject<BookSource>(normalized).getOrNull()
            ?: return null

        if (source.bookSourceUrl.isBlank()) source.bookSourceUrl = fallbackUrl.trim()
        if (source.bookSourceName.isBlank()) source.bookSourceName = fallbackName.trim()
        if (fallbackEnabled != null) source.enabled = fallbackEnabled
        if (fallbackPriority != null) source.customOrder = fallbackPriority
        sourceId?.let { source.setUserNameSpace("qf-reader-source:$it") }
        return source
    }

    /**
     * Rule evaluation asks for the same source model dozens of times per page (one per field,
     * per search row, per TOC chapter). Parsing and re-serializing the whole JSON each time was
     * the main source of reader slowdown. Cache the immutable parse result by content identity.
     */
    fun parseRawCached(
        rawJson: String,
        fallbackUrl: String = "",
        fallbackName: String = "",
        fallbackEnabled: Boolean? = null,
        fallbackPriority: Int? = null,
        sourceId: String? = null,
    ): BookSource? {
        val key = cacheKey(rawJson, fallbackUrl, fallbackName, fallbackEnabled, fallbackPriority, sourceId)
        parseCache.get(key)?.let { return it }
        val parsed = parseRaw(rawJson, fallbackUrl, fallbackName, fallbackEnabled, fallbackPriority, sourceId)
        if (parsed != null) parseCache.put(key, parsed)
        return parsed
    }

    private fun cacheKey(
        rawJson: String,
        vararg parts: Any?,
    ): String = buildString(64) {
        append(rawJson.length).append(':').append(rawJson.hashCode())
        parts.forEach { append(':').append(it?.toString().orEmpty()) }
    }

    /**
     * Some older / third-party exports use flat legacy keys (`ruleSearchList`,
     * `ruleBookInfoIntro`, …) instead of the current nested rule objects. Legado's model
     * handles many of them, but normalizing first makes search/detail/toc/content work
     * consistently even when a source only contains the legacy form. Unknown keys and the
     * original values are kept untouched.
     */
    private fun normalizeLegacyFields(rawJson: String): String {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return rawJson

        fun first(vararg keys: String): String =
            keys.firstNotNullOfOrNull { key ->
                root.optString(key).trim().takeIf { it.isNotBlank() && !it.equals("null", true) }
            }.orEmpty()

        if (!root.has("bookSourceUrl")) {
            first("sourceUrl", "url", "baseUrl").takeIf { it.isNotBlank() }?.let { root.put("bookSourceUrl", it) }
        }
        if (!root.has("bookSourceName")) {
            first("name", "title").takeIf { it.isNotBlank() }?.let { root.put("bookSourceName", it) }
        }
        if (!root.has("bookSourceGroup")) {
            first("group").takeIf { it.isNotBlank() }?.let { root.put("bookSourceGroup", it) }
        }
        if (!root.has("searchUrl")) {
            first("ruleSearchUrl").takeIf { it.isNotBlank() }?.let { root.put("searchUrl", it) }
        }

        fun nestedIfMissing(groupKey: String, mappings: Map<String, String>) {
            if (root.has(groupKey) && root.opt(groupKey) !is JSONObject) return
            val target = root.optJSONObject(groupKey) ?: JSONObject().also { root.put(groupKey, it) }
            mappings.forEach { (legacyKey, currentKey) ->
                if (!target.has(currentKey)) {
                    first(legacyKey).takeIf { it.isNotBlank() }?.let { target.put(currentKey, it) }
                }
            }
        }

        nestedIfMissing(
            "ruleSearch",
            mapOf(
                "ruleSearchList" to "bookList",
                "ruleSearchName" to "name",
                "ruleSearchAuthor" to "author",
                "ruleSearchKind" to "kind",
                "ruleSearchLastChapter" to "lastChapter",
                "ruleSearchIntroduce" to "intro",
                "ruleSearchCoverUrl" to "coverUrl",
                "ruleSearchNoteUrl" to "noteUrl",
                "ruleSearchBookUrl" to "bookUrl",
            ),
        )
        nestedIfMissing(
            "ruleBookInfo",
            mapOf(
                "ruleBookInfoName" to "name",
                "ruleBookInfoAuthor" to "author",
                "ruleBookInfoIntro" to "intro",
                "ruleBookInfoKind" to "kind",
                "ruleBookInfoLastChapter" to "lastChapter",
                "ruleBookInfoCoverUrl" to "coverUrl",
                "ruleBookInfoTocUrl" to "tocUrl",
                "ruleBookInfoInit" to "init",
            ),
        )
        nestedIfMissing(
            "ruleToc",
            mapOf(
                "ruleTocList" to "chapterList",
                "ruleChapterList" to "chapterList",
                "ruleTocName" to "name",
                "ruleChapterName" to "name",
                "ruleTocUrl" to "url",
                "ruleContentUrl" to "url",
            ),
        )
        nestedIfMissing(
            "ruleContent",
            mapOf(
                "ruleContentText" to "content",
                "ruleContentSource" to "source",
            ),
        )

        return root.toString()
    }

    fun metadata(
        rawJson: String,
        fallbackUrl: String = "",
        fallbackName: String = "",
        fallbackEnabled: Boolean? = null,
    ): Metadata {
        val raw = runCatching { JSONObject(rawJson) }.getOrNull() ?: JSONObject()
        // 现代 Legado 书源（本批 220 个全部如此）字段都在顶层，直接读即可。
        // 只有缺字段的旧格式才需要走一次完整的 BookSource 解析。
        val directUrl = firstNonBlank(raw, "bookSourceUrl", "sourceUrl", "url", "baseUrl", fallback = fallbackUrl)
        val directName = firstNonBlank(raw, "bookSourceName", "name", "title", fallback = fallbackName)
        val directGroup = firstNonBlank(raw, "bookSourceGroup", "group")
        val directSearch = firstNonBlank(raw, "searchUrl", "ruleSearchUrl")
        val directEnabled = when {
            fallbackEnabled != null -> fallbackEnabled
            raw.has("enabled") -> raw.optBoolean("enabled", true)
            raw.has("enable") -> raw.optBoolean("enable", true)
            else -> null
        }
        if (directUrl.isNotBlank() && directName.isNotBlank() && directSearch.isNotBlank()) {
            return Metadata(
                sourceUrl = directUrl.trim().trimEnd('/'),
                name = directName.ifBlank { directUrl.substringAfterLast('/').ifBlank { "未命名书源" } },
                group = directGroup,
                searchUrl = directSearch,
                enabled = directEnabled ?: true,
            )
        }
        val parsed = parseRawCached(rawJson, fallbackUrl, fallbackName, fallbackEnabled)
        val url = parsed?.bookSourceUrl?.trim()?.takeIf { it.isNotBlank() } ?: directUrl
        val name = parsed?.bookSourceName?.trim()?.takeIf { it.isNotBlank() } ?: directName
        val group = parsed?.bookSourceGroup?.trim().orEmpty().ifBlank { directGroup }
        val searchUrl = parsed?.searchUrl?.trim().orEmpty().ifBlank { directSearch }
        val enabled = directEnabled ?: parsed?.enabled ?: true
        return Metadata(
            sourceUrl = url.trim().trimEnd('/'),
            name = name.ifBlank { url.substringAfterLast('/').ifBlank { "未命名书源" } },
            group = group,
            searchUrl = searchUrl,
            enabled = enabled,
        )
    }

    /**
     * Build a runtime view that normalizes old Legado fields (ruleSearchUrl/ruleSearchList/…)
     * into the current BookSource rule groups. Unknown JSON fields are preserved in the view.
     * The stored rawJson is never rewritten by this conversion.
     */
    fun runtimeConfig(
        rawJson: String,
        fallbackUrl: String = "",
        fallbackName: String = "",
        fallbackEnabled: Boolean? = null,
        fallbackPriority: Int? = null,
        sourceId: String? = null,
    ): JSONObject {
        val raw = runCatching { JSONObject(rawJson) }.getOrElse { JSONObject() }
        val source = parseRawCached(rawJson, fallbackUrl, fallbackName, fallbackEnabled, fallbackPriority, sourceId)
            ?: return raw

        return JSONObject(raw.toString()).apply {
            put("bookSourceUrl", source.bookSourceUrl)
            put("bookSourceName", source.bookSourceName)
            source.bookSourceGroup?.let { put("bookSourceGroup", it) }
            source.searchUrl?.let { put("searchUrl", it) }
            source.exploreUrl?.let { put("exploreUrl", it) }
            source.header?.let { put("header", it) }
            source.bookUrlPattern?.let { put("bookUrlPattern", it) }
            put("enabled", source.enabled)
            put("ruleSearch", JSONObject(GSON.toJson(source.getSearchRule())))
            put("ruleExplore", JSONObject(GSON.toJson(source.getExploreRule())))
            put("ruleBookInfo", JSONObject(GSON.toJson(source.getBookInfoRule())))
            put("ruleToc", JSONObject(GSON.toJson(source.getTocRule())))
            put("ruleContent", JSONObject(GSON.toJson(source.getContentRule())))
        }
    }

    /** Cached runtime rule view. Callers only read it; never mutate the returned object. */
    fun runtimeConfigCached(
        rawJson: String,
        fallbackUrl: String = "",
        fallbackName: String = "",
        fallbackEnabled: Boolean? = null,
        fallbackPriority: Int? = null,
        sourceId: String? = null,
    ): JSONObject {
        val key = cacheKey(rawJson, fallbackUrl, fallbackName, fallbackEnabled, fallbackPriority, sourceId)
        runtimeCache.get(key)?.let { return it }
        val config = runtimeConfig(rawJson, fallbackUrl, fallbackName, fallbackEnabled, fallbackPriority, sourceId)
        runtimeCache.put(key, config)
        return config
    }

    fun featureRules(rawJson: String): List<String> {
        // 只做字符串特征扫描，不构建 BookSource/规则视图：书源列表一次要处理几百项。
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return listOf("基础规则")
        val rules = mutableListOf<String>()
        listOf("ruleSearch", "ruleExplore", "ruleBookInfo", "ruleToc", "ruleContent").forEach { key ->
            val obj = root.optJSONObject(key) ?: return@forEach
            obj.keys().forEach { field -> rules += obj.optString(field) }
        }
        rules += root.optString("searchUrl")
        rules += root.optString("exploreUrl")
        // 旧格式的扁平规则键
        root.keys().forEach { key ->
            if (key.startsWith("rule", ignoreCase = true) && root.opt(key) is String) {
                rules += root.optString(key)
            }
        }
        val result = mutableListOf<String>()
        if (rules.any { it.contains("@css:", true) || it.trim().startsWith(".") || it.trim().startsWith("#") ||
                Regex("(?i)(^|@)(class|tag|id)\\.").containsMatchIn(it) }) result += "CSS/HTML（含传统规则）"
        if (rules.any { it.contains("@xpath:", true) || it.trim().startsWith("//") || it.trim().startsWith("(") }) result += "XPath"
        if (rules.any { it.trim().startsWith("$") }) result += "JSONPath"
        if (rules.any { it.contains("webJs", true) || it.contains("<js>", true) || it.trim().startsWith("@js:", true) || it.trim().startsWith("js:", true) }) result += "JavaScript 脚本规则"
        return result.ifEmpty { listOf("基础规则") }.distinct()
    }

    private fun firstNonBlank(json: JSONObject, vararg keys: String, fallback: String = ""): String =
        keys.firstNotNullOfOrNull { key ->
            json.optString(key).trim().takeIf { it.isNotBlank() && !it.equals("null", true) }
        } ?: fallback.trim()
}
