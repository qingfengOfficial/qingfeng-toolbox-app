package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/**
 * 数字滚动（FeelCurve MCP `animated-number`，默认预设：420ms / 0 位小数 / 千分位）。
 *
 * - 曲线使用 FeelSpec.pressEase = cubic-bezier(0.2, 0.8, 0.2, 1)；
 * - 补间途中目标再次变化时，从当前屏幕上显示的数值继续，不跳回旧起点；
 * - NaN / Infinity 等非有限值原样显示；关闭动效时直接落到目标值；
 * - 文本启用 tabular-nums（tnum），数字变化时宽度不抖动。
 */
private const val ANIMATED_NUMBER_DURATION_MS = 420
private const val ANIMATED_NUMBER_MAX_PRECISION = 2

@Composable
fun rememberAnimatedNumberValue(
    target: Float,
    durationMs: Int = ANIMATED_NUMBER_DURATION_MS,
    adaptiveDuration: Boolean = false,
): Float {
    val feel = rememberFeelConfig()
    var displayed by remember { mutableFloatStateOf(target) }

    LaunchedEffect(target, durationMs, adaptiveDuration, feel.enabled, feel.scale) {
        if (!target.isFinite()) {
            displayed = target
            return@LaunchedEffect
        }
        if (!displayed.isFinite()) displayed = 0f
        if (!feel.enabled || displayed == target) {
            displayed = target
            return@LaunchedEffect
        }
        val effectiveDuration = if (adaptiveDuration) {
            val distance = abs(target - displayed)
            val span = maxOf(abs(target), abs(displayed), 1f)
            (durationMs * (0.35f + 0.65f * (distance / span).coerceIn(0f, 1f)))
                .toInt()
                .coerceIn(160, durationMs.coerceAtLeast(160))
        } else {
            durationMs.coerceAtLeast(1)
        }
        val animation = Animatable(displayed)
        animation.animateTo(
            targetValue = target,
            animationSpec = tween(durationMillis = feel.ms(effectiveDuration), easing = FeelSpec.pressEase),
        ) {
            displayed = value
        }
        displayed = target
    }
    return displayed
}

fun formatAnimatedNumber(
    value: Float,
    precision: Int = 0,
    separators: Boolean = true,
): String {
    if (!value.isFinite()) return value.toString()
    val digits = precision.coerceIn(0, ANIMATED_NUMBER_MAX_PRECISION)
    val format = NumberFormat.getNumberInstance(Locale.getDefault())
    format.isGroupingUsed = separators
    format.minimumFractionDigits = digits
    format.maximumFractionDigits = digits
    return format.format(value.toDouble())
}

@Composable
fun AnimatedNumberText(
    value: Float,
    modifier: Modifier = Modifier,
    precision: Int = 0,
    separators: Boolean = true,
    durationMs: Int = ANIMATED_NUMBER_DURATION_MS,
    adaptiveDuration: Boolean = false,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
) {
    val animated = rememberAnimatedNumberValue(
        target = value,
        durationMs = durationMs,
        adaptiveDuration = adaptiveDuration,
    )
    Text(
        text = formatAnimatedNumber(animated, precision = precision, separators = separators),
        modifier = modifier,
        color = color,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        style = style.copy(fontFeatureSettings = "tnum"),
    )
}
