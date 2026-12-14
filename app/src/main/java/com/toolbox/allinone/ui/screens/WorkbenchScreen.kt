package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.toolbox.allinone.domain.RecentOperationManager
import com.toolbox.allinone.ui.QfRoutes
import com.toolbox.allinone.ui.Screen
import com.toolbox.allinone.ui.recentToolRoutes
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfEmptyState
import com.toolbox.allinone.ui.theme.QfSectionHeader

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
            NativeSurfaceCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("常用入口", fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { navController.navigate(Screen.GlobalSearch.route) { launchSingleTop = true } }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.ManageSearch, null, modifier = Modifier.size(18.dp))
                            Text(" 全局搜索")
                        }
                        OutlinedButton(onClick = { navController.navigate(Screen.Favorites.route) { launchSingleTop = true } }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Favorite, null, modifier = Modifier.size(18.dp))
                            Text(" 我的收藏")
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { navController.navigate(Screen.Records.route) { launchSingleTop = true } }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.History, null, modifier = Modifier.size(18.dp))
                            Text(" 使用记录")
                        }
                        OutlinedButton(onClick = { navController.navigate(Screen.BackupRestore.route) { launchSingleTop = true } }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Backup, null, modifier = Modifier.size(18.dp))
                            Text(" 备份恢复")
                        }
                    }
                }
            }
        }
        item { QfSectionHeader("最近使用", "继续上次打开的工具") }
        if (recentTools.isEmpty()) {
            item { QfEmptyState("还没有最近使用的工具", "从首页或全部工具打开功能后，这里会自动整理最近入口。", Icons.Default.History) }
        } else {
            items(recentTools, key = { "recent:${it.route}" }) { tool ->
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(tool.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(tool.name, fontWeight = FontWeight.SemiBold)
                            Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { openWorkbenchTool(navController, tool.route) }) { Icon(Icons.Default.PlayArrow, contentDescription = "继续使用") }
                    }
                }
            }
        }
        item { QfSectionHeader("工具收藏", "固定高频功能，快速打开") }
        if (favoriteTools.isEmpty()) {
            item { QfEmptyState("还没有收藏工具", "在工具列表中点选收藏，常用功能会集中显示在这里。", Icons.Default.Favorite) }
        } else {
            items(favoriteTools, key = { "favorite:${it.route}" }) { tool ->
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(tool.icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(tool.name, fontWeight = FontWeight.SemiBold)
                            Text(tool.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { openWorkbenchTool(navController, tool.route) }) { Icon(Icons.Default.OpenInNew, contentDescription = "打开工具") }
                    }
                }
            }
        }
        item { QfSectionHeader("最近操作", "显示最近五条操作记录") }
        if (recentOperations.isEmpty()) {
            item { QfEmptyState("暂无操作记录", "打开工具或执行操作后，记录会在这里出现。", Icons.Default.RestartAlt) }
        } else {
            items(recentOperations, key = { "operation:${it.id}" }) { operation ->
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(operation.toolName, fontWeight = FontWeight.SemiBold)
                            Text(operation.action + if (operation.detail.isBlank()) "" else " · ${operation.detail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(RecentOperationManager.formatTime(operation.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                        operation.route?.let { route ->
                            IconButton(onClick = { openWorkbenchTool(navController, route) }) { Icon(Icons.Default.OpenInNew, contentDescription = "重新打开") }
                        }
                    }
                }
            }
        }
        item {
            Button(onClick = { navController.navigate(Screen.Tools.route) { launchSingleTop = true } }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.HomeRepairService, null)
                Text(" 进入全部工具")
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
