package com.toolbox.allinone.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import android.app.PendingIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Widgets
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavController

private data class WidgetSizeOption(
    val id: String,
    val label: String,
    val widthDp: Int,
    val heightDp: Int
)

private data class WidgetOption(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val provider: Class<out android.appwidget.AppWidgetProvider>,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accent: Color,
    val primary: String,
    val secondary: String,
    val meta: String,
    val minWidthDp: Int = 110,
    val minHeightDp: Int = 80
)

private val widgetSizes = listOf(
    WidgetSizeOption("small", "小型", 110, 110),
    WidgetSizeOption("medium", "中型", 220, 130),
    WidgetSizeOption("large", "大型", 300, 300)
)

private val widgetOptions = listOf(
    WidgetOption("overview", "清风总览", "天气、闹钟、电量集中查看", "常用", OverviewWidgetReceiver::class.java, Icons.Default.Dashboard, Color(0xFF5F8FE8), "26°", "多云 · 下一闹钟 07:30", "天气 / 提醒 / 电量", minWidthDp = 180),
    WidgetOption("weather", "天气", "实时天气与天气状态", "生活", WeatherWidgetReceiver::class.java, Icons.Default.Cloud, Color(0xFF4D9CF5), "26°", "多云 · 体感 30°", "天气 / 体感 / 湿度", minWidthDp = 180),
    WidgetOption("temperature", "温度", "一眼查看当前温度", "生活", TemperatureWidgetReceiver::class.java, Icons.Default.Thermostat, Color(0xFFEE9A56), "26°", "体感 30° · 多云", "温度快速卡"),
    WidgetOption("clock", "下一闹钟", "查看下一次提醒时间", "时间", ClockWidgetReceiver::class.java, Icons.Default.Alarm, Color(0xFF9471E8), "07:30", "起床提醒 · 明天", "闹钟状态"),
    WidgetOption("memo", "备忘录", "查看本地待办与记录", "生活", MemoWidgetReceiver::class.java, Icons.Default.NoteAlt, Color(0xFFE5A35F), "3 条", "还有待处理的备忘", "本地数据"),
    WidgetOption("steps", "计步", "今日步数与目标进度", "健康", StepWidgetReceiver::class.java, Icons.Default.DirectionsRun, Color(0xFF35B77A), "6,820", "目标 8,000 步", "今日活动"),
    WidgetOption("exercise", "运动", "运动目标进度卡", "健康", ExerciseWidgetReceiver::class.java, Icons.Default.DirectionsRun, Color(0xFFE77D74), "78%", "已完成 6,240 步", "目标进度"),
    WidgetOption("health", "健康", "健康权限和活动概览", "健康", HealthWidgetReceiver::class.java, Icons.Default.Favorite, Color(0xFF35B77A), "6,820 步", "今日目标持续推进", "活动识别"),
    WidgetOption("calculator", "计算器", "快速进入计算功能", "工具", CalculatorWidgetReceiver::class.java, Icons.Default.Calculate, Color(0xFF7B8C9B), "123 × 4", "快速开始计算", "本地计算"),
    WidgetOption("tools", "常用工具", "回到最近使用的功能", "工具", ToolsWidgetReceiver::class.java, Icons.Default.GridView, Color(0xFF7D83E8), "工具中心", "计算器 · 文件 · 天气", "最近使用"),
    WidgetOption("files", "文件工具", "快速回到最近文件", "文件", FileWidgetReceiver::class.java, Icons.Default.FolderOpen, Color(0xFFDAAB42), "4 个", "最近访问的文件", "本地文件"),
    WidgetOption("documents", "文档", "恢复最近阅读与预览", "文件", DocumentWidgetReceiver::class.java, Icons.Default.Description, Color(0xFF5C9BD5), "最近文档", "点击继续打开", "阅读 / 预览"),
    WidgetOption("convert", "格式转换", "查看最近转换任务", "文件", ConvertWidgetReceiver::class.java, Icons.Default.SwapHoriz, Color(0xFF9471E8), "PDF", "最近转换任务", "离线转换"),
    WidgetOption("transfer", "文件快传", "快速打开局域网互传", "文件", FileTransferWidgetReceiver::class.java, Icons.Default.SwapHoriz, Color(0xFF36A99A), "快传", "同网设备 · 无需登录", "局域网传输"),
    WidgetOption("battery", "电池", "查看电量与设备状态", "系统", BatteryWidgetReceiver::class.java, Icons.Default.BatteryFull, Color(0xFFE4AD46), "86%", "设备电量状态", "系统信息"),
    WidgetOption("infrared", "红外遥控", "快速打开已配置的遥控器", "系统", InfraredWidgetReceiver::class.java, Icons.Default.Radar, Color(0xFF38B8C4), "遥控器", "检查设备红外能力", "兼容机型"),
    WidgetOption("music", "音乐控制", "桌面控制播放与切歌", "媒体", MusicWidgetReceiver::class.java, Icons.Default.MusicNote, Color(0xFFE66C9C), "未在播放", "清风音乐", "上一首 · 播放 · 下一首", minHeightDp = 110),
    WidgetOption("glance_pilot", "响应式试点", "Glance 尺寸自适配验证版", "系统", QfGlancePilotReceiver::class.java, Icons.Default.Widgets, Color(0xFF597CB9), "自适应", "小中大尺寸布局", "实验组件 · 不影响原组件", minWidthDp = 110, minHeightDp = 100),
)

/**
 * 桌面组件中心：在调用系统固定到桌面流程前先选择类型、尺寸并查看样式预览。
 * Android Launcher 最终决定是否支持直接固定；实际大小仍可在桌面上长按调整。
 */
@Composable
fun WidgetCenterScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedId by rememberSaveable { mutableStateOf("overview") }
    var selectedSizeId by rememberSaveable { mutableStateOf("medium") }
    var selectedCategory by rememberSaveable { mutableStateOf("全部") }
    var selectedTheme by rememberSaveable { mutableStateOf("ios") }
    var selectedDensity by rememberSaveable { mutableStateOf("info") }
    val selected = remember(selectedId) { widgetOptions.firstOrNull { it.id == selectedId } ?: widgetOptions.first() }
    val supportsAppearance = selected.id != "glance_pilot"
    val selectedSize = remember(selectedSizeId) { widgetSizes.firstOrNull { it.id == selectedSizeId } ?: widgetSizes[1] }
    // Keep preview dimensions on the same canonical size mapping used by native RemoteViews.
    val previewDimensions = remember(selected.id, selectedSize.id) {
        WidgetPreviewRenderer.effectiveDimensions(selected.id, selectedSize.id)
    }
    val previewWidthDp = previewDimensions.first
    val previewHeightDp = previewDimensions.second
    val categories = listOf("全部", "常用", "生活", "时间", "健康", "工具", "文件", "系统", "媒体")
    val filteredRows = remember(selectedCategory) {
        widgetOptions.filter { selectedCategory == "全部" || it.category == selectedCategory }.chunked(2)
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.size(42.dp)) {
                Icon(Icons.Default.ArrowBack, contentDescription = "返回")
            }
            Column(Modifier.weight(1f)) {
                Text("桌面小组件", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("先预览，再添加到桌面", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)) {
                Icon(Icons.Default.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(10.dp).size(22.dp))
            }
        }

        AnimatedContent(
            targetState = Triple(selected.id, selectedTheme, selectedDensity),
            transitionSpec = {
                (fadeIn(tween(210)) + scaleIn(initialScale = 0.985f, animationSpec = tween(240))) togetherWith
                    fadeOut(tween(140))
            },
            label = "widget_center_preview_transition"
        ) { previewKey ->
            val previewOption = widgetOptions.firstOrNull { it.id == previewKey.first } ?: widgetOptions.first()
            GlassWidgetPreview(
                selected = previewOption,
                widthDp = previewWidthDp,
                heightDp = previewHeightDp,
                theme = previewKey.second,
                density = previewKey.third
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf("ios" to "iOS", "frosted" to "毛玻璃", "gradient" to "渐变", "aurora" to "极光", "crystal" to "晶体").forEach { (id, label) ->
                FilterChip(
                    selected = selectedTheme == id,
                    onClick = { selectedTheme = id },
                    enabled = supportsAppearance,
                    label = { Text(label) }
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            widgetSizes.forEach { sizeOption ->
                val isSelected = selectedSize.id == sizeOption.id
                Surface(
                    modifier = Modifier.weight(1f).clickable { selectedSizeId = sizeOption.id },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                ) {
                    Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(sizeOption.label, style = MaterialTheme.typography.labelLarge, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                        val dimensions = WidgetPreviewRenderer.effectiveDimensions(selected.id, sizeOption.id)
                        Text("${dimensions.first} × ${dimensions.second}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("布局样式", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        selected = selectedDensity == id,
                        onClick = { selectedDensity = id },
                        enabled = supportsAppearance,
                        label = { Text(label) }
                    )
                }
            }
        }

        if (!supportsAppearance) {
            Text(
                "Glance 试点采用独立的响应式布局，当前固定使用试点配色；主题与布局样式选项仅适用于原生 RemoteViews 小组件。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            "尺寸为预览参考；实际桌面效果以启动器支持的尺寸为准。添加后可在配置页单独保存主题与密度。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(vertical = 1.dp)
            ) {
                items(categories, key = { it }, contentType = { "category-chip" }) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = category
                            widgetOptions.firstOrNull { category == "全部" || it.category == category }?.let { selectedId = it.id }
                        },
                        label = { Text(category) }
                    )
                }
            }
        }

        Text("选择组件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                filteredRows,
                key = { row -> row.joinToString(separator = "|") { it.id } },
                contentType = { "widget-option-row" }
            ) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { option ->
                        WidgetOptionCard(
                            option = option,
                            selected = option.id == selectedId,
                            modifier = Modifier.weight(1f),
                            onClick = { selectedId = option.id }
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Button(
            onClick = {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                    Toast.makeText(context, "请在桌面空白处长按，进入系统小组件列表添加清风工具箱。", Toast.LENGTH_LONG).show()
                } else {
                    runCatching {
                        val manager = AppWidgetManager.getInstance(context)
                        if (!manager.isRequestPinAppWidgetSupported) {
                            Toast.makeText(context, "当前桌面不支持应用内添加，请长按桌面空白处 → 小组件 → 清风工具箱。", Toast.LENGTH_LONG).show()
                        } else {
                            val options = Bundle().apply {
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, previewWidthDp)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, previewHeightDp)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, previewWidthDp)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, previewHeightDp)
                            }
                            val callbackIntent = Intent(context, WidgetPinResultReceiver::class.java).apply {
                                action = WidgetPinResultReceiver.ACTION_PINNED
                                data = Uri.parse("qingfeng-widget://${selected.id}/${System.currentTimeMillis()}")
                                putExtra(WidgetPinResultReceiver.EXTRA_STYLE, selectedDensity)
                                putExtra(WidgetPinResultReceiver.EXTRA_THEME, selectedTheme)
                                putExtra(WidgetPinResultReceiver.EXTRA_PROVIDER, selected.provider.name)
                            }
                            val callback = PendingIntent.getBroadcast(
                                context,
                                (System.currentTimeMillis() and 0x7fffffff).toInt(),
                                callbackIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            val accepted = manager.requestPinAppWidget(ComponentName(context, selected.provider), options, callback)
                            if (!accepted) {
                                Toast.makeText(context, "桌面未接受固定请求，请从系统小组件列表添加。", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "已请求添加「${selected.title}」，请按系统桌面提示完成。", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }.onFailure {
                        Toast.makeText(context, "添加请求失败，请从桌面小组件列表手动添加。", Toast.LENGTH_LONG).show()
                        com.toolbox.allinone.core.AppLogger.w(context, "Widget", "pin request failed for ${selected.id}", it)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).height(50.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("添加到桌面 · ${selected.title}", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun GlassWidgetPreview(
    selected: WidgetOption,
    widthDp: Int,
    heightDp: Int,
    theme: String,
    density: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (selected.id == "glance_pilot") {
            GlancePilotPreviewCard(widthDp = widthDp, heightDp = heightDp)
        } else {
            NativeWidgetPreview(
                widgetType = selected.id,
                widthDp = widthDp,
                heightDp = heightDp,
                style = density,
                theme = theme,
                modifier = Modifier.animateContentSize()
            )
        }
        Text(
            (if (selected.id == "glance_pilot") "Glance 响应式预览" else "原生桌面布局预览") + " · ${widthDp}×${heightDp} dp",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GlancePilotPreviewCard(widthDp: Int, heightDp: Int) {
    val wide = widthDp >= 180
    val tall = heightDp >= 140
    Box(
        modifier = Modifier.fillMaxWidth().height((heightDp + 12).dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.width(widthDp.dp).height(heightDp.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF17263D),
            shadowElevation = 3.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("清风工具箱", color = Color(0xFFF3F7FF), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("Glance 试点", color = Color(0xFFC2D0E5), style = MaterialTheme.typography.labelSmall)
                }
                Text(if (wide) "响应式桌面小组件" else "快捷入口", color = Color(0xFFF3F7FF), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (wide) Text(if (tall) "根据组件尺寸自动显示更多信息" else "宽度自适配 · 点击打开应用", color = Color(0xFFC2D0E5), style = MaterialTheme.typography.bodySmall)
                if (tall) {
                    Spacer(Modifier.height(2.dp))
                    Text("小尺寸　　中尺寸　　宽屏", color = Color(0xFFC2D0E5), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun WidgetOptionCard(
    option: WidgetOption,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val selectionScale by animateFloatAsState(
        targetValue = if (selected) 1.012f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "widget_option_selected_scale"
    )
    val cardContainer by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        animationSpec = tween(180),
        label = "widget_option_container"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        animationSpec = tween(180),
        label = "widget_option_border"
    )
    Card(
        modifier = modifier.height(82.dp).graphicsLayer {
            scaleX = selectionScale
            scaleY = selectionScale
        }.clickable(onClick = onClick).animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, cardBorder),
        colors = CardDefaults.cardColors(containerColor = cardContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 2.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 11.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = option.accent.copy(alpha = 0.13f)
            ) {
                Icon(option.icon, contentDescription = null, tint = option.accent, modifier = Modifier.padding(9.dp).size(19.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(option.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(option.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 13.sp)
            }
        }
    }
}
