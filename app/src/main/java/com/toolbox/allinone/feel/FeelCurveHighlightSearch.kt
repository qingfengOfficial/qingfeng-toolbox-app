package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import com.toolbox.allinone.ui.theme.LocalMotionEnabled

data class HighlightSearchParts(
    val parts: List<String>,
    val matchCount: Int,
)

/**
 * FeelCurve `highlight-search` 的字面匹配拆分：按字面转义查询词、忽略英文大小写，
 * 返回 [普通, 命中, 普通, 命中, …] 交替片段；空查询返回原文与 0 次命中。
 */
fun splitHighlightSearch(text: String, query: String): HighlightSearchParts {
    if (query.isEmpty()) return HighlightSearchParts(listOf(text), 0)
    val matches = Regex(Regex.escape(query), RegexOption.IGNORE_CASE).findAll(text).toList()
    if (matches.isEmpty()) return HighlightSearchParts(listOf(text), 0)
    val parts = ArrayList<String>(matches.size * 2 + 1)
    var last = 0
    for (match in matches) {
        parts += text.substring(last, match.range.first)
        parts += match.value
        last = match.range.last + 1
    }
    parts += text.substring(last)
    return HighlightSearchParts(parts, matches.size)
}

/**
 * FeelCurve `highlight-search`「文内高亮检索」。
 *
 * 官方默认：lift 10dp（4..16）、duration 320ms（100..1200）；命中块为行内块，
 * 背景 #FFCE61、圆角 4dp、文字 #33250B，查询词变化时逐处从 translateY(+lift) /
 * opacity 0 过渡到静止可见；关闭应用动效时跳过动画直接显示静态高亮。
 */
@Composable
fun QfHighlightSearchText(
    text: String,
    query: String,
    modifier: Modifier = Modifier,
    lift: Dp = 10.dp,
    durationMs: Int = 320,
    style: TextStyle = LocalTextStyle.current,
    markBackground: Color = Color(0xFFFFCE61),
    markColor: Color = Color(0xFF33250B),
    markCorner: Dp = 4.dp,
    maxLines: Int = 3,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val motionEnabled = LocalMotionEnabled.current
    val feel = rememberFeelConfig()
    val safeLift = lift.coerceIn(4.dp, 16.dp)
    val liftPx = with(density) { safeLift.toPx() }
    val effectiveMs = if (motionEnabled) feel.ms(durationMs.coerceIn(100, 1200)) else 0
    val result = remember(text, query) { splitHighlightSearch(text, query) }
    val inlineContent = mutableMapOf<String, InlineTextContent>()
    val builder = AnnotatedString.Builder()

    result.parts.forEachIndexed { index, part ->
        if (index % 2 == 0) {
            builder.append(part)
        } else {
            val id = "highlight_$index"
            val measured = measurer.measure(
                text = AnnotatedString(part),
                style = style,
                maxLines = 1,
                softWrap = false,
            )
            inlineContent[id] = InlineTextContent(
                Placeholder(
                    width = with(density) { measured.size.width.toSp() },
                    height = with(density) { measured.size.height.toSp() },
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                ),
            ) {
                HighlightedMark(
                    text = part,
                    queryKey = query,
                    style = style,
                    markColor = markColor,
                    markBackground = markBackground,
                    markCorner = markCorner,
                    liftPx = liftPx,
                    effectiveMs = effectiveMs,
                )
            }
            builder.appendInlineContent(id, alternateText = part)
        }
    }

    Text(
        text = builder.toAnnotatedString(),
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        inlineContent = inlineContent,
    )
}

@Composable
private fun HighlightedMark(
    text: String,
    queryKey: String,
    style: TextStyle,
    markColor: Color,
    markBackground: Color,
    markCorner: Dp,
    liftPx: Float,
    effectiveMs: Int,
) {
    val motionEnabled = LocalMotionEnabled.current
    val progress = remember { Animatable(if (motionEnabled) 0f else 1f) }

    LaunchedEffect(queryKey, motionEnabled, effectiveMs) {
        if (!motionEnabled || effectiveMs <= 0) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = effectiveMs, easing = LinearEasing),
        )
    }

    Text(
        text = text,
        modifier = Modifier
            .graphicsLayer {
                translationY = (1f - progress.value) * liftPx
                alpha = progress.value
            }
            .clip(RoundedCornerShape(markCorner))
            .background(markBackground),
        color = markColor,
        style = style,
        maxLines = 1,
        softWrap = false,
    )
}
