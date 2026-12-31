package com.toolbox.allinone.media

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs

/**
 * 听歌报告文案。除分享图脚注按本项目规则改为清风自身署名外，
 * 其余标签与模板逐字对应本地解包的参考资源，占位符保持原始写法。
 */
object MusicReportText {
    const val TITLE = "听歌报告"
    const val ACTIVE_DAYS = "活跃天数"
    const val ARTISTS = "歌手"
    const val CHANGE_DOWN = "比上期少 %1\$s"
    const val CHANGE_FLAT = "与上期持平"
    const val CHANGE_UP = "比上期多 %1\$s"
    const val DISCOVERIES = "新认识的歌手"
    const val EMPTY = "这段时间没有听歌记录"
    const val FIRST_TRACK = "第一首"
    const val HOURS = "时段分布"
    const val LATEST_NIGHT = "最晚的一次"
    const val MINUTES = "听歌时长"
    const val MINUTES_UNIT = "分钟"
    const val MONTH = "月"
    const val MONTHS = "月份分布"
    const val MOST_REPEATED = "单曲循环"
    const val NEW_ARTISTS = "新歌手"
    const val NEW_TRACKS = "新歌"
    const val NEWER = "下一期"
    const val OLDER = "上一期"
    const val PEAK_DAY = "听得最多的一天"
    const val PLAYS = "播放次数"
    const val REPEAT_VALUE = "%1\$s %2\$s 次"
    const val SHARE = "分享报告"
    const val SHARE_FAILED = "生成图片失败"
    const val SHARE_FOOTER = "清风工具箱 · 听歌报告"
    const val SIGNED_OUT_LOCAL_NOTE = "本机播放会话 · 无需登录"
    const val TOP_ARTISTS = "最常听的歌手"
    const val TOP_TRACKS = "最常听的歌曲"
    const val TRACKS = "歌曲"
    const val WEEK = "周"
    const val WEEKDAYS = "星期分布"
    const val YEAR = "年"
    const val UNKNOWN_ARTIST = "未知歌手"
    const val UNKNOWN_TRACK = "未知歌曲"
    const val SHARE_READY = "已生成分享图片"
    const val SHARE_HINT = "仅在本机生成分享图片，不上传任何数据"
    const val PRIVACY_NOTE = "仅统计本机播放会话；清除最近播放不会删除报告统计"
    const val REFRESH = "刷新听歌报告"
}

enum class MusicReportPeriod(val label: String, val rangeNoun: String) {
    WEEK("周", "周度"),
    MONTH("月", "月度"),
    YEAR("年", "年度"),
}

data class MusicReportSession(
    val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val startedAt: Long,
    val endedAt: Long,
    val completed: Boolean,
)

data class MusicReportRange(
    val period: MusicReportPeriod,
    val offset: Int,
    val startMs: Long,
    val endMs: Long,
    val label: String,
)

data class MusicReportRank(
    val key: String,
    val name: String,
    val subtitle: String,
    val plays: Int,
    val durationMs: Long,
)

data class MusicReportBucket(
    val label: String,
    val plays: Int,
    val durationMs: Long,
    val ratio: Float,
)

data class MusicReportDay(
    val date: LocalDate,
    val label: String,
    val plays: Int,
    val durationMs: Long,
)

data class MusicReport(
    val period: MusicReportPeriod,
    val range: MusicReportRange,
    val previousRange: MusicReportRange,
    val hasData: Boolean,
    val plays: Int,
    val previousPlays: Int,
    val totalDurationMs: Long,
    val minutes: Long,
    val activeDays: Int,
    val trackCount: Int,
    val artistCount: Int,
    val newTrackCount: Int,
    val newArtistCount: Int,
    val discoveries: List<String>,
    val topTracks: List<MusicReportRank>,
    val topArtists: List<MusicReportRank>,
    val firstTrack: MusicReportRank?,
    val peakDay: MusicReportDay?,
    val latestNightText: String,
    val mostRepeated: MusicReportRank?,
    val repeatText: String,
    val hourBuckets: List<MusicReportBucket>,
    val weekdayBuckets: List<MusicReportBucket>,
    val monthBuckets: List<MusicReportBucket>,
    val changeKind: String,
    val changeText: String,
)

object MusicReportRanges {
    const val MIN_OFFSET = -600
    const val MAX_OFFSET = 0

    fun clampOffset(offset: Int): Int = offset.coerceIn(MIN_OFFSET, MAX_OFFSET)

    fun rangeFor(
        period: MusicReportPeriod,
        anchorMs: Long,
        offset: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): MusicReportRange {
        val safeOffset = clampOffset(offset)
        val anchorDate = Instant.ofEpochMilli(anchorMs).atZone(zone).toLocalDate()
        val startDate: LocalDate
        val endExclusive: LocalDate
        val label: String
        when (period) {
            MusicReportPeriod.WEEK -> {
                val weekStart = anchorDate
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .plusWeeks(safeOffset.toLong())
                val weekEnd = weekStart.plusDays(6L)
                startDate = weekStart
                endExclusive = weekStart.plusWeeks(1L)
                label = if (weekStart.year == weekEnd.year) {
                    "${weekStart.year}年${weekStart.monthValue}月${weekStart.dayOfMonth}日 - ${weekEnd.monthValue}月${weekEnd.dayOfMonth}日"
                } else {
                    "${weekStart.year}年${weekStart.monthValue}月${weekStart.dayOfMonth}日 - ${weekEnd.year}年${weekEnd.monthValue}月${weekEnd.dayOfMonth}日"
                }
            }
            MusicReportPeriod.MONTH -> {
                val monthStart = anchorDate.withDayOfMonth(1).plusMonths(safeOffset.toLong())
                startDate = monthStart
                endExclusive = monthStart.plusMonths(1L)
                label = "${monthStart.year}年${monthStart.monthValue}月"
            }
            MusicReportPeriod.YEAR -> {
                val yearStart = LocalDate.of(anchorDate.year, 1, 1).plusYears(safeOffset.toLong())
                startDate = yearStart
                endExclusive = yearStart.plusYears(1L)
                label = "${yearStart.year}年"
            }
        }
        val startMs = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()
        return MusicReportRange(
            period = period,
            offset = safeOffset,
            startMs = startMs,
            endMs = endMs,
            label = label,
        )
    }
}

object MusicReportBuilder {
    private const val MAX_TOP_ITEMS = 5
    private const val MAX_DISCOVERY_ITEMS = 12
    private val HOUR_LABELS = listOf("0-4时", "4-8时", "8-12时", "12-16时", "16-20时", "20-24时")
    private val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

    fun build(
        period: MusicReportPeriod,
        anchorMs: Long,
        offset: Int,
        sessions: List<MusicReportSession>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): MusicReport {
        val range = MusicReportRanges.rangeFor(period, anchorMs, offset, zone)
        val previousRange = MusicReportRanges.rangeFor(period, anchorMs, range.offset - 1, zone)
        val sorted = sessions.sortedWith(
            compareBy<MusicReportSession> { it.startedAt }.thenBy { it.endedAt }
        )
        val inRange = sorted.filter { it.startedAt >= range.startMs && it.startedAt < range.endMs }
        val previous = sorted.filter {
            it.startedAt >= previousRange.startMs && it.startedAt < previousRange.endMs
        }
        val plays = inRange.size
        val totalDurationMs = inRange.sumOf { it.durationMs.coerceAtLeast(0L) }
        val minutes = minutesCeil(totalDurationMs)

        val groupedTracks = inRange.groupBy { trackKey(it) }
        val trackRanks = groupedTracks.map { (key, items) ->
            val first = items.minByOrNull { it.startedAt }
            MusicReportRank(
                key = key,
                name = displayTitle(first?.title.orEmpty()),
                subtitle = displayArtist(first?.artist.orEmpty()),
                plays = items.size,
                durationMs = items.sumOf { it.durationMs.coerceAtLeast(0L) },
            )
        }
        val sortedTracks = trackRanks.sortedWith(
            compareByDescending<MusicReportRank> { it.plays }
                .thenByDescending { it.durationMs }
                .thenBy { it.name }
        )
        val topTracks = sortedTracks.take(MAX_TOP_ITEMS)

        val artistItems = inRange.filter { it.artist.isNotBlank() }
        val artistRanks = artistItems.groupBy { normalizeName(it.artist) }.map { (key, items) ->
            val distinctTracks = items.map { trackKey(it) }.distinct().size
            MusicReportRank(
                key = key,
                name = items.first().artist.trim(),
                subtitle = "$distinctTracks 首歌曲",
                plays = items.size,
                durationMs = items.sumOf { it.durationMs.coerceAtLeast(0L) },
            )
        }
        val topArtists = artistRanks.sortedWith(
            compareByDescending<MusicReportRank> { it.plays }
                .thenByDescending { it.durationMs }
                .thenBy { it.name }
        ).take(MAX_TOP_ITEMS)

        val dayMap = inRange.groupBy { localDate(it.startedAt, zone) }
        val activeDays = dayMap.size
        val peakDay = dayMap.map { (date, items) ->
            MusicReportDay(
                date = date,
                label = "${date.monthValue}月${date.dayOfMonth}日",
                plays = items.size,
                durationMs = items.sumOf { it.durationMs.coerceAtLeast(0L) },
            )
        }.sortedWith(
            compareByDescending<MusicReportDay> { it.durationMs }
                .thenByDescending { it.plays }
                .thenBy { it.date.toString() }
        ).firstOrNull()

        val latestNightMinutes = inRange.maxOfOrNull { session ->
            val local = Instant.ofEpochMilli(session.startedAt).atZone(zone)
            local.hour * 60 + local.minute
        }
        val latestNightText = if (latestNightMinutes == null) {
            "--:--"
        } else {
            String.format(Locale.ROOT, "%02d:%02d", latestNightMinutes / 60, latestNightMinutes % 60)
        }

        val firstSession = inRange.minByOrNull { it.startedAt }
        val firstTrack = firstSession?.let {
            MusicReportRank(
                key = trackKey(it),
                name = displayTitle(it.title),
                subtitle = displayArtist(it.artist),
                plays = groupedTracks[trackKey(it)]?.size ?: 1,
                durationMs = it.durationMs.coerceAtLeast(0L),
            )
        }

        val mostRepeated = sortedTracks.firstOrNull()
        val repeatText = if (mostRepeated == null) {
            "--"
        } else {
            String.format(
                Locale.ROOT,
                MusicReportText.REPEAT_VALUE,
                "《${mostRepeated.name}》",
                mostRepeated.plays.toString(),
            )
        }

        val upToEnd = sorted.filter { it.startedAt < range.endMs }
        val trackFirstSeen = HashMap<String, Long>()
        val artistFirstSeen = HashMap<String, Long>()
        val artistDisplay = HashMap<String, String>()
        for (session in upToEnd) {
            val key = trackKey(session)
            val oldTrack = trackFirstSeen[key]
            if (oldTrack == null || session.startedAt < oldTrack) {
                trackFirstSeen[key] = session.startedAt
            }
            val artistKey = normalizeName(session.artist)
            if (artistKey.isNotEmpty()) {
                val oldArtist = artistFirstSeen[artistKey]
                if (oldArtist == null || session.startedAt < oldArtist) {
                    artistFirstSeen[artistKey] = session.startedAt
                }
                if (!artistDisplay.containsKey(artistKey)) {
                    artistDisplay[artistKey] = session.artist.trim()
                }
            }
        }
        val newTrackCount = trackFirstSeen.values.count { it >= range.startMs && it < range.endMs }
        val newArtistKeys = artistFirstSeen
            .filterValues { it >= range.startMs && it < range.endMs }
            .entries
            .sortedWith(compareBy<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .mapNotNull { artistDisplay[it.key] }
        val newArtistCount = newArtistKeys.size
        val discoveries = newArtistKeys.take(MAX_DISCOVERY_ITEMS)

        val hourBuckets = buildBuckets(
            sessions = inRange,
            totalDurationMs = totalDurationMs,
            count = 6,
            indexOf = { session -> Instant.ofEpochMilli(session.startedAt).atZone(zone).hour / 4 },
            labelOf = { index -> HOUR_LABELS[index.coerceIn(0, HOUR_LABELS.lastIndex)] },
        )
        val weekdayBuckets = buildBuckets(
            sessions = inRange,
            totalDurationMs = totalDurationMs,
            count = 7,
            indexOf = { session ->
                Instant.ofEpochMilli(session.startedAt).atZone(zone).dayOfWeek.value - 1
            },
            labelOf = { index -> WEEKDAY_LABELS[index.coerceIn(0, WEEKDAY_LABELS.lastIndex)] },
        )
        val monthBuckets = buildBuckets(
            sessions = inRange,
            totalDurationMs = totalDurationMs,
            count = 12,
            indexOf = { session ->
                Instant.ofEpochMilli(session.startedAt).atZone(zone).monthValue - 1
            },
            labelOf = { index -> "${index + 1}月" },
        )

        val previousPlays = previous.size
        val delta = plays - previousPlays
        val changeKind = when {
            delta > 0 -> "up"
            delta < 0 -> "down"
            else -> "flat"
        }
        val changeText = when {
            delta > 0 -> String.format(Locale.ROOT, MusicReportText.CHANGE_UP, "$delta 次")
            delta < 0 -> String.format(Locale.ROOT, MusicReportText.CHANGE_DOWN, "${abs(delta)} 次")
            else -> MusicReportText.CHANGE_FLAT
        }

        return MusicReport(
            period = period,
            range = range,
            previousRange = previousRange,
            hasData = inRange.isNotEmpty(),
            plays = plays,
            previousPlays = previousPlays,
            totalDurationMs = totalDurationMs,
            minutes = minutes,
            activeDays = activeDays,
            trackCount = groupedTracks.size,
            artistCount = artistRanks.size,
            newTrackCount = newTrackCount,
            newArtistCount = newArtistCount,
            discoveries = discoveries,
            topTracks = topTracks,
            topArtists = topArtists,
            firstTrack = firstTrack,
            peakDay = peakDay,
            latestNightText = latestNightText,
            mostRepeated = mostRepeated,
            repeatText = repeatText,
            hourBuckets = hourBuckets,
            weekdayBuckets = weekdayBuckets,
            monthBuckets = monthBuckets,
            changeKind = changeKind,
            changeText = changeText,
        )
    }

    private fun buildBuckets(
        sessions: List<MusicReportSession>,
        totalDurationMs: Long,
        count: Int,
        indexOf: (MusicReportSession) -> Int,
        labelOf: (Int) -> String,
    ): List<MusicReportBucket> {
        val durations = LongArray(count)
        val plays = IntArray(count)
        for (session in sessions) {
            val index = indexOf(session).coerceIn(0, count - 1)
            durations[index] += session.durationMs.coerceAtLeast(0L)
            plays[index] += 1
        }
        return (0 until count).map { index ->
            MusicReportBucket(
                label = labelOf(index),
                plays = plays[index],
                durationMs = durations[index],
                ratio = if (totalDurationMs > 0L) durations[index].toFloat() / totalDurationMs.toFloat() else 0f,
            )
        }
    }

    fun minutesCeil(durationMs: Long): Long =
        if (durationMs <= 0L) 0L else (durationMs + 59_999L) / 60_000L

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0 分钟"
        val minutes = minutesCeil(durationMs)
        return if (minutes >= 60L) {
            "${minutes / 60L} 小时 ${minutes % 60L} 分钟"
        } else {
            "$minutes 分钟"
        }
    }

    fun trackKey(session: MusicReportSession): String =
        if (session.uri.isNotBlank()) {
            "uri:${session.uri}"
        } else {
            "song:${normalizeName(session.title)}|${normalizeName(session.artist)}"
        }

    private fun normalizeName(value: String): String = value.trim().lowercase(Locale.ROOT)

    private fun displayTitle(value: String): String = value.trim().ifBlank { MusicReportText.UNKNOWN_TRACK }

    private fun displayArtist(value: String): String = value.trim().ifBlank { MusicReportText.UNKNOWN_ARTIST }

    private fun localDate(timestampMs: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()
}