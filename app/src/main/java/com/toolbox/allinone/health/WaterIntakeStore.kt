package com.toolbox.allinone.health

import android.content.Context
import androidx.work.Constraints
import com.toolbox.allinone.core.storage.safeBoolean
import com.toolbox.allinone.core.storage.safeInt
import com.toolbox.allinone.core.storage.safeString
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class WaterIntakeState(
    val cups: Int,
    val goal: Int,
    val reminderEnabled: Boolean,
)

/**
 * 饮水记录按自然日保存；日期变化时自动把杯数归零，目标和提醒开关保留。
 * 所有数据只落在本机 SharedPreferences，不上传。
 */
object WaterIntakeStore {
    private const val PREFS = "toolbox_prefs"
    private const val KEY_CUPS = "water_cups"
    private const val KEY_DATE = "water_date"
    private const val KEY_GOAL = "water_goal"
    private const val KEY_REMINDER = "water_reminder_enabled"
    private const val WORK_NAME = "water_intake_reminder"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    fun load(context: Context): WaterIntakeState {
        val p = prefs(context)
        val date = today()
        val storedDate = p.safeString(KEY_DATE, "").orEmpty()
        val cups = if (storedDate == date) p.safeInt(KEY_CUPS, 0) else 0
        if (storedDate != date) {
            p.edit().putString(KEY_DATE, date).putInt(KEY_CUPS, 0).apply()
        }
        return WaterIntakeState(
            cups = cups.coerceAtLeast(0),
            goal = p.safeInt(KEY_GOAL, 8).coerceIn(1, 20),
            reminderEnabled = p.safeBoolean(KEY_REMINDER, false),
        )
    }

    fun saveCups(context: Context, cups: Int) {
        prefs(context).edit()
            .putString(KEY_DATE, today())
            .putInt(KEY_CUPS, cups.coerceAtLeast(0))
            .apply()
    }

    fun saveGoal(context: Context, goal: Int) {
        prefs(context).edit().putInt(KEY_GOAL, goal.coerceIn(1, 20)).apply()
    }

    fun setReminder(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_REMINDER, enabled).apply()
        if (enabled) schedule(context) else cancel(context)
    }

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<WaterReminderWorker>(2, TimeUnit.HOURS)
            .setInitialDelay(2, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }
}
