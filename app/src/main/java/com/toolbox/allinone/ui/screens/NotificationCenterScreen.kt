package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.resolveToolDestination

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.feel.QfExpandableStatusPill
import com.toolbox.allinone.feel.QfJellyToggle
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.data.db.NotificationRecordEntity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import androidx.compose.foundation.clickable




@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(navController: NavController) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val records by container.notifications.records.collectAsStateWithLifecycle(initialValue = emptyList())
    val unread by container.notifications.unreadCount.collectAsStateWithLifecycle(initialValue = 0)
    var historyEnabled by remember { mutableStateOf(context.getSharedPreferences("toolbox_prefs", 0).getBoolean("notification_history", true)) }
    var unreadOnly by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var featureFilter by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val features = remember(records) {
        records.map { it.feature.ifBlank { "工具箱" } }.distinct().sorted()
    }
    val unreadRecords = remember(records) { records.filter { !it.read } }
    val unreadTitles = remember(unreadRecords) {
        unreadRecords.map { it.title.ifBlank { it.message }.ifBlank { "新通知" } }
    }
    // 记录被清空或筛选来源消失时，自动回到“全部”，避免停留在永久的空结果。
    LaunchedEffect(features) {
        if (featureFilter != null && featureFilter !in features) featureFilter = null
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "通知聚合中心",
                subtitle = if (unread > 0) "$unread 条未读" else "全部已读",
                actions = {
                    TextButton(onClick = { scope.launch { container.notifications.markAllRead() } }, enabled = unread > 0) { Text("全部已读") }
                    IconButton(onClick = { confirmClear = true }, enabled = records.isNotEmpty()) { Icon(Icons.Default.DeleteSweep, "清空历史") }
                }
            )
        }
    ) { padding ->
        val todayStart = remember { java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis }
        val yesterdayStart = todayStart - 24L * 60L * 60L * 1000L
        val trimmedQuery = query.trim()
        val hasFilter = unreadOnly || trimmedQuery.isNotEmpty() || featureFilter != null
        val visibleRecords = remember(records, unreadOnly, trimmedQuery, featureFilter) {
            records.filter { record ->
                (!unreadOnly || !record.read) &&
                    (featureFilter == null || record.feature.ifBlank { "工具箱" } == featureFilter) &&
                    (trimmedQuery.isEmpty() ||
                        record.title.contains(trimmedQuery, ignoreCase = true) ||
                        record.message.contains(trimmedQuery, ignoreCase = true) ||
                        record.feature.contains(trimmedQuery, ignoreCase = true))
            }
        }
        val (today, yesterday, earlier) = remember(visibleRecords, todayStart, yesterdayStart) {
            Triple(
                visibleRecords.filter { it.createdAt >= todayStart },
                visibleRecords.filter { it.createdAt in yesterdayStart until todayStart },
                visibleRecords.filter { it.createdAt < yesterdayStart }
            )
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (historyEnabled && records.isNotEmpty()) {
                item(key = "unread_status_pill") {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        QfExpandableStatusPill(
                            messages = unreadTitles,
                            onReadFirst = {
                                unreadRecords.firstOrNull()?.let { first ->
                                    scope.launch { container.notifications.markRead(first.id) }
                                }
                            },
                        )
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("只记录清风工具箱自己的通知", fontWeight = FontWeight.SemiBold); Text("不会读取其他应用通知，也不需要 NotificationListenerService", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        QfJellyToggle(
                            checked = historyEnabled,
                            onCheckedChange = {
                                historyEnabled = it
                                context.getSharedPreferences("toolbox_prefs", 0).edit().putBoolean("notification_history", it).apply()
                            },
                        )
                    }
                }
            }
            if (!historyEnabled) {
                item { Text("通知历史记录已关闭。系统通知仍按现有开关工作。", modifier = Modifier.padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else if (records.isNotEmpty()) {
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (unread > 0) "还有 $unread 条没看" else "都看完了", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (hasFilter) "筛选出 ${visibleRecords.size} 条 · 累计 ${records.size} 条"
                                        else "今天 ${today.size} 条 · 累计 ${records.size} 条",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MochiChip(
                                    label = "只看未读",
                                    selected = unreadOnly,
                                    onClick = { unreadOnly = !unreadOnly },
                                )
                            }
                            MochiTextField(
                                value = query,
                                onValueChange = { query = it.take(60) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = "搜索标题、正文或来源",
                                singleLine = true,
                                leading = { Icon(Icons.Default.Search, null) },
                                trailing = {
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = { query = "" }, modifier = Modifier.size(44.dp)) { Icon(Icons.Default.Close, "清除搜索") }
                                    }
                                },
                                clearButton = false,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    MochiChip(
                                        label = "全部来源",
                                        selected = featureFilter == null,
                                        onClick = { featureFilter = null },
                                    )
                                }
                                items(features) { feature ->
                                    MochiChip(
                                        label = feature,
                                        selected = featureFilter == feature,
                                        onClick = { featureFilter = if (featureFilter == feature) null else feature },
                                    )
                                }
                            }
                            if (hasFilter) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("已启用筛选条件", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { unreadOnly = false; query = ""; featureFilter = null }) { Text("清除筛选") }
                                }
                            }
                        }
                    }
                }
            }
            if (historyEnabled && visibleRecords.isEmpty() && records.isNotEmpty()) {
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        ListItem(
                            leadingContent = { Icon(Icons.Default.Search, null) },
                            headlineContent = { Text("没有符合条件的通知") },
                            supportingContent = { Text(if (unreadOnly) "尝试关闭“只看未读”或清除筛选条件" else "尝试更换关键字或清除筛选条件") },
                            trailingContent = { TextButton(onClick = { unreadOnly = false; query = ""; featureFilter = null }) { Text("重置") } }
                        )
                    }
                }
            } else if (!historyEnabled) {
                // 上面已经给过关闭说明，这里不再重复占位。
            } else if (records.isEmpty()) {
                item { MochiListCard(Modifier.fillMaxWidth()) { ListItem(leadingContent = { Icon(Icons.Default.NotificationsNone, null) }, headlineContent = { Text("暂无通知历史") }, supportingContent = { Text("任务完成、闹钟、天气提醒等会在这里归档") }) } }
            } else {
                fun group(title: String, items: List<NotificationRecordEntity>) {
                    if (items.isEmpty()) return
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                " · ${items.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(items, key = { it.id }) { record ->
                        NotificationRecordCard(
                            record = record,
                            onOpen = {
                                scope.launch {
                                    container.notifications.markRead(record.id)
                                    if (record.route.isNotBlank()) {
                                        // 兼容历史通知里的工具别名（如 tool_music/tool_reader/tool_video），
                                        // 并在路由失效时静默忽略，避免点通知直接崩溃。
                                        val target = runCatching { resolveToolDestination(record.route) }.getOrNull()
                                        if (!target.isNullOrBlank()) {
                                            runCatching { navController.navigate(target) { launchSingleTop = true } }
                                        }
                                    }
                                }
                            },
                            onDelete = { scope.launch { container.notifications.delete(record.id) } }
                        )
                    }
                }
                group("今天", today)
                group("昨天", yesterday)
                group("更早", earlier)
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空通知历史") },
            text = { Text("将删除全部 ${records.size} 条通知记录（含未读），此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch { container.notifications.clear() }
                }) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun NotificationRecordCard(record: NotificationRecordEntity, onOpen: () -> Unit, onDelete: () -> Unit) {
    MochiListCard(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (record.read) Icons.Default.NotificationsNone else Icons.Default.NotificationsActive, null, tint = if (record.read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row { Text(record.title, fontWeight = if (record.read) FontWeight.SemiBold else FontWeight.Bold); Spacer(Modifier.weight(1f)); Text(SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(record.createdAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(record.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(record.feature.ifBlank { "工具箱" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    if (record.route.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Default.ChevronRight, contentDescription = "可跳转到对应功能", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) { Icon(Icons.Default.Close, "删除") }
        }
    }
}