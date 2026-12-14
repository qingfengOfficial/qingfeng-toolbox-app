package com.toolbox.allinone.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.ui.GoogleHomeComponentsPreview
import com.toolbox.allinone.ui.GoogleHomeFullPreview
import com.toolbox.allinone.ui.IosHomeDarkPreview
import com.toolbox.allinone.ui.IosHomeEmptyPreview
import com.toolbox.allinone.ui.IosHomeFullPreview
import com.toolbox.allinone.media.MusicRankingPreview
import com.toolbox.allinone.ui.screens.GoogleThemeCardsPreview
import com.toolbox.allinone.ui.screens.GoogleThemeStudioCardsPreview
import com.toolbox.allinone.ui.screens.IosControlsPreview

@PreviewTest
@Preview(name = "Google 首页", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun GoogleHomeScreenshot() {
    GoogleHomeComponentsPreview()
}

@PreviewTest
@Preview(name = "Google 完整首页", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
fun GoogleHomeFullScreenshot() {
    GoogleHomeFullPreview()
}

@PreviewTest
@Preview(name = "Google 主题卡", widthDp = 390, heightDp = 780, showBackground = true)
@Composable
fun GoogleThemeCardsScreenshot() {
    GoogleThemeCardsPreview()
}

@PreviewTest
@Preview(name = "Google 主题工作室", widthDp = 390, heightDp = 1120, showBackground = true)
@Composable
fun GoogleThemeStudioScreenshot() {
    GoogleThemeStudioCardsPreview()
}

@PreviewTest
@Preview(name = "iOS 完整首页", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun IosHomeFullScreenshot() {
    IosHomeFullPreview()
}

@PreviewTest
@Preview(name = "iOS 深色首页", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun IosHomeDarkScreenshot() {
    IosHomeDarkPreview()
}

@PreviewTest
@Preview(name = "iOS 最近空态", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun IosHomeEmptyScreenshot() {
    IosHomeEmptyPreview()
}

@PreviewTest
@Preview(name = "iOS 控件画廊", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun IosControlsScreenshot() {
    IosControlsPreview()
}

@PreviewTest
@Preview(name = "音乐排行榜", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun MusicRankingScreenshot() {
    MusicRankingPreview()
}
