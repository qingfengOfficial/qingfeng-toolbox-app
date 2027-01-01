package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * FeelCurve `notification-bell` 的 Compose 适配。
 *
 * 官方默认：angle 20°（可调 8°–36°）、duration 320ms。
 * 开启时铃铛与铃舌按关键帧左右摇摆（铃舌延迟 14% 起摆），外圈提示波在 16% 后扩散并淡出；
 * 关闭时停止摇摆并隐藏提示点。首次进入页面时已开启的开关不重播动画；
 * 组件自身不请求系统通知权限，权限与持久化仍由调用方处理；读屏使用原生 Switch 语义。
 */
object QfNotificationBellDefaults {
    const val Angle: Float = 20f
    const val DurationMs: Int = 320
    val Size = 48.dp
    val IconSize = 36.dp
}

internal fun qfBellSwingFraction(fraction: Float): Float =
    qfBellSampleKeys(fraction, floatArrayOf(0f, 1f, -0.8f, 0.55f, -0.29f, 0.12f, 0f))

internal fun qfBellTongueFraction(fraction: Float): Float =
    qfBellSampleKeys(fraction, floatArrayOf(0f, -0.75f, 0.65f, -0.42f, 0.21f, 0f))

internal fun qfBellWaveScale(fraction: Float): Float =
    0.72f + 0.41f * fraction.coerceIn(0f, 1f)

internal fun qfBellWaveAlpha(fraction: Float): Float {
    val f = fraction.coerceIn(0f, 1f)
    if (f <= 0f || f >= 1f) return 0f
    return if (f < 0.35f) f / 0.35f else 1f - (f - 0.35f) / 0.65f
}

private fun qfBellSampleKeys(fraction: Float, keys: FloatArray): Float {
    val f = fraction.coerceIn(0f, 1f)
    val scaled = f * (keys.size - 1)
    val index = scaled.toInt().coerceIn(0, keys.size - 2)
    val local = scaled - index
    return keys[index] + (keys[index + 1] - keys[index]) * local
}

@Composable
fun QfNotificationBellToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String = "通知开关",
    angle: Float = QfNotificationBellDefaults.Angle,
    durationMs: Int = QfNotificationBellDefaults.DurationMs,
) {
    val feel = rememberFeelConfig()
    val safeAngle = angle.coerceIn(8f, 36f)
    val safeDuration = durationMs.coerceIn(160, 720)
    val swing = remember { Animatable(0f) }
    val tongue = remember { Animatable(0f) }
    val waves = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(checked, feel.enabled, feel.scale, safeDuration) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (!feel.enabled) {
            swing.snapTo(0f)
            tongue.snapTo(0f)
            waves.snapTo(0f)
            return@LaunchedEffect
        }
        if (checked) {
            swing.snapTo(0f)
            tongue.snapTo(0f)
            waves.snapTo(0f)
            val total = feel.ms(safeDuration).coerceAtLeast(1)
            launch { swing.animateTo(1f, tween(total, easing = LinearEasing)) }
            val tongueDelay = (total * 0.14f).toInt()
            launch {
                tongue.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = (total * 0.86f).toInt().coerceAtLeast(1),
                        delayMillis = tongueDelay,
                        easing = LinearEasing,
                    ),
                )
            }
            val waveDelay = (total * 0.16f).toInt()
            launch {
                waves.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = total, delayMillis = waveDelay, easing = LinearEasing),
                )
            }
        } else {
            swing.snapTo(0f)
            tongue.snapTo(0f)
            waves.snapTo(0f)
        }
    }

    val scheme = MaterialTheme.colorScheme
    val baseColor by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.onSurfaceVariant,
        animationSpec = tween(feel.ms(220)),
        label = "bellColor",
    )
    val dotScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (feel.enabled) spring(dampingRatio = 0.55f, stiffness = 500f) else tween(0),
        label = "bellDot",
    )

    Box(
        modifier = modifier
            .size(QfNotificationBellDefaults.Size)
            .onFocusChanged { focused = it.isFocused }
            .clip(CircleShape)
            .border(
                BorderStroke(if (focused) 2.dp else 0.dp, if (focused) scheme.primary else Color.Transparent),
                CircleShape,
            )
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics {
                // 参数名与 SemanticsPropertyReceiver.contentDescription 同名，必须限定 receiver 才是写语义属性。
                this.contentDescription = contentDescription
                stateDescription = if (checked) "已开启" else "已关闭"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(QfNotificationBellDefaults.IconSize)) {
            val w = size.width
            val h = size.height
            fun pt(x: Float, y: Float) = Offset(x / 24f * w, y / 24f * h)
            val strokeWidth = 2f / 24f * w
            val waveP = waves.value.coerceIn(0f, 1f)
            val waveAlpha = qfBellWaveAlpha(waveP)
            if (waveAlpha > 0.01f) {
                val waveScale = qfBellWaveScale(waveP)
                val leftWave = Path().apply {
                    val a = pt(4.8f, 8.2f)
                    val c = pt(3.2f, 9.8f)
                    val b = pt(3.0f, 12.2f)
                    moveTo(a.x, a.y)
                    quadraticBezierTo(c.x, c.y, b.x, b.y)
                }
                val rightWave = Path().apply {
                    val a = pt(19.2f, 8.2f)
                    val c = pt(20.8f, 9.8f)
                    val b = pt(21.0f, 12.2f)
                    moveTo(a.x, a.y)
                    quadraticBezierTo(c.x, c.y, b.x, b.y)
                }
                withTransform({ scale(waveScale, waveScale, pivot = Offset(w / 2f, h / 2f)) }) {
                    drawPath(
                        path = leftWave,
                        color = baseColor.copy(alpha = waveAlpha),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    drawPath(
                        path = rightWave,
                        color = baseColor.copy(alpha = waveAlpha),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }

            val bodyAngle = qfBellSwingFraction(swing.value) * safeAngle
            val tongueAngle = qfBellTongueFraction(tongue.value) * safeAngle
            withTransform({ rotate(tongueAngle, pivot = pt(12f, 11.5f)) }) {
                drawLine(
                    color = baseColor,
                    start = pt(12f, 12f),
                    end = pt(12f, 18.4f),
                    strokeWidth = 2.1f / 24f * w,
                    cap = StrokeCap.Round,
                )
                drawCircle(color = baseColor, radius = 2.1f / 24f * w, center = pt(12f, 20.6f))
            }
            withTransform({ rotate(bodyAngle, pivot = pt(12f, 5.5f)) }) {
                drawCircle(
                    color = baseColor,
                    radius = 1.4f / 24f * w,
                    center = pt(12f, 4.4f),
                    style = Stroke(width = 1.8f / 24f * w),
                )
                val bell = Path().apply {
                    val start = pt(5f, 18f)
                    val leftControl = pt(7f, 16.4f)
                    val leftShoulder = pt(7f, 12f)
                    val domeLeft = pt(7f, 4.6f)
                    val domeRight = pt(17f, 4.6f)
                    val rightShoulder = pt(17f, 12f)
                    val rightControl = pt(17f, 16.4f)
                    val end = pt(19f, 18f)
                    moveTo(start.x, start.y)
                    quadraticBezierTo(leftControl.x, leftControl.y, leftShoulder.x, leftShoulder.y)
                    cubicTo(domeLeft.x, domeLeft.y, domeRight.x, domeRight.y, rightShoulder.x, rightShoulder.y)
                    quadraticBezierTo(rightControl.x, rightControl.y, end.x, end.y)
                    close()
                }
                drawPath(path = bell, color = baseColor)
                drawLine(
                    color = baseColor,
                    start = pt(5f, 18.4f),
                    end = pt(19f, 18.4f),
                    strokeWidth = 2.2f / 24f * w,
                    cap = StrokeCap.Round,
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 5.dp, end = 5.dp)
                .size(8.dp)
                .graphicsLayer {
                    scaleX = dotScale
                    scaleY = dotScale
                    alpha = dotScale
                }
                .background(scheme.error, CircleShape),
        )
    }
}
