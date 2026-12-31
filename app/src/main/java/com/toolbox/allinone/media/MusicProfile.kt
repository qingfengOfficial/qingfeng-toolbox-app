package com.toolbox.allinone.media

import android.net.Uri
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

/**
 * R106 听歌画像（music_profile_*）。
 *
 * 只读聚合本机 Room preview_usage 的 media 播放会话（由页面转为 MusicReportSession），
 * 不联网、不接入参考账户体系；登录与云同步字段保留文案但不伪造登录态。
 */
data class MusicProfileRank(
    val name: String,
    val plays: Int,
)

data class MusicProfileBucket(
    val label: String,
    val count: Int,
    val ratio: Float,
)

data class MusicPortrait(
    val hasData: Boolean = false,
    val activeDays: Int = 0,
    val longestStreak: Int = 0,
    val plays: Int = 0,
    val minutes: Int = 0,
    val completionRate: Int = 0,
    val skipRate: Int = 0,
    val peakHour: Int? = null,
    val weekdayBuckets: List<MusicProfileBucket> = emptyList(),
    val sourceBuckets: List<MusicProfileBucket> = emptyList(),
    val topArtists: List<MusicProfileRank> = emptyList(),
    val topTracks: List<MusicProfileRank> = emptyList(),
)

object MusicProfileRules {
    private val DAY_KEY_FORMAT = DateTimeFormatter.ofPattern("uuuuMMdd", Locale.ROOT)
    private val WEEKDAYS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun formatDays(days: Int): String = if (days >= 365) {
        MusicProfileText.DAYS_YEAR
    } else {
        String.format(Locale.ROOT, MusicProfileText.DAYS, days.coerceAtLeast(0))
    }

    fun formatMinutes(minutes: Int): String =
        String.format(Locale.ROOT, MusicProfileText.MINUTES_VALUE, minutes.coerceAtLeast(0).toString())

    fun formatPlays(plays: Int): String =
        String.format(Locale.ROOT, MusicProfileText.PLAYS_VALUE, plays.coerceAtLeast(0).toString())

    fun formatPeak(hour: Int?): String? =
        hour?.let { String.format(Locale.ROOT, MusicProfileText.PEAK, it.coerceIn(0, 23)) }

    fun sourceLabel(uri: String): String {
        val value = uri.trim()
        return when {
            value.startsWith("content://") || value.startsWith("file://") -> "本机"
            value.startsWith("http://") || value.startsWith("https://") -> {
                runCatching { Uri.parse(value).host }.getOrNull()
                    ?.removePrefix("www.")
                    ?.takeIf { it.isNotBlank() }
                    ?: "在线"
            }
            value.isBlank() -> "其他"
            else -> "其他"
        }
    }

    fun build(sessions: List<MusicReportSession>, nowMs: Long = System.currentTimeMillis()): MusicPortrait {
        if (sessions.isEmpty()) return MusicPortrait()
        val dayFormat = SimpleDateFormat("yyyyMMdd", Locale.ROOT)
        val hourFormat = SimpleDateFormat("H", Locale.ROOT)
        val weekdayFormat = SimpleDateFormat("u", Locale.ROOT)
        val activeDayKeys = linkedSetOf<String>()
        val hourCounts = mutableMapOf<Int, Int>()
        val weekdayCounts = IntArray(7)
        val sourceCounts = linkedMapOf<String, Int>()
        val artistCounts = linkedMapOf<String, Int>()
        val artistNames = linkedMapOf<String, String>()
        val trackCounts = linkedMapOf<String, Int>()
        val trackNames = linkedMapOf<String, String>()
        var totalDurationMs = 0L
        var completedCount = 0

        sessions.forEach { session ->
            val startedAt = session.startedAt.coerceAtLeast(0L)
            val date = Date(startedAt)
            activeDayKeys += dayFormat.format(date)
            hourFormat.format(date).toIntOrNull()?.coerceIn(0, 23)?.let { hour ->
                hourCounts[hour] = (hourCounts[hour] ?: 0) + 1
            }
            weekdayFormat.format(date).toIntOrNull()?.let { weekday ->
                val index = (weekday - 1).coerceIn(0, 6)
                weekdayCounts[index] += 1
            }
            val source = sourceLabel(session.uri)
            sourceCounts[source] = (sourceCounts[source] ?: 0) + 1
            totalDurationMs += session.durationMs.coerceAtLeast(0L)
            if (session.completed) completedCount += 1

            val artist = session.artist.trim()
            if (artist.isNotBlank() && artist != "未知歌手" && artist != "未知艺术家") {
                val key = normalizeDailyName(artist)
                artistNames.putIfAbsent(key, artist)
                artistCounts[key] = (artistCounts[key] ?: 0) + 1
            }
            val title = session.title.trim().ifBlank { "未命名" }
            val trackKey = normalizeDailyName(title) + "|" + normalizeDailyName(artist)
            trackNames.putIfAbsent(trackKey, title)
            trackCounts[trackKey] = (trackCounts[trackKey] ?: 0) + 1
        }

        val sortedDays = activeDayKeys.sorted()
        var longestStreak = if (sortedDays.isEmpty()) 0 else 1
        var currentStreak = 1
        for (i in 1 until sortedDays.size) {
            val prev = runCatching { LocalDate.parse(sortedDays[i - 1], DAY_KEY_FORMAT) }.getOrNull()
            val curr = runCatching { LocalDate.parse(sortedDays[i], DAY_KEY_FORMAT) }.getOrNull()
            val consecutive = prev != null && curr != null && ChronoUnit.DAYS.between(prev, curr) == 1L
            if (consecutive) {
                currentStreak += 1
                longestStreak = maxOf(longestStreak, currentStreak)
            } else {
                currentStreak = 1
            }
        }

        val total = sessions.size
        val peakHour = hourCounts.entries
            .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
            .firstOrNull()?.key
        val weekdayTotal = weekdayCounts.sum().coerceAtLeast(1)
        val weekdayBuckets = WEEKDAYS.mapIndexed { index, label ->
            val count = weekdayCounts[index]
            MusicProfileBucket(label, count, count.toFloat() / weekdayTotal.toFloat())
        }
        val sourceTotal = sourceCounts.values.sum().coerceAtLeast(1)
        val sourceBuckets = sourceCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { MusicProfileBucket(it.key, it.value, it.value.toFloat() / sourceTotal.toFloat()) }
        val topArtists = artistCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { artistNames[it.key].orEmpty() })
            .take(5)
            .map { MusicProfileRank(artistNames[it.key].orEmpty(), it.value) }
        val topTracks = trackCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { trackNames[it.key].orEmpty() })
            .take(5)
            .map { MusicProfileRank(trackNames[it.key].orEmpty(), it.value) }

        return MusicPortrait(
            hasData = total > 0,
            activeDays = activeDayKeys.size,
            longestStreak = longestStreak,
            plays = total,
            minutes = (totalDurationMs / 60_000L).toInt(),
            completionRate = (completedCount * 100 / total),
            skipRate = ((total - completedCount) * 100 / total),
            peakHour = peakHour,
            weekdayBuckets = weekdayBuckets,
            sourceBuckets = sourceBuckets,
            topArtists = topArtists,
            topTracks = topTracks,
        )
    }
}