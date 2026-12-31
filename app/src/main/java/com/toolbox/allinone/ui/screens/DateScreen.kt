package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfTopAppBar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSwitch
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.material3.MochiMaterialTheme

private val qfDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val qfChineseWeekdays = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

private fun parseQfDate(raw: String): LocalDate? =
    runCatching { LocalDate.parse(raw.trim(), qfDateFormatter) }.getOrNull()

private fun qfDateText(date: LocalDate): String = date.format(qfDateFormatter)

private fun qfWeekday(date: LocalDate): String = qfChineseWeekdays[date.dayOfWeek.value - 1]

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateScreen(navController: NavController) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("日期间隔", "日期加减", "年龄生日", "工作日", "日期信息")

    // R134：日期计算页接入组件库主题桥，快捷芯片与日期输入统一改用组件库。
    MochiMaterialTheme(useMochiControls = true) {
    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("日期计算") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(label) }
                    )
                }
            }
            when (tab) {
                0 -> DateDiffSection()
                1 -> DateAddSection()
                2 -> AgeSection()
                3 -> WorkdaySection()
                else -> DateInfoSection()
            }
        }
    }
    }
}

@Composable
private fun DateDiffSection() {
    var startStr by remember { mutableStateOf(qfDateText(LocalDate.now().minusDays(30))) }
    var endStr by remember { mutableStateOf(qfDateText(LocalDate.now())) }
    var result by remember { mutableStateOf<DateDiffResult?>(null) }
    var error by remember { mutableStateOf("") }

    fun calculate() {
        val start = parseQfDate(startStr)
        val end = parseQfDate(endStr)
        if (start == null || end == null) {
            error = "请使用 yyyy-MM-dd 格式"
            result = null
            return
        }
        error = ""
        val earlier = minOf(start, end)
        val later = maxOf(start, end)
        val totalDays = ChronoUnit.DAYS.between(earlier, later)
        val period = Period.between(earlier, later)
        result = DateDiffResult(
            start = start,
            end = end,
            reversed = end.isBefore(start),
            totalDays = totalDays,
            years = period.years,
            months = period.months,
            days = period.days,
            weeks = totalDays / 7,
            remainderDays = totalDays % 7,
            weekdays = countWeekdays(earlier, later, includeEnd = false),
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            DateInput("起始日期", startStr) { startStr = it }
        }
        item {
            DateInput("结束日期", endStr) { endStr = it }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiChip(label = "近 30 天", selected = false, onClick = { startStr = qfDateText(LocalDate.now().minusDays(30)) })
                MochiChip(label = "本月 1 日", selected = false, onClick = { startStr = qfDateText(LocalDate.now().withDayOfMonth(1)) })
                MochiChip(label = "今天", selected = false, onClick = { endStr = qfDateText(LocalDate.now()) })
                MochiChip(label = "清空", selected = false, onClick = { startStr = ""; endStr = ""; result = null; error = "" })
            }
        }
        item {
            if (error.isNotBlank()) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { calculate() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Calculate, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("计算间隔")
            }
        }
        result?.let { value ->
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            if (value.reversed) "结束日期早于起始日期" else "两个日期之间",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${value.totalDays} 天",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "${qfDateText(value.start)} ${qfWeekday(value.start)} → ${qfDateText(value.end)} ${qfWeekday(value.end)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    MetricRow("按年月日拆分", "${value.years} 年 ${value.months} 个月 ${value.days} 天")
                    MetricRow("按周换算", "${value.weeks} 周 ${value.remainderDays} 天")
                    MetricRow("工作日（不含首尾）", "${value.weekdays} 天")
                    MetricRow("总小时", "${value.totalDays * 24} 小时")
                    MetricRow("总分钟", "${value.totalDays * 24 * 60} 分钟")
                    MetricRow("含首尾共", "${value.totalDays + 1} 天")
                }
            }
        }
        item {
            Text(
                "间隔按自然日计算；工作日只排除周六、周日，不包含法定节假日与调休。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class DateDiffResult(
    val start: LocalDate,
    val end: LocalDate,
    val reversed: Boolean,
    val totalDays: Long,
    val years: Int,
    val months: Int,
    val days: Int,
    val weeks: Long,
    val remainderDays: Long,
    val weekdays: Long,
)

@Composable
private fun DateAddSection() {
    var baseStr by remember { mutableStateOf(qfDateText(LocalDate.now())) }
    var years by remember { mutableStateOf("0") }
    var months by remember { mutableStateOf("0") }
    var weeks by remember { mutableStateOf("0") }
    var days by remember { mutableStateOf("30") }
    var result by remember { mutableStateOf<LocalDate?>(null) }
    var error by remember { mutableStateOf("") }

    fun calculate(direction: Int) {
        val base = parseQfDate(baseStr)
        if (base == null) {
            error = "基准日期格式错误"
            result = null
            return
        }
        val y = years.toIntOrNull() ?: 0
        val m = months.toIntOrNull() ?: 0
        val w = weeks.toIntOrNull() ?: 0
        val d = days.toIntOrNull() ?: 0
        if (listOf(y, m, w, d).any { it < 0 }) {
            error = "增量不能为负数；用“往前减”按钮控制方向"
            result = null
            return
        }
        error = ""
        result = base
            .plusYears((y * direction).toLong())
            .plusMonths((m * direction).toLong())
            .plusWeeks((w * direction).toLong())
            .plusDays((d * direction).toLong())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { DateInput("基准日期", baseStr) { baseStr = it } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("年", years, Modifier.weight(1f)) { years = it }
                NumberField("月", months, Modifier.weight(1f)) { months = it }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("周", weeks, Modifier.weight(1f)) { weeks = it }
                NumberField("天", days, Modifier.weight(1f)) { days = it }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiChip(label = "+30 天", selected = false, onClick = { years = "0"; months = "0"; weeks = "0"; days = "30" })
                MochiChip(label = "+1 月", selected = false, onClick = { years = "0"; months = "1"; weeks = "0"; days = "0" })
                MochiChip(label = "+1 年", selected = false, onClick = { years = "1"; months = "0"; weeks = "0"; days = "0" })
                MochiChip(label = "今天", selected = false, onClick = { baseStr = qfDateText(LocalDate.now()) })
            }
        }
        item {
            if (error.isNotBlank()) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { calculate(1) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("往后加")
                }
                OutlinedButton(onClick = { calculate(-1) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Remove, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("往前减")
                }
            }
        }
        result?.let { value ->
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("计算结果", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            qfDateText(value),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            "${qfWeekday(value)} · 距今天 ${abs(ChronoUnit.DAYS.between(LocalDate.now(), value))} 天",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AgeSection() {
    var birthStr by remember { mutableStateOf("2000-01-01") }
    var result by remember { mutableStateOf<AgeResult?>(null) }
    var error by remember { mutableStateOf("") }

    fun calculate() {
        val birth = parseQfDate(birthStr)
        val today = LocalDate.now()
        if (birth == null) {
            error = "出生日期格式错误"
            result = null
            return
        }
        if (birth.isAfter(today)) {
            error = "出生日期不能晚于今天"
            result = null
            return
        }
        error = ""
        val period = Period.between(birth, today)
        var next = runCatching { birth.withYear(today.year) }.getOrElse { LocalDate.of(today.year, 2, 28) }
        if (next.isBefore(today)) {
            next = runCatching { birth.withYear(today.year + 1) }.getOrElse { LocalDate.of(today.year + 1, 2, 28) }
        }
        result = AgeResult(
            birth = birth,
            years = period.years,
            months = period.months,
            days = period.days,
            totalDays = ChronoUnit.DAYS.between(birth, today),
            nextBirthday = next,
            daysToBirthday = ChronoUnit.DAYS.between(today, next),
            birthdayWeekday = qfWeekday(next),
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { DateInput("出生日期", birthStr) { birthStr = it } }
        item {
            Button(onClick = { calculate() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Cake, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("计算年龄")
            }
        }
        result?.let { value ->
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.40f)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("精确年龄", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${value.years} 岁 ${value.months} 个月 ${value.days} 天",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "出生于 ${qfDateText(value.birth)}（${qfWeekday(value.birth)}）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    MetricRow("累计天数", "${value.totalDays} 天")
                    MetricRow("下次生日", "${qfDateText(value.nextBirthday)} ${value.birthdayWeekday}")
                    MetricRow("距下次生日", "${value.daysToBirthday} 天")
                }
            }
        }
        item {
            Text("年龄按周岁计算；2 月 29 日出生在平年按 2 月 28 日计算下次生日。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private data class AgeResult(
    val birth: LocalDate,
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val nextBirthday: LocalDate,
    val daysToBirthday: Long,
    val birthdayWeekday: String,
)

@Composable
private fun WorkdaySection() {
    var startStr by remember { mutableStateOf(qfDateText(LocalDate.now().withDayOfMonth(1))) }
    var endStr by remember { mutableStateOf(qfDateText(LocalDate.now())) }
    var includeEnd by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<WorkdayResult?>(null) }
    var error by remember { mutableStateOf("") }

    fun calculate() {
        val start = parseQfDate(startStr)
        val end = parseQfDate(endStr)
        if (start == null || end == null) {
            error = "请使用 yyyy-MM-dd 格式"
            result = null
            return
        }
        if (end.isBefore(start)) {
            error = "结束日期不能早于起始日期"
            result = null
            return
        }
        error = ""
        result = WorkdayResult(
            weekdays = countWeekdays(start, end, includeEnd),
            weekends = countWeekendDays(start, end, includeEnd),
            totalDays = ChronoUnit.DAYS.between(start, end) + if (includeEnd) 1 else 0,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { DateInput("起始日期", startStr) { startStr = it } }
        item { DateInput("结束日期", endStr) { endStr = it } }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("包含结束日期", style = MaterialTheme.typography.bodyMedium)
                    Text("关闭后按 [起始, 结束) 计算", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                QfSwitch(checked = includeEnd, onCheckedChange = { includeEnd = it })
            }
        }
        item {
            if (error.isNotBlank()) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { calculate() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Work, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("统计工作日")
            }
        }
        result?.let { value ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorkdayTile("工作日", value.weekdays, Modifier.weight(1f))
                    WorkdayTile("周末", value.weekends, Modifier.weight(1f))
                    WorkdayTile("自然日", value.totalDays, Modifier.weight(1f))
                }
            }
            item {
                Text(
                    "工作日按周一至周五统计，不包含法定节假日、调休和请假日；结果仅用于粗略排期。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiChip(label = "本月至今", selected = false, onClick = { startStr = qfDateText(LocalDate.now().withDayOfMonth(1)); endStr = qfDateText(LocalDate.now()) })
                MochiChip(label = "未来 30 天", selected = false, onClick = {
                    startStr = qfDateText(LocalDate.now())
                    endStr = qfDateText(LocalDate.now().plusDays(30))
                })
            }
        }
    }
}

private data class WorkdayResult(val weekdays: Long, val weekends: Long, val totalDays: Long)

@Composable
private fun WorkdayTile(label: String, value: Long, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text("$value", fontWeight = FontWeight.Bold, fontSize = 24.sp, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun DateInfoSection() {
    var dateStr by remember { mutableStateOf(qfDateText(LocalDate.now())) }
    var info by remember { mutableStateOf<DateInfo?>(null) }
    var error by remember { mutableStateOf("") }

    fun calculate() {
        val date = parseQfDate(dateStr)
        if (date == null) {
            error = "日期格式错误"
            info = null
            return
        }
        error = ""
        info = DateInfo(
            date = date,
            dayOfYear = date.dayOfYear,
            weekOfYear = date.get(WeekFields.ISO.weekOfWeekBasedYear()),
            quarter = (date.monthValue - 1) / 3 + 1,
            monthDays = date.lengthOfMonth(),
            yearDays = date.lengthOfYear(),
            leap = date.isLeapYear,
            remaining = date.lengthOfYear() - date.dayOfYear,
        )
    }

    LaunchedEffect(Unit) { calculate() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { DateInput("日期", dateStr) { dateStr = it } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { calculate() }, modifier = Modifier.weight(1f)) {
                    Text("查看信息")
                }
                OutlinedButton(onClick = { dateStr = qfDateText(LocalDate.now()); calculate() }, modifier = Modifier.weight(1f)) {
                    Text("今天")
                }
            }
        }
        if (error.isNotBlank()) {
            item { Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        info?.let { value ->
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(qfDateText(value.date), fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        Text("${qfWeekday(value.date)} · 第 ${value.quarter} 季度", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    MetricRow("年内第几天", "${value.dayOfYear} / ${value.yearDays}")
                    MetricRow("ISO 周数", "第 ${value.weekOfYear} 周")
                    MetricRow("本月天数", "${value.monthDays} 天")
                    MetricRow("是否闰年", if (value.leap) "是（${value.yearDays} 天）" else "否（${value.yearDays} 天）")
                    MetricRow("今年剩余", "${value.remaining} 天")
                }
            }
        }
        item {
            Text("日期按设备本地时区计算，周数使用 ISO-8601 规则。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private data class DateInfo(
    val date: LocalDate,
    val dayOfYear: Int,
    val weekOfYear: Int,
    val quarter: Int,
    val monthDays: Int,
    val yearDays: Int,
    val leap: Boolean,
    val remaining: Int,
)

@Composable
private fun DateInput(label: String, value: String, onChange: (String) -> Unit) {
    MochiTextField(
        value = value,
        onValueChange = onChange,
        placeholder = label,
        singleLine = true,
        leading = { Icon(Icons.Default.DateRange, null) },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    MochiTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit)) },
        placeholder = label,
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun MetricRow(label: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

private fun countWeekdays(start: LocalDate, end: LocalDate, includeEnd: Boolean): Long {
    var current = start
    var count = 0L
    while (current.isBefore(end) || (includeEnd && current == end)) {
        if (current.dayOfWeek.value <= 5) count++
        current = current.plusDays(1)
    }
    return count
}

private fun countWeekendDays(start: LocalDate, end: LocalDate, includeEnd: Boolean): Long {
    var current = start
    var count = 0L
    while (current.isBefore(end) || (includeEnd && current == end)) {
        if (current.dayOfWeek.value >= 6) count++
        current = current.plusDays(1)
    }
    return count
}
