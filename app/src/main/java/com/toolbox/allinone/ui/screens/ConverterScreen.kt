@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.qfClickable
import java.text.DecimalFormat
import kotlin.math.abs

private data class UnitDef(val name: String, val factor: Double)

private data class ConvCategory(
    val name: String,
    val units: List<UnitDef>,
    val temperature: Boolean = false
)

private val converterCategories = listOf(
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
    )
)

@Composable
fun ConverterScreen(navController: NavController) {
    val context = LocalContext.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    var categoryIndex by remember { mutableIntStateOf(0) }
    var fromIndex by remember { mutableIntStateOf(0) }
    var toIndex by remember { mutableIntStateOf(1) }
    var input by remember { mutableStateOf("1") }
    val category = converterCategories[categoryIndex]
    val fromUnit = category.units[fromIndex]
    val toUnit = category.units[toIndex]
    val inputValue = input.toDoubleOrNull()
    val result = inputValue?.let { convertValue(category, fromIndex, toIndex, it) }

    fun selectCategory(index: Int) {
        categoryIndex = index
        fromIndex = 0
        toIndex = if (converterCategories[index].units.size > 1) 1 else 0
        input = "1"
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "单位换算",
            subtitle = "长度 / 重量 / 温度 / 面积 / 体积 / 速度 / 数据 / 时间 / 角度 / 压力"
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
                        FilterChip(
                            selected = categoryIndex == index,
                            onClick = { selectCategory(index) },
                            label = { Text(item.name) }
                        )
                    }
                }
            }
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("从", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        UnitPicker(category.units, fromIndex) { fromIndex = it }
                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("数值") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            isError = input.isNotEmpty() && inputValue == null,
                            supportingText = {
                                if (input.isNotEmpty() && inputValue == null) Text("请输入数字")
                            }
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
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("结果", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                if (result == null) "—" else formatNumber(result),
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(toUnit.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 5.dp))
                        }
                        Text(
                            if (result == null) "输入数字后自动换算" else "1 ${fromUnit.name} = ${formatNumber(convertValue(category, fromIndex, toIndex, 1.0))} ${toUnit.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (result != null) {
                            TextButton(onClick = {
                                clipboard?.setPrimaryClip(ClipData.newPlainText("单位换算", formatNumber(result)))
                                Toast.makeText(context, "已复制结果", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("复制结果")
                            }
                        }
                    }
                }
            }
            item {
                QfSectionHeader("常用参考", "以「${fromUnit.name}」为基准")
            }
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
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
            item {
                Text(
                    if (category.temperature) "温度换算先统一到摄氏，再转到目标单位；0°C = 32°F = 273.15K。"
                    else "换算系数按国际单位制与常用市制整理，结果保留最多 6 位小数；极大或极小的数用科学计数法。",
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
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            units.forEachIndexed { index, unit ->
                DropdownMenuItem(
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
