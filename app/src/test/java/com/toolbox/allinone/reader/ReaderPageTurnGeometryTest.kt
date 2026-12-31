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

    @Test
    fun `exponential projection matches 0_998 deceleration`() {
        assertEquals(499f, ReaderPageTurnGeometry.project(1000f), 0.05f)
        assertEquals(-499f, ReaderPageTurnGeometry.project(-1000f), 0.05f)
        assertEquals(0f, ReaderPageTurnGeometry.project(0f), 0.001f)
    }

    @Test
    fun `short flick commits when projected landing passes half width`() {
        // 1000px 屏：拖 80px + 轻扫 -900px/s 投影约 -449px，落点约 -529px，超过半屏。
        assertTrue(ReaderPageTurnGeometry.shouldCommit(-80f, width, velocityPxPerSec = -900f))
        // 反过来向右轻扫同理。
        assertTrue(ReaderPageTurnGeometry.shouldCommit(80f, width, velocityPxPerSec = 900f))
    }

    @Test
    fun `slow drag below threshold springs back`() {
        assertFalse(ReaderPageTurnGeometry.shouldCommit(-100f, width, velocityPxPerSec = -100f))
        assertFalse(ReaderPageTurnGeometry.shouldCommit(-100f, width, velocityPxPerSec = 0f))
    }

    @Test
    fun `reverse flick cancels instead of committing`() {
        // 拖出 150px 后快速往回甩：速度与拖拽方向相反，不提交。
        assertFalse(ReaderPageTurnGeometry.shouldCommit(-150f, width, velocityPxPerSec = 1200f))
    }

    @Test
    fun `distance threshold commits regardless of release velocity`() {
        assertTrue(ReaderPageTurnGeometry.shouldCommit(-260f, width, velocityPxPerSec = 1200f))
    }

    @Test
    fun `projection scales with screen width`() {
        // 1080px 屏：拖 80px + 900px/s 投影约 -449px，合计约 -529px，未过 540px 半屏。
        assertFalse(ReaderPageTurnGeometry.shouldCommit(-80f, 1080f, velocityPxPerSec = -900f))
    }
}
