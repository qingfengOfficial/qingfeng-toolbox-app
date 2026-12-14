package com.toolbox.allinone.reader

/** Pure geometry/state math shared by the reader's pointer layer and JVM regression tests. */
internal object ReaderSelectionMath {
    data class PagePoint(val pageIndex: Int, val yInPage: Float)

    /**
     * Resolve a pointer that may have travelled beyond its starting page into the matching page.
     * Page items in the measured reader list have a stable, equal viewport height.
     */
    fun pagePoint(pageIndex: Int, yInPage: Float, pageHeightPx: Int, pageCount: Int): PagePoint? {
        if (pageCount <= 0 || pageHeightPx <= 0 || !yInPage.isFinite()) return null
        val absoluteY = pageIndex.toDouble() * pageHeightPx.toDouble() + yInPage.toDouble()
        val maxY = (pageCount.toDouble() * pageHeightPx.toDouble()) - 1.0
        val safeY = absoluteY.coerceIn(0.0, maxY.coerceAtLeast(0.0))
        val index = (safeY / pageHeightPx.toDouble()).toInt().coerceIn(0, pageCount - 1)
        return PagePoint(index, (safeY - index * pageHeightPx).toFloat().coerceIn(0f, pageHeightPx.toFloat()))
    }

    /** Inclusive UTF-16 range, preserving multi-unit glyph clusters. */
    fun range(anchor: Int, hitStart: Int, hitLength: Int): IntRange? {
        if (anchor < 0 || hitStart < 0 || hitLength <= 0) return null
        val hitEnd = (hitStart.toLong() + hitLength.toLong() - 1L)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return minOf(anchor, hitStart)..maxOf(anchor, hitEnd)
    }

    /** -1 = leading edge, +1 = trailing edge, 0 = away from the edge. */
    fun edgeDirection(position: Float, extent: Float, edgeSize: Float): Int {
        if (!position.isFinite() || !extent.isFinite() || extent <= 0f || edgeSize <= 0f) return 0
        return when {
            position <= edgeSize -> -1
            position >= extent - edgeSize -> 1
            else -> 0
        }
    }

    /** Scale the continuous-scroll edge speed without allowing a single frame to jump a page. */
    fun autoScrollDelta(direction: Int, frameMillis: Long, density: Float): Float {
        if (direction == 0 || density <= 0f || !density.isFinite()) return 0f
        val elapsed = frameMillis.coerceIn(8L, 40L).toFloat()
        return direction.coerceIn(-1, 1) * (0.72f * density * elapsed)
    }
}
