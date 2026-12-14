package com.toolbox.allinone.devtools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfTopAppBar
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip

private val API_METHODS = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD")
private val API_TIMEOUTS = listOf(5, 10, 15, 30)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiDebuggerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var method by remember { mutableStateOf("GET") }
    var url by remember { mutableStateOf("https://httpbin.org/get") }
    var headers by remember { mutableStateOf(listOf(ApiHeader("Accept", "application/json"))) }
    var body by remember { mutableStateOf("") }
    var timeoutSeconds by remember { mutableIntStateOf(15) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ApiCallResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(ApiHistoryStore.load(context)) }
    var job by remember { mutableStateOf<Job?>(null) }
    var showImport by remember { mutableStateOf(false) }
    var importFormat by remember { mutableStateOf(ApiImportFormat.CURL) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var environment by remember { mutableStateOf(ApiEnvironmentStore.load(context)) }
    var collection by remember { mutableStateOf(ApiRequestCollectionStore.load(context)) }
    var showEnvironment by remember { mutableStateOf(false) }
    var showCollection by remember { mutableStateOf(false) }

    fun loadSpec(spec: ApiRequestSpec) {
        method = spec.method
        url = spec.url
        headers = spec.headers
        body = spec.body
        timeoutSeconds = spec.timeoutSeconds.coerceIn(3, 60)
        result = null
        error = null
    }

    fun resolvedSpecOrNull(): ApiRequestSpec? {
        val raw = ApiRequestSpec(method, url, headers, body, timeoutSeconds)
        val resolved = ApiEnvResolver.resolve(raw, environment)
        if (resolved.unresolved.isNotEmpty()) {
            error = "未定义变量：" + resolved.unresolved.joinToString("、") { "{{$it}}" }
            return null
        }
        val target = normalizeApiUrl(resolved.spec.url) ?: run {
            error = "请输入有效的 URL"
            null
        } ?: return null
        return resolved.spec.copy(url = target)
    }

    fun send() {
        if (running) return
        val spec = resolvedSpecOrNull() ?: return
        error = null
        result = null
        running = true
        job = scope.launch {
            val response = ApiDebugger.execute(spec)
            result = response
            running = false
            val entry = when (response) {
                is ApiCallResult.Success -> ApiHistoryEntry(
                    id = System.currentTimeMillis(),
                    method = spec.method,
                    url = spec.url,
                    status = response.response.statusCode,
                    durationMs = response.response.durationMs,
                    timestamp = System.currentTimeMillis(),
                )
                is ApiCallResult.Failure -> ApiHistoryEntry(
                    id = System.currentTimeMillis(),
                    method = spec.method,
                    url = spec.url,
                    status = null,
                    durationMs = response.durationMs,
                    timestamp = System.currentTimeMillis(),
                    error = response.message.take(160),
                )
            }
            ApiHistoryStore.add(context, entry)
            history = ApiHistoryStore.load(context)
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "已复制$label", Toast.LENGTH_SHORT).show()
    }

    fun currentSpecOrNull(): ApiRequestSpec? = resolvedSpecOrNull()

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("API 调试器") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showImport = true }) {
                        Icon(Icons.Default.ContentPaste, "导入请求")
                    }
                    IconButton(
                        onClick = {
                            if (collection.isEmpty()) {
                                Toast.makeText(context, "还没有保存的请求，先导入一组请求。", Toast.LENGTH_SHORT).show()
                            } else {
                                showCollection = true
                            }
                        },
                    ) {
                        Icon(Icons.Default.FolderOpen, "请求集合")
                    }
                    IconButton(onClick = { showHistory = !showHistory }) {
                        Icon(Icons.Default.History, "历史记录")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp),
        ) {
            if (showHistory) {
                item {
                    HistoryCard(
                        history = history,
                        onRestore = { entry ->
                            method = entry.method
                            url = entry.url
                            showHistory = false
                            result = null
                            error = null
                        },
                        onClear = {
                            ApiHistoryStore.clear(context)
                            history = emptyList()
                        },
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MethodSelector(
                                method = method,
                                enabled = !running,
                                onSelect = { method = it },
                            )
                            Spacer(Modifier.width(8.dp))
                            OutlinedTextField(
                                value = url,
                                onValueChange = { url = it },
                                modifier = Modifier.weight(1f),
                                label = { Text("请求 URL") },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Language, null) },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            )
                        }
                        Text(
                            "支持 HTTP / HTTPS；只用于你自己有权访问的接口。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "变量：${environment.name} · ${environment.variables.count { it.enabled && it.key.isNotBlank() }} 个；用 {{key}} 引用",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            TextButton(onClick = { showImport = true }, enabled = !running) {
                                Icon(Icons.Default.ContentPaste, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("导入")
                            }
                            TextButton(onClick = { showEnvironment = true }, enabled = !running) {
                                Icon(Icons.Default.Tune, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("变量")
                            }
                            TextButton(
                                onClick = {
                                    currentSpecOrNull()?.let { copyToClipboard("cURL", ApiImportExport.toCurl(it)) }
                                },
                                enabled = !running,
                            ) {
                                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("复制 cURL")
                            }
                            TextButton(
                                onClick = {
                                    currentSpecOrNull()?.let { copyToClipboard("HAR", ApiImportExport.toHar(it)) }
                                },
                                enabled = !running,
                            ) {
                                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("复制 HAR")
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("请求头", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(
                                onClick = { headers = headers + ApiHeader("", "") },
                                enabled = !running,
                            ) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("添加")
                            }
                        }
                        headers.forEachIndexed { index, header ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = header.name,
                                    onValueChange = { value ->
                                        headers = headers.toMutableList().also { it[index] = header.copy(name = value) }
                                    },
                                    modifier = Modifier.weight(0.42f),
                                    label = { Text("名称") },
                                    singleLine = true,
                                    enabled = !running,
                                )
                                OutlinedTextField(
                                    value = header.value,
                                    onValueChange = { value ->
                                        headers = headers.toMutableList().also { it[index] = header.copy(value = value) }
                                    },
                                    modifier = Modifier.weight(0.58f),
                                    label = { Text("值") },
                                    singleLine = true,
                                    enabled = !running,
                                )
                                IconButton(
                                    onClick = { headers = headers.filterIndexed { i, _ -> i != index } },
                                    enabled = !running,
                                ) {
                                    Icon(Icons.Default.Close, "删除请求头", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (headers.isEmpty()) {
                            Text("没有请求头，OkHttp 会自动补充 Host / Content-Length 等。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (method != "GET" && method != "HEAD") {
                item {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                        label = { Text("请求体") },
                        placeholder = { Text("{ \"key\": \"value\" }") },
                        minLines = 4,
                        maxLines = 8,
                        enabled = !running,
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("超时", style = MaterialTheme.typography.labelLarge)
                    API_TIMEOUTS.forEach { seconds ->
                        FilterChip(
                            selected = timeoutSeconds == seconds,
                            onClick = { timeoutSeconds = seconds },
                            enabled = !running,
                            label = { Text("${seconds}s") },
                        )
                    }
                }
            }

            if (error != null) {
                item {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                if (!running) {
                    Button(
                        onClick = ::send,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Default.Send, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("发送请求")
                    }
                } else {
                    OutlinedButton(
                        onClick = { job?.cancel(); job = null; running = false },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Default.Stop, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("取消请求")
                    }
                }
            }

            if (running) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            result?.let { callResult ->
                item {
                    ResponseCard(
                        result = callResult,
                        onCopy = { text ->
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("API 响应", text))
                            Toast.makeText(context, "已复制响应正文", Toast.LENGTH_SHORT).show()
                        },
                        onPretty = { text -> ApiDebugger.prettyJson(text) },
                    )
                }
            }

            if (result == null && !running) {
                item {
                    EmptyApiHint()
                }
            }
        }
    }

    if (showImport) {
        ApiImportDialog(
            format = importFormat,
            text = importText,
            error = importError,
            onFormatChange = {
                importFormat = it
                importError = null
            },
            onTextChange = {
                importText = it
                importError = null
            },
            onDismiss = { showImport = false },
            onError = { importError = it },
            onApply = { parsed ->
                val first = parsed.requests.firstOrNull()
                if (first == null) {
                    importError = "没有解析到可导入的请求。"
                } else {
                    val added = ApiRequestCollectionStore.addAll(context, parsed.requests, parsed.names)
                    collection = ApiRequestCollectionStore.load(context)
                    val firstSaved = added.saved.firstOrNull()
                    loadSpec(firstSaved?.spec ?: first)
                    showImport = false
                    importError = null
                    val warningText = parsed.warnings.take(3).joinToString("；")
                    val overflow = if (added.dropped > 0) "；集合上限 100 条，已移除 ${added.dropped} 条旧记录" else ""
                    val suffix = (if (warningText.isBlank()) "" else "；$warningText") + overflow
                    Toast.makeText(
                        context,
                        "已加入集合 ${added.saved.size} 个请求，当前载入第一个$suffix",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
        )
    }

    if (showEnvironment) {
        ApiEnvironmentDialog(
            initial = environment,
            onDismiss = { showEnvironment = false },
            onSave = { updated ->
                ApiEnvironmentStore.save(context, updated)
                environment = updated
                showEnvironment = false
                Toast.makeText(context, "环境变量已保存", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showCollection) {
        ApiCollectionDialog(
            requests = collection,
            onDismiss = { showCollection = false },
            onPick = { saved ->
                loadSpec(saved.spec)
                showCollection = false
            },
            onDelete = { saved ->
                collection = ApiRequestCollectionStore.remove(context, saved.id)
            },
            onClear = {
                ApiRequestCollectionStore.clear(context)
                collection = emptyList()
            },
        )
    }
}

@Composable
private fun ApiImportDialog(
    format: ApiImportFormat,
    text: String,
    error: String?,
    onFormatChange: (ApiImportFormat) -> Unit,
    onTextChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
    onApply: (ApiImportResult) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("导入请求", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "支持 cURL、Postman Collection、OpenAPI/Swagger JSON、HAR。解析后加入集合，不会自动发送。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ApiImportFormat.values().forEach { item ->
                        FilterChip(
                            selected = format == item,
                            onClick = { onFormatChange(item) },
                            label = { Text(item.label) },
                        )
                    }
                }
                Text(importHint(format), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 260.dp),
                    label = { Text("粘贴 ${format.label} 内容") },
                    placeholder = { Text(importPlaceholder(format)) },
                    minLines = 6,
                    maxLines = 10,
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                )
                if (error != null) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val parsed = runCatching { ApiImportExport.parse(format, text) }
                            parsed.onSuccess { onApply(it) }
                                .onFailure { onError(it.message?.take(240) ?: "解析失败") }
                        },
                    ) { Text("解析并加入集合") }
                }
            }
        }
    }
}

private fun importHint(format: ApiImportFormat): String = when (format) {
    ApiImportFormat.CURL -> "支持 -X、-H、-d/--data-raw、-u、-A、-b；--cert/--proxy 等会提示忽略。"
    ApiImportFormat.POSTMAN -> "支持 Collection v2 的 item[].request；多请求全部加入集合。"
    ApiImportFormat.OPENAPI -> "仅支持 JSON，不支持 YAML；最多导入 50 个 operation。"
    ApiImportFormat.HAR -> "取 log.entries[0].request 加入集合；不执行页面脚本。"
}

private fun importPlaceholder(format: ApiImportFormat): String = when (format) {
    ApiImportFormat.CURL -> "curl -X POST 'https://httpbin.org/post' -H 'Content-Type: application/json' -d '{\"ok\":true}'"
    ApiImportFormat.POSTMAN -> "{ \"info\": { \"name\": \"demo\" }, \"item\": [ ... ] }"
    ApiImportFormat.OPENAPI -> "{ \"openapi\": \"3.0.0\", \"servers\": [ ... ], \"paths\": { ... } }"
    ApiImportFormat.HAR -> "{ \"log\": { \"entries\": [ ... ] } }"
}

@Composable
private fun ApiEnvironmentDialog(
    initial: ApiEnvironment,
    onDismiss: () -> Unit,
    onSave: (ApiEnvironment) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial.name) }
    var variables by remember(initial) { mutableStateOf(initial.variables) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("环境变量", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "在 URL、请求头值或请求体里写 {{baseUrl}}、{{token}}，发送和复制前会替换。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("环境名称") },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "变量 (${variables.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        variables = variables + ApiVariable("", "")
                        error = null
                    }) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("添加")
                    }
                }
                if (variables.isEmpty()) {
                    Text(
                        "还没有变量。用 {{key}} 引用变量名，例如 baseUrl。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = variables,
                        key = { index, _ -> "env_var_$index" },
                        contentType = { _, _ -> "env_var" },
                    ) { index, variable ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = variable.key,
                                onValueChange = { value ->
                                    variables = variables.toMutableList().also {
                                        it[index] = variable.copy(key = value)
                                    }
                                    error = null
                                },
                                modifier = Modifier.weight(0.42f),
                                label = { Text("变量名") },
                                singleLine = true,
                            )
                            OutlinedTextField(
                                value = variable.value,
                                onValueChange = { value ->
                                    variables = variables.toMutableList().also {
                                        it[index] = variable.copy(value = value)
                                    }
                                    error = null
                                },
                                modifier = Modifier.weight(0.58f),
                                label = { Text("值") },
                                singleLine = true,
                            )
                            IconButton(onClick = {
                                variables = variables.filterIndexed { i, _ -> i != index }
                                error = null
                            }) {
                                Icon(Icons.Default.Close, "删除变量", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Text(
                    "变量值明文保存在本机 SharedPreferences；不要在这里存长期高权限密钥。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val cleaned = variables.map { it.copy(key = it.key.trim()) }
                        error = when {
                            name.isBlank() -> "环境名称不能为空。"
                            cleaned.any { it.key.isBlank() } -> "变量名不能为空。"
                            cleaned.groupBy { it.key }.any { it.value.size > 1 } -> "变量名不能重复。"
                            else -> null
                        }
                        if (error == null) onSave(ApiEnvironment(name.trim(), cleaned))
                    }) { Text("保存") }
                }
            }
        }
    }
}

@Composable
private fun ApiCollectionDialog(
    requests: List<ApiSavedRequest>,
    onDismiss: () -> Unit,
    onPick: (ApiSavedRequest) -> Unit,
    onDelete: (ApiSavedRequest) -> Unit,
    onClear: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("请求集合", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "${requests.size} 个请求 · 保存在本机",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (requests.isNotEmpty()) {
                        TextButton(onClick = { confirmClear = true }) { Text("清空") }
                    }
                }
                Text(
                    "导入的 Postman/OpenAPI 多请求会全部保存在这里；点“载入”填入表单，不会自动发送。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (requests.isEmpty()) {
                    Text(
                        "集合为空。先在导入弹窗粘贴 Postman 或 OpenAPI JSON。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(
                            items = requests,
                            key = { it.id },
                            contentType = { "collection_row" },
                        ) { saved ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        saved.spec.method,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(52.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            saved.name,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp,
                                        )
                                        Text(
                                            saved.spec.url,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton(onClick = { onPick(saved) }) { Text("载入") }
                                    IconButton(onClick = { onDelete(saved) }) {
                                        Icon(Icons.Default.Delete, "删除请求", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空请求集合？") },
            text = { Text("会删除本机保存的 ${requests.size} 个请求，导入内容需要重新粘贴。") },
            confirmButton = {
                TextButton(onClick = {
                    onClear()
                    confirmClear = false
                }) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun MethodSelector(method: String, enabled: Boolean, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled) {
            Text(method, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            API_METHODS.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item, fontFamily = FontFamily.Monospace) },
                    onClick = {
                        onSelect(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ResponseCard(
    result: ApiCallResult,
    onCopy: (String) -> Unit,
    onPretty: (String) -> String?,
) {
    var tab by remember(result) { mutableIntStateOf(0) }
    var pretty by remember(result) { mutableStateOf(false) }
    when (result) {
        is ApiCallResult.Failure -> {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Error, null, tint = Color(0xFFF44336), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("请求失败", fontWeight = FontWeight.Bold, color = Color(0xFFF44336))
                        Spacer(Modifier.weight(1f))
                        Text("${result.durationMs} ms", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    SelectionContainer {
                        Text(result.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        is ApiCallResult.Success -> {
            val response = result.response
            val statusColor = when (response.statusCode) {
                in 200..299 -> Color(0xFF4CAF50)
                in 300..399 -> Color(0xFFFFC107)
                else -> Color(0xFFF44336)
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = statusColor.copy(alpha = 0.14f), shape = MaterialTheme.shapes.small) {
                            Text(
                                "${response.statusCode} ${response.statusMessage}",
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${response.durationMs} ms · ${formatApiSize(response.contentLength)}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${response.protocol} · ${response.contentType.ifBlank { "未知 Content-Type" }}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Spacer(Modifier.height(8.dp))
                    TabRow(selectedTabIndex = tab) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("正文") })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("响应头 (${response.headers.size})") })
                    }
                    Spacer(Modifier.height(8.dp))
                    if (tab == 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { onCopy(response.body) }) {
                                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("复制")
                            }
                            TextButton(onClick = {
                                val formatted = onPretty(response.body)
                                if (formatted != null) pretty = !pretty
                            }) {
                                Icon(Icons.Default.Code, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (pretty) "原始" else "格式化 JSON")
                            }
                            if (response.bodyTruncated) {
                                Text("已截断到 512 KB", fontSize = 10.sp, color = Color(0xFFFF9800), modifier = Modifier.align(Alignment.CenterVertically))
                            }
                        }
                        val display = if (pretty) onPretty(response.body) ?: response.body else response.body
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 80.dp, max = 420.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), MaterialTheme.shapes.small)
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            SelectionContainer {
                                Text(
                                    display.ifBlank { "(空响应)" },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                        ) {
                            response.headers.forEach { header ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                    Text(
                                        header.name,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.width(128.dp),
                                    )
                                    SelectionContainer(modifier = Modifier.weight(1f)) {
                                        Text(header.value, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(
    history: List<ApiHistoryEntry>,
    onRestore: (ApiHistoryEntry) -> Unit,
    onClear: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最近请求", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClear) { Text("清空") }
                }
            }
            Text(
                "历史只保存方法、URL、状态和耗时；不保存请求体、响应正文或请求头。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            Spacer(Modifier.height(4.dp))
            if (history.isEmpty()) {
                Text("还没有请求记录。发送一次请求后会出现在这里。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                history.take(8).forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(entry.method, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(56.dp))
                        Text(
                            entry.url,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            entry.status?.toString() ?: "ERR",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (entry.status != null && entry.status in 200..299) Color(0xFF4CAF50) else Color(0xFFF44336),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyApiHint() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.Api, null, modifier = Modifier.size(46.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(10.dp))
        Text("输入接口地址，选择方法和请求头，然后发送。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text("默认示例：https://httpbin.org/get", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
    }
}

private fun normalizeApiUrl(raw: String): String? {
    val value = raw.trim()
    if (value.isBlank()) return null
    val withScheme = if (value.startsWith("http://", true) || value.startsWith("https://", true)) {
        value
    } else {
        "https://$value"
    }
    return runCatching {
        val uri = java.net.URI(withScheme)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return@runCatching null
        if (uri.host.isNullOrBlank()) return@runCatching null
        withScheme
    }.getOrNull()
}

private fun formatApiSize(bytes: Long): String = when {
    bytes < 0 -> "大小未知"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
}
