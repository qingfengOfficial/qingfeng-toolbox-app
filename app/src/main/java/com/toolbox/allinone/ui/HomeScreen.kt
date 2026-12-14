package com.toolbox.allinone.ui

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppVersion
import com.toolbox.allinone.health.WaterIntakeStore
import com.toolbox.allinone.reader.ReaderReadingStatsStore
import com.toolbox.allinone.ui.animation.AnimatedItemVisibility
import com.toolbox.allinone.ui.screens.ToolItem
import com.toolbox.allinone.ui.screens.ToolLayoutStore
import com.toolbox.allinone.ui.screens.toolItems
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.theme.QfVoyagePalette
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.ToolAccentColor
import com.toolbox.allinone.ui.theme.qfClickable
import com.toolbox.allinone.ui.theme.qfMix
import com.toolbox.allinone.widget.WidgetRefresh
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val PREFS = "toolbox_prefs"
private const val FAVORITES_KEY = "favorite_tools"

/** 高质量工具按 route 选，避免工具改名后首页静默丢卡。 */
private val QUALITY_TOOL_ROUTES = listOf(
    QfRoutes.TOOL_HUB_READING,
    "tool_music",
    QfRoutes.VIDEO_TOOLKIT,
    QfRoutes.VIDEO_CENTER,
    "file_tools",
    QfRoutes.TOOL_HUB_TIME,
    QfRoutes.TOOL_HUB_DEVICE,
)

/**
 * iOS 首页只使用 Apple 系统色，不再混入清风品牌色或随机分类色。
 * Pair = (light, dark)，和 UIKit 的 systemBlue / systemGreen 等一一对应。
 */
private val IosSystemPalette = mapOf(
    "计算" to (Color(0xFF007AFF) to Color(0xFF0A84FF)),
    "文本" to (Color(0xFF5856D6) to Color(0xFF5E5CE6)),
    "文件" to (Color(0xFFFF9500) to Color(0xFFFF9F0A)),
    "阅读" to (Color(0xFF34C759) to Color(0xFF30D158)),
    "媒体" to (Color(0xFFFF2D55) to Color(0xFFFF375F)),
    "生活" to (Color(0xFF30B0C7) to Color(0xFF40C8E0)),
    "效率" to (Color(0xFF30B0C7) to Color(0xFF40C8E0)),
    "测量" to (Color(0xFF32ADE6) to Color(0xFF64D2FF)),
    "设计" to (Color(0xFFAF52DE) to Color(0xFFBF5AF2)),
    "系统" to (Color(0xFF8E8E93) to Color(0xFF8E8E93)),
    "数据" to (Color(0xFF00C7BE) to Color(0xFF63E6E2)),
    "安全" to (Color(0xFFFF3B30) to Color(0xFFFF453A)),
    "开发" to (Color(0xFFA2845E) to Color(0xFFAC8E68)),
    "常用" to (Color(0xFF007AFF) to Color(0xFF0A84FF)),
)

@Composable
private fun homeToolAccent(category: String): Color {
    if (LocalThemeStyle.current != ThemeStyle.IOS) return ToolAccentColor(category)
    val pair = IosSystemPalette[category] ?: IosSystemPalette.getValue("常用")
    return if (LocalThemeDark.current) pair.second else pair.first
}

/**
 * 首页信息层级：品牌概览 → 搜索 → 最近使用 → 快捷入口 → 分类 + 工具网格。
 * 刻意不再放「统计数字卡片 + 横幅卡片 + 多行工具列表」这三层重复装饰：
 * 数字并进顶部卡片，工具改成两列网格，一屏能看到更多入口。
 */
@OptIn(ExperimentalMaterial3Api::class)
/**
 * 首页四主题的轻量视觉规范：只定义形状/表面/边框/阴影/强调色角色，
 * 不碰数据与业务。四套主题共享同一套组件，但材质语言不同。
 */
private data class HomeThemeVisual(
    val style: ThemeStyle,
    val dark: Boolean,
    val largeShape: RoundedCornerShape,
    val cardShape: RoundedCornerShape,
    val controlShape: RoundedCornerShape,
    val chipShape: RoundedCornerShape,
    val surface: Color,
    val border: BorderStroke?,
    val elevation: Dp,
    val accent: Color,
)

@Composable
private fun homeThemeVisual(): HomeThemeVisual {
    val style = LocalThemeStyle.current
    val dark = LocalThemeDark.current
    val colors = MaterialTheme.colorScheme
    val glass = style == ThemeStyle.GLASS
    val google = style == ThemeStyle.GOOGLE
    val ios = style == ThemeStyle.IOS
    val voyage = style == ThemeStyle.VOYAGE
    return HomeThemeVisual(
        style = style,
        dark = dark,
        largeShape = when {
            glass -> RoundedCornerShape(26.dp)
            google -> RoundedCornerShape(20.dp)
            ios -> RoundedCornerShape(16.dp)
            voyage -> RoundedCornerShape(16.dp)
            else -> RoundedCornerShape(24.dp)
        },
        cardShape = when {
            glass -> RoundedCornerShape(20.dp)
            google -> RoundedCornerShape(16.dp)
            ios -> RoundedCornerShape(12.dp)
            voyage -> RoundedCornerShape(12.dp)
            else -> RoundedCornerShape(20.dp)
        },
        controlShape = when {
            glass -> RoundedCornerShape(14.dp)
            google -> RoundedCornerShape(12.dp)
            ios -> RoundedCornerShape(10.dp)
            voyage -> RoundedCornerShape(9.dp)
            else -> RoundedCornerShape(13.dp)
        },
        chipShape = when {
            glass -> RoundedCornerShape(14.dp)
            google -> RoundedCornerShape(99.dp)
            ios -> RoundedCornerShape(9.dp)
            voyage -> RoundedCornerShape(9.dp)
            else -> RoundedCornerShape(99.dp)
        },
        surface = when {
            glass -> colors.surface.copy(alpha = if (dark) 0.70f else 0.74f)
            google -> colors.surface
            ios -> colors.surface
            voyage -> QfVoyagePalette.card(dark)
            else -> colors.surface
        },
        border = when {
            glass -> BorderStroke(1.dp, Color.White.copy(alpha = if (dark) 0.20f else 0.52f))
            google -> BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.36f))
            ios -> BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.78f))
            voyage -> BorderStroke(1.dp, QfVoyagePalette.line(dark))
            else -> BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.42f))
        },
        elevation = when {
            glass -> 10.dp
            google -> 1.dp
            ios -> 0.dp
            voyage -> 0.dp
            else -> 0.dp
        },
        accent = when {
            voyage -> QfVoyagePalette.accent(dark)
            else -> colors.primary
        },
    )
}

@Composable
fun HomeScreen(navController: NavController) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("全部") }
    var favorites by remember { mutableStateOf(prefs.getStringSet(FAVORITES_KEY, emptySet())?.toSet() ?: emptySet()) }
    var showAnnouncement by remember {
        // 版本升级时展示一次；即使只追加公告、不修改应用版本号，也展示未读的最新公告一次。
        val latestNoticeId = AppVersion.ANNOUNCEMENTS.firstOrNull()?.id
        mutableStateOf(
            prefs.getInt(AppVersion.PREF_LAST_SEEN_ANNOUNCEMENT_CODE, 0) < AppVersion.CODE ||
                (latestNoticeId != null && !prefs.getBoolean(latestNoticeId, false))
        )
    }
    var recentRevision by remember { mutableIntStateOf(0) }
    var dailySteps by remember { mutableIntStateOf(prefs.getInt("step_count", 0)) }
    var waterCups by remember { mutableIntStateOf(0) }
    var waterGoal by remember { mutableIntStateOf(8) }
    var readingMinutes by remember { mutableIntStateOf(0) }
    // 工具布局改动后，首页的显示项、顺序和快捷入口都要跟着重算。
    var layoutRevision by remember { mutableIntStateOf(0) }
    var scrollToRecent by remember { mutableStateOf(false) }
    val homeListState = rememberLazyListState()
    LaunchedEffect(scrollToRecent, query) {
        if (scrollToRecent && query.isBlank()) {
            // 首页前三项固定为概览、今日状态、搜索；第 4 项是“最近使用”标题。
            homeListState.animateScrollToItem(3)
            scrollToRecent = false
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(prefs, lifecycleOwner) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "recent_tools_order" || key == "recent_operations") recentRevision++
            if (key == "tool_layout_order" || key == "tool_layout_hidden" ||
                key == "quick_tool_routes" || key == "favorite_tools"
            ) layoutRevision++
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            recentRevision++
            dailySteps = prefs.getInt("step_count", 0)
            val water = WaterIntakeStore.load(context)
            waterCups = water.cups
            waterGoal = water.goal
            readingMinutes = ReaderReadingStatsStore.todaySeconds(context) / 60
        }
    }

    // 首页只铺一级入口：生活工具的五个子页收进聚合卡，避免同一大类在网格里重复占五格。
    // 顺序与隐藏状态由「工具管理」决定，新工具自动排在末尾。
    val homeTools = remember(layoutRevision) { ToolLayoutStore.visible(context) }
    val categories = remember(layoutRevision) { listOf("全部", "收藏") + homeTools.map { it.category }.distinct() }
    val categoryCounts = remember(favorites, layoutRevision) {
        val counts = mutableMapOf<String, Int>()
        counts["全部"] = homeTools.size
        counts["收藏"] = homeTools.count { favorites.contains(it.route) }
        homeTools.groupBy { it.category }.forEach { (category, list) -> counts[category] = list.size }
        counts
    }
    val filtered = remember(query, favorites, selectedCategory, layoutRevision) {
        val q = query.trim()
        // 空查询时只铺一级入口；一旦开始搜索，连聚合卡里的二级页也一起命中，避免搜不到。
        val base = if (q.isBlank()) homeTools else toolItems
        var items = base.filter {
            it.name.contains(q, true) || it.description.contains(q, true) || it.category.contains(q, true)
        }
        items = when (selectedCategory) {
            "全部" -> items
            "收藏" -> items.filter { favorites.contains(it.route) }
            else -> items.filter { it.category == selectedCategory }
        }
        // 顺序完全跟「工具管理」走；收藏只用于「收藏」分类和星标，不再打乱用户排好的位置。
        items
    }
    val recentItems = remember(recentRevision, layoutRevision) { recentToolRoutes(context) }
        // 用全量 toolItems 解析：合并入口下的二级页（时钟、小说阅读…）也要能在「最近使用」里回到原页。
        .mapNotNull { route -> toolItems.firstOrNull { it.route == route } }
        .take(8)
    // 首页不再只铺一层同质小卡：把完成度最高、最常用的几项单独抬成「高质量工具」。
    val qualityTools = remember(layoutRevision) {
        QUALITY_TOOL_ROUTES.mapNotNull { route -> homeTools.firstOrNull { it.route == route } }
    }

    fun openTool(tool: ToolItem) {
        recordToolUsage(context, tool.route)
        recentRevision++
        when (tool.route) {
            "tool_music" -> navController.navigate(QfRoutes.MUSIC_LIBRARY) { launchSingleTop = true }
            "tool_reader" -> navController.navigate(QfRoutes.READER_HUB) { launchSingleTop = true }
            "tool_video" -> navController.navigate(QfRoutes.VIDEO_CENTER) { launchSingleTop = true }
            else -> navController.navigate(tool.route) { launchSingleTop = true }
        }
    }

    fun toggleFavorite(tool: ToolItem) {
        favorites = favorites.toMutableSet().apply { if (!add(tool.route)) remove(tool.route) }.toSet()
        prefs.edit().putStringSet(FAVORITES_KEY, favorites).apply()
        scope.launch { WidgetRefresh.all(context) }
    }

    // 首页 8 个快捷入口由用户在「快捷工具」里自己挑；没选过时用默认 8 个。
    val quickTools = remember(layoutRevision) { ToolLayoutStore.quickTools(context) }
    val homeVisual = homeThemeVisual()
    val searchShape = when (LocalThemeStyle.current) {
        ThemeStyle.GLASS -> RoundedCornerShape(22.dp)
        ThemeStyle.GOOGLE -> RoundedCornerShape(28.dp)
        ThemeStyle.IOS -> RoundedCornerShape(16.dp)
        ThemeStyle.VOYAGE -> RoundedCornerShape(14.dp)
        else -> RoundedCornerShape(18.dp)
    }
    val openGlobalSearch: () -> Unit = {
        navController.currentBackStackEntry?.savedStateHandle
            ?.set("global_search_initial_query", "")
        navController.navigate(Screen.GlobalSearch.route) { launchSingleTop = true }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = homeListState,
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HomeOverviewCard(
                    toolCount = homeTools.size,
                    favoriteCount = favorites.size,
                    recentCount = recentItems.size,
                    onAllTools = { query = ""; selectedCategory = "全部" },
                    onFavorites = { query = ""; selectedCategory = "收藏" },
                    onRecent = { query = ""; selectedCategory = "全部"; scrollToRecent = true },
                    onWeather = { navController.navigate(Screen.Weather.route) { launchSingleTop = true } },
                    onAnnouncement = { showAnnouncement = true },
                    onSettings = { navController.navigate(Screen.Settings.route) }
                )
            }
            item {
                HomeDailyPulse(
                    steps = dailySteps,
                    waterCups = waterCups,
                    waterGoal = waterGoal,
                    readingMinutes = readingMinutes,
                    onSteps = { navController.navigate(QfRoutes.TOOL_HEALTH) { launchSingleTop = true } },
                    onWater = { navController.navigate(QfRoutes.TOOL_HEALTH) { launchSingleTop = true } },
                    onReading = { navController.navigate(QfRoutes.READER_HUB) { launchSingleTop = true } },
                )
            }
            item {
                if (LocalThemeStyle.current == ThemeStyle.IOS) {
                    IosHomeSearchBar(
                        query = query,
                        onValueChange = { query = it },
                        onClear = { query = "" },
                        onSearchAll = openGlobalSearch,
                    )
                } else {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = searchShape,
                        placeholder = { Text("搜索工具、功能或分类") },
                        leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp)) },
                        trailingIcon = {
                            if (query.isNotBlank()) {
                                IconButton(onClick = { query = "" }) { Icon(Icons.Default.SearchOff, "清除") }
                            } else {
                                IconButton(onClick = openGlobalSearch) {
                                    Icon(Icons.Default.ManageSearch, "搜索全部内容")
                                }
                            }
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = homeVisual.surface,
                            unfocusedContainerColor = homeVisual.surface,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        )
                    )
                }
            }
            if (query.isBlank()) {
                item {
                    HomeSectionLabel(
                        "最近使用",
                        if (recentItems.isEmpty()) "打开工具后会自动记录" else "继续上一次的工作"
                    )
                }
                item {
                    if (recentItems.isEmpty()) {
                        RecentEmptyCard(
                            onBrowse = {
                                navController.navigate(Screen.Tools.route) { launchSingleTop = true }
                            }
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recentItems.forEach { tool ->
                                RecentCard(tool) { openTool(tool) }
                            }
                        }
                    }
                }
            }
            if (quickTools.isNotEmpty()) {
                item {
                    QfSectionHeader(
                        title = "快捷入口",
                        subtitle = "不用搜索，直接进",
                        action = {
                            TextButton(
                                onClick = {
                                    navController.navigate(QfRoutes.QUICK_TOOLS) { launchSingleTop = true }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("编辑", style = MaterialTheme.typography.labelMedium) }
                        }
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        quickTools.chunked(4).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { tool ->
                                    QuickEntryCell(tool, Modifier.weight(1f)) { openTool(tool) }
                                }
                                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            if (query.isBlank() && selectedCategory == "全部" && qualityTools.isNotEmpty()) {
                item {
                    HomeSectionLabel("高质量工具", "精选 ${qualityTools.size} 项 · 完成度更高，直接进")
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        qualityTools.forEach { tool ->
                            QualityToolCard(tool) { openTool(tool) }
                        }
                    }
                }
            }
            item {
                HomeSectionLabel(
                    if (query.isBlank() && selectedCategory == "全部") "全部工具" else "筛选结果",
                    if (query.isBlank() && selectedCategory == "全部") "共 ${homeTools.size} 项 · 支持 Android 10 及以上"
                    else "筛出 ${filtered.size} 项 · 共 ${homeTools.size} 项"
                )
            }
            item {
                val iosChips = LocalThemeStyle.current == ThemeStyle.IOS
                if (iosChips) {
                    // iOS 分段控件：一条灰色轨道 + 白色选中滑块，而不是一排独立胶囊。
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            categories.forEach { category ->
                                CategoryChip(
                                    label = category,
                                    count = categoryCounts[category] ?: 0,
                                    selected = category == selectedCategory,
                                    onClick = { selectedCategory = category }
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { category ->
                            CategoryChip(
                                label = category,
                                count = categoryCounts[category] ?: 0,
                                selected = category == selectedCategory,
                                onClick = { selectedCategory = category }
                            )
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = homeVisual.cardShape,
                        color = homeVisual.surface,
                        border = homeVisual.border
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.SearchOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("没有找到匹配的功能", fontWeight = FontWeight.SemiBold)
                            Text(
                                "换个关键词，或切回「全部」分类看看",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (query.isNotBlank()) {
                                    TextButton(onClick = { query = "" }) { Text("清除搜索") }
                                }
                                if (selectedCategory != "全部") {
                                    TextButton(onClick = { selectedCategory = "全部" }) { Text("切回全部") }
                                }
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(filtered.chunked(2), key = { _, row -> row.first().route }) { index, row ->
                    AnimatedItemVisibility(index) {
                        Row(
                            Modifier.fillMaxWidth().animateItem(
                                fadeInSpec = tween(240, easing = FastOutSlowInEasing),
                                fadeOutSpec = tween(130, easing = FastOutSlowInEasing),
                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            row.forEach { tool ->
                                ToolGridCard(
                                    tool = tool,
                                    favorite = favorites.contains(tool.route),
                                    modifier = Modifier.weight(1f),
                                    onClick = { openTool(tool) },
                                    onToggleFavorite = { toggleFavorite(tool) }
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                Text(
                    "本地优先 · 数据留在本机 · v${com.toolbox.allinone.BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            }
        }
    }

    if (showAnnouncement) {
        AnnouncementSheet(
            prefs = prefs,
            onDismiss = {
                AppVersion.markLatestAnnouncementSeen(prefs)
                showAnnouncement = false
            },
        )
    }
}

@Composable
private fun IosHomeSearchBar(
    query: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearchAll: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = query,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus(); onSearchAll() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surfaceVariant.copy(alpha = 0.82f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    "搜索",
                                    fontSize = 15.sp,
                                    color = colors.onSurfaceVariant.copy(alpha = 0.72f),
                                )
                            }
                            innerTextField()
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                Modifier.size(32.dp).clip(CircleShape).qfClickable(onClear),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier.size(18.dp).clip(CircleShape)
                                        .background(colors.onSurfaceVariant.copy(alpha = 0.20f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "清除",
                                        modifier = Modifier.size(12.dp),
                                        tint = colors.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
                if (focused) {
                    Text(
                        "取消",
                        color = colors.primary,
                        fontSize = 15.sp,
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .qfClickable {
                                onClear()
                                focusManager.clearFocus()
                            }
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }
            }
        },
    )
}

@Composable
private fun HomeDailyPulse(
    steps: Int,
    waterCups: Int,
    waterGoal: Int,
    readingMinutes: Int,
    onSteps: () -> Unit,
    onWater: () -> Unit,
    onReading: () -> Unit,
) {
    val visual = homeThemeVisual()
    Surface(
        shape = visual.cardShape,
        color = visual.surface,
        border = visual.border,
        shadowElevation = visual.elevation,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("今日状态", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("本机记录", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DailyPulseCell(
                    value = compactStepText(steps),
                    label = "今日步数",
                    icon = Icons.Default.DirectionsWalk,
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onSteps,
                    modifier = Modifier.weight(1f),
                )
                DailyPulseDivider()
                DailyPulseCell(
                    value = "$waterCups/$waterGoal",
                    label = "饮水杯数",
                    icon = Icons.Default.WaterDrop,
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = onWater,
                    modifier = Modifier.weight(1f),
                )
                DailyPulseDivider()
                DailyPulseCell(
                    value = "$readingMinutes",
                    label = "阅读分钟",
                    icon = Icons.Default.MenuBook,
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = onReading,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun DailyPulseCell(
    value: String,
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.qfClickable(onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Surface(shape = CircleShape, color = tint.copy(alpha = 0.11f)) {
            Box(Modifier.size(29.dp), contentAlignment = Alignment.Center) {
                Icon(icon, null, modifier = Modifier.size(16.dp), tint = tint)
            }
        }
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f), maxLines = 1)
    }
}

@Composable
private fun DailyPulseDivider() {
    Box(
        Modifier.width(1.dp).height(38.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    )
}

private fun compactStepText(steps: Int): String = when {
    steps >= 10_000 -> "%.1f万".format(steps / 10_000f)
    else -> steps.coerceAtLeast(0).toString()
}

@Composable
private fun IosHomeOverview(
    greeting: String,
    dateText: String,
    city: String,
    temp: Int,
    toolCount: Int,
    favoriteCount: Int,
    recentCount: Int,
    onAllTools: () -> Unit,
    onFavorites: () -> Unit,
    onRecent: () -> Unit,
    onWeather: () -> Unit,
    onAnnouncement: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val detail = buildString {
        append(dateText)
        if (city.isNotBlank()) append(" · ").append(city)
        if (temp != Int.MIN_VALUE) append(" · ").append(temp).append("°")
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    greeting,
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.7).sp,
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    detail,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.qfClickable(onWeather),
                    shape = RoundedCornerShape(50),
                    color = colors.surfaceVariant.copy(alpha = 0.78f),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.Cloud, contentDescription = "天气", modifier = Modifier.size(15.dp), tint = colors.primary)
                        Text(
                            if (temp == Int.MIN_VALUE) "天气" else "${temp}°",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                        )
                    }
                }
                IconButton(onClick = onAnnouncement, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Default.Campaign,
                        contentDescription = "公告",
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onSettings, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "设置",
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.surface,
            border = BorderStroke(0.5.dp, colors.outlineVariant.copy(alpha = 0.9f)),
        ) {
            Row(
                Modifier.fillMaxWidth().height(86.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IosStatCell(toolCount.toString(), "工具", onAllTools, Modifier.weight(1f))
                IosStatDivider()
                IosStatCell(favoriteCount.toString(), "收藏", onFavorites, Modifier.weight(1f))
                IosStatDivider()
                IosStatCell(recentCount.toString(), "最近", onRecent, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun IosStatCell(value: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.qfClickable(onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(value, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text(label, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun IosStatDivider() {
    Box(Modifier.width(0.5.dp).height(34.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)))
}

@Composable
private fun HomeOverviewCard(
    toolCount: Int,
    favoriteCount: Int,
    recentCount: Int,
    onAllTools: () -> Unit,
    onFavorites: () -> Unit,
    onRecent: () -> Unit,
    onWeather: () -> Unit,
    onAnnouncement: () -> Unit,
    onSettings: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("weather_preferences", Context.MODE_PRIVATE) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            nowMillis = current
            delay((60_000L - current % 60_000L).coerceIn(1_000L, 60_000L))
        }
    }
    val now = remember(nowMillis) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
    val hour = now.get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 5 -> "夜深了"
        hour < 11 -> "早上好"
        hour < 14 -> "中午好"
        hour < 18 -> "下午好"
        else -> "晚上好"
    }
    val dateText = remember(nowMillis) { SimpleDateFormat("M月d日 EEEE", Locale.CHINA).format(Date(nowMillis)) }
    val city = prefs.getString("city_name", "") ?: ""
    val temp = prefs.getInt("current_temp", Int.MIN_VALUE)

    val style = LocalThemeStyle.current
    val dark = LocalThemeDark.current
    val glass = style == ThemeStyle.GLASS
    val google = style == ThemeStyle.GOOGLE
    val ios = style == ThemeStyle.IOS
    val voyage = style == ThemeStyle.VOYAGE
    if (ios) {
        // iOS 首页不是 Android 的渐变 Hero 卡：大标题 + 分组统计白卡，
        // 标题/日期承担层级，卡片只做内容分组。
        IosHomeOverview(
            greeting = greeting,
            dateText = dateText,
            city = city,
            temp = temp,
            toolCount = toolCount,
            favoriteCount = favoriteCount,
            recentCount = recentCount,
            onAllTools = onAllTools,
            onFavorites = onFavorites,
            onRecent = onRecent,
            onWeather = onWeather,
            onAnnouncement = onAnnouncement,
            onSettings = onSettings,
        )
        return
    }
    val heroShape = when {
        glass -> RoundedCornerShape(28.dp)
        google -> RoundedCornerShape(28.dp)
        ios -> RoundedCornerShape(24.dp)
        voyage -> RoundedCornerShape(18.dp)
        else -> RoundedCornerShape(26.dp)
    }
    val start = MaterialTheme.colorScheme.primary
    val end = qfMix(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, 0.42f)
    val heroBrush = when {
        glass -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surface.copy(alpha = if (dark) 0.56f else 0.80f),
                MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.22f else 0.15f),
                MaterialTheme.colorScheme.surface.copy(alpha = if (dark) 0.42f else 0.64f),
            )
        )
        google -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.primaryContainer,
            )
        )
        ios -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.20f else 0.13f),
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.surface,
            )
        )
        voyage -> Brush.linearGradient(
            listOf(QfVoyagePalette.raised(dark), QfVoyagePalette.card(dark))
        )
        else -> Brush.linearGradient(listOf(start, end))
    }
    val heroContent = when {
        glass || ios -> MaterialTheme.colorScheme.onSurface
        google -> MaterialTheme.colorScheme.onPrimaryContainer
        voyage -> QfVoyagePalette.ink(dark)
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val heroMuted = if (voyage) QfVoyagePalette.muted(dark) else heroContent.copy(alpha = 0.82f)
    val heroKickerColor = if (voyage) QfVoyagePalette.accent(dark) else heroMuted
    val heroChipBackground = when {
        glass -> Color.White.copy(alpha = if (dark) 0.16f else 0.48f)
        google -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        ios -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        voyage -> QfVoyagePalette.accent(dark).copy(alpha = 0.12f)
        else -> Color.White.copy(alpha = 0.18f)
    }
    val heroChipContent = if (voyage) QfVoyagePalette.accent(dark) else heroContent
    val heroBorder = when {
        glass -> BorderStroke(1.dp, Color.White.copy(alpha = if (dark) 0.18f else 0.58f))
        google -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
        ios -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        voyage -> BorderStroke(1.dp, QfVoyagePalette.line(dark))
        else -> null
    }
    val heroElevation = when {
        glass -> 18.dp
        google -> 2.dp
        ios -> 6.dp
        voyage -> 2.dp
        else -> 0.dp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = heroElevation, shape = heroShape, clip = false)
            .clip(heroShape)
            .background(brush = heroBrush)
            .then(if (heroBorder != null) Modifier.border(heroBorder, heroShape) else Modifier)
    ) {
        // 顶部高光：玻璃最强，iOS 克制，暖纸像纸面受光，原生保留品牌卡的高光。
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(
                                alpha = when {
                                    glass -> if (dark) 0.14f else 0.28f
                                    ios -> 0.12f
                                    voyage -> if (dark) 0.05f else 0.28f
                                    else -> 0.16f
                                }
                            ),
                            Color.Transparent,
                        )
                    )
                )
        )
        if (glass) {
            // 斜向棱镜高光：让玻璃卡的面不是均质半透明。
            Box(
                Modifier.matchParentSize().background(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.White.copy(alpha = 0.04f))
                    )
                )
            )
        }
        if (voyage) {
            // 暖纸：右上一团极淡陶土光，像纸张边缘被台灯照亮。
            Box(
                Modifier.matchParentSize().background(
                    Brush.radialGradient(
                        colors = listOf(QfVoyagePalette.accent(dark).copy(alpha = 0.12f), Color.Transparent),
                        radius = 520f,
                    )
                )
            )
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        "清风工具箱 · 本地优先",
                        style = MaterialTheme.typography.labelSmall,
                        color = heroKickerColor
                    )
                    Text(
                        greeting,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = heroContent
                    )
                    Text(
                        dateText,
                        style = MaterialTheme.typography.bodySmall,
                        color = heroMuted
                    )
                }
                Surface(
                    modifier = Modifier.qfClickable(onWeather),
                    shape = CircleShape,
                    color = heroChipBackground
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Cloud, null, Modifier.size(14.dp), tint = heroChipContent)
                        Text(
                            when {
                                temp != Int.MIN_VALUE -> "$temp°"
                                city.isNotBlank() -> city
                                else -> "天气"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = heroChipContent,
                            maxLines = 1
                        )
                    }
                }
                IconButton(onClick = onAnnouncement, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Campaign, "公告", Modifier.size(19.dp), tint = heroContent.copy(alpha = 0.9f))
                }
                IconButton(onClick = onSettings, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Settings, "设置", Modifier.size(19.dp), tint = heroContent.copy(alpha = 0.9f))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroStat("全部工具", toolCount.toString(), Modifier.weight(1f), onAllTools, heroContent)
                HeroDivider(heroContent.copy(alpha = 0.22f))
                HeroStat("我的收藏", favoriteCount.toString(), Modifier.weight(1f), onFavorites, heroContent)
                HeroDivider(heroContent.copy(alpha = 0.22f))
                HeroStat("最近使用", recentCount.toString(), Modifier.weight(1f), onRecent, heroContent)
            }
        }
    }
}

@Composable
private fun HeroStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val motionEnabled = LocalMotionEnabled.current
    Column(
        modifier = modifier.qfClickable(onClick).padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                if (!motionEnabled) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    (fadeIn(tween(260, easing = FastOutSlowInEasing)) + slideInVertically(initialOffsetY = { it / 2 }, animationSpec = tween(260, easing = FastOutSlowInEasing))) togetherWith
                        (fadeOut(tween(120)) + slideOutVertically(targetOffsetY = { -it / 2 }, animationSpec = tween(120)))
                }
            },
            label = "heroStatValue",
        ) { text ->
            Text(
                text,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = 0.78f)
        )
    }
}

@Composable
private fun HeroDivider(color: Color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)) {
    Box(
        Modifier
            .padding(horizontal = 10.dp)
            .width(1.dp)
            .height(26.dp)
            .background(color)
    )
}

@Composable
private fun HomeSectionLabel(title: String, subtitle: String) {
    val visual = homeThemeVisual()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                title,
                style = if (visual.style == ThemeStyle.IOS) {
                    MaterialTheme.typography.titleLarge
                } else {
                    MaterialTheme.typography.titleMedium
                },
                fontWeight = FontWeight.Bold,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        if (visual.style == ThemeStyle.VOYAGE) {
            // 暖纸：用一条短陶土细线代替大色块，作为章节落款。
            Box(Modifier.width(30.dp).height(1.dp).background(visual.accent.copy(alpha = 0.62f)))
        }
    }
}

@Composable
private fun QualityToolCard(tool: ToolItem, onClick: () -> Unit) {
    val accent = homeToolAccent(tool.category)
    val visual = homeThemeVisual()
    val ios = visual.style == ThemeStyle.IOS
    // iOS 的彩色图标承担识别，动作文字统一用系统蓝，避免橙色/黄色小字对比度不足。
    val actionColor = if (ios) MaterialTheme.colorScheme.primary else accent
    val shape = visual.largeShape
    val fill = when (visual.style) {
        ThemeStyle.GLASS -> Brush.linearGradient(
            listOf(accent.copy(alpha = 0.20f), visual.surface, visual.surface.copy(alpha = 0.78f))
        )
        ThemeStyle.IOS -> Brush.linearGradient(
            listOf(visual.surface, visual.surface)
        )
        ThemeStyle.GOOGLE -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.surfaceContainerHigh, visual.surface)
        )
        ThemeStyle.VOYAGE -> Brush.linearGradient(
            listOf(accent.copy(alpha = 0.10f), QfVoyagePalette.raised(visual.dark), visual.surface)
        )
        else -> Brush.linearGradient(
            listOf(accent.copy(alpha = 0.26f), MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface)
        )
    }
    val border = when (visual.style) {
        ThemeStyle.GLASS -> BorderStroke(1.dp, Color.White.copy(alpha = 0.44f))
        ThemeStyle.IOS -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f))
        ThemeStyle.GOOGLE -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f))
        ThemeStyle.VOYAGE -> BorderStroke(1.dp, QfVoyagePalette.line(visual.dark))
        else -> BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    }
    Surface(
        modifier = Modifier.width(238.dp).height(156.dp),
        shape = shape,
        color = Color.Transparent,
        border = border,
        shadowElevation = visual.elevation,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(fill, shape)
                .qfClickable(onClick)
                .padding(14.dp)
        ) {
            // iOS 分组卡片不放 116dp 巨型水印图标：那会让白卡重新变成 Android 的装饰卡。
            if (visual.style != ThemeStyle.IOS) {
                Icon(
                    tool.icon,
                    null,
                    modifier = Modifier
                        .size(116.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 26.dp, y = (-20).dp),
                    tint = accent.copy(alpha = 0.10f)
                )
            }
            Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = visual.controlShape,
                        color = if (ios) accent else accent.copy(alpha = if (visual.style == ThemeStyle.GLASS) 0.20f else 0.16f),
                        border = if (visual.style == ThemeStyle.GLASS) BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)) else null,
                    ) {
                        Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                tool.icon,
                                null,
                                Modifier.size(21.dp),
                                tint = if (ios) Color.White else accent,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            // 3dp 表面色外圈把角标和背后的 116dp 大图标隔开，
                            // 避免计算器的白色按键从胶囊边缘露出来。
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(50))
                            .padding(3.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            // 角标必须实底：之前用半透明 accent 叠在 116dp 大图标上，
                            // 计算器的白色按键会从角标里透出来，看起来像被裁了一半。
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                "精选",
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = actionColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    tool.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    tool.description.ifBlank { tool.category },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp).background(accent, CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text(tool.category, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text("进入 →", style = MaterialTheme.typography.labelSmall, color = actionColor, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun RecentCard(tool: ToolItem, onClick: () -> Unit) {
    val accent = homeToolAccent(tool.category)
    val visual = homeThemeVisual()
    val ios = visual.style == ThemeStyle.IOS
    Surface(
        modifier = Modifier.width(140.dp).qfClickable(onClick),
        shape = visual.cardShape,
        color = visual.surface,
        border = visual.border,
        shadowElevation = visual.elevation,
    ) {
        Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = visual.controlShape, color = if (ios) accent else accent.copy(alpha = 0.13f)) {
                    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            tool.icon,
                            null,
                            Modifier.size(15.dp),
                            tint = if (ios) Color.White else accent,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    tool.category,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
            Text(
                tool.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                tool.description.ifBlank { tool.category },
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentEmptyCard(onBrowse: () -> Unit) {
    val visual = homeThemeVisual()
    Surface(
        modifier = Modifier.fillMaxWidth().qfClickable(onBrowse),
        shape = visual.cardShape,
        color = visual.surface,
        border = visual.border,
        shadowElevation = visual.elevation,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            ) {
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "还没有最近使用",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "打开任意工具后，这里会自动记住",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = "去全部工具",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun QuickEntryCell(tool: ToolItem, modifier: Modifier, onClick: () -> Unit) {
    // 快捷入口按所属分类着色，和下方网格的色标对得上，不再八个一模一样的主题色方块。
    val accent = homeToolAccent(tool.category)
    val visual = homeThemeVisual()
    val ios = visual.style == ThemeStyle.IOS
    Column(
        modifier = modifier.qfClickable(onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Surface(
            modifier = Modifier.size(52.dp),
            shape = visual.controlShape,
            color = when {
                ios -> accent
                visual.style == ThemeStyle.GLASS -> accent.copy(alpha = 0.18f)
                visual.style == ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.surfaceContainerHigh
                else -> accent.copy(alpha = 0.13f)
            },
            border = if (ios) null else BorderStroke(
                1.dp,
                when {
                    visual.style == ThemeStyle.GLASS -> Color.White.copy(alpha = 0.34f)
                    visual.style == ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
                    else -> accent.copy(alpha = 0.20f)
                }
            ),
            shadowElevation = if (visual.style == ThemeStyle.GLASS) 4.dp else 0.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    tool.icon,
                    null,
                    Modifier.size(23.dp),
                    tint = if (ios) Color.White else accent,
                )
            }
        }
        Text(
            tool.name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun CategoryChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val motionEnabled = LocalMotionEnabled.current
    val visual = homeThemeVisual()
    val selectedBackground = when (visual.style) {
        ThemeStyle.GLASS -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.primary
        // iOS 分段控件：选中项是白底滑块，不是蓝色实心胶囊。
        ThemeStyle.IOS -> MaterialTheme.colorScheme.surface
        ThemeStyle.VOYAGE -> visual.accent.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.primary
    }
    val unselectedBackground = when (visual.style) {
        ThemeStyle.GLASS -> MaterialTheme.colorScheme.surface.copy(alpha = 0.42f)
        ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.surfaceContainerHigh
        ThemeStyle.IOS -> Color.Transparent
        ThemeStyle.VOYAGE -> QfVoyagePalette.raised(visual.dark)
        else -> MaterialTheme.colorScheme.surface
    }
    val selectedContent = when (visual.style) {
        ThemeStyle.GLASS -> MaterialTheme.colorScheme.primary
        ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.onPrimary
        // iOS 分段控件靠白色滑块和字重区分选中，文字保持系统标签色。
        ThemeStyle.IOS -> MaterialTheme.colorScheme.onSurface
        ThemeStyle.VOYAGE -> if (visual.dark) QfVoyagePalette.ClayLight else QfVoyagePalette.ClayDeep
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val unselectedContent = if (visual.style == ThemeStyle.VOYAGE) {
        QfVoyagePalette.muted(visual.dark)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val selectedBorder = when (visual.style) {
        ThemeStyle.GLASS -> Color.White.copy(alpha = 0.58f)
        ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.primary
        ThemeStyle.IOS -> Color.Transparent
        ThemeStyle.VOYAGE -> visual.accent.copy(alpha = 0.46f)
        else -> MaterialTheme.colorScheme.primary
    }
    val unselectedBorder = when (visual.style) {
        ThemeStyle.GLASS -> Color.White.copy(alpha = 0.30f)
        ThemeStyle.GOOGLE -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ThemeStyle.IOS -> Color.Transparent
        ThemeStyle.VOYAGE -> QfVoyagePalette.line(visual.dark)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }
    val backgroundColor by animateColorAsState(
        targetValue = if (selected) selectedBackground else unselectedBackground,
        animationSpec = if (motionEnabled) tween(220, easing = FastOutSlowInEasing) else tween(0),
        label = "categoryChipBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) selectedContent else unselectedContent,
        animationSpec = if (motionEnabled) tween(220, easing = FastOutSlowInEasing) else tween(0),
        label = "categoryChipContent",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) selectedBorder else unselectedBorder,
        animationSpec = if (motionEnabled) tween(220, easing = FastOutSlowInEasing) else tween(0),
        label = "categoryChipBorder",
    )
    val chipScale by animateFloatAsState(
        targetValue = if (selected && motionEnabled) 1.015f else 1f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "categoryChipScale",
    )
    Surface(
        modifier = Modifier.graphicsLayer { scaleX = chipScale; scaleY = chipScale }.qfClickable(onClick),
        shape = visual.chipShape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (visual.style == ThemeStyle.IOS && selected) 1.dp else 0.dp,
    ) {
        Row(
            Modifier.padding(
                horizontal = if (visual.style == ThemeStyle.IOS) 12.dp else 13.dp,
                vertical = if (visual.style == ThemeStyle.IOS) 6.dp else 7.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1
            )
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun ToolGridCard(
    tool: ToolItem,
    favorite: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val accent = homeToolAccent(tool.category)
    val visual = homeThemeVisual()
    val ios = visual.style == ThemeStyle.IOS
    val actionColor = if (ios) MaterialTheme.colorScheme.primary else accent
    Surface(
        modifier = modifier.heightIn(min = 124.dp),
        shape = visual.cardShape,
        color = visual.surface,
        border = visual.border,
        shadowElevation = visual.elevation,
    ) {
        Column(Modifier.fillMaxWidth().qfClickable(onClick).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = visual.controlShape, color = if (ios) accent else accent.copy(alpha = 0.13f)) {
                    Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            tool.icon,
                            null,
                            Modifier.size(20.dp),
                            tint = if (ios) Color.White else accent,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                // 收藏是高频小动作，图标仍 17dp，点击区放大到 44dp，接近最小触控规范。
                Box(
                    Modifier.size(44.dp).qfClickable(onToggleFavorite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (favorite) "取消收藏" else "收藏",
                        tint = if (favorite) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            Text(
                tool.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                tool.description.ifBlank { tool.category },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).background(accent, CircleShape))
                Spacer(Modifier.width(5.dp))
                Text(
                    tool.category,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
                Spacer(Modifier.weight(1f))
                if (tool.badge != null) {
                    Surface(shape = RoundedCornerShape(6.dp), color = accent.copy(alpha = 0.12f)) {
                        Text(
                            tool.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = actionColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}


@Preview(name = "首页 Google · Hero/工具卡", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
internal fun GoogleHomeComponentsPreview() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HomeOverviewCard(
                    toolCount = 24,
                    favoriteCount = 6,
                    recentCount = 8,
                    onAllTools = {},
                    onFavorites = {},
                    onRecent = {},
                    onWeather = {},
                    onAnnouncement = {},
                    onSettings = {}
                )
                QualityToolCard(
                    ToolItem(
                        name = "计算器",
                        icon = Icons.Default.Calculate,
                        route = "tool_calc",
                        description = "普通与科学计算、历史记录",
                        category = "计算",
                        badge = "成熟"
                    ),
                    onClick = {}
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryChip("全部", 24, true) {}
                    CategoryChip("计算", 4, false) {}
                    CategoryChip("文件", 6, false) {}
                }
            }
        }
    }
}

@Preview(name = "首页 Google · 完整首页", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
internal fun GoogleHomeFullPreview() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GOOGLE) {
        HomeFullPreviewContent()
    }
}

@Preview(name = "首页 iOS · 完整首页", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
internal fun IosHomeFullPreview() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.IOS) {
        HomeFullPreviewContent()
    }
}

@Preview(name = "首页 iOS · 深色", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
internal fun IosHomeDarkPreview() {
    ToolboxTheme(darkTheme = true, dynamicColor = false, styleOverride = ThemeStyle.IOS) {
        HomeFullPreviewContent()
    }
}

@Preview(name = "首页 iOS · 最近空态", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
internal fun IosHomeEmptyPreview() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.IOS) {
        HomeFullPreviewContent(showRecent = false)
    }
}

@Composable
private fun HomeFullPreviewContent(showRecent: Boolean = true) {
        var previewQuery by remember { mutableStateOf("") }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HomeOverviewCard(
                        toolCount = 24,
                        favoriteCount = 6,
                        recentCount = if (showRecent) 8 else 0,
                        onAllTools = {},
                        onFavorites = {},
                        onRecent = {},
                        onWeather = {},
                        onAnnouncement = {},
                        onSettings = {}
                    )
                    HomeDailyPulse(
                        steps = 6420,
                        waterCups = 5,
                        waterGoal = 8,
                        readingMinutes = 36,
                        onSteps = {},
                        onWater = {},
                        onReading = {}
                    )
                    if (LocalThemeStyle.current == ThemeStyle.IOS) {
                        IosHomeSearchBar(
                            query = previewQuery,
                            onValueChange = { previewQuery = it },
                            onClear = { previewQuery = "" },
                            onSearchAll = {},
                        )
                    }
                    HomeSectionLabel("高质量工具", "精选 7 项 · 完成度更高，直接进")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QualityToolCard(
                            ToolItem(
                                name = "阅读中心",
                                icon = Icons.Default.MenuBook,
                                route = QfRoutes.TOOL_HUB_READING,
                                description = "小说阅读、书架与换源",
                                category = "阅读",
                                badge = "合并"
                            ),
                            onClick = {}
                        )
                        QualityToolCard(
                            ToolItem(
                                name = "音乐播放器",
                                icon = Icons.Default.Headphones,
                                route = "tool_music",
                                description = "本地音乐、播放模式与定时",
                                category = "媒体",
                                badge = "新"
                            ),
                            onClick = {}
                        )
                        QualityToolCard(
                            ToolItem(
                                name = "视频处理",
                                icon = Icons.Default.ContentCut,
                                route = QfRoutes.VIDEO_TOOLKIT,
                                description = "压缩、裁剪、抽帧与 GIF",
                                category = "媒体",
                                badge = "新"
                            ),
                            onClick = {}
                        )
                        QualityToolCard(
                            ToolItem(
                                name = "视频播放器",
                                icon = Icons.Default.Movie,
                                route = QfRoutes.VIDEO_CENTER,
                                description = "本地片库、在线影视与 IPTV",
                                category = "媒体",
                                badge = "新"
                            ),
                            onClick = {}
                        )
                        QualityToolCard(
                            ToolItem(
                                name = "文件与文档",
                                icon = Icons.Default.FolderOpen,
                                route = "file_tools",
                                description = "浏览、预览、转换与清理",
                                category = "文件",
                                badge = "核心"
                            ),
                            onClick = {}
                        )
                        QualityToolCard(
                            ToolItem(
                                name = "时间与专注",
                                icon = Icons.Default.Schedule,
                                route = QfRoutes.TOOL_HUB_TIME,
                                description = "时钟、番茄钟、待办与倒数日",
                                category = "生活",
                                badge = "合并"
                            ),
                            onClick = {}
                        )
                        QualityToolCard(
                            ToolItem(
                                name = "设备与应用",
                                icon = Icons.Default.PhoneAndroid,
                                route = QfRoutes.TOOL_HUB_DEVICE,
                                description = "硬件信息、应用库与提包",
                                category = "系统",
                                badge = "合并"
                            ),
                            onClick = {}
                        )
                    }
                    PreviewCategoryRow()
                    HomeSectionLabel(
                        "最近使用",
                        if (showRecent) "按最近操作排序" else "打开工具后会自动记录"
                    )
                    if (showRecent) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RecentCard(
                                ToolItem(
                                    name = "计算器",
                                    icon = Icons.Default.Calculate,
                                    route = "tool_calc",
                                    description = "普通与科学计算",
                                    category = "计算"
                                ),
                                onClick = {}
                            )
                            RecentCard(
                                ToolItem(
                                    name = "备忘录",
                                    icon = Icons.Default.Note,
                                    route = "tool_memo",
                                    description = "快速记录与待办",
                                    category = "效率"
                                ),
                                onClick = {}
                            )
                        }
                    } else {
                        RecentEmptyCard(onBrowse = {})
                    }
                }
                LiquidCapsuleNav(
                    tabs = defaultBottomTabs,
                    currentRoute = Screen.Home.route,
                    onNavigate = {},
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 10.dp)
                )
            }
        }
}

@Composable
private fun PreviewCategoryRow() {
    val ios = LocalThemeStyle.current == ThemeStyle.IOS
    if (ios) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f),
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        ) {
            Row(Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                CategoryChip("全部", 24, true) {}
                CategoryChip("计算", 4, false) {}
                CategoryChip("文件", 6, false) {}
            }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CategoryChip("全部", 24, true) {}
            CategoryChip("计算", 4, false) {}
            CategoryChip("文件", 6, false) {}
        }
    }
}

