package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled

/** 官方标签浮动曲线 cubic-bezier(.2,.75,.2,1)。 */
private val FloatingLabelEase = CubicBezierEasing(0.2f, 0.75f, 0.2f, 1f)

/** 官方边框/颜色过渡曲线 ease。 */
private val FloatingBorderEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/**
 * FeelCurve `floating-label-input`「浮动标签输入框」。
 *
 * 官方默认：上浮 14dp（10..20）、时长 220ms（140..360）、浮动态标签 12sp（11..14）。
 * 空值且未聚焦时标签在输入框内垂直居中；聚焦或已有内容时上浮 14dp 并缩到 labelSize。
 * 输入框高度固定 62dp 不跳动，下方错误/说明文案占用独立行；清空失焦后标签落回原位。
 * 关闭动效时直接切换标签位置，标签通过 graphicsLayer 只走绘制层，不触发逐帧重组。
 */
@Composable
fun QfFloatingLabelInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    supportingText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    offset: Dp = 14.dp,
    durationMs: Int = 220,
    labelSize: TextUnit = 12.sp,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val lift = offset.coerceIn(10.dp, 20.dp)
    val safeDuration = durationMs.coerceIn(140, 360)
    val safeLabelSp = labelSize.value.coerceIn(11f, 14f)
    val motionEnabled = LocalMotionEnabled.current
    val feel = rememberFeelConfig()
    val effectiveMs = if (motionEnabled) feel.ms(safeDuration) else 0
    val shape = RoundedCornerShape(14.dp)

    var focused by remember { mutableStateOf(false) }
    val floated = focused || value.isNotEmpty()
    val floatProgress by animateFloatAsState(
        targetValue = if (floated) 1f else 0f,
        animationSpec = tween(effectiveMs, easing = FloatingLabelEase),
        label = "floatingLabel",
    )

    val errorColor = MaterialTheme.colorScheme.error
    val focusedColor = MaterialTheme.colorScheme.primary
    val idleBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
    val borderColor by animateColorAsState(
        targetValue = when {
            errorText != null -> errorColor
            focused -> focusedColor
            else -> idleBorder
        },
        animationSpec = tween(effectiveMs, easing = FloatingBorderEase),
        label = "floatingLabelBorder",
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            errorText != null -> errorColor
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            focused -> focusedColor
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(effectiveMs, easing = FloatingBorderEase),
        label = "floatingLabelColor",
    )

    val labelStart = if (leadingIcon != null) 48.dp else 16.dp
    val statusText = errorText ?: supportingText

    Column(modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(shape)
                .background(
                    if (enabled) MaterialTheme.colorScheme.surfaceContainerLow
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
                .border(
                    width = if (focused) 1.5.dp else 1.dp,
                    color = borderColor,
                    shape = shape,
                ),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (focused) focusedColor.copy(alpha = 0.8f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 16.dp)
                        .size(22.dp),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = labelStart, end = 12.dp, top = 27.dp, bottom = 6.dp)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics {
                        contentDescription = label
                        if (errorText != null) error(errorText)
                    },
                enabled = enabled,
                singleLine = singleLine,
                textStyle = TextStyle(
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                ),
                cursorBrush = SolidColor(focusedColor),
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                decorationBox = { innerTextField ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
                        innerTextField()
                    }
                },
            )
            Text(
                text = label,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = labelStart)
                    // 标签文字仅作视觉浮动，读屏名称统一由上方 BasicTextField 的 contentDescription 提供。
                    .clearAndSetSemantics { }
                    .graphicsLayer {
                        val progress = floatProgress
                        val ratio = safeLabelSp / 15f
                        scaleX = 1f + (ratio - 1f) * progress
                        scaleY = 1f + (ratio - 1f) * progress
                        translationY = 22.dp.toPx() - lift.toPx() * progress
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
                color = labelColor,
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (statusText != null) {
            Text(
                text = statusText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 8.dp)
                    .heightIn(min = 16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = if (errorText != null) errorColor else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
    }
}
