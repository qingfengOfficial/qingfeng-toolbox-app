package com.toolbox.allinone.reader

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** The source/book pair embedded in a custom-source shelf URI (qfbook://...?...&sourceId=...&bookUrl=...). */
data class ReaderSourceTarget(val sourceId: String, val bookUrl: String)

fun readerSourceTarget(book: ShelfBook): ReaderSourceTarget? {
    val uri = book.uri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return null
    if (!uri.scheme.equals("qfbook", ignoreCase = true)) return null
    val sourceId = uri.getQueryParameter("sourceId")?.trim().orEmpty()
    val bookUrl = uri.getQueryParameter("bookUrl")?.trim().orEmpty()
    return if (sourceId.isBlank() || bookUrl.isBlank()) null else ReaderSourceTarget(sourceId, bookUrl)
}

/** A remote chapter-list baseline, kept separately so the shelf JSON stays backward compatible. */
data class ReaderUpdateSnapshot(
    val bookId: String,
    val latestTitle: String = "",
    val chapterCount: Int = 0,
    val checkedAt: Long = 0L,
    val hasUpdate: Boolean = false,
    val previousLatestTitle: String = "",
)

data class ReaderUpdateResult(
    val book: ShelfBook,
    val target: ReaderSourceTarget,
    val latestTitle: String,
    val chapterCount: Int,
    val previousLatestTitle: String,
    val hasUpdate: Boolean,
    val error: String? = null,
)

class ReaderUpdateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun all(): Map<String, ReaderUpdateSnapshot> = runCatching {
        val raw = prefs.getString(KEY, "{}") ?: "{}"
        val type = object : com.google.gson.reflect.TypeToken<Map<String, ReaderUpdateSnapshot>>() {}.type
        gson.fromJson<Map<String, ReaderUpdateSnapshot>>(raw, type).orEmpty()
    }.getOrDefault(emptyMap())

    fun get(bookId: String): ReaderUpdateSnapshot? = all()[bookId]

    fun put(snapshot: ReaderUpdateSnapshot) {
        val next = all().toMutableMap()
        next[snapshot.bookId] = snapshot
        prefs.edit().putString(KEY, gson.toJson(next)).apply()
    }

    fun remove(bookId: String) {
        val next = all().toMutableMap()
        next.remove(bookId)
        prefs.edit().putString(KEY, gson.toJson(next)).apply()
    }

    private companion object {
        const val PREFS = "reader_source_updates_v1"
        const val KEY = "snapshots"
    }
}

data class ReaderSourceCandidate(
    val sourceId: String,
    val sourceName: String,
    val novel: OnlineNovel,
)

suspend fun checkReaderBookUpdate(
    pool: ReaderBookSourceEnginePool,
    store: ReaderUpdateStore,
    book: ShelfBook,
): ReaderUpdateResult? {
    val target = readerSourceTarget(book) ?: return null
    val loaded = runCatching {
        withTimeoutOrNull(20_000L) {
            pool.loadBook(
                sourceId = target.sourceId,
                bookUrl = target.bookUrl,
                fallbackTitle = book.title,
                fallbackAuthor = book.author,
                fallbackCoverUrl = book.coverUrl,
            )
        } ?: error("检查目录超时")
    }.getOrElse { failure ->
        val old = store.get(book.id)
        return ReaderUpdateResult(
            book = book,
            target = target,
            latestTitle = old?.latestTitle.orEmpty(),
            chapterCount = old?.chapterCount ?: 0,
            previousLatestTitle = old?.previousLatestTitle.orEmpty(),
            hasUpdate = old?.hasUpdate ?: false,
            error = failure.message ?: "目录检查失败",
        )
    }
    val latestTitle = loaded.chapters.lastOrNull()?.title?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: loaded.info.latestChapterTitle.trim()
    val count = loaded.chapters.size
    val old = store.get(book.id)
    val changed = old != null && (old.chapterCount != count || old.latestTitle != latestTitle)
    val snapshot = ReaderUpdateSnapshot(
        bookId = book.id,
        latestTitle = latestTitle,
        chapterCount = count,
        checkedAt = System.currentTimeMillis(),
        hasUpdate = changed,
        previousLatestTitle = old?.latestTitle.orEmpty(),
    )
    store.put(snapshot)
    return ReaderUpdateResult(
        book = book,
        target = target,
        latestTitle = latestTitle,
        chapterCount = count,
        previousLatestTitle = old?.latestTitle.orEmpty(),
        hasUpdate = changed,
    )
}

/**
 * Search every enabled custom source for the same book. Results are title/author filtered so
 * a generic keyword cannot dump dozens of unrelated books into the source-switch dialog.
 */
suspend fun searchReaderSourceCandidates(
    pool: ReaderBookSourceEnginePool,
    sources: List<ReaderBookSource>,
    query: String,
    author: String,
    excludeSourceId: String,
): Pair<List<ReaderSourceCandidate>, List<String>> {
    val found = mutableListOf<ReaderSourceCandidate>()
    val errors = mutableListOf<String>()
    val needle = normalizeReaderTitle(query)
    if (needle.length < 2) return emptyList<ReaderSourceCandidate>() to listOf("书名太短，至少 2 个字才能换源搜索")
    val authorNeedle = normalizeReaderTitle(author)
    for (source in sources.filter { it.enabled }.take(16)) {
        if (source.id == excludeSourceId) continue
        val result = runCatching {
            withTimeoutOrNull(18_000L) { pool.search(source.id, query) } ?: error("搜索超时")
        }.getOrElse { failure ->
            errors += "${source.name}：${failure.message.orEmpty().take(60)}"
            null
        } ?: continue
        result.asSequence()
            .filter { novel ->
                val title = normalizeReaderTitle(novel.title)
                val titleMatch = title.contains(needle) || needle.contains(title)
                val authorMatch = authorNeedle.isBlank() ||
                    normalizeReaderTitle(novel.author).let { it.isBlank() || it.contains(authorNeedle) || authorNeedle.contains(it) }
                titleMatch && authorMatch
            }
            .distinctBy { it.bookUrl ?: it.textUrl }
            .take(4)
            .forEach { novel ->
                if (found.size < 32) {
                    found += ReaderSourceCandidate(
                        sourceId = source.id,
                        sourceName = source.name,
                        novel = novel,
                    )
                }
            }
    }
    return found.toList() to errors.toList()
}

fun normalizeReaderTitle(raw: String): String = raw
    .lowercase(Locale.ROOT)
    .replace(Regex("[\\s\\p{Punct}·—–_《》〈〉“”‘’【】\\[\\]（）()]"), "")
    .trim()

fun buildReaderShelfId(sourceId: String, bookUrl: String): String = "custom:$sourceId:$bookUrl"

fun buildReaderShelfUri(sourceId: String, bookUrl: String, title: String, author: String, sourceUrl: String = ""): String =
    Uri.Builder()
        .scheme("qfbook")
        .authority(ReaderOnlineRepository.SOURCE_CUSTOM)
        .appendPath("0")
        .appendQueryParameter("title", title)
        .appendQueryParameter("author", author)
        .appendQueryParameter("sourceUrl", sourceUrl)
        .appendQueryParameter("sourceId", sourceId)
        .appendQueryParameter("bookUrl", bookUrl)
        .build()
        .toString()

data class ReaderSourceSwitchResult(
    val book: ShelfBook,
    val chapterIndex: Int,
    val chapterCount: Int,
    val latestTitle: String,
)

/** Load both tables of contents, match the current chapter by title, then replace the shelf row. */
suspend fun switchReaderSource(
    repository: ReaderLibraryRepository,
    pool: ReaderBookSourceEnginePool,
    store: ReaderUpdateStore,
    oldBook: ShelfBook,
    candidate: ReaderSourceCandidate,
): ReaderSourceSwitchResult {
    val newUrl = (candidate.novel.bookUrl ?: candidate.novel.textUrl).trim()
    require(newUrl.isNotBlank()) { "候选书源没有书籍地址" }
    val oldTarget = readerSourceTarget(oldBook)
    val oldChapterTitle = if (oldTarget != null) {
        runCatching {
            withTimeoutOrNull(15_000L) {
                pool.loadBook(oldTarget.sourceId, oldTarget.bookUrl, oldBook.title, oldBook.author, oldBook.coverUrl)
            }
        }.getOrNull()?.chapters?.getOrNull(oldBook.chapterIndex)?.title.orEmpty()
    } else ""
    val loaded = withTimeoutOrNull(20_000L) {
        pool.loadBook(candidate.sourceId, newUrl, candidate.novel.title, candidate.novel.author, candidate.novel.coverUrl)
    } ?: error("新书源目录加载超时")
    val chapters = loaded.chapters
    check(chapters.isNotEmpty()) { "新书源没有返回章节" }
    val matchedIndex = if (oldChapterTitle.isNotBlank()) {
        chapters.indexOfFirst { normalizeReaderTitle(it.title) == normalizeReaderTitle(oldChapterTitle) }
    } else -1
    val index = if (matchedIndex >= 0) matchedIndex else oldBook.chapterIndex.coerceIn(0, chapters.lastIndex)
    val title = loaded.info.title.ifBlank { candidate.novel.title }.take(256)
    val author = loaded.info.author.ifBlank { candidate.novel.author }.take(256)
    val cover = loaded.info.coverUrl.ifBlank { candidate.novel.coverUrl }.take(2048)
    val sourceUrl = candidate.novel.webUrl.ifBlank { newUrl }
    val newId = buildReaderShelfId(candidate.sourceId, newUrl)
    val progress = (((index + 1) * 100f) / chapters.size).toInt().coerceIn(0, 100)
    val newBook = oldBook.copy(
        id = newId,
        title = title,
        author = author,
        kind = ReaderOnlineRepository.SOURCE_CUSTOM,
        uri = buildReaderShelfUri(candidate.sourceId, newUrl, title, author, sourceUrl),
        coverUrl = cover,
        chapterIndex = index,
        readOffset = 0,
        progress = progress,
    )
    repository.replace(oldBook.id, newBook)
    store.remove(oldBook.id)
    val latest = chapters.lastOrNull()?.title.orEmpty()
    store.put(
        ReaderUpdateSnapshot(
            bookId = newId,
            latestTitle = latest,
            chapterCount = chapters.size,
            checkedAt = System.currentTimeMillis(),
            hasUpdate = false,
            previousLatestTitle = "",
        )
    )
    return ReaderSourceSwitchResult(newBook, index, chapters.size, latest)
}
