package com.toolbox.allinone.reader

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderReadingStatsTest {

    @Test
    fun historyCodecRoundTripsAndDropsInvalidEntries() {
        val raw = "2026-12-19=120|bad|2026-12-20=0|2026-12-20=abc|2026-12-21=300|2026-12-21=90"
        val decoded = ReaderReadingStatsStore.decodeHistory(raw)
        assertEquals(mapOf("2026-12-19" to 120, "2026-12-21" to 90), decoded)
        val encoded = ReaderReadingStatsStore.encodeHistory(decoded)
        assertEquals("2026-12-19=120|2026-12-21=90", encoded)
        assertEquals(decoded, ReaderReadingStatsStore.decodeHistory(encoded))
        assertTrue(ReaderReadingStatsStore.decodeHistory(null).isEmpty())
    }

    @Test
    fun historyCodecKeepsMostRecent120Days() {
        val base = LocalDate.of(2026, 1, 1)
        val map = (0 until 150).associate { offset ->
            base.plusDays(offset.toLong()).toString() to (offset + 1) * 60
        }
        val decoded = ReaderReadingStatsStore.decodeHistory(ReaderReadingStatsStore.encodeHistory(map))
        assertEquals(120, decoded.size)
        assertTrue(decoded.containsKey(base.plusDays(149).toString()))
        assertTrue(!decoded.containsKey(base.toString()))
    }

    @Test
    fun sevenDaySeriesFillsMissingDaysInAscendingOrder() {
        val today = LocalDate.of(2026, 12, 21)
        val history = mapOf(
            "2026-12-15" to 300,
            "2026-12-18" to 600,
            "2026-12-21" to 240,
        )
        val series = ReaderReadingStatsStore.dailySeries(history, today, 7)
        assertEquals(7, series.size)
        assertEquals(today.minusDays(6), series.first().date)
        assertEquals(today, series.last().date)
        assertEquals(listOf(300, 0, 0, 600, 0, 0, 240), series.map { it.seconds })
    }

    @Test
    fun streakCountsFromTodayWhenReadAndFromYesterdayWhenTodayEmpty() {
        val today = LocalDate.of(2026, 12, 21)
        val history = mapOf(
            "2026-12-18" to 60,
            "2026-12-19" to 120,
            "2026-12-20" to 180,
            "2026-12-21" to 240,
        )
        assertEquals(4, ReaderReadingStatsStore.streakDays(history, today))
        assertEquals(3, ReaderReadingStatsStore.streakDays(history - "2026-12-21", today))
        assertEquals(0, ReaderReadingStatsStore.streakDays(mapOf("2026-12-18" to 60), today))
        assertEquals(1, ReaderReadingStatsStore.streakDays(mapOf("2026-12-20" to 5, "2026-12-21" to 0), today))
    }

    @Test
    fun longestStreakFindsBestHistoricalRunAndIgnoresEmptyDays() {
        val history = mapOf(
            "2026-12-01" to 60,
            "2026-12-02" to 120,
            "2026-12-03" to 180,
            "bad-date" to 99,
            "2026-12-05" to 240,
            "2026-12-06" to 0,
            "2026-12-07" to 300,
            "2026-12-08" to 300,
            "2026-12-09" to 300,
            "2026-12-10" to 300,
        )
        assertEquals(4, ReaderReadingStatsStore.longestStreak(history))
        assertEquals(0, ReaderReadingStatsStore.longestStreak(emptyMap()))
        assertEquals(1, ReaderReadingStatsStore.longestStreak(mapOf("2026-12-07" to 5)))
    }

    @Test
    fun totalSecondsSumsAllHistory() {
        assertEquals(1230, ReaderReadingStatsStore.totalSeconds(mapOf("a" to 300, "b" to 600, "c" to 330, "d" to -5)))
    }

    @Test
    fun autoTurnPreferenceAcceptsOnlyCuratedIntervals() {
        assertEquals(0, ReaderPreferences().normalizedAutoTurnSeconds)
        listOf(5, 10, 15, 30).forEach { seconds ->
            assertEquals(seconds, ReaderPreferences(autoTurnSeconds = seconds).normalizedAutoTurnSeconds)
        }
        listOf(-1, 1, 7, 20, 60, 300).forEach { seconds ->
            assertEquals(0, ReaderPreferences(autoTurnSeconds = seconds).normalizedAutoTurnSeconds)
        }
    }

    @Test
    fun layoutPresetAppliesAndMatchesRoundTrip() {
        val base = ReaderPreferences()
        ReaderLayoutPreset.entries.forEach { preset ->
            val applied = preset.applyTo(base)
            assertTrue("${preset.label} 应用后应匹配", preset.matches(applied))
            assertEquals(preset.fontSizeSp, applied.fontSizeSp, 0.001f)
            assertEquals(preset.lineSpacing, applied.lineSpacing, 0.001f)
            assertEquals(preset.horizontalMarginDp, applied.horizontalMarginDp, 0.001f)
        }
        assertEquals(1, ReaderLayoutPreset.entries.count { it.matches(base) })
    }
}