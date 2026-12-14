package com.toolbox.allinone.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfFilterChip
import com.toolbox.allinone.ui.theme.QfOutlinedButton
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTextButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 本机加密与哈希页面：文本加解密、哈希/HMAC、Base64/Hex、文件摘要。
 *
 * 密文用 `QFC1` 信封携带算法、迭代、salt 与 iv，解密时不需要重新选择算法；
 * 所有计算在设备本地完成，密钥只存在内存，不写文件、不联网。
 */
@Composable
fun CryptoHashScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("加密解密", "哈希", "编码", "文件工具")

    var algorithmId by remember { mutableStateOf(CryptoEngine.algorithms.first().id) }
    var passphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }
    var cryptoInput by remember { mutableStateOf("") }
    var cryptoOutput by remember { mutableStateOf("") }
    var cryptoError by remember { mutableStateOf<String?>(null) }
    var cryptoBusy by remember { mutableStateOf(false) }

    var hashAlgorithmId by remember { mutableStateOf("SHA256") }
    var hmacKey by remember { mutableStateOf("") }
    var hashInput by remember { mutableStateOf("") }
    var hashOutput by remember { mutableStateOf("") }
    var hashUpperCase by remember { mutableStateOf(true) }

    var codecInput by remember { mutableStateOf("") }
    var codecOutput by remember { mutableStateOf("") }
    var codecUrlSafe by remember { mutableStateOf(false) }

    var fileDigests by remember { mutableStateOf<CryptoEngine.FileDigests?>(null) }
    var fileBusy by remember { mutableStateOf(false) }
    var fileError by remember { mutableStateOf<String?>(null) }
    var pickedFileName by remember { mutableStateOf("") }

    var hashIdentifyInput by remember { mutableStateOf("") }
    var hashGuesses by remember { mutableStateOf<List<CryptoEngine.HashGuess>?>(null) }

    var fileInputUri by remember { mutableStateOf<Uri?>(null) }
    var fileInputName by remember { mutableStateOf("") }
    var filePassphrase by remember { mutableStateOf("") }
    var pendingFileAction by remember { mutableStateOf<String?>(null) }
    var fileCryptoBusy by remember { mutableStateOf(false) }
    var fileCryptoProcessed by remember { mutableStateOf(0L) }
    var fileCryptoMessage by remember { mutableStateOf<String?>(null) }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    fun copy(value: String) {
        if (value.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("清风工具箱", value))
        toast("已复制到剪贴板")
    }

    fun selectedAlgorithm() = CryptoEngine.algorithmById(algorithmId) ?: CryptoEngine.algorithms.first()

    fun runCrypto(decrypting: Boolean) {
        val algorithm = selectedAlgorithm()
        val text = cryptoInput.trim()
        if (text.isEmpty()) {
            cryptoError = if (decrypting) "把 QFC1 密文粘贴到输入框" else "要加密的内容为空"
            return
        }
        if (passphrase.isEmpty()) {
            cryptoError = "口令不能为空"
            return
        }
        cryptoError = null
        cryptoBusy = true
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    if (decrypting) {
                        CryptoEngine.decrypt(text, passphrase)
                    } else {
                        CryptoEngine.encrypt(text, passphrase, algorithm)
                    }
                }
            }
            cryptoBusy = false
            result.onSuccess {
                cryptoOutput = it
            }.onFailure {
                cryptoOutput = ""
                cryptoError = it.message ?: "运算失败"
            }
        }
    }

    fun runHash() {
        val algorithm = CryptoEngine.hashAlgorithmById(hashAlgorithmId) ?: return
        if (hashInput.isEmpty()) {
            hashOutput = ""
            toast("先输入要计算的内容")
            return
        }
        val result = runCatching {
            CryptoEngine.digest(hashInput, algorithm, hmacKey, hashUpperCase)
        }
        result.onSuccess { hashOutput = it }
            .onFailure { toast(it.message ?: "哈希计算失败") }
    }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pickedFileName = displayName(context, uri)
        fileDigests = null
        fileError = null
        fileBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri) ?: error("无法打开这个文件")
                    CryptoEngine.fileDigests(stream, pickedFileName)
                }
            }
            fileBusy = false
            result.onSuccess { fileDigests = it }
                .onFailure { fileError = it.message ?: "读取文件失败" }
        }
    }

    val fileOpenLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        fileInputUri = uri
        fileInputName = displayName(context, uri)
        fileCryptoMessage = null
        fileCryptoProcessed = 0L
    }

    val fileSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { target ->
        val action = pendingFileAction
        pendingFileAction = null
        val source = fileInputUri
        if (target == null || action == null || source == null) return@rememberLauncherForActivityResult
        if (filePassphrase.isEmpty()) {
            fileCryptoMessage = "口令不能为空"
            return@rememberLauncherForActivityResult
        }
        fileCryptoBusy = true
        fileCryptoMessage = null
        fileCryptoProcessed = 0L
        val passphraseSnapshot = filePassphrase
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val input = context.contentResolver.openInputStream(source) ?: error("无法读取源文件")
                    val output = context.contentResolver.openOutputStream(target) ?: error("无法写入目标文件")
                    val bytes = if (action == "encrypt") {
                        CryptoEngine.encryptFile(input, output, passphraseSnapshot) { done -> fileCryptoProcessed = done }
                    } else {
                        CryptoEngine.decryptFile(input, output, passphraseSnapshot) { done -> fileCryptoProcessed = done }
                    }
                    output.flush()
                    output.close()
                    input.close()
                    bytes
                }
            }
            fileCryptoBusy = false
            result.onSuccess { bytes ->
                fileCryptoMessage = if (action == "encrypt") {
                    "已加密 ${CryptoEngine.formatBytes(bytes)}，输出为 QFF1 文件"
                } else {
                    "已解密 ${CryptoEngine.formatBytes(bytes)}"
                }
            }.onFailure { failure ->
                runCatching { context.contentResolver.delete(target, null, null) }
                fileCryptoMessage = failure.message ?: "文件处理失败"
            }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = { navController.popBackStack() },
            title = "本机加密与哈希",
            subtitle = "加密、摘要与编码 · 全程离线",
            actions = {
                IconButton(onClick = { showPassphrase = !showPassphrase }) {
                    Icon(
                        if (showPassphrase) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        if (showPassphrase) "隐藏口令" else "显示口令",
                    )
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tabs.forEachIndexed { index, label ->
                        QfFilterChip(
                            selected = tab == index,
                            onClick = { tab = index },
                            label = { Text(label) },
                        )
                    }
                }
            }

            if (tab == 0) {
                item {
                    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("算法", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CryptoEngine.algorithms.forEach { algorithm ->
                                    QfFilterChip(
                                        selected = algorithmId == algorithm.id,
                                        onClick = { algorithmId = algorithm.id },
                                        label = { Text(algorithm.label) },
                                    )
                                }
                            }
                            Text(
                                selectedAlgorithm().note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = passphrase,
                                onValueChange = { passphrase = it.take(256) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("口令（只留在内存）") },
                                singleLine = true,
                                visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                            )
                            OutlinedTextField(
                                value = cryptoInput,
                                onValueChange = { cryptoInput = it.take(CryptoEngine.MAX_INPUT_CHARS) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("明文或 QFC1 密文") },
                                minLines = 4,
                                maxLines = 8,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QfOutlinedButton(
                                    onClick = { runCrypto(decrypting = false) },
                                    modifier = Modifier.weight(1f),
                                    enabled = !cryptoBusy,
                                ) {
                                    Icon(Icons.Default.Lock, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("加密")
                                }
                                QfOutlinedButton(
                                    onClick = { runCrypto(decrypting = true) },
                                    modifier = Modifier.weight(1f),
                                    enabled = !cryptoBusy,
                                ) {
                                    Icon(Icons.Default.Lock, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("解密")
                                }
                                if (cryptoBusy) {
                                    CircularProgressIndicator(Modifier.size(24.dp))
                                }
                            }
                            cryptoError?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            if (cryptoOutput.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("结果", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.weight(1f))
                                    QfTextButton(onClick = { copy(cryptoOutput) }) {
                                        Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("复制")
                                    }
                                }
                                SelectionContainer {
                                    Text(
                                        cryptoOutput,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "解密时不需要选算法：QFC1 密文里已写明算法、迭代、salt 与 iv。口令丢失无法找回。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (tab == 1) {
                item {
                    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("摘要算法", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CryptoEngine.hashAlgorithms.forEach { algorithm ->
                                    QfFilterChip(
                                        selected = hashAlgorithmId == algorithm.id,
                                        onClick = { hashAlgorithmId = algorithm.id },
                                        label = { Text(algorithm.label) },
                                    )
                                }
                            }
                            if (hashAlgorithmId == "HMACSHA256") {
                                OutlinedTextField(
                                    value = hmacKey,
                                    onValueChange = { hmacKey = it.take(256) },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("HMAC 密钥") },
                                    singleLine = true,
                                )
                            }
                            OutlinedTextField(
                                value = hashInput,
                                onValueChange = { hashInput = it.take(CryptoEngine.MAX_INPUT_CHARS) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("要计算的内容") },
                                minLines = 4,
                                maxLines = 8,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                QfOutlinedButton(onClick = { runHash() }, modifier = Modifier.weight(1f)) {
                                    Text("计算摘要")
                                }
                                QfFilterChip(
                                    selected = hashUpperCase,
                                    onClick = { hashUpperCase = !hashUpperCase },
                                    label = { Text(if (hashUpperCase) "大写" else "小写") },
                                )
                            }
                            if (hashOutput.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${CryptoEngine.hashAlgorithmById(hashAlgorithmId)?.label.orEmpty()} 结果", style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.weight(1f))
                                    QfTextButton(onClick = { copy(hashOutput) }) {
                                        Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("复制")
                                    }
                                }
                                SelectionContainer {
                                    Text(hashOutput, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(
                                "MD5 与 SHA-1 只适合校验文件完整性，不能当作密码存储或防篡改证明；新数据用 SHA-256 及以上。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("哈希类型识别", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = hashIdentifyInput,
                                onValueChange = {
                                    hashIdentifyInput = it.take(512)
                                    hashGuesses = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("粘贴一串哈希，按长度与前缀猜类型") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            )
                            QfOutlinedButton(
                                onClick = { hashGuesses = CryptoEngine.identifyHash(hashIdentifyInput) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("识别类型") }
                            hashGuesses?.let { guesses ->
                                if (guesses.isEmpty()) {
                                    Text(
                                        "没认出来：长度和前缀都不像常见摘要格式。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    guesses.forEach { guess ->
                                        Text(
                                            if (guess.bits > 0) "${guess.algorithm} · ${guess.bits} bit" else guess.algorithm,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            guess.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        "只按格式猜测，不能证明内容真的由该算法生成；要确认就自己算一遍比对。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (tab == 2) {
                item {
                    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            QfSectionHeader(title = "Base64 / Hex 编解码", subtitle = "只做字节与文本互转，不加密")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                QfFilterChip(
                                    selected = codecUrlSafe,
                                    onClick = { codecUrlSafe = !codecUrlSafe },
                                    label = { Text("URL-safe Base64") },
                                )
                            }
                            OutlinedTextField(
                                value = codecInput,
                                onValueChange = { codecInput = it.take(CryptoEngine.MAX_INPUT_CHARS) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("输入文本或编码串") },
                                minLines = 4,
                                maxLines = 8,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QfOutlinedButton(
                                    onClick = {
                                        runCatching {
                                            CryptoEngine.encodeBase64(
                                                codecInput.toByteArray(Charsets.UTF_8),
                                                codecUrlSafe,
                                            )
                                        }.onSuccess { codecOutput = it }
                                            .onFailure { toast(it.message ?: "编码失败") }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("Base64 编码") }
                                QfOutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val bytes = CryptoEngine.decodeBase64(codecInput)
                                            bytes.toString(Charsets.UTF_8)
                                        }.onSuccess { codecOutput = it }
                                            .onFailure { toast(it.message ?: "解码失败") }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("Base64 解码") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QfOutlinedButton(
                                    onClick = {
                                        runCatching { CryptoEngine.toHex(codecInput.toByteArray(Charsets.UTF_8)) }
                                            .onSuccess { codecOutput = it }
                                            .onFailure { toast(it.message ?: "编码失败") }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("Hex 编码") }
                                QfOutlinedButton(
                                    onClick = {
                                        runCatching { CryptoEngine.fromHex(codecInput).toString(Charsets.UTF_8) }
                                            .onSuccess { codecOutput = it }
                                            .onFailure { toast(it.message ?: "解码失败") }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("Hex 解码") }
                            }
                            if (codecOutput.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("结果", style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.weight(1f))
                                    QfTextButton(onClick = { copy(codecOutput) }) {
                                        Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("复制")
                                    }
                                }
                                SelectionContainer {
                                    Text(codecOutput, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(
                                "Base64 不是加密，只是把字节换成字符；不要用它藏敏感信息。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (tab == 3) {
                item {
                    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            QfSectionHeader(title = "文件摘要", subtitle = "流式读取，一次算四路，不上传")
                            QfOutlinedButton(
                                onClick = { fileLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !fileBusy,
                            ) {
                                Icon(Icons.Default.Description, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (pickedFileName.isBlank()) "选择文件" else "重新选择")
                            }
                            if (pickedFileName.isNotBlank()) {
                                Text(
                                    pickedFileName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (fileBusy) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text("正在计算…", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            fileError?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            fileDigests?.let { result ->
                                Text(
                                    "共 ${CryptoEngine.formatBytes(result.bytes)} · 耗时 ${result.elapsedMs} ms",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                listOf(
                                    "MD5" to result.md5,
                                    "SHA-1" to result.sha1,
                                    "SHA-256" to result.sha256,
                                    "SHA-512" to result.sha512,
                                ).forEach { (label, value) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                            Spacer(Modifier.weight(1f))
                                            QfTextButton(onClick = { copy(value) }) { Text("复制") }
                                        }
                                        SelectionContainer {
                                            Text(value, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            Text(
                                "文件摘要可用于比对下载是否完整、判断两个文件是否同一份；不会读取内容上传。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                item {
                    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            QfSectionHeader(title = "文件加密与解密", subtitle = "QFF1 · AES-256-GCM 分块，不整包进内存")
                            QfOutlinedButton(
                                onClick = { fileOpenLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !fileCryptoBusy,
                            ) {
                                Icon(Icons.Default.Description, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (fileInputName.isBlank()) "选择要加密或解密的文件" else "更换源文件")
                            }
                            if (fileInputName.isNotBlank()) {
                                Text(
                                    fileInputName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedTextField(
                                value = filePassphrase,
                                onValueChange = { filePassphrase = it.take(256) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("文件口令（只留在内存）") },
                                singleLine = true,
                                visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QfOutlinedButton(
                                    onClick = {
                                        pendingFileAction = "encrypt"
                                        fileSaveLauncher.launch(fileInputName.ifBlank { "file" } + ".qfenc")
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = !fileCryptoBusy && fileInputUri != null,
                                ) { Text("加密为 .qfenc") }
                                QfOutlinedButton(
                                    onClick = {
                                        pendingFileAction = "decrypt"
                                        fileSaveLauncher.launch(fileInputName.removeSuffix(".qfenc").ifBlank { "decrypted" })
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = !fileCryptoBusy && fileInputUri != null,
                                ) { Text("解密 QFF1") }
                            }
                            if (fileCryptoBusy) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    "已处理 ${CryptoEngine.formatBytes(fileCryptoProcessed)}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            fileCryptoMessage?.let { message ->
                                Text(
                                    message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (message.startsWith("已")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                )
                            }
                            Text(
                                "加密输出是 QFF1 二进制文件，解密只接受 QFF1；中途失败会尽量删除半成品，原文件始终不改。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("本机边界", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "不联网、不申请新权限、不写日志、不保存口令与密钥；密文信封只包含算法、迭代、salt、iv 与密文本身。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "DES / 3DES / Blowfish 标注为旧算法，只用于打开旧数据；新数据统一用 AES-256-GCM。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun displayName(context: Context, uri: Uri): String = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull()?.takeIf { it.isNotBlank() } ?: (uri.lastPathSegment ?: "文件")
