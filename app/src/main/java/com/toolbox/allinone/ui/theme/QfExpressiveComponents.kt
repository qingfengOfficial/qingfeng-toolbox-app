@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.toolbox.allinone.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * 清风 Expressive 组件层：基于 Material 3 1.5 Expressive 的形变动画与波浪进度，
 * 统一承接加载、进度和空态三类高频视觉状态，调用方不再直接依赖 alpha API。
 */

/** 形状形变加载指示器（MaterialShapes 多边形轮转）。独立加载态或 ≥28dp 的行内加载使用。 */
@Composable
fun QfLoadingMark(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    LoadingIndicator(
        modifier = modifier,
        color = color,
        polygons = listOf(
            MaterialShapes.Circle,
            MaterialShapes.Cookie4Sided,
            MaterialShapes.Cookie7Sided,
            MaterialShapes.Cookie9Sided,
        ),
    )
}

/**
 * 带容器的形变加载器（ContainedLoadingIndicator）：比裸图形更适合列表行、卡片内加载态，
 * 容器使用主题色柔和底，图形保持主色，避免在浅色/深色底上都显得漂浮。
 */
@Composable
fun QfContainedLoadingMark(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f),
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
) {
    ContainedLoadingIndicator(
        modifier = modifier,
        containerColor = containerColor,
        indicatorColor = indicatorColor,
        polygons = listOf(
            MaterialShapes.Circle,
            MaterialShapes.Cookie4Sided,
            MaterialShapes.Cookie7Sided,
            MaterialShapes.Cookie9Sided,
        ),
    )
}

/**
 * Expressive 悬浮工具栏外壳：胶囊形、带投影、容器色跟随主题表面层。
 * 用于底部批量操作栏、编辑工具条等需要“浮在内容之上”的场景，调用方只提供按钮内容。
 */
@Composable
fun QfFloatingToolbar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier,
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
            toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        expandedShadowElevation = 6.dp,
        content = content,
    )
}

/** 分体按钮下拉菜单项。 */
data class QfSplitMenuItem(
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Expressive 分体按钮：主按钮与下拉按钮在中缝处贴合，按下时内侧圆角随交互形变。
 * 用于“主操作 + 少量变体”的入口，如保存方案 / 保存并应用。
 */
@Composable
fun QfSplitButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    menuItems: List<QfSplitMenuItem> = emptyList(),
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        SplitButtonLayout(
            modifier = Modifier.heightIn(min = 48.dp),
            leadingButton = {
                SplitButtonDefaults.LeadingButton(onClick = onClick, enabled = enabled) {
                    if (icon != null) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(text)
                }
            },
            trailingButton = {
                SplitButtonDefaults.TrailingButton(
                    onClick = { expanded = true },
                    enabled = enabled && menuItems.isNotEmpty(),
                ) {
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "更多选项", modifier = Modifier.size(22.dp))
                }
            },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            menuItems.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.label) },
                    enabled = item.enabled,
                    onClick = {
                        expanded = false
                        item.onClick()
                    },
                )
            }
        }
    }
}

/** 确定进度波浪条：waving=false 时振幅归零，用于暂停/完成态，避免“暂停了还在流动”。 */
@Composable
fun QfWavyProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    waving: Boolean = true,
) {
    LinearWavyProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color,
        trackColor = trackColor,
        amplitude = { if (waving) 1f else 0f },
    )
}

/** 不确定进度波浪条，用于“正在处理但暂无百分比”的场景。 */
@Composable
fun QfWavyLoadingProgress(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    LinearWavyProgressIndicator(
        modifier = modifier,
        color = color,
        trackColor = trackColor,
    )
}

/**
 * 空态/状态插图：柔和径向光晕 + 缓慢旋转的圆角几何片 + 中央图标容器。
 * 关闭全局动效时旋转静止，仅保留静态层次。
 */
@Composable
fun QfExpressiveEmptyArt(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    val motionEnabled = LocalMotionEnabled.current
    // 关闭动效时不创建无限动画，避免后台仍按帧驱动重绘。
    val rotation = if (motionEnabled) {
        val transition = rememberInfiniteTransition(label = "qfEmptyArt")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "qfEmptyArtRotation",
        )
        value
    } else {
        0f
    }
    Box(modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(96.dp)) {
            val w = size.width
            val h = size.height
            rotate(rotation, pivot = center) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.11f),
                    topLeft = Offset(w * 0.10f, h * 0.12f),
                    size = Size(w * 0.50f, h * 0.50f),
                    cornerRadius = CornerRadius(w * 0.17f, h * 0.17f),
                )
                drawCircle(
                    color = accent.copy(alpha = 0.13f),
                    radius = w * 0.15f,
                    center = Offset(w * 0.77f, h * 0.27f),
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.08f),
                    topLeft = Offset(w * 0.56f, h * 0.60f),
                    size = Size(w * 0.30f, h * 0.24f),
                    cornerRadius = CornerRadius(w * 0.10f, h * 0.10f),
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.20f), Color.Transparent),
                    center = center,
                    radius = w * 0.50f,
                ),
                radius = w * 0.50f,
                center = center,
            )
        }
        Surface(
            modifier = Modifier.size(54.dp),
            shape = RoundedCornerShape(20.dp),
            color = accent.copy(alpha = 0.14f),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
            }
        }
    }
}
