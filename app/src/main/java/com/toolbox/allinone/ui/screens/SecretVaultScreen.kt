package com.toolbox.allinone.ui.screens

import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.security.SecureVaultStore
import com.toolbox.allinone.ui.theme.QfTopAppBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton

data class SecretVaultItem(
    val id: String,
    val name: String,
    val key: String,
    val note: String,
    val tag: String
)

private const val META_PREFS = "qf_secret_vault_meta"
private const val META_KEY = "items"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecretVaultScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(loadVaultItems(context)) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SecretVaultItem?>(null) }
    var pendingReveal by remember { mutableStateOf<String?>(null) }
    var revealed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        SecureVaultStore.migratePlaintext(context, "weather_api_key")
        items = loadVaultItems(context)
    }

    fun persist(next: List<SecretVaultItem>) {
        items = next
        saveVaultItems(context, next)
    }

    val credentialLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = pendingReveal
        pendingReveal = null
        if (result.resultCode == android.app.Activity.RESULT_OK && id != null) {
            revealed = revealed + id
        } else if (id != null) {
            message = "设备验证未完成"
        }
    }

    if (showEditor) {
        SecretVaultEditor(
            initial = editing,
            onDismiss = { showEditor = false; editing = null },
            onSave = { item ->
                val next = if (editing == null) items + item else items.map { if (it.id == item.id) item else it }
                persist(next)
                showEditor = false
                editing = null
                message = "已保存"
            }
        )
        return
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("密钥保管箱") },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { editing = null; showEditor = true }) { Icon(Icons.Default.Add, "添加密钥") }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                "仅保存在本机。敏感值使用 AndroidKeyStore AES/GCM 加密，查看或复制时可使用设备锁屏凭据验证。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Lock, null, modifier = Modifier.size(46.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Text("还没有保存任何密钥")
                        Text("可先把天气 API Key、服务令牌放进这里", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        ElevatedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Key, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                                        if (item.tag.isNotBlank()) Text(item.tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { editing = item; showEditor = true }) { Icon(Icons.Default.Edit, "编辑") }
                                    IconButton(onClick = {
                                        persist(items.filterNot { it.id == item.id })
                                        SecureVaultStore.remove(context, item.key)
                                        revealed = revealed - item.id
                                        message = "已删除"
                                    }) { Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error) }
                                }
                                Spacer(Modifier.height(8.dp))
                                val value = if (revealed.contains(item.id)) SecureVaultStore.get(context, item.key).orEmpty() else "••••••••••••"
                                Text(value.ifBlank { "（空）" }, style = MaterialTheme.typography.bodyMedium)
                                if (item.note.isNotBlank()) Text(item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = {
                                        val keyguard = context.getSystemService(KeyguardManager::class.java)
                                        if (keyguard != null && keyguard.isKeyguardSecure) {
                                            pendingReveal = item.id
                                            val intent = keyguard.createConfirmDeviceCredentialIntent("解锁密钥保管箱", "验证设备凭据后显示密钥")
                                            if (intent != null) credentialLauncher.launch(intent) else revealed = revealed + item.id
                                        } else {
                                            revealed = revealed + item.id
                                            message = "未设置设备锁屏，已直接显示"
                                        }
                                    }) { Icon(Icons.Default.Visibility, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("查看") }
                                    Button(onClick = {
                                        val valueToCopy = SecureVaultStore.get(context, item.key).orEmpty()
                                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                                        clipboard?.setPrimaryClip(ClipData.newPlainText(item.name, valueToCopy))
                                        message = "已复制，20 秒后自动清理"
                                        scope.launch {
                                            delay(20_000)
                                            val current = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                            if (current == valueToCopy) clipboard?.setPrimaryClip(ClipData.newPlainText("", ""))
                                        }
                                    }) { Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("复制") }
                                }
                            }
                        }
                    }
                }
            }
            message?.let {
                Snackbar(modifier = Modifier.padding(12.dp), action = { TextButton(onClick = { message = null }) { Text("关闭") } }) { Text(it) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SecretVaultEditor(initial: SecretVaultItem?, onDismiss: () -> Unit, onSave: (SecretVaultItem) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var secret by remember { mutableStateOf(initial?.let { SecureVaultStore.get(context, it.key).orEmpty() } ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var tag by remember { mutableStateOf(initial?.tag ?: "") }
    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text(if (initial == null) "添加密钥" else "编辑密钥") },
                navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "关闭") } },
                actions = {
                    TextButton(onClick = {
                        if (name.isBlank() || secret.isBlank()) return@TextButton
                        val id = initial?.id ?: UUID.randomUUID().toString()
                        val key = initial?.key ?: "secret_$id"
                        SecureVaultStore.put(context, key, secret)
                        onSave(SecretVaultItem(id, name.trim(), key, note.trim(), tag.trim()))
                    }) { Text("保存") }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(secret, { secret = it }, label = { Text("密钥 / API Key") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
            OutlinedTextField(tag, { tag = it }, label = { Text("分类（可选）") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(note, { note = it }, label = { Text("备注（可选）") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            Text("复制后仅在剪贴板保留 20 秒；旧版明文 weather_api_key 会在首次进入时迁移并删除。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun loadVaultItems(context: Context): List<SecretVaultItem> {
    val prefs = context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)
    val raw = prefs.getString(META_KEY, "[]") ?: "[]"
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let {
                SecretVaultItem(it.optString("id"), it.optString("name"), it.optString("key"), it.optString("note"), it.optString("tag"))
            }
        }
    }.getOrDefault(emptyList())
}

private fun saveVaultItems(context: Context, items: List<SecretVaultItem>) {
    val arr = JSONArray()
    items.forEach { item ->
        arr.put(JSONObject().apply {
            put("id", item.id); put("name", item.name); put("key", item.key); put("note", item.note); put("tag", item.tag)
        })
    }
    context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE).edit().putString(META_KEY, arr.toString()).apply()
}
