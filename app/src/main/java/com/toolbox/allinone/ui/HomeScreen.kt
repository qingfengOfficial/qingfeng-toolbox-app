package com.toolbox.allinone.ui

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import com.toolbox.allinone.ui.theme.QfIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.CompositionLocalProvider
import ui.feice.mochi.basic.MochiButtonColors
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiLabeledIconButton
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme
import ui.feice.mochi.theme.LocalContentColor as MochiLocalContentColor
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import com.toolbox.allinone.core.AppVersion
import com.toolbox.allinone.core.storage.safeBoolean
import com.toolbox.allinone.core.storage.safeInt
import com.toolbox.allinone.core.storage.safeString
import com.toolbox.allinone.core.storage.safeStringSet
import com.toolbox.allinone.health.WaterIntakeStore
import com.toolbox.allinone.reader.ReaderReadingStatsStore
import com.toolbox.allinone.feel.qfScrollProgressLine
import com.toolbox.allinone.feel.rememberAnimatedNumberValue
import com.toolbox.allinone.ui.animation.AnimatedItemVisibility
import com.toolbox.allinone.ui.screens.ToolItem
import com.toolbox.allinone.ui.screens.ToolLayoutStore
import com.toolbox.allinone.ui.screens.toolItems
import com.toolbox.allinone.ui.theme.LocalMotionEnabled
import com.toolbox.allinone.ui.theme.LocalThemeDark
import com.toolbox.allinone.ui.theme.LocalThemeStyle
import com.toolbox.allinone.ui.theme.QfVoyagePalette
import com.toolbox.allinone.ui.theme.QfContinuousShape
import com.toolbox.allinone.ui.theme.QfShapes26
import com.toolbox.allinone.ui.theme.ThemeStyle
import com.toolbox.allinone.ui.theme.ToolboxTheme
import com.toolbox.allinone.ui.theme.QfExpressiveEmptyArt
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfShape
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
import kotlin.math.roundToInt

private const val PREFS = "toolbox_prefs"
private const val FAVORITES_KEY = "favorite_tools"

/**
 * iOS 主题遵循 Apple 的「单一 tint 驱动交互」：所有工具入口和按钮统一使用主题 primary，
 * 不再按分类铺彩虹色；分类识别交给图标形状与文字，而不是装饰色块。
 */
@Composable
private fun homeToolAccent(category: String): Color {
    if (LocalThemeStyle.current == ThemeStyle.IOS) return MaterialTheme.colorScheme.primary
    return ToolAccentColor(category)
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
    val largeShape: Shape,
    val cardShape: Shape,
    val controlShape: Shape,
    val chipShape: Shape,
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
        // R125 参考规范：iOS = 分组列表语言（26dp 分组卡 / 28dp 大卡 / 14dp 控件，G2 连续圆角）；
        // 液态玻璃 = 中性浮层玻璃 + 实色分组正文（28dp 连续圆角）；其它三套主题保持原形状。
        largeShape = when {
            glass -> QfShapes26.card
            google -> RoundedCornerShape(20.dp)
            ios -> QfShapes26.card
            voyage -> RoundedCornerShape(28.dp)
            else -> RoundedCornerShape(24.dp)
        },
        cardShape = when {
            glass -> QfShapes26.card
            google -> RoundedCornerShape(16.dp)
            ios -> QfShapes26.section
            voyage -> RoundedCornerShape(24.dp)
            else -> RoundedCornerShape(20.dp)
        },
        controlShape = when {
            glass -> QfContinuousShape(14.dp)
            google -> RoundedCornerShape(12.dp)
            ios -> QfContinuousShape(14.dp)
            voyage -> RoundedCornerShape(16.dp)
            else -> RoundedCornerShape(13.dp)
        },
        chipShape = when {
            glass -> QfShapes26.capsule
            google -> RoundedCornerShape(99.dp)
            ios -> QfContinuousShape(14.dp)
            voyage -> RoundedCornerShape(16.dp)
            else -> RoundedCornerShape(99.dp)
        },
        surface = when {
            // 正文卡片一律实色分组表面：玻璃只给浮层，不再给首页卡片套半透明。
            glass -> colors.surface
            google -> colors.surface
            ios -> colors.surface
            voyage -> QfVoyagePalette.card(dark)
            else -> colors.surface
        },
        border = when {
            // 正文卡片无装饰描边（透明 BorderStroke 兼容既有调用方）。
            glass -> null
            google -> BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.36f))
            ios -> null
            voyage -> BorderStroke(1.dp, QfVoyagePalette.line(dark))
            else -> BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.42f))
        },
        elevation = when {
            // 液态玻璃不再用 elevation 阴影：半透明 Surface + 阴影在 Compose 1.11
            // 会把内容区再绘一层底色，出现生硬的内嵌亮块；改用描边+高光表达层次。
            glass -> 0.dp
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
fun HomeScreen(navController: NavHostController) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var favorites by remember { mutableStateOf(prefs.safeStringSet(FAVORITES_KEY, emptySet()).toSet()) }
    var showAnnouncement by remember {
        // 版本升级时展示一次；即使只追加公告、不修改应用版本号，也展示未读的最新公告一次。
        val latestNoticeId = AppVersion.ANNOUNCEMENTS.firstOrNull()?.id
        mutableStateOf(
            prefs.safeInt(AppVersion.PREF_LAST_SEEN_ANNOUNCEMENT_CODE, 0) < AppVersion.CODE ||
                (latestNoticeId != null && !prefs.safeBoolean(latestNoticeId, false))
        )
    }
    var recentRevision by remember { mutableIntStateOf(0) }
    var dailySteps by remember { mutableIntStateOf(prefs.safeInt("step_count", 0)) }
    var waterCups by remember { mutableIntStateOf(0) }
    var waterGoal by remember { mutableIntStateOf(8) }
    var readingMinutes by remember { mutableIntStateOf(0) }
    // 工具布局改动后，首页的显示项、顺序和快捷入口都要跟着重算。
    var layoutRevision by remember { mutableIntStateOf(0) }
    var scrollToRecent by remember { mutableStateOf(false) }
    val homeListState = rememberLazyListState()
    LaunchedEffect(scrollToRecent, query) {
        if (scrollToRecent && query.isBlank()) {
            // 首页固定为概览、今日状态、搜索、快捷入口标题，第 5 项是「快捷入口 + 最近使用」。
            homeListState.animateScrollToItem(4)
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
            dailySteps = prefs.safeInt("step_count", 0)
            val water = WaterIntakeStore.load(context)
            waterCups = water.cups
            waterGoal = water.goal
            readingMinutes = ReaderReadingStatsStore.todaySeconds(context) / 60
        }
    }

    // 首页展示「搜索 → 快捷入口 / 最近使用 → 按分类铺开的全部工具网格」；
    // 底部「全部工具」页签仍保留工具管理、搜索与分类筛选，两处共用同一份可见工具清单，不再加重复入口卡。
    val homeTools = remember(layoutRevision) { ToolLayoutStore.visible(context) }
    val homeToolGroups = remember(homeTools) { homeTools.groupBy { it.category }.toList() }
    val filtered = remember(query, layoutRevision) {
        val q = query.trim()
        if (q.isBlank()) emptyList()
        else toolItems.filter {
            // 搜索覆盖全部真实功能（含归并入口里的二级工具），隐藏/合并不能让功能搜不到。
            it.name.contains(q, true) || it.description.contains(q, true) ||
                it.category.contains(q, true) || it.capabilities.any { cap -> cap.contains(q, true) }
        }
    }
    val recentItems = remember(recentRevision, layoutRevision) { recentToolRoutes(context) }
        // 用全量 toolItems 解析：合并入口下的二级页（时钟、小说阅读…）也要能在「最近使用」里回到原页。
        .mapNotNull { route -> toolItems.firstOrNull { it.route == route } }
        .take(8)

    fun openTool(tool: ToolItem) {
        recordToolUsage(context, tool.route)
        recentRevision++
        when (tool.route) {
            "tool_music" -> navController.navigateTyped(QfTypedRoute.MusicLibrary) { launchSingleTop = true }
            "tool_reader" -> navController.navigateTyped(QfTypedRoute.ReaderHub) { launchSingleTop = true }
            "tool_video" -> navController.navigateTyped(QfTypedRoute.VideoCenter) { launchSingleTop = true }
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
        ThemeStyle.VOYAGE -> RoundedCornerShape(28.dp)
        else -> RoundedCornerShape(18.dp)
    }
    val openGlobalSearch: () -> Unit = {
        navController.currentBackStackEntry?.savedStateHandle
            ?.set("global_search_initial_query", "")
        navController.navigateTyped(QfTypedRoute.GlobalSearch) { launchSingleTop = true }
    }

    Box(Modifier.fillMaxSize()) {
        // R130：首页整体接入组件库主题桥，搜索、分类芯片与操作栏使用官方组件。
        MochiMaterialTheme(useMochiControls = true) {
        LazyColumn(
            state = homeListState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .qfScrollProgressLine(homeListState, height = 2.dp, description = "首页滚动进度"),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HomeOverviewCard(
                    toolCount = homeTools.size,
                    favoriteCount = favorites.size,
                    recentCount = recentItems.size,
                    onAllTools = {
                        query = ""
                        navigateToRootTab(navController, QfTypedRoute.Tools.route)
                    },
                    onFavorites = {
                        query = ""
                        navController.navigateTyped(QfTypedRoute.Favorites) { launchSingleTop = true }
                    },
                    onRecent = { query = ""; scrollToRecent = true },
                    onWeather = { navController.navigateTyped(QfTypedRoute.Weather) { launchSingleTop = true } },
                    onAnnouncement = { showAnnouncement = true },
                    onSettings = { navController.navigateTyped(QfTypedRoute.Settings) }
                )
            }
            item {
                HomeDailyPulse(
                    steps = dailySteps,
                    waterCups = waterCups,
                    waterGoal = waterGoal,
                    readingMinutes = readingMinutes,
                    onSteps = { navController.navigateTyped(QfTypedRoute.ToolHealth) { launchSingleTop = true } },
                    onWater = { navController.navigateTyped(QfTypedRoute.ToolHealth) { launchSingleTop = true } },
                    onReading = { navController.navigateTyped(QfTypedRoute.ReaderHub) { launchSingleTop = true } },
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
                    MochiTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "搜索工具、功能或分类",
                        singleLine = true,
                        clearButton = true,
                        leading = { Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp)) },
                        trailing = {
                            IconButton(onClick = openGlobalSearch) {
                                Icon(Icons.Default.ManageSearch, "搜索全部内容")
                            }
                        },
                    )
                }
            }
            if (query.isBlank()) {
                item {
                    QfSectionHeader(
                        title = "快捷入口",
                        subtitle = "常驻常用功能；最近使用也合并在这一区",
                        action = {
                            TextButton(
                                onClick = {
                                    navController.navigateTyped(QfTypedRoute.QuickTools) { launchSingleTop = true }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("编辑", style = MaterialTheme.typography.labelMedium) }
                        }
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (quickTools.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = homeVisual.cardShape,
                                color = homeVisual.surface,
                                border = homeVisual.border,
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "还没有快捷入口",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = {
                                        navController.navigateTyped(QfTypedRoute.QuickTools) { launchSingleTop = true }
                                    }) { Text("去设置") }
                                }
                            }
                        } else {
                            quickTools.chunked(4).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { tool ->
                                        QuickEntryCell(tool, Modifier.weight(1f)) { openTool(tool) }
                                    }
                                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                        if (recentItems.isNotEmpty()) {
                            Row(
                                modifier = Modifier.padding(top = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "最近使用",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                recentItems.forEach { tool ->
                                    MochiChip(
                                        label = tool.name,
                                        selected = false,
                                        onClick = { openTool(tool) },
                                        leadingIcon = {
                                            Icon(tool.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "home-tools-header") {
                    HomeSectionLabel("全部工具", "共 ${homeTools.size} 项 · 按分类浏览")
                }
                homeToolGroups.forEach { (category, tools) ->
                    item(key = "home-cat-$category") {
                        HomeToolCategoryHeader(category, tools.size)
                    }
                    val rows = tools.chunked(2)
                    itemsIndexed(
                        items = rows,
                        key = { _, row -> "home-tool-" + row.joinToString("|") { it.route } }
                    ) { index, row ->
                        AnimatedItemVisibility(index) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
            } else {
                item {
                    HomeSectionLabel(
                        "搜索结果",
                        if (filtered.isEmpty()) "没有匹配「${query.trim()}」的功能" else "找到 ${filtered.size} 项 · 点击直接打开",
                    )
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
                                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QfExpressiveEmptyArt(
                                    icon = Icons.Default.SearchOff,
                                    modifier = Modifier.size(88.dp),
                                )
                                Text("没有找到匹配的功能", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "换个关键词，或去「全部工具」按分类查找",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                TextButton(onClick = { query = "" }) { Text("清除搜索") }
                            }
                        }
                    }
                } else {
                    itemsIndexed(filtered.chunked(2), key = { _, row -> row.first().route }) { index, row ->
                        AnimatedItemVisibility(index) {
                            Row(
                                Modifier.fillMaxWidth(),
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
                    shape = QfContinuousShape(12.dp),
                    color = colors.surface,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    "搜索",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            innerTextField()
                        }
                        if (query.isNotEmpty()) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).qfClickable(onClear),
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
                    Box(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .qfClickable {
                                onClear()
                                focusManager.clearFocus()
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "取消",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                    }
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
    val singleTint = visual.style == ThemeStyle.IOS
    val tint = MaterialTheme.colorScheme.primary
    val animatedSteps = rememberAnimatedNumberValue(steps.coerceAtLeast(0).toFloat())
    val animatedCups = rememberAnimatedNumberValue(waterCups.coerceAtLeast(0).toFloat())
    val animatedMinutes = rememberAnimatedNumberValue(readingMinutes.coerceAtLeast(0).toFloat())
    val waterProgress = if (waterGoal > 0) (waterCups.toFloat() / waterGoal.toFloat()).coerceIn(0f, 1f) else 0f
    Surface(
        shape = visual.cardShape,
        color = visual.surface,
        border = visual.border,
        shadowElevation = visual.elevation,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(visual.accent))
                Text("今日状态", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Surface(shape = QfShape.capsule, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f)) {
                    Text(
                        "本机记录",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DailyPulseCell(
                    value = compactStepText(animatedSteps.roundToInt()),
                    label = "今日步数",
                    icon = Icons.Default.DirectionsWalk,
                    tint = tint,
                    onClick = onSteps,
                    modifier = Modifier.weight(1f),
                )
                DailyPulseDivider()
                DailyPulseCell(
                    value = "${animatedCups.roundToInt()}/$waterGoal",
                    label = "饮水杯数",
                    icon = Icons.Default.WaterDrop,
                    tint = if (singleTint) tint else MaterialTheme.colorScheme.tertiary,
                    onClick = onWater,
                    modifier = Modifier.weight(1f),
                    progress = waterProgress,
                )
                DailyPulseDivider()
                DailyPulseCell(
                    value = animatedMinutes.roundToInt().toString(),
                    label = "阅读分钟",
                    icon = Icons.Default.MenuBook,
                    tint = if (singleTint) tint else MaterialTheme.colorScheme.secondary,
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
    progress: Float? = null,
) {
    val motionEnabled = LocalMotionEnabled.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress?.coerceIn(0f, 1f) ?: 0f,
        animationSpec = tween(durationMillis = if (motionEnabled) 420 else 0, easing = FastOutSlowInEasing),
        label = "dailyPulseRing",
    )
    Column(
        modifier = modifier.qfClickable(onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                val strokePx = 2.5.dp.toPx()
                val inset = strokePx / 2f + 1.dp.toPx()
                val arcSize = Size((size.width - inset * 2f).coerceAtLeast(0f), (size.height - inset * 2f).coerceAtLeast(0f))
                val topLeft = Offset(inset, inset)
                drawArc(
                    color = tint.copy(alpha = 0.16f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                if (progress != null && animatedProgress > 0.001f) {
                    drawArc(
                        color = tint,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            }
            Surface(shape = CircleShape, color = tint.copy(alpha = 0.11f)) {
                Box(Modifier.size(29.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, null, modifier = Modifier.size(16.dp), tint = tint)
                }
            }
        }
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
        Column(Modifier.fillMaxWidth()) {
            Text(
                greeting,
                style = MaterialTheme.typography.headlineLarge,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(12.dp))
        HomeActionDock(
            weatherText = when {
                temp != Int.MIN_VALUE -> "天气 $temp°"
                city.isNotBlank() -> "天气 · $city"
                else -> "天气"
            },
            onWeather = onWeather,
            onAnnouncement = onAnnouncement,
            onSettings = onSettings,
            containerColor = colors.surface,
            contentColor = colors.onSurface,
            accentColor = colors.primary,
            border = null,
        )
        Spacer(Modifier.height(12.dp))
        Surface(
            // iOS 分组列表卡：26dp G2 连续圆角、实色白卡、无描边无阴影。
            shape = QfShapes26.section,
            color = colors.surface,
            border = null,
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
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    val city = prefs.safeString("city_name", "") ?: ""
    val temp = prefs.safeInt("current_temp", Int.MIN_VALUE)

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
        voyage -> RoundedCornerShape(30.dp)
        else -> RoundedCornerShape(26.dp)
    }
    val start = MaterialTheme.colorScheme.primary
    val end = qfMix(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, 0.42f)
    val heroBrush = when {
        // 玻璃主题的 Hero 也是正文卡片：实色分组表面，不做半透明主色渐变。
        glass -> Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.surface,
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
    val heroMuted = if (voyage) QfVoyagePalette.muted(dark) else heroContent.copy(alpha = 0.90f)
    val heroKickerColor = if (voyage) QfVoyagePalette.accent(dark) else heroMuted
    val heroChipBackground = when {
        glass -> MaterialTheme.colorScheme.secondaryContainer
        google -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        ios -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        voyage -> QfVoyagePalette.accent(dark).copy(alpha = 0.12f)
        else -> Color.White.copy(alpha = 0.18f)
    }
    val heroChipContent = if (voyage) QfVoyagePalette.accent(dark) else heroContent
    val heroBorder = when {
        glass -> null
        google -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
        ios -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        voyage -> BorderStroke(1.dp, QfVoyagePalette.line(dark))
        else -> null
    }
    val heroElevation = when {
        glass -> 0.dp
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
                                    // 玻璃正文卡片不加装饰高光渐变；iOS 分支在上方已提前返回。
                                    glass -> 0f
                                    ios -> 0f
                                    voyage -> if (dark) 0.05f else 0.28f
                                    else -> 0.16f
                                }
                            ),
                            Color.Transparent,
                        )
                    )
                )
        )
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
        } else if (!glass && !ios) {
            // Google / 原生主题：在 Hero 右侧叠两层极淡光晕与细环，给渐变底一点空间纵深。
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    color = heroContent.copy(alpha = 0.10f),
                    radius = h * 0.62f,
                    center = Offset(w * 0.94f, h * 0.06f),
                )
                drawCircle(
                    color = heroContent.copy(alpha = 0.06f),
                    radius = h * 0.38f,
                    center = Offset(w * 0.72f, h * 0.94f),
                )
                drawCircle(
                    color = heroContent.copy(alpha = 0.10f),
                    radius = h * 0.78f,
                    center = Offset(w * 0.98f, -h * 0.10f),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(heroKickerColor))
                    Text(
                        "清风工具箱 · 本地优先",
                        style = MaterialTheme.typography.labelSmall,
                        color = heroKickerColor
                    )
                }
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
            Spacer(Modifier.height(12.dp))
            HomeActionDock(
                weatherText = when {
                    temp != Int.MIN_VALUE -> "天气 $temp°"
                    city.isNotBlank() -> "天气 · $city"
                    else -> "天气"
                },
                onWeather = onWeather,
                onAnnouncement = onAnnouncement,
                onSettings = onSettings,
                containerColor = heroChipBackground,
                contentColor = heroContent.copy(alpha = 0.94f),
                accentColor = heroChipContent,
                border = null,
            )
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

/**
 * R62：首页顶部功能区（设置栏）。
 * 之前天气只是小胶囊、公告和设置是 40/48dp 无文字图标，用户不容易发现。
 * 现在三项合并为同一栏带文字的胶囊动作坞：天气（含温度）/ 公告 / 设置，统一 42dp 点击高度、
 * 按压弹性反馈，每个入口都有图标 + 文字标签。
 */
@Composable
private fun HomeActionDock(
    weatherText: String,
    onWeather: () -> Unit,
    onAnnouncement: () -> Unit,
    onSettings: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    accentColor: Color,
    border: BorderStroke?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeDockAction(
            icon = Icons.Default.Cloud,
            label = weatherText,
            onClick = onWeather,
            containerColor = containerColor,
            contentColor = accentColor,
            border = border,
            modifier = Modifier.weight(1.35f),
        )
        HomeDockAction(
            icon = Icons.Default.Campaign,
            label = "公告",
            onClick = onAnnouncement,
            containerColor = containerColor,
            contentColor = contentColor,
            border = border,
            modifier = Modifier.weight(1f),
        )
        HomeDockAction(
            icon = Icons.Default.Settings,
            label = "设置",
            onClick = onSettings,
            containerColor = containerColor,
            contentColor = contentColor,
            border = border,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HomeDockAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    border: BorderStroke?,
    modifier: Modifier = Modifier,
) {
    // R130：首页操作栏改用组件库带标签图标按钮，整格可点、按下回弹、标签读屏合一。
    CompositionLocalProvider(MochiLocalContentColor provides contentColor) {
        MochiLabeledIconButton(
            onClick = onClick,
            label = label,
            modifier = modifier,
            style = MochiButtonStyle.Tonal,
            colors = MochiButtonColors(
                container = containerColor,
                content = contentColor,
                outline = Color.Transparent,
                pressedContainer = contentColor.copy(alpha = 0.12f),
                glow = contentColor.copy(alpha = 0.22f),
                disabledContainer = containerColor,
                disabledContent = contentColor.copy(alpha = 0.38f),
            ),
            size = 38.dp,
            icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = contentColor) },
        )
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
        modifier = modifier.heightIn(min = 48.dp).qfClickable(onClick).padding(vertical = 2.dp),
        verticalArrangement = Arrangement.Center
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
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (visual.style != ThemeStyle.IOS && visual.style != ThemeStyle.VOYAGE) {
                Box(
                    Modifier
                        .width(3.dp)
                        .height(15.dp)
                        .clip(QfShape.capsule)
                        .background(visual.accent)
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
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
private fun HomeToolCategoryHeader(category: String, count: Int) {
    val categoryTint = homeToolAccent(category)
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = QfShape.small,
            color = categoryTint.copy(alpha = 0.14f),
        ) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(7.dp)
                        .background(categoryTint, CircleShape)
                )
            }
        }
        Text(
            category,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Surface(
            shape = QfShape.capsule,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.09f),
        ) {
            Text(
                "$count 项",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
        )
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
        // 玻璃与 iOS 的正文卡片都走实色分组表面（不用主色/半透明渐变）。
        ThemeStyle.GLASS -> Brush.linearGradient(
            listOf(visual.surface, visual.surface)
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
    val border: BorderStroke? = when (visual.style) {
        // 参考规范：正文卡片无装饰描边。
        ThemeStyle.GLASS, ThemeStyle.IOS -> null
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
                        color = if (ios) accent.copy(alpha = 0.14f) else accent.copy(alpha = 0.18f),
                        border = null,
                    ) {
                        Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                tool.icon,
                                null,
                                Modifier.size(21.dp),
                                tint = accent,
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
                                style = MaterialTheme.typography.labelSmall,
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
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp).background(accent, CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text(tool.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Surface(shape = visual.controlShape, color = if (ios) accent.copy(alpha = 0.14f) else accent.copy(alpha = 0.13f)) {
                    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            tool.icon,
                            null,
                            Modifier.size(15.dp),
                            tint = accent,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    tool.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                style = MaterialTheme.typography.bodySmall,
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
    val google = visual.style == ThemeStyle.GOOGLE
    val glass = visual.style == ThemeStyle.GLASS
    val tileBrush = when {
        google -> Brush.verticalGradient(
            listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainerHigh)
        )
        ios || glass -> Brush.verticalGradient(
            listOf(accent.copy(alpha = 0.17f), accent.copy(alpha = 0.10f))
        )
        else -> Brush.verticalGradient(
            listOf(accent.copy(alpha = 0.23f), accent.copy(alpha = 0.09f))
        )
    }
    val tileBorder: BorderStroke? = when {
        ios || glass -> null
        google -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
        else -> BorderStroke(1.dp, accent.copy(alpha = 0.20f))
    }
    Column(
        modifier = modifier.qfClickable(onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(visual.controlShape)
                .background(tileBrush)
                .then(if (tileBorder != null) Modifier.border(tileBorder, visual.controlShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                tool.icon,
                null,
                Modifier.size(24.dp),
                tint = accent,
            )
        }
        Text(
            tool.name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CategoryChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    // R130：分类筛选芯片改用组件库 MochiChip（选中缩放、按压反馈与主题色由组件库统一）。
    MochiChip(
        label = if (count > 0) "$label $count" else label,
        selected = selected,
        onClick = onClick,
    )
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
    val motionEnabled = LocalMotionEnabled.current
    val starPop = remember { Animatable(1f) }
    var starInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(favorite) {
        if (!starInitialized) {
            starInitialized = true
            return@LaunchedEffect
        }
        if (favorite && motionEnabled) {
            starPop.snapTo(0.72f)
            starPop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 560f))
        } else {
            starPop.snapTo(1f)
        }
    }
    val starTint by animateColorAsState(
        targetValue = if (favorite) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = if (motionEnabled) 180 else 0),
        label = "homeFavoriteTint",
    )
    val iconBrush = Brush.verticalGradient(
        listOf(
            accent.copy(alpha = if (ios) 0.17f else 0.22f),
            accent.copy(alpha = if (ios) 0.10f else 0.09f),
        )
    )
    Surface(
        modifier = modifier.heightIn(min = 124.dp),
        shape = visual.cardShape,
        color = visual.surface,
        border = visual.border,
        shadowElevation = visual.elevation,
    ) {
        Column(Modifier.fillMaxWidth().qfClickable(onClick).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(visual.controlShape)
                        .background(iconBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        tool.icon,
                        null,
                        Modifier.size(21.dp),
                        tint = accent,
                    )
                }
                Spacer(Modifier.weight(1f))
                // 收藏是高频小动作，图标仍 17dp，点击区放大到 48dp 符合最小触控规范。
                Box(
                    Modifier.size(48.dp).qfClickable(onToggleFavorite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (favorite) "取消收藏" else "收藏",
                        tint = starTint,
                        modifier = Modifier
                            .size(17.dp)
                            .graphicsLayer {
                                scaleX = starPop.value
                                scaleY = starPop.value
                            }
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
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).background(accent, CircleShape))
                Spacer(Modifier.width(5.dp))
                Text(
                    tool.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                if (tool.badge != null) {
                    Surface(shape = QfShape.capsule, color = accent.copy(alpha = 0.12f)) {
                        Text(
                            tool.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = actionColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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


@Preview(name = "首页 液态玻璃 · 完整首页", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
internal fun GlassHomeFullPreview() {
    ToolboxTheme(darkTheme = false, dynamicColor = false, styleOverride = ThemeStyle.GLASS) {
        HomeFullPreviewContent()
    }
}

@Preview(name = "首页 液态玻璃 · 深色", widthDp = 390, heightDp = 1000, showBackground = true)
@Composable
internal fun GlassHomeDarkPreview() {
    ToolboxTheme(darkTheme = true, dynamicColor = false, styleOverride = ThemeStyle.GLASS) {
        HomeFullPreviewContent()
    }
}

@Composable
private fun HomeFullPreviewContent(showRecent: Boolean = true) {
        var previewQuery by remember { mutableStateOf("") }
        val glassBackdrop = LocalThemeStyle.current == ThemeStyle.GLASS
        Surface(
            Modifier.fillMaxSize(),
            color = if (glassBackdrop) Color.Transparent else MaterialTheme.colorScheme.background
        ) {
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
                                name = "生活工具",
                                icon = Icons.Default.AutoGraph,
                                route = QfRoutes.LIFE_TOOLS,
                                description = "日常记录、计算与便民工具",
                                category = "生活",
                                badge = "常用"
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

