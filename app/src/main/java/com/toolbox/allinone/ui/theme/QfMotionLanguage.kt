package com.toolbox.allinone.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 清风工具箱的四主题动效语言。
 *
 * 这里只放“动效人格”，不放大布局或业务参数：
 * - 暖纸：慢、柔、带一点纸张落定的回弹；位移和旋转最大。
 * - 液态玻璃：短、快、弹簧更硬；用折射式扫光和轻抬升制造“玻璃被推动”的感觉。
 * - iOS：精准、短促、少位移；接近系统 sheet / push 的节奏。
 * - 原生：最克制，保留 Material 的可靠感，作为性能与无障碍基线。
 *
 * 所有使用方都必须先读 [LocalMotionEnabled] 与 [LocalMotionScale]：
 * 关闭动效时不得创建无限动画，也不能让页面依赖动画结束才显示内容。
 */
enum class QfMotionFlavor { PAPER, GLASS, IOS, NATIVE }

enum class QfMotionSignature {
    /** 暖纸：墨迹落定（慢淡入 + 轻微下沉 + 纸面回弹）。 */
    INK_SETTLE,

    /** 玻璃：棱镜扫光（短促位移 + 高光扫过 + 硬弹簧）。 */
    PRISM_SWEEP,

    /** iOS：焦点拉近（小位移 + 快速稳定，不炫技）。 */
    FOCUS_PULL,

    /** 原生：材质抬升（标准 Material 过渡）。 */
    MATERIAL_LIFT,
}

@Immutable
data class QfMotionLanguage(
    val flavor: QfMotionFlavor,
    val signature: QfMotionSignature,
    val navEnterMs: Int,
    val navExitMs: Int,
    val itemEnterMs: Int,
    val itemStaggerMs: Int,
    val enterOffsetY: Dp,
    val enterScale: Float,
    val enterRotationDeg: Float,
    val pressScale: Float,
    val pressLift: Dp,
    val springDamping: Float,
    val springStiffness: Float,
    val exitRatio: Float,
    val albumBreathScale: Float,
    val albumBreathMs: Int,
    val albumGlowAlpha: Float,
) {
    // 转场与控件读数同源：时长按主题人格收在 260..360 / 200..290，曲线统一 smoothEase。
    fun navEnterSpec(): FiniteAnimationSpec<Float> =
        tween(
            durationMillis = navEnterMs.coerceIn(260, 360),
            easing = com.toolbox.allinone.feel.FeelSpec.smoothEase,
        )

    fun navExitSpec(): FiniteAnimationSpec<Float> =
        tween(
            durationMillis = navExitMs.coerceIn(200, 290),
            easing = com.toolbox.allinone.feel.FeelSpec.smoothEase,
        )

    fun itemEnterSpec(): FiniteAnimationSpec<Float> =
        tween(durationMillis = itemEnterMs, easing = enterEasing())

    fun itemExitSpec(): FiniteAnimationSpec<Float> =
        tween(durationMillis = (itemEnterMs * exitRatio).toInt().coerceAtLeast(70), easing = LinearOutSlowInEasing)

    fun revealSpring(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = springDamping, stiffness = springStiffness)

    fun pressSpec(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)

    fun enterEasing(): Easing = when (flavor) {
        // 暖纸：慢起、长尾，像纸纤维吸墨后停住。
        QfMotionFlavor.PAPER -> CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
        // 玻璃：快起、短尾，折射感来自“先到再稳住”。
        QfMotionFlavor.GLASS -> CubicBezierEasing(0.2f, 0.9f, 0.2f, 1f)
        // iOS：系统式减速，不拖尾。
        QfMotionFlavor.IOS -> FastOutSlowInEasing
        // 原生：Material 标准。
        QfMotionFlavor.NATIVE -> FastOutSlowInEasing
    }
}

private val PaperMotion = QfMotionLanguage(
    flavor = QfMotionFlavor.PAPER,
    signature = QfMotionSignature.INK_SETTLE,
    navEnterMs = 430,
    navExitMs = 300,
    itemEnterMs = 380,
    itemStaggerMs = 38,
    enterOffsetY = 24.dp,
    enterScale = 0.968f,
    enterRotationDeg = -0.45f,
    pressScale = 0.962f,
    pressLift = 3.dp,
    springDamping = 0.78f,
    springStiffness = 190f,
    exitRatio = 0.74f,
    albumBreathScale = 1.022f,
    albumBreathMs = 2600,
    albumGlowAlpha = 0.22f,
)

private val GlassMotion = QfMotionLanguage(
    flavor = QfMotionFlavor.GLASS,
    signature = QfMotionSignature.PRISM_SWEEP,
    navEnterMs = 340,
    navExitMs = 240,
    itemEnterMs = 300,
    itemStaggerMs = 26,
    enterOffsetY = 18.dp,
    enterScale = 0.935f,
    enterRotationDeg = 0.2f,
    pressScale = 0.95f,
    pressLift = 2.dp,
    springDamping = 0.62f,
    springStiffness = 430f,
    exitRatio = 0.7f,
    albumBreathScale = 1.018f,
    albumBreathMs = 2100,
    albumGlowAlpha = 0.28f,
)

private val IosMotion = QfMotionLanguage(
    flavor = QfMotionFlavor.IOS,
    signature = QfMotionSignature.FOCUS_PULL,
    navEnterMs = 300,
    navExitMs = 220,
    itemEnterMs = 260,
    itemStaggerMs = 20,
    enterOffsetY = 14.dp,
    enterScale = 0.978f,
    enterRotationDeg = 0f,
    pressScale = 0.968f,
    pressLift = 1.dp,
    springDamping = 0.86f,
    springStiffness = 380f,
    exitRatio = 0.72f,
    albumBreathScale = 1.012f,
    albumBreathMs = 2400,
    albumGlowAlpha = 0.16f,
)

private val NativeMotion = QfMotionLanguage(
    flavor = QfMotionFlavor.NATIVE,
    signature = QfMotionSignature.MATERIAL_LIFT,
    navEnterMs = 260,
    navExitMs = 190,
    itemEnterMs = 220,
    itemStaggerMs = 16,
    enterOffsetY = 12.dp,
    enterScale = 0.99f,
    enterRotationDeg = 0f,
    pressScale = 0.975f,
    pressLift = 0.dp,
    springDamping = 0.9f,
    springStiffness = 500f,
    exitRatio = 0.75f,
    albumBreathScale = 1.008f,
    albumBreathMs = 2600,
    albumGlowAlpha = 0.12f,
)

fun ThemeStyle.toQfMotionLanguage(): QfMotionLanguage = when (this) {
    ThemeStyle.VOYAGE -> PaperMotion
    ThemeStyle.GLASS -> GlassMotion
    ThemeStyle.IOS -> IosMotion
    ThemeStyle.GOOGLE -> NativeMotion
    ThemeStyle.NATIVE -> NativeMotion
}

/** 当前主题的动效人格；只读取主题，不读取开关。 */
@Composable
fun qfMotionLanguage(): QfMotionLanguage {
    val style = LocalThemeStyle.current
    return remember(style) { style.toQfMotionLanguage() }
}
