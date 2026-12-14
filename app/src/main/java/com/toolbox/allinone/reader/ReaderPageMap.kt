package com.toolbox.allinone.reader

import androidx.compose.ui.text.TextLayoutResult
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Builds safe line-aligned screen-page anchors for the current measured text layout.
 * The map is deliberately bounded and never stores a second copy of the chapter body.
 */
internal object ReaderPageMap {
    fun build(
        layout: TextLayoutResult?,
        viewportHeightPx: Int,
        contentTopPaddingPx: Float,
        maxScrollPx: Int,
        overlapFraction: Float = 0.14f,
        maxPages: Int = 20_000,
    ): List<Int> {
        val terminal = maxScrollPx.coerceAtLeast(0)
        if (layout == null || viewportHeightPx <= 0 || terminal <= 0) return listOf(0)
        return runCatching {
            val contentHeight = layout.size.height.toFloat()
            if (!contentHeight.isFinite() || contentHeight <= 0f) return@runCatching listOf(0, terminal).distinct()

            val pageLimit = maxPages.coerceIn(2, 20_000)
            val overlap = overlapFraction.takeIf { it.isFinite() }?.coerceIn(0.05f, 0.35f) ?: 0.14f
            val stride = (viewportHeightPx * (1f - overlap)).coerceAtLeast(1f)
            val estimated = ceil(contentHeight / stride).toInt().coerceAtLeast(1)
            val anchors = ArrayList<Int>(minOf(estimated + 1, pageLimit))
            anchors += 0
            var probeY = 0f
            var iterations = 0
            val maxIterations = minOf((estimated + 4).coerceAtLeast(8), pageLimit * 4)

            while (probeY < contentHeight && anchors.size < pageLimit - 1 && iterations++ < maxIterations) {
                val line = layout.getLineForVerticalPosition(probeY.coerceIn(0f, contentHeight))
                val safeLine = line.coerceIn(0, (layout.lineCount - 1).coerceAtLeast(0))
                val lineTop = layout.getLineTop(safeLine).takeIf { it.isFinite() } ?: probeY
                val anchor = (lineTop + contentTopPaddingPx).roundToInt().coerceIn(0, terminal)
                val isInitialContentTop = anchors.size == 1 && anchor <= contentTopPaddingPx.roundToInt() + 2
                if (!isInitialContentTop && anchor > anchors.last() + 2) anchors += anchor
                val candidate = lineTop + stride
                probeY = if (candidate.isFinite() && candidate > probeY) candidate else probeY + stride
            }
            if (maxScrollPx > anchors.last() + 2 && anchors.size < pageLimit) anchors += terminal
            anchors.asSequence().filter { it in 0..terminal }.distinct().sorted().toList().ifEmpty { listOf(0) }
        }.getOrElse { listOf(0, terminal).distinct().sorted() }
    }

    fun currentPageIndex(anchors: List<Int>, scrollY: Int): Int {
        if (anchors.isEmpty()) return 0
        val target = scrollY.coerceAtLeast(0)
        var low = 0
        var high = anchors.lastIndex
        var found = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (anchors[mid] <= target + 2) {
                found = mid
                low = mid + 1
            } else high = mid - 1
        }
        return found.coerceIn(0, anchors.lastIndex)
    }

    fun nextAnchor(anchors: List<Int>, scrollY: Int, forward: Boolean): Int? {
        if (anchors.size < 2) return null
        val current = currentPageIndex(anchors, scrollY)
        val target = if (forward) current + 1 else current - 1
        return anchors.getOrNull(target)
    }
}
