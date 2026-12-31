package com.toolbox.allinone.media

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalMotionScale
import com.toolbox.allinone.ui.theme.QfMochiMotion
import com.toolbox.allinone.ui.theme.QfSpringToken
import com.toolbox.allinone.ui.theme.QfShapes26
import kotlin.math.abs

/** A navigation item used by all feature areas that share the music module's capsule design. */
data class MusicStyledNavItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * Single source of truth for the app's music-style bottom navigation.
 * Feature modules provide their own labels/icons, while the capsule dimensions,
 * selection animation, glass layers, theme handling and native fallback remain identical.
 */
@Composable
fun MusicStyledNavBar(
    items: List<MusicStyledNavItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val isDark = LocalThemeDark.current
    val haptics = LocalHapticFeedback.current
    val hapticEnabled = LocalHapticEnabled.current
    // 底部导航栏区域左右滑动切换相邻 Tab（与主界面底栏一致的手势阈值与触感）。
    // 松手时按「位移 ≥ 44dp 或轻扫速度达阈值」判定，拖拽中途不突然切页。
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
    if (MusicThemeState.isNative()) {
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            modifier = modifier.fillMaxWidth().then(swipeModifier),
        ) {
            items.forEach { item ->
                val selected = item.key == selectedKey
                NavigationBarItem(
                    icon = { Icon(item.icon, contentDescription = item.label) },
                    label = { Text(item.label, maxLines = 1) },
                    selected = selected,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    onClick = { onSelect(item.key) },
                )
            }
        }
        return
    }

    val isIos = MusicThemeState.isIos()
    val isVoyage = MusicThemeState.isVoyage()
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val totalWidth = (screenWidth - 24.dp).coerceAtMost(390.dp)
    val shape = when {
        isVoyage -> RoundedCornerShape(20.dp)
        isIos -> MobiGlass.iosShape()
        // R125：液态玻璃档浮层走 G2 连续圆角 28dp
        else -> QfShapes26.card
    }
    val barHeight = 58.dp
    val hPad = 6.dp
    val vPad = 5.dp
    val iconSize = 20.dp
    val fontSize = 10.sp
    val sliderColor = when {
        isVoyage -> MusicVoyage.Clay
        isIos -> MobiGlass.iosSlider(isDark)
        else -> MobiGlass.slider(isDark)
    }
    val shadowAmbient = when {
        isVoyage -> Color.Black.copy(alpha = 0.08f)
        else -> MobiGlass.shadowAmbient(isDark)
    }
    val shadowSpot = when {
        isVoyage -> Color.Black.copy(alpha = 0.10f)
        else -> MobiGlass.shadowSpot(isDark)
    }
    val barBrush = if (isVoyage) MusicVoyage.panelBrush(isDark) else if (isIos) MobiGlass.iosBrush(isDark) else MobiGlass.glassBrush(isDark)

    Box(
        modifier = modifier
            .width(totalWidth)
            .height(barHeight)
            .shadow(
                elevation = if (isVoyage) 2.dp else 4.dp,
                shape = shape,
                clip = false,
                ambientColor = shadowAmbient,
                spotColor = shadowSpot,
            )
            .clip(shape)
            .musicGlassSurface(shape)
            .then(if (isVoyage) Modifier.border(1.dp, MusicVoyage.line(isDark), shape) else Modifier)
            .background(barBrush)
            .then(swipeModifier),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tabWidth = maxWidth / items.size
            val selectedIndex = items.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
            val motionEnabled = LocalMotionEnabled.current
            val motionScale = LocalMotionScale.current
            // 指示块用 Animatable + 绘制层位移/速度拉伸；连续换歌/切 Tab 继承速度。
            val indicatorOffset = remember { Animatable((tabWidth * selectedIndex).value) }
            LaunchedEffect(selectedIndex, motionEnabled, motionScale, tabWidth) {
                val target = (tabWidth * selectedIndex).value
                if (motionEnabled) {
                    indicatorOffset.animateTo(target, QfMochiMotion.spec(QfSpringToken.Control, motionScale))
                } else {
                    indicatorOffset.snapTo(target)
                }
            }
            Box(
                modifier = Modifier
                    .width(tabWidth - hPad * 2)
                    .fillMaxHeight()
                    .padding(vertical = vPad)
                    .graphicsLayer {
                        translationX = (indicatorOffset.value + hPad.value) * this.density
                        val stretch = (abs(indicatorOffset.velocity) / 900f).coerceIn(0f, 0.10f)
                        scaleX = 1f + stretch
                        scaleY = 1f - stretch * 0.12f
                    }
                    .clip(shape)
                    .background(sliderColor),
            )
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Start) {
                items.forEach { item ->
                    val active = item.key == selectedKey
                    val tint = when {
                        isVoyage && active -> MusicVoyage.Cream
                        isVoyage -> MusicVoyage.muted(isDark)
                        else -> MobiGlass.iconTint(isDark, active)
                    }
                    Column(
                        modifier = Modifier
                            .width(tabWidth)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember(item.key) { MutableInteractionSource() },
                                indication = null,
                            ) { onSelect(item.key) }
                            .semantics { this.selected = active },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(iconSize))
                        Text(
                            text = item.label,
                            color = tint,
                            fontSize = fontSize,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
