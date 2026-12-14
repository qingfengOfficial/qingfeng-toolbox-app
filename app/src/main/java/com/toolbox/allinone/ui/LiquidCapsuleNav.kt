package com.toolbox.allinone.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.theme.QfVoyagePalette
import com.toolbox.allinone.ui.theme.ThemeStyle

/**
 * 独立悬浮的液态玻璃胶囊导航：自身只占实际 tab 宽度，父级透明区域不会形成白色方框。
 */
@Composable
fun LiquidCapsuleNav(
    tabs: List<Screen>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return

    val isDark = LocalThemeDark.current
    val style = LocalThemeStyle.current
    val isVoyage = style == ThemeStyle.VOYAGE
    val isIos = style == ThemeStyle.IOS
    val isGoogle = style == ThemeStyle.GOOGLE
    val tabW = 64.dp
    val barHeight = 58.dp
    val hPad = 6.dp
    val vPad = 5.dp
    val iconSize = 24.dp
    val fontSize = 11.sp
    val shape = RoundedCornerShape(
        when {
            isGoogle -> 28.dp
            isIos -> 22.dp
            else -> 25.dp
        }
    )
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val animOffset by animateDpAsState(
        targetValue = tabW * selectedIndex,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 300f),
        label = "coolGlassOffset"
    )

    Box(
        modifier = modifier
            .width(tabW * tabs.size + hPad * 2)
            .height(barHeight)
            .shadow(
                elevation = when {
                    isVoyage -> 4.dp
                    isIos -> 0.dp
                    isGoogle -> 3.dp
                    isDark -> 12.dp
                    else -> 10.dp
                },
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.34f else 0.18f),
            )
            .clip(shape)
            .background(
                when {
                    isVoyage -> Brush.verticalGradient(
                        listOf(
                            QfVoyagePalette.raised(isDark),
                            QfVoyagePalette.card(isDark),
                        )
                    )
                    isIos -> Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        )
                    )
                    isGoogle -> Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceContainer,
                            MaterialTheme.colorScheme.surfaceContainer,
                        )
                    )
                    else -> glassBrush(isDark)
                }
            )
            .then(
                when {
                    isVoyage -> Modifier.border(
                        1.dp,
                        QfVoyagePalette.line(isDark).copy(alpha = 0.72f),
                        shape,
                    )
                    isIos -> Modifier.border(
                        0.5.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.80f),
                        shape,
                    )
                    isGoogle -> Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f),
                        shape,
                    )
                    else -> Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .offset(
                    x = animOffset + hPad,
                    // Google/M3 的选中指示器只托住图标，不包住文字；其余主题保留整格胶囊。
                    y = if (isGoogle) 4.dp else 0.dp,
                )
                .width(if (isGoogle) 56.dp else tabW - hPad * 2)
                .then(
                    if (isGoogle) {
                        Modifier.height(32.dp)
                    } else {
                        Modifier.fillMaxHeight().padding(vertical = vPad)
                    }
                )
                .clip(if (isGoogle) RoundedCornerShape(16.dp) else RoundedCornerShape(21.dp))
                .background(
                    when {
                        isVoyage -> QfVoyagePalette.accent(isDark)
                        // iOS tab bar 没有 Material 的选中色块：选中态由系统蓝图标 + 文字表达。
                        isIos -> Color.Transparent
                        isGoogle -> MaterialTheme.colorScheme.secondaryContainer
                        isDark -> Color.White.copy(alpha = 0.13f)
                        else -> Color.White.copy(alpha = 0.42f)
                    }
                )
        )

        Row(Modifier.fillMaxHeight()) {
            tabs.forEach { tab ->
                val selected = tab.route == currentRoute
                val tint = when {
                    isVoyage && selected -> QfVoyagePalette.Cream
                    isVoyage -> QfVoyagePalette.muted(isDark)
                    isIos && selected -> MaterialTheme.colorScheme.primary
                    isIos -> MaterialTheme.colorScheme.onSurfaceVariant
                    isGoogle && selected -> MaterialTheme.colorScheme.onSecondaryContainer
                    isGoogle -> MaterialTheme.colorScheme.onSurfaceVariant
                    selected -> Color(if (isDark) 0xFFFFFFFFL else 0xFF16181C).copy(alpha = 0.98f)
                    else -> Color(if (isDark) 0xFFFFFFFFL else 0xFF16181C).copy(alpha = 0.58f)
                }
                Column(
                    modifier = Modifier
                        .width(tabW)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onNavigate(tab.route) }
                        .semantics { this.selected = selected },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(tab.icon, contentDescription = tab.title, tint = tint, modifier = Modifier.size(iconSize))
                    Text(
                        text = tab.title,
                        // 选中指示器只包图标后，文字回到表面色，避免文字也泡在浅紫容器里。
                        color = if (isGoogle && selected) MaterialTheme.colorScheme.onSurface else tint,
                        fontSize = fontSize,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun glassBrush(isDark: Boolean): Brush = if (isDark) {
    Brush.verticalGradient(
        listOf(
            Color(0xD82A2E38),
            Color(0xD51B1F29),
            Color(0xD20F1218),
        )
    )
} else {
    Brush.verticalGradient(
        listOf(
            Color(0xD9F4F6FA),
            Color(0xD3E9ECF2),
            Color(0xCEE0E4EB),
        )
    )
}
