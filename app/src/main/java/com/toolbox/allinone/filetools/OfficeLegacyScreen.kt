package com.toolbox.allinone.filetools

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import ui.feice.mochi.basic.MochiTextField


private const val SAMPLE_CSV = "名称,数量,说明\n苹果,3,示例数据\n香蕉,12,\"带,逗号\"" 
private const val MAX_INPUT_BYTES = 32 * 1024 * 1024

/** R77 / 开源清单 #39：Apache POI 旧版 Office 读取与 CSV→XLS 导出。 */
@Composable
fun OfficeLegacyScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<OfficeExtractResult?>(null) }
    var previewText by remember { mutableStateOf("") }
    var csv by remember { mutableStateOf(SAMPLE_CSV) }
    var sheetName by remember { mutableStateOf("Sheet1") }

    fun toast(msg: String) { Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        status = "正在读取文件…"
        result = null
        previewText = ""
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val name = queryDisplayName(context, uri) ?: "未命名"
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val buf = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val n = input.read(chunk)
                            if (n <= 0) break
                            total += n
                            if (total > MAX_INPUT_BYTES) throw IllegalStateException("文件超过 32MB 限制")
                            buf.write(chunk, 0, n)
                        }
                        buf.toByteArray()
                    } ?: throw IllegalStateException("无法打开文件流")
                    val parsed = OfficeLegacyEngine.extract(name, bytes)
                    parsed to name
                }
            }.onSuccess { (parsed, name) ->
                result = parsed
                previewText = buildPreview(parsed)
                status = "已解析：$name"
            }.onFailure {
                status = "解析失败：${it.message ?: it.javaClass.simpleName}"
            }
            loading = false
        }
    }

    val creator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.ms-excel")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val bytes = OfficeLegacyEngine.csvToXls(csv, sheetName)
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IllegalStateException("无法写入目标文件")
            bytes.size
        }.onSuccess { toast("已生成 xls：${it / 1024.coerceAtLeast(1)} KB") }
            .onFailure { toast("导出失败：${it.message ?: "未知错误"}") }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(onBack = onBack, title = "Office 旧版文档", subtitle = "Apache POI 6.0.0 · poi + poi-scratchpad")
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("读取文档") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("CSV → XLS") })
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (tab == 0) {
                item {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("读取旧版二进制 Office", fontWeight = FontWeight.SemiBold)
                            Text(
                                "支持 .xls（表格单元格）、.doc（正文）、.ppt（逐页文本）。.xlsx / .docx / .pptx 属于 OOXML，需要额外的 poi-ooxml，不在本页依赖范围内，本页会明确拒绝。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = { picker.launch(arrayOf("*/*")) },
                                enabled = !loading,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Description, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("选择 .xls / .doc / .ppt 文件")
                            }
                            if (loading) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("处理中…", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                val parsed = result
                if (parsed != null) {
                    item {
                        Text("解析结果 · ${parsed.kind}", fontWeight = FontWeight.SemiBold)
                    }
                    if (parsed.sheets.isNotEmpty()) {
                        parsed.sheets.forEach { sheet ->
                            item {
                                Text("${sheet.name} · ${sheet.rows.size} 行", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            items(sheet.rows.size) { index ->
                                val row = sheet.rows[index]
                                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)) {
                                    Text(
                                        "${index + 1}. " + row.joinToString("  |  "),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        maxLines = 3,
                                    )
                                }
                            }
                        }
                    }
                    if (parsed.text.isNotBlank()) {
                        item {
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                                Text(
                                    parsed.text,
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).padding(12.dp),
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                )
                            }
                        }
                    }
                    if (previewText.isNotBlank() && parsed.sheets.isEmpty()) {
                        item { Text("共 ${previewText.length} 个字符", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            } else {
                item {
                    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("CSV 文本生成 BIFF8 .xls", fontWeight = FontWeight.SemiBold)
                            Text(
                                "由 HSSFWorkbook 直接写出 .xls；支持双引号转义与字段内逗号。上限 65535 行 / 40 列预览。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            MochiTextField(
                                value = sheetName,
                                onValueChange = { sheetName = it.take(31) },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = "工作表名",
                                singleLine = true,
                            )
                            MochiTextField(
                                value = csv,
                                onValueChange = { csv = it },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp),
                                placeholder = "CSV 内容",
                                singleLine = false,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            )
                            OutlinedButton(
                                onClick = { creator.launch("office-export.xls") },
                                enabled = csv.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Download, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("选择位置并导出 .xls")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildPreview(result: OfficeExtractResult): String {
    if (result.sheets.isNotEmpty()) {
        return result.sheets.joinToString("\n\n") { sheet ->
            "${sheet.name}\n" + sheet.rows.joinToString("\n") { it.joinToString("\t") }
        }
    }
    return result.text
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
