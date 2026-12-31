package com.toolbox.allinone.life

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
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
import com.nlf.calendar.Lunar
import com.nlf.calendar.LunarTime
import com.nlf.calendar.Solar
import java.time.LocalDate
import java.time.YearMonth

private fun lunarOf(date: LocalDate): Lunar = Solar.fromYmd(date.year, date.monthValue, date.dayOfMonth).lunar

@Composable
fun AlmanacScreen(onBack: () -> Unit) {
    var date by remember { mutableStateOf(LocalDate.now()) }
    val lunar = remember(date) { lunarOf(date) }
    val hourRows = remember(date) {
        val hours = listOf(23, 1, 3, 5, 7, 9, 11, 13, 15, 17, 19, 21)
        val branches = listOf("子时", "丑时", "寅时", "卯时", "辰时", "巳时", "午时", "未时", "申时", "酉时", "戌时", "亥时")
        hours.mapIndexed { index, hour ->
            val t = LunarTime.fromYmdHms(date.year, date.monthValue, date.dayOfMonth, hour, 0, 0)
            Triple(branches[index], t.getTianShenLuck() + " · " + t.getGanZhi(), "宜 " + t.getYi().take(3).joinToString("、") + "；忌 " + t.getJi().take(3).joinToString("、"))
        }
    }
    val festivals = remember(date) {
        (lunar.getFestivals() + lunar.getOtherFestivals()).filter { it.isNotBlank() }.distinct()
    }

    LifePage("今日黄历", "农历干支、宜忌与十二时辰", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    LifeRow {
                        OutlinedButton(onClick = { date = date.minusDays(1) }, modifier = Modifier.weight(1f)) { Text("前一天") }
                        OutlinedButton(onClick = { date = LocalDate.now() }, modifier = Modifier.weight(1f)) { Text("回到今天") }
                        OutlinedButton(onClick = { date = date.plusDays(1) }, modifier = Modifier.weight(1f)) { Text("后一天") }
                    }
                    Text("${date.year} 年 ${date.monthValue} 月 ${date.dayOfMonth} 日", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("农历${lunar.getYearInGanZhi()}年 ${lunar.getMonthInChinese()}月${lunar.getDayInChinese()} · ${lunar.getYearShengXiao()}年", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (festivals.isNotEmpty()) Text(festivals.joinToString(" · "), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }
            item {
                LifeCard {
                    Text("干支与神煞", fontWeight = FontWeight.SemiBold)
                    LifeKeyValue("年月日柱", "${lunar.getYearInGanZhi()}年 ${lunar.getMonthInGanZhi()}月 ${lunar.getDayInGanZhi()}日")
                    LifeKeyValue("值神 / 建除", "${lunar.getDayTianShen()}（${lunar.getDayTianShenType()} · ${lunar.getDayTianShenLuck()}） / ${lunar.getZhiXing()}")
                    LifeKeyValue("星宿", "${lunar.getXiu()}（${lunar.getXiuLuck()}） · 纳音 ${lunar.getDayNaYin()}")
                    LifeKeyValue("冲煞", "${lunar.getDayChongDesc()} · 煞${lunar.getDaySha()}")
                    LifeKeyValue("吉神宜趋", lunar.getDayJiShen().joinToString("、"))
                    LifeKeyValue("凶煞宜忌", lunar.getDayXiongSha().joinToString("、"))
                }
            }
            item {
                LifeCard {
                    Text("今日宜", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    Text(lunar.getDayYi().joinToString(" · "), fontWeight = FontWeight.Medium)
                    Text("今日忌", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    Text(lunar.getDayJi().joinToString(" · "), fontWeight = FontWeight.Medium)
                }
            }
            item {
                LifeCard {
                    Text("十二时辰吉凶", fontWeight = FontWeight.SemiBold)
                    hourRows.forEach { (branch, luck, detail) ->
                        Text("$branch · $luck", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text("黄历内容源自传统历法资料，仅供文化参考。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun PerpetualCalendarScreen(onBack: () -> Unit) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val solar = remember(selected) { Solar.fromYmd(selected.year, selected.monthValue, selected.dayOfMonth) }
    val lunar = remember(selected) { solar.lunar }
    val first = month.atDay(1)
    val firstMondayIndex = (first.dayOfWeek.value + 6) % 7
    val cells = remember(month) {
        val start = month.atDay(1).minusDays(firstMondayIndex.toLong())
        (0 until 42).map { start.plusDays(it.toLong()) }
    }
    val selectedFestivals = remember(selected) {
        (lunar.getFestivals() + lunar.getOtherFestivals()).filter { it.isNotBlank() }.distinct()
    }

    LifePage("万年历", "1900–2100 公农历与节气对照", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                LifeCard {
                    LifeRow {
                        OutlinedButton(onClick = { month = month.minusMonths(1) }, modifier = Modifier.weight(1f)) { Text("上月") }
                        Text("${month.year} 年 ${month.monthValue} 月", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { month = month.plusMonths(1) }, modifier = Modifier.weight(1f)) { Text("下月") }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                            Text(it, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    cells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { d ->
                                val inMonth = d.month == month.month
                                val isSelected = d == selected
                                val isToday = d == LocalDate.now()
                                val lm = remember(d) { lunarOf(d) }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(2.dp)
                                        .size(42.dp)
                                        .then(
                                            if (isSelected) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), CircleShape).border(1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            else if (isToday) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), CircleShape)
                                            else Modifier
                                        )
                                        .clickable { selected = d },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("${d.dayOfMonth}", fontSize = 13.sp, fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal, color = if (!inMonth) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f) else if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                        Text(if (d.dayOfMonth == 1) lm.getMonthInChinese() else lm.getDayInChinese(), fontSize = 8.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (inMonth) 0.8f else 0.35f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                LifeCard {
                    Text("${selected.year} 年 ${selected.monthValue} 月 ${selected.dayOfMonth} 日", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text("农历${lunar.getYearInGanZhi()}年 ${lunar.getMonthInChinese()}月${lunar.getDayInChinese()} · ${lunar.getYearShengXiao()}年", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LifeKeyValue("干支", "${lunar.getYearInGanZhi()}年 ${lunar.getMonthInGanZhi()}月 ${lunar.getDayInGanZhi()}日")
                    LifeKeyValue("纳音 / 星宿", "${lunar.getDayNaYin()} / ${lunar.getXiu()}（${lunar.getXiuLuck()}）")
                    LifeKeyValue("值神 / 建除", "${lunar.getDayTianShen()}（${lunar.getDayTianShenLuck()}） / ${lunar.getZhiXing()}")
                    LifeKeyValue("冲煞", "${lunar.getDayChongDesc()} · 煞${lunar.getDaySha()}")
                    if (selectedFestivals.isNotEmpty()) Text("节日：${selectedFestivals.joinToString(" · ")}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    Text("宜：${lunar.getDayYi().take(8).joinToString("、")}", style = MaterialTheme.typography.bodySmall)
                    Text("忌：${lunar.getDayJi().take(8).joinToString("、")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}