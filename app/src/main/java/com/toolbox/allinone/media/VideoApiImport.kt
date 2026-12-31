package com.toolbox.allinone.media

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import com.toolbox.allinone.ui.theme.QfSwitch
import ui.feice.mochi.basic.MochiTextField

internal data class VideoApiBulkImportResult(
    val sources: List<VideoApiSource>,
    val invalid: List<String>,
    val duplicates: Int = 0,
    val truncated: Int = 0,
)

private val BULK_ENDPOINT_KEYS = arrayOf("endpoint", "url", "api", "address", "host", "apiUrl", "api_url", "baseUrl", "base_url")
private val BULK_NAME_KEYS = arrayOf("name", "title", "label", "sourceName", "source_name")

/**
 * Accepts JSON (array, object with sources/sites/apis/list/data, or a name->url map) or one
 * interface per line. Supported line forms: `name,https://host/api.php/provide/vod`,
 * `https://host/api.php/provide/vod`, `name|https://host/api.php/provide/vod|CMS` and
 * `name=https://host/api.php/provide/vod`. No request headers are imported here.
 *
 * The parser deliberately does not contain a canned provider list. It only turns text
 * supplied by the user into local source records, then applies the same URL and type
 * validation used by the editor.
 */
internal fun parseVideoApiBulkImport(
    raw: String,
    existingEndpoints: Set<String>,
    maxNew: Int = 30,
    allowInsecureHttp: Boolean = false,
): VideoApiBulkImportResult {
    val text = raw.trim().removePrefix("\uFEFF")
    if (text.isBlank()) return VideoApiBulkImportResult(emptyList(), listOf("输入为空"))
    val existing = existingEndpoints.map(::normalizeBulkEndpoint).toHashSet()
    val seen = existing.toMutableSet()
    val output = mutableListOf<VideoApiSource>()
    val invalid = mutableListOf<String>()
    var duplicates = 0
    var truncated = 0

    fun addCandidate(nameValue: String, endpointValue: String, rawKind: String, label: String) {
        val endpoint = endpointValue.trim().trimEnd(',', '，', ';', '；', '|', '\t', '=', ':', '：')
        val looksHttp = endpoint.startsWith("http://", true) || endpoint.startsWith("https://", true)
        if (!looksHttp) {
            invalid += "$label：不是 HTTP(S) 接口地址，已跳过（批量导入只支持 JSON / CMS 接口链接）"
            return
        }
        if (!allowInsecureHttp && endpoint.startsWith("http://", true)) {
            invalid += "$label：地址不是 HTTPS 地址（局域网 HTTP 请在下方开启开关）"
            return
        }
        if (!isHttpUrl(endpoint) || endpoint.length > 2048) {
            invalid += "$label：地址格式无效（仅支持 HTTPS，或已确认的局域网 HTTP）"
            return
        }
        val normalized = normalizeBulkEndpoint(endpoint)
        if (!seen.add(normalized)) {
            duplicates++
            return
        }
        if (output.size >= maxNew) {
            truncated++
            return
        }
        val host = runCatching { Uri.parse(endpoint).host }.getOrNull().orEmpty().ifBlank { "视频接口" }
        val cleanName = nameValue.trim().trim(' ', ',', '，', ';', '；', '|', '\t', '=', ':', '：')
            .ifBlank { host.removePrefix("www.") }
            .take(120)
        val kind = normalizeBulkKind(rawKind, endpoint)
        output += VideoApiSource(
            id = "bulk-${UUID.randomUUID()}",
            name = cleanName,
            kind = kind,
            endpoint = endpoint,
            method = "GET",
            listPath = "data.list",
            titlePath = "title",
            urlPath = "url",
            coverPath = "cover",
            descriptionPath = "description",
            keywordParam = "q",
            pageParam = "page",
            headersJson = "{}",
        )
    }

    fun addJsonItem(item: JSONObject, index: Int) {
        val endpoint = firstJsonString(item, *BULK_ENDPOINT_KEYS)
        val name = firstJsonString(item, *BULK_NAME_KEYS)
        val kind = firstJsonString(item, "kind", "type", "apiType", "api_type")
        if (endpoint.isBlank()) {
            invalid += "第 ${index + 1} 项：缺少 endpoint / url / api"
            return
        }
        addCandidate(name, endpoint, kind, "第 ${index + 1} 项")
    }

    val first = text.firstOrNull { !it.isWhitespace() }
    if (first == '[' || first == '{') {
        val parsed = runCatching {
            val root: Any = if (first == '[') JSONArray(text) else JSONObject(text)
            when (root) {
                is JSONArray -> {
                    for (index in 0 until root.length()) {
                        val item = root.opt(index)
                        when (item) {
                            is JSONObject -> addJsonItem(item, index)
                            is String -> addCandidate("", item, "", "第 ${index + 1} 项")
                            null -> invalid += "第 ${index + 1} 项：内容为空"
                            else -> invalid += "第 ${index + 1} 项：不是接口对象或链接"
                        }
                    }
                }
                is JSONObject -> {
                    val array = root.optJSONArray("sources")
                        ?: root.optJSONArray("data")
                        ?: root.optJSONArray("list")
                        ?: root.optJSONArray("sites")
                        ?: root.optJSONArray("apis")
                        ?: root.optJSONArray("items")
                    if (array != null) {
                        for (index in 0 until array.length()) {
                            val item = array.opt(index)
                            when (item) {
                                is JSONObject -> addJsonItem(item, index)
                                is String -> addCandidate("", item, "", "第 ${index + 1} 项")
                                null -> invalid += "第 ${index + 1} 项：内容为空"
                                else -> invalid += "第 ${index + 1} 项：不是接口对象或链接"
                            }
                        }
                    } else if (firstJsonString(root, *BULK_ENDPOINT_KEYS).isNotBlank()) {
                        addJsonItem(root, 0)
                    } else {
                        // Common alternate shape: { "接口名": "https://..." } or { "分类": { ... } }.
                        val mapped = nameUrlMapToSources(root)
                        if (mapped.length() > 0) {
                            for (index in 0 until mapped.length()) {
                                mapped.optJSONObject(index)?.let { addJsonItem(it, index) }
                            }
                        } else {
                            invalid += "没有找到可导入的接口（支持 sources/data/list/sites/apis 数组、单接口对象或“名称: 地址”映射）"
                        }
                    }
                }
            }
        }
        if (parsed.isFailure) {
            val message = parsed.exceptionOrNull()?.message ?: "格式不正确"
            return VideoApiBulkImportResult(
                emptyList(),
                listOf("JSON 解析失败：$message"),
            )
        }
    } else {
        text.lines().forEachIndexed { index, original ->
            val line = original.trim().trimStart('-', '*').trim()
            if (line.isBlank() || line.startsWith("#") || line.startsWith("//")) return@forEachIndexed
            val match = Regex("""https?://[^\s|,，;；]+""", RegexOption.IGNORE_CASE).find(line)
            if (match == null) {
                invalid += "第 ${index + 1} 行：没有找到 HTTP(S) 地址"
                return@forEachIndexed
            }
            val endpoint = match.value.trimEnd('.', '。', ')', ']', '）')
            val remainder = line.removeRange(match.range)
            val parts = remainder.split('|', ',', '，', ';', '；', '\t')
                .map { it.trim() }
                .filter { it.isNotBlank() }
            val rawKind = parts.firstOrNull { part ->
                part.equals("CMS", true) || part.equals("JSON", true) ||
                    part.contains("苹果CMS", true) || part.contains("APPLE_CMS", true)
            }.orEmpty()
            val name = parts.filterNot { it == rawKind }.joinToString(" ").trim()
            addCandidate(name, endpoint, rawKind, "第 ${index + 1} 行")
        }
    }

    if (output.isEmpty() && invalid.isEmpty() && text.isNotBlank()) {
        invalid += "没有找到可导入的接口"
    }
    return VideoApiBulkImportResult(output, invalid.take(20), duplicates, truncated)
}

private fun nameUrlMapToSources(root: JSONObject): JSONArray {
    val result = JSONArray()
    val keys = root.keys()
    while (keys.hasNext()) {
        val key = keys.next()
        when (val value = root.opt(key)) {
            is String -> if (value.startsWith("http://", true) || value.startsWith("https://", true)) {
                result.put(JSONObject().put("name", key).put("endpoint", value))
            }
            is JSONObject -> {
                val endpoint = firstJsonString(value, *BULK_ENDPOINT_KEYS)
                if (endpoint.isNotBlank()) {
                    val copy = JSONObject(value.toString())
                    if (firstJsonString(copy, *BULK_NAME_KEYS).isBlank()) copy.put("name", key)
                    result.put(copy)
                }
            }
            else -> Unit
        }
    }
    return result
}

private fun firstJsonString(item: JSONObject, vararg keys: String): String {
    for (key in keys) {
        val value = item.optString(key).trim()
        if (value.isNotBlank()) return value
    }
    return ""
}

private fun normalizeBulkEndpoint(value: String): String {
    val trimmed = value.trim().trimEnd('/')
    val schemeEnd = trimmed.indexOf("://")
    if (schemeEnd <= 0) return trimmed.lowercase()
    val scheme = trimmed.substring(0, schemeEnd).lowercase()
    val rest = trimmed.substring(schemeEnd + 3)
    val slash = rest.indexOf('/')
    val authority = (if (slash >= 0) rest.substring(0, slash) else rest).lowercase()
    val path = if (slash >= 0) rest.substring(slash).trimEnd('/') else ""
    return "$scheme://$authority$path"
}

private fun normalizeBulkKind(rawKind: String, endpoint: String): String {
    val normalized = rawKind.uppercase().replace("_", "").replace("-", "")
    return when {
        normalized in setOf("CMS", "APPLECMS", "苹果CMS", "苹果CMSV10") -> "CMS"
        normalized == "JSON" -> "JSON"
        else -> if (
            endpoint.contains("provide/vod", true) ||
            endpoint.contains("apijson.php", true) ||
            endpoint.contains("ac=videolist", true)
        ) "CMS" else "JSON"
    }
}

@Composable
internal fun VideoApiBulkImportDialog(
    existingEndpoints: Set<String>,
    maxNew: Int = 30,
    initialRaw: String = "",
    onDismiss: () -> Unit,
    onImport: (List<VideoApiSource>) -> Unit,
    onImportPython: ((String, String) -> Unit)? = null,
) {
    val context = LocalContext.current
    var raw by remember(initialRaw) { mutableStateOf(initialRaw) }
    var allowInsecureHttp by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var fileMessage by remember { mutableStateOf<String?>(null) }
    val fileScope = rememberCoroutineScope()
    val localFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            fileScope.launch {
                val picked = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                            val out = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(16 * 1024)
                            var total = 0
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                if (total > 4 * 1024 * 1024) error("文件超过 4 MB 上限")
                                out.write(buffer, 0, count)
                            }
                            out.toByteArray()
                        } ?: error("无法读取所选文件")
                        val displayName = runCatching {
                            context.contentResolver.query(
                                uri,
                                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                                null, null, null,
                            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                        }.getOrNull().orEmpty().ifBlank { "本地文件" }
                        val utf8 = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
                        val text = if (utf8.count { it == '\uFFFD' } > 2) {
                            runCatching { String(bytes, java.nio.charset.Charset.forName("GB18030")) }.getOrDefault(utf8)
                        } else utf8
                        displayName to text
                    }
                }
                picked.onSuccess { (name, text) ->
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val looksPython = ext == "py" || text.contains("class Spider") || text.contains("def searchContent")
                    when {
                        looksPython && onImportPython != null -> {
                            fileMessage = "已读取本地 Python 影视源：$name"
                            onImportPython(name, text)
                        }
                        looksPython -> fileMessage = "当前入口暂不支持 Python 影视源，请从「导入 .ovp」入口导入 .py"
                        text.isNotBlank() -> {
                            raw = text
                            fileMessage = "已读取本地文件：$name"
                        }
                        else -> fileMessage = "本地文件内容为空：$name"
                    }
                }.onFailure { error -> fileMessage = error.message ?: "读取本地文件失败" }
            }
        }
    }
    val result = remember(raw, existingEndpoints, maxNew, allowInsecureHttp) {
        parseVideoApiBulkImport(raw, existingEndpoints, maxNew, allowInsecureHttp)
    }
    val shownSources = if (expanded) result.sources else result.sources.take(5)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialRaw.isNotBlank()) "导入视频接口预览" else "导入视频接口") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "每行一个接口：名称,地址、名称|地址|CMS 或 名称=地址；也可粘贴 JSON（支持 sources / sites / apis / data 数组，或“名称: 地址”映射）。地址含 provide/vod 时自动识别为 CMS 接口。支持从本地文件导入（JSON / TXT / JS / PY），.py 会作为本地 Python 影视源导入并设为主源。不会导入请求头。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = {
                        localFileLauncher.launch(
                            arrayOf(
                                "application/json",
                                "text/plain",
                                "text/*",
                                "application/javascript",
                                "application/octet-stream",
                                "*/*",
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50),
                ) { Text("从本地文件导入（JSON / TXT / JS / PY）") }
                fileMessage?.let { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val value = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (value.isNotBlank()) raw = value
                    }) { Text("粘贴剪贴板") }
                    TextButton(onClick = { raw = "" }) { Text("清空") }
                }
                TextButton(
                    onClick = {
                        raw = VoyageVideoApiPresets.asImportText()
                        allowInsecureHttp = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("填入内置接口模板（${VoyageVideoApiPresets.count()} 个）") }
                MochiTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "我的接口,https://example.org/api.php/provide/vod,CMS\nhttps://example.org/api/videos,JSON",
                    singleLine = false,
                    maxLines = 16,
                )
                if (raw.contains("http://", true)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("允许私有局域网 HTTP", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("仅 localhost、.local 或私有 IP；明文请求头只在可信网络使用。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                        QfSwitch(checked = allowInsecureHttp, onCheckedChange = { allowInsecureHttp = it })
                    }
                }
                if (maxNew <= 0) {
                    Text(
                        "本机已保存 30 个视频接口，请先删除不用的接口再导入（云端影视源不占这个名额）。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    "可导入 ${result.sources.size} 个 · 重复 ${result.duplicates} 个 · 无效 ${result.invalid.size} 行${if (result.truncated > 0) " · 超限 ${result.truncated} 个" else ""}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (result.sources.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "预览 ${shownSources.size}/${result.sources.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (result.sources.size > 5) {
                            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起" else "展开全部") }
                        }
                    }
                    shownSources.forEach { source ->
                        Text(
                            "${source.name} · ${if (source.kind == "CMS") "CMS" else "JSON"} · ${sourceEndpointLabel(source.endpoint)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                result.invalid.take(5).forEach { message ->
                    Text(message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                if (result.invalid.size > 5) {
                    Text("另有 ${result.invalid.size - 5} 行无效内容未展开。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    "只添加你有权访问的接口；列表中的第三方片源由你自行确认授权。导入后可在首页查看并测试连接。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(result.sources) },
                enabled = result.sources.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
            ) { Text("导入 ${result.sources.size} 个") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
