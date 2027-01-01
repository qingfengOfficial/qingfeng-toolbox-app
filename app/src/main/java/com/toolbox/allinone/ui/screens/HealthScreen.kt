package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible
import com.toolbox.allinone.ui.rememberQfBackAction

import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.QfSegmentedTabs
import com.toolbox.allinone.ui.theme.QfSurface

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.toolbox.allinone.core.permission.ModulePermissionGate
import com.toolbox.allinone.core.permission.PermissionCenter
import com.toolbox.allinone.health.StepCounterService
import com.toolbox.allinone.health.HealthMetricsStore
import com.toolbox.allinone.ui.animation.QfAnimatedProgress
import com.toolbox.allinone.health.WaterIntakeStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSwitch
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthScreen(navController: NavController) {
    val qfBack = rememberQfBackAction(navController)
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("计步", "喝水", "睡眠", "BMI")
    // 子标签返回先回「计步」，再按一次才离开健康页。
    BackHandler(enabled = selectedTab != 0) { selectedTab = 0 }
    val tabStateHolder = rememberSaveableStateHolder()

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("健康工具", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { IconButton(onClick = qfBack) { Icon(Icons.Default.ArrowBack, "返回") } }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(bottom = if (LocalQfBottomChromeVisible.current) 84.dp else 0.dp)) {
            QfSegmentedTabs(items = tabs, selectedIndex = selectedTab, onSelected = { selectedTab = it })
            Text(
                "计步、饮水、睡眠和 BMI 都只保存在本机；切换标签不会清空当前输入。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
            Spacer(Modifier.height(8.dp))
            // Keep the tab body structurally stable to avoid AnimatedContent/Lookahead re-entry crashes.
            // rememberSaveableStateHolder preserves water/sleep/BMI inputs when the tab body leaves composition.
            tabStateHolder.SaveableStateProvider(selectedTab) {
                when (selectedTab) {
                    0 -> ModulePermissionGate(PermissionCenter.requirement(PermissionCenter.Module.STEPS)) { StepCounterTab() }
                    1 -> WaterTrackerTab()
                    2 -> SleepTrackerTab()
                    3 -> BmiCalculatorTab()
                }
            }
        }
    }
}

@Composable
fun StepCounterTab() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    var steps by remember { mutableIntStateOf(prefs.getInt("step_count", 0)) }
    var goal by remember { mutableIntStateOf(prefs.getInt("step_goal", 8000)) }
    var running by remember { mutableStateOf(prefs.getBoolean("step_service_enabled", false)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted || Build.VERSION.SDK_INT < 29) {
            runCatching { StepCounterService.start(context) }
            running = prefs.getBoolean("step_service_enabled", false)
        }
    }

    LaunchedEffect(Unit) {
        running = prefs.getBoolean("step_service_enabled", false)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(running, lifecycleOwner) {
        if (!running) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive && running) {
                steps = prefs.getInt("step_count", 0)
                if (!prefs.getBoolean("step_service_enabled", false)) {
                    running = false
                    break
                }
                delay(1000)
            }
        }
    }
    LaunchedEffect(goal) { prefs.edit().putInt("step_goal", goal).apply() }

    val progress = (steps.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f)
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            QfSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DirectionsWalk, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("今日步数", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("目标 $goal 步", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("$steps", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(108.dp)) {
                            CircularProgressIndicator(progress = { com.toolbox.allinone.ui.animation.safeProgress(progress) }, modifier = Modifier.fillMaxSize(), strokeWidth = 10.dp, trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("目标", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("今天已经走了", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$steps 步", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("还差 ${(goal - steps).coerceAtLeast(0)} 步达到目标", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                HealthMetric("距离", "%.2f km".format(prefs.getFloat("step_distance_km", steps * 0.0007f)), Modifier.weight(1f))
                HealthMetric("活动", "${prefs.getInt("step_active_minutes", steps / 100)} 分钟", Modifier.weight(1f))
                HealthMetric("消耗", "%.0f kcal".format(prefs.getFloat("step_calories", steps * 0.04f)), Modifier.weight(1f))
            }
        }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    leadingContent = { Icon(if (running) Icons.Default.PauseCircle else Icons.Default.PlayCircle, null) },
                    headlineContent = { Text(if (running) "正在计步" else "开始记录") },
                    supportingContent = { Text(if (running) "保持应用后台服务运行即可累计步数" else "需要身体活动权限") },
                    trailingContent = {
                        FilledTonalButton(onClick = {
                            if (running) {
                                running = false
                                StepCounterService.stop(context)
                            } else if (Build.VERSION.SDK_INT >= 29 && androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            } else {
                                runCatching { StepCounterService.start(context) }
                                running = prefs.getBoolean("step_service_enabled", false)
                            }
                        }) { Text(if (running) "停止" else "开始") }
                    }
                )
            }
        }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    leadingContent = { Icon(Icons.Default.Flag, null) },
                    headlineContent = { Text("每日目标") },
                    supportingContent = { Text("每次调整 1000 步") },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { goal = (goal - 1000).coerceAtLeast(1000) }) { Icon(Icons.Default.Remove, "减少目标步数") }
                            Text("$goal", fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = { goal += 1000 }) { Icon(Icons.Default.Add, "增加目标步数") }
                        }
                    }
                )
            }
        }
        item {
            OutlinedButton(onClick = {
                StepCounterService.resetToday(context)
                steps = 0
                prefs.edit().putInt("step_count", 0).putFloat("step_calories", 0f)
                    .putFloat("step_distance_km", 0f).putInt("step_active_minutes", 0).apply()
                com.toolbox.allinone.widget.WidgetRefresh.saveSteps(context, 0, goal)
            }, modifier = Modifier.fillMaxWidth()) { Text("重置今日步数") }
        }
    }
}

@Composable
private fun HealthMetric(title: String, value: String, modifier: Modifier) {
    QfSurface(modifier.heightIn(min = 76.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun WaterTrackerTab() {
    val context = LocalContext.current
    val initial = remember(context) { WaterIntakeStore.load(context) }
    var cups by rememberSaveable { mutableIntStateOf(initial.cups) }
    var goal by rememberSaveable { mutableIntStateOf(initial.goal) }
    var reminder by rememberSaveable { mutableStateOf(initial.reminderEnabled) }
    var reminderMessage by rememberSaveable { mutableStateOf("") }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            reminder = true
            reminderMessage = "已开启饮水提醒"
        } else {
            reminder = false
            reminderMessage = "未授予通知权限，饮水提醒未开启；可在系统设置中允许通知后重试。"
        }
    }
    LaunchedEffect(cups) { WaterIntakeStore.saveCups(context, cups) }
    LaunchedEffect(goal) { WaterIntakeStore.saveGoal(context, goal) }
    LaunchedEffect(reminder) { WaterIntakeStore.setReminder(context, reminder) }
    val progress = (cups.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f)
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WaterDrop, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("今日饮水", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("$cups / $goal 杯 · 目标 ${goal * 250} ml", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${cups * 250} ml", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    QfAnimatedProgress(progress = progress, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(150, 250, 500).forEach { ml ->
                            OutlinedButton(
                                onClick = { cups = (cups + if (ml == 500) 2 else 1).coerceAtMost(goal + 4) },
                                modifier = Modifier.weight(1f),
                            ) { Text(if (ml == 500) "500ml" else "${ml}ml") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (cups >= goal) "今日目标已完成" else "还差 ${goal - cups} 杯",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (cups >= goal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { cups = 0 }, enabled = cups > 0) { Text("清零") }
                    }
                }
            }
        }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    leadingContent = { Icon(Icons.Default.NotificationsNone, null) },
                    headlineContent = { Text("饮水提醒") },
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(if (reminder) "每 2 小时提醒一次；系统可能因省电策略延后" else "开启后每 2 小时提醒喝水")
                            if (reminderMessage.isNotBlank()) {
                                Text(reminderMessage, style = MaterialTheme.typography.labelSmall, color = if (reminder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    },
                    trailingContent = {
                        QfSwitch(
                            checked = reminder,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= 33 && !PermissionCenter.notificationsAllowed(context)) {
                                    if (PermissionCenter.isPermanentlyDenied(context, android.Manifest.permission.POST_NOTIFICATIONS)) {
                                        PermissionCenter.openNotificationSettings(context)
                                    } else {
                                        PermissionCenter.markPermissionRequested(context, android.Manifest.permission.POST_NOTIFICATIONS)
                                        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    reminder = enabled
                                    reminderMessage = if (enabled) "已开启饮水提醒" else "已关闭饮水提醒"
                                }
                            },
                        )
                    }
                )
            }
        }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    leadingContent = { Icon(Icons.Default.Flag, null) },
                    headlineContent = { Text("每日目标") },
                    supportingContent = { Text("按每杯 250 ml 计算；建议按个人情况调整") },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { goal = (goal - 1).coerceAtLeast(1) }) { Icon(Icons.Default.Remove, null) }
                            Text("$goal", fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = { goal = (goal + 1).coerceAtMost(20) }) { Icon(Icons.Default.Add, null) }
                        }
                    }
                )
            }
        }
        item { Text("饮水记录仅保存在本机，按自然日自动归零；不替代医疗建议。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun SleepTrackerTab() {
    val context = LocalContext.current
    var sleepMinutes by rememberSaveable { mutableIntStateOf(HealthMetricsStore.sleepMinutes(context)) }
    LaunchedEffect(sleepMinutes) { HealthMetricsStore.saveSleepMinutes(context, sleepMinutes) }
    val hours = sleepMinutes / 60
    val minutes = sleepMinutes % 60
    val statusColor = when {
        sleepMinutes < 7 * 60 -> MaterialTheme.colorScheme.tertiary
        sleepMinutes <= 9 * 60 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Bedtime, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("睡眠时长", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text("$hours 小时 ${minutes} 分", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    QfAnimatedProgress(
                        progress = (sleepMinutes.toFloat() / (9 * 60).toFloat()).coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        when {
                            sleepMinutes < 7 * 60 -> "偏少 · 建议成年人保持 7–9 小时"
                            sleepMinutes <= 9 * 60 -> "处于常见成年人推荐范围附近"
                            else -> "偏多 · 建议结合作息与身体状态调整"
                        },
                        color = statusColor,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    leadingContent = { Icon(Icons.Default.Schedule, null) },
                    headlineContent = { Text("睡眠时长") },
                    supportingContent = { Text("使用 15 分钟为步长 · 自动保存在本机") },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { sleepMinutes = (sleepMinutes - 15).coerceAtLeast(0) }) { Icon(Icons.Default.Remove, null) }
                            Text("$hours:${minutes.toString().padStart(2, '0')}", fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = { sleepMinutes = (sleepMinutes + 15).coerceAtMost(24 * 60) }) { Icon(Icons.Default.Add, null) }
                        }
                    }
                )
            }
        }
        item { Text("睡眠记录仅用于个人记录，不替代医疗建议。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun BmiCalculatorTab() {
    val context = LocalContext.current
    var height by rememberSaveable { mutableStateOf(HealthMetricsStore.heightCm(context).toString().removeSuffix(".0")) }
    var weight by rememberSaveable { mutableStateOf(HealthMetricsStore.weightKg(context).toString().removeSuffix(".0")) }
    LaunchedEffect(height, weight) {
        HealthMetricsStore.saveBody(context, height.toFloatOrNull(), weight.toFloatOrNull())
    }
    val h = height.toFloatOrNull()?.div(100f)
    val w = weight.toFloatOrNull()
    val bmi = if (h != null && h > 0 && w != null) w / (h * h) else null
    val bmiColor = when {
        bmi == null -> MaterialTheme.colorScheme.onSurfaceVariant
        bmi < 18.5f -> MaterialTheme.colorScheme.tertiary
        bmi < 24f -> MaterialTheme.colorScheme.primary
        bmi < 28f -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("BMI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    MochiTextField(
                        value = height,
                        onValueChange = { height = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "身高（cm）",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = weight,
                        onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "体重（kg）",
                        singleLine = true,
                    )
                }
            }
        }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        bmi?.let { "BMI %.1f".format(it) } ?: "请输入有效数据",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = bmiColor,
                    )
                    Text(bmi?.let { bmiLabel(it) } ?: "结果会随输入实时更新", color = bmiColor)
                    if (bmi != null && h != null) {
                        Text(
                            "参考体重范围 %.1f–%.1f kg".format(18.5f * h * h, 23.9f * h * h),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("BMI 只是粗略参考，不替代体脂率、腰围或专业医疗判断。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun bmiLabel(value: Float): String = when {
    value < 18.5f -> "偏低"
    value < 24f -> "正常范围"
    value < 28f -> "偏高"
    else -> "较高"
}
