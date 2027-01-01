package com.toolbox.allinone.ui.screens

import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.feel.QfPasswordRevealText
import com.toolbox.allinone.feel.QfPasswordVisibilityButton
import com.toolbox.allinone.security.SecureVaultStore
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfEmptyPanel
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField




data class SecretVaultItem(
    val id: String,
    val name: String,
    val key: String,
    val note: String,
    val tag: String,
    val updatedAt: Long = 0L
)

private const val META_PREFS = "qf_secret_vault_meta"
private const val META_KEY = "items"

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SecretVaultScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var items by remember { mutableStateOf(loadVaultItems(context)) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SecretVaultItem?>(null) }
    var pendingReveal by remember { mutableStateOf<String?>(null) }
    var pendingCopy by remember { mutableStateOf<SecretVaultItem?>(null) }
    var pendingDelete by remember { mutableStateOf<SecretVaultItem?>(null) }
    var revealed by remember { mutableStateOf<Set<String>>(emptySet()) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedTag by rememberSaveable { mutableStateOf("") }
    var sortRecent by rememberSaveable { mutableStateOf(true) }

    fun notify(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        SecureVaultStore.migratePlaintext(context, "weather_api_key")
        items = loadVaultItems(context)
    }

    LaunchedEffect(revealed) {
        if (revealed.isNotEmpty()) {
            delay(15_000)
            revealed = emptySet()
        }
    }

    fun persist(next: List<SecretVaultItem>) {
        items = next
        saveVaultItems(context, next)
    }

    fun copySecretValue(item: SecretVaultItem) {
        val valueToCopy = SecureVaultStore.get(context, item.key).orEmpty()
        if (valueToCopy.isBlank()) {
            notify("密钥内容为空，无内容可复制")
            return
        }
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(item.name, valueToCopy))
        notify("已复制，20 秒后自动清理")
        scope.launch {
            delay(20_000)
            val current = runCatching {
                clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
            }.getOrNull()
            if (clipboard != null && current == valueToCopy) {
                clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        }
    }

    val credentialLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val revealId = pendingReveal
        val copyItem = pendingCopy
        pendingReveal = null
        pendingCopy = null
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            if (revealId != null) revealed = revealed + revealId
            if (copyItem != null) copySecretValue(copyItem)
        } else if (revealId != null || copyItem != null) {
            notify("设备验证未完成")
        }
    }

    if (showEditor) {
        SecretVaultEditor(
            initial = editing,
            onDismiss = { showEditor = false; editing = null },
            onSave = { item ->
                val saved = item.copy(updatedAt = System.currentTimeMillis())
                val next = if (editing == null) items + saved else items.map { if (it.id == saved.id) saved else it }
                persist(next)
                showEditor = false
                editing = null
                notify("已保存")
            }
        )
        return
    }

    val tags = remember(items) {
        items.map { it.tag.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    LaunchedEffect(tags) {
        if (selectedTag.isNotEmpty() && selectedTag !in tags) selectedTag = ""
    }
    val filtered = remember(items, query, selectedTag, sortRecent) {
        val keyword = query.trim().lowercase(Locale.getDefault())
        val base = items.filter { item ->
            val matchTag = selectedTag.isEmpty() || item.tag == selectedTag
            val matchQuery = keyword.isEmpty() ||
                item.name.lowercase(Locale.getDefault()).contains(keyword) ||
                item.tag.lowercase(Locale.getDefault()).contains(keyword) ||
                item.note.lowercase(Locale.getDefault()).contains(keyword)
            matchTag && matchQuery
        }
        if (sortRecent) {
            base.sortedWith(compareByDescending<SecretVaultItem> { it.updatedAt }.thenBy { it.name.lowercase(Locale.getDefault()) })
        } else {
            base.sortedBy { it.name.lowercase(Locale.getDefault()) }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除密钥？") },
            text = { Text("将永久删除「${target.name}」及其本机加密内容，无法恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        persist(items.filterNot { it.id == target.id })
                        SecureVaultStore.remove(context, target.key)
                        revealed = revealed - target.id
                        pendingDelete = null
                        notify("已删除")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "密钥保管箱",
                subtitle = "本机加密 · ${items.size} 条密钥",
                actions = {
                    IconButton(onClick = { editing = null; showEditor = true }) { Icon(Icons.Default.Add, "添加密钥") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FeatureHero(
                    title = "密钥与令牌，离线加密",
                    subtitle = "敏感值由系统密钥库 AES/GCM 加密；搜索只匹配名称、分类与备注，不读取明文。",
                    icon = Icons.Default.Lock,
                    eyebrow = "本机安全",
                    accent = MaterialTheme.colorScheme.primary,
                )
            }

            if (items.isEmpty()) {
                item {
                    QfEmptyPanel(
                        title = "还没有保存任何密钥",
                        message = "可先把天气 API Key、服务令牌或其它密钥放进这里，仅保存在本机。",
                        icon = Icons.Default.Lock,
                        actionLabel = "添加密钥",
                        onAction = { editing = null; showEditor = true }
                    )
                }
            } else {
                item {
                    MochiTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "搜索名称、分类或备注",
                        singleLine = true,
                        leading = { Icon(Icons.Default.Search, null) },
                        trailing = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "清空搜索") }
                            }
                        },
                        clearButton = false,
                        shape = RoundedCornerShape(16.dp),
                    )
                }

                if (tags.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MochiChip(
                                label = "全部 ${items.size}",
                                selected = selectedTag.isEmpty(),
                                onClick = { selectedTag = "" },
                            )
                            tags.forEach { tag ->
                                val count = items.count { it.tag.trim() == tag }
                                MochiChip(
                                    label = "$tag $count",
                                    selected = selectedTag == tag,
                                    onClick = { selectedTag = if (selectedTag == tag) "" else tag },
                                )
                            }
                        }
                    }
                }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "显示 ${filtered.size} / 共 ${items.size} 条",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        MochiChip(
                            label = "最近更新",
                            selected = sortRecent,
                            onClick = { sortRecent = true },
                        )
                        Spacer(Modifier.width(6.dp))
                        MochiChip(
                            label = "按名称",
                            selected = !sortRecent,
                            onClick = { sortRecent = false },
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        QfEmptyPanel(
                            title = "没有匹配的密钥",
                            message = "换个关键词，或清空分类筛选后再试。",
                            icon = Icons.Default.Search,
                            actionLabel = "清空筛选",
                            onAction = { query = ""; selectedTag = "" }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { item ->
                        val isRevealed = revealed.contains(item.id)
                        SecretVaultCard(
                            item = item,
                            revealed = isRevealed,
                            displayValue = if (isRevealed) {
                                SecureVaultStore.get(context, item.key).orEmpty().ifBlank { "（空）" }
                            } else {
                                "••••••••••••"
                            },
                            modifier = Modifier.animateItem(),
                            onReveal = {
                                val keyguard = context.getSystemService(KeyguardManager::class.java)
                                if (keyguard != null && keyguard.isKeyguardSecure) {
                                    pendingCopy = null
                                    val intent = keyguard.createConfirmDeviceCredentialIntent("解锁密钥保管箱", "验证设备凭据后显示密钥")
                                    if (intent != null) {
                                        pendingReveal = item.id
                                        credentialLauncher.launch(intent)
                                    } else {
                                        revealed = revealed + item.id
                                    }
                                } else {
                                    revealed = revealed + item.id
                                    notify("未设置设备锁屏，已直接显示")
                                }
                            },
                            onHide = { revealed = revealed - item.id },
                            onEdit = { editing = item; showEditor = true },
                            onDelete = { pendingDelete = item },
                            onCopy = {
                                val keyguard = context.getSystemService(KeyguardManager::class.java)
                                if (keyguard != null && keyguard.isKeyguardSecure) {
                                    val intent = keyguard.createConfirmDeviceCredentialIntent("解锁密钥保管箱", "验证设备凭据后复制密钥")
                                    if (intent != null) {
                                        pendingReveal = null
                                        pendingCopy = item
                                        credentialLauncher.launch(intent)
                                    } else {
                                        copySecretValue(item)
                                    }
                                } else {
                                    copySecretValue(item)
                                }
                            }
                        )
                    }
                }
            }

            item {
                Text(
                    "仅保存在本机：敏感值使用 AndroidKeyStore AES/GCM 加密。查看或复制时可用设备锁屏验证；已显示的密钥 15 秒后自动隐藏。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SecretVaultCard(
    item: SecretVaultItem,
    revealed: Boolean,
    displayValue: String,
    modifier: Modifier = Modifier,
    onReveal: () -> Unit,
    onHide: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit
) {
    MochiListCard(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(
                        Icons.Default.Key,
                        null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(8.dp).size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (item.tag.isNotBlank()) add(item.tag)
                        if (item.updatedAt > 0L) add("更新于 ${formatVaultTime(item.updatedAt)}")
                    }
                    if (meta.isNotEmpty()) {
                        Text(
                            meta.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "编辑") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error) }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QfPasswordRevealText(
                        visible = revealed,
                        plain = displayValue,
                        masked = "••••••••••••",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (revealed) {
                        IconButton(onClick = onHide, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.VisibilityOff, "隐藏")
                        }
                    }
                }
            }

            if (item.note.isNotBlank()) {
                Text(
                    item.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (revealed) {
                    OutlinedButton(onClick = onHide, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.VisibilityOff, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("隐藏")
                    }
                } else {
                    OutlinedButton(onClick = onReveal, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Visibility, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("查看")
                    }
                }
                Button(onClick = onCopy, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("复制")
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SecretVaultEditor(initial: SecretVaultItem?, onDismiss: () -> Unit, onSave: (SecretVaultItem) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var secret by remember { mutableStateOf(initial?.let { SecureVaultStore.get(context, it.key).orEmpty() } ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var tag by remember { mutableStateOf(initial?.tag ?: "") }
    var secretVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // 返回键与左上角返回一致：新增/编辑密钥时先回列表，不直接退出密钥保管箱。
    BackHandler(onBack = onDismiss)

    fun submit() {
        if (name.isBlank()) {
            error = "请填写名称"
            return
        }
        if (secret.isBlank()) {
            error = "请填写密钥内容"
            return
        }
        val id = initial?.id ?: UUID.randomUUID().toString()
        val key = initial?.key ?: "secret_$id"
        SecureVaultStore.put(context, key, secret)
        onSave(SecretVaultItem(id, name.trim(), key, note.trim(), tag.trim(), System.currentTimeMillis()))
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = onDismiss,
                title = if (initial == null) "添加密钥" else "编辑密钥",
                subtitle = if (initial == null) "本机加密保存" else "修改后立即覆盖旧值",
                actions = { TextButton(onClick = { submit() }) { Text("保存") } }
            )
        },
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MochiTextField(
                value = name,
                onValueChange = { name = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "天气 API Key / 服务令牌",
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            MochiTextField(
                value = secret,
                onValueChange = { secret = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "密钥 / API Key *",
                singleLine = true,
                secure = !secretVisible,
                trailing = {
                    QfPasswordVisibilityButton(
                        open = secretVisible,
                        onOpenChange = { secretVisible = it },
                        timeoutSeconds = 6,
                        onTimeout = { secretVisible = false },
                    )
                },
                clearButton = false,
                shape = RoundedCornerShape(14.dp),
            )
            if (secretVisible) {
                Text(
                    "密钥已明文显示，6 秒后自动隐藏",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            MochiTextField(
                value = tag,
                onValueChange = { tag = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "天气 / 网盘 / 开发",
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            MochiTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "备注（可选）",
                singleLine = false,
                shape = RoundedCornerShape(14.dp),
            )
            Text(
                "敏感值使用 AndroidKeyStore AES/GCM 加密，仅保存在本机；编辑页明文 6 秒后自动隐藏，复制后剪贴板会在 20 秒后自动清理；列表查看已显示的密钥 15 秒后自动隐藏。旧版明文 weather_api_key 会在首次进入时迁移并删除。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                SecretVaultItem(
                    id = it.optString("id"),
                    name = it.optString("name"),
                    key = it.optString("key"),
                    note = it.optString("note"),
                    tag = it.optString("tag"),
                    updatedAt = it.optLong("updatedAt", 0L)
                )
            }
        }
    }.getOrDefault(emptyList())
}

private fun saveVaultItems(context: Context, items: List<SecretVaultItem>) {
    val arr = JSONArray()
    items.forEach { item ->
        arr.put(JSONObject().apply {
            put("id", item.id)
            put("name", item.name)
            put("key", item.key)
            put("note", item.note)
            put("tag", item.tag)
            put("updatedAt", item.updatedAt)
        })
    }
    context.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE).edit().putString(META_KEY, arr.toString()).apply()
}

private fun formatVaultTime(ms: Long): String {
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
}