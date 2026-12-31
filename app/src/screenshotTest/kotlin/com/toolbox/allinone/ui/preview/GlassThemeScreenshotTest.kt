package com.toolbox.allinone.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.ui.GlassHomeDarkPreview
import com.toolbox.allinone.ui.GlassHomeFullPreview

@PreviewTest
@Preview(name = "液态玻璃 完整首页", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun GlassHomeFullScreenshot() {
    GlassHomeFullPreview()
}

@PreviewTest
@Preview(name = "液态玻璃 深色首页", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun GlassHomeDarkScreenshot() {
    GlassHomeDarkPreview()
}

