package com.toolbox.allinone.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Apple CMS 分类浏览（发现页）。
 *
 * 只请求用户自己配置的 CMS 接口，参数为 `ac=list`：没有关键词、没有内置站点列表。
 * 网络层与 `fetchAppleCmsEntries()` 共用 `requestAppleCmsText()`，保持同样的
 * HTTPS / 私有 HTTP 校验、4 MiB 上限、阻止 3xx 和请求头规则。
 */
internal data class CmsCategory(
    val id: String,
    val name: String,
    val parentId: String = "",
)

internal data class CmsBrowseFilter(
    val typeId: String = "",
    val area: String = "",
    val year: String = "",
    /** `time` 最新，`hit` 热门。 */
    val sort: String = "time",
) {
    val isEmpty: Boolean get() = typeId.isBlank() && area.isBlank() && year.isBlank()
}

internal data class CmsBrowsePage(
    val entries: List<VideoEntry> = emptyList(),
    val page: Int = 1,
    val pageCount: Int = 1,
    val total: Int = 0,
    val attemptedUrl: String = "",
)

private const val MAX_CMS_BYTES = 4 * 1024 * 1024
private const val CMS_PAGE_CACHE_MAX = 12
private const val CMS_PAGE_CACHE_TTL_MS = 10 * 60 * 1000L

private data class CachedCmsPage(val page: CmsBrowsePage, val at: Long)

/** Tiny in-memory page cache so paging back and forth does not re-hit the source. */
private val cmsPageCache = object : LinkedHashMap<String, CachedCmsPage>(CMS_PAGE_CACHE_MAX, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedCmsPage>?): Boolean =
        size > CMS_PAGE_CACHE_MAX
}

internal fun clearCmsBrowseCache() = cmsPageCache.clear()

internal fun cacheCmsBrowsePage(key: String, page: CmsBrowsePage, now: Long = System.currentTimeMillis()) {
    if (key.isBlank() || page.entries.isEmpty()) return
    cmsPageCache[key] = CachedCmsPage(page, now)
}

internal fun cachedCmsBrowsePage(key: String, now: Long = System.currentTimeMillis()): CmsBrowsePage? {
    val hit = cmsPageCache[key] ?: return null
    if (now - hit.at > CMS_PAGE_CACHE_TTL_MS) {
        cmsPageCache.remove(key)
        return null
    }
    return hit.page
}

internal fun cmsBrowseCacheKey(source: VideoApiSource, filter: CmsBrowseFilter, page: Int): String =
    listOf(source.id, source.endpoint, buildCmsBrowseQuery(filter, page)).joinToString("|")

internal fun parseJsonObjectOrArray(raw: String): Any {
    val clean = raw.trim().removePrefix("\uFEFF")
    require(clean.isNotBlank()) { "接口返回内容为空" }
    return when (clean.first()) {
        '{' -> JSONObject(clean)
        '[' -> JSONArray(clean)
        else -> error("接口返回的不是 JSON 对象或数组")
    }
}

internal fun buildCmsBrowseQuery(filter: CmsBrowseFilter, page: Int): String {
    val builder = StringBuilder("ac=list")
    if (filter.typeId.isNotBlank()) builder.append("&t=").append(URLEncoder.encode(filter.typeId, "UTF-8"))
    if (filter.area.isNotBlank()) builder.append("&area=").append(URLEncoder.encode(filter.area, "UTF-8"))
    if (filter.year.isNotBlank()) builder.append("&year=").append(URLEncoder.encode(filter.year, "UTF-8"))
    val sort = if (filter.sort == "hit") "hit" else "time"
    builder.append("&order=").append(sort)
    builder.append("&pg=").append(page.coerceIn(1, 500))
    return builder.toString()
}

/** Shared Apple CMS HTTP GET. Callers must already validate the endpoint via `isHttpUrl`. */
internal fun requestAppleCmsText(source: VideoApiSource, query: String): String {
    require(isHttpUrl(source.endpoint)) { "接口地址无效：公开接口须使用 HTTPS，HTTP 仅允许本机/私有局域网地址" }
    val separator = if (source.endpoint.contains('?')) "&" else "?"
    val requestUrl = source.endpoint + separator + query
    val headers = parseHeaderMap(source.headersJson)
    val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 12_000
        requestMethod = "GET"
        instanceFollowRedirects = false
        headers.forEach { (key, value) -> setRequestProperty(key, value) }
        setRequestProperty("Accept", "application/json, text/plain;q=0.9, */*;q=0.8")
    }
    return try {
        val code = connection.responseCode
        if (code in 300..399) {
            error("接口返回重定向（HTTP $code）。为避免请求头被转发到其他主机，已阻止自动跳转；请填写最终的 HTTPS URL。")
        }
        val input = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = input?.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_CMS_BYTES) { "接口响应超过 4 MiB，已停止读取" }
                output.write(buffer, 0, count)
            }
            output.toString(StandardCharsets.UTF_8.name())
        }.orEmpty()
        if (code !in 200..299) error("HTTP $code：${response.take(180)}")
        response
    } finally {
        connection.disconnect()
    }
}

/** Parse one Apple CMS `list[]` item into a playable [VideoEntry]; returns null when unusable. */
internal fun appleCmsEntry(item: JSONObject, source: VideoApiSource, index: Int): VideoEntry? {
    val title = item.optString("vod_name").trim()
    if (title.isBlank()) return null
    val playFrom = item.optString("vod_play_from")
    val parsedLines = parseAppleCmsPlayLines(playFrom, item.optString("vod_play_url"))
    val playUrl = parsedLines.firstOrNull()?.episodes?.firstOrNull()?.url
        ?: firstAppleCmsPlayUrl(item.optString("vod_play_url"))
        ?: firstAppleCmsPlayUrl(item.optString("vod_url"))
        ?: return null
    val cover = resolveCmsAsset(source.endpoint, item.optString("vod_pic"))
    val year = item.optString("vod_year").trim().take(12).takeUnless { it == "0" }.orEmpty()
    val area = cleanCmsField(item.optString("vod_area"), 24)
    val remarks = cleanCmsField(item.optString("vod_remarks"), 40)
    val category = cleanCmsField(item.optString("type_name"), 30)
    val actor = cleanCmsField(item.optString("vod_actor"), 120)
    val director = cleanCmsField(item.optString("vod_director"), 80)
    val rawScore = item.optString("vod_douban_score").ifBlank { item.optString("vod_score") }.trim()
    val score = rawScore.takeIf { it.isNotBlank() && it != "0" && it != "0.0" && it != "0.00" && it.length <= 6 }
        ?.takeIf { value -> value.any { it.isDigit() } }
        .orEmpty()
    val updatedAt = cleanCmsField(item.optString("vod_time"), 32)
    // 视频 CMSSource 同款兜底：vod_content 为空时读取 vod_blurb。
    val rawSynopsis = item.optString("vod_content").ifBlank { item.optString("vod_blurb") }
        .replace(Regex("<[^>]+>"), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .trim()
        .replace(Regex("\\s+"), " ")
    val meta = listOf(year, area, remarks).filter { it.isNotBlank() }.joinToString(" · ")
    val description = listOf(meta, rawSynopsis).filter { it.isNotBlank() }.joinToString("\n").take(900)
    val vodId = item.optString("vod_id").trim().take(64).ifBlank { index.toString() }
    return VideoEntry(
        id = "${source.id}:cms:$vodId:$playUrl",
        title = title.take(180),
        url = playUrl,
        cover = cover.take(2048),
        description = description,
        local = false,
        sourceId = source.id,
        sourceLabel = source.name,
        cmsLines = parsedLines,
        cmsSeriesTitle = title.take(180),
        cmsLineName = parsedLines.firstOrNull()?.name.orEmpty(),
        year = year,
        area = area,
        remarks = remarks,
        category = category,
        actor = actor,
        director = director,
        score = score,
        updatedAt = updatedAt,
        cmsVodId = vodId,
    )
}

/** 清理 CMS 文本字段里的 HTML 标签、实体与多余空白。 */
internal fun cleanCmsField(raw: String, limit: Int = 80): String {
    if (raw.isBlank()) return ""
    return raw.replace(Regex("<[^>]+>"), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(limit)
}

/**
 * 参考 视频 CMSSource.detail：用 `ac=videolist&ids=<vod_id>` 请求单条详情，
 * 补全搜索列表里可能缺失的完整线路、简介、主演/导演/评分等字段。
 */
internal fun fetchAppleCmsDetail(source: VideoApiSource, vodId: String): VideoEntry? {
    val id = vodId.trim()
    if (id.isBlank() || !isHttpUrl(source.endpoint)) return null
    val raw = requestAppleCmsText(source, "ac=videolist&ids=" + URLEncoder.encode(id, "UTF-8"))
    val root = parseJsonObjectOrArray(raw)
    val array = when (root) {
        is JSONArray -> root
        is JSONObject -> root.optJSONArray("list") ?: root.optJSONArray("data") ?: JSONArray()
        else -> JSONArray()
    }
    val objects = (0 until minOf(array.length(), 20)).mapNotNull { array.optJSONObject(it) }
    // 视频 CMSSource.detail：优先在 list 中匹配 vod_id，找不到才退回第一条。
    val item = objects.firstOrNull { it.optString("vod_id").trim() == id } ?: objects.firstOrNull() ?: return null
    return appleCmsEntry(item, source, 0)
}

internal fun parseAppleCmsCategories(raw: String): List<CmsCategory> {
    val root = parseJsonObjectOrArray(raw)
    if (root !is JSONObject) return emptyList()
    val array = root.optJSONArray("class") ?: return emptyList()
    return buildList {
        for (index in 0 until minOf(array.length(), 200)) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("type_id").trim()
            val name = item.optString("type_name").trim()
            if (id.isBlank() || name.isBlank()) continue
            add(
                CmsCategory(
                    id = id.take(32),
                    name = name.take(40),
                    parentId = item.optString("type_pid").trim().take(32),
                )
            )
        }
    }.distinctBy { it.id }
}

internal fun parseAppleCmsBrowsePage(raw: String, source: VideoApiSource): CmsBrowsePage {
    val root = parseJsonObjectOrArray(raw)
    val objectRoot = root as? JSONObject
    val array = when (root) {
        is JSONArray -> root
        is JSONObject -> root.optJSONArray("list") ?: root.optJSONArray("data") ?: JSONArray()
        else -> JSONArray()
    }
    val entries = buildList {
        for (index in 0 until minOf(array.length(), 100)) {
            val item = array.optJSONObject(index) ?: continue
            appleCmsEntry(item, source, index)?.let { add(it) }
        }
    }
    val page = objectRoot?.optInt("page", 1) ?: 1
    val pageCount = objectRoot?.optInt("pagecount", 1) ?: 1
    val total = objectRoot?.optInt("total", entries.size) ?: entries.size
    return CmsBrowsePage(
        entries = entries,
        page = page.coerceIn(0, 100_000),
        pageCount = pageCount.coerceIn(0, 10_000),
        total = total.coerceAtLeast(0),
    )
}

internal suspend fun fetchCmsBrowsePage(
    source: VideoApiSource,
    filter: CmsBrowseFilter,
    page: Int,
    useCache: Boolean = true,
): CmsBrowsePage = withContext(Dispatchers.IO) {
    val query = buildCmsBrowseQuery(filter, page)
    val key = cmsBrowseCacheKey(source, filter, page)
    if (useCache) cachedCmsBrowsePage(key)?.let { return@withContext it }
    val attempted = source.endpoint + (if (source.endpoint.contains('?')) "&" else "?") + query
    val raw = requestAppleCmsText(source, query)
    val parsed = parseAppleCmsBrowsePage(raw, source).copy(attemptedUrl = attempted)
    cacheCmsBrowsePage(key, parsed)
    parsed
}

internal suspend fun fetchCmsCategories(source: VideoApiSource): List<CmsCategory> = withContext(Dispatchers.IO) {
    // ac=list with pg=1 returns the class tree in most Apple CMS V10 deployments.
    parseAppleCmsCategories(requestAppleCmsText(source, "ac=list&pg=1"))
}
