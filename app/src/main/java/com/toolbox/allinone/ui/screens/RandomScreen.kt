package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfTopAppBar

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.github.f4b6a3.ulid.UlidCreator
import com.github.f4b6a3.uuid.UuidCreator
import java.security.SecureRandom
import kotlin.math.roundToInt
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField



private const val DRAW_LOTS_DEFAULT = "火锅\n烧烤\n日料\n家常菜\n轻食\n随便"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RandomScreen(navController: NavController) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("随机数", "骰子", "硬币", "抽签", "标识符")

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("随机工具") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(title) }
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (tab) {
                    0 -> RandomNumberSection()
                    1 -> DiceSection()
                    2 -> CoinSection()
                    3 -> DrawLotsSection()
                    else -> IdentifierSection()
                }
            }
        }
    }
}

@Composable
private fun RandomNumberSection() {
    var min by remember { mutableStateOf("1") }
    var max by remember { mutableStateOf("100") }
    var count by remember { mutableFloatStateOf(1f) }
    var unique by remember { mutableStateOf(true) }
    var results by remember { mutableStateOf<List<Int>>(emptyList()) }
    var history by remember { mutableStateOf<List<String>>(emptyList()) }
    var error by remember { mutableStateOf("") }

    fun generate() {
        val first = min.trim().toIntOrNull()
        val second = max.trim().toIntOrNull()
        if (first == null || second == null) {
            error = "最小值和最大值需要是整数"
            return
        }
        val lo = minOf(first, second)
        val hi = maxOf(first, second)
        val amount = count.toInt()
        if (hi.toLong() - lo.toLong() + 1L < amount && unique) {
            error = "区间内没有足够的整数供不重复抽取"
            return
        }
        error = ""
        val generated = if (unique) {
            buildSet {
                while (size < amount) add(secureInt(lo, hi))
            }.toList()
        } else {
            List(amount) { secureInt(lo, hi) }
        }
        results = generated
        history = (listOf(generated.joinToString(" · ")) + history).take(8)
    }

    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("随机整数", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MochiTextField(
                    value = min,
                    onValueChange = { min = it.filter { c -> c.isDigit() || c == '-' } },
                    modifier = Modifier.weight(1f),
                    placeholder = "最小值",
                    singleLine = true,
                )
                MochiTextField(
                    value = max,
                    onValueChange = { max = it.filter { c -> c.isDigit() || c == '-' } },
                    modifier = Modifier.weight(1f),
                    placeholder = "最大值",
                    singleLine = true,
                )
            }
            Text("抽取数量：${count.toInt()}", style = MaterialTheme.typography.bodySmall)
            QfSlider(
                value = count,
                onValueChange = { count = it },
                valueRange = 1f..10f,
                steps = 8
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("不重复抽取", style = MaterialTheme.typography.bodyMedium)
                    Text("多个结果之间不出现相同数字", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                QfSwitch(checked = unique, onCheckedChange = { unique = it })
            }
            if (error.isNotBlank()) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { generate() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Casino, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("生成随机数")
            }
        }
    }

    if (results.isNotEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("本次结果", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    results.take(5).forEach { value ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                value.toString(),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = if (results.size > 3) 20.sp else 30.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (results.size > 5) {
                    Text("另有 ${results.size - 5} 个结果：${results.drop(5).joinToString(" · ")}", style = MaterialTheme.typography.bodySmall)
                }
                val sum = results.sumOf { it.toLong() }
                Text(
                    "合计 $sum · 平均 ${"%.1f".format(results.average())} · 最小 ${results.minOrNull()} · 最大 ${results.maxOrNull()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (history.isNotEmpty()) {
        HistoryBlock(title = "最近生成", values = history) { history = emptyList() }
    }
}

@Composable
private fun DiceSection() {
    var diceCount by remember { mutableFloatStateOf(1f) }
    var sides by remember { mutableIntStateOf(6) }
    var values by remember { mutableStateOf<List<Int>>(emptyList()) }
    var history by remember { mutableStateOf<List<String>>(emptyList()) }
    val sidesOptions = listOf(4, 6, 8, 10, 12, 20)

    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("骰子", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("骰子数量：${diceCount.toInt()}", style = MaterialTheme.typography.bodySmall)
            QfSlider(
                value = diceCount,
                onValueChange = { diceCount = it },
                valueRange = 1f..6f,
                steps = 4
            )
            Text("面数", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                sidesOptions.forEach { option ->
                    MochiChip(
                        label = "D$option",
                        selected = sides == option,
                        onClick = { sides = option },
                    )
                }
            }
            Button(
                onClick = {
                    val roll = List(diceCount.toInt()) { secureInt(1, sides) }
                    values = roll
                    history = (listOf("D$sides: ${roll.joinToString(" + ")} = ${roll.sum()}") + history).take(8)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Casino, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("掷骰子")
            }
        }
    }

    if (values.isNotEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    values.forEach { value ->
                        Surface(
                            modifier = Modifier.size(if (values.size > 4) 46.dp else 62.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    value.toString(),
                                    fontSize = if (values.size > 4) 18.sp else 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
                Text(
                    "合计 ${values.sum()} · 平均 ${"%.2f".format(values.average())} · 最高 ${values.maxOrNull()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (history.isNotEmpty()) {
        HistoryBlock(title = "掷骰记录", values = history) { history = emptyList() }
    }
}

@Composable
private fun CoinSection() {
    var flipCount by remember { mutableFloatStateOf(1f) }
    var heads by remember { mutableIntStateOf(0) }
    var tails by remember { mutableIntStateOf(0) }
    var lastBatch by remember { mutableStateOf<List<Boolean>>(emptyList()) }
    var history by remember { mutableStateOf<List<String>>(emptyList()) }
    val total = heads + tails

    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("抛硬币", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("一次抛 ${flipCount.toInt()} 枚", style = MaterialTheme.typography.bodySmall)
            QfSlider(
                value = flipCount,
                onValueChange = { flipCount = it },
                valueRange = 1f..20f,
                steps = 18
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val batch = List(flipCount.toInt()) { secureInt(0, 1) == 0 }
                        lastBatch = batch
                        heads += batch.count { it }
                        tails += batch.count { !it }
                        history = (listOf(batch.joinToString(" ") { if (it) "正" else "反" }) + history).take(8)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Toll, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("开始抛")
                }
                OutlinedButton(
                    onClick = { heads = 0; tails = 0; lastBatch = emptyList(); history = emptyList() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("清零统计")
                }
            }
        }
    }

    if (lastBatch.isNotEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    lastBatch.joinToString(" · ") { if (it) "正面" else "反面" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "本批 正 ${lastBatch.count { it }} / 反 ${lastBatch.count { !it }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (total > 0) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("正面", "$heads", "%.0f%%".format(heads * 100.0 / total), Modifier.weight(1f))
            StatTile("反面", "$tails", "%.0f%%".format(tails * 100.0 / total), Modifier.weight(1f))
            StatTile("总次数", "$total", "累计", Modifier.weight(1f))
        }
    }

    if (history.isNotEmpty()) {
        HistoryBlock(title = "抛掷记录", values = history) { history = emptyList() }
    }
}

@Composable
private fun DrawLotsSection() {
    var raw by remember { mutableStateOf(DRAW_LOTS_DEFAULT) }
    var drawCount by remember { mutableFloatStateOf(1f) }
    var noRepeat by remember { mutableStateOf(true) }
    var picks by remember { mutableStateOf<List<String>>(emptyList()) }
    var history by remember { mutableStateOf<List<String>>(emptyList()) }
    var error by remember { mutableStateOf("") }

    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("抽签 / 决策", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            MochiTextField(
                value = raw,
                onValueChange = { raw = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "候选内容，一行一个",
                singleLine = false,
                maxLines = 8,
            )
            Text("抽取数量：${drawCount.toInt()}", style = MaterialTheme.typography.bodySmall)
            QfSlider(
                value = drawCount,
                onValueChange = { drawCount = it },
                valueRange = 1f..5f,
                steps = 3
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("不重复抽取", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                QfSwitch(checked = noRepeat, onCheckedChange = { noRepeat = it })
            }
            if (error.isNotBlank()) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    val items = raw.split('\n')
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinct()
                    val amount = drawCount.toInt()
                    if (items.size < amount) {
                        error = "候选内容不足 $amount 个"
                        return@Button
                    }
                    error = ""
                    val result = if (noRepeat) items.shuffled().take(amount) else List(amount) { items.random() }
                    picks = result
                    history = (listOf(result.joinToString(" / ")) + history).take(8)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Shuffle, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("抽签")
            }
        }
    }

    if (picks.isNotEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("抽签结果", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                picks.forEachIndexed { index, value ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primary) {
                            Text(
                                "${index + 1}",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (history.isNotEmpty()) {
        HistoryBlock(title = "抽签记录", values = history) { history = emptyList() }
    }
}

@Composable
private fun IdentifierSection() {
    val kinds = listOf(
        Triple("UUID v4", "随机型标识符，适合通用唯一编号", 0),
        Triple("UUID v7", "按毫秒时间排序，适合数据库主键与日志", 1),
        Triple("ULID", "26 位 Crockford Base32，时间有序且可读", 2),
    )
    var kind by remember { mutableIntStateOf(0) }
    var count by remember { mutableFloatStateOf(5f) }
    var results by remember { mutableStateOf<List<String>>(emptyList()) }
    val clipboard = LocalClipboardManager.current

    fun generate() {
        val amount = count.toInt()
        results = when (kind) {
            0 -> List(amount) { UuidCreator.getRandomBased().toString() }
            1 -> List(amount) { UuidCreator.getTimeOrderedEpoch().toString() }
            else -> List(amount) { UlidCreator.getMonotonicUlid().toString() }
        }
    }

    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("唯一标识符生成", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "一次生成多个 UUID 或 ULID，全部在本机安全随机源生成。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                kinds.forEach { (name, _, value) ->
                    MochiChip(
                        label = name,
                        selected = kind == value,
                        onClick = { kind = value },
                    )
                }
            }
            Text(kinds[kind].second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("生成数量：${count.toInt()}", style = MaterialTheme.typography.bodySmall)
            QfSlider(
                value = count,
                onValueChange = { count = it },
                valueRange = 1f..20f,
                steps = 18
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { generate() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Fingerprint, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("生成标识符")
                }
                if (results.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(results.joinToString("\n")))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("复制全部")
                    }
                }
            }
        }
    }

    if (results.isNotEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("生成结果", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SelectionContainer {
                    Text(
                        results.joinToString("\n"),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, note: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HistoryBlock(title: String, values: List<String>, onClear: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        TextButton(onClick = onClear) { Text("清空") }
    }
    values.forEach { value ->
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Text(
                value,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                maxLines = 2
            )
        }
    }
}

private fun secureInt(from: Int, toInclusive: Int): Int {
    if (from >= toInclusive) return from
    return from + SecureRandom().nextInt(toInclusive - from + 1)
}
