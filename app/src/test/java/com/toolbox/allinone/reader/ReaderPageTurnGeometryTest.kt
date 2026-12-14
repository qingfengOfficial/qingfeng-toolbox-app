package com.toolbox.allinone.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPageTurnGeometryTest {

    private val width = 1000f

    @Test
    fun `cover keeps base page fixed`() {
        assertEquals(0f, ReaderPageTurnGeometry.baseOffset(ReaderPageTurnMode.COVER, -420f, width, true), 0.01f)
        assertEquals(0f, ReaderPageTurnGeometry.baseOffset(ReaderPageTurnMode.COVER, 420f, width, false), 0.01f)
    }

    @Test
    fun `slide brings neighbour from the opposite edge`() {
        // 手指向左 300px：新页从右边 +1000 进到 +700
        assertEquals(700f, ReaderPageTurnGeometry.baseOffset(ReaderPageTurnMode.SLIDE, -300f, width, true), 0.01f)
        // 手指向右 300px：新页从左边 -1000 进到 -700
        assertEquals(-700f, ReaderPageTurnGeometry.baseOffset(ReaderPageTurnMode.SLIDE, 300f, width, false), 0.01f)
    }

    @Test
    fun `overlay follows the finger`() {
        assertEquals(-300f, ReaderPageTurnGeometry.overlayOffset(-300f), 0.01f)
        assertEquals(180f, ReaderPageTurnGeometry.overlayOffset(180f), 0.01f)
    }

    @Test
    fun `commit threshold is 22 percent of width`() {
        assertTrue(ReaderPageTurnGeometry.shouldCommit(-220f, width))
        assertFalse(ReaderPageTurnGeometry.shouldCommit(-219f, width))
        assertTrue(ReaderPageTurnGeometry.shouldCommit(220f, width))
        assertFalse(ReaderPageTurnGeometry.shouldCommit(0f, width))
    }

    @Test
    fun `commit target keeps drag direction`() {
        assertEquals(-width, ReaderPageTurnGeometry.commitTarget(-230f, width), 0.01f)
        assertEquals(width, ReaderPageTurnGeometry.commitTarget(230f, width), 0.01f)
    }

    @Test
    fun `zero width never commits`() {
        assertFalse(ReaderPageTurnGeometry.shouldCommit(-500f, 0f))
    }
}
