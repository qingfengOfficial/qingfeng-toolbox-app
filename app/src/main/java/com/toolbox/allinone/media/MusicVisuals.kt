package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.LocalThemeDark

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme

/**
 * 音乐模块统一视觉底层：不改变全局主题，仅在音乐空间增加轻量环境光，
 * 让玻璃卡片与内容之间有层次，同时避免大面积纯色背景显得生硬。
 * 三风格差异：原生=纯色无光斑 / 玻璃=环境光斑 / iOS=更强更柔的 iOS 氛围光。
 */
@Composable
fun MusicAmbientBackdrop(
    modifier: Modifier = Modifier,
    accent: Pair<Color, Color>,
    content: @Composable () -> Unit,
) {
    val background = MaterialTheme.colorScheme.background
    val isVoyage = MusicThemeState.isVoyage()
    val isIos = MusicThemeState.isIos()
    val isGlass = MusicThemeState.style == "glass"
    // R125：iOS / 液态玻璃两档背景必须是纯实色分组背景（浅 #F2F2F7 / 深 #000 或 #1C1C1E），
    // 不允许装饰渐变 / 彩色光斑；原生档同样纯色无光斑。
    val baseBg = when {
        isVoyage -> MusicVoyage.paper(LocalThemeDark.current)
        // iOS 分组画布深色纯黑、浅色 #F2F2F7（卡片才是 #1C1C1E/#FFFFFF）。
        isIos -> if (LocalThemeDark.current) Color(0xFF000000) else Color(0xFFF2F2F7)
        isGlass -> if (LocalThemeDark.current) Color(0xFF000000) else Color(0xFFF2F2F7)
        else -> background
    }
    Box(modifier.fillMaxSize().background(baseBg)) {
        // 暖纸：米纸/深咖啡底上只留两团很淡的陶土红与焦糖光，不做高饱和玻璃光斑。
        if (isVoyage) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(MusicVoyage.pageBrush(LocalThemeDark.current))
            )
            Box(
                Modifier
                    .offset(x = (-120).dp, y = (-90).dp)
                    .size(420.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                MusicVoyage.Clay.copy(alpha = if (LocalThemeDark.current) 0.13f else 0.10f),
                                Color.Transparent,
                            )
                        )
                    )
            )
            Box(
                Modifier
                    .offset(x = 180.dp, y = 330.dp)
                    .size(340.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                MusicVoyage.Amber.copy(alpha = if (LocalThemeDark.current) 0.08f else 0.11f),
                                Color.Transparent,
                            )
                        )
                    )
            )
        }
        // 原生 / iOS / 液态玻璃：纯实色分组背景，不画装饰渐变 / 彩色光斑。
        content()
    }
}

fun musicAccentPalette(key: String): Pair<Color, Color> {
    val hash = key.hashCode().let { if (it == Int.MIN_VALUE) 0 else kotlin.math.abs(it) }
    val palettes = listOf(
        Pair(Color(0xFF7E57C2), Color(0xFF26A69A)),
        Pair(Color(0xFFEC407A), Color(0xFFFF7043)),
        Pair(Color(0xFF29B6F6), Color(0xFF5C6BC0)),
        Pair(Color(0xFFFFB74D), Color(0xFFEC407A)),
        Pair(Color(0xFF66BB6A), Color(0xFF26A69A)),
        Pair(Color(0xFFFFCA28), Color(0xFF7E57C2)),
    )
    return palettes[hash % palettes.size]
}
