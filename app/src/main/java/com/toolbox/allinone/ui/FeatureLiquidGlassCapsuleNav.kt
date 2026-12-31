package com.toolbox.allinone.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalHapticEnabled
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.ui.theme.LocalGlassScheme
import com.toolbox.allinone.ui.theme.LocalQfHazeState
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.QfGlassGrade
import com.toolbox.allinone.ui.theme.QfMochiMotion
import com.toolbox.allinone.ui.theme.QfSpringToken
import com.toolbox.allinone.ui.theme.qfGlassSchemeSpec
import com.toolbox.allinone.ui.theme.qfGlassSpec
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.abs

/** Module-owned tab model: visual structure is shared, colors always come from the active feature theme. */
data class FeatureLiquidGlassNavItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * Floating liquid-glass capsule for feature workspaces (reader/video).
 * It intentionally does not read MusicThemeState or the global navigation style,
 * so the shared geometry cannot couple feature palettes or settings.
 */
@Composable
fun FeatureLiquidGlassCapsuleNav(
    items: List<FeatureLiquidGlassNavItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val dark = LocalThemeDark.current
    val scheme = MaterialTheme.colorScheme
    val hazeState = LocalQfHazeState.current
    val navSpec = qfGlassSpec(QfGlassGrade.REGULAR)
    val schemeSpec = qfGlassSchemeSpec(LocalGlassScheme.current, dark)
    val haptics = LocalHapticFeedback.current
    val hapticEnabled = LocalHapticEnabled.current
    // 功能页胶囊导航栏区域左右滑动切换相邻栏目（阅读/视频共用）。
    // 松手时按「位移 ≥ 44dp 或轻扫速度达阈值」判定，不在拖拽中途突然切页。
    val swipeModifier = Modifier.pointerInput(items, selectedKey) {
        val distanceThreshold = 44.dp.toPx()
        val flingThreshold = 420.dp.toPx()
        var totalDrag = 0f
        var velocity = 0f
        var lastTime = 0L
        detectHorizontalDragGestures(
            onDragStart = {
                totalDrag = 0f
                velocity = 0f
                lastTime = 0L
            },
            onDragCancel = {
                totalDrag = 0f
                velocity = 0f
                lastTime = 0L
            },
            onDragEnd = {
                val fling = abs(velocity) >= flingThreshold
                val distance = abs(totalDrag) >= distanceThreshold
                if (fling || distance) {
                    val direction = if (fling) velocity else totalDrag
                    val currentIndex = items.indexOfFirst { it.key == selectedKey }
                    val step = if (direction < 0f) 1 else -1
                    val target = if (currentIndex >= 0) items.getOrNull(currentIndex + step) else null
                    if (target != null) {
                        if (hapticEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelect(target.key)
                    }
                }
                totalDrag = 0f
                velocity = 0f
                lastTime = 0L
            },
            onHorizontalDrag = { change, dragAmount ->
                totalDrag += dragAmount
                val now = change.uptimeMillis
                if (lastTime > 0L) {
                    val dt = (now - lastTime).coerceAtLeast(1L)
                    velocity = velocity * 0.6f + (dragAmount * 1000f / dt.toFloat()) * 0.4f
                }
                lastTime = now
            },
        )
    }
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val capsuleWidth = (screenWidth - 28).coerceIn(260, 420).dp
    val capsuleHeight = 64.dp
    val shape = RoundedCornerShape(32.dp)
    val inset = 6.dp
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    val motionEnabled = LocalMotionEnabled.current
    val motionScale = LocalMotionScale.current

    // 玻璃壳底色混入当前主题主色（随主题色变化），而不是固定中性灰白。
    // 透明度跟随当前玻璃子方案（清透/雾面/液态/深雾）与玻璃强度，避免所有方案都固定在 ~52% 遮盖。
    val shellTint = if (dark) 0.22f else 0.12f
    val alphaScale = (navSpec.surfaceAlpha / 0.52f).coerceIn(0.55f, 1.80f)
    // 导航文字可读性下限：玻璃壳至少 72% 遮盖，避免背后内容透出干扰标签。
    fun shellAlpha(base: Float): Float = (base * alphaScale).coerceIn(0.72f, 0.96f)
    val glassBrush = if (dark) {
        Brush.verticalGradient(
            listOf(
                featureGlassTint(scheme.surface, scheme.primary, shellTint).copy(alpha = shellAlpha(0.54f)),
                featureGlassTint(scheme.surfaceVariant, scheme.primary, shellTint * 0.85f).copy(alpha = shellAlpha(0.42f)),
                featureGlassTint(scheme.surface, scheme.primary, shellTint).copy(alpha = shellAlpha(0.50f)),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                featureGlassTint(Color.White, scheme.primary, shellTint).copy(alpha = shellAlpha(0.52f)),
                featureGlassTint(scheme.surface, scheme.primary, shellTint).copy(alpha = shellAlpha(0.40f)),
                featureGlassTint(scheme.surfaceVariant, scheme.primary, shellTint * 0.85f).copy(alpha = shellAlpha(0.34f)),
            ),
        )
    }
    val outlineBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.24f else 0.78f),
            featureGlassTint(scheme.outlineVariant, scheme.primary, if (dark) 0.55f else 0.40f).copy(alpha = if (dark) 0.56f else 0.50f),
            Color.White.copy(alpha = if (dark) 0.08f else 0.48f),
        ),
    )
    val selectionBrush = Brush.verticalGradient(
        listOf(
            scheme.primary.copy(alpha = if (dark) 0.36f else 0.16f),
            scheme.primaryContainer.copy(alpha = if (dark) 0.82f else 0.94f),
        ),
    )

    Box(
        modifier = modifier
            .width(capsuleWidth)
            .height(capsuleHeight)
            .shadow(
                elevation = if (dark) 12.dp else 9.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.30f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.32f else 0.17f),
            )
            .clip(shape)
            .then(
                if (hazeState != null) {
                    Modifier.hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = Color.Transparent,
                            tints = emptyList(),
                            blurRadius = navSpec.blurRadius,
                            noiseFactor = schemeSpec.noiseFactor,
                        ),
                    )
                } else Modifier
            )
            .background(glassBrush)
            .border(1.dp, outlineBrush, shape)
            .then(swipeModifier),
    ) {
        // Soft refraction highlight. It is clipped to the capsule so no square plate
        // can appear around the floating bar on light or dark themes.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.08f else 0.26f),
                            scheme.primary.copy(alpha = if (dark) 0.10f else 0.06f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tabWidth = maxWidth / items.size
            // 指示块走 Animatable + mochi Pop 弹簧，并用 graphicsLayer 位移/速度拉伸，
            // 连续切页继承速度，避免每帧 animateDpAsState + offset 触发整栏布局。
            val indicatorOffset = remember { Animatable((tabWidth * selectedIndex).value) }
            LaunchedEffect(selectedIndex, motionEnabled, motionScale, tabWidth) {
                val target = (tabWidth * selectedIndex).value
                if (motionEnabled) {
                    indicatorOffset.animateTo(target, QfMochiMotion.spec(QfSpringToken.Pop, motionScale))
                } else {
                    indicatorOffset.snapTo(target)
                }
            }
            Box(
                modifier = Modifier
                    .width(tabWidth - inset * 2)
                    .fillMaxHeight()
                    .padding(vertical = 5.dp)
                    .graphicsLayer {
                        translationX = (indicatorOffset.value + inset.value) * this.density
                        val stretch = (abs(indicatorOffset.velocity) / 900f).coerceIn(0f, 0.12f)
                        scaleX = 1f + stretch
                        scaleY = 1f - stretch * 0.12f
                    }
                    .clip(RoundedCornerShape(25.dp))
                    .background(selectionBrush)
                    .border(
                        width = 0.7.dp,
                        color = Color.White.copy(alpha = if (dark) 0.13f else 0.56f),
                        shape = RoundedCornerShape(25.dp),
                    ),
            )
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Start) {
                items.forEach { item ->
                    val active = item.key == selectedKey
                    val tint = if (active) scheme.onPrimaryContainer else scheme.onSurface.copy(alpha = 0.88f)
                    Column(
                        modifier = Modifier
                            .width(tabWidth)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember(item.key) { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (!active) {
                                    if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(item.key)
                                }
                            }
                            .semantics { selected = active },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun featureGlassTint(base: Color, tint: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = base.red + (tint.red - base.red) * f,
        green = base.green + (tint.green - base.green) * f,
        blue = base.blue + (tint.blue - base.blue) * f,
        alpha = 1f,
    )
}
