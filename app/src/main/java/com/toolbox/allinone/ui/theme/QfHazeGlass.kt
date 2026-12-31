package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect

val LocalQfHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Haze 支撑的液态玻璃表面（方案化全局毛玻璃）。
 * 底色、模糊半径、噪点、高光、描边与折射染色均由当前 [QfGlassScheme] + 玻璃强度决定；
 * 内容层不再包在 hazeEffect 里，因此没有固定高度的卡片也能正常测量尺寸。
 * 没有 Haze 源（预览/独立窗口）时自动退回半透明底色 + 高光，不会变透明消失。
 */
@Composable
fun QfHazeGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = QfShapes26.card,
    contentPadding: Dp = 0.dp,
    tintAlpha: Float = 0.62f,
    backgroundColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val grade = if (tintAlpha >= 0.74f) QfGlassGrade.THICK else QfGlassGrade.REGULAR
    val spec = qfGlassSpec(grade)
    val schemeSpec = qfGlassSchemeSpec(LocalGlassScheme.current, LocalThemeDark.current)
    val hazeState = LocalQfHazeState.current
    val dark = LocalThemeDark.current
    val fallbackBg = backgroundColor ?: qfGlassBaseColor(dark).copy(alpha = spec.surfaceAlpha)

    Box(
        modifier = modifier
            .clip(shape)
            .border(0.75.dp, Color.White.copy(alpha = spec.hairlineAlpha), shape),
    ) {
        // 1) 真实模糊：Haze 采样背后的环境渐变/壁纸/滚动内容。
        if (hazeState != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = Color.Transparent,
                            tints = emptyList(),
                            blurRadius = spec.blurRadius,
                            noiseFactor = schemeSpec.noiseFactor,
                        ),
                    )
            )
        }
        // 2) 模糊后的乳白/深灰染色层：叠在 Haze 输出之上，按方案透明度保证文字对比度。
        //    （之前把底色画在父 Box、Haze 子层之后又把染色压到 0.30 倍，会被不透明模糊层盖住，
        //    导致雾面/深雾方案实际比设定通透得多；此处顺序与透明度已按方案修正。）
        Box(
            Modifier
                .matchParentSize()
                .background(fallbackBg)
        )
        // 3) 方案化强调色染色（液态/清透更明显，雾面/深雾更克制）。
        if (schemeSpec.accentTintAlpha > 0.001f) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = schemeSpec.accentTintAlpha),
                                Color.Transparent,
                                MaterialTheme.colorScheme.tertiary.copy(alpha = schemeSpec.accentTintAlpha * 0.6f),
                            )
                        )
                    )
            )
        }
        // 4) 顶沿受光高光。
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = spec.highlightAlpha), Color.Transparent),
                        startY = 0f,
                        endY = 160f
                    )
                ),
        )
        // 5) 内容层正常参与测量。
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
fun QfHazeGlassMiniBar(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    QfHazeGlassSurface(
        modifier = modifier,
        shape = QfShapes26.section,
        contentPadding = 2.dp,
        tintAlpha = 0.60f,
        content = content,
    )
}
