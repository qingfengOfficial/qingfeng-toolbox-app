package com.toolbox.allinone.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.media.MusicThemeState
import com.toolbox.allinone.media.MusicVoyageMiniModel
import com.toolbox.allinone.media.MusicVoyageMiniPlayer
import com.toolbox.allinone.ui.GlassHomeFullPreview
import com.toolbox.allinone.ui.IosHomeFullPreview
import com.toolbox.allinone.ui.screens.ThemePackCard
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.ThemePacks
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme

@PreviewTest
@Preview(name = "R62 液态玻璃首页功能区", widthDp = 390, heightDp = 920, showBackground = true)
@Composable
fun R62GlassHomeDockScreenshot() {
    GlassHomeFullPreview()
}

@PreviewTest
@Preview(name = "R62 iOS 首页功能区", widthDp = 390, heightDp = 920, showBackground = true)
@Composable
fun R62IosHomeDockScreenshot() {
    IosHomeFullPreview()
}

@PreviewTest
@Preview(name = "R62 一键主题套装", widthDp = 390, heightDp = 360, showBackground = true)
@Composable
fun R62ThemePacksScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GLASS) {
        CompositionLocalProvider(LocalMotionEnabled provides false) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("一键主题套装", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemePacks.all.take(2).forEachIndexed { index, pack ->
                        ThemePackCard(pack = pack, selected = index == 0, onClick = {})
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemePacks.all.drop(2).take(2).forEach { pack ->
                        ThemePackCard(pack = pack, selected = false, onClick = {})
                    }
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "R62 音乐 Voyage 迷你播放器", widthDp = 390, heightDp = 220, showBackground = true)
@Composable
fun R62VoyageMiniPlayerScreenshot() {
    MusicThemeState.set("voyage")
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.VOYAGE) {
        CompositionLocalProvider(LocalMotionEnabled provides false) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF6EFE3))
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                MusicVoyageMiniPlayer(
                    model = MusicVoyageMiniModel(
                        title = "晨雾里的海",
                        artist = "林屿",
                        album = "潮汐来信",
                        quality = "FLAC",
                        isPlaying = true,
                        progress = 0.46f,
                    ),
                    onOpen = {},
                    onToggle = {},
                    onNext = {},
                    onClose = {},
                )
            }
        }
    }
}