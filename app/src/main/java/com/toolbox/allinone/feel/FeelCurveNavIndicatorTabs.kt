package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val NavIndicatorEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

private data class QfNavTabBounds(
    val left: Float,
    val width: Float,
)

data class QfNavIndicatorTab(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
)

/**
 * FeelCurve `nav-indicator`「导航滑动指示条」（默认模式：elastic/ink 关闭）。
 *
 * 官方默认：duration 260ms（120..500）、thickness 2dp（1..4）、glow 开。
 * 单条指示条按激活标签的实测 left/width 移动，left 与 width 共用
 * cubic-bezier(.2,.8,.2,1) 同一次 260ms 过渡；首次布局、容器缩放、关闭动效时直接落位。
 * 指示条只绘制在容器内，不拦截触摸；标签保留 Role.Tab、选中语义和键盘方向键导航。
 */
@Composable
fun QfNavIndicatorTabs(
    tabs: List<QfNavIndicatorTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Int = 260,
    thickness: Dp = 2.dp,
    glow: Boolean = true,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContentColor: Color = MaterialTheme.colorScheme.primary,
    focusColor: Color = MaterialTheme.colorScheme.primary,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
) {
    if (tabs.isEmpty()) return
    val active = selectedIndex.coerceIn(0, tabs.lastIndex)
    val safeDuration = durationMs.coerceIn(120, 500)
    val safeThickness = thickness.coerceIn(1.dp, 4.dp)
    val motionEnabled = LocalMotionEnabled.current
    val feel = rememberFeelConfig()
    val effectiveMs = if (motionEnabled) feel.ms(safeDuration) else 0
    val density = LocalDensity.current
    val thicknessPx = with(density) { safeThickness.toPx() }

    val bounds = remember(tabs.size) {
        mutableStateListOf<QfNavTabBounds>().apply {
            repeat(tabs.size) { add(QfNavTabBounds(0f, 0f)) }
        }
    }
    val focusRequesters = remember(tabs.size) { List(tabs.size) { FocusRequester() } }
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    val indicatorLeft = remember { Animatable(0f) }
    val indicatorWidth = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    var lastActive by remember { mutableIntStateOf(active) }
    var lastContainerWidth by remember { mutableFloatStateOf(0f) }

    val target = bounds.getOrElse(active) { QfNavTabBounds(0f, 0f) }
    val targetLeft = target.left
    val targetWidth = target.width

    LaunchedEffect(active, targetLeft, targetWidth, containerWidthPx, effectiveMs) {
        if (targetWidth <= 0f) return@LaunchedEffect
        val resized = containerWidthPx > 0f && containerWidthPx != lastContainerWidth
        val activeChanged = active != lastActive
        if (!initialized || !activeChanged || resized || effectiveMs <= 0) {
            initialized = true
            lastActive = active
            lastContainerWidth = containerWidthPx
            indicatorLeft.snapTo(targetLeft)
            indicatorWidth.snapTo(targetWidth)
            return@LaunchedEffect
        }
        lastActive = active
        lastContainerWidth = containerWidthPx
        coroutineScope {
            launch { indicatorLeft.animateTo(targetLeft, tween(effectiveMs, easing = NavIndicatorEase)) }
            launch { indicatorWidth.animateTo(targetWidth, tween(effectiveMs, easing = NavIndicatorEase)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .onSizeChanged { containerWidthPx = it.width.toFloat() },
    ) {
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            Box(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                Row(
                    modifier = Modifier.height(44.dp).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val selected = index == active
                        val tabShape = RoundedCornerShape(8.dp)
                        val interactionSource = remember { MutableInteractionSource() }
                        var focused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .onGloballyPositioned { coords ->
                                    val rect = coords.boundsInParent()
                                    if (rect.width > 0f && index < bounds.size) {
                                        val current = bounds[index]
                                        if (current.left != rect.left || current.width != rect.width) {
                                            bounds[index] = QfNavTabBounds(rect.left, rect.width)
                                        }
                                    }
                                }
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    val next = when (event.key) {
                                        Key.DirectionRight, Key.DirectionDown -> (active + 1) % tabs.size
                                        Key.DirectionLeft, Key.DirectionUp -> (active - 1 + tabs.size) % tabs.size
                                        Key.MoveHome -> 0
                                        Key.MoveEnd -> tabs.lastIndex
                                        else -> return@onPreviewKeyEvent false
                                    }
                                    onSelect(next)
                                    runCatching { focusRequesters.getOrNull(next)?.requestFocus() }
                                    true
                                }
                                .onFocusChanged { focused = it.isFocused }
                                .focusRequester(focusRequesters[index])
                                .clip(tabShape)
                                .background(if (selected) indicatorColor.copy(alpha = 0.08f) else Color.Transparent)
                                .selectable(
                                    selected = selected,
                                    interactionSource = interactionSource,
                                    indication = LocalIndication.current,
                                    role = Role.Tab,
                                    onClick = { onSelect(index) },
                                )
                                .then(if (focused) Modifier.border(2.dp, focusColor, tabShape) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                tab.icon?.let { icon ->
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) selectedContentColor else contentColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.height(1.dp))
                                }
                                Text(
                                    text = tab.label,
                                    color = if (selected) selectedContentColor else contentColor,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            val width = indicatorWidth.value.coerceAtLeast(0f)
                            if (width <= 0f) return@drawBehind
                            val left = indicatorLeft.value
                            val y = size.height - thicknessPx
                            val radius = thicknessPx / 2f
                            if (glow) {
                                drawRoundRect(
                                    color = indicatorColor.copy(alpha = 0.22f),
                                    topLeft = Offset(left - 4.dp.toPx(), y - 4.dp.toPx()),
                                    size = Size(width + 8.dp.toPx(), thicknessPx + 8.dp.toPx()),
                                    cornerRadius = CornerRadius(radius * 4f, radius * 4f),
                                )
                                drawRoundRect(
                                    color = indicatorColor.copy(alpha = 0.50f),
                                    topLeft = Offset(left - 1.dp.toPx(), y - 1.dp.toPx()),
                                    size = Size(width + 2.dp.toPx(), thicknessPx + 2.dp.toPx()),
                                    cornerRadius = CornerRadius(radius * 2f, radius * 2f),
                                )
                            }
                            drawRoundRect(
                                color = indicatorColor,
                                topLeft = Offset(left, y),
                                size = Size(width, thicknessPx),
                                cornerRadius = CornerRadius(radius, radius),
                            )
                        },
                )
            }
        }
    }
}
