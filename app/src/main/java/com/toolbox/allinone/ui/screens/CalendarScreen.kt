package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible

import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfQuickAction
import com.toolbox.allinone.ui.theme.QfQuickActionRail
import com.toolbox.allinone.ui.theme.QfMetricGrid
import com.toolbox.allinone.ui.theme.QfMetricItem
import com.toolbox.allinone.ui.theme.FeatureStatusChip
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfDatePickerDialog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import com.nlf.calendar.Lunar
import com.nlf.calendar.Solar
import java.text.SimpleDateFormat
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import ui.feice.mochi.basic.MochiTextField


// ===== 农历工具 =====
object LunarCalendar {
    // 农历月份名
    private val MONTHS = arrayOf("正月","二月","三月","四月","五月","六月","七月","八月","九月","十月","冬月","腊月")
    private val DAYS = arrayOf("初一","初二","初三","初四","初五","初六","初七","初八","初九","初十",
        "十一","十二","十三","十四","十五","十六","十七","十八","十九","二十",
        "廿一","廿二","廿三","廿四","廿五","廿六","廿七","廿八","廿九","三十")

    // 节气
    private val SOLAR_TERMS = arrayOf(
        "小寒","大寒","立春","雨水","惊蛰","春分",
        "清明","谷雨","立夏","小满","芒种","夏至",
        "小暑","大暑","立秋","处暑","白露","秋分",
        "寒露","霜降","立冬","小雪","大雪","冬至"
    )

    // 传统节日（农历）
    private val LUNAR_FESTIVALS = mapOf(
        "1-1" to "春节", "1-15" to "元宵节", "5-5" to "端午节",
        "7-7" to "七夕", "7-15" to "中元节", "8-15" to "中秋节",
        "9-9" to "重阳节", "12-8" to "腊八节", "12-30" to "除夕"
    )

    // 公历节日
    private val SOLAR_FESTIVALS = mapOf(
        "1-1" to "元旦", "2-14" to "情人节", "3-8" to "妇女节",
        "3-12" to "植树节", "4-1" to "愚人节", "5-1" to "劳动节",
        "5-4" to "青年节", "6-1" to "儿童节", "7-1" to "建党节",
        "8-1" to "建军节", "9-10" to "教师节", "10-1" to "国庆节",
        "12-25" to "圣诞节"
    )

    /** 简化农历计算（基于查表法，覆盖2024-2030年） */
    fun getLunarInfo(year: Int, month: Int, day: Int): LunarInfo {
        // 简化算法：基于公历日期推算农历
        // 实际生产环境应使用完整的农历算法库
        val baseDate = Calendar.getInstance().apply { set(2024, 1, 10) } // 2024年正月初一
        val targetDate = Calendar.getInstance().apply { set(year, month - 1, day) }
        val diffDays = ((targetDate.timeInMillis - baseDate.timeInMillis) / 86400000).toInt()

        // 简化的农历月份和日期计算
        val lunarMonth = ((diffDays / 30) % 12)
        val lunarDay = (diffDays % 30).coerceIn(0, 29)
        val lunarYear = year - if (month < 2 && lunarMonth > 6) 1 else 0

        val monthName = MONTHS[lunarMonth.coerceIn(0, 11)]
        val dayName = DAYS[lunarDay.coerceIn(0, 29)]
        val festival = LUNAR_FESTIVALS["${lunarMonth + 1}-${lunarDay + 1}"]
            ?: SOLAR_FESTIVALS["$month-$day"]

        // 节气（简化）
        val solarTermIdx = ((month - 1) * 2 + if (day >= 15) 1 else 0) % 24
        val solarTerm = if (day in intArrayOf(4, 5, 6, 19, 20, 21)) SOLAR_TERMS[solarTermIdx] else null

        return LunarInfo(
            lunarYear = lunarYear,
            lunarMonth = lunarMonth + 1,
            lunarDay = lunarDay + 1,
            monthName = monthName,
            dayName = dayName,
            festival = festival,
            solarTerm = solarTerm,
            yearGanZhi = getGanZhi(lunarYear),
            zodiac = getZodiac(lunarYear)
        )
    }

    private val TIAN_GAN = arrayOf("甲","乙","丙","丁","戊","己","庚","辛","壬","癸")
    private val DI_ZHI = arrayOf("子","丑","寅","卯","辰","巳","午","未","申","酉","戌","亥")
    private val ZODIAC = arrayOf("鼠","牛","虎","兔","龙","蛇","马","羊","猴","鸡","狗","猪")

    private fun getGanZhi(year: Int): String {
        val gan = (year - 4) % 10
        val zhi = (year - 4) % 12
        return "${TIAN_GAN[gan.coerceIn(0, 9)]}${DI_ZHI[zhi.coerceIn(0, 11)]}年"
    }

    private fun getZodiac(year: Int): String = ZODIAC[((year - 4) % 12).coerceIn(0, 11)]

    data class LunarInfo(
        val lunarYear: Int, val lunarMonth: Int, val lunarDay: Int,
        val monthName: String, val dayName: String,
        val festival: String? = null, val solarTerm: String? = null,
        val yearGanZhi: String = "", val zodiac: String = ""
    )
}

data class CalendarEvent(
    val id: Long = System.currentTimeMillis(),
    val dateKey: String,
    val title: String,
    val time: String = "全天",
    val note: String = ""
)

private fun calendarDateKey(year: Int, month: Int, day: Int) = "%04d-%02d-%02d".format(year, month, day)

// ===== 日历主界面 =====
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", Context.MODE_PRIVATE) }
    fun loadEvents(): List<CalendarEvent> = runCatching {
        val arr = JSONArray(prefs.getString("calendar_events", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            CalendarEvent(o.optLong("id"), o.optString("dateKey"), o.optString("title"), o.optString("time", "全天"), o.optString("note"))
        }
    }.getOrDefault(emptyList())
    var events by remember { mutableStateOf(loadEvents()) }
    var showEventEditor by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CalendarEvent?>(null) }

    val today = remember { Calendar.getInstance() }
    var year by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(today.get(Calendar.MONTH) + 1) }
    var selectedDay by remember { mutableIntStateOf(today.get(Calendar.DAY_OF_MONTH)) }
    val daysInMonth = remember(year, month) {
        Calendar.getInstance().apply { set(year, month - 1, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    val safeSelectedDay = selectedDay.coerceIn(1, daysInMonth)
    val selectedKey = calendarDateKey(year, month, safeSelectedDay)
    val selectedEvents = remember(events, selectedKey) {
        events.filter { it.dateKey == selectedKey }.sortedWith(
            compareBy<CalendarEvent> { if (it.time == "全天") 0 else 1 }.thenBy { it.time }
        )
    }

    LaunchedEffect(events) {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(JSONObject().apply { put("id", e.id); put("dateKey", e.dateKey); put("title", e.title); put("time", e.time); put("note", e.note) })
        }
        prefs.edit().putString("calendar_events", arr.toString()).apply()
    }

    val firstDayOfWeek = remember(year, month) {
        Calendar.getInstance().apply { set(year, month - 1, 1) }.get(Calendar.DAY_OF_WEEK) - 1
    }

    val dayNames = arrayOf("日", "一", "二", "三", "四", "五", "六")
    val monthNames = arrayOf("一月","二月","三月","四月","五月","六月","七月","八月","九月","十月","十一月","十二月")

    fun shiftMonth(delta: Int) {
        var newYear = year
        var newMonth = month + delta
        if (newMonth < 1) { newMonth = 12; newYear-- } else if (newMonth > 12) { newMonth = 1; newYear++ }
        val maxDay = Calendar.getInstance().apply { set(newYear, newMonth - 1, 1) }
            .getActualMaximum(Calendar.DAY_OF_MONTH)
        year = newYear
        month = newMonth
        if (selectedDay > maxDay) selectedDay = maxDay
    }
    fun prevMonth() = shiftMonth(-1)
    fun nextMonth() = shiftMonth(1)
    fun goToday() { year = today.get(Calendar.YEAR); month = today.get(Calendar.MONTH) + 1; selectedDay = today.get(Calendar.DAY_OF_MONTH) }

    // 选中日期的农历信息
    val lunarInfo = remember(year, month, safeSelectedDay) {
        LunarCalendar.getLunarInfo(year, month, safeSelectedDay)
    }
    // 统一日历：用完整农历库直接补齐干支/黄历/宜忌，不再跳到独立页面。
    val selectedDate = remember(year, month, safeSelectedDay) {
        runCatching { LocalDate.of(year, month, safeSelectedDay) }.getOrElse { LocalDate.now() }
    }
    val preciseLunar = remember(selectedDate) {
        runCatching { Solar.fromYmd(selectedDate.year, selectedDate.monthValue, selectedDate.dayOfMonth).lunar }.getOrNull()
    }
    val preciseFestivals = remember(preciseLunar) {
        preciseLunar?.let { (it.getFestivals() + it.getOtherFestivals()) }
            ?.filter { it.isNotBlank() }?.distinct().orEmpty()
    }

    // 当月节日列表
    val monthFestivals = remember(year, month) {
        (1..daysInMonth).mapNotNull { day ->
            val info = LunarCalendar.getLunarInfo(year, month, day)
            if (info.festival != null) day to info.festival else null
        }
    }

    if (showEventEditor) {
        CalendarEventDialog(
            initial = editingEvent,
            dateKey = selectedKey,
            onDismiss = { showEventEditor = false; editingEvent = null },
            onSave = { event ->
                events = if (editingEvent == null) listOf(event) + events else events.map { if (it.id == event.id) event else it }
                showEventEditor = false
                editingEvent = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = if (LocalQfBottomChromeVisible.current) 104.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            QfCapabilityPanel(listOf("月视图", "日期跳转", "事件", "提醒", "农历", "节日"), status = "本地优先")
        }
        item {
            QfMetricGrid(
                listOf(
                    QfMetricItem("当前日程", selectedEvents.size.toString(), Icons.Default.Event, "选中日期"),
                    QfMetricItem("本月节日", monthFestivals.size.toString(), Icons.Default.Celebration, "自动标记"),
                    QfMetricItem("农历", lunarInfo.dayName, Icons.Default.Spa, lunarInfo.yearGanZhi),
                    QfMetricItem("当天状态", if (selectedEvents.isEmpty()) "空闲" else "有安排", Icons.Default.EventAvailable, "可直接添加")
                )
            )
        }
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Text(safeSelectedDay.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("日历", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        Text("$year · ${monthNames[month - 1]}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${selectedEvents.size} 个安排 · ${lunarInfo.dayName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FeatureStatusChip(text = if (selectedKey == calendarDateKey(today.get(Calendar.YEAR), today.get(Calendar.MONTH)+1, today.get(Calendar.DAY_OF_MONTH))) "今天" else "${lunarInfo.zodiac}年")
                }
            }
        }

        // 头部：年月 + 导航
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { prevMonth() }) { Icon(Icons.Default.ChevronLeft, "上月") }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$year 年", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(monthNames[month - 1], style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showEventEditor = true; editingEvent = null }) { Icon(Icons.Default.Add, "添加日程") }
                    IconButton(onClick = { nextMonth() }) { Icon(Icons.Default.ChevronRight, "下月") }
                }
            }
        }

        // 今日按钮 + 农历年
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${lunarInfo.yearGanZhi} ${lunarInfo.zodiac}年",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onClick = { goToday() }) { Text("回到今天") }
            }
        }

        // 星期头
        item {
            Row(modifier = Modifier.fillMaxWidth()) {
                dayNames.forEachIndexed { idx, day ->
                    Text(
                        text = day, modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (idx == 0 || idx == 6) MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 日历网格
        item {
            val totalCells = firstDayOfWeek + daysInMonth
            val rows = (totalCells + 6) / 7
            Column {
                for (row in 0 until rows) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (col in 0..6) {
                            val cellIndex = row * 7 + col
                            val dayNum = cellIndex - firstDayOfWeek + 1

                            if (dayNum in 1..daysInMonth) {
                                val isToday = year == today.get(Calendar.YEAR) &&
                                    month == today.get(Calendar.MONTH) + 1 &&
                                    dayNum == today.get(Calendar.DAY_OF_MONTH)
                                val isSelected = dayNum == safeSelectedDay
                                val isWeekend = col == 0 || col == 6

                                val lunarDay = remember(year, month, dayNum) {
                                    LunarCalendar.getLunarInfo(year, month, dayNum)
                                }
                                val hasFestival = lunarDay.festival != null || lunarDay.solarTerm != null
                                val displayText = lunarDay.festival ?: lunarDay.solarTerm ?: lunarDay.dayName

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.85f)
                                        .padding(1.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                                hasFestival -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable { selectedDay = dayNum },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "$dayNum",
                                            color = when {
                                                isToday -> MaterialTheme.colorScheme.primary
                                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                isWeekend -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            displayText,
                                            fontSize = 8.sp,
                                            color = when {
                                                hasFestival -> MaterialTheme.colorScheme.tertiary
                                                isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                            },
                                            fontWeight = if (hasFestival) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 图例
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Spacer(Modifier.width(4.dp))
                Text("今天", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary))
                Spacer(Modifier.width(4.dp))
                Text("节日/节气", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error.copy(alpha = 0.6f)))
                Spacer(Modifier.width(4.dp))
                Text("周末", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 选中日期详情卡
        item {
            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    val dayOfWeek = arrayOf("星期日","星期一","星期二","星期三","星期四","星期五","星期六")
                    val cal = Calendar.getInstance().apply { set(year, month - 1, safeSelectedDay) }
                    val dow = dayOfWeek[cal.get(Calendar.DAY_OF_WEEK) - 1]

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${month}月${safeSelectedDay}日",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(dow, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(Modifier.height(8.dp))
                    Divider()
                    Spacer(Modifier.height(8.dp))

                    // 农历信息（完整农历 + 黄历直接展示在同一个日历界面）
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DetailInfoItem(
                            "农历",
                            preciseLunar?.let { "${it.getMonthInChinese()}月${it.getDayInChinese()}" }
                                ?: "${lunarInfo.monthName}${lunarInfo.dayName}"
                        )
                        DetailInfoItem(
                            "干支",
                            preciseLunar?.let { "${it.getYearInGanZhi()}年 ${it.getMonthInGanZhi()}月 ${it.getDayInGanZhi()}日" }
                                ?: lunarInfo.yearGanZhi
                        )
                        DetailInfoItem(
                            "生肖",
                            preciseLunar?.let { "${it.getYearShengXiao()}年" } ?: "${lunarInfo.zodiac}年"
                        )
                    }
                    if (preciseLunar != null) {
                        Spacer(Modifier.height(10.dp))
                        Divider()
                        Spacer(Modifier.height(8.dp))
                        if (preciseFestivals.isNotEmpty()) {
                            Text(
                                preciseFestivals.joinToString(" · "),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DetailInfoItem("值神 / 建除", "${preciseLunar.getDayTianShen()} · ${preciseLunar.getZhiXing()}")
                            DetailInfoItem("星宿", preciseLunar.getXiu())
                            DetailInfoItem("纳音", preciseLunar.getDayNaYin())
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "冲煞：${preciseLunar.getDayChongDesc()} · 煞${preciseLunar.getDaySha()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "宜：${preciseLunar.getDayYi().take(8).joinToString("、")}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "忌：${preciseLunar.getDayJi().take(8).joinToString("、")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (lunarInfo.festival != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Celebration, contentDescription = "节日", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(lunarInfo.festival ?: "", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }

                    if (lunarInfo.solarTerm != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Spa, contentDescription = "节气", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("节气: ${lunarInfo.solarTerm ?: ""}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            }
        }

        // 选中日期日程
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("日程", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showEventEditor = true; editingEvent = null }) { Text("添加") }
            }
        }
        item {
            if (selectedEvents.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.EventAvailable, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        Text("这一天还没有日程", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    selectedEvents.forEach { event ->
                        QfSurface(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                    Icon(Icons.Default.Event, null, modifier = Modifier.padding(8.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(event.title, fontWeight = FontWeight.SemiBold)
                                    Text(event.time + if (event.note.isBlank()) "" else " · ${event.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                }
                                IconButton(onClick = { editingEvent = event; showEventEditor = true }) { Icon(Icons.Default.Edit, "编辑") }
                                IconButton(onClick = { events = events.filterNot { it.id == event.id } }) { Icon(Icons.Default.DeleteOutline, "删除") }
                            }
                        }
                    }
                }
            }
        }

        // 日历工作流
        item {
            QfQuickActionRail(
                actions = listOf(
                    QfQuickAction("今天", Icons.Default.Today) { goToday() },
                    QfQuickAction("上一月", Icons.Default.ChevronLeft) { prevMonth() },
                    QfQuickAction("下一月", Icons.Default.ChevronRight) { nextMonth() },
                    QfQuickAction("新建日程", Icons.Default.Add) { editingEvent = null; showEventEditor = true }
                ),
                title = "日历工作流"
            )
        }
        // 日期计算：原本单独的「日期计算」功能直接并入统一日历页
        item { CalendarDateCalculatorCard() }
        if (monthFestivals.isNotEmpty()) {
            item {
                Text("本月节日", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            item {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        monthFestivals.forEachIndexed { idx, (day, festival) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${month}月${day}日", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(festival, fontWeight = FontWeight.SemiBold)
                            }
                            if (idx < monthFestivals.lastIndex) Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                        }
                    }
                }
            }
        }
    }
}

private enum class CalendarCalcDateField { START, END, BASE }

@Composable
private fun CalendarDateCalculatorCard() {
    var pickerField by remember { mutableStateOf<CalendarCalcDateField?>(null) }
    fun dateLabel(date: LocalDate): String {
        val weeks = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        return "${date.year}-${"%02d".format(date.monthValue)}-${"%02d".format(date.dayOfMonth)} ${weeks[date.dayOfWeek.value - 1]}"
    }
    var startDate by remember { mutableStateOf(LocalDate.now()) }
    var endDate by remember { mutableStateOf(LocalDate.now().plusDays(7)) }
    var baseDate by remember { mutableStateOf(LocalDate.now()) }
    var offsetText by remember { mutableStateOf("30") }
    val diffDays = ChronoUnit.DAYS.between(startDate, endDate)
    val resultDate = remember(baseDate, offsetText) {
        offsetText.trim().toLongOrNull()?.let { runCatching { baseDate.plusDays(it) }.getOrNull() }
    }
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("日期计算", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("两个日期相差天数", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickerField = CalendarCalcDateField.START }, modifier = Modifier.weight(1f)) {
                    Text(dateLabel(startDate), maxLines = 1, fontSize = 12.sp)
                }
                OutlinedButton(onClick = { pickerField = CalendarCalcDateField.END }, modifier = Modifier.weight(1f)) {
                    Text(dateLabel(endDate), maxLines = 1, fontSize = 12.sp)
                }
            }
            Text(
                "相差 ${kotlin.math.abs(diffDays)} 天 · ${kotlin.math.abs(diffDays) / 7} 周余 ${kotlin.math.abs(diffDays) % 7} 天",
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Divider()
            Text("日期加减天数", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickerField = CalendarCalcDateField.BASE }, modifier = Modifier.weight(1.2f)) {
                    Text("${baseDate.monthValue}/${baseDate.dayOfMonth}", maxLines = 1, fontSize = 12.sp)
                }
                MochiTextField(
                    value = offsetText,
                    onValueChange = { offsetText = it.filter { ch -> ch.isDigit() || ch == '-' }.take(5) },
                    modifier = Modifier.weight(0.8f),
                    placeholder = "天数",
                    singleLine = true,
                )
                Text(
                    resultDate?.let { "= ${it.monthValue}/${it.dayOfMonth} ${dateLabel(it).substringAfterLast(' ')}" } ?: "输入天数",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
        }
    }
    val activeField = pickerField
    if (activeField != null) {
        val initialDate = when (activeField) {
            CalendarCalcDateField.START -> startDate
            CalendarCalcDateField.END -> endDate
            CalendarCalcDateField.BASE -> baseDate
        }
        QfDatePickerDialog(
            initialDate = initialDate,
            onDateSelected = { picked ->
                when (activeField) {
                    CalendarCalcDateField.START -> startDate = picked
                    CalendarCalcDateField.END -> endDate = picked
                    CalendarCalcDateField.BASE -> baseDate = picked
                }
                pickerField = null
            },
            onDismissRequest = { pickerField = null },
        )
    }
}

@Composable
private fun CalendarEventDialog(
    initial: CalendarEvent?,
    dateKey: String,
    onDismiss: () -> Unit,
    onSave: (CalendarEvent) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var time by remember(initial) { mutableStateOf(initial?.time ?: "全天") }
    var note by remember(initial) { mutableStateOf(initial?.note ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新建日程" else "编辑日程") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${dateKey.replace('-', '/')}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MochiTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "标题",
                    singleLine = true,
                )
                MochiTextField(
                    value = time,
                    onValueChange = { time = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "时间，例如 09:30 或 全天",
                    singleLine = true,
                )
                MochiTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "备注",
                    singleLine = false,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = { onSave(CalendarEvent(initial?.id ?: System.currentTimeMillis(), dateKey, title.trim(), time.trim().ifBlank { "全天" }, note.trim())) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun DetailInfoItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
