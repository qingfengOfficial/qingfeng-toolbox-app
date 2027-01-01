package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * FeelCurve「staggered-text」的 Compose 适配：文字按单元从下方 22dp、6dp 模糊中逐字浮现。
 *
 * 默认参数与官方一致：stagger 45ms、duration 520ms、rise 22dp、blur 6dp、
 * cubic-bezier(0.22, 1, 0.36, 1)；模糊在前 70% 时长退完，位移和透明度走完整时长。
 * 拆分规则：CJK 按单字、拉丁文按单词，保留空白/换行/标点，空白静态渲染且不占动画序号；
 * maxDelayMs > 0 且可见单元多于一个时，有效间隔取 min(stagger, maxDelayMs / (n - 1))。
 * 只动画 transform / alpha / blur，不改 width、height、margin 等布局属性；
 * 屏幕阅读器通过 clearAndSetSemantics 只读一次完整文本，LocalMotionEnabled=false 时直显。
 *
 * 说明：Android 端不提供中文 Intl 分词，wordMode 固定按默认规则（中文单字、拉丁单词）拆分。
 */
internal data class QfStaggerUnit(
    val text: String,
    val visible: Boolean,
)

internal fun splitQfStaggerLine(line: String): List<QfStaggerUnit> {
    val units = mutableListOf<QfStaggerUnit>()
    val buffer = StringBuilder()
    fun flush() {
        if (buffer.isNotEmpty()) {
            units.add(QfStaggerUnit(buffer.toString(), visible = true))
            buffer.clear()
        }
    }
    for (part in qfStaggerGraphemes(line)) {
        when {
            !qfStaggerVisible(part) -> {
                flush()
                units.add(QfStaggerUnit(part, visible = false))
            }
            qfStaggerCjk(part) -> {
                flush()
                units.add(QfStaggerUnit(part, visible = true))
            }
            else -> buffer.append(part)
        }
    }
    flush()
    return units
}

internal fun splitQfStaggerText(text: String): List<List<QfStaggerUnit>> =
    text.split(Regex("\\r\\n?|\\n")).map(::splitQfStaggerLine)

internal fun resolveQfStaggerStagger(
    visibleCount: Int,
    staggerMs: Int,
    maxDelayMs: Int,
): Float {
    if (visibleCount <= 1 || maxDelayMs <= 0) return staggerMs.toFloat()
    return min(staggerMs.toFloat(), maxDelayMs.toFloat() / (visibleCount - 1))
}

private const val QF_STAGGER_ZWJ = 0x200D

private fun qfStaggerVisible(part: String): Boolean {
    if (part.isEmpty()) return false
    return part.any { ch ->
        !ch.isWhitespace() &&
            ch != '\u200B' &&
            ch != '\u200C' &&
            ch != '\u200D' &&
            ch != '\u2060' &&
            ch != '\uFEFF'
    }
}

private fun qfStaggerCjk(part: String): Boolean {
    val cp = part.codePointAt(0)
    return (cp in 0x3000..0x303F) ||
        (cp in 0x3040..0x30FF) ||
        (cp in 0x3400..0x4DBF) ||
        (cp in 0x4E00..0x9FFF) ||
        (cp in 0xF900..0xFAFF) ||
        (cp in 0xFF00..0xFFEF)
}

/** 在 Java 无 Intl.Segmenter 的情况下按码点保护组合字符、变体选择符和 ZWJ 序列。 */
private fun qfStaggerGraphemes(line: String): List<String> {
    val units = mutableListOf<String>()
    var i = 0
    while (i < line.length) {
        val cp = line.codePointAt(i)
        var prevCp = cp
        var part = line.substring(i, i + Character.charCount(cp))
        i += Character.charCount(cp)
        while (i < line.length) {
            val nextCp = line.codePointAt(i)
            val markType = Character.getType(nextCp)
            val isMark = markType == Character.NON_SPACING_MARK.toInt() ||
                markType == Character.COMBINING_SPACING_MARK.toInt() ||
                markType == Character.ENCLOSING_MARK.toInt()
            val isSelector = nextCp == 0xFE0E || nextCp == 0xFE0F
            val join = isMark || isSelector || nextCp == QF_STAGGER_ZWJ || prevCp == QF_STAGGER_ZWJ
            if (!join) break
            part += line.substring(i, i + Character.charCount(nextCp))
            prevCp = nextCp
            i += Character.charCount(nextCp)
        }
        units.add(part)
    }
    return units
}

private val QfStaggerEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QfStaggeredText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    staggerMs: Int = 45,
    durationMs: Int = 520,
    rise: Dp = 22.dp,
    blur: Dp = 6.dp,
    maxDelayMs: Int = 0,
    replayKey: Any? = null,
) {
    val motionEnabled = LocalMotionEnabled.current
    val label = remember(text) { text.replace(Regex("\\r\\n?|\\n"), " ") }
    val lines = remember(text) { splitQfStaggerText(text) }
    val visibleCount = remember(lines) { lines.sumOf { line -> line.count { it.visible } } }
    val safeStagger = staggerMs.coerceIn(10, 120)
    val safeDuration = durationMs.coerceIn(200, 1200)
    val safeRise = rise.coerceIn(0.dp, 48.dp)
    val safeBlur = blur.coerceIn(0.dp, 16.dp)
    val effectiveStagger = remember(visibleCount, safeStagger, maxDelayMs) {
        resolveQfStaggerStagger(visibleCount, safeStagger, maxDelayMs)
    }

    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = label },
        verticalArrangement = Arrangement.Top,
    ) {
        var cursor = 0
        lines.forEachIndexed { lineIndex, line ->
            if (line.isEmpty()) {
                Text(
                    text = " ",
                    style = style,
                    color = color,
                    softWrap = false,
                    maxLines = 1,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.Start,
                    verticalArrangement = Arrangement.Top,
                ) {
                    line.forEachIndexed { unitIndex, unit ->
                        if (!unit.visible) {
                            Text(
                                text = unit.text,
                                style = style,
                                color = color,
                                softWrap = false,
                                maxLines = 1,
                            )
                        } else {
                            val delayMs = cursor * effectiveStagger
                            key(lineIndex, unitIndex, text, replayKey) {
                                QfStaggerUnitText(
                                    unit = unit,
                                    delayMs = delayMs,
                                    durationMs = safeDuration,
                                    rise = safeRise,
                                    blur = safeBlur,
                                    style = style,
                                    color = color,
                                    motionEnabled = motionEnabled,
                                )
                            }
                            cursor += 1
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QfStaggerUnitText(
    unit: QfStaggerUnit,
    delayMs: Float,
    durationMs: Int,
    rise: Dp,
    blur: Dp,
    style: TextStyle,
    color: Color,
    motionEnabled: Boolean,
) {
    val progress = remember(unit.text, durationMs, motionEnabled) {
        Animatable(if (motionEnabled) 0f else 1f)
    }
    val blurProgress = remember(unit.text, durationMs, motionEnabled) {
        Animatable(if (motionEnabled) 0f else 1f)
    }

    LaunchedEffect(unit.text, durationMs, delayMs, motionEnabled) {
        if (!motionEnabled) {
            progress.snapTo(1f)
            blurProgress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            blurProgress.snapTo(0f)
            if (delayMs > 0f) delay(delayMs.toLong())
            launch {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMs, easing = QfStaggerEase),
                )
            }
            launch {
                val blurMs = max(1, (durationMs * 0.7f).roundToInt())
                blurProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(blurMs, easing = QfStaggerEase),
                )
            }
        }
    }

    val density = LocalDensity.current
    val risePx = with(density) { rise.toPx() }
    var unitModifier = Modifier.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * risePx
    }
    if (blur > 0.dp) {
        val remainingBlur = blur * (1f - blurProgress.value).coerceIn(0f, 1f)
        unitModifier = unitModifier.blur(remainingBlur)
    }
    Text(
        text = unit.text,
        modifier = unitModifier,
        style = style,
        color = color,
        softWrap = false,
        maxLines = 1,
        overflow = TextOverflow.Visible,
    )
}
