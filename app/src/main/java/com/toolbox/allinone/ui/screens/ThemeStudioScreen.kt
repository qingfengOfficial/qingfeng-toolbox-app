package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.feel.QfSplitSaveButton
import com.toolbox.allinone.feel.QfFloatingLabelInput
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.app.Activity
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.*
import com.toolbox.allinone.widget.WidgetRefresh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiChip



@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ThemeStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { themePrefs(context) }
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var style by remember { mutableStateOf(prefs.getString(ThemeKeys.STYLE, "native") ?: "native") }
    var source by remember { mutableStateOf(prefs.getString(ThemeKeys.COLOR_SOURCE, "dynamic") ?: "dynamic") }
    var accent by remember { mutableStateOf(prefs.getString(ThemeKeys.ACCENT, "cyan") ?: "cyan") }
    var hex by remember { mutableStateOf(prefs.getString(ThemeKeys.CUSTOM_HEX, "#00A6B7") ?: "#00A6B7") }
    var mode by remember { mutableStateOf(prefs.getString(ThemeKeys.MODE, "system") ?: "system") }
    var amoled by remember { mutableStateOf(prefs.getBoolean(ThemeKeys.AMOLED, false)) }
    var shape by remember { mutableStateOf(prefs.getString(ThemeKeys.SHAPE, "standard") ?: "standard") }
    var navStyle by remember { mutableStateOf(prefs.getString(ThemeKeys.NAV_STYLE, "glass_capsule") ?: "glass_capsule") }
    var glassStrength by remember { mutableFloatStateOf(prefs.getFloat(ThemeKeys.GLASS_STRENGTH, 1f)) }
    var glassScheme by remember { mutableStateOf(prefs.getString(ThemeKeys.GLASS_SCHEME, QfGlassScheme.DEFAULT_ID) ?: QfGlassScheme.DEFAULT_ID) }
    var motionScale by remember { mutableFloatStateOf(prefs.getFloat(ThemeKeys.MOTION_SCALE, 1f)) }
    var fontScale by remember { mutableFloatStateOf(prefs.getFloat(ThemeKeys.FONT_SCALE, 1f)) }
    var fontChoice by remember { mutableStateOf(prefs.getString(ThemeKeys.FONT_FAMILY, "default") ?: "default") }
    var highContrast by remember { mutableStateOf(prefs.getBoolean(ThemeKeys.HIGH_CONTRAST, false)) }
    var backgroundUri by remember { mutableStateOf(prefs.getString(ThemeKeys.BACKGROUND_URI, "") ?: "") }
    var backgroundAlpha by remember { mutableFloatStateOf(prefs.getFloat(ThemeKeys.BACKGROUND_ALPHA, 0.55f)) }
    var previewEnabled by remember { mutableStateOf(true) }
    var activePackId by remember { mutableStateOf(ThemePacks.current(context)?.id) }
    var packFilter by remember { mutableStateOf("全部") }
    var favoritePackIds by remember { mutableStateOf(ThemePackFavorites.favorites(context)) }
    val packFilters = listOf(
        "全部" to "全部",
        "favorites" to "收藏",
        "light" to "浅色",
        "dark" to "深色",
        "glass" to "液态玻璃",
        "ios" to "圆角",
        "native" to "原生",
        "voyage" to "暖纸",
        "google" to "清朗",
    )
    val filteredPacks = remember(packFilter, favoritePackIds) {
        ThemePacks.all.filter { pack ->
            when (packFilter) {
                "全部" -> true
                "favorites" -> favoritePackIds.contains(pack.id)
                "light" -> pack.mode == "off"
                "dark" -> pack.mode == "on"
                else -> pack.style == packFilter
            }
        }
    }
    var savedProfiles by remember { mutableStateOf(ThemeProfileStore.list(context)) }
    var profileName by remember { mutableStateOf("") }
    var pendingDeleteProfile by remember { mutableStateOf<SavedThemeProfile?>(null) }
    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            backgroundUri = uri.toString()
        }
    }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(message) {
        val text = message ?: return@LaunchedEffect
        message = null
        snackbarHostState.showSnackbar(text)
    }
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
            .putFloat(ThemeKeys.GLASS_STRENGTH, glassStrength).putString(ThemeKeys.GLASS_SCHEME, glassScheme)
            .putFloat(ThemeKeys.MOTION_SCALE, motionScale)
            .putFloat(ThemeKeys.FONT_SCALE, fontScale).putString(ThemeKeys.FONT_FAMILY, fontChoice)
            .putBoolean(ThemeKeys.HIGH_CONTRAST, highContrast)
            .putString(ThemeKeys.BACKGROUND_URI, backgroundUri).putFloat(ThemeKeys.BACKGROUND_ALPHA, backgroundAlpha)
            .remove(ThemePacks.KEY).apply()
        activePackId = null
        scope.launch(Dispatchers.Default) { runCatching { WidgetRefresh.all(context) } }
        message = "主题已应用"
        activity?.recreate()
    }

    fun applyPack(pack: ThemePack) {
        style = pack.style
        source = pack.colorSource
        accent = pack.accent
        mode = pack.mode
        amoled = pack.amoled
        shape = pack.shape
        navStyle = pack.navStyle
        glassStrength = pack.glassStrength
        glassScheme = pack.glassScheme
        motionScale = pack.motionScale
        fontScale = pack.fontScale
        fontChoice = pack.fontFamily
        highContrast = pack.highContrast
        backgroundAlpha = pack.backgroundAlpha
        activePackId = pack.id
        ThemePacks.apply(context, pack)
        scope.launch(Dispatchers.Default) { runCatching { WidgetRefresh.all(context) } }
        message = "已应用主题套装「${pack.name}」"
        activity?.recreate()
    }

    fun saveCurrentProfile(applyAfter: Boolean = false) {
        runCatching { ThemeProfileStore.save(context, profileName) }
            .onSuccess {
                savedProfiles = ThemeProfileStore.list(context)
                profileName = ""
                if (applyAfter) applyTheme() else message = "主题方案已保存"
            }
            .onFailure { message = it.message ?: "保存失败" }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            QfTopAppBar(
                title = { Column { Text("主题工作室", fontWeight = FontWeight.Bold); Text("实时预览整套 UI 与自定义方案", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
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
                    StudioChoice("清朗风格", "google", style, Modifier.fillMaxWidth()) { style = "google" }
                }
            }
            if (style == "glass") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("全局毛玻璃方案", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "四种可切换的液态玻璃材质：选好后点右上角「应用」，立即改变全局卡片的模糊半径、通透度、噪点、高光与背景氛围；也可在一键主题套装或「我的主题方案」里保存自己的组合。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        QfGlassScheme.entries.chunked(2).forEach { rowSchemes ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                rowSchemes.forEach { scheme ->
                                    GlassSchemeChoice(
                                        scheme = scheme,
                                        selected = glassScheme == scheme.id,
                                        modifier = Modifier.weight(1f),
                                        onClick = { glassScheme = scheme.id }
                                    )
                                }
                                if (rowSchemes.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("一键主题套装", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(
                        if (packFilter == "全部") "${ThemePacks.all.size} 套" else "${filteredPacks.size} / ${ThemePacks.all.size} 套",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "风格、配色、深浅、导航、圆角与玻璃一次配齐，点卡片立即应用；应用后可继续在下方微调。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 4.dp),
                    ) {
                        items(packFilters, key = { it.first }) { (id, label) ->
                            MochiChip(
                                label = label,
                                selected = packFilter == id,
                                onClick = { packFilter = id },
                            )
                        }
                    }
                    if (filteredPacks.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    if (packFilter == "favorites") "还没有收藏的主题套装" else "没有符合条件的主题套装",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    if (packFilter == "favorites") "点套装卡片右上角的星标即可收藏，收藏只保存在本机。" else "换一个筛选条件，或在「全部」中浏览 12 套主题。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = { packFilter = "全部" }) { Text("查看全部套装") }
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(end = 4.dp),
                        ) {
                            items(filteredPacks, key = { it.id }) { pack ->
                                ThemePackCard(
                                    pack = pack,
                                    selected = activePackId == pack.id,
                                    onClick = { applyPack(pack) },
                                    favorite = favoritePackIds.contains(pack.id),
                                    onToggleFavorite = {
                                        val nowFavorite = ThemePackFavorites.toggle(context, pack.id)
                                        favoritePackIds = ThemePackFavorites.favorites(context)
                                        message = if (nowFavorite) "已收藏「${pack.name}」" else "已取消收藏「${pack.name}」"
                                    },
                                )
                            }
                        }
                    }
                }
            }
            item { Text("配色", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                ThemePalettePicker(
                    selectedId = accent,
                    presetSelected = source == "preset",
                    onSelect = { preset -> source = "preset"; accent = preset.id },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                QfFloatingLabelInput(
                    value = hex,
                    onValueChange = { hex = it },
                    label = "自定义 HEX",
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = Icons.Default.Palette,
                    errorText = if (parseHexColor(hex) == null) "输入有误" else null,
                    supportingText = "例如 #00A6B7；应用后自动生成整套主题色阶",
                    singleLine = true,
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
            item { Text("字体", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QfSegmentedTabs(
                        items = listOf("默认", "无衬线", "衬线", "等宽"),
                        selectedIndex = when (fontChoice) { "sans" -> 1; "serif" -> 2; "mono" -> 3; else -> 0 },
                        onSelected = { fontChoice = listOf("default", "sans", "serif", "mono")[it] }
                    )
                    Text("字体作用于标题与正文；卡片、图标和触控尺寸保持不变。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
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
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        WallpaperPreview(uri = backgroundUri, alpha = backgroundAlpha, modifier = Modifier.fillMaxWidth().height(136.dp))
                        Text(if (backgroundUri.isBlank()) "未设置自定义壁纸" else "已设置自定义壁纸", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { wallpaperPicker.launch(arrayOf("image/*")) }) { Text("选择壁纸") }
                            OutlinedButton(onClick = { backgroundUri = "" }) { Text("恢复默认") }
                        }
                        Text("透明度：${(backgroundAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        QfSlider(value = backgroundAlpha, onValueChange = { backgroundAlpha = it }, valueRange = 0f..0.75f)
                    }
                }
            }
            item { Text("高级外观", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingLine("AMOLED 纯黑", "仅深色模式使用纯黑背景", amoled) { amoled = it }
                    SettingLine("高对比度", "正文、次要文字和描边提高对比，适合弱视/强光环境", highContrast) { highContrast = it }
                    Text("字体缩放：${(fontScale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    QfSlider(
                        value = fontScale,
                        onValueChange = { fontScale = it.coerceIn(0.85f, 1.35f) },
                        valueRange = 0.85f..1.35f,
                        steps = 9
                    )
                    Text("只缩放字体，不改变卡片、图标和触控尺寸。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("圆角风格", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("standard" to "标准", "rounded" to "大圆角", "square" to "小圆角").forEach { (id, label) ->
                            MochiChip(
                                label = label,
                                selected = shape == id,
                                onClick = { shape = id },
                            )
                        }
                    }
                }
            }
            item { Text("高级动效与玻璃", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("液态玻璃强度：${(glassStrength * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                    QfSlider(value = glassStrength, onValueChange = { glassStrength = it }, valueRange = 0.6f..1.4f)
                    Text("动效速度：${when { motionScale < 0.85f -> "慢"; motionScale > 1.15f -> "快"; else -> "标准" }}", style = MaterialTheme.typography.labelLarge)
                    QfSlider(value = motionScale, onValueChange = { motionScale = it }, valueRange = 0.7f..1.3f)
                    Text("仅调整视觉层级和动画节奏，不改变功能行为。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Text("我的主题方案", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("把当前配色、字体、壁纸、圆角与动效保存成方案，最多保留 ${ThemeProfileStore.MAX_PROFILES} 个；同名保存会覆盖旧方案。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        QfFloatingLabelInput(
                            value = profileName,
                            onValueChange = { if (it.length <= 24) profileName = it },
                            label = "方案名称",
                            modifier = Modifier.fillMaxWidth(),
                            supportingText = "例如：夜间暖纸 · 最多 24 个字符",
                            singleLine = true,
                        )
                        QfSplitSaveButton(
                            label = "保存方案",
                            onSave = { saveCurrentProfile(false) },
                            enabled = profileName.isNotBlank(),
                            menuItems = listOf(
                                QfSplitMenuItem(
                                    label = "保存并立即应用",
                                    enabled = profileName.isNotBlank(),
                                    onClick = { saveCurrentProfile(true) },
                                )
                            ),
                            secondaryResultLabel = "已应用",
                        )
                        if (savedProfiles.isEmpty()) {
                            Text("还没有保存的方案。可先用下方主题文件导出备份。", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            savedProfiles.forEach { profile ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f)
                                ) {
                                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(profile.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            Text(ThemeProfileStore.summary(profile), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                        TextButton(onClick = {
                                            runCatching { ThemeProfileStore.apply(context, profile.id) }
                                                .onSuccess { applied ->
                                                    if (applied) {
                                                        message = "已应用「${profile.name}」"
                                                        scope.launch(Dispatchers.Default) { runCatching { WidgetRefresh.all(context) } }
                                                        activity?.recreate()
                                                    } else {
                                                        message = "方案不存在或已损坏"
                                                    }
                                                }
                                                .onFailure { message = "应用失败：${it.message}" }
                                        }) { Text("应用") }
                                        IconButton(onClick = { pendingDeleteProfile = profile }, modifier = Modifier.size(44.dp)) {
                                            Icon(Icons.Default.DeleteOutline, "删除方案 ${profile.name}", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Text("主题文件", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column {
                            Text(".qftheme 导入 / 导出", fontWeight = FontWeight.SemiBold)
                            Text("分享主色、字体、深浅色、玻璃、动画和导航配置；导入前会进行字段校验。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        // 连接式按钮组：两个动作共享中缝并随按下形变，替代并排的独立按钮。
                        ButtonGroup(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            OutlinedButton(
                                onClick = { importTheme.launch(arrayOf("application/json", "text/*")) },
                                modifier = Modifier.weight(1f),
                                shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.FileDownload, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("导入")
                            }
                            Button(
                                onClick = { exportTheme.launch("qingfeng-theme.qftheme") },
                                modifier = Modifier.weight(1f),
                                shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.FileUpload, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("导出")
                            }
                        }
                    }
                }
            }
            item { Text("组件预览", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            item {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(Modifier.size(46.dp), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) { Icon(Icons.Default.AutoAwesome, null, Modifier.padding(11.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                            Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("主题预览", fontWeight = FontWeight.Bold); Text("按钮、卡片、标签、状态", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
                            QfSwitch(checked = true, onCheckedChange = null)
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
                                glassScheme = QfGlassScheme.DEFAULT_ID
                                motionScale = 1f
                                fontScale = 1f
                                fontChoice = "default"
                                highContrast = false
                                backgroundUri = ""
                                backgroundAlpha = 0.55f
                            }) { Text("重置预览") }
                            MochiChip(
                                label = if (previewEnabled) "预览开启" else "预览关闭",
                                selected = false,
                                onClick = { previewEnabled = !previewEnabled },
                                leadingIcon = { Icon(if (previewEnabled) Icons.Default.Visibility else Icons.Default.VisibilityOff, null, Modifier.size(16.dp)) },
                            )
                        }
                        QfWavyProgress(
                            progress = { 0.72f },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        )
                    }
                }
            }
            item {
                Text("提示：液态玻璃是独立主题，切换后主页、工具页、弹窗、系统栏和桌面小组件都会跟随；实际背景模糊能力仍受 Android/厂商实现影响。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    pendingDeleteProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProfile = null },
            title = { Text("删除主题方案") },
            text = { Text("确定删除「${profile.name}」？此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    ThemeProfileStore.delete(context, profile.id)
                    savedProfiles = ThemeProfileStore.list(context)
                    pendingDeleteProfile = null
                    message = "已删除「${profile.name}」"
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteProfile = null }) { Text("取消") } }
        )
    }
}

@Composable
internal fun ThemePackCard(
    pack: ThemePack,
    selected: Boolean,
    onClick: () -> Unit,
    favorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(18.dp)
    // 浅色套装（晨雾玻璃/暖纸书卷等）必须用深色文字，深色套装用白色文字，避免白字压浅底看不清。
    val lightCard = Color(pack.previewBackground).luminance() > 0.5f
    val inkOnCard = if (lightCard) Color(0xFF1B1D20) else Color.White
    val selectedText = if (lightCard) inkOnCard.copy(alpha = 0.86f) else Color(pack.previewSecondary)
    Surface(
        onClick = onClick,
        modifier = Modifier.width(176.dp),
        shape = shape,
        color = Color(pack.previewBackground),
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f),
        ),
        shadowElevation = if (selected) 4.dp else 1.dp,
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(pack.previewPrimary), Color(pack.previewSecondary))
                            )
                        )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    pack.name,
                    color = inkOnCard.copy(alpha = 0.94f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onToggleFavorite != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable(onClick = onToggleFavorite),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(inkOnCard.copy(alpha = if (favorite) 0.14f else 0.06f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (favorite) "取消收藏 ${pack.name}" else "收藏 ${pack.name}",
                                tint = if (favorite) Color(0xFFFFC24A) else inkOnCard.copy(alpha = 0.62f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                pack.subtitle,
                color = inkOnCard.copy(alpha = 0.64f),
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(6.dp)).background(Color(pack.previewPrimary).copy(alpha = 0.85f)))
                Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(6.dp)).background(Color(pack.previewSecondary).copy(alpha = 0.65f)))
                Box(Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(6.dp)).background(inkOnCard.copy(alpha = 0.14f)))
            }
            if (selected) {
                Spacer(Modifier.height(5.dp))
                Text("当前套装", color = selectedText, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun WallpaperPreview(uri: String, alpha: Float, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val preview by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = if (uri.isBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                val parsed = Uri.parse(uri)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while (bounds.outWidth / sample > 720 || bounds.outHeight / sample > 720) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(parsed)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.20f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = preview
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "当前壁纸预览",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
                alpha = alpha.coerceIn(0.15f, 0.85f)
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Wallpaper, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (uri.isBlank()) "未选择壁纸 · 使用主题默认背景" else "正在生成壁纸预览",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GlassSchemeChoice(
    scheme: QfGlassScheme,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val dark = LocalThemeDark.current
    val spec = qfGlassSchemeSpec(scheme, dark)
    val canvas = Color(if (dark) spec.canvasDark else spec.canvasLight)
    val blobs = (if (dark) spec.blobsDark else spec.blobsLight).map { Color(it) }
    val b0 = blobs.getOrElse(0) { canvas }
    val b1 = blobs.getOrElse(1) { b0 }
    val b2 = blobs.getOrElse(2) { b0 }
    val previewShape = RoundedCornerShape(14.dp)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = canvas,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(previewShape)
                    .background(Brush.linearGradient(listOf(b0.copy(alpha = 0.88f), b1.copy(alpha = 0.72f), b2.copy(alpha = 0.82f))))
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(9.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = if (dark) 0.14f else 0.40f))
                        .border(1.dp, Color.White.copy(alpha = 0.58f), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        "模糊 ${spec.baseBlurDp.toInt()}dp",
                        fontSize = 9.sp,
                        color = if (dark) Color.White.copy(alpha = 0.88f) else Color(0xFF1C1C1E).copy(alpha = 0.78f),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
            Text(scheme.label, fontWeight = FontWeight.SemiBold)
            Text(scheme.subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            Text(
                if (selected) "当前方案" else "点击选择",
                fontSize = 10.sp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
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
        QfSwitch(checked = checked, onCheckedChange = onChange)
    }
}


@Preview(name = "主题工作室 · 清朗风格卡", widthDp = 390, heightDp = 1120, showBackground = true)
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
                StudioChoice("清朗风格", "google", "google", Modifier.fillMaxWidth()) {}
            }
        }
    }
}