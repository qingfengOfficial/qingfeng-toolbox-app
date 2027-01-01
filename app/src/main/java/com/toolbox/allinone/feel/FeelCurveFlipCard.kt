package com.toolbox.allinone.feel

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * FeelCurve `flip-card-reveal` 的 Compose 适配。
 *
 * 官方默认：flipMs 520、perspective 1000、lift 6px；ease cubic-bezier(.3,.8,.3,1)。
 * 卡片在 3D Y 轴翻面，翻到 90° 时切换正反面并抬升 -lift * sin(angle)；
 * 正反两面同时参与测量，翻面过程中高度取最大面，不发生布局跳动；
 * 不可见面清空语义，当前面保留内容语义；外层是原生按钮语义，
 * 点击/Enter/空格翻面，背面按 Escape 翻回；减少动效时直接切面。
 */
object QfFlipCardDefaults {
    const val FlipMs: Int = 520
    const val Perspective: Float = 1000f
    val Lift: Dp = 6.dp
}

private val QfFlipEase = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)

@Composable
fun QfFlipCard(
    modifier: Modifier = Modifier,
    flipMs: Int = QfFlipCardDefaults.FlipMs,
    perspective: Float = QfFlipCardDefaults.Perspective,
    lift: Dp = QfFlipCardDefaults.Lift,
    shape: Shape = RoundedCornerShape(22.dp),
    label: String? = null,
    frontDescription: String = "卡片正面，点按查看背面",
    backDescription: String = "卡片背面，点按翻回正面",
    onFlip: ((Boolean) -> Unit)? = null,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit,
) {
    val feel = rememberFeelConfig()
    val densityState = LocalDensity.current
    var flipped by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val safeFlipMs = flipMs.coerceIn(200, 1200)
    val safePerspective = perspective.coerceIn(400f, 3000f)
    val liftPx = with(densityState) { lift.coerceIn(0.dp, 24.dp).toPx() }
    val cameraDistancePx = safePerspective * densityState.density
    val angleState = animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = if (feel.enabled) tween(feel.ms(safeFlipMs), easing = QfFlipEase) else tween(0),
        label = "flipCardAngle",
    )

    fun toggle() {
        flipped = !flipped
        onFlip?.invoke(flipped)
    }

    Box(
        modifier = modifier
            .height(IntrinsicSize.Max)
            .onPreviewKeyEvent { event ->
                if (flipped && event.type == KeyEventType.KeyUp && event.key == Key.Escape) {
                    toggle()
                    true
                } else {
                    false
                }
            }
            .onFocusChanged { focused = it.isFocused }
            .border(
                BorderStroke(
                    if (focused) 2.dp else 0.dp,
                    if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                ),
                shape,
            )
            .clip(shape)
            .clickable(role = Role.Button, onClick = { toggle() })
            .semantics {
                stateDescription = if (flipped) backDescription else frontDescription
                if (label != null) contentDescription = label
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .graphicsLayer {
                    val currentAngle = angleState.value
                    rotationY = currentAngle
                    cameraDistance = cameraDistancePx
                    translationY = -liftPx * sin(currentAngle * PI / 180.0).toFloat()
                    alpha = if (currentAngle <= 90f) 1f else 0f
                }
                .then(if (!flipped) Modifier else Modifier.clearAndSetSemantics {}),
        ) {
            front()
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .graphicsLayer {
                    val currentAngle = angleState.value
                    rotationY = currentAngle - 180f
                    cameraDistance = cameraDistancePx
                    translationY = -liftPx * sin(currentAngle * PI / 180.0).toFloat()
                    alpha = if (currentAngle > 90f) 1f else 0f
                }
                .then(if (flipped) Modifier else Modifier.clearAndSetSemantics {}),
        ) {
            back()
        }
    }
}
