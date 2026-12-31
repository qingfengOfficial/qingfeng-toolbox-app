@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import io.iamjosephmj.flinger.behaviours.FlingPresets
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleSurface
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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

import com.toolbox.allinone.ui.theme.qfClickable
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfQuickAction
import com.toolbox.allinone.ui.theme.QfQuickActionRail
import com.toolbox.allinone.ui.theme.qfAdaptiveColumns
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.filetools.FileReaderRoute
import com.toolbox.allinone.media.MediaPlayerRoute
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped
import com.toolbox.allinone.ui.Screen
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.material3.MochiMaterialTheme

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
    ToolItem("天气", Icons.Default.Cloud, "weather", "实时天气、逐小时与 7 天预报、空气质量、天气地图与生活指数", "生活", "增强", true, listOf("实时天气", "逐小时", "7 天预报", "天气地图", "生活指数")),
    ToolItem("计算器", Icons.Default.Calculate, "tool_calc", "exp4j 函数表达式（幂/取模/角度制三角）与 Commons Math 统计回归，保留记忆运算、历史与结果复制（开源组件 #40）", "计算", "增强", true, listOf("exp4j", "统计回归", "科学", "记忆", "DEG/RAD")),
    ToolItem("单位换算", Icons.Default.SwapHoriz, "tool_converter", "37 类单位、180 个换算项，含 Indriya 2.2.4 的电流·电压·电阻·电容·放射性·光学等 SI 扩展（开源组件 #41）", "计算", "增强", true, listOf("Indriya", "37 类", "180 项", "SI 扩展", "历史记录")),
    ToolItem("汇率换算", Icons.Default.CurrencyExchange, "tool_currency", "多币种看板、互换、离线缓存与近 7 日走势", "计算", "加强", false, listOf("多币种", "离线缓存", "走势")),
    ToolItem("文字工具", Icons.Default.TextFields, "tool_text", "统计、转换、编码、JSON、正则五合一", "文本", "加强", true, listOf("统计", "编码", "JSON", "正则")),
    ToolItem("文件与文档", Icons.Default.FolderOpen, "file_tools", "浏览、预览、PDF/图片/Excel/扫描、转换与清理", "文件", "核心", true, listOf("SAF", "文档处理", "批处理", "快传")),
    ToolItem("文档与图像", Icons.Default.PictureAsPdf, QfRoutes.TOOL_HUB_DOCS, "PDF、图片、Excel 转 PDF 与文档扫描", "文件", "合并", true, listOf("PDF 16 种操作", "图片处理", "Excel→PDF", "多页扫描"), hiddenInGrid = true),
    ToolItem("PDF 工具箱", Icons.Default.PictureAsPdf, QfRoutes.PDF_TOOLBOX, "合并、拆分、互转、裁剪、页码、水印、重绘、加解密与签名 19 种操作", "文件", "加强", true, listOf("合并 / 拆分 / 提取", "PDF ↔ 图片", "页序 / 裁剪", "页码 / 水印", "批注 / 数字签名", "文档信息 / 解密"), hiddenInGrid = true),
    ToolItem("图片工具箱", Icons.Default.PhotoLibrary, QfRoutes.IMAGE_TOOLBOX, "裁剪、证件照人脸对齐、旋转、压缩、拼图、水印、EXIF 与扩展元数据", "文件", "加强", true, listOf("裁剪", "拼图/长图", "文字水印", "EXIF", "XMP", "IPTC", "ICC"), hiddenInGrid = true),
    ToolItem("Excel 转 PDF", Icons.Default.TableChart, QfRoutes.EXCEL_PDF, "多工作表、合并单元格、列宽行高、纸张分页与本地 PDF 导出", "文件", "新", true, listOf("xlsx", "多工作表", "合并单元格", "分页"), hiddenInGrid = true),
    ToolItem("文档扫描", Icons.Default.DocumentScanner, QfRoutes.DOC_SCAN, "多页导入、灰度/增强/黑白、去边并导出多页 PDF", "文件", "新", true, listOf("多页", "增强", "A4", "PDF"), hiddenInGrid = true),
    ToolItem("局域网传输中心", Icons.Default.Share, QfRoutes.FILE_SHARE, "快传协议应用内设备发现、文件夹发送、接收审批与传输队列", "文件", null, true, listOf("设备发现", "二维码配对", "发送与接收", "文件夹传输"), hiddenInGrid = true),
    ToolItem("网盘解析", Icons.Default.CloudDownload, QfRoutes.PAN_RESOLVER, "清风网盘解析：分享链接、提取码、账号与下载工作台", "文件", "独立", false, listOf("分享链接识别", "提取码", "链接解析", "独立账号"), hiddenInGrid = true),
    ToolItem("垃圾清理", Icons.Default.CleaningServices, "file_cleaner", "深度扫描缓存、临时文件、残留与大文件并一键清理", "文件", null, true, listOf("缓存", "残留", "深度扫描"), hiddenInGrid = true),
    ToolItem("APK 分析器", Icons.Default.Android, QfRoutes.APK_ANALYZER, "MT 风格安装包解剖：清单、签名、权限、组件、ZIP 结构与按项提取", "文件", "新", true, listOf("清单", "签名", "权限", "组件", "ZIP", "提取"), hiddenInGrid = true),
    ToolItem("音乐播放器", Icons.Default.MusicNote, "tool_music", "本地音乐播放：旋转封面、播放模式、喜欢、定时关闭", "媒体", null, true, listOf("旋转封面", "播放模式", "喜欢", "定时")),
    ToolItem("视频播放器", Icons.Default.Movie, QfRoutes.VIDEO_CENTER, "本地片库、网络直链、目录搜索、接口管理，并内置在线影视与 IPTV 入口", "媒体", "新", true, listOf("本地播放", "在线影视", "IPTV", "目录搜索", "接口管理")),
    ToolItem("视频处理", Icons.Default.ContentCut, QfRoutes.VIDEO_TOOLKIT, "压缩、裁剪、变速、抽帧、提取音频、静音、旋转、GIF、文字/图片水印、背景音乐，全程本地 FFmpeg", "媒体", "新", true, listOf("压缩", "裁剪", "提取音频", "抽帧", "GIF", "水印", "背景音乐")),
    ToolItem("音频工具箱", Icons.Default.GraphicEq, QfRoutes.AUDIO_TOOLKIT, "格式转换、压缩、裁剪、变速与多文件合并，全程本地 FFmpeg", "媒体", "新", true, listOf("格式转换", "压缩", "裁剪", "变速", "合并")),
    ToolItem("模板拼图", Icons.Default.AutoAwesome, QfRoutes.TOOL_COLLAGE_MAKER, "5000+ 拼图模板按张数筛选，支持拖拽/双指缩放旋转、格间距、圆角与底色（源码直移 ImageToolbox collages），2× 高清 PNG 导出", "设计", "移植", true, listOf("ImageToolbox", "5000+ 模板", "手势调整", "PNG 导出")),
    ToolItem("离线词典", Icons.Default.MenuBook, QfRoutes.TOOL_DICTIONARY, "ECDICT + 新华字典 + 汉语词典整理为内置 SQLite 词库：离线查英汉、汉字、词语、成语与歇后语（开源清单 #20）", "文本", "移植", true, listOf("ECDICT", "新华字典", "成语歇后语", "全离线")),
    ToolItem("汉字笔顺", Icons.Default.Edit, QfRoutes.TOOL_HANZI_STROKES, "hanzi-writer-data 源码数据直用：3500 常用字内置离线，逐笔书写动画 + 上一笔/下一笔/重播/速度调节（开源清单 #21）", "文本", "移植", true, listOf("hanzi-writer-data", "逐笔动画", "3500 常用字", "离线+补字")),
    ToolItem("Office 旧版文档", Icons.Default.Description, QfRoutes.TOOL_OFFICE_LEGACY, "Apache POI 6.0.0 开源库直用：读取 .xls/.doc/.ppt 旧版二进制文档，CSV 导出真正的 .xls（开源清单 #39）", "文件", "新", true, listOf("xls", "doc", "ppt")),
    ToolItem("开源月历", Icons.Default.CalendarViewDay, QfRoutes.TOOL_CALENDAR_PAGER, "kizitonwose Calendar 2.10.1 开源库直用：左右分页月历、农历/节气/节日详情（开源清单 #42）", "生活", "新", true, listOf("月历", "农历", "分页滑动")),
    ToolItem("阅读中心", Icons.Default.MenuBook, QfRoutes.TOOL_HUB_READING, "小说阅读、书架、换源与目录更新", "阅读", "合并", true, listOf("TXT / EPUB", "在线书库", "换源", "书签")),
    ToolItem("小说阅读", Icons.Default.MenuBook, "tool_reader", "本地 TXT / EPUB 与在线公共领域书库，支持书架、进度、书签、目录与正文搜索", "阅读", "升级", true, listOf("TXT / EPUB", "在线书库", "阅读进度", "书签", "正文搜索"), hiddenInGrid = true),
    ToolItem("阅读换源与更新", Icons.Default.SwapHoriz, QfRoutes.READER_SOURCE_CENTER, "自定义书源的一键换源、目录更新检查与章节进度对齐", "阅读", "新", true, listOf("换源", "更新提醒", "进度对齐"), hiddenInGrid = true),
    ToolItem("二维码", Icons.Default.QrCode, "tool_qrcode", "生成与扫描二维码，支持保存与内容校验", "文本", null, true, listOf("生成", "扫描", "保存图片", "相机权限")),
    ToolItem("随机工具", Icons.Default.Casino, "tool_random", "随机数、骰子、硬币、抽签，带统计与历史", "生活", "加强", true, listOf("随机数", "骰子", "硬币", "抽签")),
    ToolItem("密码生成", Icons.Default.Lock, "tool_password", "随机密码、易记短语、PIN，强度/熵/批量/历史", "安全", "常用", true, listOf("多模式", "强度评估", "批量", "复制")),
    ToolItem("备忘录", Icons.Default.Note, "tool_memo", "纯文本、Markdown、待办、搜索与离线记录", "生活", "成熟", true, listOf("Markdown", "待办", "搜索")),
    ToolItem("待办清单", Icons.Default.Checklist, QfRoutes.TOOL_TODO, "今天要做什么：优先级、截止日、完成归档", "生活", "新", true, listOf("优先级", "截止日", "本地"), hiddenInGrid = true),
    ToolItem("倒数日", Icons.Default.Event, QfRoutes.TOOL_COUNTDOWN, "考试、生日、纪念日，还有多少天", "生活", "新", true, listOf("正数", "已过", "本地"), hiddenInGrid = true),
    ToolItem("番茄钟", Icons.Default.Timer, QfRoutes.TOOL_POMODORO, "25 分钟专注 + 5 分钟休息，记录今日番茄", "生活", "新", true, listOf("专注", "短休", "长休"), hiddenInGrid = true),
    ToolItem("白噪音", Icons.Default.Waves, QfRoutes.TOOL_NOISE, "4 种实时噪音 + 5 种双耳节拍，离线可用；双耳节拍需耳机", "媒体", "新", true, listOf("白噪音", "粉红", "棕噪音", "双耳节拍", "定时")),
    ToolItem("在线电台", Icons.Default.Radio, QfRoutes.TOOL_RADIO, "公开 Radio Browser 目录：国内/国际/收藏/最近/自定义电台，直播播放、定时关闭与页面内电台悬浮球", "媒体", "本地", false, listOf("Radio Browser", "直播流", "收藏/最近", "自定义", "悬浮球")),
    ToolItem("垃圾分类", Icons.Default.DeleteSweep, QfRoutes.TOOL_GARBAGE_SORT, "5,000+ 条本地词库，按名称/材质查可回收、有害、厨余与其他垃圾", "生活", "新", true, listOf("离线词库", "分类检索", "GB/T 19095-2019")),
    ToolItem("八字排盘", Icons.Default.AutoAwesome, QfRoutes.TOOL_BAZI, "四柱、纳音、调候与三命通会断语；立春/十二节分月，支持真太阳时经度校正", "生活", "新", true, listOf("四柱", "纳音", "调候", "古籍断语")),
    ToolItem("数据中心", Icons.Default.Analytics, QfRoutes.DATA_CENTER, "步数、工具使用、备忘、媒体、阅读与统计图表汇总", "数据", "合并", true, listOf("本地数据", "趋势", "热力图", "分享卡片")),
    ToolItem("数据统计", Icons.Default.Analytics, "statistics", "本地统计、趋势、热力图与分享卡片", "数据", "新", true, hiddenInGrid = true),
    ToolItem("日历", Icons.Default.CalendarMonth, "calendar", "月、周、日、事件、提醒与快速跳转", "生活", "成熟", true, listOf("月/周/日", "事件", "提醒")),
    ToolItem("时间与专注", Icons.Default.Schedule, QfRoutes.TOOL_HUB_TIME, "时钟、番茄钟、待办与倒数日：一个入口管一天", "生活", "合并", true, listOf("闹钟", "番茄钟", "待办", "倒数日")),
    // 时钟仍是独立页面，保留在表里以便快捷入口 / 最近使用 / 全局搜索继续按 route 命中。
    ToolItem("时钟", Icons.Default.Schedule, "clock", "闹钟、倒计时、世界时钟与秒表", "生活", null, true, listOf("闹钟", "倒计时", "世界时钟"), hiddenInGrid = true),
    ToolItem("日期计算", Icons.Default.DateRange, "tool_date", "间隔、加减、年龄、工作日与日期信息", "生活", "加强", true, listOf("间隔", "年龄", "工作日"), hiddenInGrid = true),
    ToolItem("传感器与检测", Icons.Default.Straighten, QfRoutes.TOOL_HUB_SENSOR, "指南针、水平仪、放大镜、手电筒与红外遥控", "测量", "合并", true, listOf("指南针", "水平仪", "放大镜", "手电筒", "红外遥控")),
    ToolItem("指南针", Icons.Default.Explore, "compass", "方向、方位角、校准", "测量", null, true, hiddenInGrid = true),
    ToolItem("水平仪", Icons.Default.Straighten, "tool_level", "倾斜角度与水平检测", "测量", null, true, hiddenInGrid = true),
    ToolItem("手电筒", Icons.Default.FlashlightOn, "tool_flash", "屏幕补光与闪光灯控制", "测量", null, true, hiddenInGrid = true),
    ToolItem("放大镜", Icons.Default.Loupe, "tool_magnifier", "相机实时放大、双指缩放、冻结与保存", "测量", "需相机", false, hiddenInGrid = true),
    ToolItem("红外遥控", Icons.Default.SettingsRemote, "tool_infrared", "检测红外发射并发送遥控码", "测量", "需红外", true, hiddenInGrid = true),
    ToolItem("设备与应用", Icons.Default.PhoneAndroid, QfRoutes.TOOL_HUB_DEVICE, "设备硬件信息、应用库与安装包导出", "系统", "合并", true, listOf("设备信息", "应用搜索", "安装包导出")),
    ToolItem("设备信息", Icons.Default.PhoneAndroid, "tool_device", "SOC、GPU、ROM、屏幕、相机、存储与电池", "系统", "系统", true, listOf("SOC", "GPU", "相机", "电池"), hiddenInGrid = true),
    ToolItem("应用搜索", Icons.Default.Apps, QfRoutes.APP_SEARCH, "应用库、收藏、详情、签名权限与安装包导出", "系统", "加强", true, listOf("应用库", "收藏", "详情", "提包"), hiddenInGrid = true),
    ToolItem("网络与接口", Icons.Default.NetworkCheck, QfRoutes.TOOL_HUB_NETWORK, "网络诊断、IP 子网与网速测试", "系统", "合并", true, listOf("Ping", "DNS", "子网", "测速")),
    ToolItem("网络诊断", Icons.Default.NetworkCheck, QfRoutes.NETWORK_DIAG, "Ping、DNS 解析、TCP 端口连通性与 IPv4/IPv6 子网计算", "系统", "联网", false, listOf("Ping", "DNS", "端口", "子网", "CIDR"), hiddenInGrid = true),
    ToolItem("网速测试", Icons.Default.Speed, "tool_speed", "延迟、抖动、丢包与下载带宽测速", "系统", "联网", false, hiddenInGrid = true),
    ToolItem("EXIF 隐私清理", Icons.Default.Security, QfRoutes.TOOL_EXIF_CLEAN, "查看照片 EXIF 并清除 GPS 位置与设备标识，支持保留画质或重新编码，发图前保护隐私", "安全", "新", true, listOf("GPS 清理", "设备信息", "保留画质", "PNG/JPG")),
    ToolItem("健康工具", Icons.Default.Favorite, "tool_health", "计步、权限状态、健康指标与记录", "系统", "权限", false, listOf("计步", "权限", "记录")),
    ToolItem("工具索引", Icons.Default.SortByAlpha, "tool_index", "按 A–Z 或功能分类快速定位", "系统", null, true),
    ToolItem("桌面小组件", Icons.Default.Widgets, "widget_center", "苹果风格预览、尺寸选择、液态玻璃主题与一键添加", "系统", "新", true, listOf("桌面", "预览", "液态玻璃")),
    ToolItem("自动化", Icons.Default.AutoMode, "automation", "按时间触发通知并跳转到指定功能", "系统", "新", true, hiddenInGrid = true),
    ToolItem("愿望胶囊", Icons.Default.FavoriteBorder, "life_wish_capsule", "把愿望封存到未来某一天", "生活", "一期", true, hiddenInGrid = true),
    ToolItem("现实权衡", Icons.Default.Assessment, "life_decision", "把收益、代价和内心倾向结构化", "生活", "一期", true, hiddenInGrid = true),
    ToolItem("每周复盘", Icons.Default.EventNote, "life_weekly_review", "学生版与普通人版复盘模板", "成长", "一期", true, hiddenInGrid = true),
    ToolItem("成长树打卡", Icons.Default.AutoGraph, "life_growth_tree", "习惯打卡与阶段成长可视化", "成长", "一期", true, hiddenInGrid = true),
    ToolItem("人生时间轴", Icons.Default.Timeline, "life_timeline", "整理重要人生节点并生成时间线", "生活", "一期", true, hiddenInGrid = true),
    ToolItem("生活工具", Icons.Default.AutoGraph, QfRoutes.LIFE_TOOLS, "愿望胶囊、现实权衡、每周复盘、成长树、知识库等 24 个本地工具", "生活", "合并", true, listOf("愿望胶囊", "现实权衡", "每周复盘", "成长树", "知识库")),
    ToolItem("经期助手", Icons.Default.Favorite, QfRoutes.LIFE_VOYAGE_PERIOD, "本地生活工具：经期记录、周期预测、易孕窗口与今日症状", "生活", "本地", true, listOf("周期预测", "易孕窗口", "症状记录", "本地")),
    ToolItem("BMI 计算", Icons.Default.MonitorWeight, QfRoutes.LIFE_VOYAGE_BMI, "本地生活工具：中国/WHO/亚太标准、体脂与基础代谢估算、历史趋势", "生活", "本地", true, listOf("BMI", "体脂率", "BMR", "历史")),
    ToolItem("电子木鱼", Icons.Default.SelfImprovement, QfRoutes.LIFE_VOYAGE_WOODFISH, "本地生活工具：敲击计数、音效触感、每日目标与最近 7 天统计", "生活", "本地", true, listOf("木鱼", "每日目标", "7 日统计", "音效")),
    ToolItem("人生小格", Icons.Default.GridView, QfRoutes.LIFE_VOYAGE_LIFEGRID, "本地生活工具：按周可视化人生进度、预期寿命与重要日子倒数", "生活", "本地", true, listOf("人生进度", "周格子", "倒数日", "本地")),
    ToolItem("今日黄历", Icons.Default.CalendarMonth, QfRoutes.LIFE_VOYAGE_ALMANAC, "本地生活工具：农历干支、宜忌、值神星宿、冲煞与十二时辰吉凶", "生活", "本地", true, listOf("农历", "宜忌", "十二时辰", "离线"), hiddenInGrid = true),
    ToolItem("万年历", Icons.Default.CalendarToday, QfRoutes.LIFE_VOYAGE_PERPETUAL, "本地生活工具：公农历月视图、节气节日、宜忌与干支查询", "生活", "本地", true, listOf("公农历", "节气", "宜忌", "离线"), hiddenInGrid = true),
    ToolItem("亲戚称谓", Icons.Default.FamilyRestroom, QfRoutes.LIFE_VOYAGE_KINSHIP, "本地生活工具：关系链推算称谓、常见称谓词典搜索与本地保存", "生活", "本地", true, listOf("关系链", "称谓词典", "本地")),
    ToolItem("手持弹幕", Icons.Default.Announcement, QfRoutes.LIFE_VOYAGE_DANMAKU, "本地生活工具：全屏滚动字幕、字号/速度/颜色/文案可调并本地保存", "生活", "本地", true, listOf("滚动字幕", "字号速度", "颜色", "全屏")),
    ToolItem("计分板", Icons.Default.Scoreboard, QfRoutes.LIFE_VOYAGE_SCOREBOARD, "本地生活工具：双队计分、自定义步长、对局计时与历史记录", "生活", "本地", true, listOf("双队计分", "计时", "历史", "本地")),
    ToolItem("订阅管理", Icons.Default.Subscriptions, QfRoutes.LIFE_VOYAGE_SUBSCRIPTION, "本地生活工具：订阅周期、月均/年度支出、续费日期与标记已续费", "生活", "本地", true, listOf("月均支出", "续费", "多周期", "本地")),
    ToolItem("秒表", Icons.Default.Timer, QfRoutes.LIFE_VOYAGE_STOPWATCH, "本地生活工具：高精度秒表、计次分段与历史时长保存", "生活", "本地", true, listOf("秒表", "计次", "历史", "高精度")),
    ToolItem("菜谱大全", Icons.Default.Restaurant, QfRoutes.LIFE_VOYAGE_RECIPE, "本地生活工具：内置 HowToCook 374 道离线菜谱，按分类/食材搜索并查看做法", "生活", "本地", true, listOf("HowToCook", "374 道", "离线", "食材搜索")),
    ToolItem("生活百宝箱", Icons.Default.Widgets, QfRoutes.LIFE_VOYAGE_EXTRAS, "本地生活工具：油费油耗、随机文案、闲鱼黑话、周公解梦、模拟来电与防晕车", "生活", "本地", true, listOf("油费油耗", "随机文案", "黑话词典", "模拟来电", "防晕车")),
    ToolItem("每日简报", Icons.Default.Newspaper, QfRoutes.LIFE_VOYAGE_DAILY_BRIEF, "本地生活工具：60s 读懂世界，今日要闻、农历星期与每日一句，本地缓存", "生活", "本地", false, listOf("60s API", "每日要闻", "本地缓存", "联网")),
    ToolItem("历史上的今天", Icons.Default.History, QfRoutes.LIFE_VOYAGE_TODAY_IN_HISTORY, "本地生活工具：往昔今日事件/出生/逝世筛选，按年份浏览并查看词条", "生活", "本地", false, listOf("60s API", "事件筛选", "词条", "联网")),
    ToolItem("今日热榜", Icons.Default.Whatshot, QfRoutes.LIFE_VOYAGE_HOTBOARD, "本地生活工具：百度/微博/知乎/头条热榜聚合，缓存 5 分钟并支持跳转来源", "生活", "本地", false, listOf("四平台", "热榜", "缓存", "联网")),
    ToolItem("金价行情", Icons.Default.Paid, QfRoutes.LIFE_VOYAGE_GOLD_PRICE, "本地生活工具：大盘黄金/贵金属、品牌金店、银行金条与回收报价", "生活", "本地", false, listOf("金价", "金属", "金店", "联网")),
    ToolItem("今日油价", Icons.Default.LocalGasStation, QfRoutes.LIFE_VOYAGE_OIL_PRICE, "今日油价、31 省排行、历次调价走势、原油行情与油费估算一站式查看", "生活", "本地", false, listOf("31 省油价", "全国排行", "油价走势", "原油行情", "油费估算")),
    ToolItem("铁路余票", Icons.Default.Train, QfRoutes.LIFE_VOYAGE_RAILWAY, "站站余票、车次时刻表、车站大屏三合一，内置 12306 离线站名表", "生活", "本地", false, listOf("12306", "余票", "车次时刻", "车站大屏", "离线站名表")),
    ToolItem("紫微斗数", Icons.Default.AutoAwesome, QfRoutes.LIFE_SKILL_ZIWEI, "开源清单直移：iztro 2.6.5 离线排盘，十二宫、四化、大限流年流月流日流时", "生活", "开源移植", true, listOf("iztro", "紫微排盘", "四化", "离线")),
    ToolItem("六爻纳甲", Icons.Default.Explore, QfRoutes.LIFE_SKILL_NAJIA, "开源清单直移：najia 2.0.1 装卦，六亲六神、世应伏神、变卦与卦辞", "生活", "开源移植", true, listOf("najia", "六爻", "世应六神", "卦辞")),
    ToolItem("配料成分分析", Icons.Default.Science, QfRoutes.LIFE_SKILL_INGREDIENT, "开源清单直移：FoodGuard 配料解析/添加剂风险/过敏原 + opencosmetics INCI 对照", "生活", "开源移植", true, listOf("FoodGuard", "添加剂", "过敏原", "INCI"))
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
    ToolBundle("健康与传感", "计步、噪音、方向、水平与测量", Icons.Default.Sensors, listOf(
        "健康" to "tool_health", "传感器与检测" to QfRoutes.TOOL_HUB_SENSOR
    )),
    ToolBundle("记录与创作", "备忘、文字与二维码快速组合", Icons.Default.Create, listOf(
        "备忘录" to "tool_memo", "文字工具" to "tool_text", "二维码" to "tool_qrcode"
    ))
)

@Composable
fun ToolsScreen(navController: NavController) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var recordRevision by remember { mutableIntStateOf(0) }
    // 工具布局（顺序 / 隐藏 / 快捷入口）存在 toolbox_prefs，改动后这里跟着重算。
    var layoutRevision by remember { mutableIntStateOf(0) }
    val workbenchPagerState = rememberPagerState(pageCount = { toolBundles.size })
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
            "tool_music" -> navController.navigateTyped(QfTypedRoute.MusicLibrary) { launchSingleTop = true }
            "tool_reader" -> navController.navigateTyped(QfTypedRoute.ReaderHub) { launchSingleTop = true }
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
        val q = query.trim()
        if (q.isNotBlank()) {
            // 有搜索词时查全部真实功能（含归并入口里的二级工具），避免合并后“搜不到”。
            toolItems.filter { tool ->
                (selectedCategory == "全部" || tool.category == selectedCategory) &&
                    (tool.name.contains(q, true) || tool.description.contains(q, true) ||
                        tool.category.contains(q, true) || tool.capabilities.any { cap -> cap.contains(q, true) })
            }
        } else {
            modeFiltered.filter { tool ->
                selectedCategory == "全部" || tool.category == selectedCategory
            }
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

    // R75 #31：Flinger（MIT）smooth 预设，替代默认 fling 曲线，长列表甩动更顺滑跟手。
    val toolsFlingBehavior = FlingPresets.smooth()
    // R132：工具中心接入组件库主题桥，搜索框、分类芯片与卡片统一改用组件库。
    MochiMaterialTheme(useMochiControls = true) {
    LazyColumn(
        // ToolsScreen 无 Scaffold：edge-to-edge 下顶部直接顶到状态栏（内容被系统状态栏遮），
        // 底部悬浮胶囊导航占 ~92dp → 顶部避状态栏 + bottom=110dp
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        flingBehavior = toolsFlingBehavior,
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
            MochiTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "搜索工具名称或说明",
                singleLine = true,
                clearButton = true,
                leading = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    MochiChip(
                        label = category,
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                    )
                }
            }
        }
        item {
            MochiListCard(modifier = Modifier.fillMaxWidth()) {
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
                            onClick = { navController.navigateTyped(QfTypedRoute.ToolManager) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) { Text("工具管理", maxLines = 1) }
                        OutlinedButton(
                            onClick = { navController.navigateTyped(QfTypedRoute.QuickTools) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) { Text("快捷入口", maxLines = 1) }
                        OutlinedButton(
                            onClick = { navController.navigateTyped(QfTypedRoute.ToolIndex) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) { Text("工具索引", maxLines = 1) }
                    }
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
                    hiddenByUser || (selectedCategory == "全部" && filtered.isEmpty()) -> ({ navController.navigateTyped(QfTypedRoute.ToolManager) })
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
                TextButton(onClick = { selectedTool = null; navController.navigateTyped(QfTypedRoute.RecentOperations) }) {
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
}

@Composable
private fun ToolBundleCard(bundle: ToolBundle, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val accent = ToolAccentColor(bundle.title)
    MochiListCard(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                bundle.routes.take(3).forEach { (label, route) ->
                    MochiChip(
                        label = label,
                        selected = false,
                        onClick = { onOpen(route) },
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
    // R75 #28：Miuix squircle（Apache-2.0）将工具卡片改为连续曲率超椭圆：背景、裁剪、描边三件套统一半径；
    // Android 12 以下无 RuntimeShader 时库自动降级为 RoundedCornerShape。
    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .qfClickable(onClick)
            .squircleSurface(
                color = MaterialTheme.colorScheme.surface,
                cornerRadius = 24.dp,
            )
            .squircleBorder(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                cornerRadius = 24.dp,
            )
    ) {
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
