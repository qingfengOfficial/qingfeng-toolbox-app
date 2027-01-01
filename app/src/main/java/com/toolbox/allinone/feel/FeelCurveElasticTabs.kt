package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val ElasticTabsEase = CubicBezierEasing(0.3f, 1f, 0.4f, 1f)

private data class ElasticTabBounds(
    val left: Float,
    val width: Float,
)

/**
 * FeelCurve `elastic-tabs`「弹性标签指示条」。
 *
 * 官方默认：duration 360ms（220..600）、stretch 10dp（2..18）、gap 4dp（2..10）；
 * 标签等宽铺满，底部 4dp 圆角指示条用 cubic-bezier(.3,1,.4,1) 先向两侧拉伸
 * stretch（总时长 45%），再回落到目标标签宽度；首次布局或关闭动效时直接落位。
 * 键盘支持左右循环、Home/End 切换并把焦点移到新标签；选中标签带 2dp 焦点环。
 */
@Composable
fun QfElasticTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Int = 360,
    stretch: Dp = 10.dp,
    gap: Dp = 4.dp,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    activeColor: Color = MaterialTheme.colorScheme.onSurface,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    focusColor: Color = MaterialTheme.colorScheme.primary,
) {
    if (tabs.isEmpty()) return
    val active = selectedIndex.coerceIn(0, tabs.lastIndex)
    val safeDuration = durationMs.coerceIn(220, 600)
    val safeStretch = stretch.coerceIn(2.dp, 18.dp)
    val safeGap = gap.coerceIn(2.dp, 10.dp)
    val density = LocalDensity.current
    val stretchPx = with(density) { safeStretch.toPx() }
    val indicatorHeight = 4.dp
    val indicatorCorner = 2.dp
    val indicatorCornerPx = with(density) { indicatorCorner.toPx() }
    val motionEnabled = LocalMotionEnabled.current
    val feel = rememberFeelConfig()
    val effectiveMs = if (motionEnabled) feel.ms(safeDuration) else 0

    val bounds = remember(tabs.size) {
        mutableStateListOf<ElasticTabBounds>().apply {
            repeat(tabs.size) { add(ElasticTabBounds(0f, 0f)) }
        }
    }
    val focusRequesters = remember(tabs.size) { List(tabs.size) { FocusRequester() } }
    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    val indicatorLeft = remember { Animatable(0f) }
    val indicatorWidth = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    var lastActive by remember { mutableIntStateOf(active) }

    val target = bounds.getOrElse(active) { ElasticTabBounds(0f, 0f) }
    val targetLeft = target.left
    val targetWidth = target.width

    LaunchedEffect(active, targetLeft, targetWidth, rowWidthPx, stretchPx, effectiveMs) {
        if (targetWidth <= 0f) return@LaunchedEffect
        val rowWidth = if (rowWidthPx > 0f) rowWidthPx else targetWidth
        if (!initialized || effectiveMs <= 0) {
            initialized = true
            lastActive = active
            indicatorLeft.snapTo(targetLeft)
            indicatorWidth.snapTo(targetWidth)
            return@LaunchedEffect
        }
        val activeChanged = active != lastActive
        lastActive = active
        if (!activeChanged) {
            indicatorLeft.snapTo(targetLeft)
            indicatorWidth.snapTo(targetWidth)
            return@LaunchedEffect
        }
        val expandedWidth = (targetWidth + stretchPx).coerceIn(0f, rowWidth)
        val expandedLeft = (targetLeft - (expandedWidth - targetWidth) / 2f)
            .coerceIn(0f, (rowWidth - expandedWidth).coerceAtLeast(0f))
        val split = (effectiveMs * 0.45f).roundToInt().coerceAtLeast(1)
        val settle = (effectiveMs - split).coerceAtLeast(1)
        coroutineScope {
            launch { indicatorLeft.animateTo(expandedLeft, tween(split, easing = ElasticTabsEase)) }
            launch { indicatorWidth.animateTo(expandedWidth, tween(split, easing = ElasticTabsEase)) }
        }
        coroutineScope {
            launch { indicatorLeft.animateTo(targetLeft, tween(settle, easing = ElasticTabsEase)) }
            launch { indicatorWidth.animateTo(targetWidth, tween(settle, easing = ElasticTabsEase)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .onSizeChanged { rowWidthPx = it.width.toFloat() }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val next = when (event.key) {
                    Key.DirectionRight -> (active + 1) % tabs.size
                    Key.DirectionLeft -> (active - 1 + tabs.size) % tabs.size
                    Key.MoveHome -> 0
                    Key.MoveEnd -> tabs.lastIndex
                    else -> return@onPreviewKeyEvent false
                }
                onSelect(next)
                runCatching { focusRequesters.getOrNull(next)?.requestFocus() }
                true
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(40.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(safeGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, label ->
                val selected = index == active
                var focused by remember { mutableStateOf(false) }
                val tabShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            val rect = coords.boundsInParent()
                            if (rect.width > 0f && index < bounds.size) {
                                val current = bounds[index]
                                if (current.left != rect.left || current.width != rect.width) {
                                    bounds[index] = ElasticTabBounds(rect.left, rect.width)
                                }
                            }
                        }
                        .onFocusChanged { focused = it.isFocused }
                        .focusRequester(focusRequesters[index])
                        .clip(tabShape)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        )
                        .then(if (focused) Modifier.border(2.dp, focusColor, tabShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (selected) activeColor else inactiveColor,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(indicatorHeight)
                .drawBehind {
                    val width = indicatorWidth.value.coerceAtLeast(0f)
                    if (width <= 0f) return@drawBehind
                    drawRoundRect(
                        color = indicatorColor,
                        topLeft = Offset(indicatorLeft.value, 0f),
                        size = Size(width, size.height),
                        cornerRadius = CornerRadius(indicatorCornerPx, indicatorCornerPx),
                    )
                },
        )
    }
}
