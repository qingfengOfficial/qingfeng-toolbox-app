package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible
import com.toolbox.allinone.ui.rememberQfBackAction
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfTopAppBar

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ToolboxApp
import com.toolbox.allinone.infrared.*
import com.toolbox.allinone.infrared.data.OnlineRemoteSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfHorizontalDivider as HorizontalDivider



@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun InfraredRemoteScreen(navController: NavController) {
    val context = LocalContext.current
    val qfBack = rememberQfBackAction(navController)
    val scope = rememberCoroutineScope()
    val service = remember { (context.applicationContext as ToolboxApp).container.infrared }
    val prefs = remember { context.getSharedPreferences("toolbox_prefs", 0) }
    val supported = service.transmitter.supported

    var controllers by remember { mutableStateOf<List<RemoteControllerEntity>>(emptyList()) }
    var selected by remember { mutableStateOf<RemoteControllerEntity?>(null) }
    val handleInfraredBack: () -> Unit = { if (selected != null) selected = null else qfBack() }
    var keys by remember { mutableStateOf<List<RemoteKeyEntity>>(emptyList()) }
    var status by remember { mutableStateOf(if (supported) "正在读取本地遥控器" else "本机无红外发射硬件") }
    var search by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("全部") }
    var showSettings by remember { mutableStateOf(false) }
    var showOnline by remember { mutableStateOf(false) }
    var onlineCategory by remember { mutableStateOf("TV") }
    var onlineBrand by remember { mutableStateOf("") }
    var onlineModel by remember { mutableStateOf("") }
    var onlineResults by remember { mutableStateOf<List<OnlineRemoteSummary>>(emptyList()) }
    var onlineLoading by remember { mutableStateOf(false) }
    var repeatDelay by remember { mutableLongStateOf(prefs.getInt("ir_repeat_delay", 120).toLong()) }
    var vibration by remember { mutableStateOf(prefs.getBoolean("ir_vibration", true)) }
    var logEnabled by remember { mutableStateOf(prefs.getBoolean("ir_log_enabled", true)) }
    var macroRunning by remember { mutableStateOf(false) }

    fun reload() = scope.launch {
        service.initialize()
        controllers = service.controllers(search)
        val selectedId = selected?.id
        if (selectedId != null && controllers.none { it.id == selectedId }) selected = null
        selected?.let { keys = service.keys(it.id) } ?: run { keys = emptyList() }
        status = if (supported) "已检测到红外发射器" else "本机无红外发射硬件"
    }
    LaunchedEffect(search) { reload() }
    LaunchedEffect(selected?.id) {
        val id = selected?.id
        keys = if (id == null) emptyList() else service.keys(id)
    }
    BackHandler(enabled = selected != null) { selected = null }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val controller = selected ?: return@launch
            val controllerKeys = service.keys(controller.id)
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { IrFileCodec.exportController(context, controller, controllerKeys, it) }
                        ?: error("无法写入文件")
                }
            }.onSuccess { status = "已导出：${controller.name}" }.onFailure { status = "导出失败：${it.message}" }
        }
    }
    val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { service.exportAll(it) } ?: error("无法写入文件")
                }
            }.onSuccess { status = "已备份全部遥控器" }.onFailure { status = "备份失败：${it.message}" }
        }
    }
    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { service.importAll(it) } ?: error("无法读取文件")
                }
            }.onSuccess { reload(); status = "恢复备份成功" }.onFailure { status = "恢复失败：${it.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val pair = context.contentResolver.openInputStream(uri)?.use { IrFileCodec.importController(it) } ?: error("无法读取文件")
                    service.saveImportedController(pair.first, pair.second)
                }
            }.onSuccess { reload(); status = "导入成功" }.onFailure { status = "导入失败：${it.message}" }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBar(
                title = { Column { Text("红外遥控", fontWeight = FontWeight.Bold); Text(if (supported) "手机红外发射器已就绪" else "硬件不可用", fontSize = 11.sp) } },
                navigationIcon = { IconButton(onClick = handleInfraredBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    if (supported) IconButton(onClick = { showOnline = true }) { Icon(Icons.Default.CloudDownload, "在线码库") }
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "红外设置") }
                }
            )
        }
    ) { padding ->
        if (!supported) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(20.dp).padding(bottom = if (LocalQfBottomChromeVisible.current) 84.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.SettingsRemote, null, modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Text("本机无红外发射硬件", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("本机无红外发射硬件，无法使用遥控功能。页面不会伪装成 Wi‑Fi / 蓝牙遥控。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Column(Modifier.fillMaxSize().padding(padding).padding(bottom = if (LocalQfBottomChromeVisible.current) 84.dp else 0.dp)) {
                MochiTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    placeholder = "搜索本地遥控器 / 品牌 / 类型",
                    singleLine = true,
                    leading = { Icon(Icons.Default.Search, null) },
                    trailing = { if (search.isNotEmpty()) IconButton({ search = "" }) { Icon(Icons.Default.Clear, "清空搜索") } },
                    clearButton = false,
                )
                if (selected == null) {
                    val visibleControllers = controllers.filter {
                        selectedType == "全部" || it.deviceType.equals(selectedType, true) ||
                            it.deviceType.contains(selectedType, true)
                    }
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("我的遥控器", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                TextButton({ showOnline = true }) { Text("码库") }
                                IconButton({ backupExportLauncher.launch("qingfeng-ir-backup.ir") }) { Icon(Icons.Default.FileUpload, "全部备份") }
                                IconButton({ backupImportLauncher.launch(arrayOf("*/*")) }) { Icon(Icons.Default.FileDownload, "恢复") }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf("全部", "电视", "空调", "风扇", "投影仪", "灯具").forEach { type ->
                                    MochiChip(
                                        label = type,
                                        selected = selectedType == type,
                                        onClick = { selectedType = type },
                                    )
                                }
                            }
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("品牌模板", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("模板只预填真实码库搜索条件，不伪造红外码。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    IrBrandTemplates.all.forEach { template ->
                                        MochiChip(
                                            label = template.brand,
                                            selected = false,
                                            onClick = {
                                                onlineBrand = template.searchHint
                                                onlineCategory = template.categories.firstOrNull() ?: "TV"
                                                showOnline = true
                                            },
                                            leadingIcon = { Icon(Icons.Default.Tune, null, Modifier.size(16.dp)) },
                                        )
                                    }
                                }
                            }
                        }
                        items(visibleControllers, key = { it.id }) { controller -> ControllerCard(controller, onClick = { selected = controller }) }
                        if (visibleControllers.isEmpty()) {
                            item {
                                QfSurface(modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.SettingsRemote, null, Modifier.size(42.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.height(8.dp))
                                        Text("还没有匹配的遥控器", fontWeight = FontWeight.SemiBold)
                                        Text("可以从在线码库导入，或先创建本地遥控器", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                        Spacer(Modifier.height(10.dp))
                                        Button(onClick = { showOnline = true }) { Text("打开码库") }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val controller = selected ?: return@Column
                    fun findKey(vararg aliases: String): RemoteKeyEntity? = keys.firstOrNull { item -> aliases.any { alias -> item.keyName.contains(alias, true) } }
                    fun send(key: RemoteKeyEntity?) {
                        if (key == null) return
                        scope.launch {
                            // ConsumerIrManager.transmit is synchronous and the adapter can retry with a short delay.
                            // Keep the hardware operation on IO so it never blocks Compose/UI frames.
                            val result = withContext(Dispatchers.IO) {
                                service.transmitter.transmit(controller.id, key)
                            }
                            if (result.isSuccess) service.vibrate(vibration)
                            status = result.fold(
                                { "✓ 已发送：${key.keyName}" },
                                { "✗ ${key.keyName} 发送失败：${it.message}" }
                            )
                            // 失败提示稍后自动清除
                            if (result.isFailure) {
                                delay(4000)
                                if (status.startsWith("✗")) status = "已检测到红外发射器"
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ selected = null }) { Icon(Icons.Default.ArrowBack, "遥控器列表") }
                        Column(Modifier.weight(1f)) {
                            Text(controller.name, fontWeight = FontWeight.Bold)
                            Text("${controller.brand} · ${controller.deviceType}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton({ scope.launch { service.setFavorite(controller.id, !controller.favorite); reload() } }) { Icon(if (controller.favorite) Icons.Default.Star else Icons.Default.StarBorder, "收藏") }
                        IconButton({ exportLauncher.launch("${controller.name}.ir") }) { Icon(Icons.Default.FileUpload, "导出") }
                    }
                    Text(status, Modifier.padding(horizontal = 18.dp, vertical = 4.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            RemoteControlPanel(
                                controller = controller,
                                power = findKey("电源", "Power"),
                                input = findKey("输入", "信号源", "Source", "Input"),
                                menu = findKey("菜单", "Menu"),
                                home = findKey("主页", "首页", "Home"),
                                up = findKey("上", "Up"),
                                down = findKey("下", "Down"),
                                left = findKey("左", "Left"),
                                right = findKey("右", "Right"),
                                center = findKey("确定", "OK", "Enter"),
                                back = findKey("返回", "Back"),
                                volumeUp = findKey("音量+", "音量加", "Vol+", "Volume+"),
                                volumeDown = findKey("音量-", "音量减", "Vol-", "Volume-"),
                                channelUp = findKey("频道+", "频道加", "CH+", "Channel+"),
                                channelDown = findKey("频道-", "频道减", "CH-", "Channel-"),
                                onSend = ::send
                            )
                        }
                        item {
                            OutlinedCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.SettingsInputAntenna, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("发射配置", fontWeight = FontWeight.SemiBold)
                                        Text("${controller.carrierFrequency / 1000} kHz · ${keys.size} 个按键", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { showSettings = true }) { Text("设置") }
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MochiChip(
                                    label = "导入 .ir",
                                    selected = false,
                                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                                    leadingIcon = { Icon(Icons.Default.FileDownload, null) },
                                )
                                MochiChip(
                                    label = "在线码库",
                                    selected = false,
                                    onClick = { showOnline = true },
                                    leadingIcon = { Icon(Icons.Default.CloudDownload, null) },
                                )
                                MochiChip(
                                    label = "宏场景",
                                    selected = false,
                                    onClick = {
                                        if (!macroRunning) {
                                            macroRunning = true
                                            status = "宏场景需要先配置按键序列；当前遥控器支持单键快速连发"
                                            macroRunning = false
                                        }
                                    },
                                )
                            }
                        }
                        item { Text("自定义按键", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        items(keys, key = { it.id }) { key ->
                            IrKeyCard(
                                key,
                                onClick = { send(key) },
                                onLongClick = {
                                    if (key.repeatEnable) scope.launch {
                                        repeat(4) {
                                            val result = withContext(Dispatchers.IO) {
                                                service.transmitter.transmit(controller.id, key)
                                            }
                                            if (result.isSuccess) service.vibrate(vibration, 8L)
                                            delay(key.repeatDelay.coerceAtLeast(repeatDelay))
                                        }
                                    }
                                }
                            )
                        }
                        item { Text("接收/学习能力由设备硬件决定；Android 标准 ConsumerIrManager 主要负责发射。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }

    if (showOnline) {
        AlertDialog(
            onDismissRequest = { if (!onlineLoading) showOnline = false },
            title = { Text("在线红外码库") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("数据源：Flipper-IRDB（运行时下载并缓存，仅在导入时保存到本地）", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("TV", "AC", "Projector", "Fan").forEachIndexed { index, category ->
                            SegmentedButton(
                                selected = onlineCategory == category,
                                onClick = { onlineCategory = category },
                                shape = SegmentedButtonDefaults.itemShape(index, 4)
                            ) { Text(category) }
                        }
                    }
                    MochiTextField(
                        value = onlineBrand,
                        onValueChange = { onlineBrand = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "品牌，例如 Xiaomi / Samsung",
                        singleLine = true,
                    )
                    MochiTextField(
                        value = onlineModel,
                        onValueChange = { onlineModel = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "型号关键词（可选）",
                        singleLine = true,
                    )
                    Button(
                        onClick = {
                            onlineLoading = true
                            scope.launch {
                                runCatching { service.searchOnline(onlineCategory, onlineBrand, onlineModel) }
                                    .onSuccess { onlineResults = it; service.onlineSource.rememberLastUpdate(); status = "在线码库找到 ${it.size} 个遥控器" }
                                    .onFailure { status = "在线搜索失败：${it.message}" }
                                onlineLoading = false
                            }
                        },
                        enabled = !onlineLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (onlineLoading) "搜索中…" else "搜索在线遥控器") }
                    LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(onlineResults, key = { it.path }) { result ->
                            ListItem(
                                headlineContent = { Text(result.name) },
                                supportingContent = { Text("${result.brand} · ${result.category}") },
                                trailingContent = {
                                    TextButton(
                                        enabled = !onlineLoading,
                                        onClick = {
                                            onlineLoading = true
                                            scope.launch {
                                                runCatching { service.importOnline(result) }
                                                    .onSuccess { status = "已导入：${result.name}"; showOnline = false; reload() }
                                                    .onFailure { status = "导入失败：${it.message}" }
                                                onlineLoading = false
                                            }
                                        }
                                    ) { Text("导入") }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOnline = false }, enabled = !onlineLoading) { Text("关闭") } }
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("红外设置") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("发射震动反馈", Modifier.weight(1f))
                        QfSwitch(checked = vibration, onCheckedChange = { vibration = it; prefs.edit().putBoolean("ir_vibration", it).apply() })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("红外码日志", Modifier.weight(1f))
                        QfSwitch(checked = logEnabled, onCheckedChange = { logEnabled = it; prefs.edit().putBoolean("ir_log_enabled", it).apply() })
                    }
                    Text("长按连发间隔：${repeatDelay}ms")
                    QfSlider(value = repeatDelay.toFloat(), onValueChange = { repeatDelay = it.toLong(); prefs.edit().putInt("ir_repeat_delay", repeatDelay.toInt()).apply() }, valueRange = 60f..500f)
                    Text("在线码库缓存：${service.onlineSource.lastUpdate().takeIf { it > 0 }?.let { "已使用过在线更新" } ?: "尚未更新"}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("学习接收由设备硬件决定；Android 标准 API 不保证提供通用红外接收接口。", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { scope.launch { service.clearHistory(); status = "已清除红外发射日志" } }) { Text("清除红外日志") }
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("完成") } }
        )
    }
}

@Composable
private fun RemoteControlPanel(
    controller: RemoteControllerEntity,
    power: RemoteKeyEntity?,
    input: RemoteKeyEntity?,
    menu: RemoteKeyEntity?,
    home: RemoteKeyEntity?,
    up: RemoteKeyEntity?,
    down: RemoteKeyEntity?,
    left: RemoteKeyEntity?,
    right: RemoteKeyEntity?,
    center: RemoteKeyEntity?,
    back: RemoteKeyEntity?,
    volumeUp: RemoteKeyEntity?,
    volumeDown: RemoteKeyEntity?,
    channelUp: RemoteKeyEntity?,
    channelDown: RemoteKeyEntity?,
    onSend: (RemoteKeyEntity?) -> Unit
) {
    // 小米遥控风格：深色圆角面板 + 顶部电源/信号源 + 中部方向圆盘 + 右侧音量/频道竖条 + 底部功能键
    ElevatedCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // ── 顶部行：设备信息 + 电源（小米风格大圆电源键） ──
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(controller.deviceType.ifBlank { "家庭设备" }, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("${controller.brand.ifBlank { "自定义" }} · 小米遥控风格", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // 电源：大号圆形（红底白字，小米风格）
                FilledTonalButton(
                    onClick = { onSend(power) },
                    enabled = power != null,
                    modifier = Modifier.size(58.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (power != null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                ) {
                    Icon(Icons.Default.PowerSettingsNew, null, modifier = Modifier.size(26.dp))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            // ── 中部：方向圆盘（左/中） + 音量/频道竖条（右） ──
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                // 方向圆盘：上 / 左 OK 右 / 下，小米式浅灰圆钮
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    XiaomiPadBtn("上", up, onSend)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        XiaomiPadBtn("左", left, onSend)
                        XiaomiOkBtn("OK", center, onSend)
                        XiaomiPadBtn("右", right, onSend)
                    }
                    XiaomiPadBtn("下", down, onSend)
                }
                // 右侧竖条：音量 +/−、频道 +/−（小米式胶囊）
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    XiaomiPillBtn("音量＋", volumeUp, onSend, icon = Icons.Default.Add)
                    XiaomiPillBtn("音量－", volumeDown, onSend, icon = Icons.Default.Remove)
                    Spacer(Modifier.height(2.dp))
                    XiaomiPillBtn("频道＋", channelUp, onSend, icon = Icons.Default.KeyboardArrowUp)
                    XiaomiPillBtn("频道－", channelDown, onSend, icon = Icons.Default.KeyboardArrowDown)
                }
            }

            // ── 底部功能键行：输入/主页/菜单/返回（小米式圆角方格） ──
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                XiaomiFuncBtn("输入", input, onSend, icon = Icons.Default.Input, modifier = Modifier.weight(1f))
                XiaomiFuncBtn("主页", home, onSend, icon = Icons.Default.Home, modifier = Modifier.weight(1f))
                XiaomiFuncBtn("菜单", menu, onSend, icon = Icons.Default.Menu, modifier = Modifier.weight(1f))
                XiaomiFuncBtn("返回", back, onSend, icon = Icons.Default.ArrowBack, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** 小米风格方向键：浅灰圆钮，按下加深 */
@Composable
private fun XiaomiPadBtn(label: String, key: RemoteKeyEntity?, onSend: (RemoteKeyEntity?) -> Unit, icon: ImageVector? = null, wide: Boolean = false) {
    val interaction = remember { mutableStateOf(false) }
    Button(
        onClick = { onSend(key) },
        enabled = key != null,
        modifier = Modifier.width(if (wide) 92.dp else 62.dp).height(50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (interaction.value) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp, pressedElevation = 0.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) Icon(icon, label, modifier = Modifier.size(18.dp)) else Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** 小米风格 OK 键：中心大圆钮 */
@Composable
private fun XiaomiOkBtn(label: String, key: RemoteKeyEntity?, onSend: (RemoteKeyEntity?) -> Unit) {
    Button(
        onClick = { onSend(key) },
        enabled = key != null,
        modifier = Modifier.size(70.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f),
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 0.dp),
    ) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** 小米风格右侧竖条：胶囊形 +/− 键 */
@Composable
private fun XiaomiPillBtn(label: String, key: RemoteKeyEntity?, onSend: (RemoteKeyEntity?) -> Unit, icon: ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FilledTonalButton(
            onClick = { onSend(key) },
            enabled = key != null,
            modifier = Modifier.width(56.dp).height(40.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
            ),
        ) {
            Icon(icon, label, modifier = Modifier.size(20.dp))
        }
        Text(label.replace("音量", "音").replace("频道", "频"), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 小米风格底部功能键：圆角方格 */
@Composable
private fun XiaomiFuncBtn(label: String, key: RemoteKeyEntity?, onSend: (RemoteKeyEntity?) -> Unit, icon: ImageVector, modifier: Modifier = Modifier) {
    FilledTonalButton(
        onClick = { onSend(key) },
        enabled = key != null,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.16f),
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
        ),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Icon(icon, label, modifier = Modifier.size(18.dp))
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ControllerCard(item: RemoteControllerEntity, onClick: () -> Unit) {
    QfSurface(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(deviceIcon(item.deviceType), null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Text(item.name, fontWeight = FontWeight.Bold); Text("${item.brand} · ${item.deviceType}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (item.favorite) Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IrKeyCard(key: RemoteKeyEntity, onClick: () -> Unit, onLongClick: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (key.keyName.contains("电源")) Icons.Default.PowerSettingsNew else Icons.Default.SettingsRemote, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(key.keyName, fontWeight = FontWeight.SemiBold)
                Text("${key.carrierFrequency / 1000}kHz · ${key.rawIrData.split(',').size} 脉冲${if (key.repeatEnable) " · 长按连发" else ""}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.Send, null)
        }
    }
}

private fun deviceIcon(type: String): ImageVector = when (type.lowercase()) {
    "电视", "tv" -> Icons.Default.Tv
    "空调", "ac" -> Icons.Default.AcUnit
    "风扇", "fan" -> Icons.Default.Air
    "投影仪", "projector" -> Icons.Default.Videocam
    "灯具", "light" -> Icons.Default.Lightbulb
    else -> Icons.Default.SettingsRemote
}
