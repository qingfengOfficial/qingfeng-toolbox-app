package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.SelectableChipElevation
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton

/**
 * Theme-aware button and chip shapes.
 *
 * Material3 hard-codes Button / OutlinedButton / TextButton / FilterChip to their own token
 * shapes. These wrappers replace `shape` and use slightly tighter default padding (system wide
 * fonts / large font scale otherwise wrap labels like「GitHub 主页」inside two-column rows), while
 * colors, elevation, borders and click behavior still come from the call site.
 */
object QfButtonDefaults {

    /** Native: compact 12dp; Google: capsule; glass: full capsule; iOS: 14dp 圆角矩形; warm-paper: sharp 6dp. */
    val shape: Shape
        @Composable get() = when (LocalThemeStyle.current) {
            ThemeStyle.NATIVE -> QfShape.small
            ThemeStyle.GOOGLE -> QfShape.capsule
            ThemeStyle.GLASS -> QfShape.capsule
            // iOS 26：按钮统一胶囊形（主操作读主题 tint，次要按钮读 secondaryFill 中性灰底）。
            ThemeStyle.IOS -> QfShape.capsule
            ThemeStyle.VOYAGE -> QfShape.extraSmall
        }

    val outlinedShape: Shape
        @Composable get() = shape

    /** Text buttons keep a quieter shape so top-bar actions do not look like filled buttons. */
    val textShape: Shape
        @Composable get() = when (LocalThemeStyle.current) {
            ThemeStyle.GLASS -> QfShape.capsule
            ThemeStyle.IOS -> QfShape.capsule
            ThemeStyle.GOOGLE -> QfShape.small
            else -> QfShape.small
        }

    val chipShape: Shape
        @Composable get() = shape

    /** 比 M3 默认 24dp 略紧凑，降低宽系统字体/大字号下的按钮折行概率。 */
    val contentPadding: PaddingValues
        @Composable get() = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

    /** 文本按钮本身无底色，水平留白收至 12dp。 */
    val textContentPadding: PaddingValues
        @Composable get() = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
}

@Composable
fun QfButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = QfButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = QfButtonDefaults.contentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.qfPressScale(source, enabled = enabled),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content,
    )
}

@Composable
fun QfFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = QfButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = QfButtonDefaults.contentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.qfPressScale(source, enabled = enabled),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content,
    )
}

@Composable
fun QfOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = QfButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = QfButtonDefaults.contentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.qfPressScale(source, enabled = enabled),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content,
    )
}

@Composable
fun QfTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = QfButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = QfButtonDefaults.textContentPadding,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    TextButton(
        onClick = onClick,
        modifier = modifier.qfPressScale(source, enabled = enabled),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content,
    )
}

@Composable
fun QfFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    shape: Shape = QfButtonDefaults.chipShape,
    colors: SelectableChipColors = FilterChipDefaults.filterChipColors(),
    elevation: SelectableChipElevation? = FilterChipDefaults.filterChipElevation(),
    border: BorderStroke? = FilterChipDefaults.filterChipBorder(enabled, selected),
    horizontalArrangement: Arrangement.Horizontal = FilterChipDefaults.horizontalArrangement(),
    contentPadding: PaddingValues = FilterChipDefaults.ContentPadding,
    interactionSource: MutableInteractionSource? = null,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val hapticEnabled = LocalHapticEnabled.current
    FilterChip(
        selected = selected,
        onClick = {
            if (hapticEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        label = label,
        modifier = modifier.qfPressScale(source, enabled = enabled),
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        horizontalArrangement = horizontalArrangement,
        contentPadding = contentPadding,
        interactionSource = source,
    )
}

/** 顶栏作用域标记：QfTopAppBar 内提供 true，QfIconButton 据此切换为官方 MochiBarIconButton。 */
internal val LocalQfInTopBar = staticCompositionLocalOf { false }

/**
 * 图标按钮兼容包装：内部委托官方 mochi-compose `MochiIconButton`，
 * 沿用官方的按压形变、触感、无障碍语义与 44/48dp 触控热区。
 * 使用 Text 样式 + 透明容器，保持原先 Material3 IconButton 的无底色观感；
 * 图标颜色继承调用处的 Material3 LocalContentColor。
 */
@Composable
fun QfIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (LocalQfInTopBar.current) {
        // 官方规范：顶栏图标按钮统一使用 MochiBarIconButton（44dp 圆形栏按钮，栏内可带玻璃底）。
        MochiBarIconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            content = content,
        )
        return
    }
    val contentColor = LocalContentColor.current
    val baseColors = MochiButtonDefaults.colors(MochiButtonStyle.Text)
    MochiIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        style = MochiButtonStyle.Text,
        colors = baseColors.copy(
            content = contentColor,
            pressedContainer = contentColor.copy(alpha = 0.10f),
            glow = contentColor.copy(alpha = 0.18f),
            disabledContent = contentColor.copy(alpha = 0.38f),
        ),
        content = content,
    )
}
