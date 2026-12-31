package com.toolbox.allinone.media
import com.toolbox.allinone.ui.theme.QfPopupDefaults

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiTextField


/** 音源 API 设置面板：音乐源模式选择（网易云直连 / 自定义代理）+ 预设地址 + 导入 + 测试 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicApiSettingsSheet(
    currentBase: String,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf(currentBase) }
    var mode by remember { mutableStateOf(MusicApiClient.sourceMode) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var importResult by remember { mutableStateOf<String?>(null) }
    var cacheSize by remember { mutableStateOf(com.toolbox.allinone.core.AppContainer.from(context).media.musicCacheSizeBytes()) }
    var cacheCleared by remember { mutableStateOf(false) }

    val presets = listOf(
        MusicApiPreset(
            url = "https://zm.wwoyun.cn",
            label = "蓝钦 宁波节点",
            node = "NeteaseCloudMusicApi 兼容",
            features = "搜索 · 榜单 · 歌单 · 播放链接 · 歌词",
        ),
        MusicApiPreset(
            url = "https://api.neteasemusic.davidblackcn.online",
            label = "DavidBlack 节点",
            node = "NeteaseCloudMusicApi 兼容",
            features = "搜索 · 歌单 · 播放链接 · 歌词",
        ),
    )

    fun test(url: String) {
        testing = true; testResult = null
        scope.launch {
            val old = MusicApiClient.baseUrl
            MusicApiClient.baseUrl = url.trim().trimEnd('/')
            val ok = runCatching { MusicApiClient.search("晴天", 1) }.isSuccess
            MusicApiClient.baseUrl = old
            testing = false
            testResult = if (ok) "连接成功 ✓" else "连接失败，请检查地址或网络"
        }
    }

    fun save() {
        MusicApiClient.saveMode(context, mode)
        if (mode == MusicApiClient.MODE_CUSTOM_PROXY) {
            MusicApiClient.saveBase(context, input)
        }
        onSaved(MusicApiClient.baseUrl)
        onDismiss()
    }

    val jsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                }.getOrNull()
                if (text.isNullOrBlank()) {
                    importResult = "读取文件失败"
                } else {
                    val extracted = extractApiUrlFromJs(text)
                    if (extracted != null) {
                        input = extracted
                        mode = MusicApiClient.MODE_CUSTOM_PROXY
                        testResult = null
                        importResult = "已从 JS 提取地址：$extracted（已自动切换到自定义代理模式）"
                    } else {
                        importResult = "未在 JS 中找到 API 地址，请手动填写"
                    }
                }
            }
        }
    }

    val activeBase = MusicApiClient.baseUrl.trim().trimEnd('/')
    val activeSummary = if (MusicApiClient.sourceMode == MusicApiClient.MODE_NETEASE_DIRECT) {
        "网易云直连 · 搜索 / 榜单 / 歌单 / 播放 / 歌词"
    } else {
        "自定义代理 · ${activeBase.ifBlank { "尚未填写地址" }}"
    }

    ModalBottomSheet(
        shape = QfPopupDefaults.sheetShape,
        onDismissRequest = onDismiss
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp)
        ) {
            Text("音源 API 设置", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("选择在线音乐的数据来源：默认使用直连通道；也可切换到自建 NeteaseCloudMusicApi 兼容服务", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("当前使用", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(activeSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(16.dp))

            // 音乐源模式选择
            Text("音乐源", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (mode == MusicApiClient.MODE_NETEASE_DIRECT) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            ) {
                Row(
                    Modifier.clickable { mode = MusicApiClient.MODE_NETEASE_DIRECT; testResult = null }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Link, null, modifier = Modifier.size(18.dp), tint = if (mode == MusicApiClient.MODE_NETEASE_DIRECT) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("网易云官方直连", fontWeight = FontWeight.Medium)
                        Text("默认 · 免配置 · 使用清风直连通道（搜索/榜单/播放/歌词）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (mode == MusicApiClient.MODE_NETEASE_DIRECT) {
                        Icon(Icons.Default.Check, "当前使用", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (mode == MusicApiClient.MODE_CUSTOM_PROXY) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            ) {
                Row(
                    Modifier.clickable { mode = MusicApiClient.MODE_CUSTOM_PROXY; testResult = null }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Link, null, modifier = Modifier.size(18.dp), tint = if (mode == MusicApiClient.MODE_CUSTOM_PROXY) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("自定义 API 代理", fontWeight = FontWeight.Medium)
                        Text("接入自建 NeteaseCloudMusicApi 服务或第三方节点", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (mode == MusicApiClient.MODE_CUSTOM_PROXY) {
                        Icon(Icons.Default.Check, "当前使用", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // 导入配置文件（始终显示：任何模式下都能导入自定义代理地址，导入后自动切换自定义模式）
            Spacer(Modifier.height(16.dp))
            Text("导入配置文件", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { jsLauncher.launch(arrayOf("text/javascript", "application/javascript", "text/plain", "application/json", "*/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.FileOpen, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("从 JS/配置文件导入 API 地址")
            }
            importResult?.let { msg ->
                Spacer(Modifier.height(6.dp))
                Text(
                    msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (msg.contains("已从")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }

            if (mode == MusicApiClient.MODE_CUSTOM_PROXY) {
                Spacer(Modifier.height(16.dp))

                // 预设节点
                Text("预设节点", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                presets.forEach { preset ->
                    val selected = preset.url == input
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) {
                        Row(
                            Modifier.clickable { input = preset.url; testResult = null }.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Link, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(preset.label, fontWeight = FontWeight.Medium)
                                Text(preset.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                Text(preset.node, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                                Text(preset.features, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            }
                            if (selected) {
                                Icon(Icons.Default.Check, "已选", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text("自定义地址", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                MochiTextField(
                    value = input,
                    onValueChange = { input = it; testResult = null },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "https://your-api.example.com",
                    singleLine = true,
                )

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { test(input) },
                        enabled = !testing && input.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (testing) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("测试中…")
                        } else {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("测试连接")
                        }
                    }
                }

                testResult?.let { result ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        result,
                        color = if (result.contains("成功")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = { save() },
                    enabled = mode != MusicApiClient.MODE_CUSTOM_PROXY || input.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (mode == MusicApiClient.MODE_NETEASE_DIRECT) "使用网易云直连" else "使用自定义代理并保存")
                }

                Spacer(Modifier.height(16.dp))
                // 【省流量】清除音频磁盘缓存入口：显示当前占用 + 一键清理（R93 起上限可在「缓存设置」动态调整，默认 512MB）
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (cacheCleared) "音乐缓存已清除"
                        else "音乐缓存：${formatCacheSize(cacheSize)}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            val media = com.toolbox.allinone.core.AppContainer.from(context).media
                            media.clearMusicCache()
                            cacheSize = media.musicCacheSizeBytes()
                            cacheCleared = true
                        },
                        enabled = cacheSize > 0
                    ) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("清除缓存")
                    }
                }

                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("关闭") }
            }
        }
    }
}

/** 便捷：读取当前已保存的 baseUrl */
fun currentMusicApiBase(context: Context): String {
    MusicApiClient.loadBase(context)
    return MusicApiClient.baseUrl
}

/** 缓存字节数格式化：B/KB/MB */
private fun formatCacheSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> "%.1f MB".format(mb)
        kb >= 1.0 -> "%.0f KB".format(kb)
        else -> "$bytes B"
    }
}

private data class MusicApiPreset(
    val url: String,
    val label: String,
    val node: String,
    val features: String,
)

/** 从 JS/配置文件内容中提取 API 地址 */
private fun extractApiUrlFromJs(js: String): String? {
    // 1) 完整 http(s):// URL（含端口/路径），忽略模板变量 ${...}
    val urlRegex = Regex("https?://[\\w.-]+(?::\\d{2,5})?(?:/[\\w./?=&-]*)?|\\b(?:[\\w-]+\\.)+(?:vercel\\.app|onrender\\.com|railway\\.app|fly\\.dev|glitch\\.me|herokuapp\\.com|netlify\\.app|deno\\.dev|replit\\.dev)(?:/\\S*)?")
    for (m in urlRegex.findAll(js)) {
        val url = m.value.trim().trimEnd('"', '\'', ',', ')', ';', '`', ' ')
        if (url.isNotBlank() && !url.contains("\${")) return url
    }
    // 2) 仅端口（如 PORT=3000 / listen(3000)）→ localhost 占位提示
    val portRegex = Regex("(?:PORT|port)\\s*[:=]\\s*['\"]?(\\d{2,5})|listen\\(\\s*(\\d{2,5})\\s*\\)")
    val port = portRegex.find(js)?.let {
        (it.groupValues[1].ifBlank { it.groupValues[2] }).toIntOrNull()
    }
    if (port != null) {
        return "http://localhost:$port"
    }
    return null
}