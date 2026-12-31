package com.toolbox.allinone.feel

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale

/**
 * 手感参数层。
 *
 * 数值不是拍脑袋写的，来自 `控件手感参数.md`（源码抽样：guanmo-ai/ui-moments 的
 * `gallery/originals` + `interaction.mjs`，MIT）。实验室里 12 个控件共用这一份，
 * 改手感先改这里，别在控件里直接写死时长。
 *
 * 与 [com.toolbox.allinone.ui.theme.QfMotionLanguage] 的分工：
 * - QfMotionLanguage 管"主题人格"（暖纸/玻璃/iOS/原生 的入场与导航节奏）；
 * - 这里管"控件手感"（按压、越界、弹簧、吸附），两者不互相覆盖。
 */
object FeelSpec {
    /** 按下立刻响应；100+ 次/天的操作必须是这个量级。 */
    const val PRESS_MS = 45

    /** interaction.mjs 的阻尼弹簧收敛时间，用于表格说明与默认时长。 */
    const val SETTLE_MS = 480

    /** 全局按压：卡片/按钮统一的缩放幅度（ui-moments 按下 0.96）。 */
    const val PRESS_SCALE = 0.96f

    /** 页面转场：进 320ms、出 250ms，共用 smoothEase，和控件手感同一条曲线。 */
    const val NAV_IN_MS = 320
    const val NAV_OUT_MS = 250

    /** 列表入场：单项 240ms、逐项错开 24ms（超过首屏不排队）。 */
    const val ITEM_IN_MS = 240
    const val ITEM_STAGGER_MS = 24

    /** 越界阻尼：超出边界后只跟 35%，上限 28px。 */
    const val RUBBER_FACTOR = 0.35f
    const val RUBBER_LIMIT_DP = 28f

    /** e^-15t·cos(13t) 换成的 Compose 弹簧：ω≈19.85 → stiffness 394；ζ≈0.755。 */
    const val SPRING_STIFFNESS = 394f
    const val SPRING_DAMPING = 0.755f

    /** 果冻拉伸：位移 / 280px，上限 18%。 */
    const val STRETCH_RADIUS_DP = 280f
    const val STRETCH_CAP = 0.18f

    /** 刻度旋钮拖动时的跟随比例（只跟指针 32%，松手才吸附）。 */
    const val DETENT_FOLLOW = 0.32f

    /** 长按确认：填满 1.1s；不足 240ms 松手算"取消"；提前松手用 160ms 强 ease-out 回位。 */
    const val HOLD_MS = 1100
    const val HOLD_EARLY_MS = 240
    const val HOLD_RELEASE_MS = 160

    /** 动量投影的指数减速率（Apple / animate-expo 的 0.998）。 */
    const val DECELERATION_RATE = 0.998f

    val springEase: Easing = CubicBezierEasing(0.3f, 1.45f, 0.5f, 1f)
    val smoothEase: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val returnEase: Easing = CubicBezierEasing(0.2f, 0.9f, 0.34f, 1.16f)
    val pressEase: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    /** 长按进度必须如实线性推进，不能用 S 曲线掩盖真实剩余时间。 */
    val holdEase: Easing = LinearEasing
    /** 强 ease-out（emil / motion-web 的 expo 曲线），用于释放回位与点击翻页。 */
    val strongEaseOut: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val odometerEase: Easing = CubicBezierEasing(0.25f, 1.35f, 0.45f, 1f)
    val pebbleEase: Easing = CubicBezierEasing(0.3f, 0.7f, 0.4f, 1.4f)

    /** 橡皮筋：区间内原样返回，出界后按 0.35 衰减、上限 limit。 */
    fun rubberBand(value: Float, min: Float, max: Float, limit: Float): Float {
        val edge = value.coerceIn(min, max)
        val excess = (value - edge) * RUBBER_FACTOR
        return edge + excess / (1f + kotlin.math.abs(excess) / limit)
    }

    /** 松手后的指数动量投影：v 为 px/s，d 为减速率；返回继续滑行的像素距离。 */
    fun project(velocityPxPerSec: Float, decelerationRate: Float = DECELERATION_RATE): Float =
        (velocityPxPerSec / 1000f) * decelerationRate / (1f - decelerationRate)

    /** 松手回位用的阻尼弹簧（与 interaction.mjs 的 springValue 同参）。 */
    fun <T> settle(): FiniteAnimationSpec<T> =
        spring(dampingRatio = SPRING_DAMPING, stiffness = SPRING_STIFFNESS)

    /** 缩短到 0 就变成"瞬间到位"，用于系统关闭动效时的降级。 */
    fun ms(raw: Int, enabled: Boolean, scale: Float): Int =
        if (!enabled) 0 else (raw * scale).toInt().coerceIn(1, 6000)

    fun <T> tweenFeel(raw: Int, enabled: Boolean, scale: Float, easing: Easing = smoothEase): FiniteAnimationSpec<T> =
        tween(durationMillis = ms(raw, enabled, scale), easing = easing)

    fun <T> tweenFeel(raw: Int, enabled: Boolean, scale: Float, delayRatio: Float, easing: Easing): FiniteAnimationSpec<T> =
        tween(
            durationMillis = ms(raw, enabled, scale),
            delayMillis = ms((raw * delayRatio).toInt(), enabled, scale),
            easing = easing,
        )
}

/**
 * 数值滚动：数值变化时用 odometerEase 在 420ms 内滚到新值（关闭动效直接落位）。
 * 用于"扫描体积"这类会跳变的数字，不做逐位滚轮，避免宽字符跳动。
 */
@Composable
fun rememberCountUp(target: Float): Float {
    val feel = rememberFeelConfig()
    val value = remember { Animatable(target) }
    LaunchedEffect(target, feel.enabled, feel.scale) {
        if (!feel.enabled) value.snapTo(target) else value.animateTo(target, tween(feel.ms(420), easing = FeelSpec.odometerEase))
    }
    return value.value
}

/**
 * 区块入场：首次组合时淡入 + 上移 10dp，240ms smoothEase，`order` 最多错开 8 档 ×24ms。
 * 只用于页面级/区块级容器，不要套在可滚动列表的每一行上（回收会反复触发）。
 */
@Composable
fun Modifier.feelEnter(order: Int = 0): Modifier {
    val feel = rememberFeelConfig()
    if (!feel.enabled) return this
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((order.coerceIn(0, 8) * FeelSpec.ITEM_STAGGER_MS).toLong())
        shown = true
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = feel.tween(FeelSpec.ITEM_IN_MS, FeelSpec.smoothEase),
        label = "feelEnter",
    )
    return this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 10.dp.toPx()
    }
}

/** 读一次动效开关与倍率，页面里各控件共用。 */
@Composable
fun rememberFeelConfig(): FeelConfig {
    val enabled = LocalMotionEnabled.current
    val scale = LocalMotionScale.current.coerceIn(0.5f, 2f)
    return remember(enabled, scale) { FeelConfig(enabled, scale) }
}

data class FeelConfig(val enabled: Boolean, val scale: Float) {
    fun ms(raw: Int): Int = FeelSpec.ms(raw, enabled, scale)

    /** 按压：45ms 内到 0.96，松手用同一曲线回位；关闭动效时瞬时到位。 */
    fun pressSpec(): FiniteAnimationSpec<Float> =
        tween(durationMillis = if (enabled) ms(FeelSpec.PRESS_MS) else 0, easing = FeelSpec.pressEase)

    fun pressScale(base: Float = FeelSpec.PRESS_SCALE): Float =
        if (!enabled) 1f else 1f - (1f - base) * scale.coerceIn(0.5f, 1.6f)

    fun navIn(): FiniteAnimationSpec<Float> =
        tween(durationMillis = if (enabled) ms(FeelSpec.NAV_IN_MS) else 0, easing = FeelSpec.smoothEase)

    fun navOut(): FiniteAnimationSpec<Float> =
        tween(durationMillis = if (enabled) ms(FeelSpec.NAV_OUT_MS) else 0, easing = FeelSpec.smoothEase)
    fun <T> tween(raw: Int, easing: Easing = FeelSpec.smoothEase) =
        FeelSpec.tweenFeel<T>(raw, enabled, scale, easing)

    fun <T> spring(): FiniteAnimationSpec<T> =
        if (enabled) FeelSpec.settle() else tween<T>(0)
}