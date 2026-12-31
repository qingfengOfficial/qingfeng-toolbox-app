package com.toolbox.allinone.filetools

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.TableChart
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.material3.MochiMaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Scaffold
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.Surface
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider

@Composable
fun ExcelPdfScreen(navController: NavController) {
    MochiMaterialTheme(useMochiControls = true) { ExcelPdfScreenContent(navController) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExcelPdfScreenContent(navController: NavController) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    var workbook by remember { mutableStateOf<ExcelWorkbookReader.Workbook?>(null) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var sheetIndex by remember { mutableIntStateOf(0) }
    var paperName by rememberSaveable { mutableStateOf(ExcelPdfEngine.Paper.A4.name) }
    val paper = remember(paperName) {
        ExcelPdfEngine.Paper.values().firstOrNull { it.name == paperName } ?: ExcelPdfEngine.Paper.A4
    }
    var landscape by rememberSaveable { mutableStateOf(false) }
    var margin by rememberSaveable { mutableIntStateOf(12) }
    var scale by rememberSaveable { mutableIntStateOf(100) }
    var repeatHeader by rememberSaveable { mutableStateOf(true) }
    var gridlines by rememberSaveable { mutableStateOf(true) }
    var previewPage by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewError by remember { mutableStateOf<String?>(null) }
    var pageCount by remember { mutableIntStateOf(1) }
    var exporting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val options = ExcelPdfEngine.Options(
        paper = paper,
        landscape = landscape,
        marginMm = margin,
        scalePercent = scale,
        repeatHeader = repeatHeader,
        gridlines = gridlines,
    )

    val latestWorkbook by rememberUpdatedState(workbook)
    val latestSheetIndex by rememberUpdatedState(sheetIndex)
    val latestOptions by rememberUpdatedState(options)
    val activeSheet = workbook?.sheets?.getOrNull(sheetIndex)
    val actualScale = remember(activeSheet, options) {
        activeSheet?.let { runCatching { ExcelPdfEngine.layout(it, options).scale }.getOrDefault(1f) } ?: 1f
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            resolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        scope.launch {
            loading = true
            loadError = null
            status = null
            val result = withContext(Dispatchers.IO) {
                runCatching { ExcelWorkbookReader.load(resolver, uri) }
            }
            loading = false
            result.onSuccess {
                workbook = it
                sheetIndex = 0
                previewPage = 0
                status = null
            }.onFailure {
                workbook = null
                loadError = it.message ?: "读取工作簿失败"
            }
        }
    }

    val outputPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val current = latestWorkbook ?: return@rememberLauncherForActivityResult
        scope.launch {
            exporting = true
            status = null
            val index = latestSheetIndex
            val currentOptions = latestOptions
            val result = withContext(Dispatchers.IO) {
                runCatching { ExcelPdfEngine.export(resolver, uri, current, index, currentOptions) }
            }
            exporting = false
            result.onSuccess {
                status = "已导出 ${it.pageCount} 页，${formatExcelBytes(it.bytes)}"
            }.onFailure {
                status = "导出失败：${it.message ?: "未知错误"}"
            }
        }
    }

    LaunchedEffect(workbook, sheetIndex, paperName, landscape, margin, scale, repeatHeader, gridlines, previewPage) {
        val current = workbook ?: return@LaunchedEffect
        val sheet = current.sheets.getOrNull(sheetIndex) ?: return@LaunchedEffect
        delay(120)
        previewError = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val info = ExcelPdfEngine.layout(sheet, options)
                val safePage = previewPage.coerceIn(0, (info.pageCount - 1).coerceAtLeast(0))
                Triple(info.pageCount, safePage, ExcelPdfEngine.preview(sheet, options, safePage))
            }
        }
        result.onSuccess { (count, safePage, bitmap) ->
            pageCount = count
            previewPage = safePage
            previewBitmap = bitmap
        }.onFailure {
            previewError = it.message ?: "预览失败"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Excel 转 PDF", fontWeight = FontWeight.Bold)
                        Text("工作表预览 · 纸张设置 · 分页导出", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    title = "把表格排成可打印的 PDF",
                    subtitle = "读取 .xlsx 的工作表、列宽、行高、合并单元格和常用样式，按纸张分页；全程本地处理。",
                    icon = Icons.Default.TableChart,
                    eyebrow = "效率办公",
                )
            }
            item {
                QfCapabilityPanel(
                    listOf(".xlsx", "多工作表", "合并单元格", "边框/底色", "纸张分页", "纯本地"),
                    status = "不执行宏，不上传文件",
                )
            }

            if (workbook == null) {
                item { QfSectionHeader("选择工作簿", "支持 Excel 2007+ 的 .xlsx；.xls 请先另存为 .xlsx") }
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.TableChart, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text("还没有工作簿", fontWeight = FontWeight.SemiBold)
                                    Text("导入后先预览第一页，再决定纸张和缩放。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Button(
                                onClick = {
                                    picker.launch(
                                        arrayOf(
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "application/vnd.ms-excel",
                                            "application/octet-stream",
                                        ),
                                    )
                                },
                                enabled = !loading,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (loading) "正在读取工作簿…" else "选择 .xlsx 文件")
                            }
                            loadingHint(loading)
                            loadError?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                item { boundaryCard() }
            } else {
                val current = workbook!!
                val sheet = current.sheets.getOrNull(sheetIndex) ?: current.sheets.first()
                item { QfSectionHeader("工作簿", "${current.sheets.size} 个工作表") }
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(current.fileName, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("${current.sheets.size} 个工作表 · ${sheet.rowCount} 行 × ${sheet.columnCount} 列", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { picker.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel", "application/octet-stream")) }) {
                                    Text("更换")
                                }
                            }
                            if (current.sheets.size > 1) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    itemsIndexed(current.sheets, key = { index, item -> "${index}-${item.name}" }) { index, item ->
                                        MochiChip(
                                            label = item.name,
                                            selected = sheetIndex == index,
                                            onClick = {
                                                sheetIndex = index
                                                previewPage = 0
                                            },
                                        )
                                    }
                                }
                            }
                            if (sheet.usedRows == 0) {
                                Text("这个工作表没有可读取的单元格，导出会得到空白页。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            } else {
                                Text(
                                    "有效区域 ${sheet.usedRows} 行 × ${sheet.usedColumns} 列 · 合并单元格 ${sheet.merges.size} 处",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item { QfSectionHeader("页面预览", "按当前纸张、方向和缩放渲染") }
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(280.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFE9E6E0)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val bitmap = previewBitmap
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "PDF 第 ${previewPage + 1} 页预览",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(8.dp),
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.height(8.dp))
                                        Text("正在生成预览…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            previewError?.let {
                                Text("预览失败：$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { previewPage = (previewPage - 1).coerceAtLeast(0) },
                                    enabled = previewPage > 0,
                                ) { Icon(Icons.Default.ChevronLeft, contentDescription = "上一页") }
                                Text(
                                    "第 ${previewPage + 1} / $pageCount 页",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("${paper.label} · ${if (landscape) "横向" else "纵向"} · $scale%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                IconButton(
                                    onClick = { previewPage = (previewPage + 1).coerceAtMost(pageCount - 1) },
                                    enabled = previewPage < pageCount - 1,
                                ) { Icon(Icons.Default.ChevronRight, contentDescription = "下一页") }
                            }
                        }
                    }
                }

                item { QfSectionHeader("页面设置", "缩放会自动受页面宽度限制，避免右侧被裁掉") }
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("纸张与方向", fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExcelPdfEngine.Paper.values().forEach { item ->
                                    MochiChip(
                                        label = item.label,
                                        selected = paper == item,
                                        onClick = { paperName = item.name },
                                    )
                                }
                                MochiChip(
                                    label = "横向",
                                    selected = landscape,
                                    onClick = { landscape = !landscape },
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("页边距", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.width(8.dp))
                                Text("$margin mm", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            QfSlider(value = margin.toFloat(), onValueChange = { margin = it.roundToInt() }, valueRange = 6f..25f, steps = 18)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("最大缩放", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.width(8.dp))
                                Text("$scale%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            QfSlider(value = scale.toFloat(), onValueChange = { scale = it.roundToInt() }, valueRange = 50f..150f, steps = 19)
                            SettingSwitchRow("重复首行", "每页顶部重复第一行，适合带表头的数据", repeatHeader) { repeatHeader = it }
                            SettingSwitchRow("显示网格线", "单元格边框之外再画浅灰网格线", gridlines) { gridlines = it }
                            Text("宽表会自动缩小到页面宽度；当前实际缩放约 ${(actualScale * 100).roundToInt()}%。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                item { QfSectionHeader("导出", "逐页渲染并写入 PDF；表格文字为图片，不可复制") }
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.GridOn, null, tint = MaterialTheme.colorScheme.primary)
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text("${sheet.name} · $pageCount 页", fontWeight = FontWeight.SemiBold)
                                    Text("${paper.label} · ${if (landscape) "横向" else "纵向"} · 边距 $margin mm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Button(
                                onClick = { outputPicker.launch("qingfeng-excel-${System.currentTimeMillis()}.pdf") },
                                enabled = !exporting && sheet.usedRows > 0,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (exporting) {
                                    CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (exporting) "正在生成 PDF…" else "导出 PDF")
                            }
                            status?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (it.startsWith("已导出")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                )
                            }
                            Text("分页按行计算；超宽表格自动缩小，不做横向拼接。超过 300 页会停止并提示。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item { boundaryCard() }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        QfSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun loadingHint(loading: Boolean) {
    if (loading) {
        Text("正在解压并解析 workbook.xml、sharedStrings、styles 和 worksheet…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun boundaryCard() {
    MochiListCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("能力边界", fontWeight = FontWeight.SemiBold)
            Text("· 只支持 .xlsx；.xls、加密工作簿和宏工作簿请先在 Excel 中另存为普通 .xlsx。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("· 读取常用字体、字号、粗体/斜体、字色、填充、边框、对齐、合并、列宽行高和常用数字/日期格式。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("· 公式只使用文件内缓存值；图表、图片、批注、透视表、条件格式和迷你图会跳过。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("· 为稳定显示中文，单元格按 150 DPI 栅格化后写入 PDF，文字不可选中、不可检索。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("· 最多读取 5000 行 × 100 列、20 万个单元格；超出会停止并提示。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatExcelBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.getDefault(), "%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))
}
