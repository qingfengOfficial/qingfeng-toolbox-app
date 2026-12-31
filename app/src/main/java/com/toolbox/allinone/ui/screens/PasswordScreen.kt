package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import org.json.JSONArray
import java.security.SecureRandom
import kotlin.math.ln
import kotlin.math.pow
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator



private const val PASSWORD_PREFS = "password_generator_prefs"
private const val PASSWORD_HISTORY_KEY = "history"
private val secureRandom = SecureRandom()

private val passphraseWords = listOf(
    "amber", "anchor", "apple", "arrow", "atlas", "autumn", "bamboo", "beacon",
    "berry", "bison", "blade", "bloom", "breeze", "bridge", "bronze", "cabin",
    "cactus", "canyon", "cedar", "cobalt", "comet", "copper", "coral", "cosmos",
    "crane", "crystal", "dawn", "delta", "desert", "dolphin", "dragon", "dream",
    "eagle", "echo", "ember", "falcon", "feather", "fern", "flame", "forest",
    "fossil", "frost", "galaxy", "garden", "glacier", "gold", "granite", "harbor",
    "hazel", "horizon", "island", "ivory", "jade", "jungle", "kite", "lagoon",
    "lantern", "leaf", "lemon", "lily", "lotus", "lunar", "maple", "marble",
    "meadow", "meteor", "mint", "mist", "moon", "moss", "mountain", "nebula",
    "ocean", "olive", "onyx", "orbit", "orchid", "pearl", "pepper", "pine",
    "planet", "plume", "prairie", "quartz", "rain", "raven", "reef", "river",
    "robin", "saffron", "sage", "sail", "shadow", "silver", "sky", "snow",
    "solar", "spark", "spring", "star", "stone", "storm", "summer", "sun",
    "teal", "thunder", "tiger", "timber", "topaz", "trail", "tulip", "valley",
    "velvet", "violet", "wave", "willow", "wind", "winter", "wolf", "zephyr",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasswordScreen(navController: NavController) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PASSWORD_PREFS, Context.MODE_PRIVATE) }
    var mode by remember { mutableIntStateOf(0) }
    val modes = listOf("随机密码", "易记短语", "数字 PIN")
    var length by remember { mutableFloatStateOf(20f) }
    var wordCount by remember { mutableFloatStateOf(4f) }
    var pinLength by remember { mutableFloatStateOf(6f) }
    var useUpper by remember { mutableStateOf(true) }
    var useLower by remember { mutableStateOf(true) }
    var useDigits by remember { mutableStateOf(true) }
    var useSymbols by remember { mutableStateOf(true) }
    var avoidAmbiguous by remember { mutableStateOf(true) }
    var separator by remember { mutableStateOf("-") }
    var capitalizeWords by remember { mutableStateOf(true) }
    var appendNumber by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(true) }
    var history by remember { mutableStateOf(loadPasswordHistory(prefs)) }
    var batch by remember { mutableStateOf<List<String>>(emptyList()) }

    fun generate(): String = when (mode) {
        1 -> generatePassphrase(
            wordCount = wordCount.toInt(),
            separator = separator.ifEmpty { "-" },
            capitalize = capitalizeWords,
            appendNumber = appendNumber,
        )
        2 -> generatePin(pinLength.toInt())
        else -> generateRandomPassword(
            length = length.toInt(),
            pools = buildList {
                if (useUpper) add(if (avoidAmbiguous) "ABCDEFGHJKLMNPQRSTUVWXYZ" else "ABCDEFGHIJKLMNOPQRSTUVWXYZ")
                if (useLower) add(if (avoidAmbiguous) "abcdefghijkmnopqrstuvwxyz" else "abcdefghijklmnopqrstuvwxyz")
                if (useDigits) add(if (avoidAmbiguous) "23456789" else "0123456789")
                if (useSymbols) add("!@#\$%^&*()-_=+[]{}|;:',.<>?/")
            },
        )
    }

    fun regenerate() {
        val next = generate()
        if (next.isBlank()) {
            Toast.makeText(context, "至少选择一种字符类型", Toast.LENGTH_SHORT).show()
            return
        }
        password = next
        visible = true
        history = (listOf(next) + history).distinct().take(30)
        savePasswordHistory(prefs, history)
    }

    fun copy(value: String, label: String = "密码") {
        if (value.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
    }

    val entropy = remember(mode, length, wordCount, pinLength, useUpper, useLower, useDigits, useSymbols, avoidAmbiguous, appendNumber) {
        estimateEntropy(
            mode = mode,
            length = length.toInt(),
            words = wordCount.toInt(),
            pinLength = pinLength.toInt(),
            upper = useUpper,
            lower = useLower,
            digits = useDigits,
            symbols = useSymbols,
            avoidAmbiguous = avoidAmbiguous,
            appendNumber = appendNumber,
        )
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("密码生成") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { regenerate() }) {
                        Icon(Icons.Default.Casino, "重新生成")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                modes.getOrElse(mode) { "随机密码" },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.weight(1f))
                            MochiChip(
                                label = if (visible) "隐藏" else "显示",
                                selected = false,
                                onClick = { visible = !visible },
                                leadingIcon = {
                                    Icon(
                                        if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        null,
                                        Modifier.size(16.dp)
                                    )
                                },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        SelectionContainer {
                            Text(
                                text = when {
                                    password.isBlank() -> "点击下方按钮生成"
                                    visible -> password
                                    else -> "•".repeat(password.length.coerceAtMost(32))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                fontSize = if (visible && password.length > 24) 19.sp else 24.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 32.sp,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { regenerate() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("生成")
                            }
                            OutlinedButton(
                                onClick = { copy(password) },
                                enabled = password.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("复制")
                            }
                            OutlinedButton(
                                onClick = {
                                    batch = List(5) { generate() }.filter { it.isNotBlank() }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Layers, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("批量")
                            }
                        }
                    }
                }
            }

            item {
                TabRow(selectedTabIndex = mode) {
                    modes.forEachIndexed { index, label ->
                        Tab(
                            selected = mode == index,
                            onClick = { mode = index; password = ""; batch = emptyList() },
                            text = { Text(label) }
                        )
                    }
                }
            }

            item {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("生成规则", fontWeight = FontWeight.SemiBold)
                        when (mode) {
                            1 -> {
                                Text("短语词数：${wordCount.toInt()}", style = MaterialTheme.typography.bodySmall)
                                QfSlider(
                                    value = wordCount,
                                    onValueChange = { wordCount = it },
                                    valueRange = 3f..8f,
                                    steps = 4
                                )
                                MochiTextField(
                                    value = separator,
                                    onValueChange = { separator = it.take(3) },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "分隔符",
                                    singleLine = true,
                                )
                                SwitchRow("单词首字母大写", capitalizeWords) { capitalizeWords = it }
                                SwitchRow("末尾追加随机数字", appendNumber) { appendNumber = it }
                            }
                            2 -> {
                                Text("PIN 长度：${pinLength.toInt()}", style = MaterialTheme.typography.bodySmall)
                                QfSlider(
                                    value = pinLength,
                                    onValueChange = { pinLength = it },
                                    valueRange = 4f..12f,
                                    steps = 7
                                )
                                Text("使用 SecureRandom 生成，避免连续重复数字；仍建议仅用于低风险场景。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            else -> {
                                Text("长度：${length.toInt()}", style = MaterialTheme.typography.bodySmall)
                                QfSlider(
                                    value = length,
                                    onValueChange = { length = it },
                                    valueRange = 6f..64f,
                                    steps = 57
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        Triple("大写", useUpper, { value: Boolean -> useUpper = value }),
                                        Triple("小写", useLower, { value: Boolean -> useLower = value }),
                                    ).forEach { (label, checked, setter) ->
                                        MochiChip(
                                            label = label,
                                            selected = checked,
                                            onClick = { setter(!checked) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        Triple("数字", useDigits, { value: Boolean -> useDigits = value }),
                                        Triple("符号", useSymbols, { value: Boolean -> useSymbols = value }),
                                    ).forEach { (label, checked, setter) ->
                                        MochiChip(
                                            label = label,
                                            selected = checked,
                                            onClick = { setter(!checked) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                SwitchRow("排除易混淆字符 0/O、1/l/I", avoidAmbiguous) { avoidAmbiguous = it }
                                Text("至少选择一种字符类型；勾选多种时保证每类至少出现一次。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item {
                val strength = strengthOf(entropy)
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("强度评估", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(strength.first, color = strength.second, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { (entropy / 100.0).coerceIn(0.04, 1.0).toFloat() },
                            modifier = Modifier.fillMaxWidth().height(7.dp),
                            color = strength.second
                        )
                        Row {
                            Text("信息熵约 ${"%.1f".format(entropy)} bit", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.weight(1f))
                            Text("离线破解：${crackTimeLabel(entropy)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "按 100 亿次/秒的离线爆破速度估算；真实安全还取决于网站是否明文存储、是否复用密码。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (batch.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("批量结果", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { batch = emptyList() }) { Text("收起") }
                    }
                }
                items(batch, key = { it }) { value ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                value,
                                modifier = Modifier.weight(1f),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = { copy(value) }) {
                                Icon(Icons.Default.ContentCopy, "复制", Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("最近生成", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            history = emptyList()
                            savePasswordHistory(prefs, emptyList())
                        }) { Text("清空") }
                    }
                }
                items(history.take(12), key = { it }) { value ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (visible) value else "•".repeat(value.length.coerceAtMost(20)),
                                modifier = Modifier.weight(1f),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = { copy(value) }) {
                                Icon(Icons.Default.ContentCopy, "复制", Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "所有密码只在本机生成和保存，不上传网络；历史记录明文存放在应用私有目录，敏感账号建议生成后立即清除历史。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        QfSwitch(checked = checked, onCheckedChange = onChange)
    }
}

private fun generateRandomPassword(length: Int, pools: List<String>): String {
    if (pools.isEmpty()) return ""
    val all = pools.joinToString("")
    val required = pools.map { pool -> pool[secureRandom.nextInt(pool.length)] }.toMutableList()
    while (required.size < length) {
        required.add(all[secureRandom.nextInt(all.length)])
    }
    for (i in required.lastIndex downTo 1) {
        val j = secureRandom.nextInt(i + 1)
        val tmp = required[i]
        required[i] = required[j]
        required[j] = tmp
    }
    return required.joinToString("").take(length)
}

private fun generatePassphrase(
    wordCount: Int,
    separator: String,
    capitalize: Boolean,
    appendNumber: Boolean,
): String {
    val words = List(wordCount) {
        val word = passphraseWords[secureRandom.nextInt(passphraseWords.size)]
        if (capitalize) word.replaceFirstChar { it.uppercase() } else word
    }.toMutableList()
    if (appendNumber) words.add(secureRandom.nextInt(10, 100).toString())
    return words.joinToString(separator)
}

private fun generatePin(length: Int): String {
    var value: String
    var attempts = 0
    do {
        value = buildString {
            repeat(length) { append(secureRandom.nextInt(10)) }
        }
        attempts++
    } while (attempts < 20 && (value.contains("000") || value.contains("111") || value.contains("1234") || value.contains("4321")))
    return value
}

private fun estimateEntropy(
    mode: Int,
    length: Int,
    words: Int,
    pinLength: Int,
    upper: Boolean,
    lower: Boolean,
    digits: Boolean,
    symbols: Boolean,
    avoidAmbiguous: Boolean,
    appendNumber: Boolean,
): Double {
    return when (mode) {
        1 -> words * ln(passphraseWords.size.toDouble()) / ln(2.0) + if (appendNumber) ln(90.0) / ln(2.0) else 0.0
        2 -> pinLength * ln(10.0) / ln(2.0)
        else -> {
            var pool = 0
            if (upper) pool += if (avoidAmbiguous) 24 else 26
            if (lower) pool += if (avoidAmbiguous) 24 else 26
            if (digits) pool += if (avoidAmbiguous) 8 else 10
            if (symbols) pool += 28
            if (pool == 0) 0.0 else length * ln(pool.toDouble()) / ln(2.0)
        }
    }
}

private fun strengthOf(entropy: Double): Pair<String, androidx.compose.ui.graphics.Color> {
    return when {
        entropy < 40 -> "弱" to androidx.compose.ui.graphics.Color(0xFFE53935)
        entropy < 60 -> "中" to androidx.compose.ui.graphics.Color(0xFFFFA000)
        entropy < 80 -> "强" to androidx.compose.ui.graphics.Color(0xFF43A047)
        else -> "极强" to androidx.compose.ui.graphics.Color(0xFF00897B)
    }
}

private fun crackTimeLabel(entropy: Double): String {
    if (entropy >= 128.0) return "远超宇宙年龄"
    val seconds = 2.0.pow(entropy - 1.0) / 1.0e10
    val minute = 60.0
    val hour = minute * 60
    val day = hour * 24
    val year = day * 365.25
    return when {
        seconds < 1 -> "瞬间"
        seconds < minute -> "%.0f 秒".format(seconds)
        seconds < hour -> "%.0f 分钟".format(seconds / minute)
        seconds < day -> "%.0f 小时".format(seconds / hour)
        seconds < year -> "%.0f 天".format(seconds / day)
        seconds < year * 1000 -> "%.0f 年".format(seconds / year)
        seconds < year * 1_000_000 -> "%.0f 千年".format(seconds / year / 1000)
        else -> "%.0e 年".format(seconds / year)
    }
}

private fun loadPasswordHistory(prefs: android.content.SharedPreferences): List<String> {
    val raw = prefs.getString(PASSWORD_HISTORY_KEY, null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
    }.getOrDefault(emptyList())
}

private fun savePasswordHistory(prefs: android.content.SharedPreferences, values: List<String>) {
    val array = JSONArray()
    values.take(30).forEach(array::put)
    prefs.edit().putString(PASSWORD_HISTORY_KEY, array.toString()).apply()
}
