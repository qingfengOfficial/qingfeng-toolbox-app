package com.toolbox.allinone.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.filetools.MtFileBrowserShowcase
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme

@PreviewTest
@Preview(name = "MT风格双窗口文件浏览器", widthDp = 390, heightDp = 780, showBackground = true)
@Composable
fun MtFileBrowserDualPaneScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MtFileBrowserShowcase()
    }
}
