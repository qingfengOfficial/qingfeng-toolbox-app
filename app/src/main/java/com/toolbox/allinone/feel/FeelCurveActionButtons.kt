package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled

/**
 * FeelCurve `click-ripple`（默认：直径 220dp / 320ms）：点按位置向外扩散一圈水纹后淡出。
 *
 * - 只观察 `PointerEventPass.Initial`，不消费事件，底下原生按钮/点击语义与焦点环保持不变；
 * - 指针按在按钮内时从落点扩散，键盘 Enter/空格从中心扩散；
 * - 圆形裁切到 [shape]，避免溢出圆角；关闭动效时跳过动画；
 * - 连续点击会取消上一次动画，从新落点重新开始。
 */
@Composable
fun Modifier.feelClickRipple(
    shape: Shape = RectangleShape,
    color: Color = MaterialTheme.colorScheme.primary,
    diameter: Dp = 220.dp,
    durationMs: Int = 320,
    enabled: Boolean = true,
): Modifier {
    val motionEnabled = LocalMotionEnabled.current
    val density = LocalDensity.current
    val diameterPx = with(density) { diameter.toPx() }
    var layoutSize by remember { mutableStateOf(IntSize.Zero) }
    var origin by remember { mutableStateOf(Offset.Unspecified) }
    var rippleToken by remember { mutableIntStateOf(0) }
    val ripple = remember { Animatable(0f) }

    fun triggerRipple(at: Offset?) {
        if (!enabled) return
        val center = if (layoutSize.width > 0 && layoutSize.height > 0) {
            Offset(layoutSize.width / 2f, layoutSize.height / 2f)
        } else {
            Offset.Zero
        }
        origin = at ?: center
        rippleToken += 1
    }

    LaunchedEffect(rippleToken, motionEnabled, durationMs) {
        if (rippleToken == 0) return@LaunchedEffect
        if (!motionEnabled) {
            ripple.snapTo(0f)
            return@LaunchedEffect
        }
        ripple.snapTo(0f)
        ripple.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs.coerceIn(100, 1200),
                easing = LinearEasing,
            ),
        )
    }

    return this
        .onSizeChanged { layoutSize = it }
        .onPreviewKeyEvent { event ->
            if (enabled && event.type == KeyEventType.KeyDown &&
                (event.key == Key.Enter || event.key == Key.Spacebar ||
                    event.key == Key.NumPadEnter || event.key == Key.DirectionCenter)
            ) {
                triggerRipple(null)
            }
            false
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press) {
                        val change = event.changes.firstOrNull() ?: continue
                        triggerRipple(change.position)
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            val progress = ripple.value
            val center = origin
            if (!motionEnabled || progress <= 0f || progress >= 1f || center == Offset.Unspecified) {
                return@drawWithContent
            }
            val drawScope = this
            val clip = Path().apply {
                addOutline(shape.createOutline(drawScope.size, drawScope.layoutDirection, drawScope))
            }
            clipPath(clip) {
                drawCircle(
                    color = color.copy(alpha = 0.65f * (1f - progress)),
                    radius = diameterPx / 2f * progress,
                    center = center,
                )
            }
        }
}

/**
 * FeelCurve `moving-border-button`（默认：绕行 3s / 边框 3dp / 圆角 12dp）。
 *
 * 外侧锥形光束只在悬停、聚焦或按下时绕边框流动，内侧实心面板遮住中心，只露出
 * 一条连续的边框光带；页面移动端没有鼠标悬停时，聚焦、按下同样能点亮流光。
 * - 只动画 `rotation` 与 `transform/opacity`，不改宽度、高度与位置；
 * - 面板底色使用主题 `surface → surfaceVariant` 渐变，保证浅色/深色主题文字清晰；
 * - 关闭动效时停止旋转、压扁与波纹，保留静态光束、焦点环与点击能力；
 * - 自带 onClick 语义与 `Role.Button`，可直接放进设置页按钮行。
 */
@Composable
fun QfMovingBorderButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(12.dp),
    thickness: Dp = 3.dp,
    speedSeconds: Float = 3f,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val motionEnabled = LocalMotionEnabled.current
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val active = enabled && (hovered || focused || pressed)
    val rotation = remember { Animatable(0f) }

    LaunchedEffect(active, motionEnabled, speedSeconds) {
        if (!motionEnabled || !active) return@LaunchedEffect
        val duration = (speedSeconds.coerceIn(1f, 8f) * 1000f).toInt()
        while (true) {
            val start = ((rotation.value % 360f) + 360f) % 360f
            rotation.snapTo(start)
            rotation.animateTo(start + 360f, tween(durationMillis = duration, easing = LinearEasing))
        }
    }

    val pressScale by animateFloatAsState(
        targetValue = if (enabled && pressed && motionEnabled) 0.97f else 1f,
        animationSpec = tween(durationMillis = if (motionEnabled) 90 else 0),
        label = "movingBorderPressScale",
    )

    val beamColors = listOf(
        Color.Transparent,
        Color.Transparent,
        Color.Transparent,
        Color.Transparent,
        Color.Transparent,
        colors.primary.copy(alpha = 0.9f),
        colors.secondary,
        colors.tertiary,
        Color.White,
        Color.Transparent,
    )
    val innerBrush = remember(colors.surface, colors.surfaceVariant) {
        Brush.verticalGradient(colors = listOf(colors.surface, colors.surfaceVariant))
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = 44.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                alpha = if (enabled) 1f else 0.5f
            }
            .onFocusChanged { focused = it.isFocused }
            .shadow(
                elevation = when {
                    !enabled -> 0.dp
                    active -> 10.dp
                    else -> 4.dp
                },
                shape = shape,
                clip = false,
                ambientColor = colors.primary.copy(alpha = if (active) 0.36f else 0.18f),
                spotColor = colors.primary.copy(alpha = if (active) 0.36f else 0.18f),
            )
            .clip(shape)
            .background(colors.surfaceVariant)
            .feelClickRipple(shape = shape, color = colors.primary, enabled = enabled)
            .hoverable(interaction, enabled = enabled)
            .semantics(mergeDescendants = true) {}
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (focused) {
                    Modifier.border(2.dp, colors.primary.copy(alpha = 0.92f), shape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 外层锥形光束：绕中心旋转，内层面板遮住中心，只露出边框厚度。
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    rotate(degrees = if (motionEnabled) rotation.value else 0f, pivot = center) {
                        drawRect(
                            brush = Brush.sweepGradient(beamColors, center = center),
                            topLeft = Offset.Zero,
                            size = size,
                            alpha = when {
                                !enabled -> 0.35f
                                active -> 1f
                                else -> 0.88f
                            },
                        )
                    }
                },
        )
        CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(thickness)
                    .clip(shape)
                    .background(innerBrush)
                    .padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}
