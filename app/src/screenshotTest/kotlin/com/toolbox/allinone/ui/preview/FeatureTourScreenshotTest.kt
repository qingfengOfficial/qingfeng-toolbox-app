package com.toolbox.allinone.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.rememberNavController
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.ui.AnnouncementSheet
import com.toolbox.allinone.ui.screens.*
import com.toolbox.allinone.ui.theme.ToolboxTheme
import com.toolbox.allinone.ui.theme.ThemeStyle

@PreviewTest
@Preview(name = "合集-时间与专注", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun HubTimeScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ToolHubScreen(navController = rememberNavController(), hubId = "time")
    }
}

@PreviewTest
@Preview(name = "合集-传感器与检测", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun HubSensorScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ToolHubScreen(navController = rememberNavController(), hubId = "sensor")
    }
}

@PreviewTest
@Preview(name = "合集-密码与验证", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun HubSecurityScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ToolHubScreen(navController = rememberNavController(), hubId = "security")
    }
}

@PreviewTest
@Preview(name = "合集-颜色与图标", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun HubDesignScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ToolHubScreen(navController = rememberNavController(), hubId = "design")
    }
}

@PreviewTest
@Preview(name = "合集-设备与应用", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun HubDeviceScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ToolHubScreen(navController = rememberNavController(), hubId = "device")
    }
}

@PreviewTest
@Preview(name = "合集-网络与接口", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun HubNetworkScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ToolHubScreen(navController = rememberNavController(), hubId = "network")
    }
}

@PreviewTest
@Preview(name = "合集-文档与图像", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun HubDocsScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ToolHubScreen(navController = rememberNavController(), hubId = "docs")
    }
}

@PreviewTest
@Preview(name = "合集-阅读中心", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun HubReadingScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ToolHubScreen(navController = rememberNavController(), hubId = "reading")
    }
}

@PreviewTest
@Preview(name = "全部工具", widthDp = 390, heightDp = 1400, showBackground = true)
@Composable
fun ToolsListScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ToolsScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "设置", widthDp = 390, heightDp = 1600, showBackground = true)
@Composable
fun SettingsTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        SettingsScreen()
    }
}

@PreviewTest
@Preview(name = "公告与更新", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun AnnouncementScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val prefs = androidx.compose.runtime.remember {
            context.getSharedPreferences("toolbox_prefs", android.content.Context.MODE_PRIVATE)
        }
        AnnouncementSheet(prefs = prefs, onDismiss = {})
    }
}

@PreviewTest
@Preview(name = "计算器", widthDp = 390, heightDp = 900, showBackground = true)
@Composable
fun CalculatorTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        CalculatorScreen(
            navController = rememberNavController(),
            viewModel = com.toolbox.allinone.ui.screens.calculator.CalculatorViewModel(),
        )
    }
}

@PreviewTest
@Preview(name = "单位换算", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun ConverterTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ConverterScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "日期计算", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun DateTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        DateScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "二维码", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun QrCodeTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        QRCodeScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "随机工具", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun RandomTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        RandomScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "密码生成", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun PasswordTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        PasswordScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "加密与哈希", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun CryptoTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        com.toolbox.allinone.security.CryptoHashScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "备忘录", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun MemoTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        MemoScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "倒数日", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun CountdownTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        CountdownScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "番茄钟", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun PomodoroTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        PomodoroScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "时钟", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun ClockTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ClockScreen()
    }
}

@PreviewTest
@Preview(name = "垃圾分类", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun GarbageTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        GarbageSortScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "八字排盘", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun BaziTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        BaziScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "图标库", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun IconsTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        IconsScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "颜色工具", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun ColorTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        ColorScreen(navController = rememberNavController())
    }
}

@PreviewTest
@Preview(name = "设备信息", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun DeviceTourScreenshot() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        DeviceScreen(navController = rememberNavController())
    }
}
