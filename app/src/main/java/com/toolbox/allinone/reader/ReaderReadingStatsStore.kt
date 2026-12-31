package com.toolbox.allinone.reader

import android.content.Context
import com.toolbox.allinone.core.storage.safeInt
import com.toolbox.allinone.core.storage.safeString
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

/**
 * 按自然日累计的阅读时长。
 *
 * R62 起除“今日秒数”外，还保存最近 120 天的每日历史（纯文本 `yyyy-MM-dd=seconds|...`，
 * 兼容旧版仅保存 KEY_DAY/KEY_SECONDS 的数据），供阅读中心展示 7 日柱状图、连续阅读天数与累计时长。
 */
object ReaderReadingStatsStore {
    private const val PREFS = "toolbox_prefs"
    private const val KEY_DAY = "reader_stats_day"
    private const val KEY_SECONDS = "reader_stats_seconds"
    private const val KEY_HISTORY = "reader_stats_history"
    private const val KEY_GOAL_MINUTES = "reader_goal_minutes"
    private const val MAX_HISTORY_DAYS = 120
    const val DEFAULT_GOAL_MINUTES = 30

    data class DailyReading(val date: LocalDate, val seconds: Int)

    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** 纯文本编码，便于在不依赖 org.json 的 JVM 单测中验证。 */
    fun encodeHistory(history: Map<String, Int>): String =
        history.entries
            .filter { (day, seconds) -> day.matches(DAY_PATTERN) && seconds > 0 }
            .sortedBy { it.key }
            .takeLast(MAX_HISTORY_DAYS)
            .joinToString("|") { (day, seconds) -> "$day=$seconds" }

    fun decodeHistory(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return buildMap {
            raw.split('|').forEach { entry ->
                val index = entry.indexOf('=')
                if (index <= 0 || index == entry.lastIndex) return@forEach
                val day = entry.substring(0, index).trim()
                val seconds = entry.substring(index + 1).trim().toIntOrNull() ?: return@forEach
                if (day.matches(DAY_PATTERN) && seconds > 0) put(day, seconds)
            }
        }.entries.sortedBy { it.key }.takeLast(MAX_HISTORY_DAYS).associate { it.key to it.value }
    }

    /** 读取历史并按今日 legacy 两键补齐（旧版本只写 KEY_DAY/KEY_SECONDS）。 */
    fun history(context: Context): Map<String, Int> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val decoded = decodeHistory(prefs.safeString(KEY_HISTORY, null)).toMutableMap()
        val legacyDay = prefs.safeString(KEY_DAY, null)
        val legacySeconds = prefs.safeInt(KEY_SECONDS, 0)
        if (!legacyDay.isNullOrBlank() && legacyDay.matches(DAY_PATTERN) && legacySeconds > 0) {
            decoded[legacyDay] = maxOf(decoded[legacyDay] ?: 0, legacySeconds)
        }
        return decoded
    }

    @Synchronized
    fun todaySeconds(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val day = today()
        if (prefs.safeString(KEY_DAY, null) == day) {
            return prefs.safeInt(KEY_SECONDS, 0).coerceAtLeast(0)
        }
        return history(context)[day] ?: 0
    }

    fun goalMinutes(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .safeInt(KEY_GOAL_MINUTES, DEFAULT_GOAL_MINUTES)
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
        val decoded = decodeHistory(prefs.safeString(KEY_HISTORY, null)).toMutableMap()
        val legacySameDay = prefs.safeString(KEY_DAY, null) == day
        val legacySeconds = if (legacySameDay) prefs.safeInt(KEY_SECONDS, 0) else 0
        val base = maxOf(decoded[day] ?: 0, legacySeconds)
        val next = (base + seconds).coerceAtLeast(0)
        decoded[day] = next
        val trimmed = decoded.entries.sortedBy { it.key }.takeLast(MAX_HISTORY_DAYS).associate { it.key to it.value }
        prefs.edit()
            .putString(KEY_DAY, day)
            .putInt(KEY_SECONDS, next)
            .putString(KEY_HISTORY, encodeHistory(trimmed))
            .apply()
    }

    /** 最近 [days] 天（含今天，按日期升序）的每日阅读秒数；缺失日期补 0。 */
    fun dailySeries(
        history: Map<String, Int>,
        today: LocalDate = LocalDate.now(),
        days: Int = 7,
    ): List<DailyReading> {
        val safeDays = days.coerceIn(1, MAX_HISTORY_DAYS)
        return (safeDays - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            DailyReading(date, (history[date.toString()] ?: 0).coerceAtLeast(0))
        }
    }

    /**
     * 连续阅读天数：从今天往前数；今天尚未阅读时从昨天起算，避免早上打开阅读中心显示清零。
     * 只统计秒数 > 0 的日期。
     */
    fun streakDays(history: Map<String, Int>, today: LocalDate = LocalDate.now()): Int {
        var cursor = today
        if ((history[cursor.toString()] ?: 0) <= 0) cursor = cursor.minusDays(1)
        var streak = 0
        while (streak < 3650) {
            val seconds = history[cursor.toString()] ?: 0
            if (seconds <= 0) break
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * R65：历史最长连续阅读天数（只统计本地历史中的有效日期与秒数 > 0 的日期）。
     * 不要求连续到今天，用于和当前连续天数一起展示。
     */
    fun longestStreak(history: Map<String, Int>): Int {
        val days = history.entries.mapNotNull { (key, value) ->
            if (value <= 0 || !DAY_PATTERN.matches(key)) return@mapNotNull null
            runCatching { LocalDate.parse(key) }.getOrNull()
        }.distinct().sorted()
        if (days.isEmpty()) return 0
        var best = 1
        var run = 1
        for (i in 1 until days.size) {
            run = if (days[i] == days[i - 1].plusDays(1)) run + 1 else 1
            if (run > best) best = run
        }
        return best
    }

    fun totalSeconds(history: Map<String, Int>): Int =
        history.values.sumOf { it.coerceAtLeast(0) }

    private val DAY_PATTERN = Regex("\\d{4}-\\d{2}-\\d{2}")
}