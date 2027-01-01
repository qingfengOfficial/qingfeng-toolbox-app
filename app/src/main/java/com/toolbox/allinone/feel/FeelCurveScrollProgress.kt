package com.toolbox.allinone.feel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 读取 LazyColumn 的阅读进度：顶部为 0，滚到底部为 1。
 * 通过首项索引 + 首项已滚出行高占比估算，避免逐帧读取高频布局信息。
 */
fun LazyListState.qfScrollProgress(): Float {
    val info = layoutInfo
    val count = info.totalItemsCount
    if (count <= 0) return 0f
    if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) return 0f
    if (!canScrollForward) return 1f
    val first = info.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex }
    val itemFraction = if (first == null || first.size <= 0) {
        0f
    } else {
        (-first.offset.toFloat() / first.size.toFloat()).coerceIn(0f, 1f)
    }
    return ((firstVisibleItemIndex + itemFraction) / (count - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
}

@Composable
private fun rememberScrollProgressState(progress: () -> Float, smooth: Float): State<Float> {
    val latestProgress by rememberUpdatedState(progress)
    val motionEnabled = LocalMotionEnabled.current
    val target = remember { derivedStateOf { latestProgress().coerceIn(0f, 1f) } }
    val current = remember { mutableFloatStateOf(0f) }
    val safeSmooth = smooth.coerceIn(0.08f, 0.4f)
    LaunchedEffect(target, safeSmooth, motionEnabled) {
        if (!motionEnabled) {
            current.floatValue = target.value
            return@LaunchedEffect
        }
        snapshotFlow { target.value }.collectLatest { goal ->
            while (abs(goal - current.floatValue) > 0.0008f) {
                withFrameNanos {
                    val delta = goal - current.floatValue
                    current.floatValue = if (abs(delta) <= 0.0008f) goal else current.floatValue + delta * safeSmooth
                }
            }
            current.floatValue = goal
        }
    }
    return if (motionEnabled) current else target
}

/**
 * FeelCurve `scroll-progress-line`「滚动进度线」。
 *
 * 官方默认：height 3dp（2..6）、smooth 0.2（0.08..0.4）、glow 0.3（0..0.8）。
 * 进度线绘制在可滚动容器顶部，每帧按 smooth 向目标比例逼近，回到顶部归零、
 * 到末尾停在 100%；关闭动效时直接显示目标比例。
 */
@Composable
fun Modifier.qfScrollProgressLine(
    progress: () -> Float,
    height: Dp = 3.dp,
    smooth: Float = 0.2f,
    glow: Float = 0.3f,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = 0.12f),
    description: String = "滚动进度",
): Modifier {
    val safeHeight = height.coerceIn(2.dp, 6.dp)
    val safeSmooth = smooth.coerceIn(0.08f, 0.4f)
    val safeGlow = glow.coerceIn(0f, 0.8f)
    val progressState = rememberScrollProgressState(progress, safeSmooth)
    val density = LocalDensity.current
    val heightPx = with(density) { safeHeight.toPx() }
    val glowExtentPx = with(density) { 10.dp.toPx() }
    val glowBrush = remember(color, safeGlow, heightPx, glowExtentPx) {
        Brush.verticalGradient(
            colors = listOf(
                color.copy(alpha = safeGlow * 0.55f),
                color.copy(alpha = safeGlow * 0.18f),
                Color.Transparent,
            ),
            startY = 0f,
            endY = heightPx + glowExtentPx,
        )
    }
    return this
        .semantics {
            contentDescription = description
            progressBarRangeInfo = ProgressBarRangeInfo(progressState.value.coerceIn(0f, 1f), 0f..1f)
        }
        .drawWithContent {
            drawContent()
            val fraction = progressState.value.coerceIn(0f, 1f)
            if (trackColor.alpha > 0f) {
                drawRect(color = trackColor, topLeft = Offset.Zero, size = Size(size.width, heightPx))
            }
            if (fraction <= 0f) return@drawWithContent
            val fillWidth = size.width * fraction
            if (safeGlow > 0f) {
                drawRect(brush = glowBrush, topLeft = Offset.Zero, size = Size(fillWidth, heightPx + glowExtentPx))
            }
            drawRect(color = color, topLeft = Offset.Zero, size = Size(fillWidth, heightPx))
        }
}

@Composable
fun Modifier.qfScrollProgressLine(
    listState: LazyListState,
    height: Dp = 3.dp,
    smooth: Float = 0.2f,
    glow: Float = 0.3f,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = 0.12f),
    description: String = "滚动进度",
): Modifier = qfScrollProgressLine(
    progress = { listState.qfScrollProgress() },
    height = height,
    smooth = smooth,
    glow = glow,
    color = color,
    trackColor = trackColor,
    description = description,
)

/**
 * FeelCurve `reading-progress-ring`「阅读进度环」。
 *
 * 官方默认线宽 6dp（2..10），从正上方（-90°）顺时针绘制：
 * 圆周长 × 剩余比例对应描边偏移，这里等价为 sweep = 360° × progress。
 * 圆环中心显示四舍五入后的阅读百分比；进度直接驱动绘制，不加多余缓动。
 * 关闭动效时静态显示当前比例。
 */
@Composable
fun QfReadingProgressRing(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = 0.16f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    textSize: TextUnit = 13.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    glow: Float = 0.25f,
    description: String = "阅读进度",
) {
    val latestProgress by rememberUpdatedState(progress)
    val safeStroke = strokeWidth.coerceIn(2.dp, 10.dp)
    val safeGlow = glow.coerceIn(0f, 0.8f)
    val percent by remember {
        derivedStateOf { (latestProgress().coerceIn(0f, 1f) * 100f).roundToInt().coerceIn(0, 100) }
    }
    Box(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = description
            stateDescription = "$percent%"
            progressBarRangeInfo = ProgressBarRangeInfo(latestProgress().coerceIn(0f, 1f), 0f..1f)
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val strokePx = safeStroke.toPx()
            val glowStroke = strokePx * 1.7f
            val inset = if (safeGlow > 0f) glowStroke / 2f else strokePx / 2f
            val diameter = size.minDimension - inset * 2f
            if (diameter <= 0f) return@Canvas
            val arcSize = Size(diameter, diameter)
            val topLeft = Offset(
                x = (size.width - diameter) / 2f,
                y = (size.height - diameter) / 2f,
            )
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            val fraction = latestProgress().coerceIn(0f, 1f)
            val sweep = 360f * fraction
            if (sweep > 0f) {
                if (safeGlow > 0f) {
                    drawArc(
                        color = color.copy(alpha = safeGlow * 0.35f),
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx * 1.7f, cap = StrokeCap.Round),
                    )
                }
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = "$percent%",
            color = contentColor,
            fontSize = textSize,
            fontWeight = fontWeight,
            maxLines = 1,
        )
    }
}
