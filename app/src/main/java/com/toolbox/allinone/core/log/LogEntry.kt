package com.toolbox.allinone.core.log

import java.io.PrintWriter
import java.io.StringWriter

/** 日志等级，与 logcat 的 V/D/I/W/E/F 对齐。 */
enum class LogLevel(val letter: String, val weight: Int) {
    V("V", 0),
    D("D", 1),
    I("I", 2),
    W("W", 3),
    E("E", 4),
    F("F", 5);

    companion object {
        fun of(letter: String): LogLevel = entries.firstOrNull { it.letter.equals(letter, true) } ?: I
    }
}

/** 一条日志。source: app（业务打点） / event（关键事件） / crash（崩溃）。 */
data class LogEntry(
    val id: Long,
    val timeMillis: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val throwable: Throwable?,
    val threadName: String,
    val source: String
) {
    val stackTrace: String? by lazy {
        val t = throwable ?: return@lazy null
        val sw = StringWriter()
        t.printStackTrace(PrintWriter(sw))
        sw.toString()
    }

    fun matches(query: String): Boolean =
        message.contains(query, true) ||
            tag.contains(query, true) ||
            (stackTrace?.contains(query, true) ?: false)

    fun toFileLine(): String = buildString {
        append(QfLog.formatTime(timeMillis))
        append(' ').append(level.letter)
        append('/').append(tag)
        append(" [").append(threadName).append(']')
        append(' ').append(message)
        if (stackTrace != null) {
            append('\n')
            append(stackTrace)
        }
        append('\n')
    }

    /** 控制台单行展示（堆栈折叠为后续行）。 */
    fun toConsoleLine(): String = buildString {
        append(QfLog.formatTime(timeMillis))
        append(' ').append(level.letter)
        append(' ').append(tag)
        append(": ").append(message)
        if (stackTrace != null) {
            append('\n')
            append(stackTrace!!.lineSequence().take(24).joinToString("\n"))
        }
    }
}