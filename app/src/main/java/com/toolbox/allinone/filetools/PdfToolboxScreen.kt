package com.toolbox.allinone.filetools

import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import kotlinx.coroutines.launch
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator




private enum class PdfOutputKind {
    PDF,
    ZIP,
    TXT,
}

private enum class PdfMode(
    val label: String,
    val hint: String,
    val action: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val outputKind: PdfOutputKind = PdfOutputKind.PDF,
) {
    MERGE("合并", "多个 PDF 按顺序合成一个", "合并 PDF", Icons.Default.SwapVert),
    SPLIT_ZIP("拆分打包", "按每份页数或自定义范围拆成 ZIP", "拆分并打包", Icons.Default.SwapVert, PdfOutputKind.ZIP),
    EXTRACT("提取 / 删除", "按页码保留或删除页面", "应用页面", Icons.Default.Description),
    REARRANGE("调整页序", "按自定义顺序重建页面", "应用页序", Icons.Default.SwapVert),
    ROTATE("旋转", "批量旋转指定页面", "应用旋转", Icons.Default.Refresh),
    CROP("裁剪", "按毫米裁掉页边空白", "裁剪页面", Icons.Default.Crop),
    IMAGES_TO_PDF("图片转 PDF", "多张图片按顺序合成 PDF", "生成 PDF", Icons.Default.Image),
    PDF_TO_IMAGES("PDF 转图片", "每页导出图片并打包 ZIP", "导出图片", Icons.Default.Image, PdfOutputKind.ZIP),
    EXTRACT_TEXT("提取文字", "按页码导出可复制、可搜索的 TXT 文本", "提取文字", Icons.Default.Description, PdfOutputKind.TXT),
    EXTRACT_IMAGES("提取图片", "取出内嵌位图并打包 ZIP", "提取图片", Icons.Default.Image, PdfOutputKind.ZIP),
    PAGE_NUMBERS("添加页码", "自定义格式、位置与起始页", "添加页码", Icons.Default.Description),
    WATERMARK("添加水印", "文字水印，支持平铺与旋转", "添加水印", Icons.Default.Edit),
    RASTER("整页重绘", "灰度、展平或压缩扫描件", "重绘 PDF", Icons.Default.Refresh),
    REMOVE_ANNOTATIONS("移除批注", "清除链接、注释与表单控件", "移除批注", Icons.Default.DeleteOutline),
    ANNOTATE("添加批注", "在指定页面位置添加可点击的文本便签", "添加批注", Icons.Default.Edit),
    SIGN("数字签名", "生成自签名证书并写入可见签名域", "签名", Icons.Default.Lock),
    METADATA("文档信息", "查看并修改标题、作者等属性", "保存信息", Icons.Default.Info),
    ENCRYPT("加密", "设置打开密码与使用权限", "加密 PDF", Icons.Default.Lock),
    UNLOCK("解除密码", "去掉打开密码与权限限制", "解除密码", Icons.Default.LockOpen),
}

private val pdfModeGroups = listOf(
    "整理页面" to listOf(
        PdfMode.MERGE,
        PdfMode.SPLIT_ZIP,
        PdfMode.EXTRACT,
        PdfMode.REARRANGE,
        PdfMode.ROTATE,
        PdfMode.CROP,
    ),
    "转换与标注" to listOf(
        PdfMode.IMAGES_TO_PDF,
        PdfMode.PDF_TO_IMAGES,
        PdfMode.EXTRACT_TEXT,
        PdfMode.EXTRACT_IMAGES,
        PdfMode.PAGE_NUMBERS,
        PdfMode.WATERMARK,
        PdfMode.REMOVE_ANNOTATIONS,
        PdfMode.ANNOTATE,
        PdfMode.SIGN,
    ),
    "优化与修复" to listOf(PdfMode.RASTER),
    "安全与信息" to listOf(PdfMode.METADATA, PdfMode.ENCRYPT, PdfMode.UNLOCK),
)

private fun displayName(context: Context, uri: Uri): String =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.takeIf { it.isNotBlank() }
        ?: "未命名文件"

private fun fileSize(context: Context, uri: Uri): Long? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null }
    }.getOrNull()?.takeIf { it > 0L }

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(java.util.Locale.getDefault(), "%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))
}

private fun persistRead(context: Context, uri: Uri) {
    runCatching {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

private fun persistWrite(context: Context, uri: Uri) {
    runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
    }
}

private fun positionLabel(value: String): String = when (value) {
    "TOP_LEFT" -> "左上"
    "TOP_CENTER" -> "上中"
    "TOP_RIGHT" -> "右上"
    "BOTTOM_LEFT" -> "左下"
    "BOTTOM_RIGHT" -> "右下"
    "CENTER" -> "居中"
    else -> "下中"
}

@Composable
private fun PdfModeRow(
    title: String,
    modes: List<PdfMode>,
    selected: PdfMode,
    enabled: Boolean,
    onSelect: (PdfMode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            modes.forEach { item ->
                MochiChip(
                    label = item.label,
                    selected = selected == item,
                    onClick = { onSelect(item) },
                    enabled = enabled,
                    leadingIcon = {
                        Icon(item.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfToolboxScreen(navController: NavController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var modeName by rememberSaveable { mutableStateOf(PdfMode.MERGE.name) }
    val mode = PdfMode.valueOf(modeName)
    val isImageMode = mode == PdfMode.IMAGES_TO_PDF
    var inputs by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var output by remember { mutableStateOf<Uri?>(null) }
    var pageRange by rememberSaveable { mutableStateOf("1-") }
    var keepSelected by rememberSaveable { mutableStateOf(true) }
    var degrees by rememberSaveable { mutableIntStateOf(90) }
    var orderText by rememberSaveable { mutableStateOf("1-") }
    var cropTop by rememberSaveable { mutableStateOf("10") }
    var cropBottom by rememberSaveable { mutableStateOf("10") }
    var cropLeft by rememberSaveable { mutableStateOf("10") }
    var cropRight by rememberSaveable { mutableStateOf("10") }
    var paperName by rememberSaveable { mutableStateOf("A4") }
    var fitName by rememberSaveable { mutableStateOf("FIT") }
    var pageNumberFormat by rememberSaveable { mutableStateOf("{n} / {total}") }
    var pageNumberPosition by rememberSaveable { mutableStateOf("BOTTOM_CENTER") }
    var pageNumberStart by rememberSaveable { mutableStateOf("1") }
    var pageNumberSize by rememberSaveable { mutableStateOf("11") }
    var watermarkText by rememberSaveable { mutableStateOf("内部资料") }
    var watermarkOpacity by rememberSaveable { mutableStateOf(0.18f) }
    var watermarkSize by rememberSaveable { mutableStateOf("48") }
    var watermarkRotation by rememberSaveable { mutableStateOf(45f) }
    var watermarkTile by rememberSaveable { mutableStateOf(true) }
    var rasterStyle by rememberSaveable { mutableStateOf("GRAYSCALE") }
    var rasterDpi by rememberSaveable { mutableStateOf("150") }
    var splitMode by rememberSaveable { mutableStateOf("EVERY_N") }
    var splitPages by rememberSaveable { mutableStateOf("5") }
    var splitRanges by rememberSaveable { mutableStateOf("1-3;4-8;9") }
    var imageFormat by rememberSaveable { mutableStateOf("PNG") }
    var imageDpi by rememberSaveable { mutableStateOf("150") }
    var extractMinWidth by rememberSaveable { mutableStateOf("128") }
    var annotationScope by rememberSaveable { mutableStateOf("ALL") }
    var annotationPage by rememberSaveable { mutableStateOf("1") }
    var annotationX by rememberSaveable { mutableStateOf("0.5") }
    var annotationY by rememberSaveable { mutableStateOf("0.5") }
    var annotationText by rememberSaveable { mutableStateOf("") }
    var signerName by rememberSaveable { mutableStateOf("") }
    var signerReason by rememberSaveable { mutableStateOf("文件完整性确认") }
    var signerLocation by rememberSaveable { mutableStateOf("") }
    var signerPage by rememberSaveable { mutableStateOf("1") }
    var pdfPassword by rememberSaveable { mutableStateOf("") }
    var ownerPassword by rememberSaveable { mutableStateOf("") }
    var userPassword by rememberSaveable { mutableStateOf("") }
    var allowPrint by rememberSaveable { mutableStateOf(true) }
    var allowCopy by rememberSaveable { mutableStateOf(true) }
    var allowModify by rememberSaveable { mutableStateOf(false) }
    var metaInfo by remember { mutableStateOf<PdfToolbox.DocumentInfo?>(null) }
    var metaTitle by rememberSaveable { mutableStateOf("") }
    var metaAuthor by rememberSaveable { mutableStateOf("") }
    var metaSubject by rememberSaveable { mutableStateOf("") }
    var metaKeywords by rememberSaveable { mutableStateOf("") }
    var infoLoading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun switchMode(item: PdfMode) {
        if (busy || mode == item) return
        val wasImageMode = mode == PdfMode.IMAGES_TO_PDF
        val targetImageMode = item == PdfMode.IMAGES_TO_PDF
        if (wasImageMode != targetImageMode) {
            inputs = emptyList()
        } else if (item != PdfMode.MERGE && inputs.size > 1) {
            inputs = inputs.take(1)
        }
        modeName = item.name
        output = null
        message = null
        isError = false
        pdfPassword = ""
        metaInfo = null
    }

    fun defaultFileName(): String {
        val stamp = System.currentTimeMillis()
        val prefix = when (mode) {
            PdfMode.MERGE -> "清风_合并"
            PdfMode.SPLIT_ZIP -> "清风_拆分"
            PdfMode.EXTRACT -> "清风_页面"
            PdfMode.REARRANGE -> "清风_页序"
            PdfMode.ROTATE -> "清风_旋转"
            PdfMode.CROP -> "清风_裁剪"
            PdfMode.IMAGES_TO_PDF -> "清风_图片转PDF"
            PdfMode.PDF_TO_IMAGES -> "清风_PDF转图片"
            PdfMode.EXTRACT_TEXT -> "清风_提取文字"
            PdfMode.EXTRACT_IMAGES -> "清风_提取图片"
            PdfMode.PAGE_NUMBERS -> "清风_页码"
            PdfMode.WATERMARK -> "清风_水印"
            PdfMode.RASTER -> "清风_重绘"
            PdfMode.REMOVE_ANNOTATIONS -> "清风_清批注"
            PdfMode.ANNOTATE -> "清风_加批注"
            PdfMode.SIGN -> "清风_已签名"
            PdfMode.METADATA -> "清风_信息"
            PdfMode.ENCRYPT -> "清风_加密"
            PdfMode.UNLOCK -> "清风_解密"
        }
        val extension = when (mode.outputKind) {
            PdfOutputKind.ZIP -> "zip"
            PdfOutputKind.TXT -> "txt"
            PdfOutputKind.PDF -> "pdf"
        }
        return "${prefix}_$stamp.$extension"
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { persistRead(context, it) }
            inputs = if (mode == PdfMode.MERGE) uris else listOf(uris.first())
            message = if (mode != PdfMode.MERGE && uris.size > 1) "当前操作只使用第一个 PDF" else null
            isError = false
            metaInfo = null
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { persistRead(context, it) }
            inputs = uris
            message = if (uris.size > 1) "已选择 ${uris.size} 张图片，按列表顺序合成" else null
            isError = false
        }
    }
    fun acceptOutput(uri: Uri?) {
        if (uri != null) {
            persistWrite(context, uri)
            output = uri
            message = null
            isError = false
        }
    }
    val pdfOutputPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { acceptOutput(it) }
    val zipOutputPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { acceptOutput(it) }
    val textOutputPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { acceptOutput(it) }

    fun readDocumentInfo() {
        if (inputs.isEmpty() || infoLoading || busy) return
        infoLoading = true
        message = null
        scope.launch {
            val result = runCatching {
                PdfToolbox.readMetadata(context.contentResolver, inputs.first(), pdfPassword)
            }
            infoLoading = false
            result.onSuccess { info ->
                metaInfo = info
                metaTitle = info.title
                metaAuthor = info.author
                metaSubject = info.subject
                metaKeywords = info.keywords
                message = "已读取文档信息"
                isError = false
            }.onFailure {
                message = "读取失败：${it.message ?: "未知错误"}"
                isError = true
            }
        }
    }

    fun start() {
        if (busy) return
        if (inputs.isEmpty()) {
            message = if (isImageMode) "先选择图片" else "先选择输入 PDF"
            isError = true
            return
        }
        if (mode == PdfMode.MERGE && inputs.size < 2) {
            message = "合并至少需要 2 个 PDF"
            isError = true
            return
        }
        val target = output
        if (target == null) {
            message = "先选择输出文件"
            isError = true
            return
        }
        if (inputs.any { it == target }) {
            message = "输出文件不能和输入相同，请换一个文件名"
            isError = true
            return
        }
        busy = true
        message = "处理中…"
        isError = false
        scope.launch {
            val result = runCatching {
                context.contentResolver.openOutputStream(target, "w")?.use { stream ->
                    when (mode) {
                        PdfMode.MERGE -> PdfToolbox.merge(context.contentResolver, inputs, stream)
                        PdfMode.SPLIT_ZIP -> PdfToolbox.splitToZip(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            splitMode,
                            splitPages.toIntOrNull() ?: error("每份页数格式无效"),
                            splitRanges,
                            pdfPassword,
                        )
                        PdfMode.EXTRACT -> PdfToolbox.extract(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            pageRange,
                            keepSelected,
                            pdfPassword,
                        )
                        PdfMode.REARRANGE -> PdfToolbox.rearrange(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            orderText,
                            pdfPassword,
                        )
                        PdfMode.ROTATE -> PdfToolbox.rotate(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            pageRange,
                            degrees,
                            pdfPassword,
                        )
                        PdfMode.CROP -> PdfToolbox.crop(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            cropTop.toFloatOrNull() ?: error("上边距格式无效"),
                            cropBottom.toFloatOrNull() ?: error("下边距格式无效"),
                            cropLeft.toFloatOrNull() ?: error("左边距格式无效"),
                            cropRight.toFloatOrNull() ?: error("右边距格式无效"),
                            pdfPassword,
                        )
                        PdfMode.IMAGES_TO_PDF -> PdfToolbox.imagesToPdf(
                            context.contentResolver,
                            inputs,
                            stream,
                            paperName,
                            fitName,
                        )
                        PdfMode.PDF_TO_IMAGES -> PdfToolbox.pdfToImages(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            imageFormat,
                            imageDpi.toIntOrNull() ?: error("导出 DPI 格式无效"),
                            92,
                            pageRange,
                            pdfPassword,
                        )
                        PdfMode.EXTRACT_TEXT -> PdfToolbox.extractText(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            pageRange,
                            pdfPassword,
                        )
                        PdfMode.EXTRACT_IMAGES -> PdfToolbox.extractImages(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            extractMinWidth.toIntOrNull() ?: error("最小宽度格式无效"),
                            pdfPassword,
                        )
                        PdfMode.PAGE_NUMBERS -> PdfToolbox.addPageNumbers(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            pageRange,
                            pageNumberPosition,
                            pageNumberStart.toIntOrNull() ?: error("起始页码格式无效"),
                            pageNumberSize.toFloatOrNull() ?: error("页码字号格式无效"),
                            pageNumberFormat,
                            pdfPassword,
                        )
                        PdfMode.WATERMARK -> PdfToolbox.addWatermark(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            watermarkText,
                            watermarkOpacity,
                            watermarkSize.toFloatOrNull() ?: error("水印字号格式无效"),
                            watermarkRotation,
                            watermarkTile,
                            pageRange,
                            pdfPassword,
                        )
                        PdfMode.RASTER -> PdfToolbox.rasterize(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            rasterStyle,
                            rasterDpi.toIntOrNull() ?: error("重绘 DPI 格式无效"),
                            0.78f,
                            pdfPassword,
                        )
                        PdfMode.REMOVE_ANNOTATIONS -> PdfToolbox.removeAnnotations(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            annotationScope,
                            pdfPassword,
                        )
                        PdfMode.ANNOTATE -> PdfToolbox.addTextAnnotation(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            annotationPage.toIntOrNull() ?: error("批注页码格式无效"),
                            annotationX.toFloatOrNull() ?: error("批注横向位置格式无效"),
                            annotationY.toFloatOrNull() ?: error("批注纵向位置格式无效"),
                            annotationText,
                            pdfPassword,
                        )
                        PdfMode.SIGN -> PdfToolbox.signDocument(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            signerName,
                            signerReason,
                            signerLocation,
                            signerPage.toIntOrNull() ?: error("签名页码格式无效"),
                            pdfPassword,
                        )
                        PdfMode.METADATA -> PdfToolbox.updateMetadata(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            metaTitle,
                            metaAuthor,
                            metaSubject,
                            metaKeywords,
                            pdfPassword,
                        )
                        PdfMode.ENCRYPT -> PdfToolbox.encrypt(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            ownerPassword,
                            userPassword,
                            allowPrint,
                            allowCopy,
                            allowModify,
                        )
                        PdfMode.UNLOCK -> PdfToolbox.unlock(
                            context.contentResolver,
                            inputs.first(),
                            stream,
                            pdfPassword,
                        )
                    }
                } ?: error("无法写入输出文件")
            }
            busy = false
            result.onSuccess {
                message = if (it.files > 0) {
                    "完成：${it.files} 个文件，${formatBytes(it.bytes)}"
                } else {
                    "完成：${it.pageCount} 页，${formatBytes(it.bytes)}"
                }
                isError = false
            }.onFailure {
                message = "失败：${it.message ?: "未知错误"}"
                isError = true
            }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "PDF 工具箱",
                subtitle = "整理 · 转换 · 标注 · 优化 · 安全"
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
                    title = "把 PDF 当成可编辑的页面集合",
                    subtitle = "合并、重排、裁剪、页码、水印、图片互转、拆分打包、整页重绘与密码处理，全部在本机完成。",
                    icon = Icons.Default.PictureAsPdf,
                    eyebrow = "文件工具 · 19 种操作",
                )
            }
            item {
                QfCapabilityPanel(
                    listOf("合并 / 拆分 / 提取", "裁剪 / 旋转 / 重排", "图片转 PDF / PDF 转图片", "页码 / 水印", "提取内嵌图", "重绘 / 加解密"),
                    status = "纯本地处理 · SAF 输出",
                )
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QfSectionHeader("选择工具", "按功能分组整理")
                        pdfModeGroups.forEach { (title, modes) ->
                            PdfModeRow(
                                title = title,
                                modes = modes,
                                selected = mode,
                                enabled = !busy,
                                onSelect = { switchMode(it) },
                            )
                        }
                        Text(
                            mode.hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (isImageMode) "输入图片" else "输入 PDF",
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                when {
                                    inputs.isEmpty() -> "未选择"
                                    isImageMode || mode == PdfMode.MERGE -> "${inputs.size} 个"
                                    else -> "1 个"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    if (isImageMode) {
                                        imagePicker.launch(arrayOf("image/*"))
                                    } else {
                                        pdfPicker.launch(arrayOf("application/pdf"))
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    when {
                                        isImageMode -> "选择图片"
                                        mode == PdfMode.MERGE -> "选择多个 PDF"
                                        else -> "选择 PDF"
                                    }
                                )
                            }
                            if (inputs.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { inputs = emptyList(); output = null; message = null; metaInfo = null },
                                    enabled = !busy,
                                ) { Text("清空") }
                            }
                        }
                        if (inputs.isNotEmpty()) {
                            inputs.forEachIndexed { index, uri ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        if (isImageMode) Icons.Default.Image else Icons.Default.PictureAsPdf,
                                        null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            displayName(context, uri),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        fileSize(context, uri)?.let {
                                            Text(
                                                formatBytes(it),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (isImageMode || mode == PdfMode.MERGE) {
                                        IconButton(
                                            onClick = {
                                                if (index > 0) inputs = inputs.toMutableList().also { it.add(index - 1, it.removeAt(index)) }
                                            },
                                            enabled = !busy && index > 0,
                                        ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "上移") }
                                        IconButton(
                                            onClick = {
                                                if (index < inputs.lastIndex) inputs = inputs.toMutableList().also { it.add(index + 1, it.removeAt(index)) }
                                            },
                                            enabled = !busy && index < inputs.lastIndex,
                                        ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "下移") }
                                    }
                                    IconButton(
                                        onClick = { inputs = inputs.filterIndexed { i, _ -> i != index } },
                                        enabled = !busy,
                                    ) { Icon(Icons.Default.DeleteOutline, contentDescription = "移除") }
                                }
                            }
                        }
                        if (!isImageMode && mode != PdfMode.MERGE && inputs.size == 1) {
                            Text(
                                "当前操作只使用这一个 PDF；要换文件请重新选择。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QfSectionHeader("处理设置", "页码从 1 开始")
                        when (mode) {
                            PdfMode.MERGE -> Text(
                                "列表顺序就是合并顺序。加密 PDF 需要先解除密码再合并。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            PdfMode.SPLIT_ZIP -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MochiChip(
                                        label = "按每份页数",
                                        selected = splitMode == "EVERY_N",
                                        onClick = { splitMode = "EVERY_N" },
                                        enabled = !busy,
                                    )
                                    MochiChip(
                                        label = "按自定义范围",
                                        selected = splitMode == "RANGES",
                                        onClick = { splitMode = "RANGES" },
                                        enabled = !busy,
                                    )
                                }
                                if (splitMode == "EVERY_N") {
                                    MochiTextField(
                                        value = splitPages,
                                        onValueChange = { splitPages = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = "每份页数",
                                        enabled = !busy,
                                        singleLine = true,
                                        supportingText = "例如 5 表示每 5 页一份，最后一份可以不足 5 页",
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    )
                                } else {
                                    MochiTextField(
                                        value = splitRanges,
                                        onValueChange = { splitRanges = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = "每份页码",
                                        enabled = !busy,
                                        singleLine = false,
                                        supportingText = "用分号隔开，例如 1-3; 4-8; 9",
                                    )
                                }
                                Text(
                                    "拆分结果打包为一个 ZIP，内部文件名为 part_01.pdf、part_02.pdf；不会一次弹出多个保存框。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.EXTRACT -> {
                                MochiTextField(
                                    value = pageRange,
                                    onValueChange = { pageRange = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "例如 1-3,5,8-",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MochiChip(
                                        label = "保留选中页",
                                        selected = keepSelected,
                                        onClick = { keepSelected = true },
                                        enabled = !busy,
                                    )
                                    MochiChip(
                                        label = "删除选中页",
                                        selected = !keepSelected,
                                        onClick = { keepSelected = false },
                                        enabled = !busy,
                                    )
                                }
                                Text(
                                    "重复页码会去重；删除全部页面会被拒绝。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.REARRANGE -> {
                                MochiTextField(
                                    value = orderText,
                                    onValueChange = { orderText = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "例如 3,1,2,4-",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                Text(
                                    "按输入顺序重建页面；未列出的页面会被丢弃。先用“提取”保留需要的页面，再重排。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.ROTATE -> {
                                MochiTextField(
                                    value = pageRange,
                                    onValueChange = { pageRange = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "默认 1- 表示全部页面",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(90, 180, 270).forEach { value ->
                                        MochiChip(
                                            label = "$value°",
                                            selected = degrees == value,
                                            onClick = { degrees = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                            }
                            PdfMode.CROP -> {
                                Text(
                                    "按毫米裁掉四边；只改页面的可见区域，不会删除原内容。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    MochiTextField(
                                        value = cropTop,
                                        onValueChange = { cropTop = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "上 mm",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                    MochiTextField(
                                        value = cropBottom,
                                        onValueChange = { cropBottom = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "下 mm",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    MochiTextField(
                                        value = cropLeft,
                                        onValueChange = { cropLeft = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "左 mm",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                    MochiTextField(
                                        value = cropRight,
                                        onValueChange = { cropRight = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "右 mm",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                }
                            }
                            PdfMode.IMAGES_TO_PDF -> {
                                Text("纸张", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("A4" to "A4", "LETTER" to "Letter", "ORIGINAL" to "原图比例").forEach { (value, label) ->
                                        MochiChip(
                                            label = label,
                                            selected = paperName == value,
                                            onClick = { paperName = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                                Text("图片摆放", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("FIT" to "适应页面", "COVER" to "铺满裁切", "STRETCH" to "拉伸铺满").forEach { (value, label) ->
                                        MochiChip(
                                            label = label,
                                            selected = fitName == value,
                                            onClick = { fitName = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                                Text(
                                    "列表顺序就是页面顺序；可上移/下移。单张长边会压到 2800 px 以内，避免大图占满内存。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.PDF_TO_IMAGES -> {
                                Text("图片格式", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("PNG" to "PNG", "JPEG" to "JPEG", "WEBP" to "WebP").forEach { (value, label) ->
                                        MochiChip(
                                            label = label,
                                            selected = imageFormat == value,
                                            onClick = { imageFormat = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                                Text("渲染精度", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("120" to "120 DPI", "150" to "150 DPI", "200" to "200 DPI").forEach { (value, label) ->
                                        MochiChip(
                                            label = label,
                                            selected = imageDpi == value,
                                            onClick = { imageDpi = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                                MochiTextField(
                                    value = pageRange,
                                    onValueChange = { pageRange = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "导出范围",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                Text(
                                    "每页导出为 page_001、page_002…，全部打包进 ZIP。JPEG/WebP 质量 92；输出不写相册。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.EXTRACT_TEXT -> {
                                MochiTextField(
                                    value = pageRange,
                                    onValueChange = { pageRange = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "默认 1- 表示全部页面",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                Text(
                                    "导出 UTF-8 编码的 TXT，每页带页码分隔；扫描件若没有文字层，需要先做 OCR。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.EXTRACT_IMAGES -> {
                                Text("最小宽度", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("64" to "64 px", "128" to "128 px", "256" to "256 px").forEach { (value, label) ->
                                        MochiChip(
                                            label = label,
                                            selected = extractMinWidth == value,
                                            onClick = { extractMinWidth = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                                Text(
                                    "只提取页面资源里的位图，按原尺寸导出 PNG/JPEG 并打包 ZIP；图标、线条和矢量图形不会出现。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.PAGE_NUMBERS -> {
                                MochiTextField(
                                    value = pageNumberFormat,
                                    onValueChange = { pageNumberFormat = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "页码格式",
                                    enabled = !busy,
                                    singleLine = true,
                                    supportingText = "{n} 为页码，{total} 为总页数",
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("{n}", "第 {n} 页", "{n} / {total}").forEach { value ->
                                        MochiChip(
                                            label = value,
                                            selected = pageNumberFormat == value,
                                            onClick = { pageNumberFormat = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                                Text("位置", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                listOf(
                                    listOf("TOP_LEFT", "TOP_CENTER", "TOP_RIGHT"),
                                    listOf("BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"),
                                ).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { value ->
                                            MochiChip(
                                                label = positionLabel(value),
                                                selected = pageNumberPosition == value,
                                                onClick = { pageNumberPosition = value },
                                                enabled = !busy,
                                            )
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    MochiTextField(
                                        value = pageNumberStart,
                                        onValueChange = { pageNumberStart = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "起始页码",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    )
                                    MochiTextField(
                                        value = pageNumberSize,
                                        onValueChange = { pageNumberSize = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "字号 pt",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                }
                                MochiTextField(
                                    value = pageRange,
                                    onValueChange = { pageRange = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "添加范围",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                            }
                            PdfMode.WATERMARK -> {
                                MochiTextField(
                                    value = watermarkText,
                                    onValueChange = { watermarkText = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "水印文字",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("不透明度", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                                    Text("${(watermarkOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                QfSlider(
                                    value = watermarkOpacity,
                                    onValueChange = { watermarkOpacity = it },
                                    valueRange = 0.05f..0.6f,
                                    enabled = !busy,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    MochiTextField(
                                        value = watermarkSize,
                                        onValueChange = { watermarkSize = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "字号 pt",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                    listOf(0f to "水平", 45f to "45°", -45f to "-45°").forEach { (value, label) ->
                                        MochiChip(
                                            label = label,
                                            selected = watermarkRotation == value,
                                            onClick = { watermarkRotation = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("平铺水印", style = MaterialTheme.typography.bodyMedium)
                                        Text("关闭后只在页面中央放一枚", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    QfSwitch(checked = watermarkTile, onCheckedChange = { watermarkTile = it }, enabled = !busy)
                                }
                                MochiTextField(
                                    value = pageRange,
                                    onValueChange = { pageRange = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "添加范围",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                Text(
                                    "文字先栅格化再嵌入，中文不会因缺字体变成方框。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.REMOVE_ANNOTATIONS -> {
                                Text("清除范围", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                listOf(
                                    listOf("ALL" to "全部批注", "LINKS" to "链接"),
                                    listOf("MARKUP" to "注释与标记", "WIDGETS" to "表单控件"),
                                ).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { (value, label) ->
                                            MochiChip(
                                                label = label,
                                                selected = annotationScope == value,
                                                onClick = { annotationScope = value },
                                                enabled = !busy,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "输出新的 PDF，原文件不修改。移除表单控件会同时去掉这些控件的交互；需要保留表单时只选链接或标记。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.ANNOTATE -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    MochiTextField(
                                        value = annotationPage,
                                        onValueChange = { annotationPage = it.filter(Char::isDigit).take(5) },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "页码",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    )
                                    MochiTextField(
                                        value = annotationX,
                                        onValueChange = { annotationX = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "横向 0–1",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                    MochiTextField(
                                        value = annotationY,
                                        onValueChange = { annotationY = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = "纵向 0–1",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                }
                                MochiTextField(
                                    value = annotationText,
                                    onValueChange = { annotationText = it.take(4000) },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "批注内容",
                                    enabled = !busy,
                                    singleLine = false,
                                )
                                Text(
                                    "在指定页的相对位置放一个可点击的文本便签；不会覆盖或改写正文。输出新 PDF，原文件不变。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.SIGN -> {
                                MochiTextField(
                                    value = signerName,
                                    onValueChange = { signerName = it.take(80) },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "例如：张三",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    MochiTextField(
                                        value = signerReason,
                                        onValueChange = { signerReason = it.take(120) },
                                        modifier = Modifier.weight(1.4f),
                                        placeholder = "用途",
                                        enabled = !busy,
                                        singleLine = true,
                                    )
                                    MochiTextField(
                                        value = signerPage,
                                        onValueChange = { signerPage = it.filter(Char::isDigit).take(5) },
                                        modifier = Modifier.weight(0.6f),
                                        placeholder = "页码",
                                        enabled = !busy,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    )
                                }
                                MochiTextField(
                                    value = signerLocation,
                                    onValueChange = { signerLocation = it.take(120) },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "地点（可选）",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                Text(
                                    "使用本次生成的 RSA 自签名证书，在页面左下角写入可见签名域并做 PKCS#7 完整性签名。证书随签名嵌入，适合个人留存与完整性校验；不是 CA 受信证书。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.RASTER -> {
                                Text(
                                    "把每页渲染成图片再重建 PDF。灰度适合黑白打印，展平会把表单/批注/文字压成图片，压缩适合扫描件。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text("重绘方式", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "GRAYSCALE" to "灰度",
                                        "FLATTEN" to "展平",
                                        "COMPRESS" to "压缩",
                                    ).forEach { (value, label) ->
                                        MochiChip(
                                            label = label,
                                            selected = rasterStyle == value,
                                            onClick = { rasterStyle = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                                Text("渲染精度", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("120" to "120 DPI", "150" to "150 DPI", "200" to "200 DPI").forEach { (value, label) ->
                                        MochiChip(
                                            label = label,
                                            selected = rasterDpi == value,
                                            onClick = { rasterDpi = value },
                                            enabled = !busy,
                                        )
                                    }
                                }
                                Text(
                                    "重绘后文字不能再选中与搜索；压缩用 JPEG 质量 78%，展平用无损。纯文字 PDF 体积可能变大。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.METADATA -> {
                                Button(
                                    onClick = { readDocumentInfo() },
                                    enabled = !busy && !infoLoading && inputs.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (infoLoading) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("读取中…")
                                    } else {
                                        Icon(Icons.Default.Info, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("读取文档信息")
                                    }
                                }
                                metaInfo?.let { info ->
                                    Text(
                                        "${info.pages} 页 · ${formatBytes(info.bytes)} · ${if (info.encrypted) "已加密" else "未加密"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        "创建：${info.created.ifBlank { "未知" }}　修改：${info.modified.ifBlank { "未知" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        "生成器：${info.producer.ifBlank { "未知" }}　创建者：${info.creator.ifBlank { "未知" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                MochiTextField(
                                    value = metaTitle,
                                    onValueChange = { metaTitle = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "标题",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                MochiTextField(
                                    value = metaAuthor,
                                    onValueChange = { metaAuthor = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "作者",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                MochiTextField(
                                    value = metaSubject,
                                    onValueChange = { metaSubject = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "主题",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                                MochiTextField(
                                    value = metaKeywords,
                                    onValueChange = { metaKeywords = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "关键词",
                                    enabled = !busy,
                                    singleLine = true,
                                )
                            }
                            PdfMode.ENCRYPT -> {
                                MochiTextField(
                                    value = ownerPassword,
                                    onValueChange = { ownerPassword = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "权限密码（必填，至少 4 位）",
                                    enabled = !busy,
                                    singleLine = true,
                                    secure = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                )
                                MochiTextField(
                                    value = userPassword,
                                    onValueChange = { userPassword = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = "打开密码（可留空）",
                                    enabled = !busy,
                                    singleLine = true,
                                    secure = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                )
                                Text("使用权限", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("允许打印", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    QfSwitch(checked = allowPrint, onCheckedChange = { allowPrint = it }, enabled = !busy)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("允许复制文字与图片", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    QfSwitch(checked = allowCopy, onCheckedChange = { allowCopy = it }, enabled = !busy)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("允许修改内容", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    QfSwitch(checked = allowModify, onCheckedChange = { allowModify = it }, enabled = !busy)
                                }
                                Text(
                                    "128 位标准加密。权限密码用于限制修改；打开密码为空时，打开文件不要求输入密码。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PdfMode.UNLOCK -> {
                                Text(
                                    "输入原 PDF 的打开密码，保存一份没有密码与权限限制的副本。输出文件不要覆盖原文件。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (mode != PdfMode.MERGE && mode != PdfMode.IMAGES_TO_PDF && mode != PdfMode.ENCRYPT) {
                            MochiTextField(
                                value = pdfPassword,
                                onValueChange = { pdfPassword = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = if (mode == PdfMode.UNLOCK) "原 PDF 打开密码" else "PDF 打开密码（未加密留空）",
                                enabled = !busy,
                                singleLine = true,
                                secure = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            )
                        }
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QfSectionHeader(
                            "输出位置",
                            when (mode.outputKind) {
                                PdfOutputKind.ZIP -> "导出结果会打包成 ZIP"
                                PdfOutputKind.TXT -> "导出为可复制、可搜索的 TXT"
                                PdfOutputKind.PDF -> "不会覆盖原文件"
                            },
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val name = defaultFileName()
                                    when (mode.outputKind) {
                                        PdfOutputKind.ZIP -> zipOutputPicker.launch(name)
                                        PdfOutputKind.TXT -> textOutputPicker.launch(name)
                                        PdfOutputKind.PDF -> pdfOutputPicker.launch(name)
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    if (output == null) {
                                        when (mode.outputKind) {
                                            PdfOutputKind.ZIP -> "选择输出 ZIP"
                                            PdfOutputKind.TXT -> "选择输出 TXT"
                                            PdfOutputKind.PDF -> "选择输出 PDF"
                                        }
                                    } else {
                                        "更换输出文件"
                                    }
                                )
                            }
                            output?.let {
                                Text(
                                    displayName(context, it),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        if (output == null) {
                            Text(
                                "先选择输出文件名，再开始处理。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(onClick = { start() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("处理中…")
                            } else {
                                Icon(mode.icon, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(mode.action)
                            }
                        }
                        message?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    "提示：处理大文件时请保持页面打开；加密 PDF 先输入密码。页码、水印和整页重绘输出新的 PDF 副本；PDF 转图片、拆分打包、提取图片输出 ZIP。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
