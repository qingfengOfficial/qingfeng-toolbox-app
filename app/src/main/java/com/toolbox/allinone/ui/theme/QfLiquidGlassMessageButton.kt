package com.toolbox.allinone.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.sqrt

/**
 * 液态玻璃消息按钮（单层玻璃胶囊）。
 *
 * 参考 FeelCurve 效果 liquid-glass-button（https://feelcurve.com/effects/liquid-glass-button）：
 * blur 0..36 / tint 0.04..0.32 / bounce 0..1；松手阻尼按官方映射 `36 - 22 * bounce`
 * （bounce 0.9 → 16.2，bounce 0.6 → 22.8）换算到 Compose spring。
 * 默认保留本项目参考稿的 blur 33dp / tint 0.13 / bounce 0.9；官方预设可用
 * `blur = 10.dp` + `tint/bounce = 0.09/0.2`（subtle）、`0.13/0.6`（default）、`0.19/0.9`（bold）。
 * 33px 背板模糊 + 高光边 + 按压果冻回弹 + 指针镜面高光。
 * Compose 侧用 Haze 承担真实 backdrop blur；着色、顶部光泽与 1px 高光边画在同一个玻璃面层里，
 * 下方不垫底托/第二层玻璃。按压只改整颗胶囊的 transform，不改 width/height。
 */
@Composable
fun QfLiquidGlassMessageButton(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    blur: Dp = 33.dp,
    tint: Float = 0.13f,
    bounce: Float = 0.9f,
    highlight: Boolean = true,
    icon: (@Composable () -> Unit)? = null,
) {
    val motionEnabled = LocalMotionEnabled.current
    val dark = LocalThemeDark.current
    val glassColor = Color.White
    val tintAlpha = tint.coerceIn(0.04f, 0.32f)
    val bounceValue = bounce.coerceIn(0f, 1f)
    val releaseSpring = remember(bounceValue) { liquidGlassReleaseSpring(bounceValue) }
    val shape = RoundedCornerShape(34.dp)
    val hazeState = LocalQfHazeState.current
    val density = LocalDensity.current
    val liftPx = remember(density) { with(density) { 2.dp.toPx() } }
    val arrowShiftPx = liftPx

    val pressSource = remember { MutableInteractionSource() }
    val hoverSource = remember { MutableInteractionSource() }
    val pressedByPointer by pressSource.collectIsPressedAsState()
    val hovered by hoverSource.collectIsHoveredAsState()

    var keyPressed by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var pointerInside by remember { mutableStateOf(false) }
    var highlightX by remember { mutableFloatStateOf(0.5f) }
    var highlightY by remember { mutableFloatStateOf(0.5f) }
    var layoutSize by remember { mutableStateOf(IntSize.Zero) }

    val pressed = enabled && (pressedByPointer || keyPressed)
    val press = remember { Animatable(0f) }
    val hover = animateFloatAsState(
        targetValue = if (motionEnabled && enabled && hovered) 1f else 0f,
        animationSpec = if (motionEnabled) {
            tween(durationMillis = 180, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        },
        label = "liquidGlassHover",
    )
    val highlightAlpha = animateFloatAsState(
        targetValue = if (motionEnabled && enabled && highlight && (hovered || keyPressed || pointerInside)) 0.85f else 0f,
        animationSpec = if (motionEnabled) {
            tween(durationMillis = 220, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        },
        label = "liquidGlassHighlight",
    )

    LaunchedEffect(pressed, motionEnabled, bounceValue) {
        if (!motionEnabled) {
            press.snapTo(0f)
        } else if (pressed) {
            press.animateTo(1f, pressSpring)
        } else {
            press.animateTo(0f, releaseSpring)
        }
    }

    val scrimAlpha = if (dark) 0.22f else 0.50f

    Box(
        modifier = modifier
            .widthIn(max = 304.dp)
            .fillMaxWidth()
            .height(68.dp)
            .onSizeChanged { layoutSize = it }
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0.7f)
                val p = if (motionEnabled) press.value else 0f
                val h = if (motionEnabled) hover.value else 0f
                val hoverScale = 1f + 0.02f * h
                scaleX = hoverScale * (1f + 0.05f * p)
                scaleY = hoverScale * (1f - 0.14f * p)
                translationY = -liftPx * h
                alpha = if (enabled) 1f else 0.55f
            }
            .shadow(
                elevation = if (motionEnabled) 12.dp else 4.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0xFF030712).copy(alpha = 0.45f),
                spotColor = Color(0xFF030712).copy(alpha = 0.45f),
            )
            .clip(shape)
            .pointerInput(highlight, motionEnabled, enabled) {
                if (!highlight || !motionEnabled || !enabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        when (event.type) {
                            PointerEventType.Enter,
                            PointerEventType.Move,
                            PointerEventType.Press -> {
                                val width = layoutSize.width.toFloat()
                                val height = layoutSize.height.toFloat()
                                if (width > 0f && height > 0f) {
                                    highlightX = (change.position.x / width).coerceIn(0f, 1f)
                                    highlightY = (change.position.y / height).coerceIn(0f, 1f)
                                }
                                pointerInside = true
                            }
                            PointerEventType.Exit,
                            PointerEventType.Release -> pointerInside = false
                            else -> Unit
                        }
                    }
                }
            }
            .hoverable(hoverSource, enabled = enabled)
            .onFocusChanged {
                focused = it.isFocused
                if (!it.isFocused) keyPressed = false
            }
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Spacebar || event.key == Key.Enter) {
                    when (event.type) {
                        KeyEventType.KeyDown -> keyPressed = true
                        KeyEventType.KeyUp -> keyPressed = false
                        else -> Unit
                    }
                }
                false
            }
            .semantics(mergeDescendants = true) {}
            .clickable(
                interactionSource = pressSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (focused) {
                    Modifier.border(2.dp, glassColor.copy(alpha = 0.92f), shape)
                } else {
                    Modifier
                }
            ),
    ) {
        // 唯一的玻璃面层：Haze 负责真实模糊，下面所有着色/光泽/高光边都画在这一层里。
        Box(modifier = Modifier.matchParentSize()) {
            if (hazeState != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .hazeEffect(
                            state = hazeState,
                            style = HazeStyle(
                                backgroundColor = Color.Transparent,
                                tints = emptyList(),
                                blurRadius = blur,
                                noiseFactor = 0.04f,
                            ),
                        ),
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        val corner = CornerRadius(34.dp.toPx(), 34.dp.toPx())
                        val stroke = 1.dp.toPx()
                        val half = stroke / 2f
                        // 半透明深色衬底：背景不支持模糊时文字仍然清晰，极光仍可透出。
                        drawRoundRect(
                            color = Color(0xFF030712).copy(alpha = scrimAlpha),
                            cornerRadius = corner,
                        )
                        // 155deg 白色薄霜着色。
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    glassColor.copy(alpha = tintAlpha),
                                    glassColor.copy(alpha = tintAlpha * TINT_MID_RATIO),
                                    glassColor.copy(alpha = tintAlpha * TINT_END_RATIO),
                                ),
                                start = Offset(size.width * 0.08f, 0f),
                                end = Offset(size.width * 0.92f, size.height),
                            ),
                            cornerRadius = corner,
                        )
                        // 顶部光泽：180deg + 112deg 斜向扫光，整体 0.75 透明度。
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    glassColor.copy(alpha = 0.30f * 0.75f),
                                    glassColor.copy(alpha = 0.06f * 0.75f),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = size.height * 0.62f,
                            ),
                            cornerRadius = corner,
                        )
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    glassColor.copy(alpha = 0.14f * 0.75f),
                                    Color.Transparent,
                                ),
                                start = Offset(size.width * 0.26f, size.height),
                                end = Offset(size.width * 0.51f, 0f),
                            ),
                            cornerRadius = corner,
                        )
                        // 内侧柔光 22px。
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(glassColor.copy(alpha = 0.06f), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = size.maxDimension * 0.55f,
                            ),
                            cornerRadius = corner,
                        )
                        // 顶部 1px 高光与底部 1px 反光。
                        drawLine(
                            color = glassColor.copy(alpha = 0.78f),
                            start = Offset(12.dp.toPx(), half),
                            end = Offset(size.width - 12.dp.toPx(), half),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = glassColor.copy(alpha = 0.16f),
                            start = Offset(12.dp.toPx(), size.height - half),
                            end = Offset(size.width - 12.dp.toPx(), size.height - half),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                        // 1px 实线高光边完整包住面层。
                        drawRoundRect(
                            color = glassColor.copy(alpha = 0.38f),
                            topLeft = Offset(half, half),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = CornerRadius(34.dp.toPx() - half, 34.dp.toPx() - half),
                            style = Stroke(width = stroke),
                        )
                    },
            )
        }

        // 指针镜面高光 + 边缘受光增强；坐标来自 --mx/--my 等价状态，只触发绘制不触发重组。
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = highlightAlpha.value }
                .drawBehind {
                    val cx = (if (keyPressed) 0.5f else highlightX) * size.width
                    val cy = (if (keyPressed) 0.5f else highlightY) * size.height
                    val radius = 170.dp.toPx() / 0.62f
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(glassColor.copy(alpha = 0.6f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = radius,
                        ),
                        blendMode = BlendMode.Screen,
                    )
                    val stroke = 1.dp.toPx()
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(glassColor.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = radius,
                        ),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(34.dp.toPx() - stroke / 2f, 34.dp.toPx() - stroke / 2f),
                        style = Stroke(width = stroke),
                        blendMode = BlendMode.Screen,
                    )
                },
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(glassColor.copy(alpha = 0.32f), glassColor.copy(alpha = 0.10f)),
                        ),
                    )
                    .border(1.dp, glassColor.copy(alpha = 0.34f), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(glassColor.copy(alpha = 0.62f)),
                )
                if (icon != null) {
                    icon()
                } else {
                    MessageBubbleGlyph(color = glassColor)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 17.4.sp,
                        letterSpacing = (-0.15).sp,
                        shadow = Shadow(
                            color = Color(0xFF060A16).copy(alpha = 0.32f),
                            offset = Offset(0f, 2f),
                            blurRadius = 4f,
                        ),
                    ),
                )
                Text(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 13.sp,
                        shadow = Shadow(
                            color = Color(0xFF060A16).copy(alpha = 0.26f),
                            offset = Offset(0f, 2f),
                            blurRadius = 4f,
                        ),
                    ),
                )
            }

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer {
                        val h = if (motionEnabled) hover.value else 0f
                        translationX = arrowShiftPx * h
                        alpha = 0.78f + 0.22f * h
                    }
                    .clip(CircleShape)
                    .background(glassColor.copy(alpha = 0.14f))
                    .border(1.dp, glassColor.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(glassColor.copy(alpha = 0.4f)),
                )
                ArrowGlyph(color = glassColor)
            }
        }
    }
}

// FeelCurve 官方默认着色三档比例（tint=0.13 时对应 0.13 / 0.059 / 0.098）。
private const val TINT_MID_RATIO = 0.059f / 0.13f
private const val TINT_END_RATIO = 0.098f / 0.13f

// Motion 的按压/松手弹簧按单自由度换算到 Compose spring（Compose 内部质量固定为 1）。
// 按下固定 stiffness 640 / damping 34 / mass 0.7 → stiffness 914.3 / ζ 0.803。
private val pressSpring = spring<Float>(
    dampingRatio = 34f / (2f * sqrt(640f * 0.7f)),
    stiffness = 640f / 0.7f,
    visibilityThreshold = 0.001f,
)

// 松手 stiffness 460 / mass 0.7；damping 由 FeelCurve bounce 映射：36 - 22 * bounce
// （bounce 0.9 → 16.2 → ζ 0.4514；bounce 0.6 → 22.8 → ζ 0.6353）。
private fun liquidGlassReleaseSpring(bounce: Float): SpringSpec<Float> {
    val damping = 36f - 22f * bounce.coerceIn(0f, 1f)
    val mass = 0.7f
    val stiffness = 460f
    return spring<Float>(
        dampingRatio = damping / (2f * sqrt(stiffness * mass)),
        stiffness = stiffness / mass,
        visibilityThreshold = 0.001f,
    )
}

@Composable
private fun MessageBubbleGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val width = size.width
        val height = size.height
        val bubbleHeight = height * 0.78f
        val corner = CornerRadius(6.5.dp.toPx(), 6.5.dp.toPx())
        drawRoundRect(
            color = color,
            topLeft = Offset(width * 0.04f, height * 0.06f),
            size = Size(width * 0.92f, bubbleHeight),
            cornerRadius = corner,
        )
        val tail = Path().apply {
            moveTo(width * 0.22f, height * 0.74f)
            lineTo(width * 0.16f, height * 0.96f)
            lineTo(width * 0.40f, height * 0.80f)
            close()
        }
        drawPath(tail, color)
        val dotY = height * 0.06f + bubbleHeight * 0.5f
        val dotRadius = width * 0.074f
        listOf(0.30f, 0.50f, 0.70f).forEach { fx ->
            drawCircle(
                color = Color(0xFF0B1220).copy(alpha = 0.55f),
                radius = dotRadius,
                center = Offset(width * fx, dotY),
            )
        }
    }
}

@Composable
private fun ArrowGlyph(color: Color) {
    Canvas(modifier = Modifier.size(12.dp)) {
        val stroke = 1.8.dp.toPx()
        val midY = size.height * 0.5f
        val path = Path().apply {
            moveTo(size.width * 0.16f, midY)
            lineTo(size.width * 0.84f, midY)
            moveTo(size.width * 0.52f, size.height * 0.18f)
            lineTo(size.width * 0.84f, midY)
            lineTo(size.width * 0.52f, size.height * 0.82f)
        }
        drawPath(
            path = path,
            color = color.copy(alpha = 0.95f),
            style = Stroke(
                width = stroke,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
