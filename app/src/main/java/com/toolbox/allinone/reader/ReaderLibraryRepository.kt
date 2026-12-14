package com.toolbox.allinone.reader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small local-only shelf store. Book text and reading history never leave the device. */
class ReaderLibraryRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("reader_library_v2", Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<ShelfBook> = runCatching {
        val array = JSONArray(prefs.getString(KEY_BOOKS, "[]") ?: "[]")
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                add(
                    ShelfBook(
                        id = id,
                        title = item.optString("title", "未命名书籍"),
                        author = item.optString("author", "未知作者"),
                        kind = item.optString("kind", KIND_LOCAL),
                        uri = item.optString("uri").takeIf { it.isNotBlank() },
                        progress = item.optInt("progress", 0).coerceIn(0, 100),
                        updatedAt = item.optLong("updatedAt", 0L),
                        addedAt = item.optLong("addedAt", item.optLong("updatedAt", 0L)),
                        pinned = item.optBoolean("pinned", false),
                        groupName = item.optString("groupName", "").take(64),
                        readOffset = item.optInt("readOffset", 0).coerceAtLeast(0),
                        chapterIndex = item.optInt("chapterIndex", 0).coerceAtLeast(0),
                        coverUrl = item.optString("coverUrl").take(2048),
                    )
                )
            }
        }.sortedByDescending { it.updatedAt }
    }.getOrDefault(emptyList())

    @Synchronized
    fun upsert(book: ShelfBook) {
        val existing = all().firstOrNull { it.id == book.id }
        val books = all().filterNot { it.id == book.id }.toMutableList()
        // Re-saving a catalogue entry must not erase the user's reading progress or pin state.
        books.add(
            book.copy(
                progress = if (book.progress == 0) existing?.progress ?: 0 else book.progress.coerceIn(0, 100),
                updatedAt = System.currentTimeMillis(),
                addedAt = existing?.addedAt ?: book.addedAt,
                pinned = existing?.pinned ?: book.pinned,
                groupName = existing?.groupName ?: book.groupName,
                readOffset = if (book.readOffset > 0) book.readOffset else existing?.readOffset ?: 0,
                chapterIndex = if (book.chapterIndex > 0) book.chapterIndex else existing?.chapterIndex ?: 0,
                coverUrl = book.coverUrl.ifBlank { existing?.coverUrl.orEmpty() }.take(2048),
            )
        )
        persist(books)
    }

    /** Replace an old shelf identity (for example after a source switch) in one write. */
    @Synchronized
    fun replace(oldId: String, book: ShelfBook) {
        val existing = all().firstOrNull { it.id == oldId }
        val books = all().filterNot { it.id == oldId || it.id == book.id }.toMutableList()
        books.add(
            book.copy(
                updatedAt = System.currentTimeMillis(),
                addedAt = existing?.addedAt ?: book.addedAt,
                pinned = existing?.pinned ?: book.pinned,
                groupName = existing?.groupName ?: book.groupName,
            )
        )
        persist(books)
    }

    @Synchronized
    fun remove(id: String) = persist(all().filterNot { it.id == id })

    @Synchronized
    fun updateProgress(id: String, progress: Int) {
        val current = all()
        if (current.none { it.id == id }) return
        persist(current.map { if (it.id == id) it.copy(progress = progress.coerceIn(0, 100), updatedAt = System.currentTimeMillis()) else it })
    }

    @Synchronized
    fun updateReadingPosition(id: String, chapterIndex: Int, charOffset: Int, progress: Int) {
        val current = all()
        if (current.none { it.id == id }) return
        val now = System.currentTimeMillis()
        persist(current.map {
            if (it.id == id) it.copy(
                progress = progress.coerceIn(0, 100),
                readOffset = charOffset.coerceAtLeast(0),
                chapterIndex = chapterIndex.coerceAtLeast(0),
                updatedAt = now,
            ) else it
        })
    }

    @Synchronized
    fun setPinned(id: String, pinned: Boolean) {
        val current = all()
        if (current.none { it.id == id }) return
        persist(current.map { if (it.id == id) it.copy(pinned = pinned) else it })
    }

    @Synchronized
    fun setGroup(id: String, groupName: String) {
        val current = all()
        if (current.none { it.id == id }) return
        val safeName = groupName.trim().take(64)
        persist(current.map { if (it.id == id) it.copy(groupName = safeName) else it })
    }

    fun get(id: String): ShelfBook? = all().firstOrNull { it.id == id }

    private fun persist(books: List<ShelfBook>) {
        val array = JSONArray()
        books.take(MAX_BOOKS).forEach { book ->
            array.put(JSONObject().apply {
                put("id", book.id)
                put("title", book.title.take(256))
                put("author", book.author.take(256))
                put("kind", book.kind)
                put("uri", book.uri.orEmpty())
                put("progress", book.progress.coerceIn(0, 100))
                put("updatedAt", book.updatedAt)
                put("addedAt", book.addedAt)
                put("pinned", book.pinned)
                put("groupName", book.groupName.take(64))
                put("readOffset", book.readOffset.coerceAtLeast(0))
                put("chapterIndex", book.chapterIndex.coerceAtLeast(0))
                put("coverUrl", book.coverUrl.take(2048))
            })
        }
        prefs.edit().putString(KEY_BOOKS, array.toString()).apply()
    }

    companion object {
        const val KIND_LOCAL = "local"
        const val KIND_GUTENBERG = "gutenberg"
        private const val KEY_BOOKS = "books_json"
        private const val MAX_BOOKS = 500
    }
}

data class ShelfBook(
    val id: String,
    val title: String,
    val author: String,
    val kind: String,
    val uri: String? = null,
    val progress: Int = 0,
    /** Last-opened timestamp; used for the Recent reading sort. */
    val updatedAt: Long = System.currentTimeMillis(),
    /** First-added timestamp remains stable while progress changes. */
    val addedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    val groupName: String = "",
    /** Character offset within the current document/chapter for position recovery. */
    val readOffset: Int = 0,
    val chapterIndex: Int = 0,
    /** Optional remote cover for catalog entries; old shelf JSON remains compatible. */
    val coverUrl: String = "",
)
