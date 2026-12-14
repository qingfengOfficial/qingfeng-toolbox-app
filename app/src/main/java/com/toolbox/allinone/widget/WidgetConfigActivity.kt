package com.toolbox.allinone.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Widgets
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.screens.toolItems
import com.toolbox.allinone.ui.theme.ToolboxTheme

/** 小组件实例配置页：保存每个桌面实例独立的显示密度与视觉主题。 */
class WidgetConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }

        // 配置 activity 既可能是首次添加，也可能由桌面“重新配置”进入；先恢复该实例已保存的值。
        setResult(Activity.RESULT_CANCELED)
        val widgetInfo = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)
        val providerComponent = widgetInfo?.provider
        val supportedProviders = setOf(
            OverviewWidgetReceiver::class.java.name, WeatherWidgetReceiver::class.java.name,
            StepWidgetReceiver::class.java.name, ClockWidgetReceiver::class.java.name,
            MemoWidgetReceiver::class.java.name, InfraredWidgetReceiver::class.java.name,
            ConvertWidgetReceiver::class.java.name, BatteryWidgetReceiver::class.java.name,
            ExerciseWidgetReceiver::class.java.name, TemperatureWidgetReceiver::class.java.name,
            CalculatorWidgetReceiver::class.java.name, HealthWidgetReceiver::class.java.name,
            ToolsWidgetReceiver::class.java.name, FileWidgetReceiver::class.java.name,
            DocumentWidgetReceiver::class.java.name, FileTransferWidgetReceiver::class.java.name,
            MusicWidgetReceiver::class.java.name,
        )
        val provider = providerComponent?.className.orEmpty()
        if (providerComponent == null || providerComponent.packageName != packageName || provider !in supportedProviders) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        val defaultRoute = when (provider) {
            OverviewWidgetReceiver::class.java.name -> "home"
            WeatherWidgetReceiver::class.java.name -> "weather"
            StepWidgetReceiver::class.java.name -> "tool_health"
            ClockWidgetReceiver::class.java.name -> "clock"
            MemoWidgetReceiver::class.java.name -> "tool_memo"
            InfraredWidgetReceiver::class.java.name -> "tool_infrared"
            ConvertWidgetReceiver::class.java.name -> "tool_converter"
            BatteryWidgetReceiver::class.java.name -> "tool_device"
            ExerciseWidgetReceiver::class.java.name -> "tool_health"
            TemperatureWidgetReceiver::class.java.name -> "weather"
            CalculatorWidgetReceiver::class.java.name -> "tool_calc"
            HealthWidgetReceiver::class.java.name -> "tool_health"
            ToolsWidgetReceiver::class.java.name -> "tools"
            FileWidgetReceiver::class.java.name -> "file_tools"
            DocumentWidgetReceiver::class.java.name -> "file_tools"
            FileTransferWidgetReceiver::class.java.name -> "file_share"
            MusicWidgetReceiver::class.java.name -> "music_library"
            else -> toolItems.firstOrNull()?.route ?: "tool_calc"
        }
        val widgetLabel = when (provider) {
            OverviewWidgetReceiver::class.java.name -> "清风总览小组件"
            WeatherWidgetReceiver::class.java.name -> "天气小组件"
            StepWidgetReceiver::class.java.name -> "计步小组件"
            ClockWidgetReceiver::class.java.name -> "闹钟小组件"
            MemoWidgetReceiver::class.java.name -> "备忘录小组件"
            InfraredWidgetReceiver::class.java.name -> "红外遥控小组件"
            ConvertWidgetReceiver::class.java.name -> "文件转换小组件"
            BatteryWidgetReceiver::class.java.name -> "电池小组件"
            ExerciseWidgetReceiver::class.java.name -> "运动小组件"
            TemperatureWidgetReceiver::class.java.name -> "温度小组件"
            CalculatorWidgetReceiver::class.java.name -> "计算器小组件"
            HealthWidgetReceiver::class.java.name -> "健康小组件"
            ToolsWidgetReceiver::class.java.name -> "工具小组件"
            FileWidgetReceiver::class.java.name -> "文件工具小组件"
            DocumentWidgetReceiver::class.java.name -> "文档小组件"
            FileTransferWidgetReceiver::class.java.name -> "文件快传小组件"
            MusicWidgetReceiver::class.java.name -> "音乐控制小组件"
            else -> "清风小组件"
        }
        val initialStyle = WidgetConfigStore.style(this, appWidgetId)
        val initialTheme = WidgetConfigStore.theme(this, appWidgetId)
        val initialAccent = WidgetConfigStore.accent(this, appWidgetId)
        val widgetTypeId = WidgetPreviewRenderer.typeIdFromProvider(provider)
        val initialVisibleFields = WidgetConfigStore.visibleFields(this, appWidgetId, widgetTypeId)
        val fallbackDimensions = WidgetPreviewRenderer.effectiveDimensions(provider.substringAfterLast('.'), "small")
        val widgetOptions = AppWidgetManager.getInstance(this).getAppWidgetOptions(appWidgetId)
        val previewWidthDp = widgetOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, fallbackDimensions.first)
            .takeIf { it > 0 } ?: fallbackDimensions.first
        val previewHeightDp = widgetOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, fallbackDimensions.second)
            .takeIf { it > 0 } ?: fallbackDimensions.second

        setContent {
            ToolboxTheme {
                WidgetConfigContent(
                    defaultRoute = defaultRoute,
                    widgetType = provider.substringAfterLast('.'),
                    widgetLabel = widgetLabel,
                    initialRoute = WidgetConfigStore.route(this, appWidgetId) ?: defaultRoute,
                    initialStyle = initialStyle,
                    initialTheme = initialTheme,
                    initialAccent = initialAccent,
                    initialVisibleFields = initialVisibleFields,
                    previewWidthDp = previewWidthDp,
                    previewHeightDp = previewHeightDp,
                    onCancel = { finish() },
                    onSave = { route, style, theme, accent, visibleFields -> saveAndFinish(route, style, theme, accent, visibleFields) }
                )
            }
        }
    }

    private fun saveAndFinish(route: String, style: String, theme: String, accent: String, visibleFields: Set<String>) {
        val currentProvider = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider
        if (currentProvider?.packageName != packageName || currentProvider?.className.isNullOrBlank()) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        val widgetType = WidgetPreviewRenderer.typeIdFromProvider(currentProvider?.className.orEmpty())
        // Commit route, density, theme and field visibility together before refreshing RemoteViews.
        WidgetConfigStore.saveConfiguration(
            context = this,
            widgetId = appWidgetId,
            route = route,
            style = style,
            theme = theme,
            widgetType = widgetType,
            fields = visibleFields,
            accent = accent,
        )
        WidgetRefresh.update(this, appWidgetId)
        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetConfigContent(
    defaultRoute: String,
    widgetType: String,
    widgetLabel: String,
    initialRoute: String,
    initialStyle: String,
    initialTheme: String,
    initialAccent: String,
    initialVisibleFields: Set<String>,
    previewWidthDp: Int,
    previewHeightDp: Int,
    onCancel: () -> Unit,
    onSave: (route: String, style: String, theme: String, accent: String, visibleFields: Set<String>) -> Unit
) {
    var route by rememberSaveable(widgetType, initialRoute) { mutableStateOf(initialRoute) }
    var style by rememberSaveable(widgetType, initialStyle) { mutableStateOf(initialStyle) }
    var theme by rememberSaveable(widgetType, initialTheme) { mutableStateOf(initialTheme) }
    var accent by rememberSaveable(widgetType, initialAccent) { mutableStateOf(initialAccent) }
    val initialVisibleFieldsCsv = remember(widgetType, initialVisibleFields) { initialVisibleFields.sorted().joinToString(",") }
    var visibleFieldsCsv by rememberSaveable(widgetType, initialVisibleFieldsCsv) { mutableStateOf(initialVisibleFieldsCsv) }
    val visibleFields = remember(visibleFieldsCsv) { visibleFieldsCsv.split(',').filter { it.isNotBlank() }.toSet() }
    val routeOptions = remember(widgetType, defaultRoute) { widgetRouteOptions(widgetType, defaultRoute) }
    val visibleFieldOptions = remember(widgetType) { widgetVisibleFieldOptions(WidgetPreviewRenderer.typeIdFromProvider(widgetType)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "配置小组件", maxLines = 1) },
                actions = { TextButton(onClick = onCancel) { Text(text = "取消") } }
            )
        },
        bottomBar = {
            Button(
                onClick = { onSave(route, style, theme, accent, visibleFields) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).height(50.dp),
                shape = RoundedCornerShape(17.dp)
            ) {
                Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(text = "保存并更新桌面组件", fontWeight = FontWeight.SemiBold)
            }
        }
    ) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(widgetLabel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        "每个桌面实例分别保存设置。点击预览可检查组件层级、信息密度与 iOS 配色。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f))
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("桌面预览", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)) {
                                Text("${styleLabel(style)} · ${themeLabel(theme)}", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        NativeWidgetPreview(
                            widgetType = WidgetPreviewRenderer.typeIdFromProvider(widgetType),
                            widthDp = previewWidthDp,
                            heightDp = previewHeightDp,
                            style = style,
                            theme = theme,
                            accent = accent,
                            visibleFields = visibleFields,
                        )
                        Text("这里直接加载桌面组件使用的原生 XML 布局；显示内容可能采用示例或当前缓存数据。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("点击行为", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "点击组件主体或底部入口时打开所选功能；音乐播放、上一首和下一首按钮保持独立。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    routeOptions.chunked(2).forEach { rowOptions ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowOptions.forEach { (optionRoute, label) ->
                                val selected = route == optionRoute
                                Surface(
                                    modifier = Modifier.weight(1f).clickable { route = optionRoute },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.58f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                        if (selected) Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            if (rowOptions.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("显示密度", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        listOf(
                            "info" to "标准信息",
                            "compact" to "紧凑",
                            "quick" to "快捷入口",
                            "minimal" to "极简",
                            "dashboard" to "数据面板"
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = style == id,
                                onClick = { style = id },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text(
                        when (style) {
                            "compact" -> "收紧辅助信息，适合较小桌面区域。"
                            "quick" -> "减少说明文字，优先显示快捷操作。"
                            "minimal" -> "隐藏次级信息与底部入口，突出核心数值。"
                            "dashboard" -> "尽量展示状态、进度与辅助数据，适合较大尺寸。"
                            else -> "标题、主数据、说明与入口保持均衡。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (visibleFieldOptions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("显示内容", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("按这个组件的用途选择要显示的信息。预览会立即同步，桌面实例保存后也会使用相同规则。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        visibleFieldOptions.chunked(3).forEach { optionRow ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                optionRow.forEach { (id, label) ->
                                    val selected = id in visibleFields
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            val next = if (selected) visibleFields - id else visibleFields + id
                                            visibleFieldsCsv = next.sorted().joinToString(",")
                                        },
                                        label = { Text(label, maxLines = 1) },
                                    )
                                }
                                repeat((3 - optionRow.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("视觉主题", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        listOf(
                            "ios" to "iOS 纯色",
                            "frosted" to "毛玻璃",
                            "gradient" to "语义渐变",
                            "aurora" to "极光流彩",
                            "crystal" to "清透晶体"
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = theme == id,
                                onClick = { theme = id },
                                label = { Text(label) },
                                leadingIcon = if (id == "ios") ({ Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(16.dp)) }) else null
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Text(
                        "iOS 纯色采用 22dp 连续圆角、无左侧彩条、无图标底板，标签小、数值大；毛玻璃采用柔和雾面；语义渐变突出功能色。RemoteViews 无法对桌面壁纸做真正实时模糊，最终透明度与圆角会受桌面启动器影响。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("强调色", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "auto" to "自动",
                            "blue" to "蓝",
                            "green" to "绿",
                            "purple" to "紫",
                            "orange" to "橙",
                            "pink" to "粉",
                            "red" to "红",
                            "teal" to "青",
                            "graphite" to "石墨"
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = accent == id,
                                onClick = { accent = id },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text(
                        "自动跟随功能类型（天气蓝、健康绿、时钟紫、备忘橙）；固定色会覆盖标题尾标、页脚和环形的强调色，不改变正文黑白灰层级。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}


private fun widgetVisibleFieldOptions(type: String): List<Pair<String, String>> = when (type) {
    "weather", "temperature" -> listOf(
        "status" to "天气状态",
        "secondary" to "天气描述",
        "stats" to "天气指标",
        "forecast" to "逐小时预报",
        "daylight" to "日出日落",
        "footer" to "底部入口",
    )
    "music" -> listOf(
        "status" to "播放状态",
        "cover" to "专辑封面",
        "artist" to "歌手信息",
        "progress" to "播放进度",
        "controls" to "播放控制",
        "footer" to "底部入口",
    )
    "overview" -> emptyList()
    else -> listOf(
        "status" to "状态标签",
        "secondary" to "辅助说明",
        "meta" to "补充信息",
        "footer" to "底部入口",
    )
}

private fun styleLabel(style: String): String = when (WidgetConfigStore.normalizeStyle(style)) {
    "compact" -> "紧凑"
    "quick" -> "快捷入口"
    "minimal" -> "极简"
    "dashboard" -> "数据面板"
    else -> "标准信息"
}

private fun themeLabel(theme: String): String = when (theme) {
    "gradient" -> "语义渐变"
    "frosted" -> "毛玻璃"
    "aurora" -> "极光流彩"
    "crystal" -> "清透晶体"
    "glass" -> "iOS 纯色"
    else -> "iOS 纯色"
}


private fun widgetRouteOptions(widgetType: String, defaultRoute: String): List<Pair<String, String>> {
    val type = WidgetPreviewRenderer.typeIdFromProvider(widgetType)
    val candidates = when (type) {
        "music" -> listOf(
            "music_library" to "音乐库",
            "music_search" to "音乐搜索",
            "music_rankings" to "排行榜",
            "music_recommendations" to "歌单推荐",
            "music_downloads" to "下载管理"
        )
        "weather", "temperature" -> listOf("weather" to "天气详情", "home" to "首页", "tool_device" to "设备信息")
        "overview" -> listOf("home" to "首页总览", "weather" to "天气", "clock" to "闹钟", "tool_health" to "健康", "tool_device" to "设备信息")
        "steps", "exercise", "health" -> listOf("tool_health" to "健康工具", "tool_device" to "设备信息", "home" to "首页")
        "clock" -> listOf("clock" to "闹钟", "tool_health" to "健康工具", "home" to "首页")
        "memo" -> listOf("tool_memo" to "备忘录", "home" to "首页", "tool_index" to "工具索引")
        "calculator" -> listOf("tool_calc" to "计算器", "tool_index" to "工具索引", "home" to "首页")
        "documents", "files" -> listOf("file_tools" to "文件工具", "file_browser" to "文件浏览", "reader_hub" to "小说阅读", "home" to "首页")
        "transfer" -> listOf("file_share" to "文件快传", "file_browser" to "文件浏览", "home" to "首页")
        "convert" -> listOf("conversion_tasks" to "格式转换", "file_tools" to "文件工具", "home" to "首页")
        "infrared" -> listOf("tool_infrared" to "红外遥控", "tool_device" to "设备信息", "home" to "首页")
        "battery" -> listOf("tool_device" to "设备信息", "tool_health" to "健康工具", "home" to "首页")
        "tools" -> listOf("tool_index" to "工具索引", "tool_calc" to "计算器", "weather" to "天气", "home" to "首页")
        else -> listOf(defaultRoute to widgetRouteLabel(defaultRoute), "home" to "首页")
    }
    return (listOf(defaultRoute to widgetRouteLabel(defaultRoute)) + candidates).distinctBy { it.first }
}

private fun widgetRouteLabel(route: String): String = when (route) {
    "home" -> "首页"
    "tools", "tool_index" -> "工具索引"
    "weather" -> "天气"
    "clock" -> "闹钟"
    "tool_health" -> "健康工具"
    "tool_device" -> "设备信息"
    "tool_memo" -> "备忘录"
    "tool_infrared" -> "红外遥控"
    "tool_converter", "conversion_tasks" -> "格式转换"
    "tool_calc" -> "计算器"
    "file_tools" -> "文件工具"
    "file_browser" -> "文件浏览"
    "file_share" -> "文件快传"
    "reader_hub" -> "小说阅读"
    "music_library" -> "音乐库"
    "music_search" -> "音乐搜索"
    "music_rankings" -> "排行榜"
    "music_recommendations" -> "歌单推荐"
    "music_downloads" -> "下载管理"
    else -> route
}
