package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect

/**
 * 清风工具箱 - 液态玻璃浮层集成层（方案化全局毛玻璃）
 *
 * 所有玻璃容器都读取当前 [QfGlassScheme] 与 [LocalGlassStrength]：
 * 半透明底色 + 真实 Haze 模糊 + 模糊后染色 + 顶部高光 + 细描边高光 + 方案化强调色染色。
 * 正文卡片走 [QfSurface]，在 GLASS 主题下同样自动接入 Haze 毛玻璃。
 */
data class LiquidGlassConfig(
    val blurRadius: Dp = 12.dp,
    val surfaceAlpha: Float = 0.60f,
    val highlightAlpha: Float = 0.48f,
    val borderAlpha: Float = 0.38f,
    val shadowElevation: Dp = 8.dp,
    val cornerRadius: Dp = 28.dp,
    val gradientStops: Int = 3,
    val noiseFactor: Float = 0.04f,
    val accentTintAlpha: Float = 0.04f,
)

@Composable
fun rememberLiquidGlassConfig(): LiquidGlassConfig {
    val spec = qfGlassSpec(QfGlassGrade.REGULAR)
    val scheme = LocalGlassScheme.current
    val dark = LocalThemeDark.current
    val schemeSpec = qfGlassSchemeSpec(scheme, dark)
    return remember(spec, scheme, dark) {
        LiquidGlassConfig(
            blurRadius = spec.blurRadius,
            surfaceAlpha = spec.surfaceAlpha,
            highlightAlpha = spec.highlightAlpha,
            borderAlpha = spec.hairlineAlpha,
            shadowElevation = spec.shadowElevation,
            cornerRadius = 28.dp,
            noiseFactor = schemeSpec.noiseFactor,
            accentTintAlpha = schemeSpec.accentTintAlpha,
        )
    }
}

/** 浮层玻璃容器：Haze 真模糊 + 中性染色 + 顶部高光 + 细描边高光。 */
@Composable
fun LiquidGlassContainer(
    modifier: Modifier = Modifier,
    config: LiquidGlassConfig = rememberLiquidGlassConfig(),
    shape: Shape = QfContinuousShape(config.cornerRadius),
    content: @Composable () -> Unit
) {
    val dark = LocalThemeDark.current
    val hazeState = LocalQfHazeState.current
    Box(modifier = modifier.clip(shape)) {
        if (hazeState != null) {
            Box(
                Modifier
                    .matchParentSize()
                    .hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = Color.Transparent,
                            tints = emptyList(),
                            blurRadius = config.blurRadius,
                            noiseFactor = config.noiseFactor,
                        ),
                    )
            )
        }
        // 乳白/深灰染色层叠在 Haze 输出之上，并按方案透明度输出；没有 Haze 时它就是兜底底色。
        Box(
            Modifier
                .matchParentSize()
                .background(qfGlassBaseColor(dark).copy(alpha = config.surfaceAlpha.coerceIn(0.78f, 0.96f)))
        )
        if (config.accentTintAlpha > 0.001f) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = config.accentTintAlpha),
                                Color.Transparent,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = config.accentTintAlpha * 0.6f),
                            )
                        )
                    )
            )
        }
        // 顶部高光：玻璃的上沿受光，而不是整张卡片铺渐变。
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(
                                alpha = config.highlightAlpha.coerceIn(0f, if (dark) 0.14f else 0.30f)
                            ),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = 160f
                    )
                )
        )
        Box(
            Modifier
                .matchParentSize()
                .border(0.75.dp, Color.White.copy(alpha = config.borderAlpha.coerceIn(0f, 0.82f)), shape)
        )
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

/** 浮层玻璃卡片（显式需要玻璃的浮起卡片；正文卡片请用 QfSurface）。 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    config: LiquidGlassConfig = rememberLiquidGlassConfig(),
    content: @Composable () -> Unit
) {
    // 容器自身已裁剪形状、绘制描边与内容；外层不再重复 clip/border，避免双层描边。
    LiquidGlassContainer(modifier = modifier, config = config, content = content)
}

/** 液态玻璃顶栏（浮在滚动内容上方，Regular 档，只圆顶部两角）。 */
@Composable
fun LiquidGlassNavBar(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val spec = qfGlassSpec(QfGlassGrade.REGULAR)
    val config = rememberLiquidGlassConfig().copy(
        surfaceAlpha = spec.surfaceAlpha,
        highlightAlpha = spec.highlightAlpha,
        borderAlpha = spec.hairlineAlpha,
        shadowElevation = spec.shadowElevation,
        cornerRadius = 28.dp
    )
    val shape = QfContinuousShape(28.dp, topOnly = true)
    LiquidGlassContainer(modifier = modifier, config = config, shape = shape, content = content)
}

/** 液态玻璃底部胶囊导航栏（浮层，Regular 档）。 */
@Composable
fun LiquidGlassBottomBar(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val spec = qfGlassSpec(QfGlassGrade.REGULAR)
    val config = rememberLiquidGlassConfig().copy(
        surfaceAlpha = spec.surfaceAlpha,
        highlightAlpha = spec.highlightAlpha,
        borderAlpha = spec.hairlineAlpha,
        shadowElevation = spec.shadowElevation,
        cornerRadius = 28.dp
    )

    // 单一圆角表面：不叠矩形背景层，避免胶囊外部出现白色方块/硬边。
    LiquidGlassContainer(
        modifier = modifier
            .wrapContentWidth()
            .widthIn(min = 280.dp, max = 410.dp),
        config = config.copy(cornerRadius = 50.dp),
        shape = QfShapes26.capsule,
        content = content,
    )
}

/** 液态玻璃弹窗背景（Thick 档，透底更少）。 */
@Composable
fun LiquidGlassDialogSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val spec = qfGlassSpec(QfGlassGrade.THICK)
    val config = rememberLiquidGlassConfig().copy(
        surfaceAlpha = spec.surfaceAlpha,
        highlightAlpha = spec.highlightAlpha,
        borderAlpha = spec.hairlineAlpha,
        shadowElevation = spec.shadowElevation,
        cornerRadius = 28.dp
    )
    LiquidGlassContainer(
        modifier = modifier,
        config = config,
        shape = QfShapes26.dialog,
        content = content,
    )
}
