@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.bazi.BaziCity
import com.toolbox.allinone.bazi.BaziEngine
import com.toolbox.allinone.bazi.BaziPillar
import com.toolbox.allinone.bazi.BaziResult
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfDatePickerDialog
import com.toolbox.allinone.ui.theme.QfPopupDefaults
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.QfLoadingPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.qfClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.toolbox.allinone.ui.theme.QfSwitch
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField




private val baziDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val baziTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun BaziScreen(navController: NavController) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    var engine by remember { mutableStateOf<BaziEngine?>(null) }
    var loadError by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var time by remember { mutableStateOf(LocalTime.now().withSecond(0).withNano(0)) }
    var city by remember { mutableStateOf<BaziCity?>(null) }
    var useTrueSolar by remember { mutableStateOf(false) }
    var gender by remember { mutableStateOf("男") }
    var showCityPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { runCatching { BaziEngine.load(context) } }
        loaded.onSuccess { engine = it }.onFailure {
            loadError = it.message?.takeIf { message -> message.isNotBlank() } ?: "古籍数据读取失败"
        }
    }

    val result = remember(engine, date, time, city, useTrueSolar, gender) {
        engine?.calculate(date, time, zone, city, useTrueSolar, gender)
    }

    fun pickDate() {
        showDatePicker = true
    }

    fun pickTime() {
        showTimePicker = true
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "八字排盘",
            subtitle = "四柱 · 纳音 · 调候 · 古籍断语"
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FeatureHero(
                    title = "四柱排盘",
                    subtitle = "按立春/十二节排年月柱，按真太阳时校正可选城市；结果来自公开古籍与开放数据表，仅作传统文化参考。",
                    icon = Icons.Default.AutoAwesome,
                    eyebrow = "传统文化 · 本地计算",
                    accent = Color(0xFF7B5EA7)
                )
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DateTimeField(
                                label = "出生日期",
                                value = date.format(baziDateFormatter),
                                modifier = Modifier.weight(1f),
                                onClick = { pickDate() }
                            )
                            DateTimeField(
                                label = "出生时间",
                                value = time.format(baziTimeFormatter),
                                modifier = Modifier.weight(1f),
                                onClick = { pickTime() }
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("性别（用于大运顺逆）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            MochiChip(
                                label = "男",
                                selected = gender == "男",
                                onClick = { gender = "男" },
                            )
                            Spacer(Modifier.width(6.dp))
                            MochiChip(
                                label = "女",
                                selected = gender == "女",
                                onClick = { gender = "女" },
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "23:00–23:59 按当日日柱计算；不采用晚子时换日流派。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            MochiChip(
                                label = "现在",
                                selected = false,
                                onClick = {
                                    val now = LocalDateTime.now()
                                    date = now.toLocalDate()
                                    time = now.toLocalTime().withSecond(0).withNano(0)
                                },
                            )
                        }
                    }
                }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth().qfClickable { showCityPicker = true }) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(9.dp).size(20.dp)
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(city?.name ?: "出生城市 / 经度", fontWeight = FontWeight.SemiBold)
                            Text(
                                city?.let { "东经 ${"%.3f".format(it.longitude)}° · 用于真太阳时经度差校正" }
                                    ?: "未选择时按设备时区，不做经度校正",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("真太阳时校正", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (city == null) "先选择城市，才可按经度校正" else "地方平太阳时 = 北京时间 + 经度差 × 4 分钟",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        QfSwitch(
                            checked = useTrueSolar && city != null,
                            enabled = city != null,
                            onCheckedChange = { useTrueSolar = it }
                        )
                    }
                }
            }
            when {
                loadError.isNotBlank() -> item {
                    QfEmptyPanel(
                        title = "古籍数据没有载入",
                        message = loadError,
                        icon = Icons.Default.Warning
                    )
                }
                engine == null -> item { QfLoadingPanel("正在载入节气、城市与古籍数据…") }
                result == null -> item {
                    QfEmptyPanel(
                        title = "这个日期超出排盘范围",
                        message = "当前支持 1900–2100 年。请检查日期，或把日期调整到范围内。",
                        icon = Icons.Default.CalendarMonth
                    )
                }
                else -> {
                    item { BaziPillarGrid(result) }
                    item { BaziSummaryCard(result) }
                    item { BaziElementCard(result, engine) }
                    item { BaziLuckCard(result) }
                    if (result.tiaoHouText.isNotBlank() || result.tiaoHouUse.isNotBlank()) {
                        item { BaziTiaoHouCard(result) }
                    }
                    if (result.dayHourGeneral.isNotBlank() || result.dayHourSpecific.isNotBlank()) {
                        item { BaziDayHourCard(result) }
                    }
                    if (result.chenggu != null) {
                        item { BaziChengguCard(result) }
                    }
                    item {
                        Text(
                            "四柱为传统文化排盘，不构成医疗、投资、婚恋或人生决策建议。节气时刻为 1900–2100 年数据表，真太阳时只校正经度差，不含均时差。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        QfDatePickerDialog(
            initialDate = date,
            onDateSelected = { date = it },
            onDismissRequest = { showDatePicker = false },
            yearRange = 1900..2100,
        )
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = time.hour,
            initialMinute = time.minute,
            is24Hour = true,
        )
        TimePickerDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    time = LocalTime.of(pickerState.hour, pickerState.minute)
                    showTimePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("取消") }
            },
            title = { Text("选择出生时间") },
            shape = QfPopupDefaults.dialogShape,
        ) {
            TimePicker(state = pickerState)
        }
    }

    if (showCityPicker) {
        BaziCityPickerDialog(
            cities = engine?.cities.orEmpty(),
            onDismiss = { showCityPicker = false },
            onSelect = {
                city = it
                useTrueSolar = true
                showCityPicker = false
            }
        )
    }
}

@Composable
private fun DateTimeField(
    label: String,
    value: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.qfClickable(onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BaziPillarGrid(result: BaziResult) {
    val pillars = listOf(
        Triple("年柱", result.yearPillar, Color(0xFF2E7D32)),
        Triple("月柱", result.monthPillar, Color(0xFF1565C0)),
        Triple("日柱", result.dayPillar, Color(0xFF7B5EA7)),
        Triple("时柱", result.hourPillar, Color(0xFFEF6C00)),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        pillars.forEachIndexed { index, (label, pillar, accent) ->
            MochiListCard(modifier = Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold)
                    Text(pillar.stem, fontSize = 27.sp, fontWeight = FontWeight.Bold, color = accent)
                    Text(pillar.branch, fontSize = 27.sp, fontWeight = FontWeight.Bold, color = accent)
                    Text(
                        result.tenGods.getOrElse(index) { "—" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        pillar.naYin.ifBlank { "—" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BaziSummaryCard(result: BaziResult) {
    MochiListCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("日主", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${result.dayMaster}${result.dayMasterElement}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("生肖", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(result.zodiac, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
            }
            SummaryRow("月令", "${result.monthTermName}后 · ${result.monthPillar.text}月")
            SummaryRow("出生地", result.city?.name ?: "未选择")
            SummaryRow("设备时区", result.zoneId.id)
            SummaryRow("真太阳时", result.trueSolarDateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
            SummaryRow("四柱", "${result.yearPillar.text} ${result.monthPillar.text} ${result.dayPillar.text} ${result.hourPillar.text}")
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(68.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BaziElementCard(result: BaziResult, engine: BaziEngine?) {
    val maxCount = (result.elementCounts.maxOrNull() ?: 1).coerceAtLeast(1)
    MochiListCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("明现五行", fontWeight = FontWeight.SemiBold)
            Text(
                "按四柱天干与地支本气统计，不含藏干；只用于看结构，不作吉凶判断。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                result.elementCounts.forEachIndexed { index, count ->
                    val color = listOf(
                        Color(0xFF2E7D32), Color(0xFFC62828), Color(0xFF8D6E63), Color(0xFFC9A227), Color(0xFF1565C0)
                    ).getOrElse(index) { MaterialTheme.colorScheme.primary }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(engine?.elementName(index) ?: listOf("木", "火", "土", "金", "水")[index], fontWeight = FontWeight.SemiBold, color = color)
                        LinearProgressIndicator(
                            progress = { count.toFloat() / maxCount },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                            color = color,
                            trackColor = color.copy(alpha = 0.12f)
                        )
                        Text("$count", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun BaziLuckCard(result: BaziResult) {
    if (result.luckCycles.isEmpty()) return
    var selected by remember(result) { mutableIntStateOf(0) }
    val cycle = result.luckCycles.getOrElse(selected) { result.luckCycles.first() }
    MochiListCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("大运 · 流年", fontWeight = FontWeight.SemiBold)
                    Text(
                        "${result.luckDirection} · 起运约 ${result.luckStartAge} 岁 ${result.luckStartMonths} 个月",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("8 步大运", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                result.luckCycles.forEachIndexed { index, item ->
                    val active = index == selected
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.width(88.dp).qfClickable { selected = index }
                    ) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${item.startAge}-${item.endAge} 岁", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(item.pillar.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Text(item.tenGod, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("${item.startYear}-${item.endYear}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Text("流年 · ${cycle.pillar.text} 运", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                cycle.annuals.forEach { annual ->
                    Column(
                        Modifier.width(64.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), RoundedCornerShape(10.dp)).padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text("${annual.year}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(annual.pillar.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${annual.age} 岁", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(annual.tenGod, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Text(
                "起运按出生时刻到最近节令“三天折一年”估算；大运与流年只作传统文化参考。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BaziTiaoHouCard(result: BaziResult) {
    MochiListCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("调候用神", fontWeight = FontWeight.SemiBold)
            if (result.tiaoHouUse.isNotBlank()) {
                Text("参考：${result.tiaoHouUse}", style = MaterialTheme.typography.titleSmall, color = Color(0xFF7B5EA7), fontWeight = FontWeight.SemiBold)
            }
            Text(result.tiaoHouText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BaziDayHourCard(result: BaziResult) {
    var expanded by remember { mutableStateOf(false) }
    val body = buildString {
        if (result.dayHourGeneral.isNotBlank()) appendLine(result.dayHourGeneral)
        if (result.dayHourSpecific.isNotBlank()) appendLine().appendLine(result.dayHourSpecific)
        if (result.dayHourPoem.isNotEmpty()) appendLine().appendLine(result.dayHourPoem.joinToString("\n"))
        if (result.dayHourClosing.isNotEmpty()) appendLine().appendLine(result.dayHourClosing.joinToString("\n"))
    }.trim()
    MochiListCard(modifier = Modifier.fillMaxWidth().qfClickable { expanded = !expanded }) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("日时断语 · 三命通会", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(if (expanded) "收起" else "展开全文", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 7,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BaziChengguCard(result: BaziResult) {
    val cg = result.chenggu ?: return
    var showOther by remember(cg.totalQian, cg.gender, result.localDateTime) { mutableStateOf(false) }
    val selectedIsFemale = cg.gender == "女"
    val primaryPoem = if (selectedIsFemale) cg.femalePoem.ifBlank { cg.malePoem } else cg.malePoem.ifBlank { cg.femalePoem }
    val otherPoem = if (selectedIsFemale) cg.malePoem else cg.femalePoem
    val otherLabel = if (selectedIsFemale) "男命" else "女命"
    val qian = { value: Int ->
        val liang = value / 10
        val rest = value % 10
        when {
            liang <= 0 -> "${rest}钱"
            rest == 0 -> "${liang}两"
            else -> "${liang}两${rest}钱"
        }
    }
    MochiListCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("称骨 · 袁天罡歌诀", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)) {
                    Text(
                        "${cg.gender}命 · ${cg.hourBranchName}时",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    cg.weightLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(Modifier.weight(1f).padding(bottom = 2.dp)) {
                    Text("农历 ${cg.lunarDateLabel}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text(
                        "骨重合计 ${cg.totalQian} 钱" + if (cg.isLeapMonth) " · 闰月按本月计" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    "年重" to cg.yearQian,
                    "月重" to cg.monthQian,
                    "日重" to cg.dayQian,
                    "时重" to cg.hourQian,
                ).forEach { (label, value) ->
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(qian(value), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (primaryPoem.isNotBlank()) {
                Text(
                    primaryPoem,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 24.sp,
                )
            } else {
                Text("该骨重暂无对应歌诀。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (otherPoem.isNotBlank() && otherPoem != primaryPoem) {
                TextButton(onClick = { showOther = !showOther }) {
                    Text(if (showOther) "收起${otherLabel}歌诀" else "查看${otherLabel}歌诀")
                }
                if (showOther) {
                    Text("${otherLabel}歌诀", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(otherPoem, style = MaterialTheme.typography.bodySmall, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else if (otherPoem.isBlank()) {
                Text(
                    "传统歌诀中女命最高为 7 两 1 钱，本次骨重为 ${cg.weightLabel}，女命暂无对应歌诀。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "口径：农历年、月、日、时四段骨重相加；时辰按真太阳时（开启时）或本地时间，23:00 后按子时计；闰月按本月计。歌诀为传统民俗内容，仅供娱乐参考。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BaziCityPickerDialog(
    cities: List<BaziCity>,
    onDismiss: () -> Unit,
    onSelect: (BaziCity) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, cities) {
        if (query.isBlank()) cities.take(80)
        else cities.filter { it.name.contains(query.trim(), ignoreCase = true) }.take(200)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择出生城市") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "输入省 / 市 / 区县名称",
                    singleLine = true,
                    leading = { Icon(Icons.Default.Search, contentDescription = null) },
                )
                if (filtered.isEmpty()) {
                    Text("没有匹配的城市", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(filtered) { city ->
                            Row(
                                Modifier.fillMaxWidth().qfClickable { onSelect(city) }.padding(horizontal = 4.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(city.name, fontWeight = FontWeight.Medium)
                                    Text(
                                        "东经 ${"%.3f".format(city.longitude)}° · 北纬 ${"%.3f".format(city.latitude)}°",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (query.isBlank()) {
                        Text(
                            "仅列出前 80 个城市，输入名称可搜索全部 ${cities.size} 条。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
