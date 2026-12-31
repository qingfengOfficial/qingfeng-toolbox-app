package com.toolbox.allinone.reader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/** Local, book-scoped reader notes anchored to Legado UTF-16 chapter offsets. */
data class ReaderAnnotationRecord(
    val id: String,
    val chapterIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val quote: String,
    val note: String,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
    val endChapterIndex: Int = chapterIndex,
    val endChapterOffset: Int = endOffset,
)

/**
 * Small app-private annotation store. The storage key is namespaced by a one-way digest of the
 * book URI, while quote/note text remains ordinary local preference data (not encrypted).
 */
object ReaderAnnotationStore {
    private const val PREFS = "reader_annotations_v1"
    private const val MAX_RECORDS_PER_BOOK = 2_000
    private const val MAX_NOTE_LENGTH = 2_000
    private const val MAX_QUOTE_LENGTH = 20_000
    private const val MAX_IMPORT_CHARS = 8 * 1024 * 1024
    private const val MAX_CACHED_BOOKS = 8

    /** 小内存 LRU：滚动翻页时批注直接命中内存，避免每页重复读取/解析 SharedPreferences JSON。 */
    private val memoryCache = LinkedHashMap<String, List<ReaderAnnotationRecord>>(MAX_CACHED_BOOKS, 0.75f, true)

    @Synchronized
    fun load(context: Context, bookKey: String, chapterIndex: Int): List<ReaderAnnotationRecord> =
        loadAll(context, bookKey).filter { chapterIndex in it.chapterIndex..it.endChapterIndex && it.deletedAt == null }

    @Synchronized
    fun add(
        context: Context,
        bookKey: String,
        chapterIndex: Int,
        startOffset: Int,
        endOffset: Int,
        quote: String,
        note: String,
    ): List<ReaderAnnotationRecord> = addCrossChapter(
        context, bookKey, chapterIndex, startOffset, chapterIndex, endOffset, quote, note,
    )

    @Synchronized
    fun addCrossChapter(
        context: Context,
        bookKey: String,
        startChapterIndex: Int,
        startOffset: Int,
        endChapterIndex: Int,
        endOffset: Int,
        quote: String,
        note: String,
    ): List<ReaderAnnotationRecord> {
        val normalizedNote = note.trim().take(MAX_NOTE_LENGTH)
        if (bookKey.isBlank() || normalizedNote.isBlank() || startChapterIndex < 0 ||
            endChapterIndex < startChapterIndex || endChapterIndex - startChapterIndex > 63 ||
            startOffset < 0 || endOffset < 0 ||
            (startChapterIndex == endChapterIndex && endOffset < startOffset)) {
            return load(context, bookKey, startChapterIndex)
        }
        val record = ReaderAnnotationRecord(
            id = UUID.randomUUID().toString(),
            chapterIndex = startChapterIndex,
            startOffset = startOffset,
            endOffset = if (startChapterIndex == endChapterIndex) endOffset else Int.MAX_VALUE,
            quote = quote.take(MAX_QUOTE_LENGTH),
            note = normalizedNote,
            createdAt = System.currentTimeMillis(),
            endChapterIndex = endChapterIndex,
            endChapterOffset = endOffset,
        )
        val all = (loadAll(context, bookKey) + record).takeLast(MAX_RECORDS_PER_BOOK)
        writeAll(context, bookKey, all)
        return all.filter { startChapterIndex in it.chapterIndex..it.endChapterIndex && it.deletedAt == null }
    }

    @Synchronized
    fun update(
        context: Context,
        bookKey: String,
        annotationId: String,
        note: String,
    ): List<ReaderAnnotationRecord> {
        val normalizedNote = note.trim().take(MAX_NOTE_LENGTH)
        if (normalizedNote.isBlank()) return loadAll(context, bookKey)
        val all = loadAll(context, bookKey).map { record ->
            if (record.id == annotationId && record.deletedAt == null) record.copy(note = normalizedNote, updatedAt = System.currentTimeMillis()) else record
        }
        writeAll(context, bookKey, all)
        return all.filter { it.deletedAt == null }
    }

    @Synchronized
    fun exportJson(context: Context, bookKey: String): String {
        val array = JSONArray()
        loadAll(context, bookKey).forEach { record ->
            array.put(
                JSONObject()
                    .put("id", record.id)
                    .put("chapterIndex", record.chapterIndex)
                    .put("startOffset", record.startOffset)
                    .put("endOffset", record.endOffset)
                    .put("endChapterIndex", record.endChapterIndex)
                    .put("endChapterOffset", record.endChapterOffset)
                    .put("quote", record.quote)
                    .put("note", record.note)
                    .put("createdAt", record.createdAt)
                    .put("updatedAt", record.updatedAt)
                    .put("deletedAt", record.deletedAt ?: JSONObject.NULL)
            )
        }
        return JSONObject()
            .put("format", "qf-reader-annotations-v1")
            .put("bookId", storageKey(bookKey))
            .put("exportedAt", System.currentTimeMillis())
            .put("annotations", array)
            .toString(2)
    }

    /** Tombstone deletion so importing an older backup on another device cannot resurrect it. */
    @Synchronized
    fun remove(context: Context, bookKey: String, annotationId: String): List<ReaderAnnotationRecord> {
        val now = System.currentTimeMillis()
        val all = loadAll(context, bookKey).map { record ->
            if (record.id == annotationId) record.copy(updatedAt = now, deletedAt = now) else record
        }
        writeAll(context, bookKey, all)
        return all.filter { it.deletedAt == null }
    }

    /**
     * Merge an exported annotation document into this book. Newer edits win; deletion tombstones
     * win ties. Unknown fields are ignored, malformed records are skipped, and import is bounded.
     */
    @Synchronized
    fun importAndMergeJson(context: Context, bookKey: String, payload: String): AnnotationImportResult {
        if (bookKey.isBlank()) return AnnotationImportResult(0, 0, 0, listOf("书籍标识为空"))
        if (payload.length > MAX_IMPORT_CHARS) return AnnotationImportResult(0, 0, 0, listOf("批注文件超过 8 MiB 限制"))
        val root = runCatching { JSONObject(payload) }.getOrElse {
            return AnnotationImportResult(0, 0, 0, listOf("批注 JSON 无法解析"))
        }
        if (root.optString("format") != "qf-reader-annotations-v1") {
            return AnnotationImportResult(0, 0, 0, listOf("不支持的批注文件格式"))
        }
        // Newly exported files are bound to one book. Older Round116 v1 exports without
        // bookId remain importable for backwards compatibility.
        val exportedBookId = root.optString("bookId")
        if (exportedBookId.isNotBlank() && exportedBookId != storageKey(bookKey)) {
            return AnnotationImportResult(0, 0, 0, listOf("批注文件属于另一本书，已阻止导入"))
        }
        val array = root.optJSONArray("annotations") ?: return AnnotationImportResult(0, 0, 0, listOf("缺少 annotations 列表"))
        val incoming = linkedMapOf<String, ReaderAnnotationRecord>()
        var skipped = 0
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index)
            if (item == null) { skipped++; continue }
            val id = item.optString("id").take(128)
            val chapter = item.optInt("chapterIndex", item.optInt("chapter", -1))
            val start = item.optInt("startOffset", item.optInt("start", -1))
            val end = item.optInt("endOffset", item.optInt("end", -1))
            val note = item.optString("note").trim().take(MAX_NOTE_LENGTH)
            val endChapter = item.optInt("endChapterIndex", chapter)
            if (id.isBlank() || chapter < 0 || start < 0 || end < start || note.isBlank() ||
                endChapter < chapter || endChapter - chapter > 63) { skipped++; continue }
            val deleted = item.optLong("deletedAt", 0L).takeIf { it > 0L }
            val created = item.optLong("createdAt", 0L).coerceAtLeast(0L)
            incoming[id] = ReaderAnnotationRecord(
                id = id, chapterIndex = chapter, startOffset = start, endOffset = end,
                quote = item.optString("quote").take(MAX_QUOTE_LENGTH), note = note,
                createdAt = created,
                updatedAt = item.optLong("updatedAt", created).coerceAtLeast(created),
                deletedAt = deleted,
                endChapterIndex = endChapter,
                endChapterOffset = item.optInt("endChapterOffset", end).coerceAtLeast(0),
            )
        }
        val merged = loadAll(context, bookKey).associateBy { it.id }.toMutableMap()
        var added = 0
        var updated = 0
        incoming.values.forEach { candidate ->
            val current = merged[candidate.id]
            if (current == null) { merged[candidate.id] = candidate; added++ }
            else {
                val incomingWins = candidate.updatedAt > current.updatedAt ||
                    (candidate.updatedAt == current.updatedAt && candidate.deletedAt != null && current.deletedAt == null)
                if (incomingWins) { merged[candidate.id] = candidate; updated++ }
            }
        }
        val finalRecords = merged.values.sortedWith(compareBy<ReaderAnnotationRecord> { it.createdAt }.thenBy { it.id })
            .takeLast(MAX_RECORDS_PER_BOOK)
        writeAll(context, bookKey, finalRecords)
        return AnnotationImportResult(added, updated, skipped, emptyList())
    }

    private fun loadAll(context: Context, bookKey: String): List<ReaderAnnotationRecord> {
        if (bookKey.isBlank()) return emptyList()
        memoryCache[bookKey]?.let { return it }
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(storageKey(bookKey), null)
        if (raw == null) {
            cacheBook(bookKey, emptyList())
            return emptyList()
        }
        val parsed = runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val start = item.optInt("start", -1)
                    val end = item.optInt("end", -1)
                    if (start < 0 || end < start) continue
                    val note = item.optString("note").trim()
                    if (note.isBlank()) continue
                    add(
                        ReaderAnnotationRecord(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                            chapterIndex = item.optInt("chapter", 0).coerceAtLeast(0),
                            startOffset = start,
                            endOffset = end,
                            quote = item.optString("quote").take(MAX_QUOTE_LENGTH),
                            note = note.take(MAX_NOTE_LENGTH),
                            createdAt = item.optLong("createdAt", 0L),
                            updatedAt = item.optLong("updatedAt", item.optLong("createdAt", 0L)),
                            deletedAt = item.optLong("deletedAt", 0L).takeIf { it > 0L },
                            endChapterIndex = item.optInt("endChapter", item.optInt("chapter", 0)).coerceAtLeast(item.optInt("chapter", 0)),
                            endChapterOffset = item.optInt("endChapterOffset", end).coerceAtLeast(0),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
        cacheBook(bookKey, parsed)
        return parsed
    }

    private fun cacheBook(bookKey: String, records: List<ReaderAnnotationRecord>) {
        if (bookKey !in memoryCache && memoryCache.size >= MAX_CACHED_BOOKS) {
            memoryCache.keys.firstOrNull()?.let { memoryCache.remove(it) }
        }
        memoryCache[bookKey] = records
    }

    private fun writeAll(context: Context, bookKey: String, records: List<ReaderAnnotationRecord>) {
        if (bookKey.isBlank()) return
        val stored = records.takeLast(MAX_RECORDS_PER_BOOK)
        cacheBook(bookKey, stored)
        val array = JSONArray()
        stored.forEach { record ->
            array.put(
                JSONObject()
                    .put("id", record.id)
                    .put("chapter", record.chapterIndex)
                    .put("start", record.startOffset)
                    .put("end", record.endOffset)
                    .put("endChapter", record.endChapterIndex)
                    .put("endChapterOffset", record.endChapterOffset)
                    .put("quote", record.quote.take(MAX_QUOTE_LENGTH))
                    .put("note", record.note.take(MAX_NOTE_LENGTH))
                    .put("createdAt", record.createdAt)
                    .put("updatedAt", record.updatedAt)
                    .put("deletedAt", record.deletedAt ?: JSONObject.NULL)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(storageKey(bookKey), array.toString())
            .apply()
    }

    private fun storageKey(bookKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bookKey.toByteArray(Charsets.UTF_8))
        return "book_" + digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}

/** Result summary for bounded cross-device annotation import. */
data class AnnotationImportResult(
    val added: Int,
    val updated: Int,
    val skipped: Int,
    val errors: List<String>,
)
