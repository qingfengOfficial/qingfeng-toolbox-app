@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.EmojiSymbols
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Loupe
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.domain.RecentOperationManager
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.automation.AutomationScreen
import com.toolbox.allinone.filetools.DocScanScreen
import com.toolbox.allinone.filetools.ExcelPdfScreen
import com.toolbox.allinone.filetools.ImageToolboxScreen
import com.toolbox.allinone.filetools.PdfToolboxScreen
import com.toolbox.allinone.reader.ReaderHubScreen
import com.toolbox.allinone.reader.ReaderSourceCenterScreen
import com.toolbox.allinone.ui.recordToolUsage
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.qfClickable
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip



/**
 * 工具归并层（Round248）。
 *
 * 工具中心一度堆到 50+ 个一级入口，像「时钟 / 番茄钟 / 待办 / 倒数日」这类
 * 同属时间域的功能各自占一张卡，用户要滑很久才能找到目标。这里做一层
 * 「合并入口」：一级入口只保留一个合集卡，进页面后再按功能分条进入，
 * 各个功能页本身、路由、快捷方式和全局搜索都保持原样，不破坏已有深链。
 */
data class ToolHubItem(
    val name: String,
    val desc: String,
    val route: String,
    val icon: ImageVector,
    val tag: String? = null
)

data class ToolHub(
    val id: String,
    val title: String,
    val subtitle: String,
    val heroTitle: String,
    val heroSubtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val items: List<ToolHubItem>,
    /** 合集外但常和这里一起用的工具 route，只做跳转，不占用一级入口。 */
    val related: List<String> = emptyList()
) {
    val route: String get() = QfRoutes.TOOL_HUB_PREFIX + id
}

private val HubCyan = Color(0xFF2BB6C4)
private val HubBlue = Color(0xFF4C8DFF)
private val HubViolet = Color(0xFF8E7CFF)
private val HubAmber = Color(0xFFF0A03C)
private val HubGreen = Color(0xFF26B47A)
private val HubRose = Color(0xFFE9628C)

val toolHubs: List<ToolHub> = listOf(
    ToolHub(
        id = "time",
        title = "时间与专注",
        subtitle = "闹钟、番茄钟、待办、倒数日与自动化",
        heroTitle = "一天的时间底座",
        heroSubtitle = "把「现在几点」「接下来做什么」「还有几天」放进同一个入口：时钟负责时刻，番茄钟负责专注，待办负责清单，倒数日负责节点，自动化负责把安排跑起来；日历已整合为独立工作台。",
        icon = Icons.Default.Schedule,
        accent = HubCyan,
        items = listOf(
            ToolHubItem("时钟", "闹钟、倒计时、世界时钟与秒表", "clock", Icons.Default.Schedule, "常用"),
            ToolHubItem("番茄钟", "25 分钟专注 + 5 分钟休息，记录今日番茄", QfRoutes.TOOL_POMODORO, Icons.Default.Timer, "专注"),
            ToolHubItem("待办清单", "优先级、截止日与完成归档", QfRoutes.TOOL_TODO, Icons.Default.Checklist),
            ToolHubItem("倒数日", "考试、生日、纪念日还有多少天", QfRoutes.TOOL_COUNTDOWN, Icons.Default.Event),
            ToolHubItem("自动化", "按时间触发通知并跳到指定功能", "automation", Icons.Default.AutoMode)
        ),
        related = listOf(QfRoutes.TOOL_DATE, QfRoutes.TOOL_NOISE, "tool_memo")
    ),
    ToolHub(
        id = "sensor",
        title = "传感器与检测",
        subtitle = "指南针、水平仪、放大镜、手电筒与遥控",
        heroTitle = "把手机当随身测量工具",
        heroSubtitle = "指南针、水平仪、放大镜、手电筒与红外遥控都依赖传感器或相机权限，合成一个入口后，权限申请与校准提示可以在同一处处理。",
        icon = Icons.Default.Straighten,
        accent = HubBlue,
        items = listOf(
            ToolHubItem("指南针", "方向、方位角与校准", "compass", Icons.Default.Explore),
            ToolHubItem("水平仪", "实时气泡水平仪、倾角读数与校准归零", QfRoutes.TOOL_LEVEL, Icons.Default.Straighten),
            ToolHubItem("放大镜", "相机实时放大，支持双指缩放、冻结与保存", QfRoutes.TOOL_MAGNIFIER, Icons.Default.Loupe, "需相机"),
            ToolHubItem("手电筒", "常亮 / SOS / 爆闪与屏幕白光", QfRoutes.TOOL_FLASH, Icons.Default.FlashlightOn),
            ToolHubItem("红外遥控", "检测红外发射并发送遥控码", QfRoutes.TOOL_INFRARED, Icons.Default.SettingsRemote, "需红外")
        ),
        related = listOf("tool_health", QfRoutes.TOOL_NOISE)
    ),
    ToolHub(
        id = "device",
        title = "设备与应用",
        subtitle = "硬件信息、应用库与安装包",
        heroTitle = "先看机器，再看装了什么",
        heroSubtitle = "设备信息给出 SOC / GPU / 屏幕 / 相机 / 电池，应用搜索给出应用库、签名、权限与安装包导出；排查兼容性或找包时两头对照。",
        icon = Icons.Default.PhoneAndroid,
        accent = HubGreen,
        items = listOf(
            ToolHubItem("设备信息", "SOC、GPU、ROM、屏幕、相机、存储与电池", QfRoutes.TOOL_DEVICE, Icons.Default.PhoneAndroid, "常用"),
            ToolHubItem("应用搜索", "应用库、收藏、详情、签名权限与安装包导出", QfRoutes.APP_SEARCH, Icons.Default.Apps)
        ),
        related = listOf(QfRoutes.TOOL_HUB_NETWORK, QfRoutes.FILE_SHARE)
    ),
    ToolHub(
        id = "network",
        title = "网络与接口",
        subtitle = "连通性与网速测试",
        heroTitle = "先测通，再看速度",
        heroSubtitle = "网络诊断看 Ping / DNS / 端口与 IP 子网，网速测试看延迟与带宽；出问题时可以顺着这条链路逐层排查。",
        icon = Icons.Default.NetworkCheck,
        accent = HubAmber,
        items = listOf(
            ToolHubItem("网络诊断", "Ping、DNS 解析、TCP 端口连通性与 IPv4/IPv6 子网计算", QfRoutes.NETWORK_DIAG, Icons.Default.NetworkCheck, "联网"),
            ToolHubItem("网速测试", "延迟、抖动、丢包与下载带宽测速", QfRoutes.TOOL_SPEED, Icons.Default.Speed, "联网")
        ),
        related = listOf(QfRoutes.TOOL_HUB_DEVICE, QfRoutes.FILE_SHARE)
    ),
    ToolHub(
        id = "docs",
        title = "文档与图像",
        subtitle = "PDF、图片、表格与扫描",
        heroTitle = "纸质、图片、表格都能出文件",
        heroSubtitle = "四个页面共用同一套文件选择、导出与缓存目录：PDF 做页级操作，图片做像素级操作，Excel 转 PDF 保留表格结构，扫描把多页照片拼成 A4 PDF。",
        icon = Icons.Default.PictureAsPdf,
        accent = HubBlue,
        items = listOf(
            ToolHubItem("PDF 工具箱", "合并、拆分、互转、裁剪、页码、水印、批注、签名与加解密", QfRoutes.PDF_TOOLBOX, Icons.Default.PictureAsPdf, "常用"),
            ToolHubItem("图片工具箱", "裁剪、证件照人脸对齐、拼图、长图、水印、EXIF 与扩展元数据", QfRoutes.IMAGE_TOOLBOX, Icons.Default.PhotoLibrary),
            ToolHubItem("Excel 转 PDF", "多工作表、合并单元格、列宽行高与分页导出", QfRoutes.EXCEL_PDF, Icons.Default.TableChart),
            ToolHubItem("文档扫描", "多页导入、灰度/增强/黑白、去边并导出多页 PDF", QfRoutes.DOC_SCAN, Icons.Default.DocumentScanner)
        ),
        related = listOf("file_tools", QfRoutes.CONVERSION_TASKS, QfRoutes.BATCH_TASKS, QfRoutes.FILE_INSIGHTS)
    ),
    ToolHub(
        id = "reading",
        title = "阅读中心",
        subtitle = "书架、换源与更新检查",
        heroTitle = "读到哪里，源就换到哪里",
        heroSubtitle = "小说阅读负责书架与正文，换源与更新负责书源对齐和目录刷新；两者的阅读进度共用同一份本地记录。",
        icon = Icons.AutoMirrored.Filled.MenuBook,
        accent = HubRose,
        items = listOf(
            ToolHubItem("小说阅读", "TXT / EPUB、在线书库、书架、书签与正文搜索", QfRoutes.READER_HUB, Icons.AutoMirrored.Filled.MenuBook, "常用"),
            ToolHubItem("换源与更新", "一键换源、目录更新检查与章节进度对齐", QfRoutes.READER_SOURCE_CENTER, Icons.Default.SwapHoriz)
        ),
        related = listOf(QfRoutes.DATA_CENTER, "tool_memo", QfRoutes.TOOL_NOISE)
    )
)

fun toolHubById(id: String?): ToolHub? = toolHubs.firstOrNull { it.id == id }

@Composable
fun ToolHubScreen(navController: NavController, hubId: String?) {
    val hub = toolHubById(hubId)
    if (hub == null) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "功能合集",
                subtitle = "入口不存在"
            )
            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                QfEmptyPanel(
                    title = "这个合集不存在",
                    message = "入口可能已经调整，回到工具中心重新选择即可。",
                    actionLabel = "返回",
                    onAction = { navController.popBackStack() }
                )
            }
        }
        return
    }
    val context = LocalContext.current
    var selectedRoute by rememberSaveable(hub.id) {
        mutableStateOf(hub.items.firstOrNull()?.route.orEmpty())
    }
    val current = hub.items.firstOrNull { it.route == selectedRoute } ?: hub.items.first()
    Column(modifier = Modifier.fillMaxSize()) {
        // 合并工作台：直接渲染真实功能页，不再先列出「合集内功能」卡片列表。
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            key(current.route) {
                HubEmbeddedTool(navController, current.route)
            }
        }
        MergedToolTabBar(
            tabs = hub.items.map { WorkspaceTab(it.name, it.icon, it.route) },
            selectedRoute = current.route,
            onSelect = { tab ->
                selectedRoute = tab.route
                recordToolUsage(context, tab.route)
            },
            onBack = { navController.popBackStack() },
        )
    }
}

@Composable
private fun HubEmbeddedTool(navController: NavController, route: String) {
    when (route) {
        // 时间与专注
        "clock" -> ClockScreen()
        QfRoutes.TOOL_POMODORO -> PomodoroScreen(navController)
        QfRoutes.TOOL_TODO -> TodoScreen(navController)
        QfRoutes.TOOL_COUNTDOWN -> CountdownScreen(navController)
        "calendar" -> CalendarScreen()
        "automation" -> AutomationScreen(navController)
        // 传感器与检测
        "compass" -> CompassScreen()
        QfRoutes.TOOL_LEVEL -> LevelScreen(navController)
        QfRoutes.TOOL_MAGNIFIER -> MagnifierScreen(navController)
        QfRoutes.TOOL_FLASH -> FlashScreen(navController)
        QfRoutes.TOOL_INFRARED -> InfraredRemoteScreen(navController)
        // 密码与验证
        QfRoutes.TOOL_PASSWORD -> PasswordScreen(navController)
        // 设备与应用
        QfRoutes.TOOL_DEVICE -> DeviceScreen(navController)
        QfRoutes.APP_SEARCH -> AppSearchScreen(navController)
        // 网络与接口
        QfRoutes.NETWORK_DIAG -> NetworkDiagnosticsScreen(navController)
        QfRoutes.TOOL_SPEED -> SpeedScreen(navController)
        // 文档与图像
        QfRoutes.PDF_TOOLBOX -> PdfToolboxScreen(navController)
        QfRoutes.IMAGE_TOOLBOX -> ImageToolboxScreen(navController)
        QfRoutes.EXCEL_PDF -> ExcelPdfScreen(navController)
        QfRoutes.DOC_SCAN -> DocScanScreen(navController)
        // 阅读中心
        QfRoutes.READER_HUB -> ReaderHubScreen(navController)
        QfRoutes.READER_SOURCE_CENTER -> ReaderSourceCenterScreen(navController)
        else -> {
            // 防兜底：未来新增合集项若未映射，自动跳转到真实页面，避免白屏。
            androidx.compose.runtime.LaunchedEffect(route) {
                navController.navigate(route) { launchSingleTop = true }
            }
        }
    }
}

/** 「上次使用」的人话时间：刚刚 / N 分钟前 / N 小时前 / 昨天 / M月d日。 */
private fun relativeUsedLabel(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    if (diff < 0) return "刚刚"
    val minutes = diff / 60_000L
    return when {
        minutes < 1 -> "刚刚用过"
        minutes < 60 -> "${minutes} 分钟前用过"
        minutes < 60 * 24 -> "${minutes / 60} 小时前用过"
        minutes < 60 * 48 -> "昨天用过"
        else -> {
            val calendar = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
            "${calendar.get(java.util.Calendar.MONTH) + 1}月${calendar.get(java.util.Calendar.DAY_OF_MONTH)}日用过"
        }
    }
}

@Composable
private fun HubEntryCard(item: ToolHubItem, accent: Color, lastUsedLabel: String?, onClick: () -> Unit) {
    MochiListCard(modifier = Modifier.fillMaxWidth().qfClickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.12f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(item.icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    item.tag?.let { tag ->
                        Surface(shape = RoundedCornerShape(6.dp), color = accent.copy(alpha = 0.14f)) {
                            Text(
                                tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    item.desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                lastUsedLabel?.let { label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.copy(alpha = 0.85f)
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
