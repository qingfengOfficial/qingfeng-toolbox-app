package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 手感实验室的 12 个控件。
 *
 * 每个控件都能单独看懂：参数走 [FeelSpec]，动效开关走 [rememberFeelConfig]，
 * 触觉只在"落位/确认"这类关键节点打一次（10ms 量级，和源码一致）。
 * 控件之间不共享状态，实验室页可以任意顺序摆。
 */

/* ------------------------------------------------------------------ 1 长按确认 */

@Composable
fun HoldToConfirmDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    var done by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }
    val fill = remember { Animatable(0f) }
    val showTremble by remember { derivedStateOf { holding && fill.value > 0.55f } }
    val width by animateDpAsState(
        if (done) 50.dp else 168.dp,
        feel.tween(550, FeelSpec.springEase),
        label = "hold-width",
    )
    val check by animateFloatAsState(
        if (done) 1f else 0f,
        feel.tween(400, FeelSpec.smoothEase),
        label = "hold-check",
    )
    val scheme = MaterialTheme.colorScheme

    LaunchedEffect(done) {
        if (done) {
            delay(1400)
            done = false
            fill.snapTo(0f)
        }
    }

    Box(
        modifier
            .width(width)
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(if (done) scheme.error else scheme.surfaceVariant)
            .pointerInput(feel.enabled, feel.scale) {
                detectTapGestures(onPress = {
                    if (done) return@detectTapGestures
                    holding = true
                    // 计时协程挂在 pointerInput 的 coroutineScope 内：手势被取消/离开页面会一起取消。
                    coroutineScope {
                        val job = launch {
                            fill.animateTo(
                                1f,
                                tween(
                                    durationMillis = FeelSpec.HOLD_MS,
                                    easing = FeelSpec.holdEase,
                                ),
                            )
                            if (fill.value >= 0.999f) {
                                done = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                        holding = false
                        if (!done) {
                            fill.animateTo(
                                0f,
                                if (feel.enabled) feel.tween(FeelSpec.HOLD_RELEASE_MS, FeelSpec.strongEaseOut) else tween(0),
                            )
                        }
                    }
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        // 进度填充：scaleX 而不是 width，避免每帧测量
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .graphicsLayer { scaleX = fill.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }
                .background(scheme.error.copy(alpha = 0.18f)),
        )
        if (done) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = scheme.onError,
                modifier = Modifier.size(22.dp).graphicsLayer { alpha = check; scaleX = 0.9f + 0.1f * check; scaleY = 0.9f + 0.1f * check },
            )
        } else if (showTremble) {
            TrembleLabel("按住删除", scheme.onSurfaceVariant)
        } else {
            Text("按住删除", color = scheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun TrembleLabel(text: String, color: Color) {
    val transition = rememberInfiniteTransition(label = "tremble")
    val phase by transition.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(110, easing = LinearEasing), RepeatMode.Restart),
        label = "tremble-phase",
    )
    Text(
        text,
        color = color,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.offset(x = if (phase < 0.5f) (-0.6).dp else 0.6.dp),
    )
}

/* ------------------------------------------------------------------ 2 滑动确认 */

@Composable
fun SwipeToConfirmDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val x = remember { Animatable(0f) }
    val dragging = remember { mutableStateOf(false) }
    val dragX = remember { mutableFloatStateOf(0f) }
    val dragJob = remember { arrayOfNulls<Job>(1) }
    var confirmed by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val knob = 44.dp
    val overLimitPx = with(density) { FeelSpec.RUBBER_LIMIT_DP.dp.toPx() }

    LaunchedEffect(confirmed) {
        if (confirmed) {
            delay(1600)
            confirmed = false
            x.animateTo(0f, feel.spring())
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.surfaceVariant),
    ) {
        val limitPx = with(density) { (maxWidth - knob - 8.dp).toPx() }
        // 拖动阶段读 dragX，释放阶段读 Animatable；都只在绘制/布局层读取，不逐帧重组。
        val displayedX: () -> Float = { if (dragging.value) dragX.floatValue else x.value }

        Text(
            if (confirmed) "已确认" else "滑动确认",
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer { alpha = 0.75f - (displayedX() / limitPx).coerceIn(0f, 1f) * 0.55f },
            color = scheme.onSurfaceVariant,
            fontSize = 14.sp,
        )
        // 进度底：width 会触发布局，这里用 scaleX
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = (displayedX() / limitPx).coerceIn(0f, 1f)
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                }
                .background(scheme.primary.copy(alpha = 0.12f)),
        )
        Box(
            Modifier
                .padding(4.dp)
                .offset { IntOffset(displayedX().roundToInt(), 0) }
                .size(knob)
                .clip(CircleShape)
                .background(if (confirmed) scheme.primary else scheme.primary.copy(alpha = 0.9f))
                .pointerInput(limitPx, feel.enabled, feel.scale) {
                    var dragAccumulated = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragJob[0]?.cancel()
                            dragAccumulated = if (dragging.value) dragX.floatValue else x.value
                            dragX.floatValue = dragAccumulated
                            dragging.value = true
                        },
                        onDragEnd = {
                            dragJob[0]?.cancel()
                            val settled = dragAccumulated
                            dragJob[0] = scope.launch {
                                x.snapTo(dragX.floatValue)
                                dragging.value = false
                                if (settled >= limitPx * 0.92f) {
                                    confirmed = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (feel.enabled) x.animateTo(limitPx, feel.spring()) else x.snapTo(limitPx)
                                } else {
                                    if (feel.enabled) x.animateTo(0f, feel.spring()) else x.snapTo(0f)
                                }
                            }
                        },
                        onDragCancel = {
                            dragJob[0]?.cancel()
                            dragJob[0] = scope.launch {
                                x.snapTo(dragX.floatValue)
                                dragging.value = false
                                if (feel.enabled) x.animateTo(0f, feel.spring()) else x.snapTo(0f)
                            }
                        },
                        onHorizontalDrag = { change, drag ->
                            change.consume()
                            // TRACK 阶段直接写 float 状态，1:1 跟手，不启协程。
                            dragAccumulated = FeelSpec.rubberBand(dragAccumulated + drag, 0f, limitPx, overLimitPx)
                            dragX.floatValue = dragAccumulated
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (confirmed) "✓" else "›",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/* ------------------------------------------------------------------ 3 吸附网格 */

@Composable
fun SnapGridDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pitch = 46.dp
    val tile = 40.dp
    val pitchPx = with(density) { pitch.toPx() }
    val overPx = with(density) { 12.dp.toPx() }
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    val dragging = remember { mutableStateOf(false) }
    val dragX = remember { mutableFloatStateOf(0f) }
    val dragY = remember { mutableFloatStateOf(0f) }
    val settleJob = remember { arrayOfNulls<Job>(1) }
    val scheme = MaterialTheme.colorScheme
    val displayedX: () -> Float = { if (dragging.value) dragX.floatValue else x.value }
    val displayedY: () -> Float = { if (dragging.value) dragY.floatValue else y.value }

    fun settleGrid() {
        val cx = (dragX.floatValue / pitchPx).roundToInt().coerceIn(0, 2)
        val cy = (dragY.floatValue / pitchPx).roundToInt().coerceIn(0, 2)
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        settleJob[0]?.cancel()
        settleJob[0] = scope.launch {
            x.snapTo(dragX.floatValue)
            y.snapTo(dragY.floatValue)
            dragging.value = false
            if (feel.enabled) {
                x.animateTo(cx * pitchPx, feel.spring())
                y.animateTo(cy * pitchPx, feel.spring())
            } else {
                x.snapTo(cx * pitchPx)
                y.snapTo(cy * pitchPx)
            }
        }
    }

    Box(
        modifier
            .size(pitch * 3)
            .background(scheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
    ) {
        // 3×3 格点
        Canvas(Modifier.fillMaxSize()) {
            val step = size.width / 3f
            for (r in 0..2) for (c in 0..2) {
                drawCircle(
                    color = Color.Gray.copy(alpha = 0.28f),
                    radius = 2.5f,
                    center = Offset(step * (c + 0.5f), step * (r + 0.5f)),
                )
            }
        }
        Box(
            Modifier
                .offset {
                    IntOffset(
                        (displayedX() + 3f).roundToInt(),
                        (displayedY() + 3f).roundToInt(),
                    )
                }
                .size(tile)
                .clip(RoundedCornerShape(10.dp))
                .background(scheme.primary)
                .pointerInput(pitchPx, feel.enabled, feel.scale) {
                    var accX = 0f
                    var accY = 0f
                    detectDragGestures(
                        onDragStart = {
                            settleJob[0]?.cancel()
                            accX = if (dragging.value) dragX.floatValue else x.value
                            accY = if (dragging.value) dragY.floatValue else y.value
                            dragX.floatValue = accX
                            dragY.floatValue = accY
                            dragging.value = true
                        },
                        onDragEnd = { settleGrid() },
                        onDragCancel = { settleGrid() },
                    ) { change, drag ->
                        change.consume()
                        // TRACK 阶段直接写 float 状态，1:1 跟手，不逐事件 launch snapTo。
                        accX = FeelSpec.rubberBand(accX + drag.x, 0f, 2 * pitchPx, overPx)
                        accY = FeelSpec.rubberBand(accY + drag.y, 0f, 2 * pitchPx, overPx)
                        dragX.floatValue = accX
                        dragY.floatValue = accY
                    }
                },
        )
    }
}

/* ------------------------------------------------------------------ 4 下拉刷新 */

@Composable
fun PullRefreshDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val y = remember { Animatable(0f) }
    val dragging = remember { mutableStateOf(false) }
    val dragY = remember { mutableFloatStateOf(0f) }
    val settleJob = remember { arrayOfNulls<Job>(1) }
    var refreshing by remember { mutableStateOf(false) }
    val threshold = with(density) { 56.dp.toPx() }
    val maxPull = with(density) { 96.dp.toPx() }
    val limit = with(density) { FeelSpec.RUBBER_LIMIT_DP.dp.toPx() }
    val scheme = MaterialTheme.colorScheme
    val displayedY: () -> Float = { if (dragging.value) dragY.floatValue else y.value }
    val pullHint by remember {
        derivedStateOf {
            val currentY = if (dragging.value) dragY.floatValue else y.value
            when {
                refreshing -> "刷新中…"
                currentY > threshold * 0.55f -> "松开刷新"
                currentY > 4f -> "继续下拉"
                else -> "下拉试试"
            }
        }
    }

    LaunchedEffect(refreshing) {
        if (refreshing) {
            y.animateTo(threshold, feel.spring())
            delay(900)
            refreshing = false
            y.animateTo(0f, feel.spring())
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.surfaceVariant.copy(alpha = 0.28f))
            .pointerInput(feel.enabled, feel.scale) {
                var accY = 0f
                fun settlePull() {
                    settleJob[0]?.cancel()
                    settleJob[0] = scope.launch {
                        y.snapTo(dragY.floatValue)
                        dragging.value = false
                        if (accY >= threshold) {
                            refreshing = true
                        } else if (feel.enabled) {
                            y.animateTo(0f, feel.spring())
                        } else {
                            y.snapTo(0f)
                        }
                    }
                }
                detectVerticalDragGestures(
                    onDragStart = {
                        settleJob[0]?.cancel()
                        accY = if (dragging.value) dragY.floatValue else y.value
                        dragY.floatValue = accY
                        dragging.value = true
                    },
                    onDragEnd = { settlePull() },
                    onDragCancel = { settlePull() },
                    onVerticalDrag = { change, drag ->
                        change.consume()
                        accY = FeelSpec.rubberBand(accY + drag, 0f, maxPull, limit)
                        dragY.floatValue = accY
                    },
                )
            },
    ) {
        // 指示器：下拉越多越亮，刷新时匀速转（旋转/透明度在绘制层读取，不逐帧重组）。
        val spinState = if (refreshing) {
            val transition = rememberInfiniteTransition(label = "pull-spin")
            transition.animateFloat(
                0f,
                360f,
                infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
                label = "pull-angle",
            )
        } else {
            null
        }
        Icon(
            Icons.Default.Refresh,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(22.dp)
                .graphicsLayer {
                    rotationZ = spinState?.value ?: 0f
                    alpha = if (refreshing) 1f else (displayedY() / threshold).coerceIn(0f, 1f)
                },
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = 38.dp, start = 14.dp, end = 14.dp)
                .graphicsLayer { translationY = displayedY() },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(4) { index ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(scheme.surface.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        "列表项 ${index + 1}",
                        modifier = Modifier.padding(start = 12.dp),
                        fontSize = 12.sp,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                pullHint,
                fontSize = 11.sp,
                color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

/* ------------------------------------------------------------------ 5 刻度旋钮 */

@Composable
fun DetentDialDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val size = 168.dp
    val sizePx = with(density) { size.toPx() }
    val radius = sizePx / 2f * 0.78f
    var value by remember { mutableIntStateOf(5) }
    val turn = remember { Animatable(angleOf(value)) }
    val dragging = remember { mutableStateOf(false) }
    val dragAngle = remember { mutableFloatStateOf(angleOf(value)) }
    val dragJob = remember { arrayOfNulls<Job>(1) }
    val scheme = MaterialTheme.colorScheme
    val hapticOnDetent = LocalHapticFeedback.current

    fun nearestValue(deg: Float): Int = (((deg + 135f) / 27f).roundToInt()).coerceIn(0, 10)

    fun settle() {
        dragJob[0]?.cancel()
        dragJob[0] = scope.launch {
            turn.snapTo(dragAngle.floatValue)
            dragging.value = false
            if (feel.enabled) turn.animateTo(angleOf(value), feel.spring()) else turn.snapTo(angleOf(value))
        }
    }

    Box(
        modifier
            .size(size)
            .pointerInput(feel.enabled, feel.scale) {
                detectDragGestures(
                    onDragStart = {
                        dragJob[0]?.cancel()
                        dragAngle.floatValue = turn.value
                        dragging.value = true
                    },
                    onDragEnd = { settle() },
                    onDragCancel = { settle() },
                ) { change, _ ->
                    change.consume()
                    val p = change.position
                    val dx = p.x - sizePx / 2f
                    val dy = p.y - sizePx / 2f
                    var deg = Math.toDegrees(atan2(dx.toDouble(), (-dy).toDouble())).toFloat()
                    if (deg < -180f) deg += 360f
                    val clamped = deg.coerceIn(-135f, 135f)
                    val next = nearestValue(clamped)
                    if (next != value) {
                        value = next
                        if (feel.enabled) hapticOnDetent.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    // 拖动只跟指针 32%，直接写 float 状态（不逐事件 launch snapTo），松手才吸附到刻度。
                    val detent = angleOf(next)
                    val follow = if (feel.enabled) FeelSpec.DETENT_FOLLOW else 0f
                    dragAngle.floatValue = detent + (clamped - detent) * follow
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            // 底座弧
            drawArc(
                color = scheme.outlineVariant.copy(alpha = 0.5f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = 2f, cap = StrokeCap.Round),
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
            )
            val presentedAngle = if (dragging.value) dragAngle.floatValue else turn.value
            for (i in 0..10) {
                val a = Math.toRadians(angleOf(i).toDouble() + presentedAngle)
                val cx = center.x + (sin(a) * radius).toFloat()
                val cy = center.y - (cos(a) * radius).toFloat()
                val on = i <= value
                drawCircle(
                    color = if (on) scheme.primary else scheme.outline.copy(alpha = 0.45f),
                    radius = if (i == value) 5.5f else 3f,
                    center = Offset(cx, cy),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            Text("档", fontSize = 11.sp, color = scheme.onSurfaceVariant)
        }
    }
}

private fun angleOf(v: Int): Float = -135f + v * 27f

/* ------------------------------------------------------------------ 6 里程表 */

@Composable
fun OdometerDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    var value by remember { mutableIntStateOf(8) }
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StepButton(Icons.Default.Remove) { value = (value - 1).coerceIn(0, 99) }
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            ReelDigit(value / 10, feel)
            ReelDigit(value % 10, feel)
        }
        StepButton(Icons.Default.Add) { value = (value + 1).coerceIn(0, 99) }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ReelDigit(target: Int, feel: FeelConfig) {
    var shown by remember { mutableIntStateOf(target) }
    var previous by remember { mutableIntStateOf(target) }
    val p = remember { Animatable(1f) }
    val line = 46.dp
    val linePx = with(LocalDensity.current) { line.toPx() }

    LaunchedEffect(target) {
        if (target == shown) return@LaunchedEffect
        previous = shown
        shown = target
        p.snapTo(0f)
        p.animateTo(1f, tween(feel.ms(420), easing = FeelSpec.odometerEase))
    }

    Box(
        Modifier
            .height(line)
            .width(26.dp)
            .clip(RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .offset { IntOffset(0, (-p.value * linePx).roundToInt()) }
                .graphicsLayer { },
        ) {
            Text(
                "$previous",
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.height(line),
            )
            Text(
                "$shown",
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.height(line),
            )
        }
    }
}

/* ------------------------------------------------------------------ 7 缺口滑块 */

@Composable
fun NotchSliderDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val scope = rememberCoroutineScope()
    var value by remember { mutableFloatStateOf(2f) }
    val pos = remember { Animatable(2f / 5f) }
    val dragging = remember { mutableStateOf(false) }
    val dragPos = remember { mutableFloatStateOf(2f / 5f) }
    val moveJob = remember { arrayOfNulls<Job>(1) }
    val scheme = MaterialTheme.colorScheme
    val stops = 5

    fun targetFor(frac: Float) = (frac * stops).roundToInt().coerceIn(0, stops)

    fun settleSlider() {
        val snapValue = targetFor(dragPos.floatValue).toFloat()
        value = snapValue
        moveJob[0]?.cancel()
        moveJob[0] = scope.launch {
            pos.snapTo(dragPos.floatValue)
            dragging.value = false
            if (feel.enabled) pos.animateTo(snapValue / stops, feel.spring()) else pos.snapTo(snapValue / stops)
        }
    }

    val displayedPos: () -> Float = { if (dragging.value) dragPos.floatValue else pos.value }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(feel.enabled, feel.scale) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width).coerceIn(0f, 1f)
                    value = targetFor(frac).toFloat()
                    moveJob[0]?.cancel()
                    moveJob[0] = scope.launch {
                        if (feel.enabled) pos.animateTo(frac, feel.tween(260, FeelSpec.smoothEase)) else pos.snapTo(frac)
                    }
                }
            }
            .pointerInput(feel.enabled, feel.scale) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        moveJob[0]?.cancel()
                        dragPos.floatValue = pos.value
                        dragging.value = true
                    },
                    onDragEnd = { settleSlider() },
                    onDragCancel = { settleSlider() },
                    onHorizontalDrag = { change, drag ->
                        change.consume()
                        // 直接写 float 状态 1:1 跟手，不逐事件 launch snapTo。
                        val next = (dragPos.floatValue + drag / size.width.toFloat()).coerceIn(0f, 1f)
                        dragPos.floatValue = next
                        val nextValue = targetFor(next).toFloat()
                        if (nextValue != value) value = nextValue
                    },
                )
            },
    ) {
        val knobPx = with(LocalDensity.current) { (maxWidth - 24.dp).toPx() }
        Canvas(Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            drawRoundRect(
                color = scheme.surfaceVariant,
                topLeft = Offset(0f, cy - 3f),
                size = Size(size.width, 6f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f),
            )
            drawRoundRect(
                color = scheme.primary,
                topLeft = Offset(0f, cy - 3f),
                size = Size(size.width * displayedPos(), 6f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f),
            )
            for (i in 0..stops) {
                val cx = size.width * (i / stops.toFloat())
                val on = i <= value
                drawCircle(
                    color = if (on) scheme.primary else scheme.outline.copy(alpha = 0.5f),
                    radius = if (i == value.toInt()) 3f else 2f,
                    center = Offset(cx.coerceIn(3f, size.width - 3f), cy),
                )
            }
        }
        Box(
            Modifier
                .offset { IntOffset((displayedPos() * knobPx).roundToInt(), 0) }
                .size(24.dp)
                .align(Alignment.CenterStart)
                .clip(CircleShape)
                .background(scheme.primary),
        )
        Text(
            "${value.toInt()} / $stops",
            modifier = Modifier.align(Alignment.CenterEnd),
            fontSize = 11.sp,
            color = scheme.onSurfaceVariant,
        )
    }
}

/* ------------------------------------------------------------------ 8 鹅卵石评分 */

@Composable
fun PebbleRatingDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val scope = rememberCoroutineScope()
    var rating by remember { mutableIntStateOf(3) }
    var popped by remember { mutableIntStateOf(-1) }
    val pop = remember { Animatable(1f) }
    val scheme = MaterialTheme.colorScheme

    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (i in 0 until 5) {
            val selected = i < rating
            val scale = if (i == popped) pop.value else 1f
            Box(
                Modifier
                    .size(44.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(CircleShape)
                    .background(if (selected) scheme.primary else scheme.surfaceVariant)
                    .clickable {
                        rating = i + 1
                        popped = i
                        scope.launch {
                            pop.snapTo(1f)
                            pop.animateTo(1.4f, tween(feel.ms(150), easing = FeelSpec.pebbleEase))
                            pop.animateTo(1f, tween(feel.ms(230), easing = FeelSpec.pebbleEase))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${i + 1}",
                    color = if (selected) Color.White else scheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/* ------------------------------------------------------------------ 9 点赞爆发 */

@Composable
fun LikeBurstDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var liked by remember { mutableStateOf(false) }
    val burst = remember { Animatable(0f) }
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier.size(132.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            if (burst.value > 0f) {
                // 光环：1 → 1.55 倍，透明度归零
                drawCircle(
                    color = scheme.primary.copy(alpha = (1f - burst.value) * 0.55f),
                    radius = 26.dp.toPx() + 16.dp.toPx() * burst.value,
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
                // 粒子：6 个方向
                for (i in 0 until 6) {
                    val a = Math.toRadians((i * 60).toDouble())
                    val d = 34.dp.toPx() * burst.value
                    drawCircle(
                        color = scheme.primary.copy(alpha = (1f - burst.value) * 0.8f),
                        radius = 2.5.dp.toPx(),
                        center = Offset(center.x + (cos(a) * d).toFloat(), center.y + (sin(a) * d).toFloat()),
                    )
                }
            }
        }
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .clickable {
                    liked = !liked
                    scope.launch {
                        burst.snapTo(0f)
                        burst.animateTo(
                            1f,
                            tween(feel.ms(if (liked) 520 else 240), easing = FeelSpec.smoothEase),
                        )
                    }
                    if (liked) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.Favorite,
                contentDescription = null,
                tint = if (liked) scheme.error else scheme.outline,
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer {
                        val kick = 1f + 0.28f * sin(burst.value * Math.PI).toFloat()
                        scaleX = kick
                        scaleY = kick
                    },
            )
        }
    }
}

/* ------------------------------------------------------------------ 10 复制按钮 */

@Composable
fun CopyMorphDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    var copied by remember { mutableStateOf(false) }
    val shift by animateFloatAsState(if (copied) 1f else 0f, feel.tween(400, FeelSpec.springEase), label = "copy-shift")
    val check by animateFloatAsState(if (copied) 1f else 0f, feel.tween(350, FeelSpec.smoothEase), label = "copy-check")
    val scheme = MaterialTheme.colorScheme

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    Box(
        modifier
            .width(132.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (copied) scheme.primary else scheme.surfaceVariant)
            .clickable { copied = true },
        contentAlignment = Alignment.Center,
    ) {
        // 文字上滑换行：位移用 graphicsLayer，不引发布局
        Text(
            "复制链接",
            color = if (copied) Color.Transparent else scheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.graphicsLayer { translationY = -18f.dp.toPx() * shift; alpha = 1f - shift },
        )
        Text(
            "已复制",
            color = Color.White.copy(alpha = check),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.graphicsLayer { translationY = 18f.dp.toPx() * (1f - check) },
        )
    }
}

/* ------------------------------------------------------------------ 11 摇铃开关 */

@Composable
fun BellToggleDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(false) }
    val swing = remember { Animatable(0f) }
    val scheme = MaterialTheme.colorScheme

    LaunchedEffect(on) {
        swing.snapTo(0f)
        if (!feel.enabled) return@LaunchedEffect
        val total = feel.ms(760)
        swing.animateTo(
            0f,
            keyframes {
                durationMillis = total
                0f at 0
                (-18f) at (total * 0.16f).toInt()
                14f at (total * 0.39f).toInt()
                (-8f) at (total * 0.63f).toInt()
                0f at total
            },
        )
    }

    Box(
        modifier
            .size(112.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surfaceVariant.copy(alpha = if (on) 0.5f else 0.3f))
            .clickable { on = !on },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Notifications,
                contentDescription = null,
                tint = if (on) scheme.primary else scheme.onSurfaceVariant,
                modifier = Modifier
                    .size(32.dp)
                    .graphicsLayer {
                        rotationZ = swing.value
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.1f)
                    },
            )
            Text(
                if (on) "已开启" else "已关闭",
                fontSize = 11.sp,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/* ------------------------------------------------------------------ 12 报错抖动 */

@Composable
fun CodeShakeDemo(modifier: Modifier = Modifier) {
    val feel = rememberFeelConfig()
    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    val scheme = MaterialTheme.colorScheme
    var runs by remember { mutableIntStateOf(0) }

    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.surfaceVariant.copy(alpha = 0.45f))
            .clickable {
                runs++
                if (!feel.enabled) return@clickable
                scope.launch {
                    val total = feel.ms(320)
                    x.animateTo(
                        0f,
                        keyframes {
                            durationMillis = total
                            0f at 0
                            (-4f) at (total * 0.19f).toInt()
                            3f at (total * 0.44f).toInt()
                            (-2f) at (total * 0.69f).toInt()
                            0f at total
                        },
                    )
                }
            }
            .padding(14.dp),
    ) {
        Column(
            Modifier.graphicsLayer { translationX = x.value.dp.toPx() },
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text("fun deleteAll() {", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = scheme.onSurfaceVariant)
            Text("  require(confirm)  // ✗ false", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = scheme.error)
            Text("}", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = scheme.onSurfaceVariant)
            Text(
                if (runs == 0) "点一下触发校验失败" else "第 $runs 次报错",
                fontSize = 11.sp,
                color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}