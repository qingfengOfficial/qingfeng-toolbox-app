package com.toolbox.allinone.media

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * 逐字歌词用的平滑播放时钟。
 *
 * 播放器仓库每 500ms 发布一次 positionMs（来自 ExoPlayer 音频时钟），它与 Compose
 * 帧时钟之间存在几十毫秒的抖动。这里把外部进度当成相位校正信号而不是绝对坐标：
 *  - 暂停/播放切换、变速、用户拖动（偏差 > [SNAP_THRESHOLD_MS]）才硬同步；
 *  - 正常播放时用浮点锚点连续推进，并按比例平滑逼近目标速率（最多 ±3%），
 *    避免每次 500ms tick 瞬间改变擦除速度造成“一顿一顿”的观感。
 */
internal class LyricPlaybackClock {
    private var anchorPositionMs: Double = 0.0
    private var anchorTimeMs: Double = 0.0
    /** 用户选择的播放倍速。 */
    private var speed: Float = 1f
    /** 当前用于插值的平滑速率（speed + 微小相位校正）。 */
    private var rate: Double = 1.0
    private var playing: Boolean = false
    private var initialized: Boolean = false

    fun reset(positionMs: Long, nowMs: Long, isPlaying: Boolean, playbackSpeed: Float) {
        snap(positionMs, nowMs, isPlaying, playbackSpeed)
    }

    /**
     * 吸收一次播放器仓库进度。返回 true 表示发生了硬同步（拖动/播放态变化）。
     */
    fun sync(positionMs: Long, nowMs: Long, isPlaying: Boolean, playbackSpeed: Float): Boolean {
        val external = positionMs.coerceAtLeast(0L)
        val safeSpeed = playbackSpeed.coerceIn(0.25f, 3f)
        if (!initialized) {
            snap(external, nowMs, isPlaying, safeSpeed)
            return true
        }
        val predicted = positionAtDouble(nowMs)
        val drift = external - predicted
        val speedChanged = abs(safeSpeed - speed) > 0.001f
        if (isPlaying != playing || speedChanged || !isPlaying || abs(drift) > SNAP_THRESHOLD_MS) {
            snap(external, nowMs, isPlaying, safeSpeed)
            return true
        }
        // 正常播放：锚点接续当前连续插值位置，速率只做平滑校正，
        // 这样每次仓库 tick 都不会让擦除速度突变。
        anchorPositionMs = predicted
        anchorTimeMs = nowMs.toDouble()
        speed = safeSpeed
        val targetExtra = (drift.coerceIn(-800.0, 800.0) * RATE_GAIN_PER_MS)
            .coerceIn(-MAX_RATE_OFFSET, MAX_RATE_OFFSET)
            .toFloat()
        val targetRate = safeSpeed * (1f + targetExtra)
        rate += (targetRate - rate) * RATE_SMOOTHING
        rate = rate.coerceIn(safeSpeed * (1f - MAX_RATE_OFFSET).toDouble(), safeSpeed * (1f + MAX_RATE_OFFSET).toDouble())
        return false
    }

    fun positionAt(nowMs: Long): Long =
        positionAtDouble(nowMs).roundToLong().coerceAtLeast(0L)

    private fun positionAtDouble(nowMs: Long): Double {
        if (!initialized) return 0.0
        if (!playing) return anchorPositionMs
        val elapsed = (nowMs - anchorTimeMs).coerceAtLeast(0.0)
        return (anchorPositionMs + elapsed * rate).coerceAtLeast(0.0)
    }

    private fun snap(positionMs: Long, nowMs: Long, isPlaying: Boolean, playbackSpeed: Float) {
        anchorPositionMs = positionMs.coerceAtLeast(0L).toDouble()
        anchorTimeMs = nowMs.toDouble()
        playing = isPlaying
        speed = playbackSpeed.coerceIn(0.25f, 3f)
        rate = speed.toDouble()
        initialized = true
    }

    private companion object {
        /** 超过这个偏差视为用户拖动/切歌，直接硬同步。 */
        const val SNAP_THRESHOLD_MS = 520.0
        /** 每 1ms 偏差折算的速率修正，最多 ±3%；200ms 偏差约 3%。 */
        const val RATE_GAIN_PER_MS = 0.00018
        const val MAX_RATE_OFFSET = 0.03
        /** 每次 sync 只走目标速率的 35%，吸收 500ms tick 的相位抖动。 */
        const val RATE_SMOOTHING = 0.35
    }
}
