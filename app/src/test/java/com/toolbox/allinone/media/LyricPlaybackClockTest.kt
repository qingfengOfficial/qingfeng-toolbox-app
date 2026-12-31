package com.toolbox.allinone.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricPlaybackClockTest {
    @Test
    fun normalTickKeepsMonotonicPositionWithoutBackJump() {
        val clock = LyricPlaybackClock()
        clock.reset(1_000L, 10_000L, isPlaying = true, playbackSpeed = 1f)
        // 仓库 tick 到来时正好预测到 1500ms：不应硬同步，位置不能回跳。
        val snapped = clock.sync(1_500L, 10_500L, isPlaying = true, playbackSpeed = 1f)
        assertFalse(snapped)
        assertTrue(clock.positionAt(10_500L) >= 1_499L)
        assertTrue(clock.positionAt(10_600L) >= clock.positionAt(10_500L))
    }

    @Test
    fun largeDriftSnapsLikeUserSeek() {
        val clock = LyricPlaybackClock()
        clock.reset(1_000L, 10_000L, isPlaying = true, playbackSpeed = 1f)
        val snapped = clock.sync(6_000L, 10_500L, isPlaying = true, playbackSpeed = 1f)
        assertTrue(snapped)
        assertEquals(6_000L, clock.positionAt(10_500L))
    }

    @Test
    fun correctionRateStaysWithinThreePercent() {
        val clock = LyricPlaybackClock()
        clock.reset(0L, 0L, isPlaying = true, playbackSpeed = 1f)
        // 400ms 偏差触发平滑减速校正：锚点接续当前连续位置 500ms，
        // 500ms 后因速率最多只低 3%，前进量应在 485..500ms 之间。
        clock.sync(100L, 500L, isPlaying = true, playbackSpeed = 1f)
        val pos = clock.positionAt(1_000L)
        assertTrue("expected 985..1000 but was $pos", pos in 985L..1_000L)
    }
}
