package com.toolbox.allinone.feel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled

object QfAccordionDefaults {
    /** 官方条目间距 6px，按 Android 密度换算为 6dp。 */
    val Gap: Dp = 6.dp

    /** 官方展开/收起时长 360ms（200..700）。 */
    const val DurationMs = 360
}

/** 官方正文高度/边框曲线 cubic-bezier(.22,1,.36,1)。 */
private val AccordionBodyEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** 官方箭头旋转曲线 cubic-bezier(.2,.8,.2,1)。 */
private val AccordionArrowEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** 官方背景/文字过渡使用 ease。 */
private val AccordionColorEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/**
 * FeelCurve `accordion`「手风琴展开」单项。
 *
 * 官方行为：点按标题展开不定高正文，单开由列表持有单一 expanded 状态并自然收起上一项；
 * 箭头 180° 同曲线旋转，正文高度用 360ms cubic-bezier(.22,1,.36,1) 过渡，透明度比高度早 60ms 结束。
 * 收起后正文不留在组合与键盘顺序中；关闭动效时直接切换，不播放中间帧。
 * 默认圆角 14dp，标题区保持至少 48dp 触控高度与 2dp 焦点环。
 */
@Composable
fun QfAccordionItem(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    durationMs: Int = QfAccordionDefaults.DurationMs,
    content: @Composable ColumnScope.() -> Unit,
) {
    val safeDuration = durationMs.coerceIn(200, 700)
    val motionEnabled = LocalMotionEnabled.current
    val feel = rememberFeelConfig()
    val effectiveMs = if (motionEnabled) feel.ms(safeDuration) else 0
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }

    val collapsedColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val expandedColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val containerColor by animateColorAsState(
        targetValue = if (expanded) expandedColor else collapsedColor,
        animationSpec = tween(effectiveMs, easing = AccordionColorEase),
        label = "accordionContainer",
    )
    val arrow by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(effectiveMs, easing = AccordionArrowEase),
        label = "accordionArrow",
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(containerColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .onFocusChanged { focused = it.isFocused }
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onToggle,
                )
                .then(
                    if (focused) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                    } else {
                        Modifier
                    }
                )
                .semantics {
                    stateDescription = if (expanded) "已展开" else "已收起"
                }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = leadingIconTint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            QfAccordionChevron(
                rotation = { arrow },
                tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val body: @Composable () -> Unit = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
            }
        }
        if (effectiveMs <= 0) {
            if (expanded) body()
        } else {
            val fadeMs = (effectiveMs - 60).coerceAtLeast(1)
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = tween(effectiveMs, easing = AccordionBodyEase),
                    expandFrom = Alignment.Top,
                ) + fadeIn(
                    animationSpec = tween(fadeMs, easing = AccordionColorEase),
                ),
                exit = shrinkVertically(
                    animationSpec = tween(effectiveMs, easing = AccordionBodyEase),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(
                    animationSpec = tween(fadeMs, easing = AccordionColorEase),
                ),
            ) { body() }
        }
    }
}

/** 官方 16 viewBox 下箭头：`m4 6 4 4 4-4`，1.6 圆头描边，展开旋转 180°。 */
@Composable
private fun QfAccordionChevron(
    rotation: () -> Float,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .size(16.dp)
            .graphicsLayer { rotationZ = rotation() },
    ) {
        val stroke = 1.6.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(
            color = tint,
            start = Offset(w * 0.25f, h * 0.375f),
            end = Offset(w * 0.5f, h * 0.625f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.625f),
            end = Offset(w * 0.75f, h * 0.375f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
