package com.toolbox.allinone.reader

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 按自然日累计的阅读时长。只保存一个“今天”的计数，跨天自动归零。
 */
object ReaderReadingStatsStore {
    private const val PREFS = "toolbox_prefs"
    private const val KEY_DAY = "reader_stats_day"
    private const val KEY_SECONDS = "reader_stats_seconds"
    private const val KEY_GOAL_MINUTES = "reader_goal_minutes"
    const val DEFAULT_GOAL_MINUTES = 30

    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    @Synchronized
    fun todaySeconds(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_DAY, null) != today()) return 0
        return prefs.getInt(KEY_SECONDS, 0).coerceAtLeast(0)
    }

    fun goalMinutes(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_GOAL_MINUTES, DEFAULT_GOAL_MINUTES)
            .coerceIn(5, 240)

    fun setGoalMinutes(context: Context, minutes: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_GOAL_MINUTES, minutes.coerceIn(5, 240))
            .apply()
    }

    @Synchronized
    fun addSeconds(context: Context, seconds: Int) {
        if (seconds <= 0) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val day = today()
        val base = if (prefs.getString(KEY_DAY, null) == day) prefs.getInt(KEY_SECONDS, 0) else 0
        prefs.edit()
            .putString(KEY_DAY, day)
            .putInt(KEY_SECONDS, (base + seconds).coerceAtLeast(0))
            .apply()
    }
}
