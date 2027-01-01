package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.text.BreakIterator

/**
 * FeelCurve `password-visibility` 的 Compose 适配。
 *
 * 官方默认：angle 45°、duration 320ms、stagger 30ms、rise 8px、timeout 6 秒。
 * 眼睛图标的斜线在隐藏时旋转 -45° 并保持 scaleY=1，显示时转正并压扁到 scaleY=0；
 * 明文逐字素上浮、放大、淡入，关闭后立即回到圆点且读屏不朗读明文。
 * 按钮负责可访问名称与 6 秒自动隐藏；列表展示由调用方状态控制显隐。
 * 减少动效时跳过图标过渡与逐字动画，直接展示最终状态。
 */
object QfPasswordVisibilityDefaults {
    const val Angle: Float = 45f
    const val DurationMs: Int = 320
    const val StaggerMs: Int = 30
    const val RiseDp: Float = 8f
    const val TimeoutSeconds: Int = 6
    val ButtonSize = 44.dp
}

private val QfPasswordEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

internal fun splitQfPasswordGraphemes(text: String): List<String> {
    if (text.isEmpty()) return emptyList()
    val result = ArrayList<String>(text.length)
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
        result.add(text.substring(start, end))
        start = end
        end = iterator.next()
    }
    return if (result.isEmpty()) text.map { it.toString() } else result
}

@Composable
fun QfPasswordVisibilityButton(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    timeoutSeconds: Int = QfPasswordVisibilityDefaults.TimeoutSeconds,
    onTimeout: (() -> Unit)? = null,
    angle: Float = QfPasswordVisibilityDefaults.Angle,
    durationMs: Int = QfPasswordVisibilityDefaults.DurationMs,
) {
    val feel = rememberFeelConfig()
    val safeAngle = angle.coerceIn(8f, 90f)
    val safeDuration = durationMs.coerceIn(120, 640)
    val progress by animateFloatAsState(
        targetValue = if (open) 1f else 0f,
        animationSpec = if (feel.enabled) tween(feel.ms(safeDuration), easing = QfPasswordEase) else tween(0),
        label = "passwordEyeSlash",
    )
    val primary = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val tint by animateColorAsState(
        targetValue = if (open) primary else muted,
        animationSpec = tween(feel.ms(160)),
        label = "passwordEyeTint",
    )
    var focused by remember { mutableStateOf(false) }
    val openLatest = rememberUpdatedState(open)
    val timeoutLatest = rememberUpdatedState(onTimeout)
    val onOpenChangeLatest = rememberUpdatedState(onOpenChange)

    LaunchedEffect(open, timeoutSeconds) {
        if (open && timeoutSeconds > 0) {
            delay(timeoutSeconds * 1000L)
            if (openLatest.value) {
                val callback = timeoutLatest.value
                if (callback != null) callback() else onOpenChangeLatest.value(false)
            }
        }
    }

    IconButton(
        onClick = { onOpenChange(!open) },
        modifier = modifier
            .size(QfPasswordVisibilityDefaults.ButtonSize)
            .onFocusChanged { focused = it.isFocused }
            .border(
                BorderStroke(if (focused) 2.dp else 0.dp, if (focused) primary else Color.Transparent),
                CircleShape,
            )
            .then(
                Modifier.semantics {
                    contentDescription = if (open) "隐藏密码" else "显示密码"
                    stateDescription = if (open) "已显示" else "已隐藏"
                }
            ),
    ) {
        Canvas(Modifier.size(24.dp)) {
            val w = size.width
            val h = size.height
            fun pt(x: Float, y: Float) = Offset(x / 24f * w, y / 24f * h)
            val strokeWidth = 1.8.dp.toPx()
            val eye = Path().apply {
                val left = pt(2f, 12f)
                val top = pt(12f, -3f)
                val right = pt(22f, 12f)
                val bottom = pt(12f, 27f)
                moveTo(left.x, left.y)
                quadraticBezierTo(top.x, top.y, right.x, right.y)
                quadraticBezierTo(bottom.x, bottom.y, left.x, left.y)
                close()
            }
            drawPath(
                path = eye,
                color = tint,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(
                color = tint,
                radius = 3f / 24f * w,
                center = pt(12f, 12f),
                style = Stroke(width = strokeWidth),
            )
            val center = Offset(w / 2f, h / 2f)
            val slashScale = (1f - progress).coerceIn(0f, 1f)
            if (slashScale > 0.01f) {
                withTransform({
                    rotate(degrees = -safeAngle * (1f - progress), pivot = center)
                    scale(scaleX = 1f, scaleY = slashScale, pivot = center)
                }) {
                    drawLine(
                        color = tint,
                        start = pt(12f, 1f),
                        end = pt(12f, 23f),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QfPasswordRevealText(
    visible: Boolean,
    plain: String,
    modifier: Modifier = Modifier,
    masked: String = "••••••••••••",
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    durationMs: Int = QfPasswordVisibilityDefaults.DurationMs,
    staggerMs: Int = QfPasswordVisibilityDefaults.StaggerMs,
    riseDp: Float = QfPasswordVisibilityDefaults.RiseDp,
) {
    val feel = rememberFeelConfig()
    if (!visible) {
        Text(
            text = masked,
            modifier = modifier.clearAndSetSemantics {
                contentDescription = "密钥已隐藏"
                liveRegion = LiveRegionMode.Polite
            },
            style = style.copy(fontFamily = FontFamily.Monospace),
            color = color,
        )
        return
    }
    val graphemes = remember(plain) { splitQfPasswordGraphemes(plain) }
    val safeDuration = durationMs.coerceIn(120, 640)
    val safeStagger = staggerMs.coerceIn(0, 80)
    val safeRise = riseDp.coerceIn(0f, 20f)
    FlowRow(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = plain
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.Top,
    ) {
        graphemes.forEachIndexed { index, char ->
            QfPasswordRevealCell(
                char = char,
                index = index,
                enabled = feel.enabled,
                durationMs = safeDuration,
                staggerMs = safeStagger,
                riseDp = safeRise,
                style = style,
                color = color,
            )
        }
    }
}

@Composable
private fun QfPasswordRevealCell(
    char: String,
    index: Int,
    enabled: Boolean,
    durationMs: Int,
    staggerMs: Int,
    riseDp: Float,
    style: TextStyle,
    color: Color,
) {
    val progress = remember { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(char, index, enabled, durationMs, staggerMs) {
        if (!enabled) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = durationMs,
                    delayMillis = (index * staggerMs).coerceAtMost(600),
                    easing = QfPasswordEase,
                ),
            )
        }
    }
    val risePx = with(LocalDensity.current) { riseDp.dp.toPx() }
    Text(
        text = char,
        modifier = Modifier.graphicsLayer {
            val p = progress.value.coerceIn(0f, 1f)
            alpha = p
            translationY = (1f - p) * risePx
            val scale = 0.65f + 0.35f * p
            scaleX = scale
            scaleY = scale
        },
        style = style.copy(fontFamily = FontFamily.Monospace),
        color = color,
        maxLines = 1,
        softWrap = false,
    )
}
