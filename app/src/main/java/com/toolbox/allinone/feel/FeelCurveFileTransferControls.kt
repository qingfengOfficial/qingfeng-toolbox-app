package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val UploadPreviewShiftEasing = CubicBezierEasing(0.21f, 0.85f, 0.32f, 1.23f)

/**
 * FeelCurve `icon-morph`（官方默认：三线 45° 收拢 / 时长 320ms）：
 * 文件浏览器顶栏菜单键。收起时是三条横线，进入选择模式后上下两条向中心收拢并转成 ×，
 * 中间一条淡出；`openTint` 负责展开态强调色。
 *
 * - 44dp 以上触控目标 + `toggleable` 切换语义与焦点环；
 * - 三条线只在 Canvas 绘制阶段读取动画值，不逐帧重组；
 * - `prefers-reduced-motion` 下直接切到目标图形，保持可点击。
 */
@Composable
fun QfIconMorphButton(
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    openTint: Color = tint,
    description: String = "菜单",
    angle: Float = 45f,
    durationMs: Int = 320,
    touchSize: Dp = 46.dp,
    glyphSize: Dp = 26.dp,
) {
    val motionEnabled = LocalMotionEnabled.current
    val ms = durationMs.coerceIn(100, 1200)
    val touchShape = RoundedCornerShape(14.dp)
    val morph = remember { Animatable(if (open) 1f else 0f) }
    val interaction = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(open, motionEnabled, ms) {
        val target = if (open) 1f else 0f
        if (!motionEnabled) {
            morph.snapTo(target)
        } else {
            morph.animateTo(target, tween(durationMillis = ms, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = modifier
            .size(touchSize)
            .clip(touchShape)
            .then(if (focused) Modifier.border(2.dp, openTint, touchShape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .toggleable(
                value = open,
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = indication,
                onValueChange = { onToggle() },
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = description
                stateDescription = if (open) "已展开" else "已收起"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(glyphSize)) {
            val t = morph.value.coerceIn(0f, 1f)
            val lineWidth = size.width * 0.9f
            val gap = size.width * 0.28f
            val stroke = (size.width * 0.1f).coerceAtLeast(2.dp.toPx())
            val cx = size.width / 2f
            val cy = size.height / 2f
            val lineColor = lerpColor(tint, openTint, t)
            for (index in -1..1) {
                val lineAlpha = if (index == 0) 1f - t else 1f
                if (lineAlpha <= 0.001f) continue
                val y = cy + (1f - t) * index * gap
                rotate(degrees = t * angle * index, pivot = Offset(cx, y)) {
                    drawLine(
                        color = lineColor.copy(alpha = lineColor.alpha * lineAlpha),
                        start = Offset(cx - lineWidth / 2f, y),
                        end = Offset(cx + lineWidth / 2f, y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/**
 * FeelCurve `upload-progress`（官方默认：圆环 72dp / 进度弧 5dp / 完成停留 1000ms）：
 * 云枢网盘的上传入口卡片。左侧是三张叠放的文件预览卡（活动时收拢并上浮，完成时轻微倾斜），
 * 右侧圆环在空闲/完成时填充主题色，上传中显示真实百分比弧线与数字。
 *
 * - 真实上传进度来自 `QfUploadProgressButton` 的 `progress`，替代官方演示的 2400ms 定时器；
 * - 官方完成 1000ms 后自动复位，由 `onSuccessSettled` 通知调用方；
 * - 参数 `diameter` 按官方范围夹取到 56..96dp；动效关闭时所有位移、旋转与对勾缩放直接吸附。
 * - 云枢仓库的阻塞式分片上传无法安全中断，因此调用方在上传中传入 enabled=false，不提供假取消。
 */
@Composable
fun QfUploadProgressButton(
    title: String,
    subtitle: String,
    progress: Float,
    uploading: Boolean,
    completed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    diameter: Dp = 72.dp,
    successMs: Int = 1000,
    accent: Color = Color(0xFF416EE6),
    successAccent: Color = Color(0xFF149675),
    startLabel: String = "开始上传",
    uploadingLabel: String = "上传中",
    completedLabel: String = "上传完成",
    onCancel: (() -> Unit)? = null,
    onSuccessSettled: () -> Unit = {},
) {
    val motionEnabled = LocalMotionEnabled.current
    val ringDiameter = diameter.coerceIn(56.dp, 96.dp)
    val settleMs = successMs.coerceIn(400, 2000)
    val active = uploading && !completed
    val complete = completed && !uploading
    val safeProgress = progress.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(24.dp)
    val interaction = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    val latestSettled by rememberUpdatedState(onSuccessSettled)
    var focused by remember { mutableStateOf(false) }
    val liftPx = with(LocalDensity.current) { 5.dp.toPx() }
    val previewShift by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = if (motionEnabled) tween(320, easing = UploadPreviewShiftEasing) else snap(),
        label = "uploadPreviewShift",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (complete) 1.13f else 1f,
        animationSpec = if (motionEnabled) tween(320, easing = UploadPreviewShiftEasing) else snap(),
        label = "uploadCheckScale",
    )
    val label = when {
        active -> if (onCancel != null) "取消上传" else uploadingLabel
        complete -> completedLabel
        else -> startLabel
    }
    val clickEnabled = enabled && (!active || onCancel != null)
    val ringColor = when {
        complete -> successAccent
        active -> MaterialTheme.colorScheme.surface
        else -> accent
    }
    val ringContent = if (active) MaterialTheme.colorScheme.onSurface else Color.White

    LaunchedEffect(completed, settleMs) {
        if (completed) {
            delay(settleMs.toLong())
            latestSettled()
        }
    }

    Row(
        modifier = modifier
            .shadow(8.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant)))
            .then(if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), shape))
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                interactionSource = interaction,
                indication = indication,
                enabled = clickEnabled,
                role = Role.Button,
                onClick = { if (active) onCancel?.invoke() else onClick() },
            )
            .semantics(mergeDescendants = true) {
                stateDescription = if (active) "$label ${(safeProgress * 100f).toInt()}%" else label
                liveRegion = LiveRegionMode.Polite
            }
            .alpha(if (enabled || active) 1f else 0.6f)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(78.dp, 52.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = lerp(-12f, 0f, previewShift) }
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF658CE6)),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = lerp(8f, 0f, previewShift) }
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFABC7FB)),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = -liftPx * previewShift
                        rotationZ = if (complete) -4f else 0f
                    }
                    .shadow(3.dp, RoundedCornerShape(12.dp))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF5F6FC4))
                    .border(2.dp, Color.White, RoundedCornerShape(12.dp)),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val s = size.width / 144f
                    val w = size.width
                    val h = size.height
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color(0xFF5F6FC4),
                            0.55f to Color(0xFFFFA78D),
                            1f to Color(0xFFFFE6A4),
                        ),
                        size = Size(w, h),
                    )
                    drawCircle(Color(0xFFFFD08A), radius = 17f * s, center = Offset(99f * s, 39f * s))
                    val farMountain = Path().apply {
                        moveTo(0f, 72f * s)
                        lineTo(35f * s, 43f * s)
                        lineTo(62f * s, 64f * s)
                        lineTo(87f * s, 49f * s)
                        lineTo(113f * s, 69f * s)
                        lineTo(144f * s, 55f * s)
                        lineTo(144f * s, 96f * s)
                        lineTo(0f, 96f * s)
                        close()
                    }
                    drawPath(farMountain, Color(0xFF8A63B8))
                    val nearMountain = Path().apply {
                        moveTo(0f, 81f * s)
                        lineTo(24f * s, 63f * s)
                        lineTo(45f * s, 75f * s)
                        lineTo(70f * s, 57f * s)
                        lineTo(106f * s, 82f * s)
                        lineTo(144f * s, 67f * s)
                        lineTo(144f * s, 96f * s)
                        lineTo(0f, 96f * s)
                        close()
                    }
                    drawPath(nearMountain, Color(0xFF473E82))
                    val water = Path().apply {
                        moveTo(0f, 80f * s)
                        quadraticTo(72f * s, 73f * s, 144f * s, 80f * s)
                        lineTo(144f * s, 96f * s)
                        lineTo(0f, 96f * s)
                        close()
                    }
                    drawPath(water, Color(0xFF2C367A))
                    val glint = Path().apply {
                        moveTo(12f * s, 86f * s)
                        quadraticTo(72f * s, 80f * s, 132f * s, 86f * s)
                    }
                    drawPath(glint, Color(0xFFFFC49A).copy(alpha = 0.55f), style = Stroke(width = 2f * s))
                    if (active) {
                        val lineY = h * (1f - safeProgress)
                        if (lineY > 0f) {
                            drawRect(Color(0x9013214D), topLeft = Offset.Zero, size = Size(w, lineY))
                        }
                        if (safeProgress > 0f && safeProgress < 1f) {
                            drawLine(
                                color = Color.White,
                                start = Offset(0f, lineY),
                                end = Offset(w, lineY),
                                strokeWidth = 2f * s,
                            )
                        }
                    }
                }
            }
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(ringDiameter)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(ringColor),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val strokePx = 5.dp.toPx()
                    val radius = (size.minDimension - 6.dp.toPx()) / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = ringContent.copy(alpha = 0.14f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = strokePx),
                    )
                    if (active) {
                        drawArc(
                            color = Color(0xFF658CFF),
                            startAngle = -90f,
                            sweepAngle = 360f * safeProgress,
                            useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2f, radius * 2f),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }
                if (active) {
                    Text(
                        text = "${(safeProgress * 100f).toInt()}%",
                        color = ringContent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    val iconSize = ringDiameter * 0.43f
                    Canvas(
                        Modifier
                            .size(iconSize)
                            .graphicsLayer {
                                scaleX = checkScale
                                scaleY = checkScale
                            },
                    ) {
                        val unit = size.minDimension / 24f
                        val stroke = Stroke(width = 2.2f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        if (complete) {
                            val check = Path().apply {
                                moveTo(5f * unit, 12.5f * unit)
                                lineTo(10f * unit, 17.5f * unit)
                                lineTo(19f * unit, 8f * unit)
                            }
                            drawPath(check, ringContent, style = stroke)
                        } else {
                            drawLine(ringContent, Offset(12f * unit, 16f * unit), Offset(12f * unit, 5f * unit), stroke.width, StrokeCap.Round)
                            drawLine(ringContent, Offset(7.5f * unit, 9.5f * unit), Offset(12f * unit, 5f * unit), stroke.width, StrokeCap.Round)
                            drawLine(ringContent, Offset(12f * unit, 5f * unit), Offset(16.5f * unit, 9.5f * unit), stroke.width, StrokeCap.Round)
                            drawLine(ringContent, Offset(5f * unit, 18f * unit), Offset(19f * unit, 18f * unit), stroke.width, StrokeCap.Round)
                        }
                    }
                }
            }
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class PaperPlanePose(
    val x: Float,
    val y: Float,
    val rotation: Float,
    val scale: Float,
    val alpha: Float,
)

private fun paperPlanePose(t: Float, travel: Float): PaperPlanePose {
    val u = t.coerceIn(0f, 1f)
    return when {
        u < 0.18f -> {
            val f = u / 0.18f
            PaperPlanePose(
                x = lerp(0f, -0.16f * travel, f),
                y = lerp(0f, 0.08f * travel, f),
                rotation = lerp(0f, -10f, f),
                scale = lerp(1f, 0.9f, f),
                alpha = 1f,
            )
        }
        u < 0.46f -> {
            val f = (u - 0.18f) / 0.28f
            PaperPlanePose(
                x = lerp(-0.16f * travel, 0.65f * travel, f),
                y = lerp(0.08f * travel, -0.43f * travel, f),
                rotation = lerp(-10f, -7f, f),
                scale = lerp(0.9f, 1f, f),
                alpha = 1f,
            )
        }
        u < 0.57f -> {
            val f = (u - 0.46f) / 0.11f
            PaperPlanePose(
                x = lerp(0.65f * travel, travel, f),
                y = lerp(-0.43f * travel, -0.5f * travel, f),
                rotation = lerp(-7f, 9f, f),
                scale = lerp(1f, 0.65f, f),
                alpha = lerp(1f, 0f, f),
            )
        }
        u < 0.61f -> {
            val f = (u - 0.57f) / 0.04f
            PaperPlanePose(
                x = lerp(travel, -0.68f * travel, f),
                y = lerp(-0.5f * travel, 0.24f * travel, f),
                rotation = lerp(9f, 0f, f),
                scale = lerp(0.65f, 0.7f, f),
                alpha = 0f,
            )
        }
        u < 0.88f -> {
            val f = (u - 0.61f) / 0.27f
            PaperPlanePose(
                x = lerp(-0.68f * travel, 0.06f * travel, f),
                y = lerp(0.24f * travel, -0.02f * travel, f),
                rotation = 0f,
                scale = lerp(0.7f, 1.08f, f),
                alpha = f,
            )
        }
        else -> {
            val f = (u - 0.88f) / 0.12f
            PaperPlanePose(
                x = lerp(0.06f * travel, 0f, f),
                y = lerp(-0.02f * travel, 0f, f),
                rotation = 0f,
                scale = lerp(1.08f, 1f, f),
                alpha = 1f,
            )
        }
    }
}

private fun lerp(start: Float, end: Float, fraction: Float): Float {
    val f = fraction.coerceIn(0f, 1f)
    return start + (end - start) * f
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * f,
        green = start.green + (end.green - start.green) * f,
        blue = start.blue + (end.blue - start.blue) * f,
        alpha = start.alpha + (end.alpha - start.alpha) * f,
    )
}

private fun polygonPath(scale: Float, vararg points: Float): Path = Path().apply {
    if (points.size >= 2) {
        moveTo(points[0] * scale, points[1] * scale)
        var i = 2
        while (i + 1 < points.size) {
            lineTo(points[i] * scale, points[i + 1] * scale)
            i += 2
        }
        close()
    }
}

/**
 * FeelCurve `paper-plane-send`（官方默认：飞行时长 640ms / 位移 50px）：
 * 文件快传的发送主按钮。点击后纸飞机按官方 0/18/46/57/61/88/100% 分段飞出再回到原位，
 * 轨迹尾线同步拉出淡出；蓝色渐变负责发送中，真实发送成功后才切到绿色完成态。
 *
 * - 飞行过程使用 `Animatable` 进度，所有位移/旋转/缩放/透明度只在 graphicsLayer 读取；
 * - 真实发送状态由 `sending` / `sent` 控制，避免在传输未结束时假装「已发送」；
 * - 图标、尾线为 Canvas 自绘，不依赖额外图片；动效关闭时不飞行、不拉尾线，仍可点击。
 */
@Composable
fun QfPaperPlaneSendButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    sending: Boolean = false,
    sent: Boolean = false,
    height: Dp = 76.dp,
    travel: Dp = 50.dp,
    durationMs: Int = 640,
    sendingLabel: String = "发送中",
    sentTitle: String = "已发送",
    sentSubtitle: String = "再次发送",
) {
    val motionEnabled = LocalMotionEnabled.current
    val ms = durationMs.coerceIn(100, 1200)
    val travelDp = travel.coerceIn(20.dp, 80.dp)
    val buttonHeight = height.coerceIn(56.dp, 92.dp)
    val shape = CircleShape
    val done = sent && !sending
    val interactive = enabled && !sending
    val interaction = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    var focused by remember { mutableStateOf(false) }
    var taps by remember { mutableIntStateOf(0) }
    var flying by remember { mutableStateOf(false) }
    val flight = remember { Animatable(0f) }
    val streak = remember { Animatable(0f) }
    val travelPx = with(LocalDensity.current) { travelDp.toPx() }
    val brush = if (done) {
        Brush.verticalGradient(listOf(Color(0xFF1F967E), Color(0xFF096657)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF659AFF), Color(0xFF395AE5), Color(0xFF3442BA)))
    }

    LaunchedEffect(taps, motionEnabled, ms) {
        if (taps == 0) return@LaunchedEffect
        flight.snapTo(0f)
        streak.snapTo(0f)
        if (!motionEnabled) {
            flying = false
            return@LaunchedEffect
        }
        launch {
            streak.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (ms * 0.5f).toInt().coerceAtLeast(1),
                    delayMillis = (ms * 0.18f).toInt().coerceAtLeast(0),
                    easing = LinearEasing,
                ),
            )
        }
        flight.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = ms, easing = LinearEasing),
        )
        flying = false
    }

    Row(
        modifier = modifier
            .height(buttonHeight)
            .shadow(12.dp, shape)
            .clip(shape)
            .background(brush)
            .then(if (focused) Modifier.border(2.dp, Color.White.copy(alpha = 0.92f), shape) else Modifier.border(1.dp, Color.White.copy(alpha = 0.32f), shape))
            .onFocusChanged { focused = it.isFocused }
            .alpha(if (!enabled && !sending && !sent) 0.55f else 1f)
            .clickable(
                interactionSource = interaction,
                indication = indication,
                enabled = interactive,
                role = Role.Button,
                onClick = {
                    if (interactive && !flying) {
                        onClick()
                        if (motionEnabled) {
                            flying = true
                            taps += 1
                        }
                    }
                },
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                stateDescription = when {
                    done -> sentTitle
                    sending -> sendingLabel
                    else -> label
                }
            }
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = 48.dp * 0.35f)
                    .width(travelDp)
                    .height(7.dp)
                    .graphicsLayer {
                        val p = streak.value.coerceIn(0f, 1f)
                        alpha = when {
                            p <= 0f -> 0f
                            p < 0.4f -> 0.95f * (p / 0.4f)
                            else -> 0.95f * (1f - (p - 0.4f) / 0.6f)
                        }
                        rotationZ = -28f
                        scaleX = 0.1f + 0.9f * p
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 2.dp.toPx()
                    val lineColor = Color.White.copy(alpha = 0.8f)
                    drawLine(lineColor, Offset(0f, stroke / 2f), Offset(size.width, stroke / 2f), strokeWidth = stroke)
                    drawLine(lineColor, Offset(0f, size.height - stroke / 2f), Offset(size.width, size.height - stroke / 2f), strokeWidth = stroke)
                }
            }
            Canvas(
                Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        val pose = paperPlanePose(flight.value, travelPx)
                        translationX = pose.x
                        translationY = pose.y
                        rotationZ = pose.rotation
                        scaleX = pose.scale
                        scaleY = pose.scale
                        alpha = pose.alpha
                    },
            ) {
                val s = size.minDimension / 56f
                drawPath(polygonPath(s, 2f, 23f, 53f, 4f, 37f, 50f, 23f, 35f), Color(0xFFF9FCFF))
                drawPath(polygonPath(s, 2f, 23f, 53f, 4f, 19f, 30f), Color(0xFFDAEAFF))
                drawPath(polygonPath(s, 19f, 30f, 53f, 4f, 24f, 35f, 20f, 45f), Color(0xFF8DA9ED))
                drawPath(polygonPath(s, 20f, 45f, 24f, 35f, 29f, 40f), Color(0xFF4357A4))
            }
        }
        Spacer(Modifier.width(16.dp))
        if (done) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "✓ $sentTitle",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sentSubtitle,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(
                text = if (sending) sendingLabel else label,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 190.dp),
            )
        }
    }
}
