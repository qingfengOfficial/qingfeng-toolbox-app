package com.toolbox.allinone.core.log

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogAnalyzerTest {

    private var id = 0L

    private fun e(level: LogLevel, tag: String, msg: String) = LogEntry(
        id = ++id,
        timeMillis = 1_700_000_000_000L + id,
        level = level,
        tag = tag,
        message = msg,
        throwable = null,
        threadName = "main",
        source = if (level == LogLevel.F) "crash" else "app"
    )

    @Test
    fun countsByLevelAndTracksLastError() {
        val summary = LogAnalyzer.summarize(
            listOf(
                e(LogLevel.I, "Reader", "open"),
                e(LogLevel.W, "Reader", "slow"),
                e(LogLevel.E, "LocalSend", "upload failed"),
                e(LogLevel.E, "Reader", "decode failed")
            )
        )
        assertEquals(4, summary.total)
        assertEquals(1, summary.byLevel[LogLevel.W])
        assertEquals(2, summary.errorCount)
        assertEquals("decode failed", summary.lastError?.message)
    }

    @Test
    fun topTagsSortedByFrequency() {
        val summary = LogAnalyzer.summarize(
            listOf(
                e(LogLevel.I, "A", "1"),
                e(LogLevel.I, "B", "1"),
                e(LogLevel.I, "B", "2"),
                e(LogLevel.I, "C", "1"),
                e(LogLevel.I, "B", "3")
            ),
            topTags = 2
        )
        assertEquals(listOf("B" to 3, "A" to 1), summary.topTags)
    }

    @Test
    fun repeatedErrorsDetectedOnlyAboveThreshold() {
        val entries = ArrayList<LogEntry>()
        repeat(3) { entries.add(e(LogLevel.E, "Net", "timeout")) }
        entries.add(e(LogLevel.E, "Net", "dns"))
        val summary = LogAnalyzer.summarize(entries, minRepeat = 3)
        assertEquals(1, summary.repeatedErrors.size)
        assertTrue(summary.repeatedErrors.first().first.contains("timeout"))
        assertTrue(summary.repeatedErrors.first().second == 3)
    }

    @Test
    fun emptySampleIsSafe() {
        val summary = LogAnalyzer.summarize(emptyList())
        assertEquals(0, summary.total)
        assertEquals(null, summary.lastError)
        assertTrue(summary.toText().contains("样本 0 条"))
    }
}