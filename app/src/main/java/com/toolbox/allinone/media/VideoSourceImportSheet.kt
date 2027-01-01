package com.toolbox.allinone.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.update.GithubAccel
import com.toolbox.allinone.update.GithubAccelProbeCancelledException
import com.toolbox.allinone.update.GithubAccelProbeHub
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiTextField
import java.net.HttpURLConnection
import java.net.URL

/** 与音乐「添加自定义音源」一致的三路导入：在线地址 / 本地文件 / 粘贴内容。 */
internal fun looksLikePythonVideoSource(name: String, text: String): Boolean {
    val lowerName = name.lowercase()
    return lowerName.endsWith(".py") ||
        text.contains("class Spider") ||
        text.contains("def searchContent") ||
        text.contains("def search_page")
}

/** 将 GitHub 页面地址转成 raw / jsDelivr 候选地址；其他 HTTP(S) 地址保持原样。 */
internal fun videoSourceUrlCandidates(raw: String): List<String> {
    val target = raw.trim()
    if (!target.startsWith("https://", true) && !target.startsWith("http://", true)) return emptyList()
    val out = linkedSetOf<String>()
    fun addGithub(owner: String, repo: String, branch: String, path: String) {
        out += "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
        out += "https://cdn.jsdelivr.net/gh/$owner/$repo@$branch/$path"
    }
    val gh = Regex("^https://github\\.com/([^/]+)/([^/]+)/(?:blob|raw)/([^/]+)/(.+)$", RegexOption.IGNORE_CASE)
        .find(target)
    if (gh != null) {
        addGithub(gh.groupValues[1], gh.groupValues[2], gh.groupValues[3], gh.groupValues[4].substringBefore('?'))
    } else {
        out += target
        val rawGh = Regex("^https://raw\\.githubusercontent\\.com/([^/]+)/([^/]+)/([^/]+)/(.+)$", RegexOption.IGNORE_CASE)
            .find(target)
        if (rawGh != null) {
            val path = rawGh.groupValues[4].substringBefore('?')
            out += "https://cdn.jsdelivr.net/gh/${rawGh.groupValues[1]}/${rawGh.groupValues[2]}@${rawGh.groupValues[3]}/$path"
        }
    }
    return out.toList()
}

private fun decodeVideoSourceBytes(bytes: ByteArray): String {
    val utf8 = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
    if (utf8.count { it == '\uFFFD' } <= 2) return utf8
    return runCatching { String(bytes, java.nio.charset.Charset.forName("GB18030")) }.getOrDefault(utf8)
}

private fun readBoundedVideoImport(input: java.io.InputStream, maxBytes: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        total += count
        if (total > maxBytes) error("内容超过 4 MB 上限")
        out.write(buffer, 0, count)
    }
    return out.toByteArray()
}

/**
 * 读取在线视频源文本（.py Spider / JSON / TXT / 接口清单）。
 * 支持 GitHub blob 自动改写 raw、raw.githubusercontent 失败回退 jsDelivr，最多 4 MB。
 */
internal suspend fun fetchVideoSourceFromUrl(raw: String, preferredUrls: List<String> = emptyList()): Pair<String, String> = withContext(Dispatchers.IO) {
    val candidates = (preferredUrls.asSequence() + videoSourceUrlCandidates(raw).asSequence()).distinct().toList()
    require(candidates.isNotEmpty()) { "请输入有效的 HTTP/HTTPS 地址" }
    var lastError: String? = null
    for (candidate in candidates) {
        try {
            var current = URL(candidate)
            var redirects = 0
            while (true) {
                val conn = (current.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "QingfengToolbox/2.6")
                    setRequestProperty("Accept", "text/plain, application/json, application/octet-stream, */*")
                    setRequestProperty("Accept-Encoding", "identity")
                }
                try {
                    val code = conn.responseCode
                    if (code in 300..399) {
                        val location = conn.getHeaderField("Location") ?: error("重定向缺少 Location")
                        current = URL(current, location)
                        redirects++
                        require(redirects <= 4) { "重定向次数过多" }
                        require(current.protocol.equals("https", true) || current.protocol.equals("http", true)) {
                            "重定向目标协议不安全"
                        }
                        continue
                    }
                    if (code !in 200..299) error("HTTP $code @ ${current.host}")
                    val bytes = conn.inputStream.use { readBoundedVideoImport(it, 4 * 1024 * 1024) }
                    val text = decodeVideoSourceBytes(bytes).trim()
                    require(text.isNotBlank()) { "内容为空 @ ${current.host}" }
                    val pathName = current.path.orEmpty().substringAfterLast('/').substringBefore('?')
                    val name = pathName.takeIf { it.isNotBlank() } ?: "在线视频源"
                    return@withContext name to text
                } finally {
                    conn.disconnect()
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            lastError = "${runCatching { java.net.URI(candidate).host }.getOrDefault(candidate)}: ${failure.message.orEmpty().take(80)}"
        }
    }
    throw IllegalStateException("读取视频源失败：${lastError ?: "所有地址均不可达"}")
}

@Composable
internal fun VideoSourceImportSheet(
    onDismiss: () -> Unit,
    onImportPython: (name: String, script: String) -> Unit,
    onImportBulkText: (text: String) -> Unit,
    onPickLocalFile: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var pasteText by remember { mutableStateOf("") }
    var showPaste by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }

    fun consumeText(rawName: String, rawText: String) {
        val text = rawText.trim().removePrefix("\uFEFF")
        if (text.isBlank()) {
            message = "内容为空，没有可导入的视频源"
            messageIsError = true
            return
        }
        if (looksLikePythonVideoSource(rawName, text)) {
            val name = if (rawName.lowercase().endsWith(".py")) rawName else "在线视频源.py"
            onImportPython(name, text)
        } else {
            onImportBulkText(text)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text("导入视频源", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text(
                    "支持在线地址、本地文件与直接粘贴；自动识别 Python 影视源（.py）或 JSON / TXT 接口清单。读取后先进入预览确认，不会直接保存。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("在线导入（URL / GitHub）", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                MochiTextField(
                    value = url,
                    onValueChange = { url = it.trim().take(1200) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "https://raw.githubusercontent.com/…/source.py",
                    singleLine = true,
                )
                Button(
                    onClick = {
                        if (loading) return@Button
                        if (url.isBlank()) {
                            message = "请先填写视频源地址"
                            messageIsError = true
                            return@Button
                        }
                        loading = true
                        message = "正在读取在线视频源…"
                        messageIsError = false
                        val rawUrl = url.trim()
                        scope.launch {
                            try {
                                val probeUrl = videoSourceUrlCandidates(rawUrl).firstOrNull { GithubAccel.isAccelerable(it) }
                                val preferred = if (probeUrl != null) {
                                    GithubAccelProbeHub.probeWithDialog(
                                        rawUrl = probeUrl,
                                        title = "视频源加速线路",
                                        subtitle = "读取在线视频源前先探测各加速地址延迟，自动选择最低延迟线路",
                                        actionHint = "即将开始读取在线视频源；如需中止请点右侧「取消」。",
                                    ).map { it.url }
                                } else {
                                    emptyList()
                                }
                                val (name, text) = fetchVideoSourceFromUrl(rawUrl, preferred)
                                loading = false
                                message = "已读取 $name（${text.length} 字符），正在打开预览…"
                                messageIsError = false
                                consumeText(name, text)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (cancelled: GithubAccelProbeCancelledException) {
                                loading = false
                                message = "已取消读取在线视频源"
                                messageIsError = false
                            } catch (error: Exception) {
                                loading = false
                                message = error.message ?: "读取失败"
                                messageIsError = true
                            }
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("读取中…")
                    } else {
                        Icon(Icons.Default.AddLink, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("读取并预览")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { if (!loading) onPickLocalFile() },
                        enabled = !loading,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.FileOpen, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("本地文件", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showPaste = !showPaste },
                        enabled = !loading,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.ContentPaste, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (showPaste) "收起粘贴" else "粘贴内容", maxLines = 1)
                    }
                }
                Text(
                    "本地文件支持 .py / .json / .txt / .js / .zip（OVP 配置包）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (showPaste) {
                    MochiTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        placeholder = "粘贴 Python Spider 脚本，或每行一个「名称,地址」/ JSON 接口清单…",
                        singleLine = false,
                        maxLines = 12,
                    )
                    Button(
                        onClick = {
                            if (pasteText.isBlank()) {
                                message = "请先粘贴视频源内容"
                                messageIsError = true
                            } else {
                                consumeText("粘贴的视频源.py", pasteText)
                            }
                        },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("解析粘贴内容") }
                }
                message?.let { text ->
                    Text(
                        text,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (messageIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    "Python 脚本具备执行与联网能力，只会保存在本机并作为主源加载；请只导入你信任的来源。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !loading, onClick = onDismiss) { Text("关闭") }
        },
    )
}
