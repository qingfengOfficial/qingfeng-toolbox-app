package com.toolbox.allinone.media

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class VideoApiBulkImportResult(
    val sources: List<VideoApiSource>,
    val invalid: List<String>,
    val duplicates: Int = 0,
    val truncated: Int = 0,
)

/**
 * Accepts either a JSON array/object or one interface per line. Supported line forms:
 * `name,https://host/api.php/provide/vod`, `https://host/api.php/provide/vod`, and
 * `name|https://host/api.php/provide/vod|CMS`. No request headers are imported here.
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
        val endpoint = endpointValue.trim().trimEnd(',', '，', ';', '；', '|', '\t')
        if (!isHttpUrl(endpoint) || endpoint.length > 2048 ||
            (!allowInsecureHttp && endpoint.startsWith("http://", true))
        ) {
            invalid += "$label：地址不是可用的 HTTPS 地址${if (allowInsecureHttp) "" else "（私有 HTTP 需单独确认）"}"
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
        val cleanName = nameValue.trim().trim(' ', ',', '，', ';', '；', '|', '\t')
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

    val first = text.firstOrNull { !it.isWhitespace() }
    if (first == '[' || first == '{') {
        val parsed = runCatching {
            val root: Any = if (first == '[') JSONArray(text) else JSONObject(text)
            val array = when (root) {
                is JSONArray -> root
                is JSONObject -> root.optJSONArray("sources")
                    ?: root.optJSONArray("data")
                    ?: root.optJSONArray("list")
                    ?: JSONArray().apply { if (root.has("endpoint") || root.has("url") || root.has("api")) put(root) }
                else -> JSONArray()
            }
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val endpoint = firstJsonString(item, "endpoint", "url", "api", "address", "host")
                val name = firstJsonString(item, "name", "title", "label", "sourceName")
                val kind = firstJsonString(item, "kind", "type", "apiType")
                if (endpoint.isBlank()) {
                    invalid += "第 ${index + 1} 项：缺少 endpoint / url / api"
                    continue
                }
                addCandidate(name, endpoint, kind, "第 ${index + 1} 项")
            }
        }
        if (parsed.isFailure) {
            return VideoApiBulkImportResult(
                emptyList(),
                listOf("JSON 解析失败：${parsed.exceptionOrNull()?.message ?: "格式不正确"}"),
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
            val endpoint = match.value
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

    return VideoApiBulkImportResult(output, invalid.take(20), duplicates, truncated)
}

private fun firstJsonString(item: JSONObject, vararg keys: String): String {
    for (key in keys) {
        val value = item.optString(key).trim()
        if (value.isNotBlank()) return value
    }
    return ""
}

private fun normalizeBulkEndpoint(value: String): String =
    value.trim().trimEnd('/').lowercase()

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
    onDismiss: () -> Unit,
    onImport: (List<VideoApiSource>) -> Unit,
) {
    val context = LocalContext.current
    var raw by remember { mutableStateOf("") }
    var allowInsecureHttp by remember { mutableStateOf(false) }
    val result = remember(raw, existingEndpoints, maxNew, allowInsecureHttp) {
        parseVideoApiBulkImport(raw, existingEndpoints, maxNew, allowInsecureHttp)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量导入视频接口") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text(
                    "每行一个接口：名称,地址 或 地址；也可直接粘贴 JSON 数组。地址含 provide/vod 时自动识别为 CMS 接口。可一键填入内置的 ${VoyageVideoApiPresets.count()} 个视频接口模板，导入前请核对授权。不会导入请求头。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val value = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (value.isNotBlank()) raw = value
                    }) { Text("粘贴剪贴板") }
                    TextButton(onClick = {
                        raw = VoyageVideoApiPresets.asImportText()
                        allowInsecureHttp = false
                    }) { Text("填入内置接口（${VoyageVideoApiPresets.count()}）") }
                    TextButton(onClick = { raw = "" }) { Text("清空") }
                }
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("接口列表") },
                    placeholder = { Text("我的接口,https://example.org/api.php/provide/vod,CMS\nhttps://example.org/api/videos,JSON") },
                    minLines = 7,
                    maxLines = 16,
                )
                if (raw.contains("http://", true)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("允许私有局域网 HTTP", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("仅 localhost、.local 或私有 IP；明文请求头只在可信网络使用。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                        Switch(checked = allowInsecureHttp, onCheckedChange = { allowInsecureHttp = it })
                    }
                }
                Text(
                    "可导入 ${result.sources.size} 个 · 重复 ${result.duplicates} 个 · 无效 ${result.invalid.size} 行${if (result.truncated > 0) " · 超限 ${result.truncated} 个" else ""}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                result.sources.take(5).forEach { source ->
                    Text(
                        "${source.name} · ${if (source.kind == "CMS") "CMS" else "JSON"} · ${sourceEndpointLabel(source.endpoint)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                result.invalid.take(3).forEach { message ->
                    Text(message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    "只添加你有权访问的接口；列表中的第三方片源由你自行确认授权。",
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
