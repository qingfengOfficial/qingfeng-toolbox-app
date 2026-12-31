package com.toolbox.allinone.media

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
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
    val swipeModifier = Modifier.pointerInput(items, selectedKey) {
        val threshold = 40.dp.toPx()
        var totalDrag = 0f
        var switched = false
        detectHorizontalDragGestures(
            onDragStart = {
                totalDrag = 0f
                switched = false
            },
            onDragCancel = {
                totalDrag = 0f
                switched = false
            },
            onDragEnd = {
                totalDrag = 0f
                switched = false
            },
            onHorizontalDrag = { _, dragAmount ->
                if (!switched) {
                    totalDrag += dragAmount
                    if (abs(totalDrag) >= threshold) {
                        switched = true
                        val currentIndex = items.indexOfFirst { it.key == selectedKey }
                        val step = if (totalDrag < 0f) 1 else -1
                        val target = if (currentIndex >= 0) items.getOrNull(currentIndex + step) else null
                        if (target != null) {
                            if (hapticEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelect(target.key)
                        }
                    }
                }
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
            val animatedOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
                label = "sharedMusicStyleNavOffset",
            )
            Box(
                modifier = Modifier
                    .offset(x = animatedOffset + hPad)
                    .width(tabWidth - hPad * 2)
                    .fillMaxHeight()
                    .padding(vertical = vPad)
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
