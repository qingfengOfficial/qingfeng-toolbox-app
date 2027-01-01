package com.toolbox.allinone.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.feel.rememberFeelConfig

/**
 * 全局统一弹出菜单。
 *
 * M3 原生 DropdownMenu 使用默认小圆角容器，和 AlertDialog / ModalBottomSheet 的
 * QfPopupDefaults 圆角割裂（在 iOS / 液态玻璃主题下尤其像「方形」）。所有页面的
 * 下拉菜单 / 三点「更多」菜单都走这里，统一容器形状、表面色、阴影与内边距。
 *
 * @param minWidth 内容最小宽度，避免纯图标/短文案菜单过窄；全宽菜单可传 0.dp。
 * @param fillWidth 内容是否撑满外层 modifier 宽度（如全宽单位选择器）。
 */
@Composable
fun QfDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    minWidth: Dp = 172.dp,
    fillWidth: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(vertical = 6.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val containerColor = when (LocalThemeStyle.current) {
        ThemeStyle.VOYAGE -> QfVoyagePalette.raised(LocalThemeDark.current)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = QfPopupDefaults.dialogShape,
        containerColor = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 12.dp,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(
                modifier = Modifier
                    .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.widthIn(min = minWidth))
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                content = content,
            )
        }
    }
}

/**
 * 全局统一菜单行：48dp 最小触控高度、当前主题小圆角、按压高亮与图标软底。
 *
 * 与 M3 DropdownMenuItem 保持 text / leadingIcon / trailingIcon / enabled / onClick
 * 五个常用参数兼容，页面只需把调用名换成 QfDropdownMenuItem 即可跟随全局主题
 * （音乐模块在 MusicThemeScope 内使用时也会自动继承音乐主题配色与圆角）。
 */
@Composable
fun QfDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
) {
    val colors = MaterialTheme.colorScheme
    val feel = rememberFeelConfig()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val active = pressed && enabled
    val motionSpec: FiniteAnimationSpec<Color> = if (feel.enabled) tween<Color>(durationMillis = feel.ms(120)) else snap()
    val highlight by animateColorAsState(
        targetValue = if (active) colors.primary.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = motionSpec,
        label = "qfMenuHighlight",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.onSurface.copy(alpha = 0.38f)
            active -> colors.primary
            else -> colors.onSurface
        },
        animationSpec = motionSpec,
        label = "qfMenuTextColor",
    )
    val iconColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.onSurfaceVariant.copy(alpha = 0.30f)
            active -> colors.primary
            else -> colors.onSurfaceVariant
        },
        animationSpec = motionSpec,
        label = "qfMenuIconColor",
    )
    val iconBackdrop by animateColorAsState(
        targetValue = when {
            !enabled -> colors.onSurface.copy(alpha = 0.04f)
            active -> colors.primary.copy(alpha = 0.14f)
            else -> colors.onSurfaceVariant.copy(alpha = 0.09f)
        },
        animationSpec = motionSpec,
        label = "qfMenuIconBackdrop",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (active && feel.enabled) feel.pressScale(0.985f) else 1f,
        animationSpec = feel.pressSpec(),
        label = "qfMenuPressScale",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(QfShape.small)
            .background(highlight)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(QfShape.small)
                    .background(iconBackdrop),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides iconColor) {
                    leadingIcon()
                }
            }
            Spacer(Modifier.width(10.dp))
        }
        Box(Modifier.weight(1f)) {
            CompositionLocalProvider(
                LocalContentColor provides textColor,
                LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (enabled) FontWeight.Medium else FontWeight.Normal,
                ),
            ) {
                text()
            }
        }
        if (trailingIcon != null) {
            Spacer(Modifier.width(8.dp))
            CompositionLocalProvider(LocalContentColor provides iconColor) {
                trailingIcon()
            }
        }
    }
}
