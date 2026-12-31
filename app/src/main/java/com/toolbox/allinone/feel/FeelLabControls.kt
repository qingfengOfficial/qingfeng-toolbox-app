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
    val scope = rememberCoroutineScope()
    var done by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }
    val fill = remember { Animatable(0f) }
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
                    val job = scope.launch {
                        fill.animateTo(
                            1f,
                            tween(
                                durationMillis = feel.ms(FeelSpec.HOLD_MS),
                                easing = FeelSpec.holdEase,
                            ),
                        )
                        done = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    tryAwaitRelease()
                    job.cancel()
                    holding = false
                    if (!done) {
                        fill.animateTo(0f, feel.spring())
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
        } else if (holding && fill.value > 0.55f) {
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
    var confirmed by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val knob = 44.dp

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
        val progress = (x.value / limitPx).coerceIn(0f, 1f)

        Text(
            if (confirmed) "已确认" else "滑动确认",
            modifier = Modifier.align(Alignment.Center),
            color = scheme.onSurfaceVariant.copy(alpha = 0.75f - progress * 0.55f),
            fontSize = 14.sp,
        )
        // 进度底：width 会触发布局，这里用 scaleX
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .graphicsLayer { scaleX = progress; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }
                .background(scheme.primary.copy(alpha = 0.12f)),
        )
        Box(
            Modifier
                .padding(4.dp)
                .offset { IntOffset(x.value.roundToInt(), 0) }
                .size(knob)
                .clip(CircleShape)
                .background(if (confirmed) scheme.primary else scheme.primary.copy(alpha = 0.9f))
                .pointerInput(limitPx, feel.enabled, feel.scale) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (x.value >= limitPx * 0.92f) {
                                confirmed = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch { x.animateTo(limitPx, feel.spring()) }
                            } else {
                                scope.launch { x.animateTo(0f, feel.spring()) }
                            }
                        },
                        onHorizontalDrag = { change, drag ->
                            change.consume()
                            scope.launch {
                                x.snapTo(
                                    FeelSpec.rubberBand(
                                        x.value + drag,
                                        0f,
                                        limitPx,
                                        with(density) { FeelSpec.RUBBER_LIMIT_DP.dp.toPx() },
                                    ),
                                )
                            }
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
    val scheme = MaterialTheme.colorScheme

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
                .offset { IntOffset((x.value + 3f).roundToInt(), (y.value + 3f).roundToInt()) }
                .size(tile)
                .clip(RoundedCornerShape(10.dp))
                .background(scheme.primary)
                .pointerInput(pitchPx, feel.enabled, feel.scale) {
                    detectDragGestures(
                        onDragEnd = {
                            val cx = (x.value / pitchPx).roundToInt().coerceIn(0, 2)
                            val cy = (y.value / pitchPx).roundToInt().coerceIn(0, 2)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                x.animateTo(cx * pitchPx, feel.spring())
                                y.animateTo(cy * pitchPx, feel.spring())
                            }
                        },
                    ) { change, drag ->
                        change.consume()
                        scope.launch {
                            x.snapTo(FeelSpec.rubberBand(x.value + drag.x, 0f, 2 * pitchPx, overPx))
                            y.snapTo(FeelSpec.rubberBand(y.value + drag.y, 0f, 2 * pitchPx, overPx))
                        }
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
    var refreshing by remember { mutableStateOf(false) }
    val threshold = with(density) { 56.dp.toPx() }
    val maxPull = with(density) { 96.dp.toPx() }
    val limit = with(density) { FeelSpec.RUBBER_LIMIT_DP.dp.toPx() }
    val scheme = MaterialTheme.colorScheme
    val progress = (y.value / threshold).coerceIn(0f, 1f)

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
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (y.value >= threshold) refreshing = true
                        else scope.launch { y.animateTo(0f, feel.spring()) }
                    },
                    onVerticalDrag = { change, drag ->
                        change.consume()
                        scope.launch {
                            y.snapTo(FeelSpec.rubberBand(y.value + drag, 0f, maxPull, limit))
                        }
                    },
                )
            },
    ) {
        // 指示器：下拉越多越亮，刷新时匀速转
        val spin = if (refreshing) {
            val transition = rememberInfiniteTransition(label = "pull-spin")
            transition.animateFloat(
                0f,
                360f,
                infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
                label = "pull-angle",
            ).value
        } else {
            0f
        }
        Icon(
            Icons.Default.Refresh,
            contentDescription = null,
            tint = scheme.primary.copy(alpha = if (refreshing) 1f else progress),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(22.dp)
                .graphicsLayer { rotationZ = spin; alpha = if (refreshing) 1f else progress },
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = 38.dp, start = 14.dp, end = 14.dp)
                .graphicsLayer { translationY = y.value },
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
                if (refreshing) "刷新中…" else if (y.value > 4f) "下拉 ${(progress * 100).roundToInt()}%" else "下拉试试",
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
    val scheme = MaterialTheme.colorScheme
    val hapticOnDetent = LocalHapticFeedback.current

    fun nearestValue(deg: Float): Int = (((deg + 135f) / 27f).roundToInt()).coerceIn(0, 10)

    Box(
        modifier
            .size(size)
            .pointerInput(feel.enabled, feel.scale) {
                detectDragGestures(
                    onDragEnd = {
                        scope.launch { turn.animateTo(angleOf(value), feel.spring()) }
                    },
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
                        hapticOnDetent.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    // 拖动只跟指针 32%，松手才吸附到刻度
                    val detent = angleOf(value)
                    scope.launch {
                        turn.snapTo(detent + (clamped - detent) * FeelSpec.DETENT_FOLLOW)
                    }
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
            for (i in 0..10) {
                val a = Math.toRadians(angleOf(i).toDouble() + turn.value)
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
    val scheme = MaterialTheme.colorScheme
    val stops = 5

    fun targetFor(frac: Float) = (frac * stops).roundToInt().coerceIn(0, stops)

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(feel.enabled, feel.scale) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width).coerceIn(0f, 1f)
                    value = targetFor(frac).toFloat()
                    // 点按跳位才用 450ms 过冲，拖动不加过渡
                    scope.launch { pos.animateTo(frac, feel.tween(450, FeelSpec.springEase)) }
                }
            }
            .pointerInput(feel.enabled, feel.scale) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        value = targetFor(pos.value).toFloat()
                        scope.launch { pos.animateTo(value / stops, feel.spring()) }
                    },
                    onHorizontalDrag = { change, drag ->
                        change.consume()
                        scope.launch {
                            pos.snapTo((pos.value + drag / size.width.toFloat()).coerceIn(0f, 1f))
                        }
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
                size = Size(size.width * pos.value, 6f),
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
                .offset { IntOffset((pos.value * knobPx).roundToInt(), 0) }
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