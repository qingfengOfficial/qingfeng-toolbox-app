package com.toolbox.allinone.reader

/** 覆盖 / 平移翻页的纯位移计算（不依赖 Compose，便于单测）。 */
internal object ReaderPageTurnGeometry {

    /** 超过屏宽 22% 直接提交翻页。 */
    const val COMMIT_THRESHOLD_RATIO = 0.22f

    /** 轻扫时按指数动量投影，投影落点超过半屏即提交。 */
    const val PROJECTED_COMMIT_RATIO = 0.5f

    /** 动量投影的指数减速率（与 FeelSpec.DECELERATION_RATE 一致）。 */
    const val DECELERATION_RATE = 0.998f

    /** 轻扫速度至少达到 0.35 屏宽/秒才参与投影判定，避免慢拖被误翻页。 */
    const val MIN_FLING_WIDTHS_PER_SEC = 0.35f

    /**
     * 拖拽中的基准页位移。
     *
     * - 覆盖：新页固定在原位（0），旧页盖在上面滑走；
     * - 平移：新页从另一侧同步进入，前进时从 [+width, 0]，后退时从 [-width, 0]。
     *
     * [dragPx] 为手指位移（负值 = 前进/下一页，正值 = 后退/上一页）。
     */
    fun baseOffset(mode: ReaderPageTurnMode, dragPx: Float, widthPx: Float, forward: Boolean): Float =
        when (mode) {
            ReaderPageTurnMode.SLIDE -> if (forward) widthPx + dragPx else -widthPx + dragPx
            else -> 0f
        }

    /** 旧页/当前页始终跟手移动。 */
    fun overlayOffset(dragPx: Float): Float = dragPx

    /** 指数减速动量投影：v 为 px/s，返回松手后继续滑行的像素距离（方向与 v 相同）。 */
    fun project(velocityPxPerSec: Float, decelerationRate: Float = DECELERATION_RATE): Float =
        (velocityPxPerSec / 1000f) * decelerationRate / (1f - decelerationRate)

    /**
     * 松手是否提交翻页（gestures / apple-design 的「距离 OR 速度」双判定）：
     * 1. 位移超过屏宽 22% 直接提交，不管速度方向；
     * 2. 位移不足时，若松手速度与拖拽同向、且达到最小轻扫速度，
     *    用 `dragPx + project(v)` 预测松手后落点，越过半屏即提交；
     * 3. 速度反向（拖出去又往回甩）或速度不足则回弹取消。
     */
    fun shouldCommit(
        dragPx: Float,
        widthPx: Float,
        thresholdRatio: Float = COMMIT_THRESHOLD_RATIO,
        velocityPxPerSec: Float = 0f,
    ): Boolean {
        if (widthPx <= 0f) return false
        val distance = kotlin.math.abs(dragPx)
        if (distance >= widthPx * thresholdRatio) return true
        if (velocityPxPerSec == 0f || dragPx == 0f) return false
        val dragDir = kotlin.math.sign(dragPx)
        val velocityDir = kotlin.math.sign(velocityPxPerSec)
        if (dragDir != velocityDir) return false
        if (kotlin.math.abs(velocityPxPerSec) < widthPx * MIN_FLING_WIDTHS_PER_SEC) return false
        val projected = dragPx + project(velocityPxPerSec)
        return kotlin.math.abs(projected) >= widthPx * PROJECTED_COMMIT_RATIO
    }

    /** 提交动画的终点位移（带符号）。 */
    fun commitTarget(dragPx: Float, widthPx: Float): Float = if (dragPx < 0f) -widthPx else widthPx
}
