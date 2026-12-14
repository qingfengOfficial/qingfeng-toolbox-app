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
    val isNative = MusicThemeState.isNative()
    val isIos = MusicThemeState.isIos()
    val isVoyage = MusicThemeState.isVoyage()
    // iOS 模式：背景底色用 iOS 系统色（浅 #F2F2F7 / 深 #1C1C1E），一眼可辨
    val baseBg = when {
        isVoyage -> MusicVoyage.paper(LocalThemeDark.current)
        isIos -> if (LocalThemeDark.current) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
        else -> background
    }
    Box(modifier.fillMaxSize().background(baseBg)) {
        // Voyage：米纸/深咖啡底上只留两团很淡的陶土红与焦糖光，不做高饱和玻璃光斑。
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
        // 原生风格：纯色背景，不画光斑（干净利落）
        if (!isNative && !isVoyage) {
            // iOS 风格：更大更柔的光斑 + 更明显氛围
            val blobSize = if (isIos) 360.dp else 290.dp
            val alpha1 = if (isIos) 0.28f else 0.20f
            val alpha2 = if (isIos) 0.20f else 0.14f
            Box(
                Modifier
                    .offset(x = (-90).dp, y = (-70).dp)
                    .size(blobSize)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(accent.first.copy(alpha = alpha1), Color.Transparent),
                        )
                    )
            )
            Box(
                Modifier
                    .offset(x = 150.dp, y = 250.dp)
                    .size(if (isIos) 300.dp else 250.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(accent.second.copy(alpha = alpha2), Color.Transparent),
                        )
                    )
            )
        }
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
