package com.toolbox.allinone.data.repository

import android.content.Context
import com.toolbox.allinone.clock.AlarmItem
import com.toolbox.allinone.data.db.AlarmEntity
import com.toolbox.allinone.data.db.AlarmHistoryEntity
import com.toolbox.allinone.data.db.AlarmDao
import com.toolbox.allinone.data.db.AppDatabase
import org.json.JSONArray

class AlarmRepository(context: Context, private val dao: AlarmDao) {
    private val app = context.applicationContext

    /** @deprecated Prefer AppContainer/DomainContainer injection. Kept for system callbacks during the migration. */
    @Deprecated("Use AppContainer alarm gateway for feature code")
    constructor(context: Context) : this(context, AppDatabase.get(context.applicationContext).alarmDao())

    suspend fun load(): List<AlarmItem> {
        val current = dao.getAll()
        if (current.isNotEmpty()) return current.map(::toModel)
        migrateLegacyIfNeeded()
        return dao.getAll().map(::toModel)
    }

    suspend fun saveAll(items: List<AlarmItem>) = dao.upsertAll(items.map(::toEntity))
    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun clear() = dao.deleteAll()
    suspend fun record(id: Long, action: String) = dao.addHistory(AlarmHistoryEntity(alarmId = id, triggeredAt = System.currentTimeMillis(), action = action))

    private suspend fun migrateLegacyIfNeeded() {
        val prefs = app.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("alarms", null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            val items = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                AlarmItem(
                    id = o.optLong("id"), hour = o.optInt("hour"), minute = o.optInt("minute"),
                    label = o.optString("label"), enabled = o.optBoolean("enabled", true),
                    repeatDays = o.optString("days", "").split(',').mapNotNull { it.toIntOrNull()?.coerceIn(1, 7) }.distinct(),
                    vibrate = o.optBoolean("vibrate", true), ringtone = o.optString("ringtone", "默认"), snoozeMinutes = o.optInt("snoozeMinutes", 5)
                )
            }
            if (items.isNotEmpty()) saveAll(normalizeIds(items))
            prefs.edit().remove("alarms").apply()
        }
    }

    private fun normalizeIds(source: List<AlarmItem>): List<AlarmItem> {
        val used = HashSet<Long>(source.size)
        var next = System.currentTimeMillis()
        return source.map { item ->
            var id = item.id
            if (id <= 0 || !used.add(id)) { do { next++ } while (!used.add(next)); id = next }
            item.copy(id = id)
        }
    }

    private fun toEntity(a: AlarmItem) = AlarmEntity(
        id = a.id, hour = a.hour.coerceIn(0, 23), minute = a.minute.coerceIn(0, 59), label = a.label,
        enabled = a.enabled, repeatDays = a.repeatDays.sorted().joinToString(","), vibrate = a.vibrate, ringtone = a.ringtone, snoozeMinutes = a.snoozeMinutes.coerceIn(1, 60)
    )

    private fun toModel(e: AlarmEntity) = AlarmItem(
        id = e.id, hour = e.hour, minute = e.minute, label = e.label, enabled = e.enabled,
        repeatDays = e.repeatDays.split(',').mapNotNull { it.toIntOrNull()?.coerceIn(1, 7) }.distinct(),
        vibrate = e.vibrate, ringtone = e.ringtone, snoozeMinutes = e.snoozeMinutes
    )
}
