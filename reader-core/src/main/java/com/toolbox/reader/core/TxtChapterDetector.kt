package com.toolbox.reader.core

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/** 一章在整本书中的字符区间（与 Legado `BookChapter.start/end` 语义一致，单位是字符）。 */
data class BookChapterRange(
    val title: String,
    val start: Int,
    val end: Int,
    val isVolume: Boolean = false,
)

/**
 * Legado `TextFile` 分章算法的纯字符串移植版。
 *
 * 与上游一致：先按规则打分选最合适的目录正则，再全文扫描生成章节区间；
 * 单章超过 100KB 时按换行拆分；没有命中任何标题时按 10KB 段落兜底。
 */
object TxtChapterDetector {

    const val DEFAULT_MAX_CHAPTER_CHARS = 102_400
    const val DEFAULT_FALLBACK_CHARS = 10 * 1024
    private const val MIN_GAP_BETWEEN_TITLES = 1_000

    fun detect(
        text: String,
        rules: List<TocRule>,
        maxChapterChars: Int = DEFAULT_MAX_CHAPTER_CHARS,
        fallbackChars: Int = DEFAULT_FALLBACK_CHARS,
    ): List<BookChapterRange> {
        if (text.isBlank()) return emptyList()
        val enabledRules = rules.filter { it.enable }
        val rule = chooseRule(text, enabledRules)
        val raw = if (rule != null) analyze(text, rule) else fallbackSplit(text, fallbackChars)
        return raw.flatMap { splitLongChapter(text, it, maxChapterChars) }
            .filter { it.end > it.start }
    }

    /** Legado `getTocRule`：按“有效标题数量”给每条规则打分。 */
    fun chooseRule(text: String, rules: List<TocRule>): TocRule? {
        var maxNum = 1
        var best: TocRule? = null
        for (tocRule in rules.reversed()) {
            val pattern = try {
                Pattern.compile(tocRule.rule, Pattern.MULTILINE)
            } catch (_: PatternSyntaxException) {
                continue
            }
            val matcher = pattern.matcher(text)
            var start = 0
            var num = 0
            while (matcher.find()) {
                if (start == 0 || matcher.start() - start > MIN_GAP_BETWEEN_TITLES) {
                    num++
                    start = matcher.end()
                }
            }
            if (num >= maxNum) {
                maxNum = num
                best = tocRule
            }
        }
        return best
    }

    private fun analyze(text: String, rule: TocRule): List<BookChapterRange> {
        val pattern = Pattern.compile(rule.rule, Pattern.MULTILINE)
        val toc = ArrayList<BookChapterRange>()
        val matcher = pattern.matcher(text)
        var seekPos = 0
        while (matcher.find()) {
            val chapterStart = matcher.start()
            val prefix = text.substring(seekPos, chapterStart)
            val last = toc.lastOrNull()
            if (last == null) {
                if (prefix.isNotBlank()) {
                    toc.add(BookChapterRange("前言", 0, chapterStart))
                }
            } else {
                val isVolume = prefix.substringAfter(last.title, "").isBlank()
                toc[toc.size - 1] = last.copy(end = chapterStart, isVolume = isVolume)
            }
            toc.add(BookChapterRange(matcher.group().trim(), chapterStart, chapterStart))
            seekPos = chapterStart
        }
        if (toc.isEmpty()) return emptyList()
        toc[toc.size - 1] = toc[toc.size - 1].copy(end = text.length)
        return toc
    }

    private fun fallbackSplit(text: String, chunkChars: Int): List<BookChapterRange> {
        val toc = ArrayList<BookChapterRange>()
        var start = 0
        var index = 1
        while (start < text.length) {
            var end = minOf(start + chunkChars, text.length)
            if (end < text.length) {
                val newline = text.lastIndexOf('\n', end)
                if (newline > start + chunkChars / 2) end = newline + 1
            }
            toc.add(BookChapterRange("第${index}章", start, end))
            start = end
            index++
        }
        return toc
    }

    private fun splitLongChapter(
        text: String,
        chapter: BookChapterRange,
        maxChapterChars: Int,
    ): List<BookChapterRange> {
        val length = chapter.end - chapter.start
        if (length <= maxChapterChars) return listOf(chapter)
        val parts = ArrayList<BookChapterRange>()
        var start = chapter.start
        var seq = 1
        while (start < chapter.end) {
            var end = minOf(start + maxChapterChars, chapter.end)
            if (end < chapter.end) {
                val newline = text.lastIndexOf('\n', end)
                if (newline > start + maxChapterChars / 2) end = newline + 1
            }
            parts.add(
                BookChapterRange(
                    title = "${chapter.title}(${seq})",
                    start = start,
                    end = end,
                    isVolume = false,
                ),
            )
            start = end
            seq++
        }
        return parts
    }
}
