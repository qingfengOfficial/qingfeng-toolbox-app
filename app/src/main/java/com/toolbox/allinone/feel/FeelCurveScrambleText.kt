package com.toolbox.allinone.feel

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.delay
import java.text.BreakIterator
import kotlin.math.floor
import kotlin.random.Random

/**
 * FeelCurve `text-scramble` 的 Compose 适配。
 *
 * 官方默认：duration 1200ms、frequency 18（每秒刷新次数）、density 85%；
 * 按字素拆分（Android 使用 java.text.BreakIterator），每个刷新周期按进度锁定前
 * floor(N * progress) 个字素，其余非空白字素按 density 概率从
 * `ABCDEFHJKLMNPQRTUVWXYZ23456789#%+?` 取随机字符，并用原文保留占位宽度，
 * 随机字符以等宽覆盖层绝对定位，不改变原布局；原文只对屏幕阅读器读一次。
 * 点击可重播；减少动效时直接显示原文。
 */
object QfScrambleTextDefaults {
    const val DurationMs: Int = 1200
    const val Frequency: Int = 18
    const val Density: Int = 85
    const val Glyphs: String = "ABCDEFHJKLMNPQRTUVWXYZ23456789#%+?"
}

internal fun splitQfScrambleGraphemes(text: String): List<String> {
    if (text.isEmpty()) return emptyList()
    val result = ArrayList<String>()
    val iterator = BreakIterator.getCharacterInstance()
    iterator.setText(text)
    var start = iterator.first()
    var end = iterator.next()
    while (end != BreakIterator.DONE) {
        result.add(text.substring(start, end))
        start = end
        end = iterator.next()
    }
    if (result.isEmpty()) result.add(text)
    return result
}

internal fun qfScrambleGlyph(seed: Int): String {
    val glyphs = QfScrambleTextDefaults.Glyphs
    return glyphs[Random(seed).nextInt(glyphs.length)].toString()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QfScrambleText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    durationMs: Int = QfScrambleTextDefaults.DurationMs,
    frequency: Int = QfScrambleTextDefaults.Frequency,
    density: Int = QfScrambleTextDefaults.Density,
    replayKey: Any? = null,
    replayOnClick: Boolean = true,
) {
    val feel = rememberFeelConfig()
    val graphemes = remember(text) { splitQfScrambleGraphemes(text) }
    val safeDuration = durationMs.coerceIn(120, 4000)
    val safeFrequency = frequency.coerceIn(1, 60)
    val safeDensity = density.coerceIn(0, 100)
    var localReplay by remember { mutableIntStateOf(0) }
    var elapsedMs by remember(text, replayKey, localReplay) { mutableIntStateOf(0) }
    var tick by remember(text, replayKey, localReplay) { mutableIntStateOf(0) }

    LaunchedEffect(text, replayKey, localReplay, feel.enabled, feel.scale, safeDuration, safeFrequency) {
        if (graphemes.isEmpty() || !feel.enabled) {
            elapsedMs = safeDuration
            tick++
            return@LaunchedEffect
        }
        val totalMs = feel.ms(safeDuration).coerceAtLeast(1)
        val intervalMs = (1000 / safeFrequency).coerceAtLeast(1).toLong()
        elapsedMs = 0
        tick++
        var elapsed = 0L
        while (elapsed < totalMs) {
            elapsed += intervalMs
            elapsedMs = elapsed.toInt().coerceAtMost(totalMs)
            tick++
            delay(intervalMs)
        }
        elapsedMs = totalMs
        tick++
    }

    val totalMs = if (feel.enabled) feel.ms(safeDuration).coerceAtLeast(1) else 0
    val progress = if (!feel.enabled || totalMs <= 0) 1f
    else (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val lockedCount = if (!feel.enabled || graphemes.isEmpty()) graphemes.size
    else floor(graphemes.size * progress).toInt().coerceIn(0, graphemes.size)

    val replayModifier = if (replayOnClick) {
        Modifier.pointerInput(feel.enabled) {
            detectTapGestures {
                if (feel.enabled) localReplay += 1
            }
        }
    } else {
        Modifier
    }

    Box(modifier.then(replayModifier).clearAndSetSemantics { contentDescription = text }) {
        if (graphemes.isEmpty()) {
            Text(text = text, style = style, color = color)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.Start,
                verticalArrangement = Arrangement.Top,
            ) {
                graphemes.forEachIndexed { index, grapheme ->
                    val locked = index < lockedCount
                    val blank = grapheme.isBlank()
                    val showRandom = !locked && !blank && safeDensity > 0 &&
                        Random(tick * 31 + index * 17 + text.length).nextInt(100) < safeDensity
                    val showOriginal = locked || (!blank && !showRandom)
                    Box {
                        Text(
                            text = grapheme,
                            style = style,
                            color = color,
                            modifier = Modifier.alpha(if (showOriginal) 1f else 0f),
                            maxLines = 1,
                            softWrap = false,
                        )
                        if (!locked && showRandom) {
                            Box(
                                modifier = Modifier.matchParentSize(),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(
                                    text = qfScrambleGlyph(tick * 131 + index * 17 + 7),
                                    style = style,
                                    color = color,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
