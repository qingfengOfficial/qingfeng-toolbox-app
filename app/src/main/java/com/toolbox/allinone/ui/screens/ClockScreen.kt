package com.toolbox.allinone.ui.screens
import androidx.activity.compose.BackHandler
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible

import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfTopAppBar
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfSegmentedTabs
import com.toolbox.allinone.ui.theme.QfQuickAction
import com.toolbox.allinone.ui.theme.QfQuickActionRail
import com.toolbox.allinone.ui.theme.QfMetricGrid
import com.toolbox.allinone.ui.theme.QfMetricItem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.*
import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.platform.LocalContext
import com.toolbox.allinone.notify.StatusNotifier
import com.toolbox.allinone.clock.AlarmScheduler
import com.toolbox.allinone.clock.AlarmItem
import kotlinx.coroutines.launch
import com.toolbox.allinone.data.repository.AlarmRepository
import com.toolbox.allinone.core.permission.ModulePermissionGate
import com.toolbox.allinone.core.permission.PermissionCenter
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSwitch
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator

// ===== 数据模型 =====
data class WorldCity(
    val name: String, val nameEn: String, val tz: String,
    val flag: String, val offset: Int
)


data class LapRecord(val index: Int, val lapTime: Long, val totalTime: Long)

val defaultWorldCities = listOf(
    WorldCity("北京", "Beijing", "Asia/Shanghai", "CN", 8),
    WorldCity("东京", "Tokyo", "Asia/Tokyo", "JP", 9),
    WorldCity("伦敦", "London", "Europe/London", "UK", 0),
    WorldCity("纽约", "New_York", "America/New_York", "US", -5),
    WorldCity("巴黎", "Paris", "Europe/Paris", "FR", 1),
    WorldCity("悉尼", "Sydney", "Australia/Sydney", "AU", 10),
    WorldCity("迪拜", "Dubai", "Asia/Dubai", "AE", 4),
    WorldCity("新加坡", "Singapore", "Asia/Singapore", "SG", 8),
    WorldCity("首尔", "Seoul", "Asia/Seoul", "KR", 9),
    WorldCity("洛杉矶", "Los_Angeles", "America/Los_Angeles", "US", -8),
    WorldCity("莫斯科", "Moscow", "Europe/Moscow", "RU", 3),
    WorldCity("曼谷", "Bangkok", "Asia/Bangkok", "TH", 7),
)

private fun normalizeAlarmIds(source: List<AlarmItem>): List<AlarmItem> {
    val used = HashSet<Long>(source.size)
    var next = System.currentTimeMillis()
    return source.map { item ->
        var id = item.id
        if (id <= 0L || !used.add(id)) {
            do { next++ } while (!used.add(next))
            id = next
        }
        item.copy(id = id)
    }
}

// ===== 主入口 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockScreen() {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("世界时钟", "闹钟", "秒表", "计时器")
    // 子标签返回先回「世界时钟」，再按一次才离开时钟页。
    BackHandler(enabled = tab != 0) { tab = 0 }

    val chromeVisible = LocalQfBottomChromeVisible.current
    // R134：时钟页接入组件库主题桥，闹钟/计时器标签页共用组件库输入框与芯片。
    MochiMaterialTheme(useMochiControls = true) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp).padding(bottom = if (chromeVisible) 84.dp else 0.dp)) {
        QfSegmentedTabs(items = tabs, selectedIndex = tab, onSelected = { tab = it })
        Spacer(Modifier.height(10.dp))
        // Tab 主体占满剩余高度（修复闹钟等列表被头部面板挤出屏幕的问题）
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            when (tab) {
                0 -> WorldClockTab()
                1 -> ModulePermissionGate(PermissionCenter.requirement(PermissionCenter.Module.ALARM)) { AlarmTab() }
                2 -> StopwatchTab()
                3 -> TimerTab()
            }
        }
    }
    }
}

// ==================== 世界时钟 ====================
@Composable
fun WorldClockTab() {
    var cities by remember { mutableStateOf(defaultWorldCities) }
    var currentTime by remember { mutableStateOf(System.currentTimeMillis()) }
    var showAdd by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(1000L - (System.currentTimeMillis() % 1000L)) // 对齐到整秒
        }
    }

    val cal = remember(currentTime) { Calendar.getInstance().apply { timeInMillis = currentTime } }
    val localHour = cal.get(Calendar.HOUR_OF_DAY)
    val localMin = cal.get(Calendar.MINUTE)
    val localSec = cal.get(Calendar.SECOND)
    val localDate = "${cal.get(Calendar.YEAR)}年${cal.get(Calendar.MONTH)+1}月${cal.get(Calendar.DAY_OF_MONTH)}日"
    val dayNames = arrayOf("星期日","星期一","星期二","星期三","星期四","星期五","星期六")
    val localDay = dayNames[cal.get(Calendar.DAY_OF_WEEK) - 1]

    if (showAdd) {
        AddWorldCitySheet(onDismiss = { showAdd = false }, onAdd = { city -> cities = cities + city; showAdd = false })
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 本地大时钟 + 模拟时钟
        item {
            com.toolbox.allinone.ui.theme.QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("本地时间", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    // 模拟时钟
                    AnalogClockComposable(localHour, localMin, localSec)
                    Spacer(Modifier.height(16.dp))
                    // 数字时间
                    Text(
                        "%02d:%02d:%02d".format(localHour, localMin, localSec),
                        fontSize = 48.sp, fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("$localDate $localDay", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        TimeZone.getDefault().displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 世界时钟标题
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("世界时钟", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                FilledTonalIconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Default.Add, "添加城市")
                }
            }
        }

        // 城市列表
        items(cities, key = { "city:${it.name}" }) { city ->
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).timeInMillis
            val localTzOffset = TimeZone.getDefault().rawOffset
            val cityCal = Calendar.getInstance().apply {
                timeInMillis = utc + (city.offset * 3600_000L) + localTzOffset
            }
            val hour = cityCal.get(Calendar.HOUR_OF_DAY)
            val minute = cityCal.get(Calendar.MINUTE)
            val isNight = hour < 6 || hour >= 19

            val diff = city.offset - localTzOffset / 3600_000
            val diffText = if (diff >= 0) "+${diff}h" else "${diff}h"
            val dayDiff = when {
                cityCal.get(Calendar.DAY_OF_YEAR) > cal.get(Calendar.DAY_OF_YEAR) -> "明天"
                cityCal.get(Calendar.DAY_OF_YEAR) < cal.get(Calendar.DAY_OF_YEAR) -> "昨天"
                else -> "今天"
            }

            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 日夜图标
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape)
                            .background(if (isNight) Color(0xFF1A237E).copy(alpha = 0.15f) else Color(0xFFFF9800).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(if (isNight) Icons.Default.DarkMode else Icons.Default.WbSunny, contentDescription = if (isNight) "夜间" else "白天", tint = if (isNight) Color(0xFF3949AB) else Color(0xFFF57C00), modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(city.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Spacer(Modifier.width(4.dp))
                            Text(city.nameEn, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "${cityCal.get(Calendar.MONTH)+1}月${cityCal.get(Calendar.DAY_OF_MONTH)}日 ${
                                arrayOf("周日","周一","周二","周三","周四","周五","周六")[cityCal.get(Calendar.DAY_OF_WEEK) - 1]
                            }  $diffText · $dayDiff",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "%02d:%02d".format(hour, minute),
                        fontSize = 28.sp, fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    IconButton(onClick = { cities = cities - city }, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.Close, "删除", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ==================== 模拟时钟（带数字） ====================
@Composable
fun AnalogClockComposable(hour: Int, minute: Int, second: Int) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    val onSurface = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = Modifier.size(180.dp)) {
        val cx = size.width / 2; val cy = size.height / 2; val r = size.width / 2 - 10
        // 外圈
        drawCircle(color = outline.copy(alpha = 0.12f), radius = r, center = Offset(cx, cy), style = Stroke(3f))
        // 内圈填充
        drawCircle(color = outline.copy(alpha = 0.04f), radius = r - 4, center = Offset(cx, cy))
        // 刻度
        for (i in 0 until 60) {
            val angle = Math.toRadians((i * 6 - 90).toDouble())
            val isMajor = i % 5 == 0
            val isCardinal = i % 15 == 0
            val innerR = if (isCardinal) r - 22 else if (isMajor) r - 16 else r - 8
            val color = when {
                isCardinal -> primary
                isMajor -> onSurface
                else -> outline.copy(alpha = 0.2f)
            }
            val sw = if (isCardinal) 3f else if (isMajor) 2f else 1f
            drawLine(color,
                Offset(cx + innerR * Math.cos(angle).toFloat(), cy + innerR * Math.sin(angle).toFloat()),
                Offset(cx + r * Math.cos(angle).toFloat(), cy + r * Math.sin(angle).toFloat()),
                strokeWidth = sw)
        }
        // 数字
        val textPaint = android.graphics.Paint().apply {
            textSize = 22f; color = onSurface.hashCode(); textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true; typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        for (i in 1..12) {
            val angle = Math.toRadians((i * 30 - 90).toDouble())
            val nr = r - 34
            val tx = cx + nr * Math.cos(angle).toFloat()
            val ty = cy + nr * Math.sin(angle).toFloat() + 8f
            drawContext.canvas.nativeCanvas.drawText(i.toString(), tx, ty, textPaint)
        }
        // 时针
        val hAngle = Math.toRadians(((hour % 12) * 30 + minute * 0.5 - 90).toDouble())
        drawLine(onSurface, Offset(cx, cy),
            Offset(cx + 50 * Math.cos(hAngle).toFloat(), cy + 50 * Math.sin(hAngle).toFloat()),
            strokeWidth = 5f, cap = StrokeCap.Round)
        // 分针
        val mAngle = Math.toRadians((minute * 6 + second * 0.1 - 90).toDouble())
        drawLine(onSurface.copy(alpha = 0.7f), Offset(cx, cy),
            Offset(cx + 68 * Math.cos(mAngle).toFloat(), cy + 68 * Math.sin(mAngle).toFloat()),
            strokeWidth = 3f, cap = StrokeCap.Round)
        // 秒针
        val sAngle = Math.toRadians((second * 6 - 90).toDouble())
        drawLine(primary, Offset(cx, cy),
            Offset(cx + 74 * Math.cos(sAngle).toFloat(), cy + 74 * Math.sin(sAngle).toFloat()),
            strokeWidth = 1.5f, cap = StrokeCap.Round)
        // 中心圆
        drawCircle(primary, radius = 5f, center = Offset(cx, cy))
        drawCircle(Color.White, radius = 2.5f, center = Offset(cx, cy))
    }
}

// ==================== 闹钟（MIUI风格） ====================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmTab() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    val repository = remember { AlarmRepository(context) }
    val scope = rememberCoroutineScope()
    val default = remember {
        normalizeAlarmIds(listOf(
            AlarmItem(hour = 7, minute = 0, label = "起床", repeatDays = listOf(1,2,3,4,5)),
            AlarmItem(hour = 12, minute = 0, label = "午休", enabled = false, repeatDays = listOf(1,2,3,4,5,6,7)),
            AlarmItem(hour = 22, minute = 30, label = "睡觉", repeatDays = listOf(1,2,3,4,5,6,7)),
        ))
    }
    var alarms by remember { mutableStateOf(default) }
    var storageReady by remember { mutableStateOf(false) }
    var alarmError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching {
            val loaded = repository.load()
            val normalized = normalizeAlarmIds(loaded)
            if (normalized != loaded) repository.saveAll(normalized)
            alarms = if (normalized.isEmpty()) {
                val def = normalizeAlarmIds(default)
                repository.saveAll(def)
                def
            } else normalized
            storageReady = true
            alarmError = null
            com.toolbox.allinone.core.AppLogger.i(context, "Clock", "room load alarms count=${alarms.size}")
        }.onFailure { e ->
            storageReady = true
            alarmError = e.message ?: e.javaClass.simpleName
            com.toolbox.allinone.core.AppLogger.e(context, "Clock", "room load alarms failed", e)
        }
    }

    LaunchedEffect(alarms, storageReady) {
        if (!storageReady) return@LaunchedEffect
        runCatching {
            repository.saveAll(alarms)
            val scheduleResults = AlarmScheduler.rescheduleAll(context, alarms)
            alarmError = when {
                scheduleResults.any { it == com.toolbox.allinone.clock.AlarmScheduleResult.FAILED } ->
                    "部分闹钟未能安排，请检查系统权限或日志"
                scheduleResults.any { it == com.toolbox.allinone.clock.AlarmScheduleResult.SCHEDULED_INEXACT } ->
                    "系统未授予精确闹钟权限，部分提醒可能延迟响铃"
                else -> null
            }
        }.onFailure { e ->
            alarmError = e.message ?: e.javaClass.simpleName
            com.toolbox.allinone.core.AppLogger.e(context, "Clock", "room persist/schedule failed", e)
        }
    }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingAlarm by remember { mutableStateOf<AlarmItem?>(null) }

    if (showAddDialog || editingAlarm != null) {
        AlarmEditDialog(
            initial = editingAlarm,
            onDismiss = { showAddDialog = false; editingAlarm = null },
            onSave = { alarm ->
                val editing = editingAlarm
                if (editing != null) {
                    alarms = alarms.map { if (it.id == editing.id) alarm.copy(id = editing.id, enabled = it.enabled) else it }
                } else {
                    val usedIds = alarms.mapTo(HashSet()) { it.id }
                    var newId = alarm.id
                    if (newId <= 0L || !usedIds.add(newId)) {
                        newId = System.currentTimeMillis()
                        while (!usedIds.add(newId)) newId++
                    }
                    alarms = alarms + alarm.copy(id = newId)
                }
                showAddDialog = false; editingAlarm = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 标题
        item {
            if (alarmError != null) {
                MochiChip(
                    label = "闹钟提示：${alarmError}",
                    selected = false,
                    onClick = { alarmError = null },
                    leadingIcon = { Icon(Icons.Default.Warning, null, modifier = Modifier.size(16.dp)) }
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("闹钟", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val now = Calendar.getInstance()
                    val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                    val nextAlarm = alarms.filter { it.enabled }.minByOrNull {
                        val m = it.hour * 60 + it.minute
                        val delta = (m - nowMinutes + 1440) % 1440
                        if (delta == 0) 1440 else delta
                    }
                    if (nextAlarm != null) {
                        Text("下次响铃 ${nextAlarm.timeText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                FilledTonalButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("添加")
                }
            }
        }

        // 闹钟列表
        items(alarms, key = { it.id }) { alarm ->
            ElevatedCard(
                modifier = Modifier.fillMaxWidth().clickable { editingAlarm = alarm },
                colors = if (!alarm.enabled) CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                         else CardDefaults.elevatedCardColors()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            alarm.timeText,
                            fontSize = 40.sp, fontWeight = FontWeight.Light,
                            fontFamily = FontFamily.Monospace,
                            color = if (alarm.enabled) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (alarm.label.isNotBlank()) {
                                Text(alarm.label, style = MaterialTheme.typography.bodyMedium,
                                    color = if (alarm.enabled) MaterialTheme.colorScheme.onSurfaceVariant
                                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(alarm.repeatText, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            if (alarm.vibrate) {
                                Icon(Icons.Default.Vibration, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.outline)
                                Spacer(Modifier.width(4.dp))
                            }
                            Icon(Icons.Default.MusicNote, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.outline)
                            Spacer(Modifier.width(2.dp))
                            Text(alarm.ringtone, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                    QfSwitch(
                        checked = alarm.enabled,
                        onCheckedChange = { checked ->
                            alarms = alarms.map { if (it.id == alarm.id) it.copy(enabled = checked) else it }
                        }
                    )
                    IconButton(onClick = {
                        alarms = alarms.filterNot { it.id == alarm.id }
                        scope.launch { runCatching { repository.delete(alarm.id) }.onFailure { e ->
                            alarmError = e.message ?: e.javaClass.simpleName
                        } }
                    }) { Icon(Icons.Default.DeleteOutline, "删除") }
                }
            }
        }

        // 底部提示
        item {
            Spacer(Modifier.height(8.dp))
            Text(
                "点击闹钟可编辑 · 滑动开关可启用/禁用",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ===== 闹钟编辑弹窗 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditDialog(initial: AlarmItem?, onDismiss: () -> Unit, onSave: (AlarmItem) -> Unit) {
    var hour by remember { mutableIntStateOf(initial?.hour ?: 8) }
    var minute by remember { mutableIntStateOf(initial?.minute ?: 0) }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var repeatDays by remember { mutableStateOf(initial?.repeatDays?.toSet() ?: emptySet()) }
    var vibrate by remember { mutableStateOf(initial?.vibrate ?: true) }
    var snoozeMinutes by remember { mutableIntStateOf(initial?.snoozeMinutes ?: 5) }
    val dayLabels = listOf("一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5, "六" to 6, "日" to 7)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial != null) "编辑闹钟" else "新建闹钟") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // 时间选择
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 小时
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { hour = (hour + 1) % 24 }) { Icon(Icons.Default.KeyboardArrowUp, null) }
                        Text("%02d".format(hour), fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        IconButton(onClick = { hour = (hour + 23) % 24 }) { Icon(Icons.Default.KeyboardArrowDown, null) }
                    }
                    Text(" : ", fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    // 分钟
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { minute = (minute + 1) % 60 }) { Icon(Icons.Default.KeyboardArrowUp, null) }
                        Text("%02d".format(minute), fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        IconButton(onClick = { minute = (minute + 59) % 60 }) { Icon(Icons.Default.KeyboardArrowDown, null) }
                    }
                }

                // 标签
                MochiTextField(
                    value = label, onValueChange = { label = it },
                    placeholder = "标签（如：起床、开会...）",
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )

                // 重复
                Text("重复", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    dayLabels.forEach { (name, day) ->
                        val selected = day in repeatDays
                        Box(
                            modifier = Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { repeatDays = if (selected) repeatDays - day else repeatDays + day },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(name, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // 振动
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("振动", modifier = Modifier.weight(1f))
                    QfSwitch(checked = vibrate, onCheckedChange = { vibrate = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("贪睡", modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { snoozeMinutes = if (snoozeMinutes >= 30) 5 else snoozeMinutes + 5 }) {
                        Text("${snoozeMinutes} 分钟")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(AlarmItem(
                    id = initial?.id ?: 0L,
                    hour = hour, minute = minute, label = label,
                    repeatDays = repeatDays.toList().sorted(),
                    vibrate = vibrate, snoozeMinutes = snoozeMinutes
                ))
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

// ==================== 秒表（MIUI风格） ====================
@Composable
fun StopwatchTab() {
    var running by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var startTime by remember { mutableLongStateOf(0L) }
    var laps by remember { mutableStateOf(listOf<LapRecord>()) }
    var lastLapTime by remember { mutableLongStateOf(0L) }

    LaunchedEffect(running) {
        while (running) {
            // 单调钟：用户改系统时间不影响秒表计时（评审 P2-3）
            elapsed = SystemClock.elapsedRealtime() - startTime
            delay(50) // 50ms 更新一次，足够流畅且节省性能
        }
    }

    fun formatMs(ms: Long): String {
        val h = ms / 3600000; val m = (ms % 3600000) / 60000
        val s = (ms % 60000) / 1000; val cs = (ms % 1000) / 10
        return if (h > 0) "%d:%02d:%02d.%02d".format(h, m, s, cs)
        else "%02d:%02d.%02d".format(m, s, cs)
    }

    val progress = remember(elapsed) { ((elapsed % 60000) / 60000f) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))

        // 环形进度 + 时间
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
            CircularProgressIndicator(
                progress = com.toolbox.allinone.ui.animation.safeProgress(progress),
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 6.dp,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                color = MaterialTheme.colorScheme.primary
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    formatMs(elapsed),
                    fontSize = 44.sp, fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
                if (laps.isNotEmpty()) {
                    Text("第${laps.size}圈", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(32.dp))

        // 控制按钮
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            if (running) {
                // 计次按钮
                FilledTonalButton(
                    onClick = {
                        val lapTime = elapsed - lastLapTime
                        laps = listOf(LapRecord(laps.size + 1, lapTime, elapsed)) + laps
                        lastLapTime = elapsed
                    },
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape
                ) {
                    Icon(Icons.Default.Flag, null, modifier = Modifier.size(28.dp))
                }
                // 停止按钮
                Button(
                    onClick = { running = false },
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Stop, null, modifier = Modifier.size(28.dp))
                }
            } else {
                if (elapsed > 0) {
                    OutlinedButton(
                        onClick = { elapsed = 0; laps = emptyList(); lastLapTime = 0 },
                        modifier = Modifier.size(72.dp), shape = CircleShape
                    ) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(28.dp))
                    }
                }
                Button(
                    onClick = { startTime = SystemClock.elapsedRealtime() - elapsed; running = true },
                    modifier = Modifier.size(72.dp), shape = CircleShape
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(30.dp))
                }
            }
        }

        // 计次列表
        if (laps.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("圈数", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("分段", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text("总计", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
            Divider(modifier = Modifier.padding(vertical = 4.dp))
            LazyColumn {
                items(laps, key = { it.index }) { lap ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("第${lap.index}圈", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(formatMs(lap.lapTime), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text(formatMs(lap.totalTime), fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    }
                }
            }
        }
    }
}

// ==================== 计时器（MIUI风格） ====================
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TimerTab() {
    val context = LocalContext.current
    var totalSeconds by remember { mutableIntStateOf(300) }
    var remaining by remember { mutableIntStateOf(300) }
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var startTime by remember { mutableLongStateOf(0L) }
    var showCustomInput by remember { mutableStateOf(false) }
    var customH by remember { mutableStateOf("0") }
    var customM by remember { mutableStateOf("5") }
    var customS by remember { mutableStateOf("0") }

    LaunchedEffect(running) {
        while (running && remaining > 0) {
            val elapsed = ((SystemClock.elapsedRealtime() - startTime) / 1000).toInt()
            remaining = (totalSeconds - elapsed).coerceAtLeast(0)
            if (remaining <= 0) { running = false; finished = true; StatusNotifier.show(context, "计时完成", "设定的计时器已经结束", 7201, StatusNotifier.Feature.ALARM) }
            // 【性能】降频：显示是秒级，无需 100ms 轮询（每帧重组页面）。
            // 每次算好到下一秒边界的精确时长再睡，剩余 1s 时也不拖沓。
            val msIntoSecond = (SystemClock.elapsedRealtime() - startTime) % 1000L
            delay(if (msIntoSecond == 0L) 1000L else 1000L - msIntoSecond)
        }
    }

    if (showCustomInput) {
        AlertDialog(
            onDismissRequest = { showCustomInput = false },
            title = { Text("自定义时间") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MochiTextField(value = customH, onValueChange = { customH = it.filter { c -> c.isDigit() } },
                        placeholder = "时", modifier = Modifier.weight(1f), singleLine = true)
                    Text(":")
                    MochiTextField(value = customM, onValueChange = { customM = it.filter { c -> c.isDigit() } },
                        placeholder = "分", modifier = Modifier.weight(1f), singleLine = true)
                    Text(":")
                    MochiTextField(value = customS, onValueChange = { customS = it.filter { c -> c.isDigit() } },
                        placeholder = "秒", modifier = Modifier.weight(1f), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val h = customH.toIntOrNull() ?: 0
                    val m = customM.toIntOrNull() ?: 0
                    val s = customS.toIntOrNull() ?: 0
                    val total = h * 3600 + m * 60 + s
                    if (total > 0) { totalSeconds = total; remaining = total; running = false; finished = false }
                    showCustomInput = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showCustomInput = false }) { Text("取消") } }
        )
    }

    val presets = listOf(
        60 to "1分钟", 180 to "3分钟", 300 to "5分钟", 600 to "10分钟",
        900 to "15分钟", 1800 to "30分钟", 3600 to "1小时", 7200 to "2小时"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))

        // 环形进度
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
            val progress = if (totalSeconds > 0) remaining.toFloat() / totalSeconds else 0f
            val progressColor = when {
                finished -> MaterialTheme.colorScheme.error
                running -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
            CircularProgressIndicator(
                progress = com.toolbox.allinone.ui.animation.safeProgress(progress),
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 8.dp,
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (finished) {
                    Icon(Icons.Default.Alarm, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(4.dp))
                    Text("时间到！", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                } else {
                    val h = remaining / 3600; val m = (remaining % 3600) / 60; val s = remaining % 60
                    if (h > 0) {
                        Text("%d:%02d:%02d".format(h, m, s), fontSize = 36.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    } else {
                        Text("%02d:%02d".format(m, s), fontSize = 44.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    if (running) Text("剩余", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // 快捷预设
        Text("快捷设置", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))

        // 网格布局
        for (rowIdx in 0..1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val row = if (rowIdx == 0) presets.take(4) else presets.drop(4)
                row.forEach { (sec, label) ->
                    val selected = totalSeconds == sec && !running
                    MochiChip(
                        label = label,
                        selected = selected,
                        onClick = { totalSeconds = sec; remaining = sec; running = false; finished = false },
                        modifier = Modifier.weight(1f)
                    )
                }
                // 补齐空位
                if (row.size < 4) {
                    repeat(4 - row.size) {
                        MochiChip(
                            label = "自定义",
                            selected = false,
                            onClick = { showCustomInput = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Spacer(Modifier.height(24.dp))

        // 控制按钮
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (running) {
                OutlinedButton(onClick = { running = false }, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.Pause, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp)); Text("暂停")
                }
                Button(onClick = { running = false; remaining = totalSeconds; finished = false },
                    modifier = Modifier.height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Text("取消")
                }
            } else if (finished) {
                Button(onClick = { remaining = totalSeconds; finished = false }, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp)); Text("重新开始")
                }
            } else if (remaining < totalSeconds && remaining > 0) {
                OutlinedButton(onClick = { remaining = totalSeconds }, modifier = Modifier.height(48.dp)) {
                    Text("重置")
                }
                Button(onClick = { startTime = SystemClock.elapsedRealtime() - (totalSeconds - remaining) * 1000L; running = true },
                    modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp)); Text("继续")
                }
            } else {
                Button(
                    onClick = { startTime = SystemClock.elapsedRealtime(); running = true; finished = false },
                    modifier = Modifier.height(48.dp).fillMaxWidth(0.5f)
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(4.dp)); Text("开始", fontSize = 16.sp)
                }
            }
        }
    }
}

// ==================== 添加城市 ====================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWorldCitySheet(onDismiss: () -> Unit, onAdd: (WorldCity) -> Unit) {
    var query by remember { mutableStateOf("") }
    val allCities = defaultWorldCities
    val filtered = remember(query) {
        if (query.isBlank()) allCities
        else allCities.filter { it.name.contains(query, true) || it.nameEn.contains(query, true) }
    }
    BackHandler(onBack = onDismiss)

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            QfTopAppBar(
                title = { Text("添加城市") },
                navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.ArrowBack, "返回") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).padding(bottom = if (LocalQfBottomChromeVisible.current) 84.dp else 0.dp)) {
            MochiTextField(
                value = query, onValueChange = { query = it },
                placeholder = "搜索城市",
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                leading = { Icon(Icons.Default.Search, null) }
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn {
                items(filtered, key = { "world:${it.name}" }) { city ->
                    ListItem(
                        headlineContent = { Text("${city.flag}  ${city.name}") },
                        supportingContent = { Text("${city.nameEn} · UTC${if (city.offset >= 0) "+" else ""}${city.offset}") },
                        modifier = Modifier.clickable { onAdd(city) }
                    )
                }
            }
        }
    }
}
