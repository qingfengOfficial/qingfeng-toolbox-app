package com.toolbox.allinone.clock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.toolbox.allinone.core.AppLogger
import java.util.Calendar

enum class AlarmScheduleResult {
    SCHEDULED_EXACT,
    SCHEDULED_INEXACT,
    DISABLED,
    FAILED,
}

object AlarmScheduler {
    private const val ACTION_ALARM = "com.toolbox.allinone.action.ALARM"

    /** Detailed result lets UI distinguish a precise alarm from a system-delayed fallback. */
    fun scheduleDetailed(context: Context, alarm: AlarmItem): AlarmScheduleResult {
        return runCatching {
            val manager = context.getSystemService(AlarmManager::class.java)
                ?: return AlarmScheduleResult.FAILED
            val pendingIntent = pendingIntent(context, alarm.id)
            manager.cancel(pendingIntent)
            if (!alarm.enabled) return AlarmScheduleResult.DISABLED

            val trigger = nextTrigger(alarm)
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && manager.canScheduleExactAlarms() -> {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
                    AlarmScheduleResult.SCHEDULED_EXACT
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
                    AlarmScheduleResult.SCHEDULED_INEXACT
                }
                else -> {
                    manager.setExact(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
                    AlarmScheduleResult.SCHEDULED_EXACT
                }
            }
        }.onFailure { error ->
            AppLogger.e(context, "Alarm", "schedule failed id=${alarm.id}", error)
        }.getOrDefault(AlarmScheduleResult.FAILED)
    }

    /** Compatibility wrapper for existing call sites that only need success/failure. */
    fun schedule(context: Context, alarm: AlarmItem): Boolean = when (scheduleDetailed(context, alarm)) {
        AlarmScheduleResult.SCHEDULED_EXACT,
        AlarmScheduleResult.SCHEDULED_INEXACT,
        AlarmScheduleResult.DISABLED -> true
        AlarmScheduleResult.FAILED -> false
    }

    fun rescheduleAll(context: Context, alarms: List<AlarmItem>): List<AlarmScheduleResult> =
        alarms.map { scheduleDetailed(context, it) }

    fun scheduleTemporary(context: Context, id: Long, triggerAt: Long): Boolean {
        return runCatching {
            val manager = context.getSystemService(AlarmManager::class.java) ?: return false
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                action = ACTION_ALARM
                putExtra("alarm_id", id)
                putExtra("snooze", true)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                (id xor (id ushr 32)).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            true
        }.onFailure { error ->
            AppLogger.e(context, "Alarm", "temporary schedule failed id=$id", error)
        }.getOrDefault(false)
    }

    fun cancel(context: Context, id: Long) {
        runCatching {
            val manager = context.getSystemService(AlarmManager::class.java) ?: return
            manager.cancel(pendingIntent(context, id))
        }.onFailure { error -> AppLogger.e(context, "Alarm", "cancel failed id=$id", error) }
    }

    private fun nextTrigger(alarm: AlarmItem): Long {
        val now = Calendar.getInstance()
        val candidate = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, alarm.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, alarm.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (alarm.repeatDays.isEmpty()) {
            if (!candidate.after(now)) candidate.add(Calendar.DAY_OF_YEAR, 1)
            return candidate.timeInMillis
        }
        repeat(8) {
            val day = candidate.get(Calendar.DAY_OF_WEEK)
            val mondayBased = if (day == Calendar.SUNDAY) 7 else day - 1
            if (mondayBased in alarm.repeatDays && candidate.after(now)) return candidate.timeInMillis
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
        return candidate.timeInMillis
    }

    private fun pendingIntent(context: Context, id: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM
            putExtra("alarm_id", id)
        }
        return PendingIntent.getBroadcast(
            context,
            (id xor (id ushr 32)).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
