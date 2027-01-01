package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 周期柱状图的一根柱子。 */
data class QfPeriodBar(
    /** X 轴刻度，如「0-4时」「一」「1月」。 */
    val label: String,
    /** 驱动柱高的数值（例如听歌时长毫秒）；0 显示为空柱。 */
    val value: Float,
    /** 柱顶短数值，例如分钟数。 */
    val valueLabel: String,
    /** 选中后的补充说明，例如「12 分 30 秒 · 3 次」。 */
    val detailLabel: String = "",
    /** 自定义读屏文案；留空时由 label / valueLabel / detailLabel 组合。 */
    val accessibilityLabel: String = "",
)

object QfPeriodBarsDefaults {
    /** 官方柱图高度 60dp（40..96）。 */
    val Height: Dp = 60.dp

    /** 官方柱高过渡 320ms（160..640）。 */
    const val DurationMs: Int = 320

    /** 官方柱宽占列宽 59%。 */
    const val BarWidthFraction: Float = 0.59f
}

/** 官方曲线 cubic-bezier(.22, .74, .22, 1)。 */
private val PeriodBarsEase = CubicBezierEasing(0.22f, 0.74f, 0.22f, 1f)

private val PeriodBarShape = RoundedCornerShape(
    topStart = 6.dp,
    topEnd = 6.dp,
    bottomStart = 2.dp,
    bottomEnd = 2.dp,
)

private val PeriodBarTouchShape = RoundedCornerShape(8.dp)
private val PeriodValueHeight = 12.dp
private val PeriodTickHeight = 14.dp
private val PeriodTickGap = 4.dp
private const val PeriodGridLines = 3

/**
 * FeelCurve `period-bars`「周期柱状图」。
 *
 * 官方行为：柱子高度以 320ms cubic-bezier(.22,.74,.22,1) 过渡；柱宽 59%，
 * 顶部 6dp / 底部 2dp 圆角；默认高亮数值最大的柱，点击柱子切换选中、再点取消；
 * 选中柱使用顶部浅色到底色渐变与主色柔光（8dp 阴影模拟官方 13px 光晕），其余柱为中性色；
 * 背景 3 条等分网格线 + 底线；柱顶显示数值标签，底部显示周期刻度。
 * 减少动效时高度瞬时到位、不播放过渡。
 *
 * 适配说明：
 * - 浅色渐变与光晕从当前功能主题的 [accent] 派生，避免写死橙色污染非暖纸音乐主题；
 * - 官方 6 柱演示扩展为支持 6 / 7 / 12 柱（小时 / 星期 / 月份），10 柱以上自动收紧字号；
 * - 顶部一行显示当前选中柱的周期与补充说明，柱顶只放短数字，避免 12 月份挤爆；
 * - 点击区域为整列（含刻度与数值标签），选中写 selected 语义与 Role.Button。
 */
@Composable
fun QfPeriodBars(
    bars: List<QfPeriodBar>,
    modifier: Modifier = Modifier,
    height: Dp = QfPeriodBarsDefaults.Height,
    durationMs: Int = QfPeriodBarsDefaults.DurationMs,
    accent: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    mutedColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    unit: String = "",
    initialSelected: Int? = null,
) {
    if (bars.isEmpty()) return
    val labelsKey = bars.map { it.label }
    var selectedIndex by remember(labelsKey) {
        mutableStateOf(initialSelected?.takeIf { it in bars.indices })
    }
    val maxValue = bars.maxOfOrNull { it.value }?.takeIf { it > 0f } ?: 1f
    val peakIndex = bars.indices.maxByOrNull { bars[it].value } ?: 0
    val activeIndex = selectedIndex?.takeIf { it in bars.indices } ?: peakIndex
    val activeBar = bars.getOrNull(activeIndex)
    val highlightTop = lerp(accent, Color.White, 0.58f)
    val compact = bars.size >= 8
    val valueFontSize = if (compact) 7.sp else 8.sp
    val valueLineHeight = if (compact) 8.sp else 9.sp
    val tickFontSize = if (compact) 7.sp else 9.sp
    val tickLineHeight = if (compact) 8.sp else 10.sp
    val viewportHeight = height + PeriodValueHeight + PeriodTickHeight + PeriodTickGap + 3.dp

    Column(modifier = modifier) {
        if (activeBar != null && (activeBar.detailLabel.isNotBlank() || unit.isNotBlank())) {
            val captionLeft = buildString {
                append(activeBar.label)
                if (activeBar.detailLabel.isNotBlank()) {
                    append(" · ")
                    append(activeBar.detailLabel)
                }
            }
            val captionRight = buildString {
                if (activeBar.valueLabel.isNotBlank()) append(activeBar.valueLabel)
                if (unit.isNotBlank()) {
                    if (isNotEmpty()) append(' ')
                    append(unit)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = captionLeft,
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (captionRight.isNotBlank()) {
                    Text(
                        text = captionRight,
                        color = mutedColor,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(viewportHeight)
        ) {
            // 网格线：贴合官方 3 条等分线 + 底线，画在柱子和文字后面
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        val baseline = size.height - (PeriodTickHeight + PeriodTickGap).toPx()
                        val plotHeight = height.toPx()
                        val lineColor = mutedColor.copy(alpha = 0.16f)
                        val stroke = 1.dp.toPx()
                        for (i in 0..PeriodGridLines) {
                            val y = baseline - plotHeight * i.toFloat() / PeriodGridLines.toFloat()
                            drawLine(
                                color = lineColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = stroke,
                            )
                        }
                    }
            )
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                bars.forEachIndexed { index, bar ->
                    val isActive = index == activeIndex
                    QfPeriodBarColumn(
                        bar = bar,
                        active = isActive,
                        maxValue = maxValue,
                        accent = accent,
                        highlightTop = highlightTop,
                        inactiveColor = inactiveColor,
                        mutedColor = mutedColor,
                        height = height,
                        durationMs = durationMs,
                        valueFontSize = valueFontSize,
                        valueLineHeight = valueLineHeight,
                        tickFontSize = tickFontSize,
                        tickLineHeight = tickLineHeight,
                        unit = unit,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedIndex = if (selectedIndex == index) null else index
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QfPeriodBarColumn(
    bar: QfPeriodBar,
    active: Boolean,
    maxValue: Float,
    accent: Color,
    highlightTop: Color,
    inactiveColor: Color,
    mutedColor: Color,
    height: Dp,
    durationMs: Int,
    valueFontSize: TextUnit,
    valueLineHeight: TextUnit,
    tickFontSize: TextUnit,
    tickLineHeight: TextUnit,
    unit: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val feel = rememberFeelConfig()
    val targetFraction = if (bar.value > 0f) {
        (bar.value / maxValue).coerceIn(0f, 1f)
    } else {
        0f
    }
    val fraction = remember { Animatable(0f) }
    LaunchedEffect(targetFraction, feel.enabled, feel.scale, durationMs) {
        if (!feel.enabled) {
            fraction.snapTo(targetFraction)
        } else {
            fraction.animateTo(
                targetValue = targetFraction,
                animationSpec = tween(feel.ms(durationMs), easing = PeriodBarsEase),
            )
        }
    }
    val glowElevation by animateDpAsState(
        targetValue = if (active && bar.value > 0f) 8.dp else 0.dp,
        animationSpec = tween(feel.ms(durationMs), easing = PeriodBarsEase),
        label = "qPeriodBarGlow",
    )
    val barHeight = if (bar.value > 0f) {
        height * fraction.value.coerceIn(0f, 1f)
    } else {
        0.dp
    }
    val barColor = if (active && bar.value > 0f) accent else inactiveColor
    val barBrush: Brush = if (active && bar.value > 0f) {
        Brush.verticalGradient(listOf(highlightTop, accent))
    } else {
        SolidColor(barColor)
    }
    val readout = bar.accessibilityLabel.ifBlank {
        buildString {
            append(bar.label)
            if (bar.valueLabel.isNotBlank()) {
                append("，")
                append(bar.valueLabel)
                if (unit.isNotBlank()) append(' ').append(unit)
            }
            if (bar.detailLabel.isNotBlank()) append("，").append(bar.detailLabel)
        }
    }
    val columnModifier = modifier
        .fillMaxHeight()
        .clip(PeriodBarTouchShape)
        .clickable(
            role = Role.Button,
            onClickLabel = if (active) "取消选中 ${bar.label}" else "选中 ${bar.label}",
            onClick = onClick,
        )
        .semantics {
            contentDescription = readout
            selected = active
        }
    Column(
        modifier = columnModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(
            text = bar.valueLabel,
            color = if (active) accent else mutedColor.copy(alpha = 0.78f),
            fontSize = valueFontSize,
            lineHeight = valueLineHeight,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxWidth().height(PeriodValueHeight),
        )
        Spacer(Modifier.height(1.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(QfPeriodBarsDefaults.BarWidthFraction)
                .height(barHeight)
                .shadow(
                    elevation = glowElevation,
                    shape = PeriodBarShape,
                    clip = false,
                    ambientColor = accent.copy(alpha = 0.38f),
                    spotColor = accent.copy(alpha = 0.38f),
                )
                .clip(PeriodBarShape)
                .background(barBrush)
        )
        Spacer(Modifier.height(PeriodTickGap))
        Text(
            text = bar.label,
            color = if (active) accent else mutedColor,
            fontSize = tickFontSize,
            lineHeight = tickLineHeight,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxWidth().height(PeriodTickHeight),
        )
    }
}
