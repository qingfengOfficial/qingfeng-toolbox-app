package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.BreakIterator

object QfCharacterCounterDefaults {
    /** 官方默认上限 60。 */
    const val DefaultLimit: Int = 60

    /** 官方进度过渡时长 240ms（80..800）。 */
    const val DurationMs: Int = 240
}

/** 官方计数过渡曲线 cubic-bezier(.22,.74,.22,1)。 */
private val CharacterCounterEase = CubicBezierEasing(0.22f, 0.74f, 0.22f, 1f)

/**
 * 按用户感知的「字」计数：emoji 组合、变体选择符、ZWJ 序列按一个字符算。
 * 使用系统 BreakIterator 的字素边界；极少数平台异常时退回码点计数，避免崩溃。
 */
fun countQfCharacters(text: String): Int {
    if (text.isEmpty()) return 0
    return runCatching {
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(text)
        var count = 0
        var boundary = iterator.first()
        while (boundary != BreakIterator.DONE) {
            count++
            boundary = iterator.next()
        }
        count
    }.getOrElse {
        text.codePointCount(0, text.length)
    }
}

/** 输入超过上限才算错误；刚好等于上限仍有效（与官方语义一致）。 */
fun isQfCharacterCountOver(text: String, limit: Int): Boolean =
    limit > 0 && countQfCharacters(text) > limit

/**
 * FeelCurve `character-counter`「实时字数统计」。
 *
 * 官方参数：limit=60、duration=240。进度 = min(1, 字数 / limit)，达到上限仍有效，
 * 再多一个字才转为错误色并显示「超出 N 字」，删回上限立即恢复正常。
 * 只改进度条宽度与文字颜色，不改变输入框高度；减少动效时直接落位。
 */
@Composable
fun QfCharacterCounter(
    text: String,
    limit: Int,
    modifier: Modifier = Modifier,
    durationMs: Int = QfCharacterCounterDefaults.DurationMs,
    showProgress: Boolean = true,
) {
    val safeLimit = limit.coerceIn(1, 10_000)
    val safeDuration = durationMs.coerceIn(80, 800)
    val feel = rememberFeelConfig()
    val count = countQfCharacters(text)
    val over = count > safeLimit
    val overBy = (count - safeLimit).coerceAtLeast(0)
    val fraction = (count.toFloat() / safeLimit.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = feel.tween<Float>(safeDuration, CharacterCounterEase),
        label = "characterCounterFraction",
    )
    val barColor by animateColorAsState(
        targetValue = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        animationSpec = feel.tween<Color>(safeDuration, CharacterCounterEase),
        label = "characterCounterColor",
    )
    val label = if (over) "超出 $overBy 字" else "$count / $safeLimit"
    val description = if (over) {
        "已输入 $count 字，超出上限 $safeLimit 字 $overBy 字"
    } else {
        "已输入 $count 字，上限 $safeLimit 字"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (over) error("超出上限 $overBy 字") },
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showProgress) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedFraction)
                            .clip(RoundedCornerShape(2.dp))
                            .background(barColor),
                    )
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (over) FontWeight.SemiBold else FontWeight.Normal,
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = description
                },
            )
        }
    }
}
