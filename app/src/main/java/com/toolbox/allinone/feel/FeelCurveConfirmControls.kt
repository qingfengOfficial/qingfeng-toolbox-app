package com.toolbox.allinone.feel

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * FeelCurve `slide-to-confirm`（默认：阈值 90% / 回弹 420ms / 轨道高度 52dp）：
 * 不可逆操作前拖动手柄越过阈值并锁定一次确认，提前松手回弹到起点。
 *
 * - 手柄直径 = 高度 - 8dp，行程 = 轨道宽 - 手柄 - 8dp；在绘制/布局层读取拖拽进度，不逐帧重组；
 * - 键盘：聚焦手柄后按 End / 方向键右确认，Home / Escape 回到起点；
 * - 动效关闭时拖动仍跟手，松手/确认直接吸附终点或起点，不做回弹；
 * - 用错误色语义表达危险确认（恢复默认、清空等），确认文案「已确认」停留 1600ms 后复位。
 */
@Composable
fun QfSlideToConfirmButton(
    label: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    confirmedLabel: String = "已确认",
    distancePercent: Float = 0.9f,
    springMs: Int = 420,
    height: Dp = 52.dp,
) {
    val motionEnabled = LocalMotionEnabled.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val currentOnConfirm by rememberUpdatedState(onConfirm)

    val colors = MaterialTheme.colorScheme
    val trackColor = colors.errorContainer.copy(alpha = 0.55f)
    val fillColor = colors.error.copy(alpha = 0.22f)
    val borderColor = colors.error.copy(alpha = 0.30f)
    val knobColor = colors.error
    val knobContentColor = colors.onError
    val labelColor = colors.onErrorContainer
    val focusColor = colors.primary
    val shape = RoundedCornerShape(50)
    val knob = (height - 8.dp).coerceAtLeast(36.dp)
    val inset = 4.dp
    val insetPx = with(density) { inset.toPx() }
    val knobPx = with(density) { knob.toPx() }
    val dragEase = remember { CubicBezierEasing(0.22f, 1.35f, 0.36f, 1f) }

    val x = remember { Animatable(0f) }
    val dragging = remember { mutableStateOf(false) }
    val dragX = remember { mutableFloatStateOf(0f) }
    var dragJob by remember { mutableStateOf<Job?>(null) }
    var confirmed by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(confirmed) {
        if (!confirmed) return@LaunchedEffect
        delay(1600)
        if (motionEnabled) {
            x.animateTo(0f, tween(springMs.coerceIn(200, 700), easing = dragEase))
        } else {
            x.snapTo(0f)
        }
        confirmed = false
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .clip(shape)
            .background(trackColor)
            .border(1.dp, borderColor, shape),
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val travelPx = (trackWidthPx - knobPx - insetPx * 2f).coerceAtLeast(1f)
        val thresholdRatio = distancePercent.coerceIn(0.6f, 1f)
        val displayedX: () -> Float = { if (dragging.value) dragX.floatValue else x.value }

        fun settleDrag(submit: Boolean, settledX: Float) {
            dragJob?.cancel()
            dragJob = scope.launch {
                x.snapTo(dragX.floatValue)
                dragging.value = false
                val passed = settledX / travelPx >= thresholdRatio
                if (submit && passed && !confirmed) {
                    confirmed = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (motionEnabled) {
                        x.animateTo(travelPx, tween(springMs.coerceIn(200, 700), easing = dragEase))
                    } else {
                        x.snapTo(travelPx)
                    }
                    currentOnConfirm()
                } else {
                    if (motionEnabled) {
                        x.animateTo(0f, tween(springMs.coerceIn(200, 700), easing = dragEase))
                    } else {
                        x.snapTo(0f)
                    }
                }
            }
        }

        fun confirmFromKeyboard() {
            if (!enabled || confirmed) return
            dragJob?.cancel()
            dragJob = scope.launch {
                dragging.value = false
                confirmed = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (motionEnabled) {
                    x.animateTo(travelPx, tween(springMs.coerceIn(200, 700), easing = dragEase))
                } else {
                    x.snapTo(travelPx)
                }
                currentOnConfirm()
            }
        }

        // 进度底：用 scaleX 表示已划过的行程，不改变 width。
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = ((insetPx * 2f + knobPx + displayedX()) / trackWidthPx).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(fillColor),
        )

        Text(
            text = if (confirmed) confirmedLabel else label,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = if (confirmed) {
                        1f
                    } else {
                        (1f - (displayedX() / travelPx).coerceIn(0f, 1f) * 3f).coerceIn(0f, 1f)
                    }
                },
            color = labelColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (insetPx + displayedX()).roundToInt(),
                        y = insetPx.roundToInt(),
                    )
                }
                .size(knob)
                .clip(CircleShape)
                .background(knobColor)
                .then(
                    if (focused) {
                        Modifier.border(2.dp, focusColor, CircleShape)
                    } else {
                        Modifier
                    }
                )
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (!enabled || confirmed || event.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        when (event.key) {
                            Key.DirectionRight, Key.MoveEnd -> {
                                confirmFromKeyboard()
                                true
                            }
                            Key.MoveHome, Key.Escape -> {
                                dragJob?.cancel()
                                dragJob = scope.launch {
                                    x.snapTo(displayedX())
                                    dragging.value = false
                                    if (motionEnabled) {
                                        x.animateTo(0f, tween(springMs.coerceIn(200, 700), easing = dragEase))
                                    } else {
                                        x.snapTo(0f)
                                    }
                                }
                                true
                            }
                            else -> false
                        }
                    }
                }
                .focusable(enabled = enabled)
                .semantics {
                    role = Role.Button
                    contentDescription = "滑动确认手柄：$label"
                    stateDescription = if (confirmed) confirmedLabel else "未确认"
                    onClick(label = "确认") {
                        if (!enabled || confirmed) {
                            false
                        } else {
                            confirmFromKeyboard()
                            true
                        }
                    }
                }
                .pointerInput(enabled, confirmed, travelPx, thresholdRatio, motionEnabled, springMs) {
                    if (!enabled || confirmed) return@pointerInput
                    var dragAccumulated = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragJob?.cancel()
                            dragAccumulated = if (dragging.value) dragX.floatValue else x.value
                            dragX.floatValue = dragAccumulated
                            dragging.value = true
                        },
                        onDragEnd = {
                            settleDrag(submit = true, settledX = dragAccumulated)
                        },
                        onDragCancel = {
                            settleDrag(submit = false, settledX = dragAccumulated)
                        },
                        onHorizontalDrag = { change, drag ->
                            change.consume()
                            dragAccumulated = (dragAccumulated + drag).coerceIn(0f, travelPx)
                            dragX.floatValue = dragAccumulated
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (confirmed) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = knobContentColor,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(
                    Icons.Default.ArrowForward,
                    contentDescription = null,
                    tint = knobContentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private enum class QfSubmitPhase { Idle, Shrinking, Loading, Success, Error }

/**
 * FeelCurve `submit-button`（默认：收起 300ms / 对勾 280ms / 落定 460ms / 成功停留 900ms / 呼吸开）：
 * 偏好保存等真实异步提交按钮：文字收起 → 虚线加载环 → 绿色对勾或红色叉号 → 复位。
 *
 * - 按钮盒锁定 236dp × 54dp，所有图层绝对居中，只动 opacity / scale / rotation / 颜色；
 * - [onSubmit] 真实执行后才进入成功或失败态；固定 760ms 加载窗，短请求不会闪退，长请求等待真实结果；
 * - 运行期间不再接受提交，每轮锁定自己的四段时长与 breathe；卸载时协程自动取消，不更新已卸载状态；
 * - 关闭动效时跳过收起与旋转，直接显示静态加载环/完整对勾/叉号，仍保留真实请求与成功停留。
 */
@Composable
fun QfSubmitButton(
    label: String,
    onSubmit: suspend () -> Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shrinkMs: Int = 300,
    checkMs: Int = 280,
    bounceMs: Int = 460,
    successMs: Int = 900,
    breathe: Boolean = true,
    width: Dp = 236.dp,
    height: Dp = 54.dp,
    loadingLabel: String = "正在提交",
    successLabel: String = "提交成功",
    errorLabel: String = "提交失败",
    onStart: () -> Unit = {},
    onSettled: (Boolean) -> Unit = {},
    onSuccessFinished: () -> Unit = {},
) {
    val motionEnabled = LocalMotionEnabled.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(27.dp)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val latestOnSubmit by rememberUpdatedState(onSubmit)
    val latestOnStart by rememberUpdatedState(onStart)
    val latestOnSettled by rememberUpdatedState(onSettled)
    val latestOnSuccessFinished by rememberUpdatedState(onSuccessFinished)

    var phase by remember { mutableStateOf(QfSubmitPhase.Idle) }
    var focused by remember { mutableStateOf(false) }
    var activeCheckMs by remember { mutableIntStateOf(checkMs) }
    var activeBounceMs by remember { mutableIntStateOf(bounceMs) }
    var activeBreathe by remember { mutableStateOf(breathe) }

    val idleContainer = colors.primary
    val idleContent = colors.onPrimary
    val idleBorder = if (hovered && phase == QfSubmitPhase.Idle) colors.primary.copy(alpha = 0.75f) else colors.primary
    val successContainer = Color(0xFF16A34A)
    val successContent = Color.White
    val successBorder = Color(0xFF15803D)
    val errorContainer = colors.error
    val errorContent = colors.onError
    val errorBorder = colors.error

    val containerTarget = when (phase) {
        QfSubmitPhase.Success -> successContainer
        QfSubmitPhase.Error -> errorContainer
        else -> idleContainer
    }
    val contentTarget = when (phase) {
        QfSubmitPhase.Success -> successContent
        QfSubmitPhase.Error -> errorContent
        else -> idleContent
    }
    val borderTarget = when (phase) {
        QfSubmitPhase.Success -> successBorder
        QfSubmitPhase.Error -> errorBorder
        else -> idleBorder
    }
    val colorSpec = tween<Color>(durationMillis = if (motionEnabled) 180 else 0)
    val containerColor by animateColorAsState(containerTarget, colorSpec, label = "submitContainer")
    val contentColor by animateColorAsState(contentTarget, colorSpec, label = "submitContent")
    val borderColor by animateColorAsState(borderTarget, colorSpec, label = "submitBorder")

    val pressScale by animateFloatAsState(
        targetValue = if (enabled && phase == QfSubmitPhase.Idle && pressed && motionEnabled) 0.985f else 1f,
        animationSpec = tween(durationMillis = if (motionEnabled) 90 else 0),
        label = "submitPressScale",
    )
    val labelAlpha by animateFloatAsState(
        targetValue = if (phase == QfSubmitPhase.Idle) 1f else 0f,
        animationSpec = tween(durationMillis = if (motionEnabled) shrinkMs.coerceIn(200, 500) else 0),
        label = "submitLabelAlpha",
    )
    val labelScale by animateFloatAsState(
        targetValue = if (phase == QfSubmitPhase.Idle) 1f else 0.82f,
        animationSpec = tween(durationMillis = if (motionEnabled) shrinkMs.coerceIn(200, 500) else 0),
        label = "submitLabelScale",
    )
    val successScale = remember { Animatable(1f) }
    val checkProgress = remember { Animatable(0f) }
    val errorEnter = animateFloatAsState(
        targetValue = if (phase == QfSubmitPhase.Error) 1f else 0.9f,
        animationSpec = tween(durationMillis = if (motionEnabled) 140 else 0),
        label = "submitErrorEnter",
    )

    LaunchedEffect(phase) {
        if (phase == QfSubmitPhase.Success) {
            if (motionEnabled) {
                val bounceDuration = min(activeBounceMs.coerceIn(240, 700), successMs.coerceIn(600, 1400))
                successScale.snapTo(1f)
                checkProgress.snapTo(0f)
                launch {
                    successScale.animateTo(
                        targetValue = 1f,
                        animationSpec = keyframes {
                            durationMillis = bounceDuration
                            1f at 0
                            1.05f at (bounceDuration * 0.5f).toInt()
                            1f at bounceDuration
                        },
                    )
                }
                launch {
                    checkProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = activeCheckMs.coerceIn(160, 480),
                            easing = FastOutSlowInEasing,
                        ),
                    )
                }
            } else {
                successScale.snapTo(1f)
                checkProgress.snapTo(1f)
            }
        } else {
            successScale.snapTo(1f)
            checkProgress.snapTo(0f)
        }
    }

    fun startSubmit() {
        if (!enabled || phase != QfSubmitPhase.Idle) return
        val roundShrink = shrinkMs.coerceIn(200, 500)
        val roundSuccess = successMs.coerceIn(600, 1400)
        activeCheckMs = checkMs.coerceIn(160, 480)
        activeBounceMs = bounceMs.coerceIn(240, 700)
        activeBreathe = breathe
        latestOnStart()
        phase = if (motionEnabled) QfSubmitPhase.Shrinking else QfSubmitPhase.Loading
        scope.launch {
            if (motionEnabled) {
                delay(roundShrink.toLong())
                phase = QfSubmitPhase.Loading
            }
            val loadingStartedAt = System.nanoTime()
            val result = try {
                latestOnSubmit()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                false
            }
            if (motionEnabled) {
                val elapsedMs = ((System.nanoTime() - loadingStartedAt) / 1_000_000L).coerceAtLeast(0L)
                val remain = 760L - elapsedMs
                if (remain > 0L) delay(remain)
            }
            latestOnSettled(result)
            phase = if (result) QfSubmitPhase.Success else QfSubmitPhase.Error
            delay((if (result) roundSuccess else 900).toLong())
            phase = QfSubmitPhase.Idle
            if (result) latestOnSuccessFinished()
        }
    }

    val statusText = when (phase) {
        QfSubmitPhase.Loading, QfSubmitPhase.Shrinking -> loadingLabel
        QfSubmitPhase.Success -> successLabel
        QfSubmitPhase.Error -> errorLabel
        QfSubmitPhase.Idle -> label
    }

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .then(
                if (phase == QfSubmitPhase.Success) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = successContainer.copy(alpha = 0.42f),
                        spotColor = successContainer.copy(alpha = 0.42f),
                    )
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                val s = pressScale * successScale.value
                scaleX = s
                scaleY = s
                alpha = if (enabled) 1f else 0.5f
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .then(
                if (focused) {
                    Modifier.border(2.dp, colors.onSurface, shape)
                } else {
                    Modifier
                }
            )
            .hoverable(interaction, enabled = enabled)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = { startSubmit() },
            )
            .semantics {
                role = Role.Button
                contentDescription = statusText
                stateDescription = statusText
                liveRegion = LiveRegionMode.Polite
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            modifier = Modifier
                .clearAndSetSemantics {}
                .graphicsLayer {
                    alpha = labelAlpha
                    scaleX = labelScale
                    scaleY = labelScale
                },
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.01f).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (phase == QfSubmitPhase.Loading) {
            SubmitLoadingRing(
                motionEnabled = motionEnabled,
                breathe = activeBreathe,
                tint = contentColor,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        if (phase == QfSubmitPhase.Success) {
            SubmitCheckMark(
                progress = { checkProgress.value },
                color = contentColor,
                modifier = Modifier.size(22.dp).clearAndSetSemantics {},
            )
        }
        if (phase == QfSubmitPhase.Error) {
            SubmitErrorMark(
                color = contentColor,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        alpha = errorEnter.value
                        scaleX = errorEnter.value
                        scaleY = errorEnter.value
                    }
                    .clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun SubmitLoadingRing(
    motionEnabled: Boolean,
    breathe: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val track = tint.copy(alpha = 0.28f)
    if (motionEnabled) {
        val transition = rememberInfiniteTransition(label = "submitRing")
        val spin by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "submitRingSpin",
        )
        val breathScale by transition.animateFloat(
            initialValue = 1f,
            targetValue = if (breathe) 1.055f else 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 450, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "submitRingBreathScale",
        )
        val breathAlpha by transition.animateFloat(
            initialValue = 1f,
            targetValue = if (breathe) 0.72f else 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 450, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "submitRingBreathAlpha",
        )
        Canvas(
            modifier = modifier
                .size(22.dp)
                .graphicsLayer {
                    rotationZ = spin
                    scaleX = breathScale
                    scaleY = breathScale
                    alpha = breathAlpha
                },
        ) {
            val stroke = 2.dp.toPx()
            val radius = (size.minDimension - stroke) / 2f
            drawCircle(
                color = track,
                radius = radius,
                style = Stroke(width = stroke),
            )
            drawCircle(
                color = tint,
                radius = radius,
                style = Stroke(
                    width = stroke,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f),
                ),
            )
        }
    } else {
        Canvas(modifier = modifier.size(22.dp)) {
            val stroke = 2.dp.toPx()
            val radius = (size.minDimension - stroke) / 2f
            drawCircle(
                color = track,
                radius = radius,
                style = Stroke(width = stroke),
            )
            drawCircle(
                color = tint,
                radius = radius,
                style = Stroke(
                    width = stroke,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()), 0f),
                ),
            )
        }
    }
}

@Composable
private fun SubmitCheckMark(
    progress: () -> Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val p = progress().coerceIn(0f, 1f)
        if (p <= 0f) return@Canvas
        val sx = size.width / 24f
        val sy = size.height / 24f
        val p0 = Offset(5.2f * sx, 12.4f * sy)
        val p1 = Offset(9.9f * sx, 17.1f * sy)
        val p2 = Offset(18.8f * sx, 7.4f * sy)
        val len1 = (p1 - p0).getDistance()
        val len2 = (p2 - p1).getDistance()
        val drawn = (len1 + len2) * p
        val stroke = 2.4f * sx
        if (drawn > 0f) {
            val t1 = (drawn / len1).coerceIn(0f, 1f)
            drawLine(
                color = color,
                start = p0,
                end = Offset(p0.x + (p1.x - p0.x) * t1, p0.y + (p1.y - p0.y) * t1),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            if (drawn > len1) {
                val t2 = ((drawn - len1) / len2).coerceIn(0f, 1f)
                drawLine(
                    color = color,
                    start = p1,
                    end = Offset(p1.x + (p2.x - p1.x) * t2, p1.y + (p2.y - p1.y) * t2),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun SubmitErrorMark(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 2.4f * sx
        drawLine(
            color = color,
            start = Offset(7f * sx, 7f * sy),
            end = Offset(17f * sx, 17f * sy),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(17f * sx, 7f * sy),
            end = Offset(7f * sx, 17f * sy),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}
