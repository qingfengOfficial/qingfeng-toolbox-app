package com.toolbox.allinone.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.toolbox.allinone.ui.animation.safeProgress
import com.toolbox.allinone.ui.theme.QfTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TotpScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { TotpStore(context) }
    var accounts by remember { mutableStateOf<List<TotpAccount>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showAdd by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        accounts = withContext(Dispatchers.IO) { runCatching { store.load() }.getOrDefault(emptyList()) }
        loading = false
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            now = System.currentTimeMillis()
        }
    }

    fun refresh() {
        accounts = runCatching { store.load() }.getOrDefault(emptyList())
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Text("TOTP 验证器") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showAdd = true }) {
                        Icon(Icons.Default.Add, "添加验证器")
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
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Security, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "密钥只保存在本机 Android Keystore 加密存储中，不上传网络。验证码每 30/60 秒更新。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (loading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            if (accounts.isEmpty() && !loading) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 50.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Default.Pin, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Text("还没有验证器", fontWeight = FontWeight.Bold)
                        Text(
                            "点右上角 + 添加，支持粘贴 otpauth:// 链接或从二维码图片导入。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            items(accounts, key = { it.id }) { account ->
                TotpAccountCard(
                    account = account,
                    now = now,
                    onCopy = { code ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("TOTP 验证码", code))
                        Toast.makeText(context, "验证码已复制", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = {
                        runCatching {
                            store.remove(account.id)
                            refresh()
                        }.onFailure { Toast.makeText(context, "删除失败：${it.message.orEmpty()}", Toast.LENGTH_LONG).show() }
                    },
                )
            }
        }
    }

    if (showAdd) {
        AddTotpDialog(
            context = context,
            onDismiss = { showAdd = false },
            onSave = { account ->
                runCatching {
                    accounts = store.add(account)
                    showAdd = false
                    Toast.makeText(context, "验证器已添加", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "保存失败：${it.message.orEmpty()}", Toast.LENGTH_LONG).show()
                }
            },
        )
    }
}

@Composable
private fun TotpAccountCard(
    account: TotpAccount,
    now: Long,
    onCopy: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val code = Totp.generate(account.secret, now, account.digits, account.period, account.algorithm)
    val remaining = Totp.remainingSeconds(account.period, now)
    val progress = safeProgress(remaining.toFloat() / account.period.coerceAtLeast(1))
    val codeColor = when {
        remaining <= 5 -> Color(0xFFF44336)
        remaining <= 10 -> Color(0xFFFF9800)
        else -> MaterialTheme.colorScheme.primary
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        account.issuer.ifBlank { "未命名服务" },
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (account.account.isNotBlank()) {
                        Text(
                            account.account,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    "${account.digits} 位 · ${account.algorithm} · ${account.period}s",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.outline,
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, "删除", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatTotpCode(code),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = codeColor,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconButton(onClick = { if (code.isNotBlank()) onCopy(code) }) {
                    Icon(Icons.Default.ContentCopy, "复制验证码", modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = codeColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                "$remaining 秒后刷新",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun AddTotpDialog(
    context: Context,
    onDismiss: () -> Unit,
    onSave: (TotpAccount) -> Unit,
) {
    var uriText by remember { mutableStateOf("") }
    var issuer by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var algorithm by remember { mutableStateOf("SHA1") }
    var digits by remember { mutableIntStateOf(6) }
    var period by remember { mutableIntStateOf(30) }
    var error by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            val text = withContext(Dispatchers.IO) { decodeQrImage(context, uri) }
            importing = false
            if (text.isNullOrBlank()) {
                error = "没有从图片中识别到二维码"
                return@launch
            }
            val parsed = Totp.parseUri(text)
            if (parsed == null) {
                error = "二维码不是 otpauth://totp 链接"
                return@launch
            }
            uriText = text
            issuer = parsed.issuer
            accountName = parsed.account
            secret = parsed.secret
            algorithm = parsed.algorithm
            digits = parsed.digits
            period = parsed.period
            error = null
        }
    }

    fun parseUri() {
        val parsed = Totp.parseUri(uriText)
        if (parsed == null) {
            error = "不是有效的 otpauth://totp 链接，或缺少 secret"
            return
        }
        issuer = parsed.issuer
        accountName = parsed.account
        secret = parsed.secret
        algorithm = parsed.algorithm
        digits = parsed.digits
        period = parsed.period
        error = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加 TOTP 验证器") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = uriText,
                    onValueChange = { uriText = it },
                    label = { Text("otpauth:// 链接（可选）") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = ::parseUri, modifier = Modifier.weight(1f)) { Text("解析链接") }
                    OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f), enabled = !importing) {
                        if (importing) CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.QrCodeScanner, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("二维码图片")
                    }
                }
                OutlinedTextField(
                    value = issuer,
                    onValueChange = { issuer = it },
                    label = { Text("服务名称 / 发行方") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = { Text("账号 / 邮箱") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text("Base32 密钥") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                )
                Text("算法", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SHA1", "SHA256", "SHA512").forEach { item ->
                        FilterChip(selected = algorithm == item, onClick = { algorithm = item }, label = { Text(item) })
                    }
                }
                Text("位数 / 周期", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6, 8).forEach { item ->
                        FilterChip(selected = digits == item, onClick = { digits = item }, label = { Text("$item 位") })
                    }
                    listOf(30, 60).forEach { item ->
                        FilterChip(selected = period == item, onClick = { period = item }, label = { Text("${item}s") })
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Text(
                    "密钥会经 Android Keystore AES/GCM 加密后保存到本机。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (secret.isBlank()) {
                        error = "请填写 Base32 密钥"
                        return@TextButton
                    }
                    if (Totp.generate(secret, digits = digits, period = period, algorithm = algorithm).isBlank()) {
                        error = "密钥不是有效的 Base32 字符串"
                        return@TextButton
                    }
                    onSave(
                        TotpAccount(
                            issuer = issuer.trim().take(80),
                            account = accountName.trim().take(120),
                            secret = secret.trim(),
                            algorithm = algorithm,
                            digits = digits,
                            period = period,
                        )
                    )
                }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private fun formatTotpCode(code: String): String {
    if (code.length == 8) return code.chunked(4).joinToString(" ")
    if (code.length == 6) return code.chunked(3).joinToString(" ")
    return code
}

private fun decodeQrImage(context: Context, uri: android.net.Uri): String? {
    return runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 1_800 || bounds.outHeight / sample > 1_800) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
        val binary = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))
        MultiFormatReader().apply { setHints(hints) }.decode(binary).text
    }.getOrNull()
}
