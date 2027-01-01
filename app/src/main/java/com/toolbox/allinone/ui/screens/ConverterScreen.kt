@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import com.toolbox.allinone.ui.theme.QfDropdownMenu
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.units.IndriyaCatalog
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.qfClickable
import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import kotlin.math.abs
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfDropdownMenuItem




private const val CONVERTER_PREFS = "toolbox_converter"
private const val CONVERTER_HISTORY_KEY = "history"

private data class UnitDef(val name: String, val factor: Double)

private data class ConvCategory(
    val name: String,
    val units: List<UnitDef>,
    val temperature: Boolean = false
)

private data class ConversionRecord(
    val category: String,
    val from: String,
    val to: String,
    val input: String,
    val result: String,
)

private val converterCategories: List<ConvCategory> = listOf(
    ConvCategory(
        "长度",
        listOf(
            UnitDef("毫米", 0.001), UnitDef("厘米", 0.01), UnitDef("米", 1.0), UnitDef("千米", 1000.0),
            UnitDef("英寸", 0.0254), UnitDef("英尺", 0.3048), UnitDef("码", 0.9144),
            UnitDef("英里", 1609.344), UnitDef("海里", 1852.0), UnitDef("里", 500.0), UnitDef("尺", 1.0 / 3.0)
        )
    ),
    ConvCategory(
        "重量",
        listOf(
            UnitDef("毫克", 0.000001), UnitDef("克", 0.001), UnitDef("千克", 1.0), UnitDef("吨", 1000.0),
            UnitDef("斤", 0.5), UnitDef("两", 0.05), UnitDef("盎司", 0.028349523), UnitDef("磅", 0.45359237)
        )
    ),
    ConvCategory(
        "温度",
        listOf(UnitDef("摄氏 °C", 0.0), UnitDef("华氏 °F", 0.0), UnitDef("开尔文 K", 0.0)),
        temperature = true
    ),
    ConvCategory(
        "面积",
        listOf(
            UnitDef("平方厘米", 0.0001), UnitDef("平方米", 1.0), UnitDef("平方千米", 1_000_000.0),
            UnitDef("公顷", 10_000.0), UnitDef("亩", 666.666667), UnitDef("平方英尺", 0.09290304),
            UnitDef("英亩", 4046.856422)
        )
    ),
    ConvCategory(
        "体积",
        listOf(
            UnitDef("毫升", 0.001), UnitDef("升", 1.0), UnitDef("立方米", 1000.0),
            UnitDef("加仑(美)", 3.785411784), UnitDef("品脱(美)", 0.473176473), UnitDef("杯(美)", 0.2365882365)
        )
    ),
    ConvCategory(
        "速度",
        listOf(
            UnitDef("米/秒", 1.0), UnitDef("千米/时", 0.277777778), UnitDef("英里/时", 0.44704),
            UnitDef("节", 0.514444444), UnitDef("英尺/秒", 0.3048)
        )
    ),
    ConvCategory(
        "数据",
        listOf(
            UnitDef("bit", 0.125), UnitDef("B", 1.0), UnitDef("KB", 1024.0), UnitDef("MB", 1_048_576.0),
            UnitDef("GB", 1_073_741_824.0), UnitDef("TB", 1_099_511_627_776.0)
        )
    ),
    ConvCategory(
        "时间",
        listOf(
            UnitDef("秒", 1.0), UnitDef("分钟", 60.0), UnitDef("小时", 3600.0),
            UnitDef("天", 86_400.0), UnitDef("周", 604_800.0)
        )
    ),
    ConvCategory(
        "角度",
        listOf(
            UnitDef("度", 1.0), UnitDef("弧度", 57.295779513), UnitDef("百分度", 0.9), UnitDef("圈", 360.0)
        )
    ),
    ConvCategory(
        "压力",
        listOf(
            UnitDef("帕 Pa", 0.001), UnitDef("千帕 kPa", 1.0), UnitDef("巴 bar", 100.0),
            UnitDef("标准大气压 atm", 101.325), UnitDef("psi", 6.894757293), UnitDef("毫米汞柱 mmHg", 0.133322387)
        )
    ),
    ConvCategory(
        "能量",
        listOf(
            UnitDef("焦耳 J", 1.0), UnitDef("千焦 kJ", 1000.0), UnitDef("卡 cal", 4.184),
            UnitDef("千卡 kcal", 4184.0), UnitDef("瓦时 Wh", 3600.0), UnitDef("千瓦时 kWh", 3_600_000.0),
            UnitDef("英热单位 BTU", 1055.05585262)
        )
    ),
    ConvCategory(
        "功率",
        listOf(
            UnitDef("瓦 W", 1.0), UnitDef("千瓦 kW", 1000.0), UnitDef("兆瓦 MW", 1_000_000.0),
            UnitDef("公制马力 PS", 735.49875), UnitDef("英制马力 hp", 745.699871582),
            UnitDef("卡/秒 cal/s", 4.184), UnitDef("英热单位/时 BTU/h", 0.2930710702)
        )
    ),
    ConvCategory(
        "频率",
        listOf(
            UnitDef("赫兹 Hz", 1.0), UnitDef("千赫 kHz", 1_000.0), UnitDef("兆赫 MHz", 1_000_000.0),
            UnitDef("吉赫 GHz", 1_000_000_000.0), UnitDef("转/分 rpm", 1.0 / 60.0)
        )
    ),
    ConvCategory(
        "数据速率",
        listOf(
            UnitDef("bit/s", 1.0), UnitDef("kbit/s", 1000.0), UnitDef("Mbit/s", 1_000_000.0),
            UnitDef("Gbit/s", 1_000_000_000.0), UnitDef("B/s", 8.0), UnitDef("KB/s", 8000.0),
            UnitDef("MB/s", 8_000_000.0)
        )
    ),
    ConvCategory(
        "加速度",
        listOf(
            UnitDef("米/秒²", 1.0), UnitDef("厘米/秒²", 0.01), UnitDef("千米/秒²", 1000.0),
            UnitDef("英尺/秒²", 0.3048), UnitDef("标准重力 g", 9.80665)
        )
    ),
    ConvCategory(
        "力",
        listOf(
            UnitDef("牛顿 N", 1.0), UnitDef("千牛 kN", 1000.0), UnitDef("达因 dyn", 0.00001),
            UnitDef("克力 gf", 0.00980665), UnitDef("千克力 kgf", 9.80665),
            UnitDef("盎司力 ozf", 0.278013850953423), UnitDef("磅力 lbf", 4.4482216152605)
        )
    ),
    ConvCategory(
        "扭矩",
        listOf(
            UnitDef("牛顿·米 N·m", 1.0), UnitDef("牛顿·厘米 N·cm", 0.01),
            UnitDef("牛顿·毫米 N·mm", 0.001), UnitDef("千克力·米 kgf·m", 9.80665),
            UnitDef("磅力·英尺 lbf·ft", 1.3558179483314004), UnitDef("达因·米 dyn·m", 0.00001)
        )
    ),
    ConvCategory(
        "流量",
        listOf(
            UnitDef("立方米/秒", 1.0), UnitDef("立方米/分", 1.0 / 60.0),
            UnitDef("立方米/时", 1.0 / 3600.0), UnitDef("升/秒", 0.001),
            UnitDef("升/分", 1.0 / 60000.0), UnitDef("升/时", 1.0 / 3_600_000.0),
            UnitDef("毫升/秒", 0.000001), UnitDef("加仑(美)/分", 0.0000630901964)
        )
    )
) + IndriyaCatalog.categories().map { category ->
    ConvCategory(
        name = category.name,
        units = category.entries.map { UnitDef(it.name, it.factor) }
    )
}

private fun loadConverterHistory(context: Context): List<ConversionRecord> {
    val raw = context.getSharedPreferences(CONVERTER_PREFS, Context.MODE_PRIVATE)
        .getString(CONVERTER_HISTORY_KEY, null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            val category = obj.optString("category")
            val from = obj.optString("from")
            val to = obj.optString("to")
            val input = obj.optString("input")
            val result = obj.optString("result")
            if (category.isBlank() || from.isBlank() || to.isBlank() || input.isBlank()) null
            else ConversionRecord(category, from, to, input, result)
        }
    }.getOrDefault(emptyList())
}

private fun saveConverterHistory(context: Context, records: List<ConversionRecord>) {
    val array = JSONArray()
    records.forEach { record ->
        array.put(
            JSONObject().apply {
                put("category", record.category)
                put("from", record.from)
                put("to", record.to)
                put("input", record.input)
                put("result", record.result)
            }
        )
    }
    context.getSharedPreferences(CONVERTER_PREFS, Context.MODE_PRIVATE)
        .edit().putString(CONVERTER_HISTORY_KEY, array.toString()).apply()
}

@Composable
fun ConverterScreen(navController: NavController) {
    val context = LocalContext.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    var categoryIndex by remember { mutableIntStateOf(0) }
    var fromIndex by remember { mutableIntStateOf(0) }
    var toIndex by remember { mutableIntStateOf(1) }
    var input by remember { mutableStateOf("1") }
    var history by remember { mutableStateOf(loadConverterHistory(context)) }
    val category = converterCategories[categoryIndex]
    val fromUnit = category.units[fromIndex]
    val toUnit = category.units[toIndex]
    val inputValue = input.trim().toDoubleOrNull()
    val result = inputValue?.let { convertValue(category, fromIndex, toIndex, it) }

    fun selectCategory(index: Int) {
        categoryIndex = index
        fromIndex = 0
        toIndex = if (converterCategories[index].units.size > 1) 1 else 0
        input = "1"
    }

    fun saveRecord() {
        val value = inputValue ?: return
        val converted = result ?: return
        if (!converted.isFinite()) return
        val record = ConversionRecord(
            category = category.name,
            from = fromUnit.name,
            to = toUnit.name,
            input = formatNumber(value),
            result = formatNumber(converted),
        )
        history = (listOf(record) + history)
            .distinctBy { listOf(it.category, it.from, it.to, it.input) }
            .take(12)
        saveConverterHistory(context, history)
        Toast.makeText(context, "已保存换算记录", Toast.LENGTH_SHORT).show()
    }

    fun restoreRecord(record: ConversionRecord) {
        val nextCategoryIndex = converterCategories.indexOfFirst { it.name == record.category }
        if (nextCategoryIndex < 0) return
        val nextCategory = converterCategories[nextCategoryIndex]
        val nextFrom = nextCategory.units.indexOfFirst { it.name == record.from }
        val nextTo = nextCategory.units.indexOfFirst { it.name == record.to }
        if (nextFrom < 0 || nextTo < 0) return
        categoryIndex = nextCategoryIndex
        fromIndex = nextFrom
        toIndex = nextTo
        input = record.input
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "单位换算",
            subtitle = "${converterCategories.size} 类单位 · 含 JSR-385 / Indriya SI 扩展"
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    converterCategories.forEachIndexed { index, item ->
                        MochiChip(
                            label = item.name,
                            selected = categoryIndex == index,
                            onClick = { selectCategory(index) },
                        )
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("从", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        UnitPicker(category.units, fromIndex) { fromIndex = it }
                        MochiTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "数值",
                            singleLine = true,
                            error = if (input.isNotBlank() && inputValue == null) "输入有误" else null,
                            supportingText = "请输入数字",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                            ) {
                                IconButton(onClick = {
                                    val oldFrom = fromIndex
                                    fromIndex = toIndex
                                    toIndex = oldFrom
                                }) {
                                    Icon(Icons.Default.SwapVert, "交换单位", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        Text("到", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        UnitPicker(category.units, toIndex) { toIndex = it }
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("结果", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.Bottom) {
                            AnimatedContent(
                                targetState = if (result == null) "—" else formatNumber(result),
                                transitionSpec = {
                                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.98f, animationSpec = tween(180))) togetherWith
                                        fadeOut(tween(120))
                                },
                                label = "converterResult"
                            ) { animatedValue ->
                                Text(
                                    animatedValue,
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.width(7.dp))
                            Text(toUnit.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 5.dp))
                        }
                        Text(
                            if (result == null) "输入数字后自动换算" else "1 ${fromUnit.name} = ${formatNumber(convertValue(category, fromIndex, toIndex, 1.0))} ${toUnit.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (result != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = {
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("单位换算", formatNumber(result)))
                                    Toast.makeText(context, "已复制结果", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("复制结果")
                                }
                                TextButton(onClick = { saveRecord() }) {
                                    Text("保存记录")
                                }
                            }
                        }
                    }
                }
            }
            item {
                QfSectionHeader("常用参考", "以「${fromUnit.name}」为基准")
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf(1.0, 10.0, 100.0, 1000.0).forEach { base ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${formatNumber(base)} ${fromUnit.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "= ${formatNumber(convertValue(category, fromIndex, toIndex, base))} ${toUnit.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
            if (history.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QfSectionHeader(
                            title = "最近换算",
                            subtitle = "点击可恢复参数",
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            history = emptyList()
                            saveConverterHistory(context, emptyList())
                        }) { Text("清空") }
                    }
                }
                items(history, key = { "${it.category}|${it.from}|${it.to}|${it.input}|${it.result}" }) { record ->
                    MochiListCard(modifier = Modifier.fillMaxWidth().animateItem()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .qfClickable { restoreRecord(record) }
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "${record.input} ${record.from} → ${record.result} ${record.to}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    record.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                history = history.filterNot { it == record }
                                saveConverterHistory(context, history)
                            }) {
                                Icon(Icons.Default.DeleteOutline, "删除记录", Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    if (category.temperature)
                        "温度换算先统一到摄氏，再转到目标单位；0°C = 32°F = 273.15K。"
                    else
                        "常用系数按国际单位制与市制整理；SI 扩展类别（电学 / 磁学 / 放射性 / 光学等）由 JSR-385 unit-api 2.2 + Indriya 2.2.4 的 UnitConverter 计算，结果保留最多 6 位小数，极大或极小的数用科学计数法。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UnitPicker(units: List<UnitDef>, selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth().qfClickable { expanded = true },
            shape = RoundedCornerShape(13.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(units[selected].name, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.ArrowDropDown, "选择单位", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        QfDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.92f),
            minWidth = 0.dp,
            fillWidth = true,
        ) {
            units.forEachIndexed { index, unit ->
                QfDropdownMenuItem(
                    text = { Text(unit.name) },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun convertValue(category: ConvCategory, from: Int, to: Int, value: Double): Double {
    if (category.temperature) {
        val celsius = when (from) {
            0 -> value
            1 -> (value - 32.0) * 5.0 / 9.0
            else -> value - 273.15
        }
        return when (to) {
            0 -> celsius
            1 -> celsius * 9.0 / 5.0 + 32.0
            else -> celsius + 273.15
        }
    }
    return value * category.units[from].factor / category.units[to].factor
}

private fun formatNumber(value: Double): String {
    if (!value.isFinite()) return "—"
    val magnitude = abs(value)
    if (magnitude != 0.0 && (magnitude < 1e-6 || magnitude >= 1e9)) {
        return "%.4e".format(value)
    }
    return DecimalFormat("0.######").format(value)
}