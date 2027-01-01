package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * FeelCurve `draw-checkbox` 的 Compose 适配。
 *
 * 官方默认：方框 36px / r8，勾号约 18×14px、3px 圆头描边；
 * 勾选时方框先放大到 1.04 再回到 1，勾号沿路径在 360ms 内画出；
 * 取消时勾号倒序收回，收回完成后清掉底色；框外绘制焦点环。
 * 语义保持 Checkbox，点击/空格/无障碍走 toggleable；动画中途再次切换以最后状态为准，
 * 减少动效时跳过路径动画直接显示终态。
 */
object QfDrawCheckboxDefaults {
    val Size: Dp = 36.dp
    const val DrawMs: Int = 360
    const val Bounce: Float = 1.04f
    const val BoxRadiusRatio: Float = 8f / 36f
    const val StrokeRatio: Float = 3f / 36f
}

private val DrawCheckEase = CubicBezierEasing(0.22f, 0.74f, 0.22f, 1f)

@Composable
fun QfDrawCheckbox(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = QfDrawCheckboxDefaults.Size,
    tint: Color = MaterialTheme.colorScheme.primary,
    onTint: Color = MaterialTheme.colorScheme.onPrimary,
    enabled: Boolean = true,
) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val bounce = remember { Animatable(1f) }
    var fillVisible by remember { mutableStateOf(checked) }
    var focused by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(checked, feel.enabled, feel.scale) {
        val target = if (checked) 1f else 0f
        if (!initialized) {
            initialized = true
            progress.snapTo(target)
            bounce.snapTo(1f)
            fillVisible = checked
            return@LaunchedEffect
        }
        if (!feel.enabled) {
            progress.snapTo(target)
            bounce.snapTo(1f)
            fillVisible = checked
            return@LaunchedEffect
        }
        if (checked) {
            fillVisible = true
            coroutineScope {
                launch {
                    bounce.snapTo(1f)
                    bounce.animateTo(
                        targetValue = QfDrawCheckboxDefaults.Bounce,
                        animationSpec = tween(feel.ms(110), easing = DrawCheckEase),
                    )
                    bounce.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 520f))
                }
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(feel.ms(QfDrawCheckboxDefaults.DrawMs), easing = DrawCheckEase),
                )
            }
        } else {
            bounce.snapTo(1f)
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(feel.ms(QfDrawCheckboxDefaults.DrawMs), easing = DrawCheckEase),
            )
            fillVisible = false
        }
    }

    val fillColor by animateColorAsState(
        targetValue = if (fillVisible) tint else Color.Transparent,
        animationSpec = tween(if (feel.enabled) feel.ms(140) else 0),
        label = "drawCheckFill",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked || fillVisible) tint else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(if (feel.enabled) feel.ms(140) else 0),
        label = "drawCheckBorder",
    )

    val safeSize = size.coerceIn(18.dp, 48.dp)
    val touchSize = maxOf(safeSize, 44.dp)
    Box(
        modifier = modifier
            .size(touchSize)
            .onFocusChanged { focused = it.isFocused }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interaction,
                indication = null,
                onValueChange = {
                    onCheckedChange()
                    if (feel.enabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val boxPx = safeSize.toPx()
            val left = (this.size.width - boxPx) / 2f
            val top = (this.size.height - boxPx) / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = boxPx * QfDrawCheckboxDefaults.BoxRadiusRatio

            if (focused) {
                val ringGap = 3.dp.toPx()
                val ringStroke = 2.dp.toPx()
                val ringInset = ringGap + ringStroke / 2f
                drawRoundRect(
                    color = tint.copy(alpha = 0.7f),
                    topLeft = Offset(left - ringInset, top - ringInset),
                    size = Size(boxPx + ringInset * 2f, boxPx + ringInset * 2f),
                    cornerRadius = CornerRadius(radius + ringGap),
                    style = Stroke(width = ringStroke),
                )
            }

            val scaleValue = bounce.value
            withTransform({
                scale(scaleX = scaleValue, scaleY = scaleValue, pivot = center)
            }) {
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(left, top),
                    size = Size(boxPx, boxPx),
                    cornerRadius = CornerRadius(radius),
                )
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(left, top),
                    size = Size(boxPx, boxPx),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(width = (boxPx * 2f / 36f).coerceAtLeast(1.dp.toPx())),
                )
                val drawProgress = progress.value.coerceIn(0f, 1f)
                if (drawProgress > 0.001f) {
                    val path = Path().apply {
                        moveTo(left + boxPx * 0.28f, top + boxPx * 0.52f)
                        lineTo(left + boxPx * 0.43f, top + boxPx * 0.67f)
                        lineTo(left + boxPx * 0.72f, top + boxPx * 0.38f)
                    }
                    val measure = PathMeasure().apply { setPath(path, false) }
                    val total = measure.length
                    if (total > 0f) {
                        val segment = Path()
                        measure.getSegment(0f, total * drawProgress, segment, true)
                        drawPath(
                            path = segment,
                            color = onTint,
                            style = Stroke(
                                width = (boxPx * QfDrawCheckboxDefaults.StrokeRatio).coerceAtLeast(1.dp.toPx()),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                }
            }
        }
    }
}
