package com.toolbox.allinone.feel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.launch

/**
 * FeelCurve `view-flip`（默认：圆角 8dp / 时长 320ms）：
 * 阅读中心书架列表 ↔ 网格的翻面视图切换键。
 *
 * - 点击后前脸（网格图标）绕 X 轴翻转半圈到背脸（列表图标），`rotationX` 0↔180 只在
 *   graphicsLayer 读取，不逐帧重组；`radius` 应用于图标底面圆角（官方演示中作用于内容缩略图）；
 * - 44dp 触控目标 + 可切换语义（toggleable role=Button），支持焦点环与键盘/无障碍激活；
 * - 关闭动效时直接翻到目标面，静态图标仍清晰可辨；连点时从当前翻转角度继续。
 */
@Composable
fun QfViewFlipButton(
    gridMode: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    radius: Dp = 8.dp,
    durationMs: Int = 320,
    tint: Color = MaterialTheme.colorScheme.primary,
    listDescription: String = "切换列表布局",
    gridDescription: String = "切换网格布局",
    gridStateLabel: String = "网格视图",
    listStateLabel: String = "列表视图",
) {
    val motionEnabled = LocalMotionEnabled.current
    val ms = durationMs.coerceIn(100, 1200)
    val faceShape = RoundedCornerShape(radius.coerceIn(2.dp, 14.dp))
    val touchShape = RoundedCornerShape(14.dp)
    val cameraDistancePx = with(LocalDensity.current) { 12.dp.toPx() }
    val flip = remember { Animatable(if (gridMode) 180f else 0f) }
    val interaction = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(gridMode, motionEnabled, ms) {
        val target = if (gridMode) 180f else 0f
        if (!motionEnabled) {
            flip.snapTo(target)
        } else {
            flip.animateTo(target, tween(durationMillis = ms, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(touchShape)
            .then(
                if (focused) {
                    Modifier.border(2.dp, tint, touchShape)
                } else {
                    Modifier
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .toggleable(
                value = gridMode,
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = indication,
                onValueChange = { onToggle() },
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = if (gridMode) listDescription else gridDescription
                stateDescription = if (gridMode) gridStateLabel else listStateLabel
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(faceShape)
                .background(tint.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            // 前脸：列表模式下显示「切到网格」图标，翻转 0→180 时先转向侧面并淡出。
            Icon(
                imageVector = Icons.Default.GridView,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        val angle = flip.value
                        rotationX = angle
                        cameraDistance = cameraDistancePx
                        alpha = if (angle < 90f) 1f else 0f
                    },
            )
            // 背脸：预旋转 -180，随主翻转角回到 0 时正面朝上显示列表图标。
            Icon(
                imageVector = Icons.Default.ViewList,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        val angle = flip.value
                        rotationX = angle - 180f
                        cameraDistance = cameraDistancePx
                        alpha = if (angle >= 90f) 1f else 0f
                    },
            )
        }
    }
}

/**
 * FeelCurve `bookmark-toggle`（默认：弹起 12dp / 时长 320ms，范围 lift 4..24dp、duration 100..1200ms）：
 * 阅读器底部书签动作：每次点按以底边为支点向上弹起、落下时短暂压扁再回弹；选中时实心填充，再次点按恢复空心。
 *
 * - 官方 SVG 路径 `M5 4 Q5 2 7 2 H17 Q19 2 19 4 V22 L12 17 L5 22Z`、2/24 描边、圆角连接；
 * - 关键帧 `[none → translateY(-lift) → scale(1.15,.8) → none]` 按 1/3、2/3 分段，
 *   位移与缩放全部在 graphicsLayer 读取，不逐帧重组；
 * - 使用 44dp 以上触控目标、`toggleable` 原生按钮语义、焦点环与键盘激活；
 * - 关闭动效时不弹起不压扁，直接切换实心/空心，保持可点击。
 */
@Composable
fun QfBookmarkToggleButton(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String = "书签",
    tint: Color = MaterialTheme.colorScheme.onSurface,
    lift: Dp = 12.dp,
    durationMs: Int = 320,
) {
    val motionEnabled = LocalMotionEnabled.current
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)
    val ms = durationMs.coerceIn(100, 1200)
    val liftPx = with(LocalDensity.current) { lift.coerceIn(4.dp, 24.dp).toPx() }
    val liftAnim = remember { Animatable(0f) }
    val scaleXAnim = remember { Animatable(1f) }
    val scaleYAnim = remember { Animatable(1f) }
    var taps by remember { mutableIntStateOf(0) }
    val interaction = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(taps, motionEnabled, ms, liftPx) {
        if (taps == 0) return@LaunchedEffect
        liftAnim.snapTo(0f)
        scaleXAnim.snapTo(1f)
        scaleYAnim.snapTo(1f)
        if (!motionEnabled) return@LaunchedEffect
        val liftAt = (ms / 3f).toInt().coerceAtLeast(1)
        val squashAt = (ms * 2f / 3f).toInt().coerceAtLeast(liftAt)
        launch {
            liftAnim.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = ms
                    0f at 0
                    (-liftPx) at liftAt
                    0f at squashAt
                    0f at ms
                },
            )
        }
        launch {
            scaleXAnim.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = ms
                    1f at 0
                    1f at liftAt
                    1.15f at squashAt
                    1f at ms
                },
            )
        }
        launch {
            scaleYAnim.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = ms
                    1f at 0
                    1f at liftAt
                    0.8f at squashAt
                    1f at ms
                },
            )
        }
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(if (checked) accent.copy(alpha = 0.11f) else Color.Transparent, shape)
            .then(
                if (focused) {
                    Modifier.border(2.dp, accent, shape)
                } else {
                    Modifier
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = indication,
                onValueChange = {
                    taps += 1
                    onToggle()
                },
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                stateDescription = if (checked) "已收藏" else "未收藏"
            }
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                    translationY = liftAnim.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    scaleX = scaleXAnim.value
                    scaleY = scaleYAnim.value
                },
        ) {
            val unit = size.minDimension / 24f
            val mark = Path().apply {
                moveTo(5f * unit, 4f * unit)
                quadraticTo(5f * unit, 2f * unit, 7f * unit, 2f * unit)
                lineTo(17f * unit, 2f * unit)
                quadraticTo(19f * unit, 2f * unit, 19f * unit, 4f * unit)
                lineTo(19f * unit, 22f * unit)
                lineTo(12f * unit, 17f * unit)
                lineTo(5f * unit, 22f * unit)
                close()
            }
            val ink = if (checked) accent else tint.copy(alpha = 0.76f)
            if (checked) {
                drawPath(mark, color = accent)
            }
            drawPath(
                path = mark,
                color = ink,
                style = Stroke(width = 2f * unit, join = StrokeJoin.Round),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
            color = if (checked) accent else tint.copy(alpha = 0.58f),
        )
    }
}
