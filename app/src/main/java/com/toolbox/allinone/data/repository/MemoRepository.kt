package com.toolbox.allinone.data.repository

import android.content.Context
import com.toolbox.allinone.data.db.NoteDao
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.domain.MemoGateway
import com.toolbox.allinone.data.db.NoteEntity
import com.toolbox.allinone.ui.screens.CheckItem
import com.toolbox.allinone.ui.screens.MemoItem
import org.json.JSONArray
import org.json.JSONObject

class MemoRepository(context: Context, private val dao: NoteDao) : MemoGateway {
    private val app = context.applicationContext

    /** @deprecated Prefer AppContainer memo gateway for feature code. */
    @Deprecated("Use AppContainer memo gateway for feature code")
    constructor(context: Context) : this(context, AppDatabase.get(context.applicationContext).noteDao())

    override suspend fun loadActive(): List<MemoItem> {
        val current = dao.getActive()
        if (current.isNotEmpty()) return current.map(::toModel)
        migrateLegacyIfNeeded()
        return dao.getActive().map(::toModel)
    }

    suspend fun saveAll(items: List<MemoItem>) {
        dao.upsertAll(items.map(::toEntity))
    }

    suspend fun moveToTrash(id: Long) = dao.moveToTrash(id, System.currentTimeMillis(), System.currentTimeMillis())
    suspend fun restore(id: Long) = dao.restore(id, System.currentTimeMillis())
    suspend fun deleteForever(id: Long) = dao.deleteForever(id)
    override suspend fun trash(): List<MemoItem> = dao.getTrash().map(::toModel)
    override suspend fun clearAll() = dao.deleteAll()

    private suspend fun migrateLegacyIfNeeded() {
        val prefs = app.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("memo_items", null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            val items = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val checks = o.optJSONArray("checklist") ?: JSONArray()
                MemoItem(
                    id = o.optLong("id", 0L),
                    title = o.optString("title"),
                    content = o.optString("content"),
                    category = o.optString("category", "默认"),
                    color = o.optInt("color", 0),
                    pinned = o.optBoolean("pinned", false),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                    checklist = (0 until checks.length()).mapNotNull { j ->
                        checks.optJSONObject(j)?.let { CheckItem(it.optString("text"), it.optBoolean("checked")) }
                    }
                )
            }
            if (items.isNotEmpty()) saveAll(normalizeIds(items))
            prefs.edit().remove("memo_items").apply()
        }
    }

    private fun normalizeIds(source: List<MemoItem>): List<MemoItem> {
        val used = HashSet<Long>(source.size)
        var next = System.currentTimeMillis()
        return source.map { item ->
            var id = item.id
            if (id <= 0 || !used.add(id)) {
                do { next++ } while (!used.add(next))
                id = next
            }
            item.copy(id = id)
        }
    }

    private fun toEntity(item: MemoItem) = NoteEntity(
        id = item.id,
        title = item.title,
        content = item.content,
        category = item.category,
        color = item.color,
        pinned = item.pinned,
        createdAt = item.timestamp,
        modifiedAt = item.timestamp,
        isMarkdown = item.isMarkdown,
        checklistJson = JSONArray().apply {
            item.checklist.forEach { put(JSONObject().put("text", it.text).put("checked", it.checked)) }
        }.toString()
    )

    private fun toModel(entity: NoteEntity): MemoItem {
        val checks = runCatching {
            val arr = JSONArray(entity.checklistJson)
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { CheckItem(it.optString("text"), it.optBoolean("checked")) } }
        }.getOrDefault(emptyList())
        return MemoItem(
            id = entity.id,
            title = entity.title,
            content = entity.content,
            category = entity.category,
            color = entity.color,
            pinned = entity.pinned,
            timestamp = entity.modifiedAt,
            checklist = checks,
            isMarkdown = entity.isMarkdown
        )
    }
}
