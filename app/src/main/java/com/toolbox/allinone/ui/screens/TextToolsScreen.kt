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
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLDecoder
import java.net.URLEncoder

private val textToolModes = listOf("统计", "转换", "编码", "JSON", "正则")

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
            subtitle = "统计 · 转换 · 编码 · JSON · 正则",
            actions = {
                IconButton(onClick = { pasteFromClipboard() }) {
                    Icon(Icons.Default.ContentPaste, "粘贴")
                }
                if (text.isNotEmpty()) {
                    IconButton(onClick = { text = ""; output = "" }) {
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
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = text,
                            onValueChange = {
                                text = it
                                regexError = null
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp),
                            minLines = 5,
                            maxLines = 9,
                            placeholder = { Text("粘贴或输入要处理的文字…") },
                            label = { Text("输入") }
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
                                onClick = { text = ""; output = ""; regexError = null },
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
                        FilterChip(
                            selected = mode == index,
                            onClick = { mode = index; output = ""; regexError = null },
                            label = { Text(label) }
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
                        2 -> "Base64、URL、Unicode、Hex、HTML 转义"
                        3 -> "格式化、压缩、字符串转义"
                        else -> "正则查找与替换，支持分组引用"
                    }
                )
            }
            when (mode) {
                0 -> item { StatsPanel(text) }
                1 -> item { TransformPanel(text) { output = it } }
                2 -> item { EncodingPanel(text) { output = it } }
                3 -> item { JsonPanel(text) { output = it } }
                else -> item {
                    RegexPanel(
                        text = text,
                        pattern = regexPattern,
                        replacement = regexReplacement,
                        error = regexError,
                        onPatternChange = { regexPattern = it; regexError = null },
                        onReplacementChange = { regexReplacement = it; regexError = null },
                        onOutput = { output = it },
                        onError = { regexError = it }
                    )
                }
            }
            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("结果", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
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
        "标点" to punctuation.toString()
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value) ->
                    NativeSurfaceCard(modifier = Modifier.weight(1f)) {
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
        OutlinedTextField(
            value = pattern,
            onValueChange = onPatternChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("正则表达式") },
            placeholder = { Text("例如 \\d+ 或 (\\w+)@(\\w+\\.\\w+)") },
            isError = error != null
        )
        OutlinedTextField(
            value = replacement,
            onValueChange = onReplacementChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("替换为（可选）") },
            placeholder = { Text("用 \$1 引用第一个分组") }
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
                    val matches = regex.findAll(text).take(200).map { it.value }.toList()
                    onOutput(if (matches.isEmpty()) "没有匹配" else matches.joinToString("\n"))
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
                onOutput(if (text.isEmpty()) "没有输入" else "共 ${text.length} 个字符，${text.lines().size} 行")
            }) { Text("只看输入大小") }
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
    val bytes = input.trim().split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .map { it.toInt(16).toByte() }
        .toByteArray()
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
