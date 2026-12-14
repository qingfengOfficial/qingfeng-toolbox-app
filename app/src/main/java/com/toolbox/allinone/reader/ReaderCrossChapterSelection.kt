package com.toolbox.allinone.reader

/** UTF-16 text anchor compatible with Legado's chapterPosition offsets. */
data class ReaderTextAnchor(val chapterIndex: Int, val charOffset: Int) {
    init { require(chapterIndex >= 0); require(charOffset >= 0) }
}

/** Ordered selection endpoints may belong to different chapters. */
data class ReaderCrossChapterSelection(
    val anchor: ReaderTextAnchor,
    val focus: ReaderTextAnchor,
) {
    val start: ReaderTextAnchor get() = if (compare(anchor, focus) <= 0) anchor else focus
    val end: ReaderTextAnchor get() = if (compare(anchor, focus) <= 0) focus else anchor
    val isCrossChapter: Boolean get() = start.chapterIndex != end.chapterIndex

    fun localRange(chapterIndex: Int, chapterLength: Int): IntRange? {
        if (chapterLength <= 0 || chapterIndex !in start.chapterIndex..end.chapterIndex) return null
        val from = if (chapterIndex == start.chapterIndex) start.charOffset else 0
        val through = if (chapterIndex == end.chapterIndex) end.charOffset else chapterLength - 1
        val safeFrom = from.coerceIn(0, chapterLength - 1)
        val safeEnd = through.coerceIn(safeFrom, chapterLength - 1)
        return safeFrom..safeEnd
    }

    companion object {
        private fun compare(a: ReaderTextAnchor, b: ReaderTextAnchor): Int =
            if (a.chapterIndex != b.chapterIndex) a.chapterIndex.compareTo(b.chapterIndex)
            else a.charOffset.compareTo(b.charOffset)

        fun selectedText(
            selection: ReaderCrossChapterSelection,
            chapterText: (Int) -> String?,
            maxChars: Int = 20_000,
        ): String {
            val start = selection.start
            val end = selection.end
            if (end.chapterIndex - start.chapterIndex > 63) return ""
            val parts = ArrayList<String>()
            for (chapter in start.chapterIndex..end.chapterIndex) {
                val text = chapterText(chapter) ?: return ""
                if (text.isEmpty()) continue
                val from = if (chapter == start.chapterIndex) start.charOffset else 0
                val to = if (chapter == end.chapterIndex) end.charOffset + 1 else text.length
                val safeFrom = from.coerceIn(0, text.length)
                val safeTo = to.coerceIn(safeFrom, text.length)
                parts += text.substring(safeFrom, safeTo)
                if (parts.sumOf(String::length) > maxChars) return parts.joinToString("\n").take(maxChars)
            }
            return parts.joinToString("\n").take(maxChars)
        }
    }
}
