package com.toolbox.allinone.ui.theme

import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * R139：表单控件 / 进度指示 / 分隔线的主题化包装。
 *
 * 之前的组件层只覆盖了 Button / OutlinedButton / TextButton / FilterChip / FilledTonalButton
 * 以及 Slider / Switch；Checkbox、RadioButton、进度条、分隔线仍有大量页面直连 Material3，
 * 在 iOS / 液态玻璃 / Google / voyage 主题下会和周围 Qf 组件脱节。
 *
 * 这里统一接管默认形状、描边粗细、轨道色与按压反馈，调用方仍可显式传自己的参数覆盖。
 */
object QfControlDefaults {

    val indicatorTrackColor: Color
        @Composable get() = when (LocalThemeStyle.current) {
            ThemeStyle.GLASS -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            ThemeStyle.IOS -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            ThemeStyle.VOYAGE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.36f)
            ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
            ThemeStyle.NATIVE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        }

    val circularStrokeWidth: Dp
        @Composable get() = when (LocalThemeStyle.current) {
            ThemeStyle.GLASS -> 2.5.dp
            ThemeStyle.IOS -> 3.dp
            ThemeStyle.VOYAGE -> 2.dp
            ThemeStyle.GOOGLE -> 3.5.dp
            ThemeStyle.NATIVE -> 3.dp
        }

    val indicatorStrokeCap: StrokeCap
        @Composable get() = if (LocalThemeStyle.current == ThemeStyle.VOYAGE) StrokeCap.Butt else StrokeCap.Round

    val dividerThickness: Dp
        @Composable get() = when (LocalThemeStyle.current) {
            ThemeStyle.GLASS, ThemeStyle.IOS -> 0.6.dp
            ThemeStyle.VOYAGE -> 0.5.dp
            else -> 0.8.dp
        }

    val dividerColor: Color
        @Composable get() = when (LocalThemeStyle.current) {
            ThemeStyle.GLASS -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
            ThemeStyle.IOS -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
            ThemeStyle.VOYAGE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
            ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            ThemeStyle.NATIVE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        }

    val progressShape: androidx.compose.ui.graphics.Shape
        @Composable get() = when (LocalThemeStyle.current) {
            ThemeStyle.VOYAGE -> QfShape.extraSmall
            else -> QfShape.capsule
        }
}

@Composable
fun QfCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: CheckboxColors = CheckboxDefaults.colors(),
) {
    Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
    )
}

@Composable
fun QfRadioButton(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: RadioButtonColors = RadioButtonDefaults.colors(),
) {
    RadioButton(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
    )
}

@Composable
fun QfLinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = QfControlDefaults.indicatorTrackColor,
    strokeCap: StrokeCap = QfControlDefaults.indicatorStrokeCap,
    gapSize: Dp = (-1).dp,
    drawStopIndicator: DrawScope.() -> Unit = {},
) {
    LinearProgressIndicator(
        progress = progress,
        modifier = modifier.clip(QfControlDefaults.progressShape),
        color = color,
        trackColor = trackColor,
        strokeCap = strokeCap,
        gapSize = gapSize,
        drawStopIndicator = drawStopIndicator,
    )
}

@Composable
fun QfLinearProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = QfControlDefaults.indicatorTrackColor,
    strokeCap: StrokeCap = QfControlDefaults.indicatorStrokeCap,
) {
    LinearProgressIndicator(
        progress = progress,
        modifier = modifier.clip(QfControlDefaults.progressShape),
        color = color,
        trackColor = trackColor,
        strokeCap = strokeCap,
    )
}

@Composable
fun QfLinearProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = QfControlDefaults.indicatorTrackColor,
) {
    LinearProgressIndicator(
        modifier = modifier.clip(QfControlDefaults.progressShape),
        color = color,
        trackColor = trackColor,
        strokeCap = QfControlDefaults.indicatorStrokeCap,
    )
}

@Composable
fun QfCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = QfControlDefaults.circularStrokeWidth,
    trackColor: Color = Color.Transparent,
) {
    CircularProgressIndicator(
        modifier = modifier,
        color = color,
        strokeWidth = strokeWidth,
        trackColor = trackColor,
    )
}

@Composable
fun QfCircularProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = QfControlDefaults.circularStrokeWidth,
    trackColor: Color = Color.Transparent,
) {
    CircularProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color,
        strokeWidth = strokeWidth,
        trackColor = trackColor,
    )
}

@Composable
fun QfHorizontalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = QfControlDefaults.dividerThickness,
    color: Color = QfControlDefaults.dividerColor,
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = thickness,
        color = color,
    )
}
