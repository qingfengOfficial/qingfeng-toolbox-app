@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.animation.AnimatedItemVisibility
import com.toolbox.allinone.ui.recordToolUsage
import com.toolbox.allinone.domain.RecentOperationManager
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.ToolAccentColor
import com.toolbox.allinone.ui.theme.FeatureStatusChip
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.qfClickable
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfQuickAction
import com.toolbox.allinone.ui.theme.QfQuickActionRail
import com.toolbox.allinone.ui.theme.qfAdaptiveColumns
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.filetools.FileReaderRoute
import com.toolbox.allinone.media.MediaPlayerRoute
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.Screen
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton

/**
 * 工具中心以类原生列表为主，不再把所有功能压缩成大量小方格。
 * 宽屏设备自动使用双列，手机保持单列，保证标题、说明和状态都可读。
 */
data class ToolItem(
    val name: String,
    val icon: ImageVector,
    val route: String,
    val description: String = "",
    val category: String = "常用",
    val badge: String? = null,
    val offline: Boolean = true,
    val capabilities: List<String> = emptyList(),
    /** 生活工具的二级页面：只在「生活工具」聚合入口里出现，首页网格不再重复铺卡。 */
    val hiddenInGrid: Boolean = false
)

val toolItems = listOf(
    ToolItem("计算器", Icons.Default.Calculate, "tool_calc", "普通与科学计算、历史记录", "计算", "成熟", true, listOf("科学", "历史", "DEG/RAD")),
    ToolItem("单位换算", Icons.Default.SwapHoriz, "tool_converter", "10 类单位、60+ 单位、交换与常用参考", "计算", "加强", true, listOf("长度", "重量", "温度", "数据", "角度", "压力")),
    ToolItem("汇率换算", Icons.Default.CurrencyExchange, "tool_currency", "多币种看板、互换、离线缓存与近 7 日走势", "计算", "加强", false, listOf("多币种", "离线缓存", "走势")),
    ToolItem("文字工具", Icons.Default.TextFields, "tool_text", "统计、转换、编码、JSON、正则五合一", "文本", "加强", true, listOf("统计", "编码", "JSON", "正则")),
    ToolItem("文件与文档", Icons.Default.FolderOpen, "file_tools", "浏览、预览、PDF/图片/Excel/扫描、转换与清理", "文件", "核心", true, listOf("SAF", "文档处理", "批处理", "快传")),
    ToolItem("文档与图像", Icons.Default.PictureAsPdf, QfRoutes.TOOL_HUB_DOCS, "PDF、图片、Excel 转 PDF 与文档扫描", "文件", "合并", true, listOf("PDF 16 种操作", "图片处理", "Excel→PDF", "多页扫描"), hiddenInGrid = true),
    ToolItem("PDF 工具箱", Icons.Default.PictureAsPdf, QfRoutes.PDF_TOOLBOX, "合并、拆分、互转、裁剪、页码、水印、重绘、加解密与签名 19 种操作", "文件", "加强", true, listOf("合并 / 拆分 / 提取", "PDF ↔ 图片", "页序 / 裁剪", "页码 / 水印", "批注 / 数字签名", "文档信息 / 解密"), hiddenInGrid = true),
    ToolItem("图片工具箱", Icons.Default.PhotoLibrary, QfRoutes.IMAGE_TOOLBOX, "裁剪、证件照人脸对齐、旋转、压缩、拼图、水印和 EXIF", "文件", "加强", true, listOf("裁剪", "拼图/长图", "文字水印", "EXIF"), hiddenInGrid = true),
    ToolItem("Excel 转 PDF", Icons.Default.TableChart, QfRoutes.EXCEL_PDF, "多工作表、合并单元格、列宽行高、纸张分页与本地 PDF 导出", "文件", "新", true, listOf("xlsx", "多工作表", "合并单元格", "分页"), hiddenInGrid = true),
    ToolItem("文档扫描", Icons.Default.DocumentScanner, QfRoutes.DOC_SCAN, "多页导入、灰度/增强/黑白、去边并导出多页 PDF", "文件", "新", true, listOf("多页", "增强", "A4", "PDF"), hiddenInGrid = true),
    ToolItem("局域网传输中心", Icons.Default.Share, QfRoutes.FILE_SHARE, "快传协议应用内设备发现、文件夹发送、接收审批与传输队列", "文件", null, true, listOf("设备发现", "二维码配对", "发送与接收", "文件夹传输")),
    ToolItem("网盘解析", Icons.Default.CloudDownload, QfRoutes.PAN_RESOLVER, "清风网盘解析：分享链接、提取码、账号与下载工作台", "文件", "独立", false, listOf("分享链接识别", "提取码", "链接解析", "独立账号")),
    ToolItem("垃圾清理", Icons.Default.CleaningServices, "file_cleaner", "深度扫描缓存、临时文件、残留与大文件并一键清理", "文件", null, true, listOf("缓存", "残留", "深度扫描"), hiddenInGrid = true),
    ToolItem("音乐播放器", Icons.Default.MusicNote, "tool_music", "网易云风格本地音乐播放：旋转封面、播放模式、喜欢、定时关闭", "媒体", null, true, listOf("旋转封面", "播放模式", "喜欢", "定时")),
    ToolItem("视频播放器", Icons.Default.Movie, QfRoutes.VIDEO_CENTER, "本地片库、网络直链、目录搜索、接口管理，并内置在线影视与 IPTV 入口", "媒体", "新", true, listOf("本地播放", "在线影视", "IPTV", "目录搜索", "接口管理")),
    ToolItem("视频处理", Icons.Default.ContentCut, QfRoutes.VIDEO_TOOLKIT, "压缩、裁剪、变速、抽帧、提取音频、静音、旋转、GIF，全程本地 FFmpeg", "媒体", "新", true, listOf("压缩", "裁剪", "提取音频", "抽帧", "GIF")),
    ToolItem("阅读中心", Icons.Default.MenuBook, QfRoutes.TOOL_HUB_READING, "小说阅读、书架、换源与目录更新", "阅读", "合并", true, listOf("TXT / EPUB", "在线书库", "换源", "书签")),
    ToolItem("小说阅读", Icons.Default.MenuBook, "tool_reader", "本地 TXT / EPUB 与在线公共领域书库，支持书架、进度、书签、目录与正文搜索", "阅读", "升级", true, listOf("TXT / EPUB", "在线书库", "阅读进度", "书签", "正文搜索"), hiddenInGrid = true),
    ToolItem("阅读换源与更新", Icons.Default.SwapHoriz, QfRoutes.READER_SOURCE_CENTER, "自定义书源的一键换源、目录更新检查与章节进度对齐", "阅读", "新", true, listOf("换源", "更新提醒", "进度对齐"), hiddenInGrid = true),
    ToolItem("二维码", Icons.Default.QrCode, "tool_qrcode", "生成与扫描二维码，支持保存与内容校验", "文本", null, true, listOf("生成", "扫描", "保存图片", "相机权限")),
    ToolItem("随机工具", Icons.Default.Casino, "tool_random", "随机数、骰子、硬币、抽签，带统计与历史", "生活", "加强", true, listOf("随机数", "骰子", "硬币", "抽签")),
    ToolItem("密码与验证", Icons.Default.Lock, QfRoutes.TOOL_HUB_SECURITY, "随机密码生成与 TOTP 动态验证码，全在本机", "安全", "合并", true, listOf("密码生成", "强度评估", "TOTP", "离线")),
    ToolItem("密码生成", Icons.Default.Lock, "tool_password", "随机密码、易记短语、PIN，强度/熵/批量/历史", "安全", "加强", true, listOf("多模式", "强度评估", "批量", "复制"), hiddenInGrid = true),
    ToolItem("备忘录", Icons.Default.Note, "tool_memo", "纯文本、Markdown、待办、搜索与离线记录", "生活", "成熟", true, listOf("Markdown", "待办", "搜索")),
    ToolItem("待办清单", Icons.Default.Checklist, QfRoutes.TOOL_TODO, "今天要做什么：优先级、截止日、完成归档", "生活", "新", true, listOf("优先级", "截止日", "本地"), hiddenInGrid = true),
    ToolItem("倒数日", Icons.Default.Event, QfRoutes.TOOL_COUNTDOWN, "考试、生日、纪念日，还有多少天", "生活", "新", true, listOf("正数", "已过", "本地"), hiddenInGrid = true),
    ToolItem("番茄钟", Icons.Default.Timer, QfRoutes.TOOL_POMODORO, "25 分钟专注 + 5 分钟休息，记录今日番茄", "生活", "新", true, listOf("专注", "短休", "长休"), hiddenInGrid = true),
    ToolItem("白噪音", Icons.Default.Waves, QfRoutes.TOOL_NOISE, "4 种实时噪音 + 5 种双耳节拍，离线可用；双耳节拍需耳机", "媒体", "新", true, listOf("白噪音", "粉红", "棕噪音", "双耳节拍", "定时")),
    ToolItem("垃圾分类", Icons.Default.DeleteSweep, QfRoutes.TOOL_GARBAGE_SORT, "5,000+ 条本地词库，按名称/材质查可回收、有害、厨余与其他垃圾", "生活", "新", true, listOf("离线词库", "分类检索", "GB/T 19095-2019")),
    ToolItem("八字排盘", Icons.Default.AutoAwesome, QfRoutes.TOOL_BAZI, "四柱、纳音、调候与三命通会断语；立春/十二节分月，支持真太阳时经度校正", "生活", "新", true, listOf("四柱", "纳音", "调候", "古籍断语")),
    ToolItem("数据中心", Icons.Default.Analytics, QfRoutes.DATA_CENTER, "步数、工具使用、备忘、媒体、阅读与统计图表汇总", "数据", "合并", true, listOf("本地数据", "趋势", "热力图", "分享卡片")),
    ToolItem("数据统计", Icons.Default.Analytics, "statistics", "本地统计、趋势、热力图与分享卡片", "数据", "新", true, hiddenInGrid = true),
    ToolItem("日历", Icons.Default.CalendarMonth, "calendar", "月、周、日、事件、提醒与快速跳转", "生活", "成熟", true, listOf("月/周/日", "事件", "提醒"), hiddenInGrid = true),
    ToolItem("时间与专注", Icons.Default.Schedule, QfRoutes.TOOL_HUB_TIME, "时钟、番茄钟、待办与倒数日：一个入口管一天", "生活", "合并", true, listOf("闹钟", "番茄钟", "待办", "倒数日")),
    // 时钟仍是独立页面，保留在表里以便快捷入口 / 最近使用 / 全局搜索继续按 route 命中。
    ToolItem("时钟", Icons.Default.Schedule, "clock", "闹钟、倒计时、世界时钟与秒表", "生活", null, true, listOf("闹钟", "倒计时", "世界时钟"), hiddenInGrid = true),
    ToolItem("日期计算", Icons.Default.DateRange, "tool_date", "间隔、加减、年龄、工作日与日期信息", "生活", "加强", true, listOf("间隔", "年龄", "工作日")),
    ToolItem("传感器与检测", Icons.Default.Straighten, QfRoutes.TOOL_HUB_SENSOR, "手机检测、指南针、水平仪与放大镜", "测量", "合并", true, listOf("毫米尺", "分贝仪", "指南针", "水平仪")),
    ToolItem("手机检测", Icons.Default.PhoneAndroid, QfRoutes.PHONE_LAB, "屏幕尺子、分贝仪、纯色/灰阶/触摸网格检测", "测量", "新", true, listOf("毫米尺", "分贝仪", "屏幕检测", "触摸网格"), hiddenInGrid = true),
    ToolItem("指南针", Icons.Default.Explore, "compass", "方向、方位角、校准", "测量", null, true, hiddenInGrid = true),
    ToolItem("水平仪", Icons.Default.Straighten, "tool_level", "倾斜角度与水平检测", "测量", null, true, hiddenInGrid = true),
    ToolItem("手电筒", Icons.Default.FlashlightOn, "tool_flash", "屏幕补光与闪光灯控制", "测量", null, true, hiddenInGrid = true),
    ToolItem("放大镜", Icons.Default.Loupe, "tool_magnifier", "相机实时放大", "测量", "需相机", false, hiddenInGrid = true),
    ToolItem("红外遥控", Icons.Default.SettingsRemote, "tool_infrared", "检测红外发射并发送遥控码", "测量", "需红外", true, hiddenInGrid = true),
    ToolItem("颜色与图标", Icons.Default.Palette, QfRoutes.TOOL_HUB_DESIGN, "取色、HEX/RGB/HSL、调色板与图标预览", "设计", "合并", true, listOf("取色", "HEX", "调色板", "图标")),
    ToolItem("颜色工具", Icons.Default.Palette, "tool_color", "取色、HEX、RGB、HSL、调色板", "设计", null, true, hiddenInGrid = true),
    ToolItem("图标库", Icons.Default.EmojiSymbols, "tool_icons", "图标浏览与预览", "设计", null, true, hiddenInGrid = true),
    ToolItem("设备与应用", Icons.Default.PhoneAndroid, QfRoutes.TOOL_HUB_DEVICE, "硬件信息、应用库、签名权限与安装包导出", "系统", "合并", true, listOf("SOC / GPU", "屏幕 / 相机", "应用库", "提包")),
    ToolItem("设备信息", Icons.Default.PhoneAndroid, "tool_device", "SOC、GPU、ROM、屏幕、相机、存储与电池", "系统", "系统", true, listOf("SOC", "GPU", "相机", "电池"), hiddenInGrid = true),
    ToolItem("应用搜索", Icons.Default.Apps, QfRoutes.APP_SEARCH, "应用库、收藏、详情、签名权限与安装包导出", "系统", "加强", true, listOf("应用库", "收藏", "详情", "提包"), hiddenInGrid = true),
    ToolItem("网络与接口", Icons.Default.NetworkCheck, QfRoutes.TOOL_HUB_NETWORK, "网络诊断、网速测试与 HTTP 接口调试", "系统", "合并", true, listOf("Ping", "DNS", "测速", "HTTP")),
    ToolItem("网速测试", Icons.Default.Speed, "tool_speed", "网络延迟与连通性测试", "系统", "联网", false, hiddenInGrid = true),
    ToolItem("网络诊断", Icons.Default.NetworkCheck, QfRoutes.NETWORK_DIAG, "Ping、DNS 解析与 TCP 端口连通性", "系统", "联网", false, listOf("Ping", "DNS", "端口"), hiddenInGrid = true),
    ToolItem("API 调试器", Icons.Default.Api, QfRoutes.API_DEBUGGER, "GET/POST/PUT/PATCH/DELETE/HEAD，请求头、请求体、JSON 响应与历史", "开发", "新", false, listOf("HTTP", "JSON", "历史"), hiddenInGrid = true),
    ToolItem("TOTP 验证器", Icons.Default.Pin, QfRoutes.TOTP, "6/8 位动态验证码、30/60 秒周期、Base32 密钥与本机加密存储", "安全", "新", true, listOf("TOTP", "二维码", "离线"), hiddenInGrid = true),
    ToolItem("加密与哈希", Icons.Default.Lock, QfRoutes.TOOL_CRYPTO, "AES-256-GCM 加解密、MD5/SHA/HMAC 摘要、Base64/Hex 编解码与文件摘要，全程离线", "安全", "新", true, listOf("AES-GCM", "SHA-256", "HMAC", "Base64", "文件校验"), hiddenInGrid = true),
    ToolItem("健康工具", Icons.Default.Favorite, "tool_health", "计步、权限状态、健康指标与记录", "系统", "权限", false, listOf("计步", "权限", "记录")),
    ToolItem("工具索引", Icons.Default.SortByAlpha, "tool_index", "按 A–Z 或功能分类快速定位", "系统", null, true),
    ToolItem("桌面小组件", Icons.Default.Widgets, "widget_center", "苹果风格预览、尺寸选择、液态玻璃主题与一键添加", "系统", "新", true, listOf("桌面", "预览", "液态玻璃")),
    ToolItem("自动化", Icons.Default.AutoMode, "automation", "按时间触发通知并跳转到指定功能", "系统", "新", true, hiddenInGrid = true),
    ToolItem("愿望胶囊", Icons.Default.FavoriteBorder, "life_wish_capsule", "把愿望封存到未来某一天", "生活", "一期", true, hiddenInGrid = true),
    ToolItem("现实权衡", Icons.Default.Assessment, "life_decision", "把收益、代价和内心倾向结构化", "生活", "一期", true, hiddenInGrid = true),
    ToolItem("每周复盘", Icons.Default.EventNote, "life_weekly_review", "学生版与普通人版复盘模板", "成长", "一期", true, hiddenInGrid = true),
    ToolItem("成长树打卡", Icons.Default.AutoGraph, "life_growth_tree", "习惯打卡与阶段成长可视化", "成长", "一期", true, hiddenInGrid = true),
    ToolItem("人生时间轴", Icons.Default.Timeline, "life_timeline", "整理重要人生节点并生成时间线", "生活", "一期", true, hiddenInGrid = true)
)

data class ToolBundle(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val routes: List<Pair<String, String>>
)

private val toolBundles = listOf(
    ToolBundle("文件工作台", "选文件 → 清理 → 分析 → 转换 → 预览", Icons.Default.FolderOpen, listOf(
        "文件与文档" to "file_tools", "局域网传输中心" to QfRoutes.FILE_SHARE, "网盘解析" to QfRoutes.PAN_RESOLVER, "垃圾清理" to "file_cleaner", "文件分析" to QfRoutes.FILE_INSIGHTS, "格式转换" to QfRoutes.CONVERSION_TASKS, "文件浏览" to QfRoutes.FILE_BROWSER
    )),
    ToolBundle("时间与提醒", "闹钟、自动化、日历、倒计时和日期计算放在一条工作流", Icons.Default.Schedule, listOf(
        "时间与专注" to QfRoutes.TOOL_HUB_TIME, "自动化" to "automation", "日历" to "calendar"
    )),
    ToolBundle("健康与传感", "计步、噪音、方向、水平与网络测量", Icons.Default.Sensors, listOf(
        "健康" to "tool_health", "传感器与检测" to QfRoutes.TOOL_HUB_SENSOR, "手机检测" to QfRoutes.PHONE_LAB
    )),
    ToolBundle("记录与创作", "备忘、文字、二维码、颜色和图标快速组合", Icons.Default.Create, listOf(
        "备忘录" to "tool_memo", "文字工具" to "tool_text", "二维码" to "tool_qrcode", "颜色与图标" to QfRoutes.TOOL_HUB_DESIGN
    ))
)

@Composable
fun ToolsScreen(navController: NavController) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var recordRevision by remember { mutableIntStateOf(0) }
    // 工具布局（顺序 / 隐藏 / 快捷入口）存在 toolbox_prefs，改动后这里跟着重算。
    var layoutRevision by remember { mutableIntStateOf(0) }
    val layoutPrefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    DisposableEffect(layoutPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "tool_layout_order" || key == "tool_layout_hidden" ||
                key == "quick_tool_routes" || key == "favorite_tools"
            ) layoutRevision++
        }
        layoutPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { layoutPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val visibleTools = remember(layoutRevision) { ToolLayoutStore.visible(context) }
    val hiddenCount = remember(layoutRevision) {
        ToolLayoutStore.candidates().size - visibleTools.size
    }

    // 音乐/文档需要先选文件再打开
    val audioOpener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { navController.navigate(MediaPlayerRoute.create(it)) { launchSingleTop = true } }
    }
    val docOpener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { navController.navigate(FileReaderRoute.create(it)) { launchSingleTop = true } }
    }
    fun openTool(tool: ToolItem) {
        recordToolUsage(context, tool.route)
        recordRevision++
        when (tool.route) {
            "tool_music" -> navController.navigate(QfRoutes.MUSIC_LIBRARY) { launchSingleTop = true }
            "tool_reader" -> navController.navigate(QfRoutes.READER_HUB) { launchSingleTop = true }
            else -> navController.navigate(tool.route) { launchSingleTop = true }
        }
    }
    var selectedCategory by remember { mutableStateOf("全部") }
    val categories = listOf("全部") + visibleTools.map { it.category }.distinct()
    val usageMode = remember { context.getSharedPreferences("toolbox_prefs", android.content.Context.MODE_PRIVATE).getString("usage_mode", "standard") ?: "standard" }
    var selectedTool by remember { mutableStateOf<ToolItem?>(null) }

    val modeFiltered = remember(usageMode, layoutRevision) {
        when (usageMode) {
            "simple" -> visibleTools.filter { it.route in listOf("file_tools", "tool_calc", "weather", QfRoutes.TOOL_HUB_TIME, "tool_memo", "favorites", "tool_health", "widget_center") }
            "advanced" -> visibleTools
            else -> visibleTools.filterNot { it.badge in listOf("实验性") }
        }
    }
    val filtered = remember(query, selectedCategory, usageMode, layoutRevision) {
        modeFiltered.filter { tool ->
            (selectedCategory == "全部" || tool.category == selectedCategory) &&
                (query.isBlank() || tool.name.contains(query, true) || tool.description.contains(query, true))
        }
    }
    val gridColumns = qfAdaptiveColumns()
    val recentTools = remember(recordRevision, layoutRevision) {
        val byRoute = toolItems.associateBy { it.route }
        RecentOperationManager.readAll(context)
            .mapNotNull { operation -> operation.route?.let(byRoute::get) }
            .distinctBy { it.route }
            .take(6)
    }

    LazyColumn(
        // ToolsScreen 无 Scaffold：edge-to-edge 下顶部直接顶到状态栏（内容被系统状态栏遮），
        // 底部悬浮胶囊导航占 ~92dp → 顶部避状态栏 + bottom=110dp
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FeatureHero(
                title = "工具中心",
                subtitle = "把高频操作、生活工具与系统能力放在一处，支持快速搜索。",
                icon = Icons.Default.Build,
                eyebrow = "全部功能 · ${visibleTools.size} 项",
                accent = MaterialTheme.colorScheme.primary
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (query.isNotBlank()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, contentDescription = "清除") } }
                } else null,
                placeholder = { Text("搜索工具名称或说明") }
            )
        }
        item {
            QfQuickActionRail(
                actions = listOf(
                    QfQuickAction("计算器", Icons.Default.Calculate) { navController.navigate(Screen.Calculator.route) },
                    QfQuickAction("文件", Icons.Default.FolderOpen) { navController.navigate(Screen.FileTools.route) },
                    QfQuickAction("时钟", Icons.Default.Schedule) { navController.navigate(Screen.Clock.route) },
                    QfQuickAction("日历", Icons.Default.CalendarMonth) { navController.navigate(Screen.Calendar.route) },
                    QfQuickAction("备忘", Icons.Default.Note) { navController.navigate(Screen.Memo.route) },
                    QfQuickAction("设置", Icons.Default.Settings) { navController.navigate(Screen.Settings.route) }
                ),
                title = "常用入口"
            )
        }
        if (recentTools.isNotEmpty()) {
            item {
                QfQuickActionRail(
                    actions = recentTools.map { tool ->
                        QfQuickAction(tool.name, tool.icon) { openTool(tool) }
                    },
                    title = "最近使用 · ${recentTools.size} 项"
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        leadingIcon = if (selectedCategory == category) {{ Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }} else null
                    )
                }
            }
        }
        item {
            NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(9.dp).size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("布局与入口", fontWeight = FontWeight.SemiBold)
                            Text(
                                "已显示 ${visibleTools.size} 项 · 隐藏 $hiddenCount 项 · 快捷 ${ToolLayoutStore.quickRoutes(context).size}/${ToolLayoutStore.QUICK_LIMIT}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { navController.navigate(QfRoutes.TOOL_MANAGER) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) { Text("工具管理", maxLines = 1) }
                        OutlinedButton(
                            onClick = { navController.navigate(QfRoutes.QUICK_TOOLS) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) { Text("快捷入口", maxLines = 1) }
                        OutlinedButton(
                            onClick = { navController.navigate(QfRoutes.TOOL_INDEX) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) { Text("工具索引", maxLines = 1) }
                    }
                }
            }
        }
        item {
            QfSectionHeader("功能工作台", "不再让一个功能只有一个入口：按真实任务把现有工具组合起来")
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                toolBundles.forEach { bundle ->
                    ToolBundleCard(bundle = bundle, onOpen = { route -> navController.navigate(route) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                QfSectionHeader("快速入口", "工具索引、排序与批量定位")
            }
            item {
                val hiddenByUser = hiddenCount > 0
                val title = when {
                    query.isNotBlank() -> "没有找到匹配功能"
                    hiddenByUser -> "工具被隐藏了"
                    selectedCategory != "全部" -> "这个分类暂时没有工具"
                    else -> "没有可显示的工具"
                }
                val message = when {
                    query.isNotBlank() -> "换一个关键词，或清空搜索后按分类浏览。"
                    hiddenByUser -> "有 $hiddenCount 个工具被隐藏，可在工具管理中恢复。"
                    selectedCategory != "全部" -> "切回“全部”查看其他分类，或去工具管理调整布局。"
                    else -> "工具管理里可能隐藏了全部入口，恢复后即可继续使用。"
                }
                val actionLabel = when {
                    query.isNotBlank() -> "清空搜索"
                    hiddenByUser -> "恢复隐藏工具"
                    selectedCategory != "全部" -> "查看全部工具"
                    else -> "打开工具管理"
                }
                val action = when {
                    query.isNotBlank() -> ({ query = "" })
                    hiddenByUser || (selectedCategory == "全部" && filtered.isEmpty()) -> ({ navController.navigate(QfRoutes.TOOL_MANAGER) })
                    else -> ({ selectedCategory = "全部" })
                }
                QfEmptyPanel(
                    title = title,
                    message = message,
                    actionLabel = actionLabel,
                    onAction = action
                )
            }
        } else {
            val chunked = filtered.chunked(gridColumns)
            itemsIndexed(chunked, key = { _, row -> row.joinToString("|") { it.route } }) { index, row ->
                AnimatedItemVisibility(index) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { tool ->
                            ToolCard(tool, Modifier.weight(1f), onInfo = { selectedTool = tool }) {
                                openTool(tool)
                            }
                        }
                        if (row.size < gridColumns) Spacer(Modifier.weight((gridColumns - row.size).toFloat()))
                    }
                }
            }
        }
        item {
            Text(
                "共 ${filtered.size} 项 · Android 10+ 自适应布局",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
            )
        }
    }

    selectedTool?.let { tool ->
        ModalBottomSheet(
            shape = QfPopupDefaults.sheetShape,
            onDismissRequest = { selectedTool = null }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(16.dp), color = ToolAccentColor(tool.category).copy(alpha = 0.14f)) {
                        Icon(tool.icon, null, tint = ToolAccentColor(tool.category), modifier = Modifier.padding(10.dp).size(24.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tool.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { selectedTool = null }) { Icon(Icons.Default.Close, contentDescription = "关闭") }
                }
                Text("已实现能力", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (tool.capabilities.isEmpty()) {
                    Text("基础工作流已提供，可继续从功能页进入更多设置。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        tool.capabilities.forEach { capability ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Check, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(5.dp))
                                    Text(capability, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FeatureStatusChip(
                        text = if (tool.offline) "本地可用" else "需要网络/权限",
                        icon = if (tool.offline) Icons.Default.OfflineBolt else Icons.Default.Info,
                        accent = ToolAccentColor(tool.category)
                    )
                    tool.badge?.let { FeatureStatusChip(text = it, accent = ToolAccentColor(tool.category)) }
                }
                val toolHistory = remember(tool.route, recordRevision) {
                    RecentOperationManager.readAll(context).filter { it.route == tool.route }.take(3)
                }
                if (toolHistory.isNotEmpty()) {
                    Text("最近操作", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        toolHistory.forEach { operation ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.History, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(operation.action, style = MaterialTheme.typography.bodySmall)
                                    Text(operation.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                                Text(RecentOperationManager.formatTime(operation.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                TextButton(onClick = { selectedTool = null; navController.navigate(QfRoutes.RECENT_OPERATIONS) }) {
                    Icon(Icons.Default.History, null, Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("查看全部记录")
                }
                FilledTonalButton(
                    onClick = {
                        selectedTool = null
                        openTool(tool)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("打开 ${tool.name}")
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Default.ArrowForward, null, Modifier.size(17.dp))
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ToolBundleCard(bundle: ToolBundle, onOpen: (String) -> Unit) {
    val accent = ToolAccentColor(bundle.title)
    NativeSurfaceCard(modifier = Modifier.width(250.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = accent.copy(alpha = 0.14f)) {
                    Icon(bundle.icon, null, tint = accent, modifier = Modifier.padding(9.dp).size(21.dp))
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(bundle.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("工作台", style = MaterialTheme.typography.labelSmall, color = accent)
                }
            }
            Text(bundle.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                bundle.routes.take(3).forEach { (label, route) ->
                    AssistChip(
                        onClick = { onOpen(route) },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            TextButton(onClick = { onOpen(bundle.routes.first().second) }, modifier = Modifier.align(Alignment.End)) {
                Text("打开工作台")
                Spacer(Modifier.width(2.dp))
                Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ToolCard(tool: ToolItem, modifier: Modifier, onInfo: () -> Unit, onClick: () -> Unit) {
    val accent = ToolAccentColor(tool.category)
    NativeSurfaceCard(modifier = modifier.qfClickable(onClick)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Icon(
                        tool.icon,
                        contentDescription = tool.name,
                        tint = accent,
                        modifier = Modifier.padding(9.dp).size(23.dp)
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(tool.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(tool.category, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
                }
                IconButton(onClick = onInfo) {
                    Icon(Icons.Default.Info, contentDescription = "查看 ${tool.name}能力", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                tool.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
            if (tool.capabilities.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    tool.capabilities.take(4).forEach { capability ->
                        Surface(shape = RoundedCornerShape(99.dp), color = accent.copy(alpha = 0.10f)) {
                            Text(
                                capability,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FeatureStatusChip(
                    text = if (tool.offline) "本地可用" else "需要网络/权限",
                    icon = if (tool.offline) Icons.Default.OfflineBolt else Icons.Default.Info,
                    accent = if (tool.offline) accent else MaterialTheme.colorScheme.onSurfaceVariant
                )
                tool.badge?.let { FeatureStatusChip(text = it, accent = accent) }
            }
        }
    }
}
