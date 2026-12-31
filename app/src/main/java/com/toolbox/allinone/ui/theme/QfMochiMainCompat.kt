// R129：从上游只读镜像中 public 组件依赖、但官方 0.7.0 发布包标记为 internal 的少量辅助逻辑。
// 来源：mochi-compose（Apache-2.0，commit 7f70c868 / Maven 0.7.0 源码包），已改名避免与官方 AAR 类重名。
// 仅在官方 0.7.0 未公开这些符号时作为最小兼容层使用。

package com.toolbox.allinone.ui.theme

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.TouchBoundsExpansion
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.mask.MochiSmoothGradient

/** 官方 0.7.0 的 opaqueButtonColor 为 internal，这里按原实现补一份。 */
internal fun qfOpaqueButtonColor(color: Color, under: Color): Color =
    if (color.alpha > 0f && color.alpha < 1f) color.compositeOver(under.copy(alpha = 1f)) else color

/** 官方 0.7.0 的 ListCardClip 为 internal；上游图表组件用它协调列表卡片高度动画。 */
@Stable
internal class QfListCardClip {
    var heightAnimations by mutableIntStateOf(0)
}

internal val QfLocalListCardClip = staticCompositionLocalOf<QfListCardClip?> { null }

private const val QfMaskStops = 8
private val QfMaskPositions = FloatArray(QfMaskStops) { it / (QfMaskStops - 1f) }
private val QfMaskSolidToClear = IntArray(QfMaskStops) { i ->
    val a = ((1f - MochiSmoothGradient.smoothstep(QfMaskPositions[i])) * 255f + 0.5f).toInt().coerceIn(0, 255)
    a shl 24
}
private val QfMaskClearToSolid = IntArray(QfMaskStops) { i ->
    val a = (MochiSmoothGradient.smoothstep(QfMaskPositions[i]) * 255f + 0.5f).toInt().coerceIn(0, 255)
    a shl 24
}

/** 官方 0.7.0 的 smoothAlphaMaskGradient 为 internal，用于可展开文字的边缘淡出。 */
internal fun qfSmoothAlphaMaskGradient(vertical: Boolean, solidFirst: Boolean, from: Float, to: Float): Brush {
    val colors = if (solidFirst) QfMaskSolidToClear else QfMaskClearToSolid
    val end = if (to == from) from + 1f else to
    val x0 = if (vertical) 0f else from
    val y0 = if (vertical) from else 0f
    val x1 = if (vertical) 0f else end
    val y1 = if (vertical) end else 0f
    return Brush.linearGradient(colors.map { Color(it) }, Offset(x0, y0), Offset(x1, y1))
}

/** 设计规范最小可点击热区，与上游 MinTouchTarget 相同。 */
internal val QfMinTouchTarget: Dp = 44.dp

/**
 * 与 Modifier.pointerInput 用法相同，但当控件排版宽高小于 [minTarget] 时把命中热区外扩到至少 minTarget × minTarget。
 * 官方 0.7.0 的 mochiPointerInput 为 internal，这里改名保留原实现。
 */
internal fun Modifier.qfMochiPointerInput(
    vararg keys: Any?,
    minTarget: Dp = QfMinTouchTarget,
    block: suspend PointerInputScope.() -> Unit,
): Modifier = this then QfExpandedPointerInputElement(keys, minTarget, block)

private class QfExpandedPointerInputElement(
    private val keys: Array<out Any?>,
    private val minTarget: Dp,
    private val block: suspend PointerInputScope.() -> Unit,
) : ModifierNodeElement<QfExpandedPointerInputNode>() {
    override fun create(): QfExpandedPointerInputNode = QfExpandedPointerInputNode(keys, minTarget, block)

    override fun update(node: QfExpandedPointerInputNode) {
        node.update(keys, minTarget, block)
    }

    override fun equals(other: Any?): Boolean = other is QfExpandedPointerInputElement &&
        minTarget == other.minTarget &&
        block === other.block &&
        keys.contentEquals(other.keys)

    override fun hashCode(): Int {
        var result = keys.contentHashCode()
        result = 31 * result + minTarget.hashCode()
        result = 31 * result + block.hashCode()
        return result
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "qfMochiPointerInput"
        properties["minTarget"] = minTarget
    }
}

private class QfExpandedPointerInputNode(
    private var keys: Array<out Any?>,
    private var minTarget: Dp,
    private var block: suspend PointerInputScope.() -> Unit,
) : DelegatingNode(),
    PointerInputModifierNode,
    LayoutAwareModifierNode {
    private var measuredSize = IntSize.Zero

    private val pointer = delegate(SuspendingPointerInputModifierNode { block() })

    override fun onRemeasured(size: IntSize) {
        measuredSize = size
    }

    override val touchBoundsExpansion: TouchBoundsExpansion
        get() {
            if (measuredSize.width <= 0 && measuredSize.height <= 0) return TouchBoundsExpansion.None
            val minPx = with(requireDensity()) { minTarget.roundToPx() }
            val padX = ((minPx - measuredSize.width + 1) / 2).coerceAtLeast(0)
            val padY = ((minPx - measuredSize.height + 1) / 2).coerceAtLeast(0)
            return if (padX == 0 && padY == 0) {
                TouchBoundsExpansion.None
            } else {
                TouchBoundsExpansion.Absolute(padX, padY, padX, padY)
            }
        }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        pointer.onPointerEvent(pointerEvent, pass, bounds)
    }

    override fun onCancelPointerInput() {
        pointer.onCancelPointerInput()
    }

    fun update(newKeys: Array<out Any?>, newMinTarget: Dp, newBlock: suspend PointerInputScope.() -> Unit) {
        val changed = !keys.contentEquals(newKeys)
        keys = newKeys
        minTarget = newMinTarget
        block = newBlock
        if (changed) pointer.resetPointerInputHandler()
    }
}