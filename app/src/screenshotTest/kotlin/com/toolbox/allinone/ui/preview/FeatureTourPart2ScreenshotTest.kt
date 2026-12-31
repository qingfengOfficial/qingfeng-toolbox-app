package com.toolbox.allinone.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.rememberNavController
import com.android.tools.screenshot.PreviewTest
import com.toolbox.allinone.automation.AutomationScreen
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.filetools.*
import com.toolbox.allinone.filetools.panresolver.PanResolverScreen
import com.toolbox.allinone.media.MusicHomeScreen
import com.toolbox.allinone.media.MusicLibraryScreen
import com.toolbox.allinone.media.MusicPlaylistRecommendationsScreen
import com.toolbox.allinone.media.MusicRankingsScreen
import com.toolbox.allinone.media.VideoCenterScreen
import com.toolbox.allinone.media.videotools.VideoToolkitScreen
import com.toolbox.allinone.media.onlinecinema.OnlineCinemaScreen
import com.toolbox.allinone.reader.ReaderHubScreen
import com.toolbox.allinone.reader.ReaderSourceCenterScreen
import com.toolbox.allinone.ui.HomeScreen
import com.toolbox.allinone.ui.screens.*
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme
import com.toolbox.allinone.widget.WidgetCenterScreen
import com.toolbox.allinone.weather.*

@Composable
private fun tour(content: @Composable () -> Unit) {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) { content() }
}

@PreviewTest
@Preview(name = "文件与文档", widthDp = 390, heightDp = 1300, showBackground = true)
@Composable
fun FileToolsScreenshot() = tour { FileToolsScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "文件浏览", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun FileBrowserScreenshot() = tour { FileBrowserScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "PDF工具箱", widthDp = 390, heightDp = 1300, showBackground = true)
@Composable
fun PdfToolboxScreenshot() = tour { PdfToolboxScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "图片工具箱", widthDp = 390, heightDp = 1300, showBackground = true)
@Composable
fun ImageToolboxScreenshot() = tour { ImageToolboxScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "文档扫描", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun DocScanScreenshot() = tour { DocScanScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "Excel转PDF", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun ExcelPdfScreenshot() = tour { ExcelPdfScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "垃圾清理", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun FileCleanerScreenshot() = tour { FileCleanerScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "局域网传输中心", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun FileShareScreenshot() = tour { FileShareScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "文件洞察", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun FileInsightsScreenshot() = tour { FileInsightsScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "快传中心", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun LocalTransferScreenshot() = tour { LocalTransferCenterScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "网盘解析", widthDp = 390, heightDp = 1200, showBackground = true, locale = "zh-rCN")
@Composable
fun PanResolverScreenshot() = tour { PanResolverScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "批处理任务", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun BatchTaskScreenshot() = tour { BatchTaskScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "音乐首页", widthDp = 390, heightDp = 1500, showBackground = true)
@Composable
fun MusicHomeScreenshot() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val container = androidx.compose.runtime.remember { AppContainer(context) }
    tour { MusicHomeScreen(rememberNavController(), container) }
}

@PreviewTest
@Preview(name = "音乐排行榜页", widthDp = 390, heightDp = 1500, showBackground = true)
@Composable
fun MusicRankingsTourScreenshot() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val container = androidx.compose.runtime.remember { AppContainer(context) }
    tour { MusicRankingsScreen(rememberNavController(), container) }
}

@PreviewTest
@Preview(name = "本地音乐库", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun MusicLibraryScreenshot() = tour { MusicLibraryScreen(rememberNavController(), showNavBar = false) }

@PreviewTest
@Preview(name = "歌单推荐", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun MusicPlaylistScreenshot() = tour { MusicPlaylistRecommendationsScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "视频中心", widthDp = 390, heightDp = 1300, showBackground = true)
@Composable
fun VideoCenterScreenshot() = tour { VideoCenterScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "视频处理", widthDp = 390, heightDp = 1300, showBackground = true)
@Composable
fun VideoToolkitScreenshot() = tour { VideoToolkitScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "在线影视", widthDp = 390, heightDp = 1300, showBackground = true)
@Composable
fun OnlineCinemaScreenshot() = tour { OnlineCinemaScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "阅读中心", widthDp = 390, heightDp = 1300, showBackground = true)
@Composable
fun ReaderHubScreenshot() = tour { ReaderHubScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "阅读换源与更新", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun ReaderSourceScreenshot() = tour { ReaderSourceCenterScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "文字工具", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun TextToolsScreenshot() = tour { TextToolsScreen(rememberNavController()) }


/** 预览用样例数据：字段结构对齐国内天气接口真实响应，仅用于渲染设计稿，不代表实时观测。 */
private fun previewWeatherData(): WeatherData {
    val city = CityInfo(
        name = "赣州", province = "江西", adcode = "360700",
        lat = 25.8466, lon = 114.9326, district = "章贡区", isLocation = true
    )
    val current = CurrentWeather(
        temp = 7, feelsLike = 5, condition = "阴", icon = 3,
        humidity = 88, windDir = "北风", windSpeed = 8.75, windScale = "3级",
        pressure = 1011, visibility = 12.4, cloudCover = 98, dewPoint = 5,
        uvIndex = 0, observeTime = "00:06", isValid = true
    )
    val hourly = List(24) { i ->
        val sky = when (i) {
            in 0..5 -> "小雨" to 61
            in 6..11 -> "阴" to 3
            in 12..17 -> "多云" to 2
            else -> "晴夜" to 150
        }
        HourlyForecast(
            hour = "%02d".format(i), temp = listOf(5, 5, 4, 4, 4, 5, 6, 7, 8, 9, 9, 8, 8, 7, 7, 6, 6, 5, 5, 4, 4, 4, 3, 3)[i],
            condition = sky.first, icon = sky.second, pop = if (i in 0..7) 40 else 10,
            windDir = "北风", windSpeed = 8.0, humidity = 85, pressure = 1012, windScale = "3级"
        )
    }
    val weekdays = listOf("今天", "明天", "后天", "周二", "周三", "周四", "周五")
    val days = listOf(
        Triple("2026-12-19", 10 to 5, "小雨" to 61),
        Triple("2026-12-20", 8 to 4, "阴" to 3),
        Triple("2026-12-21", 11 to 4, "多云" to 2),
        Triple("2026-12-22", 13 to 5, "晴" to 0),
        Triple("2026-12-23", 14 to 6, "晴" to 0),
        Triple("2026-12-24", 12 to 7, "多云" to 2),
        Triple("2026-12-25", 10 to 6, "阴" to 3),
    )
    val daily = days.mapIndexed { i, (date, temps, sky) ->
        DailyForecast(
            date = date, weekDay = weekdays[i],
            iconDay = sky.second, iconNight = if (sky.second == 0) 150 else sky.second,
            conditionDay = sky.first, conditionNight = if (sky.first == "晴") "晴夜" else sky.first,
            tempMax = temps.first, tempMin = temps.second, pop = if (i == 0) 60 else 20,
            windDir = "北风", windScaleDay = "3级", windScaleNight = "2级",
            uvIndex = if (sky.first == "晴") 4 else 1, humidity = 82, pressure = 1014
        )
    }
    return WeatherData(
        city = city, current = current, hourly = hourly, daily = daily,
        alerts = listOf(
            WeatherAlert(
                title = "江西省气象台发布大风蓝色预警", level = "蓝色", type = "大风",
                content = "预计未来 24 小时部分地区阵风可达 6 级，请注意防范。",
                pubTime = "12-18 16:00", severity = 1
            )
        ),
        alertsAvailable = true,
        airQuality = AirQuality(
            aqi = 13, level = "一级", category = "优", pm25 = 7.0, pm10 = 13.0,
            o3 = 31.0, no2 = 13.0, so2 = 4.0, co = 0.6, description = "国内 AQI（中国标准）"
        ),
        indices = listOf(
            LifeIndex(name = "防晒", category = "最弱", level = 1, description = "最弱"),
            LifeIndex(name = "穿衣", category = "较冷", level = 3, description = "较冷"),
            LifeIndex(name = "洗车", category = "适宜", level = 1, description = "适宜"),
            LifeIndex(name = "舒适度", category = "较舒适", level = 1, description = "较舒适"),
            LifeIndex(name = "感冒", category = "易发", level = 3, description = "易发"),
        ),
        diagnostics = WeatherDiagnostics(
            sourceLabel = "国内天气接口", checkedAt = 1797606000000L
        )
    )
}

@PreviewTest
@Preview(name = "天气", widthDp = 390, heightDp = 1960, showBackground = true)
@Composable
fun WeatherTourScreenshot() = tour { WeatherScreenV3(previewData = previewWeatherData()) }

@PreviewTest
@Preview(name = "天气数据卡", widthDp = 390, heightDp = 1980, showBackground = true)
@Composable
fun WeatherLowerTourScreenshot() = tour { WeatherScreenV3(previewData = previewWeatherData(), previewStartItemIndex = 6) }

@PreviewTest
@Preview(name = "日历", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun CalendarTourScreenshot() = tour { CalendarScreen() }

@PreviewTest
@Preview(name = "待办清单", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun TodoTourScreenshot() = tour { TodoScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "计时器", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun TimerTourScreenshot() = tour { TimerScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "白噪音", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun WhiteNoiseScreenshot() = tour { WhiteNoiseScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "工作台", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun WorkbenchScreenshot() = tour { WorkbenchScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "任务中心", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun TaskCenterScreenshot() = tour { TaskCenterScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "主题工作室", widthDp = 390, heightDp = 1400, showBackground = true)
@Composable
fun ThemeStudioScreenshot() = tour { ThemeStudioScreen(onBack = {}) }

@PreviewTest
@Preview(name = "工具索引", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun ToolIndexScreenshot() = tour { ToolIndexScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "工具管理", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun ToolManagerScreenshot() = tour { ToolManagerScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "桌面小组件", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun WidgetCenterScreenshot() = tour { WidgetCenterScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "应用搜索", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun AppSearchScreenshot() = tour { AppSearchScreen(rememberNavController()) }


@PreviewTest
@Preview(name = "健康工具", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun HealthScreenshot() = tour { HealthScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "指南针", widthDp = 390, heightDp = 900, showBackground = true)
@Composable
fun CompassScreenshot() = tour { CompassScreen() }

@PreviewTest
@Preview(name = "水平仪", widthDp = 390, heightDp = 900, showBackground = true)
@Composable
fun LevelScreenshot() = tour { LevelScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "手电筒", widthDp = 390, heightDp = 900, showBackground = true)
@Composable
fun FlashScreenshot() = tour { FlashScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "放大镜", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun MagnifierScreenshot() = tour { MagnifierScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "红外遥控", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun InfraredScreenshot() = tour { InfraredRemoteScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "汇率换算", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun CurrencyScreenshot() = tour { CurrencyScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "网速测试", widthDp = 390, heightDp = 900, showBackground = true)
@Composable
fun SpeedScreenshot() = tour { SpeedScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "网络诊断", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun NetworkDiagnosticsScreenshot() = tour { NetworkDiagnosticsScreen(rememberNavController()) }


@PreviewTest
@Preview(name = "备份恢复", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun BackupRestoreScreenshot() = tour { BackupRestoreScreen(onBack = {}) }

@PreviewTest
@Preview(name = "通知中心", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun NotificationCenterScreenshot() = tour { NotificationCenterScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "权限中心", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun PermissionCenterScreenshot() = tour { PermissionCenterScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "密保箱", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun SecretVaultScreenshot() = tour { SecretVaultScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "收藏", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun FavoritesScreenshot() = tour { FavoritesScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "记录", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun RecordsScreenshot() = tour { RecordsScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "最近操作", widthDp = 390, heightDp = 900, showBackground = true)
@Composable
fun RecentOperationsScreenshot() = tour { RecentOperationsScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "全局搜索", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
fun GlobalSearchScreenshot() = tour { GlobalSearchScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "开源许可", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun OpenSourceScreenshot() = tour { OpenSourceScreen(onBack = {}) }

@PreviewTest
@Preview(name = "诊断", widthDp = 390, heightDp = 1200, showBackground = true)
@Composable
fun DiagnosticTourScreenshot() = tour { DiagnosticScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "设计系统预览", widthDp = 390, heightDp = 1400, showBackground = true)
@Composable
fun DesignPreviewScreenshot() = tour { DesignSystemPreviewScreen(onBack = {}) }

@PreviewTest
@Preview(name = "自动化", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun AutomationTourScreenshot() = tour { AutomationScreen(rememberNavController()) }

@PreviewTest
@Preview(name = "首页", widthDp = 390, heightDp = 1100, showBackground = true)
@Composable
fun HomeTourScreenshot() = tour { HomeScreen(rememberNavController()) }
