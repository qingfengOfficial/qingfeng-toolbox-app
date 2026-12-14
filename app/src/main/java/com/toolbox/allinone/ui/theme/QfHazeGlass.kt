package com.toolbox.allinone.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

val LocalQfHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Haze-backed liquid glass primitive. Haze is isolated here so feature modules
 * don't need to know which blur implementation/version is used.
 */
@Composable
fun QfHazeGlassSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    contentPadding: Dp = 0.dp,
    tintAlpha: Float = 0.68f,
    backgroundColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val providedState = LocalQfHazeState.current
    val hazeState = providedState ?: remember { HazeState() }
    val surface = MaterialTheme.colorScheme.surface
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    // 兜底背景：不透明 surface（消除 Haze 模糊异常/无 blur 设备上可能出现的深色块）
    val fallbackBg = backgroundColor ?: surface.copy(alpha = 0.92f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(fallbackBg)
            .then(
                if (providedState == null) {
                    Modifier.haze(
                        state = hazeState,
                        backgroundColor = surface,
                    )
                } else {
                    Modifier
                }
            )
            .border(BorderStroke(1.dp, outline.copy(alpha = 0.42f)), shape),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            primary.copy(alpha = 0.11f),
                            surface.copy(alpha = tintAlpha),
                            Color.Transparent,
                        )
                    )
                ),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .hazeChild(state = hazeState, shape = shape)
                .padding(contentPadding),
        ) {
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
        shape = RoundedCornerShape(22.dp),
        contentPadding = 2.dp,
        tintAlpha = 0.60f,
        content = content,
    )
}
