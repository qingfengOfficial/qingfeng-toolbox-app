package com.toolbox.allinone.filetools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import ui.feice.mochi.basic.MochiChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.toolbox.allinone.ui.theme.FeatureHero
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.material3.MochiMaterialTheme
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.toolbox.allinone.ui.theme.QfSlider

@Composable
fun DocScanScreen(navController: NavController) {
    MochiMaterialTheme(useMochiControls = true) { DocScanScreenContent(navController) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocScanScreenContent(navController: NavController) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    var images by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var filterName by rememberSaveable { mutableStateOf(DocScanEngine.Filter.ENHANCE.name) }
    val filter = remember(filterName) {
        DocScanEngine.Filter.values().firstOrNull { it.name == filterName } ?: DocScanEngine.Filter.ENHANCE
    }
    var paperName by rememberSaveable { mutableStateOf(DocScanEngine.Paper.A4.name) }
    val paper = remember(paperName) {
        DocScanEngine.Paper.values().firstOrNull { it.name == paperName } ?: DocScanEngine.Paper.A4
    }
    var trim by rememberSaveable { mutableFloatStateOf(0f) }
    var quality by rememberSaveable { mutableFloatStateOf(85f) }
    var focusIndex by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        val merged = (images + uris).distinctBy { it.toString() }.take(20)
        if (images.size + uris.size > 20) status = "一次最多 20 页，已保留前 20 张"
        images = merged
        focusIndex = focusIndex.coerceIn(0, (merged.size - 1).coerceAtLeast(0))
    }

    fun optionsNow() = DocScanEngine.Options(
        filter = filter,
        paper = paper,
        edgeTrimPercent = trim,
        quality = quality.roundToInt(),
    )

    val outputPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (images.isEmpty()) {
            status = "请先选择至少 1 页"
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            busy = true
            status = null
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    resolver.openOutputStream(uri, "w")?.use { output ->
                        DocScanEngine.exportPdf(resolver, images, optionsNow(), output)
                    } ?: error("无法写入所选文件")
                }
            }
            busy = false
            outcome.onSuccess { status = "已导出 ${it.pages} 页，${formatBytes(it.bytes)}" }
                .onFailure { status = "导出失败：${it.message ?: "未知错误"}" }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("文档扫描", fontWeight = FontWeight.Bold)
                        Text("导入图片 · 增强 · 合成多页 PDF", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                FeatureHero(
                    title = "把纸质文档整理成 PDF",
                    subtitle = "从相册导入页面，逐页增强并合成 PDF；不上传、不覆盖原图。",
                    icon = Icons.Default.DocumentScanner,
                    eyebrow = "效率办公",
                )
            }
            item {
                QfCapabilityPanel(
                    listOf("多页导入", "灰度/增强/黑白", "去边", "A4/Letter", "多页 PDF", "逐页处理"),
                    status = "纯本地",
                )
            }
            item { QfSectionHeader("页面", "最多 20 页，按列表顺序导出") }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text("扫描页面", fontWeight = FontWeight.SemiBold)
                                Text("已选 ${images.size} / 20 页", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = { picker.launch(arrayOf("image/*")) }) {
                                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("导入")
                            }
                        }
                        if (images.isEmpty()) {
                            Box(
                                Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.DocumentScanner, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("还没有页面", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("从相册选择文档照片，按顺序排列", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(images, key = { _, uri -> uri.toString() }) { index, uri ->
                                    Box(Modifier.size(112.dp).clickable { focusIndex = index }) {
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = "第 ${index + 1} 页",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                        )
                                        Surface(
                                            onClick = {
                                                images = images.filterIndexed { i, _ -> i != index }
                                                focusIndex = focusIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0))
                                            },
                                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(26.dp),
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.58f),
                                        ) {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Close, contentDescription = "移除第 ${index + 1} 页", tint = Color.White, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (focusIndex == index) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.58f),
                                        ) {
                                            Text(
                                                "第 ${index + 1} 页",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                if (images.size < 20) {
                                    item {
                                        OutlinedButton(
                                            onClick = { picker.launch(arrayOf("image/*")) },
                                            modifier = Modifier.size(112.dp),
                                            contentPadding = PaddingValues(0.dp),
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Default.Add, null)
                                                Text("继续加页", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                            if (images.size > 1) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "当前第 ${focusIndex + 1} 页",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            if (focusIndex > 0) {
                                                val list = images.toMutableList()
                                                val item = list.removeAt(focusIndex)
                                                list.add(focusIndex - 1, item)
                                                images = list
                                                focusIndex--
                                            }
                                        },
                                        enabled = focusIndex > 0,
                                    ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "上移") }
                                    IconButton(
                                        onClick = {
                                            if (focusIndex < images.lastIndex) {
                                                val list = images.toMutableList()
                                                val item = list.removeAt(focusIndex)
                                                list.add(focusIndex + 1, item)
                                                images = list
                                                focusIndex++
                                            }
                                        },
                                        enabled = focusIndex < images.lastIndex,
                                    ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "下移") }
                                    OutlinedButton(onClick = { images = emptyList(); focusIndex = 0 }) { Text("清空") }
                                }
                            }
                        }
                        Text("选中缩略图后可用上下箭头调整页序；导出前不会改动原图。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { QfSectionHeader("扫描参数", "按文档类型选择；参数会应用到每一页") }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("页面增强", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            DocScanEngine.Filter.values().forEach { item ->
                                MochiChip(
                                    label = item.label,
                                    selected = filter == item,
                                    onClick = { filterName = item.name },
                                )
                            }
                        }
                        Text(filter.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("纸张尺寸", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DocScanEngine.Paper.values().forEach { item ->
                                MochiChip(
                                    label = item.label,
                                    selected = paper == item,
                                    onClick = { paperName = item.name },
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("四周去边", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(8.dp))
                            Text("${trim.roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        QfSlider(value = trim, onValueChange = { trim = it }, valueRange = 0f..10f)
                        Text("去掉桌面、手指或黑边；会按百分比裁掉四边，不做透视矫正。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("JPEG 质量", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(8.dp))
                            Text("${quality.roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        QfSlider(value = quality, onValueChange = { quality = it }, valueRange = 55f..95f)
                    }
                }
            }
            item { QfSectionHeader("预览与导出", "预览第一页；导出时逐页处理") }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (images.isNotEmpty()) {
                            AsyncImage(
                                model = images.first(),
                                contentDescription = "第一页预览",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(12.dp)),
                            )
                            Text("第 1 页原始预览 · 导出会应用「${filter.label}」和去边 ${trim.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Text("导入图片后在这里预览第一页。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("共 ${images.size} 页", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.weight(1f))
                            Text("${paper.label} · ${filter.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = {
                                outputPicker.launch("qingfeng-scan-${System.currentTimeMillis()}.pdf")
                            },
                            enabled = images.isNotEmpty() && !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (busy) "正在生成 PDF…" else "导出多页 PDF")
                        }
                        status?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (it.startsWith("已导出")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        }
                        Text("逐页解码与编码，不一次加载全部原图；输出位置由系统文件选择器决定。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("能力边界", fontWeight = FontWeight.SemiBold)
                        Text("· 不做自动边缘识别、透视矫正、OCR 或手写签名。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("· 黑白模式是固定阈值，适合印刷体；照片和彩色图表请用增强或原图。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("· 单页解码上限约 4MP / 3000px；超过会先采样，避免低内存设备崩溃。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
}
