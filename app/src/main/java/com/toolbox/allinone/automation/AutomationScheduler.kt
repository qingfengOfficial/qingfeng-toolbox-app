package com.toolbox.allinone.automation

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.toolbox.allinone.core.AppLogger
import java.util.Calendar

object AutomationScheduler {
    private const val ACTION_AUTOMATION = "com.toolbox.allinone.action.AUTOMATION"

    fun schedule(context: Context, rule: AutomationRule): Boolean = runCatching {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return false
        val pi = pendingIntent(context, rule.id)
        manager.cancel(pi)
        if (!rule.enabled) return true
        val trigger = nextTrigger(rule) ?: return false
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && manager.canScheduleExactAlarms() ->
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            else ->
                manager.setExact(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
        true
    }.onFailure { AppLogger.e(context, "Automation", "schedule failed id=${rule.id}", it) }.getOrDefault(false)

    fun scheduleAll(context: Context, rules: List<AutomationRule>) = rules.forEach { schedule(context, it) }

    fun cancel(context: Context, id: Long) = runCatching {
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context, id))
    }.onFailure { AppLogger.e(context, "Automation", "cancel failed id=$id", it) }

    fun nextTrigger(rule: AutomationRule, now: Calendar = Calendar.getInstance()): Long? {
        val candidate = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, rule.hour.coerceIn(0, 23))
            set(Calendar.MINUTE, rule.minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (rule.repeatDays.isEmpty()) {
            if (!candidate.after(now)) candidate.add(Calendar.DAY_OF_YEAR, 1)
            return candidate.timeInMillis
        }
        repeat(8) {
            val isoDay = when (candidate.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> 7
                else -> candidate.get(Calendar.DAY_OF_WEEK) - 1
            }
            if (isoDay in rule.repeatDays && candidate.after(now)) return candidate.timeInMillis
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
        return null
    }

    fun pendingIntent(context: Context, id: Long): PendingIntent {
        val intent = Intent(context, AutomationReceiver::class.java).apply {
            action = ACTION_AUTOMATION
            putExtra(EXTRA_ID, id)
        }
        val requestCode = (id xor (id ushr 32)).toInt()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    const val EXTRA_ID = "automation_id"
}
