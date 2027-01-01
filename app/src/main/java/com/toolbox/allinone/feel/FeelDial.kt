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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 通用刻度旋钮（DetentDial 的业务化版本，手感取自手感实验室）：
 * - 270° 扫角，档位等距；指针角度映射到最近档位；
 * - 拖动阶段（TRACK）直接写普通 float 状态并由 Canvas 绘制阶段读取，1:1 跟手，
 *   不启协程、不排队、不重组文字；只跟指针 32%（[FeelSpec.DETENT_FOLLOW]）；
 * - 松手（RELEASE）先让 Animatable 对齐当前呈现角度，再按弹簧吸附到档位，继承当前位置；
 * - 过档给 TextHandleMove 触觉；关闭动效时瞬时到位、不震动；
 * - 提供可调节语义（stateDescription / progressBarRangeInfo / setProgress）。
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
    var settling by remember { mutableStateOf(false) }
    // TRACK 阶段的实时角度：只有 Canvas 绘制阶段读它，每根手指事件只失效绘制层。
    val dragAngle = remember { mutableFloatStateOf(angleOf(index)) }
    val dragJob = remember { arrayOfNulls<Job>(1) }
    val scheme = MaterialTheme.colorScheme

    fun settleDial() {
        dragJob[0]?.cancel()
        settling = true
        dragJob[0] = scope.launch {
            turn.snapTo(dragAngle.floatValue)
            dragging.value = false
            val target = angleOf(currentValue.coerceIn(range.first, range.last))
            if (feel.enabled) turn.animateTo(target, feel.spring())
            else turn.snapTo(target)
            settling = false
        }
    }

    // 外部改值（如 A-/A+ 按钮）时让旋钮同步转过去；拖动/释放吸附期间不抢当前手势。
    LaunchedEffect(index, dragging.value, settling, range, feel.enabled) {
        if (!dragging.value && !settling) {
            val target = angleOf(index)
            if (kotlin.math.abs(turn.value - target) > 0.1f) {
                if (feel.enabled) turn.animateTo(target, feel.spring())
                else turn.snapTo(target)
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "刻度旋钮"
                stateDescription = label(index)
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = index.toFloat(),
                    range = range.first.toFloat()..range.last.toFloat(),
                    steps = (count - 2).coerceAtLeast(0),
                )
                setProgress { target ->
                    val next = target.roundToInt().coerceIn(range.first, range.last)
                    if (next == currentValue) {
                        false
                    } else {
                        currentOnChange(next)
                        if (feel.enabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        true
                    }
                }
            }
            .pointerInput(range, feel.enabled, feel.scale, sizePx) {
                detectDragGestures(
                    onDragStart = {
                        dragJob[0]?.cancel()
                        settling = false
                        dragAngle.floatValue = turn.value
                        dragging.value = true
                    },
                    onDragEnd = { settleDial() },
                    onDragCancel = { settleDial() },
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
                    // 拖动只跟指针 32%，直接写 float 状态（不 launch snapTo），松手才吸附到刻度。
                    val detent = angleOf(next)
                    val follow = if (feel.enabled) FeelSpec.DETENT_FOLLOW else 0f
                    dragAngle.floatValue = detent + (clamped - detent) * follow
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
            // 只在绘制阶段读取呈现角度：拖动时每帧重绘，不触发组合。
            val presentedAngle = if (dragging.value) dragAngle.floatValue else turn.value
            for (i in range) {
                val a = Math.toRadians((angleOf(i) + presentedAngle).toDouble())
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
