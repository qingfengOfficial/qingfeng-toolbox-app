package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 通用刻度旋钮（DetentDial 的业务化版本，手感取自手感实验室）：
 * - 270° 扫角，档位等距；指针角度映射到最近档位；
 * - 拖动时转盘只跟指针 32%（FeelSpec.DETENT_FOLLOW），松手用 spring 吸附到档位；
 * - 过档给 TextHandleMove 触觉；关闭动效时瞬时到位、不震动。
 */
@Composable
fun FeelDial(
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    label: (Int) -> String = { it.toString() },
    caption: String? = null,
) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val sizePx = with(density) { size.toPx() }
    val radius = sizePx / 2f * 0.78f
    val count = (range.last - range.first + 1).coerceAtLeast(2)
    val step = 270f / (count - 1)
    fun angleOf(index: Int): Float = -135f + (index - range.first) * step

    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val index = value.coerceIn(range.first, range.last)
    val turn = remember { Animatable(angleOf(index)) }
    val dragging = remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    // 外部改值（如 A-/A+ 按钮）时让旋钮同步转过去；拖动中不抢指针的 snapTo。
    LaunchedEffect(index, dragging.value) {
        if (!dragging.value && kotlin.math.abs(turn.value - angleOf(index)) > 0.1f) {
            if (feel.enabled) turn.animateTo(angleOf(index), feel.spring())
            else turn.snapTo(angleOf(index))
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(range, feel.enabled, feel.scale) {
                detectDragGestures(
                    onDragStart = { dragging.value = true },
                    onDragEnd = {
                        dragging.value = false
                        scope.launch {
                            if (feel.enabled) turn.animateTo(angleOf(currentValue), feel.spring())
                            else turn.snapTo(angleOf(currentValue))
                        }
                    },
                    onDragCancel = {
                        dragging.value = false
                        scope.launch {
                            if (feel.enabled) turn.animateTo(angleOf(currentValue), feel.spring())
                            else turn.snapTo(angleOf(currentValue))
                        }
                    },
                ) { change, _ ->
                    change.consume()
                    val p = change.position
                    val dx = p.x - sizePx / 2f
                    val dy = p.y - sizePx / 2f
                    var deg = Math.toDegrees(atan2(dx.toDouble(), (-dy.toDouble()))).toFloat()
                    if (deg < -180f) deg += 360f
                    val clamped = deg.coerceIn(-135f, 135f)
                    val next = (range.first + ((clamped + 135f) / step).roundToInt())
                        .coerceIn(range.first, range.last)
                    if (next != currentValue) {
                        currentOnChange(next)
                        if (feel.enabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    // 拖动只跟指针 32%，松手才吸附到刻度
                    val detent = angleOf(next)
                    scope.launch {
                        if (feel.enabled) turn.snapTo(detent + (clamped - detent) * FeelSpec.DETENT_FOLLOW)
                        else turn.snapTo(detent)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            drawArc(
                color = scheme.outlineVariant.copy(alpha = 0.5f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = 2f, cap = StrokeCap.Round),
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
            )
            for (i in range) {
                val a = Math.toRadians((angleOf(i) + turn.value).toDouble())
                val cx = center.x + (sin(a) * radius).toFloat()
                val cy = center.y - (cos(a) * radius).toFloat()
                val on = i <= index
                drawCircle(
                    color = if (on) scheme.primary else scheme.outline.copy(alpha = 0.45f),
                    radius = if (i == index) 5.5f else 2.6f,
                    center = Offset(cx, cy),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label(index), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            if (!caption.isNullOrBlank()) {
                Text(caption, fontSize = 11.sp, color = scheme.onSurfaceVariant)
            }
        }
    }
}