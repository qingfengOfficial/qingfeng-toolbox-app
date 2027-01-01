package com.toolbox.allinone.automation
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible
import com.toolbox.allinone.ui.rememberQfBackAction

import com.toolbox.allinone.ui.theme.QfTopAppBarBack

import com.toolbox.allinone.ui.theme.QfSurface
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.feel.QfCharacterCounter
import com.toolbox.allinone.feel.countQfCharacters
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.NativeSectionTitle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfSwitch
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField




@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationScreen(navController: NavController) {
    val context = LocalContext.current
    val qfBack = rememberQfBackAction(navController)
    val repository = remember { AutomationRepository(context) }
    var rules by remember { mutableStateOf(repository.load()) }
    var editing by remember { mutableStateOf<AutomationRule?>(null) }
    var pendingDelete by remember { mutableLongStateOf(Long.MIN_VALUE) }

    fun refresh() { rules = repository.load() }
    fun save(rule: AutomationRule) {
        val normalized = repository.save(rule)
        AutomationScheduler.schedule(context, normalized)
        refresh()
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = qfBack,
                title = "自动化",
                actions = { IconButton(onClick = { editing = AutomationRule(repository.newId(), "新自动化") }) { Icon(Icons.Default.AddAlarm, "新建自动化") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = if (LocalQfBottomChromeVisible.current) 104.dp else 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FeatureHero(
                    title = "自动化中心",
                    subtitle = "按时间触发本地通知，可直接跳转到指定功能。无需云端运行。",
                    icon = Icons.Default.AutoMode,
                    eyebrow = "规则 · 条件 · 动作",
                    accent = MaterialTheme.colorScheme.primary
                )
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("后台可靠执行", fontWeight = FontWeight.SemiBold)
                            Text("重启后自动恢复；无精确闹钟权限时降级到系统允许的调度方式。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (rules.isEmpty()) {
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.NotificationsActive, null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp))
                            Text("还没有自动化规则", fontWeight = FontWeight.SemiBold)
                            Text("例如：每天 07:30 提醒查看天气。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { editing = AutomationRule(repository.newId(), "每日提醒") }) { Text("创建第一条") }
                        }
                    }
                }
            } else {
                item { NativeSectionTitle("我的规则", "${rules.size} 条本地规则") }
                items(rules, key = { it.id }) { rule ->
                    AutomationRuleCard(
                        rule = rule,
                        onToggle = { enabled ->
                            repository.setEnabled(rule.id, enabled)?.let { updated ->
                                if (enabled) AutomationScheduler.schedule(context, updated) else AutomationScheduler.cancel(context, rule.id)
                            }
                            refresh()
                        },
                        onEdit = { editing = rule },
                        onDelete = { pendingDelete = rule.id }
                    )
                }
            }
        }
    }

    editing?.let { rule ->
        AutomationEditorDialog(
            initial = rule,
            onDismiss = { editing = null },
            onSave = { result -> save(result); editing = null }
        )
    }

    if (pendingDelete != Long.MIN_VALUE) {
        AlertDialog(
            onDismissRequest = { pendingDelete = Long.MIN_VALUE },
            title = { Text("删除自动化？") },
            text = { Text("删除后会同时取消已经排入系统的任务。") },
            confirmButton = {
                TextButton(onClick = {
                    AutomationScheduler.cancel(context, pendingDelete)
                    repository.delete(pendingDelete)
                    pendingDelete = Long.MIN_VALUE
                    refresh()
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = Long.MIN_VALUE }) { Text("取消") } }
        )
    }
}

@Composable
private fun AutomationRuleCard(rule: AutomationRule, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val repeatText = when {
        rule.repeatDays.isEmpty() -> "仅下一次触发"
        rule.repeatDays.size == 7 -> "每天"
        else -> listOf("一", "二", "三", "四", "五", "六", "日").mapIndexedNotNull { i, text -> if (i + 1 in rule.repeatDays) text else null }.joinToString("、", prefix = "周")
    }
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(rule.name, fontWeight = FontWeight.SemiBold)
                    Text(String.format(Locale.getDefault(), "%02d:%02d · %s", rule.hour, rule.minute, repeatText), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                QfSwitch(checked = rule.enabled, onCheckedChange = onToggle)
            }
            Text(rule.message, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rule.action.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                if (rule.action == AutomationAction.NotifyAndOpen && rule.route.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text("→ ${routeLabel(rule.route)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "编辑") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, "删除") }
            }
            if (rule.lastRunAt > 0L) {
                Text("上次执行 ${SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(rule.lastRunAt))}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutomationEditorDialog(initial: AutomationRule, onDismiss: () -> Unit, onSave: (AutomationRule) -> Unit) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var message by remember(initial.id) { mutableStateOf(initial.message) }
    var hour by remember(initial.id) { mutableStateOf(initial.hour) }
    var minute by remember(initial.id) { mutableStateOf(initial.minute) }
    var repeatDays by remember(initial.id) { mutableStateOf(initial.repeatDays) }
    var action by remember(initial.id) { mutableStateOf(initial.action) }
    var route by remember(initial.id) { mutableStateOf(initial.route) }
    var showTimePicker by remember(initial.id) { mutableStateOf(false) }

    val nameLimit = 40
    val messageLimit = 240
    val nameCount = countQfCharacters(name)
    val messageCount = countQfCharacters(message)
    val nameOver = nameCount > nameLimit
    val messageOver = messageCount > messageLimit
    val valid = name.isNotBlank() && message.isNotBlank() && !nameOver && !messageOver &&
        (action == AutomationAction.Notify || route.isNotBlank())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.name == "新自动化") "创建自动化" else "编辑自动化") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MochiTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { if (nameOver) error("规则名称超出 ${nameCount - nameLimit} 字") },
                        placeholder = "规则名称",
                        singleLine = true,
                    )
                    QfCharacterCounter(text = name, limit = nameLimit)
                }
                OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.fillMaxWidth()) { Text(String.format(Locale.getDefault(), "执行时间 %02d:%02d", hour, minute)) }
                Text("重复日期", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7).forEach { (label, day) ->
                        MochiChip(
                            label = label,
                            selected = day in repeatDays,
                            onClick = { repeatDays = repeatDays.toMutableSet().apply { if (!add(day)) remove(day) } },
                        )
                    }
                }
                Text("不选择日期 = 下一次触发后自动关闭", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    MochiTextField(
                        value = message,
                        onValueChange = { message = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { if (messageOver) error("通知内容超出 ${messageCount - messageLimit} 字") },
                        placeholder = "通知内容",
                        singleLine = false,
                        maxLines = 4,
                    )
                    QfCharacterCounter(text = message, limit = messageLimit)
                }
                Text("动作", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    AutomationAction.entries.forEach { item -> MochiChip(
                        label = item.label,
                        selected = action == item,
                        onClick = { action = item },
                    ) }
                }
                if (action == AutomationAction.NotifyAndOpen) {
                    Text("打开功能", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("天气" to "weather", "计算器" to "tool_calc", "备忘录" to "tool_memo", "文件工具" to "file_tools", "统计" to "statistics", "日志" to "system_logs").forEach { (label, value) ->
                            MochiChip(
                                label = label,
                                selected = route == value,
                                onClick = { route = value },
                            )
                        }
                    }
                    if (route.isBlank()) Text("请选择一个目标功能", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onSave(initial.copy(name = name, message = message, hour = hour, minute = minute, repeatDays = repeatDays, action = action, route = AutomationRoutes.normalize(route))) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(hour, minute, true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("选择执行时间") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    hour = pickerState.hour
                    minute = pickerState.minute
                    showTimePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("取消") } }
        )
    }
}

private fun routeLabel(route: String): String = when (route) {
    "weather" -> "天气"
    "tool_calc" -> "计算器"
    "tool_memo" -> "备忘录"
    "file_tools" -> "文件工具"
    "statistics" -> "统计"
    "system_logs" -> "日志"
    else -> route
}
