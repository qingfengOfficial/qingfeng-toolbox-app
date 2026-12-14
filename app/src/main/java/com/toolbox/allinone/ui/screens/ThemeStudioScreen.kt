package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.*
import com.toolbox.allinone.widget.WidgetRefresh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSlider as Slider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { themePrefs(context) }
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    var style by remember { mutableStateOf(prefs.getString(ThemeKeys.STYLE, "native") ?: "native") }
    var source by remember { mutableStateOf(prefs.getString(ThemeKeys.COLOR_SOURCE, "dynamic") ?: "dynamic") }
    var accent by remember { mutableStateOf(prefs.getString(ThemeKeys.ACCENT, "cyan") ?: "cyan") }
    var hex by remember { mutableStateOf(prefs.getString(ThemeKeys.CUSTOM_HEX, "#00A6B7") ?: "#00A6B7") }
    var mode by remember { mutableStateOf(prefs.getString(ThemeKeys.MODE, "system") ?: "system") }
    var amoled by remember { mutableStateOf(prefs.getBoolean(ThemeKeys.AMOLED, false)) }
    var shape by remember { mutableStateOf(prefs.getString(ThemeKeys.SHAPE, "standard") ?: "standard") }
    var navStyle by remember { mutableStateOf(prefs.getString(ThemeKeys.NAV_STYLE, "glass_capsule") ?: "glass_capsule") }
    var glassStrength by remember { mutableFloatStateOf(prefs.getFloat(ThemeKeys.GLASS_STRENGTH, 1f)) }
    var motionScale by remember { mutableFloatStateOf(prefs.getFloat(ThemeKeys.MOTION_SCALE, 1f)) }
    var fontScale by remember { mutableFloatStateOf(prefs.getFloat(ThemeKeys.FONT_SCALE, 1f)) }
    var highContrast by remember { mutableStateOf(prefs.getBoolean(ThemeKeys.HIGH_CONTRAST, false)) }
    var backgroundUri by remember { mutableStateOf(prefs.getString(ThemeKeys.BACKGROUND_URI, "") ?: "") }
    var backgroundAlpha by remember { mutableFloatStateOf(prefs.getFloat(ThemeKeys.BACKGROUND_ALPHA, 0.55f)) }
    var previewEnabled by remember { mutableStateOf(true) }
    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            backgroundUri = uri.toString()
        }
    }
    var message by remember { mutableStateOf<String?>(null) }
    val exportTheme = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(ThemeProfileCodec.export(context).toByteArray()) } ?: error("无法创建主题文件") }
                .onSuccess { message = "主题已导出" }
                .onFailure { message = "导出失败：${it.message}" }
        }
    }
    val importTheme = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("无法读取主题文件")
                ThemeProfileCodec.import(context, raw)
            }.onSuccess {
                message = "主题已导入并应用"
                scope.launch(Dispatchers.Default) { runCatching { WidgetRefresh.all(context) } }
                activity?.recreate()
            }.onFailure { message = "导入失败：${it.message}" }
        }
    }

    fun applyTheme() {
        prefs.edit().putString(ThemeKeys.STYLE, style).putString(ThemeKeys.COLOR_SOURCE, source)
            .putString(ThemeKeys.ACCENT, accent).putString(ThemeKeys.CUSTOM_HEX, hex)
            .putString(ThemeKeys.MODE, mode).putBoolean(ThemeKeys.AMOLED, amoled)
            .putString(ThemeKeys.SHAPE, shape).putString(ThemeKeys.NAV_STYLE, navStyle)
            .putFloat(ThemeKeys.GLASS_STRENGTH, glassStrength).putFloat(ThemeKeys.MOTION_SCALE, motionScale)
            .putFloat(ThemeKeys.FONT_SCALE, fontScale).putBoolean(ThemeKeys.HIGH_CONTRAST, highContrast)
            .putString(ThemeKeys.BACKGROUND_URI, backgroundUri).putFloat(ThemeKeys.BACKGROUND_ALPHA, backgroundAlpha).apply()
        scope.launch(Dispatchers.Default) { runCatching { WidgetRefresh.all(context) } }
        message = "主题已应用"
        activity?.recreate()
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Column { Text("主题工作室", fontWeight = FontWeight.Bold); Text("实时预览整套 UI", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = { TextButton(onClick = { applyTheme() }) { Text("应用") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Text("主题风格", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        StudioChoice("原生风格", "native", style, Modifier.weight(1f)) { style = "native" }
                        StudioChoice("液态玻璃", "glass", style, Modifier.weight(1f)) { style = "glass" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        StudioChoice("iOS 风格", "ios", style, Modifier.weight(1f)) { style = "ios" }
                        StudioChoice("暖纸主题", "voyage", style, Modifier.weight(1f)) { style = "voyage" }
                    }
                    StudioChoice("Google 风格", "google", style, Modifier.fillMaxWidth()) { style = "google" }
                }
            }
            item { Text("配色", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemePresets.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { preset ->
                                val selected = source == "preset" && accent == preset.id
                                OutlinedButton(
                                    onClick = { source = "preset"; accent = preset.id },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 7.dp),
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Box(Modifier.size(18.dp).background(preset.color, CircleShape)); Spacer(Modifier.width(4.dp)); Text(preset.name, fontSize = 10.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = hex,
                    onValueChange = { hex = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("自定义 HEX") },
                    singleLine = true,
                    supportingText = { Text("例如 #00A6B7；应用后自动生成整套主题色阶") },
                    leadingIcon = { Icon(Icons.Default.Palette, null) },
                    isError = parseHexColor(hex) == null
                )
            }
            item { Text("显示模式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                QfSegmentedTabs(
                    items = listOf("跟随系统", "浅色", "深色"),
                    selectedIndex = when (mode) { "off" -> 1; "on" -> 2; else -> 0 },
                    onSelected = { mode = listOf("system", "off", "on")[it] }
                )
            }
            item { Text("底部导航", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("导航样式", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    QfSegmentedTabs(
                        items = listOf("原生", "玻璃胶囊", "纯胶囊"),
                        selectedIndex = when (navStyle) { "glass_capsule" -> 1; "capsule" -> 2; else -> 0 },
                        onSelected = { navStyle = listOf("native", "glass_capsule", "capsule")[it] }
                    )
                }
            }
            item { Text("壁纸背景", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (backgroundUri.isBlank()) "未设置自定义壁纸" else "已设置自定义壁纸", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { wallpaperPicker.launch(arrayOf("image/*")) }) { Text("选择壁纸") }
                            OutlinedButton(onClick = { backgroundUri = "" }) { Text("恢复默认") }
                        }
                        Text("透明度：${(backgroundAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(value = backgroundAlpha, onValueChange = { backgroundAlpha = it }, valueRange = 0f..0.75f)
                    }
                }
            }
            item { Text("高级外观", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingLine("AMOLED 纯黑", "仅深色模式使用纯黑背景", amoled) { amoled = it }
                    SettingLine("高对比度", "正文、次要文字和描边提高对比，适合弱视/强光环境", highContrast) { highContrast = it }
                    Text("字体缩放：${(fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = fontScale,
                        onValueChange = { fontScale = it.coerceIn(0.85f, 1.35f) },
                        valueRange = 0.85f..1.35f,
                        steps = 9
                    )
                    Text("只缩放字体，不改变卡片、图标和触控尺寸。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("圆角风格", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("standard" to "标准", "rounded" to "大圆角", "square" to "小圆角").forEach { (id, label) ->
                            FilterChip(selected = shape == id, onClick = { shape = id }, label = { Text(label) })
                        }
                    }
                }
            }
            item { Text("高级动效与玻璃", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("液态玻璃强度：${(glassStrength * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = glassStrength, onValueChange = { glassStrength = it }, valueRange = 0.6f..1.4f)
                    Text("动效速度：${when { motionScale < 0.85f -> "慢"; motionScale > 1.15f -> "快"; else -> "标准" }}", style = MaterialTheme.typography.labelLarge)
                    Slider(value = motionScale, onValueChange = { motionScale = it }, valueRange = 0.7f..1.3f)
                    Text("仅调整视觉层级和动画节奏，不改变功能行为。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Text("主题文件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(".qftheme 导入 / 导出", fontWeight = FontWeight.SemiBold)
                            Text("分享主色、深浅色、玻璃、动画和导航配置；导入前会进行字段校验。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { importTheme.launch(arrayOf("application/json", "text/*")) }) { Text("导入") }
                        Button(onClick = { exportTheme.launch("qingfeng-theme.qftheme") }) { Text("导出") }
                    }
                }
            }
            item { Text("组件预览", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(Modifier.size(46.dp), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) { Icon(Icons.Default.AutoAwesome, null, Modifier.padding(11.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                            Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("主题预览", fontWeight = FontWeight.Bold); Text("按钮、卡片、标签、状态", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
                            Switch(checked = true, onCheckedChange = null)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { applyTheme() }, enabled = previewEnabled) { Text("应用") }
                            OutlinedButton(onClick = {
                                style = "native"
                                source = "dynamic"
                                accent = "cyan"
                                mode = "system"
                                amoled = false
                                shape = "standard"
                                navStyle = "glass_capsule"
                                glassStrength = 1f
                                motionScale = 1f
                                fontScale = 1f
                                highContrast = false
                                backgroundUri = ""
                                backgroundAlpha = 0.55f
                            }) { Text("重置预览") }
                            AssistChip(
                                onClick = { previewEnabled = !previewEnabled },
                                label = { Text(if (previewEnabled) "预览开启" else "预览关闭") },
                                leadingIcon = { Icon(if (previewEnabled) Icons.Default.Visibility else Icons.Default.VisibilityOff, null, Modifier.size(16.dp)) }
                            )
                        }
                        LinearProgressIndicator(progress = 0.72f, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item {
                Text("提示：液态玻璃是独立主题，切换后主页、工具页、弹窗、系统栏和桌面小组件都会跟随；实际背景模糊能力仍受 Android/厂商实现影响。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    message?.let { Text(it) }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun StudioChoice(title: String, id: String, current: String, modifier: Modifier, onClick: () -> Unit) {
    val selected = current == id
    val preview = qfStylePreview(id)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = preview.shape,
        color = preview.backdrop,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else preview.border
        ),
        shadowElevation = preview.shadow
    ) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = preview.shape,
                color = preview.surface,
                border = BorderStroke(1.dp, preview.border),
                // 与设置页主题卡一致：样片本身不再投影，避免半透明主题内部发灰。
                shadowElevation = 0.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        when (id) { "glass" -> Icons.Default.Layers; "ios" -> Icons.Default.PhoneIphone; "voyage" -> Icons.Default.MenuBook; "google" -> Icons.Default.Palette; else -> Icons.Default.PhoneAndroid },
                        null,
                        Modifier.size(28.dp),
                        tint = preview.accent
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(title, fontWeight = FontWeight.SemiBold, fontFamily = preview.fontFamily)
            Text(preview.shapeLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            Text(if (selected) "当前使用" else "点击预览", fontSize = 10.sp, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingLine(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}


@Preview(name = "主题工作室 · Google 风格卡", widthDp = 390, heightDp = 1120, showBackground = true)
@Composable
internal fun GoogleThemeStudioCardsPreview() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioChoice("原生风格", "native", "google", Modifier.fillMaxWidth()) {}
                StudioChoice("液态玻璃", "glass", "google", Modifier.fillMaxWidth()) {}
                StudioChoice("iOS 风格", "ios", "google", Modifier.fillMaxWidth()) {}
                StudioChoice("暖纸主题", "voyage", "google", Modifier.fillMaxWidth()) {}
                StudioChoice("Google 风格", "google", "google", Modifier.fillMaxWidth()) {}
            }
        }
    }
}
