package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.sqrt

internal data class MagneticOffset(val x: Float, val y: Float, val ratio: Float)

/**
 * FeelCurve `magnetic-button` 官方吸附曲线：
 * 磁场中心与边界处偏移为 0，约 63% 半径处达到最大 pull，连续无奇异点。
 */
internal fun computeMagneticOffset(dx: Float, dy: Float, radius: Float, pull: Float): MagneticOffset {
    if (radius <= 0f) return MagneticOffset(0f, 0f, 1f)
    val distance = sqrt(dx * dx + dy * dy)
    if (distance >= radius) return MagneticOffset(0f, 0f, 1f)
    val ratio = distance / radius
    if (pull <= 0f) return MagneticOffset(0f, 0f, ratio)
    val peakScale = 4f / 3f * 4f.pow(1f / 3f)
    val weight = peakScale * (1f - ratio.pow(3f)) * pull / radius
    return MagneticOffset(dx * weight, dy * weight, ratio)
}

/**
 * FeelCurve `magnetic-button`（默认 radius 140 / pull 16 / stiffness 260 / damping 20 /
 * scale 1.03 / glow true；labelFollow 0.35 / touchScale 0.98 / mass 1 / falloff 3）：
 * - 指针在按钮上移动时按官方曲线把按钮朝指针方向拉动，离开后由弹簧带回原位；
 * - 内容以 0.35 比例做轻微视差，光晕 220dp 固定径向渐变按 (pointer - x) / scale 跟随指针；
 * - 悬停弹簧 360/24，光晕透明度弹簧 320/28；按下缩放 0.98，松开/失焦/离开恢复悬停缩放；
 * - 触屏不吸附、不显示光晕，只保留 0.98 按压回弹；关闭动效时全部跳到静止值；
 * - 无障碍保留原生 clickable、键盘 Space/Enter 按下态不拦截 click、2dp 焦点环。
 *
 * Android 布局适配：官方外层磁场容器为 radius×2 的正方形，在手机上会额外占掉
 * 280dp 空白；这里让按钮自身接收指针悬停/移动，磁场半径仍按官方 140dp 曲线计算，
 * 因此按钮内部靠边位置即可获得朝指针方向的轻微吸附，不改变调用方布局尺寸。
 */
@Composable
fun QfMagneticButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    radius: Dp = 140.dp,
    pull: Dp = 16.dp,
    stiffness: Float = 260f,
    damping: Float = 20f,
    hoverScale: Float = 1.03f,
    glow: Boolean = true,
    height: Dp = 56.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 32.dp),
    shape: Shape = RoundedCornerShape(999.dp),
    containerColor: Color = Color(0xFFF2F0E9),
    contentColor: Color = Color(0xFF0B0C0E),
    glowColor: Color = Color(0x57C9F45A),
    focusColor: Color = Color(0xFFC9F45A),
    content: @Composable RowScope.() -> Unit,
) {
    val motionEnabled = LocalMotionEnabled.current
    val density = LocalDensity.current
    val radiusDp = radius.coerceIn(80.dp, 220.dp)
    val pullDp = pull.coerceIn(0.dp, 36.dp)
    val radiusPx = with(density) { radiusDp.toPx() }
    val pullPx = with(density) { pullDp.toPx() }
    val stiffnessClamped = stiffness.coerceIn(60f, 600f)
    val dampingClamped = damping.coerceIn(6f, 40f)
    val hoverScaleClamped = hoverScale.coerceIn(1f, 1.1f)
    val heightClamped = height.coerceIn(44.dp, 72.dp)
    val glowActive = glow && pullPx > 0f

    val magneticSpring = spring<Float>(
        dampingRatio = (dampingClamped / (2f * sqrt(stiffnessClamped * 1f))).coerceIn(0.05f, 4f),
        stiffness = (stiffnessClamped / 1f).coerceAtLeast(1f),
    )
    val hoverSpring = spring<Float>(
        dampingRatio = (24f / (2f * sqrt(360f * 1f))).coerceIn(0.05f, 4f),
        stiffness = 360f,
    )
    val glowSpring = spring<Float>(
        dampingRatio = (28f / (2f * sqrt(320f * 1f))).coerceIn(0.05f, 4f),
        stiffness = 320f,
    )

    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(1f) }
    val glowAlpha = remember { Animatable(0f) }
    var pointerX by remember { mutableFloatStateOf(0f) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var hovered by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    val textStyle = MaterialTheme.typography.labelLarge.copy(
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.16).sp,
        color = contentColor,
    )

    fun settleToRest() {
        if (!motionEnabled) {
            scope.launch {
                hovered = false
                pressed = false
                pointerX = 0f
                pointerY = 0f
                x.snapTo(0f)
                y.snapTo(0f)
                scaleAnim.snapTo(1f)
                glowAlpha.snapTo(0f)
            }
            return
        }
        scope.launch { x.animateTo(0f, magneticSpring) }
        scope.launch { y.animateTo(0f, magneticSpring) }
        scope.launch { scaleAnim.animateTo(1f, hoverSpring) }
        scope.launch { glowAlpha.animateTo(0f, glowSpring) }
    }

    fun syncScale() {
        if (!motionEnabled) {
            scope.launch { scaleAnim.snapTo(1f) }
            return
        }
        val target = when {
            pressed -> 0.98f
            hovered -> hoverScaleClamped
            else -> 1f
        }
        scope.launch { scaleAnim.animateTo(target, hoverSpring) }
    }

    fun resetField() {
        hovered = false
        pressed = false
        pointerX = 0f
        pointerY = 0f
        settleToRest()
    }

    fun updatePointer(local: Offset, width: Float, heightPx: Float) {
        if (!motionEnabled) return
        val dx = local.x - width / 2f
        val dy = local.y - heightPx / 2f
        pointerX = dx
        pointerY = dy
        val offset = computeMagneticOffset(dx, dy, radiusPx, pullPx)
        if (pullPx > 0f) {
            scope.launch { x.animateTo(offset.x, magneticSpring) }
            scope.launch { y.animateTo(offset.y, magneticSpring) }
        }
        if (glowActive) {
            val target = if (hovered) 1f else 0.55f * (1f - offset.ratio)
            scope.launch { glowAlpha.animateTo(target, glowSpring) }
        }
    }

    LaunchedEffect(enabled, motionEnabled) {
        if (!enabled || !motionEnabled) {
            hovered = false
            pressed = false
            pointerX = 0f
            pointerY = 0f
            x.snapTo(0f)
            y.snapTo(0f)
            scaleAnim.snapTo(1f)
            glowAlpha.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .height(heightClamped)
            .graphicsLayer {
                translationX = x.value
                translationY = y.value
                scaleX = scaleAnim.value
                scaleY = scaleAnim.value
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(containerColor)
            .pointerInput(enabled, motionEnabled, radiusPx, pullPx, stiffnessClamped, dampingClamped, hoverScaleClamped, glowActive) {
                if (!enabled || !motionEnabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        val isTouch = change.type == PointerType.Touch
                        val width = size.width.toFloat()
                        val heightPx = size.height.toFloat()
                        when (event.type) {
                            PointerEventType.Enter -> {
                                if (!isTouch) {
                                    hovered = true
                                    syncScale()
                                    if (glowActive) {
                                        scope.launch { glowAlpha.animateTo(1f, glowSpring) }
                                    }
                                    updatePointer(change.position, width, heightPx)
                                }
                            }
                            PointerEventType.Move -> {
                                if (!isTouch) {
                                    if (!hovered) {
                                        hovered = true
                                        syncScale()
                                    }
                                    updatePointer(change.position, width, heightPx)
                                }
                            }
                            PointerEventType.Press -> {
                                if (!isTouch) hovered = true
                                pressed = true
                                syncScale()
                            }
                            PointerEventType.Release -> {
                                pressed = false
                                syncScale()
                            }
                            PointerEventType.Exit -> {
                                resetField()
                            }
                            else -> Unit
                        }
                    }
                }
            }
            .onFocusChanged {
                focused = it.isFocused
                if (!it.isFocused) {
                    pressed = false
                    syncScale()
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Spacebar || event.key == Key.Enter) {
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            pressed = true
                            syncScale()
                        }
                        KeyEventType.KeyUp -> {
                            pressed = false
                            syncScale()
                        }
                        else -> Unit
                    }
                }
                false
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
            }
            .clickable(
                interactionSource = interactionSource,
                indication = indication,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (focused) {
                    Modifier.border(2.dp, focusColor, shape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (glowActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(220.dp)
                    .graphicsLayer {
                        translationX = (pointerX - x.value) / scaleAnim.value
                        translationY = (pointerY - y.value) / scaleAnim.value
                        alpha = glowAlpha.value
                    }
                    .background(
                        brush = Brush.radialGradient(0f to glowColor, 0.65f to Color.Transparent),
                        shape = RoundedCornerShape(999.dp),
                    ),
            )
        }
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalTextStyle provides textStyle,
        ) {
            Row(
                modifier = Modifier
                    .padding(contentPadding)
                    .graphicsLayer {
                        translationX = x.value * 0.35f
                        translationY = y.value * 0.35f
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}
