package com.toolbox.allinone.filetools.cloud

import com.toolbox.allinone.ui.theme.QfDropdownMenu
import com.toolbox.allinone.feel.QfSkeletonFileList
import com.toolbox.allinone.feel.QfUploadProgressButton
import com.toolbox.allinone.ui.theme.QfWavyProgress
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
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
import kotlinx.coroutines.launch
import java.util.Locale
import ui.feice.mochi.basic.MochiTextField


private data class CloudFolderLevel(val id: String, val name: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudDriveScreen(navController: NavController) {
    val context = LocalContext.current
    val repository = remember { CloudDriveRepository(context) }
    val scope = rememberCoroutineScope()
    var baseUrl by rememberSaveable { mutableStateOf(repository.savedBaseUrl()) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var connected by rememberSaveable { mutableStateOf(false) }
    var userName by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<CloudDriveRepository.Entry>>(emptyList()) }
    var space by remember { mutableStateOf<CloudDriveRepository.Space?>(null) }
    val folderStack = remember { mutableStateListOf<CloudFolderLevel>() }
    val currentFolderId = folderStack.lastOrNull()?.id ?: "root"
    val currentFolderName = folderStack.lastOrNull()?.name ?: "全部文件"
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var activityMessage by remember { mutableStateOf("") }
    var transferProgress by remember { mutableFloatStateOf(0f) }
    var transferVisible by remember { mutableStateOf(false) }
    var uploadCardActive by remember { mutableStateOf(false) }
    var uploadCardCompleted by remember { mutableStateOf(false) }
    var uploadCardProgress by remember { mutableFloatStateOf(0f) }
    var uploadCardTitle by remember { mutableStateOf("上传文件") }
    var uploadCardSubtitle by remember { mutableStateOf("选择本地文件上传到云枢个人空间") }
    var dialog by remember { mutableStateOf("") }
    var editingEntry by remember { mutableStateOf<CloudDriveRepository.Entry?>(null) }
    var textValue by remember { mutableStateOf("") }
    var selectedMenuId by remember { mutableStateOf<String?>(null) }
    var lastDownloadedUri by remember { mutableStateOf<android.net.Uri?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try {
                entries = repository.listFiles()
                space = repository.space()
                activityMessage = "云端目录已同步"
            } catch (failure: Exception) {
                error = failure.message ?: "同步云端文件失败"
            } finally {
                loading = false
            }
        }
    }

    fun uploadUriLabel(uri: android.net.Uri): String =
        uri.lastPathSegment.orEmpty().substringAfterLast('/').ifBlank { "upload.bin" }

    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uploadCardActive = true
                uploadCardCompleted = false
                uploadCardProgress = 0f
                uploadCardTitle = if (uris.size == 1) uploadUriLabel(uris.first()) else "上传 ${uris.size} 个文件"
                uploadCardSubtitle = "准备上传…"
                transferVisible = true
                transferProgress = 0f
                var succeeded = false
                try {
                    uris.forEachIndexed { index, uri ->
                        runCatching {
                            context.contentResolver.takePersistableUriPermission(
                                uri,
                                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                            )
                        }
                        val displayName = uploadUriLabel(uri)
                        activityMessage = "正在上传 ${index + 1}/${uris.size}：${displayName.takeLast(36)}"
                        uploadCardTitle = if (uris.size == 1) displayName else "上传 ${index + 1}/${uris.size}：${displayName}"
                        repository.uploadUri(uri, currentFolderId) { sent, total ->
                            val fileFraction = if (total <= 0L) 1f else (sent.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
                            transferProgress = fileFraction
                            uploadCardProgress = ((index + fileFraction) / uris.size).coerceIn(0f, 1f)
                            uploadCardSubtitle = if (total <= 0L) "正在上传…" else "${formatBytes(sent)} / ${formatBytes(total)}"
                        }
                    }
                    uploadCardProgress = 1f
                    uploadCardTitle = if (uris.size == 1) uploadUriLabel(uris.first()) else "已上传 ${uris.size} 个文件"
                    uploadCardSubtitle = "已同步到云枢个人空间"
                    activityMessage = "上传完成，已同步到云枢个人空间"
                    succeeded = true
                    refresh()
                } catch (failure: Exception) {
                    error = failure.message ?: "上传失败；可重新选择同一文件继续已保存的分片"
                    refresh()
                } finally {
                    transferVisible = false
                    uploadCardActive = false
                    uploadCardCompleted = succeeded
                    if (!succeeded) {
                        uploadCardProgress = 0f
                        uploadCardTitle = "上传文件"
                        uploadCardSubtitle = "选择本地文件上传到云枢个人空间"
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val saved = repository.savedBaseUrl()
        if (saved.isNotBlank()) {
            runCatching { repository.session() }
                .onSuccess { session ->
                    if (session.authenticated) {
                        connected = true
                        userName = session.user
                        role = session.role
                        refresh()
                    } else {
                        connected = false
                    }
                }
                .onFailure { failure ->
                    connected = false
                    error = failure.message ?: "云枢会话检查失败，请重新登录"
                }
        } else {
            connected = false
        }
    }

    fun connect() {
        scope.launch {
            loading = true
            error = null
            try {
                val session = repository.login(baseUrl, email, password)
                connected = session.authenticated
                userName = session.user
                role = session.role
                password = ""
                folderStack.clear()
                refresh()
            } catch (failure: Exception) {
                error = failure.message ?: "登录失败，请检查地址、账号和密码"
            } finally {
                loading = false
            }
        }
    }

    fun createFolder() {
        scope.launch {
            try {
                repository.createFolder(textValue, currentFolderId)
                dialog = ""
                textValue = ""
                refresh()
            } catch (failure: Exception) {
                error = failure.message ?: "创建文件夹失败"
            }
        }
    }

    fun renameEntry() {
        val entry = editingEntry ?: return
        scope.launch {
            try {
                repository.rename(entry, textValue)
                dialog = ""
                editingEntry = null
                textValue = ""
                refresh()
            } catch (failure: Exception) {
                error = failure.message ?: "重命名失败；如发生多设备冲突，请先刷新"
            }
        }
    }

    fun moveEntry(targetParent: String) {
        val entry = editingEntry ?: return
        scope.launch {
            try {
                repository.move(entry, targetParent)
                dialog = ""
                editingEntry = null
                refresh()
                activityMessage = "已更新云端文件位置"
            } catch (failure: Exception) {
                error = failure.message ?: "移动失败；服务器已阻止无效目录关系"
            }
        }
    }

    fun deleteEntry() {
        val entry = editingEntry ?: return
        scope.launch {
            try {
                repository.delete(entry)
                dialog = ""
                editingEntry = null
                refresh()
                activityMessage = "已删除云端项目"
            } catch (failure: Exception) {
                error = failure.message ?: "删除失败"
            }
        }
    }

    fun downloadEntry(entry: CloudDriveRepository.Entry) {
        scope.launch {
            transferVisible = true
            transferProgress = 0f
            error = null
            activityMessage = "正在准备下载：${entry.name}"
            try {
                val destination = repository.downloadToDownloads(entry) { received, total ->
                    transferProgress = if (total <= 0L) 1f else (received.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
                }
                lastDownloadedUri = destination
                activityMessage = "下载完成，已保存到 Download/清风工具箱/files"
                Toast.makeText(context, "下载完成：${entry.name}", Toast.LENGTH_SHORT).show()
            } catch (failure: Exception) {
                error = failure.message ?: "下载失败；已下载分片会保留以便继续"
            } finally {
                transferVisible = false
            }
        }
    }

    val visibleEntries = remember(entries, currentFolderId) {
        entries.filter { it.parent == currentFolderId && !it.trashed }
            .sortedWith(compareBy<CloudDriveRepository.Entry> { !it.isFolder }.thenBy { it.name.lowercase(Locale.ROOT) })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("云枢网盘", fontWeight = FontWeight.Bold)
                        Text(if (connected) "$userName · $currentFolderName" else "跨设备文件管理与同步", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (connected && folderStack.isNotEmpty()) folderStack.removeAt(folderStack.lastIndex)
                        else navController.popBackStack()
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                },
                actions = {
                    if (connected) {
                        IconButton(onClick = { refresh() }) { Icon(Icons.Default.Refresh, contentDescription = "刷新") }
                        IconButton(onClick = {
                            scope.launch {
                                repository.logout()
                                connected = false
                                entries = emptyList()
                                space = null
                                folderStack.clear()
                            }
                        }) { Icon(Icons.Default.Logout, contentDescription = "退出登录") }
                    }
                },
            )
        },
    ) { padding ->
        if (!connected) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Cloud, null, modifier = Modifier.size(42.dp), tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("连接你的云枢空间", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("登录后可在不同设备上访问同一账号的文件。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                MochiTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "https://drive.example.com",
                    singleLine = true,
                )
                MochiTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "邮箱",
                    singleLine = true,
                )
                MochiTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "密码",
                    singleLine = true,
                    secure = true,
                )
                Button(onClick = { connect() }, enabled = !loading && baseUrl.isNotBlank() && email.isNotBlank() && password.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Default.Cloud, null)
                    Spacer(Modifier.width(8.dp))
                    Text("安全登录")
                }
                Text("连接要求：服务端需通过 HTTPS 提供有效证书。登录会话使用 Android Keystore 加密保存；应用不会保存邮箱密码。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("首次注册、邮箱验证码与密码找回由云枢 E32 网页端完成；网页端会执行服务端配置的人机验证。完成注册后，可在此使用同一邮箱账号登录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(
                    onClick = {
                        runCatching {
                            val target = android.net.Uri.parse(baseUrl.trim())
                            require(target.scheme.equals("https", ignoreCase = true) && !target.host.isNullOrBlank())
                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, target))
                        }.onFailure { error = "请先填写有效的 HTTPS 云枢地址" }
                    },
                    enabled = baseUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("打开云枢网页端 · 注册 / 验证邮箱 / 找回密码") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                space?.let { current ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storage, null, tint = MaterialTheme.colorScheme.primary)
                            Text("空间使用情况", modifier = Modifier.weight(1f).padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
                            Text("${formatBytes(current.usedBytes)} / ${formatBytes(current.quotaBytes)}", style = MaterialTheme.typography.labelMedium)
                        }
                        QfWavyProgress(progress = { current.usedRatio }, modifier = Modifier.fillMaxWidth().height(16.dp))
                        Text("单文件上限 ${formatBytes(current.maxFileBytes)} · 权限 ${current.role.ifBlank { role }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                QfUploadProgressButton(
                    title = uploadCardTitle,
                    subtitle = uploadCardSubtitle,
                    progress = uploadCardProgress,
                    uploading = uploadCardActive,
                    completed = uploadCardCompleted,
                    onClick = { uploadLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    enabled = role != "viewer" && !uploadCardActive,
                    diameter = 56.dp,
                    onSuccessSettled = {
                        if (!uploadCardActive) {
                            uploadCardCompleted = false
                            uploadCardProgress = 0f
                            uploadCardTitle = "上传文件"
                            uploadCardSubtitle = "选择本地文件上传到云枢个人空间"
                        }
                    },
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    OutlinedButton(onClick = { dialog = "create" }, modifier = Modifier.fillMaxWidth(), enabled = role != "viewer") {
                        Icon(Icons.Default.CreateNewFolder, null)
                        Spacer(Modifier.width(6.dp))
                        Text("新建文件夹")
                    }
                }
                if (transferVisible) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(activityMessage, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        QfWavyProgress(progress = { transferProgress }, modifier = Modifier.fillMaxWidth().height(16.dp), waving = transferVisible)
                    }
                }
                activityMessage.takeIf { it.isNotBlank() && !transferVisible }?.let {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(it, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (lastDownloadedUri != null) TextButton(onClick = { navController.navigate(com.toolbox.allinone.filetools.FileViewerRoute.create(lastDownloadedUri!!)) }) { Text("打开") }
                    }
                }
                error?.let {
                    Text(it, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Divider()
                when {
                    loading && entries.isEmpty() -> QfSkeletonFileList(modifier = Modifier.fillMaxSize())
                    visibleEntries.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("这个文件夹还是空的", fontWeight = FontWeight.SemiBold)
                            Text("上传文件后，可在其他已登录设备读取和下载。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visibleEntries, key = { it.id }) { entry ->
                            CloudEntryRow(
                                entry = entry,
                                onOpen = {
                                    if (entry.isFolder) folderStack.add(CloudFolderLevel(entry.id, entry.name))
                                    else if (entry.hasContent) downloadEntry(entry)
                                    else Toast.makeText(context, "该文件尚未上传完成，请重新选择同一文件继续续传。", Toast.LENGTH_LONG).show()
                                },
                                onDownload = { downloadEntry(entry) },
                                onMenu = { selectedMenuId = entry.id },
                                menuExpanded = selectedMenuId == entry.id,
                                onDismissMenu = { selectedMenuId = null },
                                onRename = {
                                    selectedMenuId = null
                                    editingEntry = entry
                                    textValue = entry.name
                                    dialog = "rename"
                                },
                                onDelete = {
                                    selectedMenuId = null
                                    editingEntry = entry
                                    dialog = "delete"
                                },
                                onMove = {
                                    selectedMenuId = null
                                    editingEntry = entry
                                    dialog = "move"
                                },
                                canEdit = role != "viewer",
                            )
                        }
                    }
                }
            }
        }
    }

    when (dialog) {
        "create" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("新建文件夹") },
            text = { MochiTextField(
                value = textValue,
                onValueChange = { textValue = it },
                placeholder = "文件夹名称",
                singleLine = true,
            ) },
            confirmButton = { TextButton(onClick = { createFolder() }, enabled = textValue.isNotBlank()) { Text("创建") } },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("取消") } },
        )
        "rename" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("重命名") },
            text = { MochiTextField(
                value = textValue,
                onValueChange = { textValue = it },
                placeholder = "新名称",
                singleLine = true,
            ) },
            confirmButton = { TextButton(onClick = { renameEntry() }, enabled = textValue.isNotBlank()) { Text("保存") } },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("取消") } },
        )
        "move" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("移动到文件夹") },
            text = {
                Column(Modifier.heightIn(max = 360.dp)) {
                    Text("选择目标位置；服务器会校验目录权限并阻止循环嵌套。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { moveEntry("root") }, modifier = Modifier.fillMaxWidth()) { Text("全部文件（根目录）") }
                    entries.filter { it.isFolder && it.id != editingEntry?.id }.forEach { folder ->
                        TextButton(onClick = { moveEntry(folder.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text("${folder.name}  ·  ${folder.id.take(8)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = "" }) { Text("关闭") } },
        )
        "delete" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("永久删除") },
            text = { Text("“${editingEntry?.name.orEmpty()}”将从云枢个人空间中永久删除。若这是文件夹，其内部文件也会一并删除。此操作无法撤销。") },
            confirmButton = { TextButton(onClick = { deleteEntry() }) { Text("永久删除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("取消") } },
        )
    }
}

@Composable
private fun CloudEntryRow(
    entry: CloudDriveRepository.Entry,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onMenu: () -> Unit,
    menuExpanded: Boolean,
    onDismissMenu: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    canEdit: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(17.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(if (entry.isFolder) Icons.Default.Folder else Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(entry.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        entry.isFolder -> "文件夹 · 点击打开 · 可打包下载"
                        !entry.hasContent -> "上传未完成 · 重新选择同一文件可续传"
                        else -> "${formatBytes(entry.size)} · ${entry.mime}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (entry.isFolder || entry.hasContent) {
                IconButton(onClick = onDownload) {
                    Icon(Icons.Default.CloudDownload, contentDescription = if (entry.isFolder) "打包下载文件夹" else "下载文件")
                }
            }
            Box {
                IconButton(onClick = onMenu) { Icon(Icons.Default.MoreVert, contentDescription = "更多操作") }
                QfDropdownMenu(expanded = menuExpanded, onDismissRequest = onDismissMenu) {
                    if (entry.isFolder || entry.hasContent) DropdownMenuItem(text = { Text(if (entry.isFolder) "打包下载文件夹" else "下载到本机") }, onClick = { onDismissMenu(); onDownload() }, leadingIcon = { Icon(Icons.Default.CloudDownload, null) })
                    if (canEdit) {
                        DropdownMenuItem(text = { Text("重命名") }, onClick = onRename, leadingIcon = { Icon(Icons.Default.Edit, null) })
                        DropdownMenuItem(text = { Text("移动到…") }, onClick = onMove, leadingIcon = { Icon(Icons.Default.FolderOpen, null) })
                        DropdownMenuItem(text = { Text("永久删除") }, onClick = onDelete, leadingIcon = { Icon(Icons.Default.Delete, null) })
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}
