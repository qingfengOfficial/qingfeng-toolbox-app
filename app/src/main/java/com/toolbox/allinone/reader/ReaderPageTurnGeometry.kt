package com.toolbox.allinone.reader

/** 覆盖 / 平移翻页的纯位移计算（不依赖 Compose，便于单测）。 */
internal object ReaderPageTurnGeometry {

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

    /** 松手是否提交翻页：超过屏宽 22% 即翻页，否则回弹。 */
    fun shouldCommit(dragPx: Float, widthPx: Float, thresholdRatio: Float = 0.22f): Boolean {
        if (widthPx <= 0f) return false
        return kotlin.math.abs(dragPx) >= widthPx * thresholdRatio
    }

    /** 提交动画的终点位移（带符号）。 */
    fun commitTarget(dragPx: Float, widthPx: Float): Float = if (dragPx < 0f) -widthPx else widthPx
}
