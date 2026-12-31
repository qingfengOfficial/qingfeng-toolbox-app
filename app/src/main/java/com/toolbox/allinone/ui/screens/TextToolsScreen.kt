@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.texttools.BaseConverter
import com.toolbox.allinone.texttools.PinyinConverter
import com.toolbox.allinone.texttools.PinyinSeparator
import com.toolbox.allinone.texttools.PinyinStyle
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLDecoder
import java.net.URLEncoder
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField




private val textToolModes = listOf("统计", "转换", "行处理", "编码", "JSON", "正则", "进制", "拼音")

@Composable
fun TextToolsScreen(navController: NavController) {
    val context = LocalContext.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    var text by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var mode by remember { mutableIntStateOf(0) }
    var regexPattern by remember { mutableStateOf("") }
    var regexReplacement by remember { mutableStateOf("") }
    var regexError by remember { mutableStateOf<String?>(null) }
    var lastSnapshot by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun applyOutput(value: String) {
        lastSnapshot = text to output
        output = value
    }

    fun undoLast() {
        val snapshot = lastSnapshot ?: return
        text = snapshot.first
        output = snapshot.second
        lastSnapshot = null
    }

    fun copyResult() {
        if (output.isEmpty()) return
        clipboard?.setPrimaryClip(ClipData.newPlainText("文字工具", output))
        Toast.makeText(context, "已复制到剪贴板", Toast.LENGTH_SHORT).show()
    }

    fun shareResult() {
        if (output.isEmpty()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, output)
        }
        context.startActivity(Intent.createChooser(intent, "分享结果"))
    }

    fun pasteFromClipboard() {
        val value = clipboard?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        if (value.isNotEmpty()) {
            text = value
            Toast.makeText(context, "已粘贴", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "剪贴板是空的", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "文字工具",
            subtitle = "统计 · 转换 · 行处理 · 编码 · JSON · 正则 · 拼音",
            actions = {
                IconButton(onClick = { pasteFromClipboard() }) {
                    Icon(Icons.Default.ContentPaste, "粘贴")
                }
                if (text.isNotEmpty()) {
                    IconButton(onClick = { text = ""; output = ""; lastSnapshot = null }) {
                        Icon(Icons.Default.DeleteSweep, "清空")
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MochiTextField(
                            value = text,
                            onValueChange = {
                                text = it
                                regexError = null
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp),
                            placeholder = "粘贴或输入要处理的文字…",
                            singleLine = false,
                            maxLines = 9,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${text.length} 字符 · ${text.toByteArray().size} 字节",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { pasteFromClipboard() }) { Text("粘贴") }
                            TextButton(
                                onClick = { text = ""; output = ""; regexError = null; lastSnapshot = null },
                                enabled = text.isNotEmpty()
                            ) { Text("清空") }
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    textToolModes.forEachIndexed { index, label ->
                        MochiChip(
                            label = label,
                            selected = mode == index,
                            onClick = { mode = index; output = ""; regexError = null; lastSnapshot = null },
                        )
                    }
                }
            }
            item {
                QfSectionHeader(
                    title = textToolModes.getOrElse(mode) { "工具" },
                    subtitle = when (mode) {
                        0 -> "字符、字数、行数、字节、中文、数字、标点"
                        1 -> "大小写、去空行、合并空格、全角半角"
                        2 -> "去重、空行清理、排序、倒序、行号"
                        3 -> "Base64、URL、Unicode、Hex、HTML 转义"
                        4 -> "格式化、压缩、字符串转义"
                        5 -> "正则查找、替换、仅保留或删除匹配"
                        6 -> "二/八/十/十六/32/36 进制互转，支持负数与大数"
                        else -> "全拼、声调、首字母，支持分隔符与大写"
                    }
                )
            }
            when (mode) {
                0 -> item { StatsPanel(text) }
                1 -> item { TransformPanel(text) { applyOutput(it) } }
                2 -> item { LinePanel(text) { applyOutput(it) } }
                3 -> item { EncodingPanel(text) { applyOutput(it) } }
                4 -> item { JsonPanel(text) { applyOutput(it) } }
                5 -> item {
                    RegexPanel(
                        text = text,
                        pattern = regexPattern,
                        replacement = regexReplacement,
                        error = regexError,
                        onPatternChange = { regexPattern = it; regexError = null },
                        onReplacementChange = { regexReplacement = it; regexError = null },
                        onOutput = { applyOutput(it) },
                        onError = { regexError = it }
                    )
                }
                6 -> item { BaseConvertPanel(text) { applyOutput(it) } }
                else -> item { PinyinPanel(text) { applyOutput(it) } }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("结果", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            if (lastSnapshot != null) {
                                TextButton(onClick = { undoLast() }) { Text("撤销") }
                            }
                            TextButton(onClick = { copyResult() }, enabled = output.isNotEmpty()) {
                                Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("复制")
                            }
                            TextButton(onClick = { shareResult() }, enabled = output.isNotEmpty()) {
                                Icon(Icons.Default.Share, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("分享")
                            }
                        }
                        SelectionContainer {
                            Text(
                                output.ifEmpty { "结果会显示在这里" },
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (output.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        TextButton(
                            onClick = {
                                lastSnapshot = text to output
                                text = output
                                output = ""
                            },
                            enabled = output.isNotEmpty()
                        ) { Text("把结果作为新的输入") }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsPanel(text: String) {
    val chars = text.length
    val noSpace = text.count { !it.isWhitespace() }
    val words = if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size
    val lines = if (text.isEmpty()) 0 else text.lines().size
    val bytes = text.toByteArray().size
    val chinese = text.count { it.code in 0x4E00..0x9FFF }
    val digits = text.count { it.isDigit() }
    val punctuation = text.count { !it.isLetterOrDigit() && !it.isWhitespace() }
    val items = listOf(
        "字符" to chars.toString(),
        "不含空格" to noSpace.toString(),
        "字数" to words.toString(),
        "行数" to lines.toString(),
        "字节" to bytes.toString(),
        "中文" to chinese.toString(),
        "数字" to digits.toString(),
        "标点" to punctuation.toString(),
        "空行" to text.lines().count { it.isBlank() }.toString(),
        "非空行" to text.lines().count { it.isNotBlank() }.toString(),
        "最长行" to (text.lines().maxOfOrNull { it.length } ?: 0).toString(),
        "不重复行" to text.lines().filter { it.isNotBlank() }.distinct().size.toString()
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value) ->
                    MochiListCard(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransformPanel(text: String, onOutput: (String) -> Unit) {
    val firstRow = listOf(
        "大写" to { text.uppercase() },
        "小写" to { text.lowercase() },
        "首字母大写" to { titleCase(text) },
        "反转" to { text.reversed() }
    )
    val secondRow = listOf(
        "去首尾空格" to { text.trim() },
        "去空行" to { text.lines().filter { it.isNotBlank() }.joinToString("\n") },
        "合并空格" to { text.replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n") },
        "全角转半角" to { toHalfWidth(text) },
        "半角转全角" to { toFullWidth(text) }
    )
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ActionRow(firstRow, onOutput)
        ActionRow(secondRow, onOutput)
    }
}

@Composable
private fun ActionRow(actions: List<Pair<String, () -> String>>, onOutput: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        actions.forEach { (label, action) ->
            TextButton(onClick = { onOutput(action()) }) { Text(label) }
        }
    }
}

@Composable
private fun LinePanel(text: String, onOutput: (String) -> Unit) {
    val lines = text.lines()
    val nonEmpty = lines.filter { it.isNotBlank() }
    val firstRow = listOf(
        "去重（保序）" to { lines.distinct().joinToString("\n") },
        "去重并去空行" to { nonEmpty.distinct().joinToString("\n") },
        "删除空行" to { nonEmpty.joinToString("\n") },
        "倒序行" to { lines.reversed().joinToString("\n") }
    )
    val secondRow = listOf(
        "升序排序" to { lines.sorted().joinToString("\n") },
        "降序排序" to { lines.sortedDescending().joinToString("\n") },
        "去首尾空白" to { lines.joinToString("\n") { it.trim() } },
        "添加行号" to { lines.mapIndexed { index, line -> "${index + 1}. $line" }.joinToString("\n") },
        "移除行号" to { lines.joinToString("\n") { it.replace(Regex("^\\s*\\d+[.、):：\\-]\\s*"), "") } }
    )
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ActionRow(firstRow, onOutput)
        ActionRow(secondRow, onOutput)
    }
}

@Composable
private fun EncodingPanel(text: String, onOutput: (String) -> Unit) {
    val firstRow = listOf(
        "Base64 编码" to { Base64.encodeToString(text.toByteArray(), Base64.NO_WRAP) },
        "Base64 解码" to { runCatching { String(Base64.decode(text.trim(), Base64.NO_WRAP)) }.getOrElse { "解码失败：不是有效的 Base64" } },
        "URL 编码" to { URLEncoder.encode(text, "UTF-8") },
        "URL 解码" to { runCatching { URLDecoder.decode(text, "UTF-8") }.getOrElse { "解码失败：不是有效的 URL 编码" } }
    )
    val secondRow = listOf(
        "Unicode 转义" to { unicodeEscape(text) },
        "Unicode 还原" to { unicodeUnescape(text) },
        "Hex 编码" to { hexEncode(text) },
        "Hex 解码" to { hexDecode(text) ?: "解码失败：不是有效的十六进制" },
        "HTML 转义" to { htmlEscape(text) },
        "HTML 还原" to { htmlUnescape(text) }
    )
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ActionRow(firstRow, onOutput)
        ActionRow(secondRow, onOutput)
    }
}

@Composable
private fun JsonPanel(text: String, onOutput: (String) -> Unit) {
    val actions = listOf(
        "格式化" to { prettyJson(text) },
        "压缩" to { compactJson(text) },
        "转义为字符串" to { JSONObject.quote(text) },
        "去掉字符串转义" to { unquoteJson(text) }
    )
    ActionRow(actions, onOutput)
}

@Composable
private fun BaseConvertPanel(text: String, onOutput: (String) -> Unit) {
    var fromBase by remember { mutableIntStateOf(10) }
    var toBase by remember { mutableIntStateOf(16) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("输入进制", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            BaseConverter.presets.forEach { base ->
                MochiChip(
                    label = baseLabel(base),
                    selected = fromBase == base,
                    onClick = { fromBase = base },
                )
            }
        }
        Text("输出进制", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            BaseConverter.presets.forEach { base ->
                MochiChip(
                    label = baseLabel(base),
                    selected = toBase == base,
                    onClick = { toBase = base },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            TextButton(onClick = { onOutput(BaseConverter.convert(text, fromBase, toBase)) }) { Text("转换") }
            TextButton(onClick = { val old = fromBase; fromBase = toBase; toBase = old }) { Text("交换进制") }
        }
        Text(
            "支持 0x / 0b / 0o / 0d 前缀（与输入进制匹配时自动忽略），输出字母统一大写。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun baseLabel(base: Int): String = when (base) {
    2 -> "二进制"
    8 -> "八进制"
    10 -> "十进制"
    16 -> "十六进制"
    else -> "$base 进制"
}

@Composable
private fun PinyinPanel(text: String, onOutput: (String) -> Unit) {
    var styleIndex by remember { mutableIntStateOf(0) }
    var separatorIndex by remember { mutableIntStateOf(0) }
    var uppercase by remember { mutableStateOf(false) }
    val styles = PinyinStyle.entries
    val separators = PinyinSeparator.entries
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("输出样式", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                styles.forEachIndexed { index, style ->
                    MochiChip(
                        label = style.label,
                        selected = styleIndex == index,
                        onClick = { styleIndex = index },
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("音节分隔", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                separators.forEachIndexed { index, separator ->
                    MochiChip(
                        label = separator.label,
                        selected = separatorIndex == index,
                        onClick = { separatorIndex = index },
                    )
                }
                MochiChip(
                    label = "大写",
                    selected = uppercase,
                    onClick = { uppercase = !uppercase },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "多音字取常用首选读音，非中文字符与换行原样保留。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = {
                    onOutput(
                        PinyinConverter.convert(
                            text = text,
                            style = styles.getOrElse(styleIndex) { PinyinStyle.FULL },
                            separator = separators.getOrElse(separatorIndex) { PinyinSeparator.NONE },
                            uppercase = uppercase,
                        )
                    )
                },
                enabled = text.isNotBlank()
            ) { Text("生成拼音") }
        }
    }
}

@Composable
private fun RegexPanel(
    text: String,
    pattern: String,
    replacement: String,
    error: String?,
    onPatternChange: (String) -> Unit,
    onReplacementChange: (String) -> Unit,
    onOutput: (String) -> Unit,
    onError: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MochiTextField(
            value = pattern,
            onValueChange = onPatternChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = "例如 \\d+ 或 (\\w+)@(\\w+\\.\\w+)",
            singleLine = true,
            error = if (error != null) "输入有误" else null,
        )
        MochiTextField(
            value = replacement,
            onValueChange = onReplacementChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = "用 \$1 引用第一个分组",
            singleLine = true,
        )
        if (error != null) {
            Text(error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            TextButton(onClick = {
                val compiled = runCatching { Regex(pattern) }
                val regex = compiled.getOrNull()
                if (regex == null) {
                    onError("正则写错了：${compiled.exceptionOrNull()?.message ?: "无法解析"}")
                } else {
                    val preview = regex.findAll(text).take(200).toList()
                    val totalMatches = if (preview.size < 200) preview.size else regex.findAll(text).count()
                    onOutput(
                        if (preview.isEmpty()) "没有匹配"
                        else "共 $totalMatches 处匹配：\n" + preview.joinToString("\n") { "位置 ${it.range.first + 1}: ${it.value}" }
                    )
                }
            }) { Text("查找全部") }
            TextButton(onClick = {
                val compiled = runCatching { Regex(pattern) }
                val regex = compiled.getOrNull()
                if (regex == null) {
                    onError("正则写错了：${compiled.exceptionOrNull()?.message ?: "无法解析"}")
                } else {
                    val replaced = runCatching { regex.replace(text, replacement) }
                    if (replaced.isSuccess) {
                        onOutput(replaced.getOrThrow())
                    } else {
                        onError("替换失败：${replaced.exceptionOrNull()?.message ?: "请检查分组引用"}")
                    }
                }
            }) { Text("替换") }
            TextButton(onClick = {
                val compiled = runCatching { Regex(pattern) }
                val regex = compiled.getOrNull()
                if (regex == null) {
                    onError("正则写错了：${compiled.exceptionOrNull()?.message ?: "无法解析"}")
                } else {
                    val matchCount = regex.findAll(text).take(10001).count()
                    val countLabel = if (matchCount > 10000) "超过 10000 处匹配" else "$matchCount 处匹配"
                    onOutput(if (text.isEmpty()) "没有输入" else "共 ${text.length} 个字符，${text.lines().size} 行；$countLabel")
                }
            }) { Text("匹配统计") }
            TextButton(onClick = {
                val compiled = runCatching { Regex(pattern) }
                val regex = compiled.getOrNull()
                if (regex == null) {
                    onError("正则写错了：${compiled.exceptionOrNull()?.message ?: "无法解析"}")
                } else {
                    val matches = regex.findAll(text).map { it.value }.toList()
                    onOutput(if (matches.isEmpty()) "没有匹配" else matches.joinToString("\n"))
                }
            }) { Text("仅保留匹配") }
            TextButton(onClick = {
                val compiled = runCatching { Regex(pattern) }
                val regex = compiled.getOrNull()
                if (regex == null) {
                    onError("正则写错了：${compiled.exceptionOrNull()?.message ?: "无法解析"}")
                } else {
                    onOutput(runCatching { regex.replace(text, "") }.getOrElse { "删除失败：${it.message ?: "请检查正则"}" })
                }
            }) { Text("删除匹配") }
        }
    }
}

private fun titleCase(input: String): String =
    input.replace(Regex("\\b\\w")) { it.value.uppercase() }

private fun toHalfWidth(input: String): String = buildString {
    input.forEach { char ->
        when {
            char.code == 0x3000 -> append(' ')
            char.code in 0xFF01..0xFF5E -> append((char.code - 0xFEE0).toChar())
            else -> append(char)
        }
    }
}

private fun toFullWidth(input: String): String = buildString {
    input.forEach { char ->
        when {
            char == ' ' -> append('\u3000')
            char.code in 0x21..0x7E -> append((char.code + 0xFEE0).toChar())
            else -> append(char)
        }
    }
}

private fun unicodeEscape(input: String): String = buildString {
    input.forEach { char ->
        if (char.code > 127) append("\\u%04X".format(char.code)) else append(char)
    }
}

private fun unicodeUnescape(input: String): String =
    Regex("\\\\u([0-9a-fA-F]{4})").replace(input) { match ->
        match.groupValues[1].toInt(16).toChar().toString()
    }

private fun hexEncode(input: String): String =
    input.toByteArray(Charsets.UTF_8).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

private fun hexDecode(input: String): String? = runCatching {
    val cleaned = input.filterNot { it.isWhitespace() }
    require(cleaned.isNotEmpty() && cleaned.length % 2 == 0 && cleaned.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' })
    val bytes = ByteArray(cleaned.length / 2) { index ->
        cleaned.substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
    String(bytes, Charsets.UTF_8)
}.getOrNull()

private fun htmlEscape(input: String): String = input
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")

private fun htmlUnescape(input: String): String = input
    .replace("&quot;", "\"")
    .replace("&gt;", ">")
    .replace("&lt;", "<")
    .replace("&amp;", "&")

private fun prettyJson(input: String): String = runCatching {
    val trimmed = input.trim()
    if (trimmed.startsWith("{")) JSONObject(trimmed).toString(2) else JSONArray(trimmed).toString(2)
}.getOrElse { "JSON 解析失败：${it.message ?: "格式不正确"}" }

private fun compactJson(input: String): String = runCatching {
    val trimmed = input.trim()
    if (trimmed.startsWith("{")) JSONObject(trimmed).toString() else JSONArray(trimmed).toString()
}.getOrElse { "JSON 解析失败：${it.message ?: "格式不正确"}" }

private fun unquoteJson(input: String): String = runCatching {
    val value = JSONTokener(input.trim()).nextValue()
    if (value is String) value else value.toString()
}.getOrElse { "不是有效的 JSON 字符串" }
