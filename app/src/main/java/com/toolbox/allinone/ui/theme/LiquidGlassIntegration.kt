package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.Dp
import com.toolbox.allinone.core.androidUiProfile
import androidx.compose.ui.unit.dp

/**
 * 清风工具箱 - 液态玻璃效果集成层
 *
 * 效果栈：
 *   1. 多层径向渐变模拟折射光斑
 *   2. 半透明表面 + 边框高光
 *   3. 柔和阴影模拟玻璃厚度
 *   4. 按压弹性反馈
 *
 * Android 12+ 保留高光/渐变层，并根据系统版本调整效果强度；
 * Android 8.1–11 使用轻量渐变 + 半透明方案，避免低版本崩溃和额外 GPU 开销。
 */

data class LiquidGlassConfig(
    val blurRadius: Dp = 8.dp,
    val surfaceAlpha: Float = 0.70f,
    val highlightAlpha: Float = 0.55f,
    val borderAlpha: Float = 0.35f,
    val shadowElevation: Dp = 12.dp,
    val cornerRadius: Dp = 16.dp,
    val gradientStops: Int = 3
)

@Composable
fun rememberLiquidGlassConfig(): LiquidGlassConfig {
    // Read the shared theme token rather than peeking at SharedPreferences independently.
    // This makes strength changes apply immediately and keeps all glass components consistent.
    val strength = LocalGlassStrength.current

    return remember(strength) {
        LiquidGlassConfig(
            blurRadius = (8f * strength).dp,
            surfaceAlpha = (0.70f * strength).coerceIn(0.45f, 0.85f),
            highlightAlpha = (0.55f * strength).coerceIn(0.3f, 0.7f),
            borderAlpha = (0.35f * strength).coerceIn(0.2f, 0.5f),
            shadowElevation = (12f * strength).dp,
            cornerRadius = 16.dp
        )
    }
}

/**
 * 液态玻璃容器 — 多层渐变 + 模糊 + 高光
 *
 * 用法：
 * LiquidGlassContainer {
 *     // 你的内容
 * }
 */
@Composable
fun LiquidGlassContainer(
    modifier: Modifier = Modifier,
    config: LiquidGlassConfig = rememberLiquidGlassConfig(),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(config.cornerRadius)
    val profile = androidUiProfile()
    val primary = MaterialTheme.colorScheme.primary
    val isDark = isSystemInDarkThemeCompat()

    Box(modifier = modifier.clip(shape)) {
        // 底层：主色折射光斑
        Box(Modifier.matchParentSize().background(
            Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = (if (isDark) 0.22f else 0.15f) * if (profile.hasBlurRenderEffect) 1f else 0.78f),
                    Color.Transparent
                ),
                radius = 480f
            )
        ))

        // 中层：高光渐变
        Box(Modifier.matchParentSize().background(
            Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = config.highlightAlpha * if (isDark) 0.15f else 1f),
                    Color.Transparent
                ),
                radius = 360f
            )
        ))

        // 表面层：半透明底色
        Box(Modifier.matchParentSize().background(
            MaterialTheme.colorScheme.surface.copy(alpha = config.surfaceAlpha)
        ))

        // 内容
        content()
    }
}

/**
 * 液态玻璃卡片 — 带边框高光和柔和阴影
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    config: LiquidGlassConfig = rememberLiquidGlassConfig(),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(config.cornerRadius)

    Box(
        modifier = modifier
            .clip(shape)
    ) {
        // 渐变背景
        LiquidGlassContainer(config = config) {
            content()
        }
    }
}

/**
 * 液态玻璃导航栏
 */
@Composable
fun LiquidGlassNavBar(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val config = rememberLiquidGlassConfig()
    val shape = RoundedCornerShape(topStart = config.cornerRadius, topEnd = config.cornerRadius)

    Box(modifier = modifier.clip(shape)) {
        LiquidGlassContainer(
            config = config.copy(surfaceAlpha = 0.65f, shadowElevation = 8.dp)
        ) {
            content()
        }
    }
}

/**
 * 液态玻璃底部胶囊导航栏
 */
@Composable
fun LiquidGlassBottomBar(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(30.dp)
    val profile = androidUiProfile()
    val tint = if (profile.prefersOpaqueGlassFallback) 0.88f else 0.64f
    val config = rememberLiquidGlassConfig().copy(
        surfaceAlpha = tint,
        highlightAlpha = 0.42f,
        borderAlpha = 0.26f,
        cornerRadius = 30.dp,
        shadowElevation = 10.dp
    )

    // 单一圆角表面：不再叠加矩形背景层，避免出现导航胶囊外部的白色方块/硬边。
    Box(
        modifier = modifier
            .wrapContentWidth()
            .widthIn(min = 280.dp, max = 410.dp)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), shape),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassContainer(
            modifier = Modifier.fillMaxWidth(),
            config = config,
            content = content,
        )
    }
}

/**
 * 液态玻璃弹窗背景
 */
@Composable
fun LiquidGlassDialogSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val config = rememberLiquidGlassConfig()
    val shape = RoundedCornerShape(24.dp)

    Box(modifier = modifier.clip(shape)) {
        LiquidGlassContainer(
            config = config.copy(surfaceAlpha = 0.80f, cornerRadius = 24.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun isSystemInDarkThemeCompat(): Boolean =
    MaterialTheme.colorScheme.background.red + MaterialTheme.colorScheme.background.green + MaterialTheme.colorScheme.background.blue < 1.35f
