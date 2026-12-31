package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.RestartAlt
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.toolbox.allinone.domain.RecentOperationManager
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.QfTypedRoute
import com.toolbox.allinone.ui.navigateTyped
import com.toolbox.allinone.ui.recentToolRoutes
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfEmptyState
import com.toolbox.allinone.ui.theme.QfSectionHeader
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.material3.MochiMaterialTheme

/** Unified personal workbench: recent tools, frequently used tools and stable global destinations. */
@Composable
fun WorkbenchScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var revision by remember { mutableIntStateOf(0) }
    var recentRoutes by remember { mutableStateOf(recentToolRoutes(context)) }
    var recentOperations by remember { mutableStateOf(RecentOperationManager.readAll(context).take(5)) }
    var favoriteRoutes by remember { mutableStateOf(emptySet<String>()) }

    DisposableEffect(lifecycleOwner, context) {
        val refresh = {
            recentRoutes = recentToolRoutes(context)
            recentOperations = RecentOperationManager.readAll(context).take(5)
            favoriteRoutes = context.getSharedPreferences("toolbox_prefs", 0)
                .getStringSet("favorite_tools", emptySet()).orEmpty().toSet()
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                revision++
                refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        refresh()
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val recentTools = remember(revision, recentRoutes) {
        recentRoutes.mapNotNull { route -> toolItems.firstOrNull { it.route == route } }.distinctBy { it.route }.take(6)
    }
    val favoriteTools = remember(revision, favoriteRoutes) {
        toolItems.filter { it.route in favoriteRoutes }.take(8)
    }

    // R132：工作台接入组件库主题桥，入口与列表统一改用分组列表组件。
    MochiMaterialTheme(useMochiControls = true) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            FeatureHero(
                title = "个人工作台",
                subtitle = "把最近使用、常用工具和关键数据入口放在一起。",
                icon = Icons.Default.HomeRepairService,
                eyebrow = "快速继续",
                accent = MaterialTheme.colorScheme.primary,
            )
        }
        item {
            MochiListSection(header = "常用入口", footer = "常用页面一键直达") {
                MochiListRow(
                    title = "全局搜索",
                    subtitle = "搜索工具、备忘、音乐、视频与书架",
                    leading = { Icon(Icons.Default.ManageSearch, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) },
                    chevron = true,
                    onClick = { navController.navigateTyped(QfTypedRoute.GlobalSearch) { launchSingleTop = true } },
                )
                MochiListRow(
                    title = "我的收藏",
                    subtitle = "工具、音乐、视频、书籍与置顶备忘",
                    leading = { Icon(Icons.Default.Favorite, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) },
                    chevron = true,
                    onClick = { navController.navigateTyped(QfTypedRoute.Favorites) { launchSingleTop = true } },
                )
                MochiListRow(
                    title = "使用记录",
                    subtitle = "查看最近打开的工具与时间",
                    leading = { Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) },
                    chevron = true,
                    onClick = { navController.navigateTyped(QfTypedRoute.Records) { launchSingleTop = true } },
                )
                MochiListRow(
                    title = "备份恢复",
                    subtitle = "导出与恢复本地数据",
                    leading = { Icon(Icons.Default.Backup, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) },
                    chevron = true,
                    onClick = { navController.navigateTyped(QfTypedRoute.BackupRestore) { launchSingleTop = true } },
                )
            }
        }
        if (recentTools.isEmpty()) {
            item { QfSectionHeader("最近使用", "继续上次打开的工具") }
            item { QfEmptyState("还没有最近使用的工具", "从首页或全部工具打开功能后，这里会自动整理最近入口。", Icons.Default.History) }
        } else {
            item {
                MochiListSection(header = "最近使用", footer = "继续上次打开的工具") {
                    recentTools.forEach { tool ->
                        MochiListRow(
                            title = tool.name,
                            subtitle = tool.description,
                            leading = { Icon(tool.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) },
                            chevron = true,
                            onClick = { openWorkbenchTool(navController, tool.route) },
                        )
                    }
                }
            }
        }
        if (favoriteTools.isEmpty()) {
            item { QfSectionHeader("工具收藏", "固定高频功能，快速打开") }
            item { QfEmptyState("还没有收藏工具", "在工具列表中点选收藏，常用功能会集中显示在这里。", Icons.Default.Favorite) }
        } else {
            item {
                MochiListSection(header = "工具收藏", footer = "固定高频功能，快速打开") {
                    favoriteTools.forEach { tool ->
                        MochiListRow(
                            title = tool.name,
                            subtitle = tool.category,
                            leading = { Icon(tool.icon, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp)) },
                            chevron = true,
                            onClick = { openWorkbenchTool(navController, tool.route) },
                        )
                    }
                }
            }
        }
        if (recentOperations.isEmpty()) {
            item { QfSectionHeader("最近打开", "显示最近五次工具打开记录") }
            item { QfEmptyState("暂无打开记录", "打开工具后，入口与时间会在这里出现。", Icons.Default.RestartAlt) }
        } else {
            item {
                MochiListSection(header = "最近打开", footer = "显示最近五次工具打开记录") {
                    recentOperations.forEach { operation ->
                        val subtitle = buildString {
                            append(operation.action)
                            if (operation.detail.isNotBlank()) append(" · ${operation.detail}")
                            append("\n")
                            append(RecentOperationManager.formatTime(operation.timestamp))
                        }
                        if (operation.route != null) {
                            MochiListRow(
                                title = operation.toolName,
                                subtitle = subtitle,
                                leading = { Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) },
                                chevron = true,
                                onClick = { openWorkbenchTool(navController, operation.route) },
                            )
                        } else {
                            MochiListRow(
                                title = operation.toolName,
                                subtitle = subtitle,
                                leading = { Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) },
                            )
                        }
                    }
                }
            }
        }
        item {
            Button(onClick = { navController.navigateTyped(QfTypedRoute.Tools) { launchSingleTop = true } }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.HomeRepairService, null)
                Text(" 进入全部工具")
            }
        }
    }
    }
}

private fun openWorkbenchTool(navController: NavController, route: String) {
    val destination = when (route) {
        "tool_music" -> QfRoutes.MUSIC_LIBRARY
        "tool_reader" -> QfRoutes.READER_HUB
        else -> route
    }
    navController.navigate(destination) { launchSingleTop = true }
}