package com.toolbox.allinone.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import kotlin.math.PI

/**
 * R126：对齐 mochi-compose 0.7.0 的弹簧档位（只借规范，自写实现）。
 *
 * 质量取 1 时刚度 = (2π / 周期)²；[response] 是周期（秒），[dampingRatio] 是阻尼比。
 * 参考 `docs/zh_CN/guide/spring-system.md`：
 * - Page 0.42/1.00：整页移动、不宜露底的容器
 * - Present 0.42/0.86：面板展开
 * - Pop 0.36/0.78：气泡与一般小浮层
 * - Control 0.34/0.86：滑块换档、控件移动
 * - Settle 0.28/1.00：收起、布局高度、精确落位
 * - QuickSettle 0.16/1.00：短距离退场、菜单内容快速收束
 * - Bounce 0.34/0.55：选中反馈、弹性分离
 * - PressDown 0.22/0.62 / PressRelease 0.38/0.62：按下与松开
 *
 * 约定：可打断动画直接复用同一个 Animatable / animateFloatAsState 状态，
 * 换目标时自然继承当前位置和速度；关闭动效时用 [qfMochiSpec] 返回 snap()，直接落位。
 */
enum class QfSpringToken(val response: Float, val dampingRatio: Float) {
    Page(0.42f, 1.00f),
    Present(0.42f, 0.86f),
    Pop(0.36f, 0.78f),
    Control(0.34f, 0.86f),
    Settle(0.28f, 1.00f),
    QuickSettle(0.16f, 1.00f),
    Bounce(0.34f, 0.55f),
    PressDown(0.22f, 0.62f),
    PressRelease(0.38f, 0.62f),
}

object QfMochiMotion {
    /** 周期（秒）→ 刚度；与参考弹簧档位同式，质量取 1。 */
    fun stiffness(response: Float): Float {
        val r = response.coerceAtLeast(0.05f)
        val omega = (2.0 * PI / r).toFloat()
        return omega * omega
    }

    /** 生成可打断的弹簧规格；[motionScale] 与全局动效倍率一致（0.5x–2x）。 */
    fun <T> spec(token: QfSpringToken, motionScale: Float = 1f): SpringSpec<T> {
        val response = (token.response * motionScale.coerceIn(0.5f, 2f)).coerceAtLeast(0.05f)
        return spring(
            dampingRatio = token.dampingRatio,
            stiffness = stiffness(response),
        )
    }
}

/**
 * 组合内快捷入口：动效关闭时直接 snap，不创建逐帧动画；
 * 否则按当前 [LocalMotionScale] 缩放周期。
 */
@Composable
fun <T> qfMochiSpec(token: QfSpringToken): FiniteAnimationSpec<T> {
    val enabled = LocalMotionEnabled.current
    val scale = LocalMotionScale.current
    return if (enabled) QfMochiMotion.spec(token, scale) else snap()
}