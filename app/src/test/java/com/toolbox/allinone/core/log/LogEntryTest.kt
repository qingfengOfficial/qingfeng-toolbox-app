package com.toolbox.allinone.core.log

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogEntryTest {

    private fun entry(
        level: LogLevel = LogLevel.I,
        tag: String = "Reader",
        message: String = "open book",
        throwable: Throwable? = null
    ) = LogEntry(
        id = 1L,
        timeMillis = 1_700_000_000_000L,
        level = level,
        tag = tag,
        message = message,
        throwable = throwable,
        threadName = "main",
        source = "app"
    )

    @Test
    fun fileLineCarriesLevelTagThreadAndMessage() {
        val line = entry().toFileLine()
        assertTrue(line.contains(" I/Reader "))
        assertTrue(line.contains("[main]"))
        assertTrue(line.contains("open book"))
        assertTrue(line.endsWith("\n"))
    }

    @Test
    fun fileLineIncludesStackTraceWhenThrowablePresent() {
        val line = entry(level = LogLevel.E, throwable = IllegalStateException("boom")).toFileLine()
        assertTrue(line.contains("IllegalStateException: boom"))
        assertTrue(line.lines().size > 2)
    }

    @Test
    fun stackTraceIsNullWithoutThrowable() {
        assertEquals(null, entry().stackTrace)
        assertNotNull(entry(throwable = RuntimeException("x")).stackTrace)
    }

    @Test
    fun matchesSearchesMessageTagAndStack() {
        val e = entry(tag = "LocalSend", message = "upload 3 files", throwable = IllegalStateException("disk full"))
        assertTrue(e.matches("upload"))
        assertTrue(e.matches("localsend"))
        assertTrue(e.matches("disk full"))
        assertTrue(!e.matches("nothing-here"))
    }

    @Test
    fun levelOrderingMatchesLogcatSeverity() {
        assertTrue(LogLevel.V.weight < LogLevel.D.weight)
        assertTrue(LogLevel.D.weight < LogLevel.I.weight)
        assertTrue(LogLevel.I.weight < LogLevel.W.weight)
        assertTrue(LogLevel.W.weight < LogLevel.E.weight)
        assertTrue(LogLevel.E.weight < LogLevel.F.weight)
        assertEquals(LogLevel.E, LogLevel.of("e"))
    }

    @Test
    fun consoleLineTruncatesLongStacks() {
        val deep = generateSequence(1) { it + 1 }.take(200).fold<Int, Throwable?>(null) { acc, i ->
            RuntimeException("layer$i", acc)
        }!!
        val text = entry(level = LogLevel.F, throwable = deep).toConsoleLine()
        assertTrue(text.lines().size <= 26)
    }
}