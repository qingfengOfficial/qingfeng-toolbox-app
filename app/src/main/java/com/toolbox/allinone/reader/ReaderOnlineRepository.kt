package com.toolbox.allinone.reader

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Online catalog adapter built on Gutendex / Project Gutenberg public-domain catalog.
 * It intentionally does not bundle unauthorized third-party novel sources or scraped paid content.
 */
class ReaderOnlineRepository(context: Context) {
    private val appContext = context.applicationContext
    private val cacheDir = File(appContext.filesDir, "reader-cache").apply { mkdirs() }

    suspend fun search(query: String, source: String = SOURCE_GUTENBERG, language: String = "en"): List<OnlineNovel> = withContext(Dispatchers.IO) {
        if (source == SOURCE_WIKISOURCE) searchWikisource(query) else searchGutenberg(query, language)
    }

    private fun searchGutenberg(query: String, language: String): List<OnlineNovel> {
        val normalized = query.trim()
        val params = buildList {
            add("copyright=false")
            add("languages=${Uri.encode(language)}")
            add("page_size=24")
            add("sort=popular")
            if (normalized.isNotBlank()) add("search=${URLEncoder.encode(normalized, Charsets.UTF_8.name())}")
        }.joinToString("&")
        val root = requestJson("https://gutendex.com/books?$params")
        val array = root.optJSONArray("results") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val formats = item.optJSONObject("formats") ?: JSONObject()
                val textUrl = formats.keys().asSequence()
                    .filter { it.startsWith("text/plain", ignoreCase = true) }
                    .mapNotNull { formats.optString(it).takeIf(String::isNotBlank) }
                    .firstOrNull { it.startsWith("https://", true) }
                    ?: ""
                val id = item.optInt("id", -1)
                if (id <= 0 || textUrl.isBlank()) continue
                val authors = item.optJSONArray("authors")
                val author = if (authors != null && authors.length() > 0) {
                    authors.optJSONObject(0)?.optString("name").orEmpty()
                } else "Unknown author"
                val languages = item.optJSONArray("languages")
                add(
                    OnlineNovel(
                        id = id,
                        title = item.optString("title", "Untitled"),
                        author = author,
                        textUrl = textUrl,
                        language = if (languages != null && languages.length() > 0) languages.optString(0) else language,
                        downloads = item.optInt("download_count", 0),
                        source = SOURCE_GUTENBERG,
                        webUrl = "https://www.gutenberg.org/ebooks/$id",
                    )
                )
            }
        }
    }

    private fun searchWikisource(query: String): List<OnlineNovel> {
        val normalized = query.trim().ifBlank { "小说" }
        val encoded = URLEncoder.encode(normalized, Charsets.UTF_8.name())
        val root = requestJson(
            "https://zh.wikisource.org/w/api.php?action=query&list=search&srnamespace=0&srlimit=24&format=json&utf8=1&srsearch=$encoded"
        )
        val array = root.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optInt("pageid", -1)
                val title = item.optString("title").trim()
                if (id <= 0 || title.isBlank()) continue
                val encodedTitle = Uri.encode(title).replace("%20", "_")
                add(
                    OnlineNovel(
                        id = id,
                        title = title,
                        author = "中文维基文库",
                        textUrl = "",
                        language = "zh",
                        downloads = 0,
                        source = SOURCE_WIKISOURCE,
                        webUrl = "https://zh.wikisource.org/wiki/$encodedTitle",
                    )
                )
            }
        }
    }

    suspend fun readText(book: OnlineNovel): String = readText(book.id, book.source, book.textUrl)

    suspend fun readText(bookId: Int, source: String = SOURCE_GUTENBERG, knownTextUrl: String = ""): String = withContext(Dispatchers.IO) {
        val cached = cacheFile(bookId, source)
        if (cached.exists() && cached.length() > 0L) {
            return@withContext cached.readText(Charsets.UTF_8)
        }
        val raw = if (source == SOURCE_WIKISOURCE) {
            val root = requestJson(
                "https://zh.wikisource.org/w/api.php?action=query&prop=extracts&explaintext=1&exsectionformat=plain&pageids=$bookId&format=json&formatversion=2"
            )
            val pages = root.optJSONObject("query")?.optJSONArray("pages")
            pages?.optJSONObject(0)?.optString("extract").orEmpty()
        } else {
            val textUrl = knownTextUrl.ifBlank {
                val details = requestJson("https://gutendex.com/books/$bookId")
                val formats = details.optJSONObject("formats") ?: JSONObject()
                formats.keys().asSequence()
                    .filter { it.startsWith("text/plain", ignoreCase = true) }
                    .mapNotNull { formats.optString(it).takeIf(String::isNotBlank) }
                    .firstOrNull { it.startsWith("https://", true) }
                    ?: error("该书目没有提供可读取的纯文本版本")
            }
            stripGutenbergBoilerplate(requestText(textUrl, MAX_BOOK_BYTES))
        }
        val cleaned = raw.replace("\r\n", "\n").replace(Regex("\\n{4,}"), "\n\n\n").trim()
        if (cleaned.isBlank()) error("在线书籍正文为空或来源暂时没有提供纯文本")
        runCatching { cached.writeText(cleaned, Charsets.UTF_8) }
        cleaned
    }

    fun sourceCacheKey(source: String, id: Int): String = "$source:$id"

    fun removeCachedBook(id: Int, source: String) {
        runCatching { cacheFile(id, source).delete() }
    }

    private fun cacheFile(id: Int, source: String) = File(cacheDir, "${source.lowercase()}-$id.txt")

    private fun requestJson(url: String): JSONObject {
        val body = requestText(url, 2 * 1024 * 1024)
        return JSONObject(body)
    }

    private fun requestText(url: String, maxBytes: Int): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("User-Agent", "QingfengToolboxReader/2.3 (Android; public-domain catalog)")
            instanceFollowRedirects = true
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("网络请求失败（HTTP $code）")
            return connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > maxBytes) error("返回内容超过安全读取上限")
                    output.write(buffer, 0, count)
                }
                output.toString(Charsets.UTF_8.name())
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun stripGutenbergBoilerplate(text: String): String {
        val start = Regex("(?im)^\\*\\*\\*\\s*START OF (?:THE|THIS) PROJECT GUTENBERG EBOOK[^\\n]*\\n").find(text)
        val end = Regex("(?im)^\\*\\*\\*\\s*END OF (?:THE|THIS) PROJECT GUTENBERG EBOOK[^\\n]*").find(text)
        val from = start?.range?.last?.plus(1) ?: 0
        val to = end?.range?.first ?: text.length
        return text.substring(from.coerceAtMost(text.length), to.coerceIn(from.coerceAtMost(text.length), text.length))
            .replace("\r\n", "\n")
            .replace(Regex("\\n{4,}"), "\n\n\n")
    }

    companion object {
        const val SOURCE_GUTENBERG = "gutenberg"
        const val SOURCE_WIKISOURCE = "wikisource"
        const val SOURCE_CUSTOM = "custom"
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MAX_BOOK_BYTES = 12 * 1024 * 1024
    }
}

data class OnlineNovel(
    val id: Int,
    val title: String,
    val author: String,
    val textUrl: String,
    val language: String,
    val downloads: Int,
    val source: String = ReaderOnlineRepository.SOURCE_GUTENBERG,
    val webUrl: String = "",
    val customSourceId: String? = null,
    val bookUrl: String? = null,
    /** Cover extracted from the source's search result; blank when the source has no cover rule. */
    val coverUrl: String = "",
)

/** 排行榜/发现页分组：一个 exploreUrl 分类（如「男生榜单」「月票榜」）拉取后的一批书目 */
data class ExploreGroup(
    val title: String,
    val books: List<OnlineNovel>,
    val error: String? = null,
)
