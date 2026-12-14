package com.toolbox.allinone.core.log

/** 一段日志的统计摘要。 */
data class LogSummary(
    val total: Int,
    val byLevel: Map<LogLevel, Int>,
    val topTags: List<Pair<String, Int>>,
    val repeatedErrors: List<Pair<String, Int>>,
    val lastError: LogEntry?
) {
    val errorCount: Int get() = (byLevel[LogLevel.E] ?: 0) + (byLevel[LogLevel.F] ?: 0)
    val warnCount: Int get() = byLevel[LogLevel.W] ?: 0

    fun toText(): String = buildString {
        appendLine("样本 $total 条")
        appendLine("等级  " + LogLevel.entries.joinToString(" ") { "${it.letter}:${byLevel[it] ?: 0}" })
        if (topTags.isNotEmpty()) {
            appendLine("高频 tag  " + topTags.joinToString(", ") { "${it.first}×${it.second}" })
        }
        if (repeatedErrors.isNotEmpty()) {
            appendLine("重复报错  " + repeatedErrors.joinToString("; ") { "${it.first}×${it.second}" })
        }
        lastError?.let { appendLine("最近错误  [${it.tag}] ${it.message.take(160)}") }
    }
}

/**
 * 轻量日志分析：给控制台提供“一眼看懂”的结论，而不是让用户自己翻几千行。
 * 纯函数，便于单测。
 */
object LogAnalyzer {

    fun summarize(entries: List<LogEntry>, topTags: Int = 5, minRepeat: Int = 3): LogSummary {
        val byLevel = LinkedHashMap<LogLevel, Int>()
        val tagCount = HashMap<String, Int>()
        val errorCount = HashMap<String, Int>()
        var lastError: LogEntry? = null

        entries.forEach { e ->
            byLevel[e.level] = (byLevel[e.level] ?: 0) + 1
            tagCount[e.tag] = (tagCount[e.tag] ?: 0) + 1
            if (e.level == LogLevel.E || e.level == LogLevel.F) {
                val key = "${e.tag}: ${e.message.lineSequence().first().take(80)}"
                errorCount[key] = (errorCount[key] ?: 0) + 1
                lastError = e
            }
        }

        return LogSummary(
            total = entries.size,
            byLevel = byLevel,
            topTags = tagCount.entries.sortedByDescending { it.value }.take(topTags).map { it.key to it.value },
            repeatedErrors = errorCount.entries
                .filter { it.value >= minRepeat }
                .sortedByDescending { it.value }
                .take(topTags)
                .map { it.key to it.value },
            lastError = lastError
        )
    }
}