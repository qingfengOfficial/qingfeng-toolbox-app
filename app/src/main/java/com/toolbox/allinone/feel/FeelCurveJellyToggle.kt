package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/**
 * FeelCurve `jelly-toggle` 的 Compose 适配。
 *
 * 官方默认参数：duration 350ms、stretch 0.38、maxStretch 11px、dragSlop 3px；
 * 轨道 104×48px / r24 / 1px 边框，滑块 36px、内边距 6px，行程 56px。
 * 组件按 48px 轨道高的官方比例缩放（默认 64×32dp，等价于官方 0.667 倍），
 * 保留相同的 36/48 滑块占比、6/48 内边距和 11/36 最大拉伸比例；触控目标补足到 44dp。
 *
 * 拖动时滑块按位移和速度拉长成椭圆，松手后按速度方向（|v| > 350dp/s）或半程决定目标，
 * 弹簧回稳；点击/键盘/无障碍走标准 toggleable，语义保持 Switch。
 * 减少动效时直接跳终态，不播放拉伸和弹簧。
 */
object QfJellyToggleDefaults {
    const val DurationMs: Int = 350
    const val Stretch: Float = 0.38f
    const val MaxStretch: Float = 11f
    const val DragSlop: Float = 3f
    const val VelocityThreshold: Float = 350f
    const val MaxVelocity: Float = 1400f
    const val SampleWindowMs: Long = 90L
    const val ThumbRatio: Float = 36f / 48f
    const val PaddingRatio: Float = 6f / 48f
    const val MaxStretchRatio: Float = 11f / 36f
    val TrackWidth: Dp = 104.dp
    val TrackHeight: Dp = 48.dp

    fun settleSpec(): FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.82f, stiffness = 520f)
}

internal fun qfJellyVelocity(samples: List<Pair<Long, Float>>): Float {
    if (samples.size < 2) return 0f
    val first = samples.first()
    val last = samples.last()
    val dtMs = (last.first - first.first).coerceAtLeast(1L)
    return (last.second - first.second) / (dtMs / 1000f)
}

@Composable
fun QfJellyToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    width: Dp = 64.dp,
    height: Dp = 32.dp,
    stretch: Float = QfJellyToggleDefaults.Stretch,
) {
    val feel = rememberFeelConfig()
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val thumb = remember { Animatable(if (checked) 1f else 0f) }
    val checkedLatest = rememberUpdatedState(checked)
    val onCheckedChangeLatest = rememberUpdatedState(onCheckedChange)

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    var stretchPx by remember { mutableFloatStateOf(0f) }
    var dragDirection by remember { mutableIntStateOf(1) }

    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        animationSpec = tween(feel.ms(180)),
        label = "jellyTrack",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.surface,
        animationSpec = tween(feel.ms(180)),
        label = "jellyThumb",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(feel.ms(180)),
        label = "jellyBorder",
    )

    LaunchedEffect(checked, feel.enabled, feel.scale) {
        if (dragging) return@LaunchedEffect
        val target = if (checked) 1f else 0f
        if (!feel.enabled) {
            thumb.snapTo(target)
            stretchPx = 0f
        } else {
            thumb.animateTo(target, QfJellyToggleDefaults.settleSpec())
        }
    }

    val stretchAmount = stretch.coerceIn(0.05f, 0.7f)
    val touchHeight = maxOf(height, 44.dp)
    val dragModifier = Modifier.pointerInput(width, height, enabled, density, feel.enabled, feel.scale) {
        if (!enabled) return@pointerInput
        val travelPx = (width.toPx() - height.toPx()).coerceAtLeast(1f)
        val thumbPx = height.toPx() * QfJellyToggleDefaults.ThumbRatio
        val dragSlopPx = QfJellyToggleDefaults.DragSlop * density
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startThumb = thumb.value
            var dragStarted = false
            var upHandled = false
            var accumulatedDx = 0f
            val samples = ArrayList<Pair<Long, Float>>()
            samples.add(down.uptimeMillis to down.position.x)

            fun applyStretch(dxPx: Float, velocityDpPerSec: Float) {
                val speed = 1f + 0.2f * min(1f, abs(velocityDpPerSec) / QfJellyToggleDefaults.MaxVelocity)
                val capPx = thumbPx * QfJellyToggleDefaults.MaxStretchRatio
                stretchPx = min(capPx, abs(dxPx) * speed)
                dragDirection = if (dxPx >= 0f) 1 else -1
            }

            fun settleTo(target: Float, targetChecked: Boolean, startStretch: Float, fraction: Float) {
                scope.launch {
                    thumb.snapTo(fraction)
                    dragging = false
                    if (targetChecked != checkedLatest.value) onCheckedChangeLatest.value(targetChecked)
                    val startStretchAnim = startStretch
                    if (!feel.enabled) {
                        thumb.snapTo(target)
                        stretchPx = 0f
                    } else {
                        if (startStretchAnim > 0.01f) {
                            launch {
                                val anim = Animatable(startStretchAnim)
                                anim.animateTo(0f, QfJellyToggleDefaults.settleSpec()) { stretchPx = value }
                            }
                        } else {
                            stretchPx = 0f
                        }
                        thumb.animateTo(target, QfJellyToggleDefaults.settleSpec())
                    }
                }
            }

            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val x = change.position.x
                val t = change.uptimeMillis
                if (!change.pressed) {
                    if (dragStarted) {
                        samples.add(t to x)
                        while (samples.size > 2 && samples[0].first < t - QfJellyToggleDefaults.SampleWindowMs) {
                            samples.removeAt(0)
                        }
                        val velocityDp = qfJellyVelocity(samples) / density
                        val target = when {
                            abs(velocityDp) > QfJellyToggleDefaults.VelocityThreshold -> if (velocityDp > 0f) 1f else 0f
                            else -> if (dragFraction > 0.5f) 1f else 0f
                        }
                        change.consume()
                        upHandled = true
                        settleTo(target, target > 0.5f, stretchPx, dragFraction)
                    }
                    break
                }
                val deltaX = change.positionChange().x
                if (!dragStarted) {
                    if (abs(x - down.position.x) < dragSlopPx) continue
                    dragStarted = true
                    dragging = true
                    accumulatedDx = x - down.position.x
                    dragFraction = ((startThumb * travelPx + accumulatedDx) / travelPx).coerceIn(0f, 1f)
                    samples.clear()
                    samples.add(t to x)
                    change.consume()
                } else {
                    accumulatedDx += deltaX
                    dragFraction = ((startThumb * travelPx + accumulatedDx) / travelPx).coerceIn(0f, 1f)
                    samples.add(t to x)
                    while (samples.size > 2 && samples[0].first < t - QfJellyToggleDefaults.SampleWindowMs) {
                        samples.removeAt(0)
                    }
                    change.consume()
                }
                val velocityDp = qfJellyVelocity(samples) / density
                applyStretch(accumulatedDx, velocityDp)
            }

            if (dragStarted && dragging && !upHandled) {
                val target = if (checkedLatest.value) 1f else 0f
                settleTo(target, checkedLatest.value, stretchPx, dragFraction)
            }
        }
    }

    Box(
        modifier = modifier
            .size(width = width, height = touchHeight)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = null,
                onValueChange = { if (!dragging) onCheckedChange(it) },
            )
            .then(dragModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = width, height = height)) {
            val trackH = size.height
            val radius = CornerRadius(trackH / 2f)
            drawRoundRect(
                color = trackColor,
                size = Size(size.width, trackH),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = borderColor,
                size = Size(size.width, trackH),
                cornerRadius = radius,
                style = Stroke(width = 1.dp.toPx()),
            )
            val thumbPx = trackH * QfJellyToggleDefaults.ThumbRatio
            val padPx = trackH * QfJellyToggleDefaults.PaddingRatio
            val travelPx = (size.width - trackH).coerceAtLeast(1f)
            val fraction = (if (dragging) dragFraction else thumb.value).coerceIn(0f, 1f)
            val thumbLeft = padPx + fraction * travelPx
            val cx = thumbLeft + thumbPx / 2f
            val cy = trackH / 2f
            if (stretchPx > 0.01f) {
                val scaleX = 1f + stretchPx / thumbPx
                val scaleY = (1f - stretchAmount * stretchPx / thumbPx).coerceAtLeast(0.6f)
                val originX = when {
                    dragDirection > 0 -> thumbLeft
                    dragDirection < 0 -> thumbLeft + thumbPx
                    else -> cx
                }
                withTransform({
                    scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset(originX, cy))
                }) {
                    drawCircle(color = thumbColor, radius = thumbPx / 2f, center = Offset(cx, cy))
                }
            } else {
                drawCircle(color = thumbColor, radius = thumbPx / 2f, center = Offset(cx, cy))
            }
        }
    }
}
