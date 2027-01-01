package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class QfStorageSegment(
    val label: String,
    val bytes: Long,
    val color: Color,
)

object QfStorageQuotaDefaults {
    /** 官方选中段上移 10dp（0..20）。 */
    val Lift: Dp = 10.dp

    /** 官方过渡时长 320ms（160..640）。 */
    const val DurationMs: Int = 320

    /** 官方容量条高度 44dp。 */
    val TrackHeight: Dp = 44.dp
}

/** 官方曲线 cubic-bezier(.22,.74,.22,1)。 */
private val StorageQuotaEase = CubicBezierEasing(0.22f, 0.74f, 0.22f, 1f)

/**
 * FeelCurve `storage-quota`「分段容量条」。
 *
 * 官方行为：三段容量按占比拼接，点按图例切换选中段；选中段上移 10dp 并浮起阴影，
 * 顶部同步显示该段名称 / 已用 / 总量，宽度、上移、颜色、透明度均以 320ms 过渡。
 * 与官方演示中的配额增减按钮不同，这里用于展示设备真实存储构成（已用 / 可清理 / 可用），
 * 不伪造可调配额，也不提供无意义的加减按钮。
 * 减少动效时宽度和位移瞬时到位；选中图例带 selected 语义与 44dp 触控高度。
 */
@Composable
fun QfStorageQuota(
    segments: List<QfStorageSegment>,
    totalBytes: Long,
    valueFormatter: (Long) -> String,
    modifier: Modifier = Modifier,
    initialSelected: Int = 0,
    lift: Dp = QfStorageQuotaDefaults.Lift,
    durationMs: Int = QfStorageQuotaDefaults.DurationMs,
) {
    if (segments.isEmpty()) return
    val feel = rememberFeelConfig()
    val density = LocalDensity.current
    val safeDuration = durationMs.coerceIn(160, 640)
    val safeLift = lift.coerceIn(0.dp, 20.dp)
    val liftPx = with(density) { safeLift.toPx() }
    val safeTotal = totalBytes.coerceAtLeast(1L)
    val totalLabel = totalBytes.coerceAtLeast(0L)
    val fractions = segments.map { segment ->
        (segment.bytes.coerceAtLeast(0L).toDouble() / safeTotal.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    val initialLabel = segments.getOrNull(initialSelected.coerceIn(0, segments.lastIndex))?.label
        ?: segments.first().label
    var selectedLabel by remember { mutableStateOf(initialLabel) }
    LaunchedEffect(segments.map { it.label }) {
        if (segments.none { it.label == selectedLabel }) selectedLabel = segments.first().label
    }
    val selectedIndex = segments.indexOfFirst { it.label == selectedLabel }.let { if (it >= 0) it else 0 }
    val current = segments[selectedIndex]
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val legendSelectedBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val trackDescription = segments.joinToString("，") {
        "${it.label} ${valueFormatter(it.bytes.coerceAtLeast(0L))}"
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(current.color)
            )
            Text(
                text = "${current.label} · ",
                style = MaterialTheme.typography.labelMedium,
                color = onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = valueFormatter(current.bytes.coerceAtLeast(0L)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = onSurface,
                maxLines = 1,
            )
            Text(
                text = " / ${valueFormatter(totalLabel)}",
                style = MaterialTheme.typography.labelMedium,
                color = onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = safeLift)
                .clearAndSetSemantics { contentDescription = "存储容量：$trackDescription" }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(QfStorageQuotaDefaults.TrackHeight),
                verticalAlignment = Alignment.Bottom,
            ) {
                segments.forEachIndexed { index, segment ->
                    QfStorageQuotaBar(
                        fraction = fractions.getOrElse(index) { 0f },
                        selected = index == selectedIndex,
                        liftPx = liftPx,
                        color = segment.color,
                        durationMs = safeDuration,
                        index = index,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            segments.forEachIndexed { index, segment ->
                val active = index == selectedIndex
                val legendBg by animateColorAsState(
                    targetValue = if (active) legendSelectedBg else Color.Transparent,
                    animationSpec = feel.tween<Color>(safeDuration, StorageQuotaEase),
                    label = "storageQuotaLegendBg$index",
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(legendBg)
                        .semantics { selected = active }
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "查看${segment.label}占用",
                            onClick = { selectedLabel = segment.label },
                        )
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(segment.color)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = segment.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.QfStorageQuotaBar(
    fraction: Float,
    selected: Boolean,
    liftPx: Float,
    color: Color,
    durationMs: Int,
    index: Int,
) {
    val feel = rememberFeelConfig()
    val safeFraction = fraction.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = safeFraction,
        animationSpec = feel.tween<Float>(durationMs, StorageQuotaEase),
        label = "storageQuotaWidth$index",
    )
    val animatedLift by animateFloatAsState(
        targetValue = if (selected) liftPx else 0f,
        animationSpec = feel.tween<Float>(durationMs, StorageQuotaEase),
        label = "storageQuotaLift$index",
    )
    val animatedAlpha by animateFloatAsState(
        targetValue = if (safeFraction > 0f) 1f else 0f,
        animationSpec = feel.tween<Float>(durationMs, StorageQuotaEase),
        label = "storageQuotaAlpha$index",
    )
    val shape = RoundedCornerShape(8.dp)
    val showBar = safeFraction > 0f
    Box(
        modifier = Modifier
            .weight(animatedFraction.coerceAtLeast(0.0001f))
            .fillMaxHeight()
            .padding(end = if (showBar) 2.dp else 0.dp)
            .graphicsLayer {
                translationY = animatedLift
                alpha = animatedAlpha
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .shadow(if (selected) 6.dp else 0.dp, shape, clip = false)
                .clip(shape)
                .background(color)
                .drawBehind {
                    val stripeWidth = 1.dp.toPx()
                    val period = 6.dp.toPx()
                    var x = 5.dp.toPx()
                    while (x < size.width) {
                        drawRect(
                            color = Color.White.copy(alpha = 0.26f),
                            topLeft = Offset(x, 0f),
                            size = Size(stripeWidth, size.height),
                        )
                        x += period
                    }
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                        ),
                        topLeft = Offset.Zero,
                        size = size,
                    )
                }
        )
    }
}
