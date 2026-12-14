package com.toolbox.allinone.ui.screens

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.data.db.NotificationRecordEntity
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import com.toolbox.allinone.ui.theme.QfSwitch as Switch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(navController: NavController) {
    val context = LocalContext.current
    val container = remember { AppContainer.from(context) }
    val records by container.notifications.records.collectAsStateWithLifecycle(initialValue = emptyList())
    val unread by container.notifications.unreadCount.collectAsStateWithLifecycle(initialValue = 0)
    var historyEnabled by remember { mutableStateOf(context.getSharedPreferences("toolbox_prefs", 0).getBoolean("notification_history", true)) }
    var unreadOnly by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "通知聚合中心",
                subtitle = if (unread > 0) "$unread 条未读" else "全部已读",
                actions = {
                    TextButton(onClick = { scope.launch { container.notifications.markAllRead() } }, enabled = unread > 0) { Text("全部已读") }
                    IconButton(onClick = { scope.launch { container.notifications.clear() } }) { Icon(Icons.Default.DeleteSweep, "清空历史") }
                }
            )
        }
    ) { padding ->
        val todayStart = remember { java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis }
        val yesterdayStart = todayStart - 24L * 60L * 60L * 1000L
        val visibleRecords = remember(records, unreadOnly) {
            if (unreadOnly) records.filterNot { it.read } else records
        }
        val (today, yesterday, earlier) = remember(visibleRecords, todayStart, yesterdayStart) {
            Triple(
                visibleRecords.filter { it.createdAt >= todayStart },
                visibleRecords.filter { it.createdAt in yesterdayStart until todayStart },
                visibleRecords.filter { it.createdAt < yesterdayStart }
            )
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                NativeSurfaceCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("只记录清风工具箱自己的通知", fontWeight = FontWeight.SemiBold); Text("不会读取其他应用通知，也不需要 NotificationListenerService", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(historyEnabled, { historyEnabled = it; context.getSharedPreferences("toolbox_prefs", 0).edit().putBoolean("notification_history", it).apply() })
                    }
                }
            }
            if (!historyEnabled) {
                item { Text("通知历史记录已关闭。系统通知仍按现有开关工作。", modifier = Modifier.padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else if (records.isNotEmpty()) {
                item {
                    NativeSurfaceCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (unread > 0) "还有 $unread 条没看" else "都看完了",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "今天 ${today.size} 条 · 累计 ${records.size} 条",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilterChip(
                                selected = unreadOnly,
                                onClick = { unreadOnly = !unreadOnly },
                                label = { Text("只看未读") }
                            )
                        }
                    }
                }
            }
            if (historyEnabled && visibleRecords.isEmpty() && records.isNotEmpty() && unreadOnly) {
                item { Text("没有未读通知。", modifier = Modifier.padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else if (!historyEnabled) {
                // 上面已经给过关闭说明，这里不再重复占位。
            } else if (records.isEmpty()) {
                item { NativeSurfaceCard(Modifier.fillMaxWidth()) { ListItem(leadingContent = { Icon(Icons.Default.NotificationsNone, null) }, headlineContent = { Text("暂无通知历史") }, supportingContent = { Text("任务完成、闹钟、天气提醒等会在这里归档") }) } }
            } else {
                fun group(title: String, items: List<NotificationRecordEntity>) {
                    if (items.isEmpty()) return
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                " · ${items.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(items, key = { it.id }) { record -> NotificationRecordCard(record, onOpen = { scope.launch { container.notifications.markRead(record.id); if (record.route.isNotBlank()) navController.navigate(record.route) } }, onDelete = { scope.launch { container.notifications.delete(record.id) } }) }
                }
                group("今天", today)
                group("昨天", yesterday)
                group("更早", earlier)
            }
        }
    }
}

@Composable
private fun NotificationRecordCard(record: NotificationRecordEntity, onOpen: () -> Unit, onDelete: () -> Unit) {
    NativeSurfaceCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(Modifier.fillMaxWidth().padding(14.dp)) {
            Icon(if (record.read) Icons.Default.NotificationsNone else Icons.Default.NotificationsActive, null, tint = if (record.read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row { Text(record.title, fontWeight = if (record.read) FontWeight.SemiBold else FontWeight.Bold); Spacer(Modifier.weight(1f)); Text(SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(record.createdAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(record.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(record.feature.ifBlank { "工具箱" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Close, "删除") }
        }
    }
}
