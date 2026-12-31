package com.toolbox.allinone.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject
import ui.feice.mochi.basic.MochiTextField


@Composable
fun BmiScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    var height by remember { mutableStateOf(prefs.getString("bmi_height", "170") ?: "170") }
    var weight by remember { mutableStateOf(prefs.getString("bmi_weight", "65") ?: "65") }
    var age by remember { mutableStateOf(prefs.getString("bmi_age", "25") ?: "25") }
    var male by remember { mutableStateOf(prefs.getBoolean("bmi_male", true)) }
    var standard by remember { mutableStateOf(prefs.getString("bmi_standard", "中国") ?: "中国") }
    val history = remember { mutableStateListOf<JSONObject>() }

    if (history.isEmpty()) {
        runCatching {
            val arr = lifeGetArray(prefs, "bmi_history")
            for (i in 0 until arr.length()) history.add(arr.getJSONObject(i))
        }
    }

    val h = height.toDoubleOrNull()
    val w = weight.toDoubleOrNull()
    val a = age.toIntOrNull() ?: 25
    val bmi = if (h != null && w != null && h > 50.0) w / ((h / 100.0) * (h / 100.0)) else null
    val (category, colorHint) = when {
        bmi == null -> "请输入有效身高体重" to MaterialTheme.colorScheme.onSurfaceVariant
        bmi < 18.5 -> "偏瘦" to MaterialTheme.colorScheme.tertiary
        standard == "WHO" && bmi >= 25.0 -> "超重/肥胖范围" to MaterialTheme.colorScheme.error
        standard == "亚太" && bmi >= 23.0 -> "超重/肥胖范围" to MaterialTheme.colorScheme.error
        standard != "WHO" && standard != "亚太" && bmi >= 24.0 -> "超重/肥胖范围" to MaterialTheme.colorScheme.error
        else -> "正常范围" to MaterialTheme.colorScheme.primary
    }
    val healthyLow = h?.let { 18.5 * (it / 100.0) * (it / 100.0) }
    val healthyHigh = h?.let { 23.9 * (it / 100.0) * (it / 100.0) }
    val bodyFat = if (bmi != null) 1.2 * bmi + 0.23 * a - 5.4 - if (male) 10.8 else 0.0 else null
    val bmr = if (h != null && w != null) 10.0 * w + 6.25 * h - 5.0 * a + if (male) 5.0 else -161.0 else null
    val idealWeightLow = h?.let { 18.5 * (it / 100.0) * (it / 100.0) }
    val idealWeightHigh = h?.let { 23.9 * (it / 100.0) * (it / 100.0) }

    fun save() {
        if (bmi == null) return
        val item = JSONObject()
            .put("date", LocalDate.now().toString())
            .put("bmi", (bmi * 10).roundToInt() / 10.0)
            .put("weight", w ?: 0.0)
            .put("height", h ?: 0.0)
            .put("standard", standard)
        history.add(0, item)
        if (history.size > 30) history.removeAt(history.lastIndex)
        val arr = JSONArray(); history.forEach { arr.put(it) }
        lifePutArray(prefs, "bmi_history", arr)
        prefs.edit().putString("bmi_height", height).putString("bmi_weight", weight)
            .putString("bmi_age", age).putBoolean("bmi_male", male).putString("bmi_standard", standard).apply()
    }

    LifePage("BMI 计算", "成人标准、体脂与基础代谢估算", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    LifeRow {
                        MochiTextField(
                            value = height,
                            onValueChange = { height = it.filter { c -> c.isDigit() || c == '.' } },
                            modifier = Modifier.weight(1f),
                            placeholder = "身高 cm",
                            singleLine = true,
                        )
                        MochiTextField(
                            value = weight,
                            onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' } },
                            modifier = Modifier.weight(1f),
                            placeholder = "体重 kg",
                            singleLine = true,
                        )
                    }
                    LifeRow {
                        MochiTextField(
                            value = age,
                            onValueChange = { age = it.filter { c -> c.isDigit() }.take(3) },
                            modifier = Modifier.weight(1f),
                            placeholder = "年龄",
                            singleLine = true,
                        )
                        LifeChip("男", male, onClick = { male = true })
                        LifeChip("女", !male, onClick = { male = false })
                    }
                    LifeRow {
                        listOf("中国", "WHO", "亚太").forEach { s ->
                            LifeChip(s, standard == s, onClick = { standard = s })
                        }
                    }
                    if (a < 18) {
                        Text("未满 18 岁请结合儿童青少年生长曲线评估，本页成人公式仅供参考。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
            item {
                LifeCard {
                    Text("BMI", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(bmi?.let { String.format("%.1f", it) } ?: "--", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text(category, color = colorHint, fontWeight = FontWeight.SemiBold)
                    LifeKeyValue("健康体重参考", if (idealWeightLow != null && idealWeightHigh != null) "${String.format("%.1f", idealWeightLow)} ~ ${String.format("%.1f", idealWeightHigh)} kg" else "--")
                    LifeKeyValue("体脂率估算", if (bodyFat != null) String.format("%.1f", bodyFat) + " %" else "--")
                    LifeKeyValue("基础代谢 BMR", if (bmr != null) "${bmr.roundToInt()} kcal/日" else "--")
                    Button(onClick = { save() }, enabled = bmi != null, modifier = Modifier.fillMaxWidth()) { Text("保存到历史") }
                }
            }
            item { Text("历史趋势（最近 30 条）", fontWeight = FontWeight.SemiBold) }
            if (history.isEmpty()) {
                item { Text("还没有记录，计算后点击保存。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(history.size) { index ->
                val item = history[index]
                LifeCard {
                    LifeRow {
                        Text(item.optString("date"), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text("BMI ${item.optDouble("bmi", 0.0)}", fontWeight = FontWeight.SemiBold)
                        Text("${item.optDouble("weight", 0.0)}kg", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = {
                            history.removeAt(index)
                            val arr = JSONArray(); history.forEach { arr.put(it) }
                            lifePutArray(prefs, "bmi_history", arr)
                        }) { Text("删除") }
                    }
                }
            }
        }
    }
}