package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kizitonwose.calendar.compose.HorizontalCalendar
import com.kizitonwose.calendar.compose.rememberCalendarState
import com.kizitonwose.calendar.core.CalendarDay
import com.kizitonwose.calendar.core.DayPosition
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * R77 / 开源清单 #42a：kizitonwose Calendar 2.10.1（MIT）的月历视图。
 * 使用上游 HorizontalCalendar / rememberCalendarState 处理分页滚动与月网格排版，
 * 日期详情复用工程既有 LunarCalendar 农历/节气数据。
 */
@Composable
fun KizitonwoseCalendarScreen(onBack: () -> Unit) {
    val today = remember { LocalDate.now() }
    var selected by remember { mutableStateOf(today) }
    val state = rememberCalendarState(
        startMonth = YearMonth.of(today.year - 2, today.monthValue),
        endMonth = YearMonth.of(today.year + 3, today.monthValue),
        firstVisibleMonth = YearMonth.of(today.year, today.monthValue),
        firstDayOfWeek = DayOfWeek.MONDAY,
    )
    val accent = MaterialTheme.colorScheme.primary
    val lunar = remember(selected) { LunarCalendar.getLunarInfo(selected.year, selected.monthValue, selected.dayOfMonth) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = onBack,
            title = "开源月历",
            subtitle = "kizitonwose Calendar 2.10.1 · 左右滑动换月",
        )
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Text(
                        label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalCalendar(
                modifier = Modifier.fillMaxWidth().weight(1f),
                state = state,
                calendarScrollPaged = true,
                dayContent = { day: CalendarDay ->
                    val date = day.date
                    val isSelected = date == selected
                    val isToday = date == today
                    val inMonth = day.position == DayPosition.MonthDate
                    val lunarDay = remember(date) {
                        LunarCalendar.getLunarInfo(date.year, date.monthValue, date.dayOfMonth).dayName
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp)
                            .size(40.dp)
                            .then(
                                if (isSelected) Modifier.background(accent.copy(alpha = 0.16f), CircleShape)
                                    .border(1.dp, accent, CircleShape)
                                else if (isToday) Modifier.border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
                                else Modifier
                            )
                            .clickable { selected = date },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${date.dayOfMonth}",
                                fontSize = 14.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isSelected || isToday -> accent
                                    inMonth -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
                                },
                            )
                            Text(
                                if (lunarDay == "初一") lunar.monthName else lunarDay,
                                fontSize = 8.sp,
                                maxLines = 1,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (inMonth) 0.8f else 0.35f),
                            )
                        }
                    }
                },
                monthHeader = { month ->
                    Text(
                        "${month.yearMonth.year} 年 ${month.yearMonth.monthValue} 月",
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    )
                },
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        "${selected.year} 年 ${selected.monthValue} 月 ${selected.dayOfMonth} 日 · ${weekdayName(selected.dayOfWeek)}",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "农历${lunar.yearGanZhi}年 ${lunar.monthName}${lunar.dayName} · ${lunar.zodiac}年",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val extra = listOfNotNull(lunar.festival, lunar.solarTerm).distinct().joinToString(" · ")
                    if (extra.isNotBlank()) {
                        Text(extra, style = MaterialTheme.typography.bodySmall, color = accent, fontWeight = FontWeight.Medium)
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                }
            }
        }
    }
}

private fun weekdayName(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "星期一"
    DayOfWeek.TUESDAY -> "星期二"
    DayOfWeek.WEDNESDAY -> "星期三"
    DayOfWeek.THURSDAY -> "星期四"
    DayOfWeek.FRIDAY -> "星期五"
    DayOfWeek.SATURDAY -> "星期六"
    DayOfWeek.SUNDAY -> "星期日"
}
