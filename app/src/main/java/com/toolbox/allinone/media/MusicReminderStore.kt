package com.toolbox.allinone.media

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.toolbox.allinone.core.AppLogger
import com.toolbox.allinone.notify.StatusNotifier
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneId
import kotlin.math.abs

/** R95：收听提醒本机持久化（qf_music_reminders，JSON 数组，零依赖、不联网）。 */
object MusicReminderStore {
    private const val PREFS = "qf_music_reminders"
    private const val KEY_LIST = "reminders"

    fun all(context: Context): List<MusicReminder> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LIST, null)
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                decode(item)
            }
        }.getOrDefault(emptyList())
    }

    fun get(context: Context, id: String): MusicReminder? = all(context).firstOrNull { it.id == id }

    fun active(context: Context): List<MusicReminder> = all(context).filter { it.enabled }

    fun save(context: Context, reminder: MusicReminder): MusicReminder {
        val normalized = MusicReminderRules.sanitize(reminder)
        val now = System.currentTimeMillis()
        val trigger = MusicReminderRules.nextTriggerMillis(normalized, now, ZoneId.systemDefault())
        val saved = normalized.copy(
            createdAt = if (normalized.createdAt > 0L) normalized.createdAt else now,
            triggerAt = trigger ?: 0L,
            enabled = normalized.enabled && trigger != null,
        )
        val existing = all(context).toMutableList()
        val index = existing.indexOfFirst { it.id == saved.id }
        if (index >= 0) existing[index] = saved else existing.add(saved)
        persist(context, existing)
        MusicReminderScheduler.cancel(context, saved.id)
        if (saved.enabled) MusicReminderScheduler.schedule(context, saved)
        return saved
    }

    fun remove(context: Context, id: String) {
        val existing = all(context).filterNot { it.id == id }
        persist(context, existing)
        MusicReminderScheduler.cancel(context, id)
    }

    internal fun handleFired(context: Context, reminder: MusicReminder) {
        if (reminder.repeat == MusicReminderRepeat.ONCE) {
            remove(context, reminder.id)
            return
        }
        val now = System.currentTimeMillis() + 1_000L
        val next = MusicReminderRules.nextTriggerMillis(reminder, now, ZoneId.systemDefault())
        val updated = reminder.copy(triggerAt = next ?: 0L, enabled = next != null)
        val existing = all(context).toMutableList()
        val index = existing.indexOfFirst { it.id == reminder.id }
        if (index >= 0) existing[index] = updated
        persist(context, existing)
        MusicReminderScheduler.cancel(context, reminder.id)
        if (updated.enabled) MusicReminderScheduler.schedule(context, updated)
    }

    internal fun rescheduleAfterBoot(context: Context) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val items = all(context).map { reminder ->
            if (!reminder.enabled) return@map reminder
            val next = MusicReminderRules.nextTriggerMillis(reminder, now, zone)
            reminder.copy(triggerAt = next ?: 0L, enabled = next != null)
        }
        persist(context, items)
        items.filter { it.enabled }.forEach { MusicReminderScheduler.schedule(context, it) }
    }

    internal fun persist(context: Context, reminders: List<MusicReminder>) {
        val array = JSONArray()
        reminders.forEach { array.put(encode(it)) }
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, array.toString())
            .apply()
    }

    private fun encode(reminder: MusicReminder): JSONObject = JSONObject().apply {
        put("id", reminder.id)
        put("playlistId", reminder.playlistId)
        put("title", reminder.title)
        put("hour", reminder.hour)
        put("minute", reminder.minute)
        put("repeat", reminder.repeat.name)
        put("dateEpochDay", reminder.dateEpochDay)
        put("leadMinutes", reminder.leadMinutes)
        put("enabled", reminder.enabled)
        put("createdAt", reminder.createdAt)
        put("triggerAt", reminder.triggerAt)
    }

    private fun decode(obj: JSONObject): MusicReminder? {
        val id = obj.optString("id").trim()
        if (id.isEmpty()) return null
        val repeat = MusicReminderRepeat.values().firstOrNull { it.name == obj.optString("repeat") }
            ?: MusicReminderRepeat.ONCE
        return MusicReminderRules.sanitize(
            MusicReminder(
                id = id,
                playlistId = obj.optString("playlistId"),
                title = obj.optString("title"),
                hour = obj.optInt("hour", 8),
                minute = obj.optInt("minute", 0),
                repeat = repeat,
                dateEpochDay = obj.optLong("dateEpochDay", 0L),
                leadMinutes = obj.optInt("leadMinutes", 0),
                enabled = obj.optBoolean("enabled", true),
                createdAt = obj.optLong("createdAt", 0L),
                triggerAt = obj.optLong("triggerAt", 0L),
            )
        )
    }
}

/** R95：收听提醒 AlarmManager 调度；有精确闹钟权限用 exact，否则回退系统允许的 idle 调度。 */
object MusicReminderScheduler {
    const val ACTION_REMINDER = "com.toolbox.allinone.action.MUSIC_REMINDER"
    const val EXTRA_REMINDER_ID = "reminder_id"

    fun requestCode(id: String): Int = id.hashCode() xor (id.hashCode() ushr 16)

    private fun pendingIntent(context: Context, id: String): PendingIntent {
        val intent = Intent(context, MusicReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_REMINDER_ID, id)
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            requestCode(id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun schedule(context: Context, reminder: MusicReminder): Boolean = runCatching {
        if (!reminder.enabled || reminder.triggerAt <= System.currentTimeMillis()) return@runCatching false
        val manager = context.getSystemService(AlarmManager::class.java) ?: return@runCatching false
        val pending = pendingIntent(context, reminder.id)
        manager.cancel(pending)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && manager.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pending)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAt, pending)
        }
        true
    }.onFailure { error ->
        AppLogger.e(context, "MusicReminder", "schedule failed id=${reminder.id}", error)
    }.getOrDefault(false)

    fun cancel(context: Context, id: String) {
        runCatching {
            context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context, id))
        }.onFailure { error ->
            AppLogger.w(context, "MusicReminder", "cancel failed id=$id", error)
        }
    }
}

/** R95：收听提醒触发接收器；只处理本应用 PendingIntent 的显式广播。 */
class MusicReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != MusicReminderScheduler.ACTION_REMINDER) return
        val id = intent.getStringExtra(MusicReminderScheduler.EXTRA_REMINDER_ID)?.trim().orEmpty()
        if (id.isEmpty()) return
        val reminder = MusicReminderStore.get(context, id) ?: return
        if (!reminder.enabled) return
        val notificationId = 0x4D550000 + abs(MusicReminderScheduler.requestCode(id)) % 10_000
        runCatching {
            StatusNotifier.show(
                context = context,
                title = MusicReminderText.TITLE,
                message = MusicReminderRules.notificationText(reminder.title),
                id = notificationId,
                feature = StatusNotifier.Feature.MUSIC,
                route = "music_library",
            )
        }.onFailure { error ->
            AppLogger.e(context, "MusicReminder", "notify failed id=$id", error)
        }
        runCatching { MusicReminderStore.handleFired(context, reminder) }
            .onFailure { error -> AppLogger.e(context, "MusicReminder", "advance failed id=$id", error) }
        AppLogger.i(context, "MusicReminder", "fired id=$id playlist=${reminder.playlistId}")
    }
}