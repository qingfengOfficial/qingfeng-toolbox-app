package com.toolbox.allinone.filetools

import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.QfWavyLoadingProgress
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.toolbox.allinone.ui.theme.QfLinearProgressIndicator as LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfCapabilityPanel
import com.toolbox.allinone.ui.theme.QfSectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.toolbox.allinone.ui.theme.QfSwitch
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField




private enum class ImageMode(
    val label: String,
    val hint: String,
    val icon: ImageVector,
) {
    CROP("裁剪", "按比例选取中心区域，可左右/上下微调", Icons.Default.Crop),
    ROTATE("旋转", "90° 步进旋转，可水平镜像", Icons.Default.RotateRight),
    RESIZE("缩放", "按百分比缩放，保持宽高比", Icons.Default.AspectRatio),
    COMPRESS("压缩", "选择输出格式与质量，减少文件体积", Icons.Default.Tune),
    COLLAGE("拼图", "最多 4 张，横向、纵向或网格排列", Icons.Default.GridView),
    LONG_IMAGE("长图拼接", "最多 8 张，按同一宽度或高度连续拼接", Icons.Default.AspectRatio),
    WATERMARK("文字水印", "九宫格位置、透明度、字号、旋转与平铺", Icons.Default.Tune),
    FILTER("滤镜", "GPU 滤镜预览与输出，原图不动", Icons.Default.AutoAwesome),
    OCR("OCR 取字", "离线识别中英文，结果可复制", Icons.Default.TextFields),
    EXIF("EXIF 编辑", "写入拍摄时间、厂商、型号、GPS 等字段", Icons.Default.Edit),
    INFO("图片信息", "查看尺寸、文件大小、EXIF 与扩展元数据", Icons.Default.PhotoLibrary),
}

private data class CropPreset(
    val label: String,
    val aspectWidth: Int,
    val aspectHeight: Int,
    val targetWidth: Int? = null,
    val targetHeight: Int? = null,
)

private val cropPresets = listOf(
    CropPreset("不裁剪", 0, 0),
    CropPreset("1:1", 1, 1),
    CropPreset("4:3", 4, 3),
    CropPreset("3:4", 3, 4),
    CropPreset("16:9", 16, 9),
    CropPreset("小一寸", 260, 378, 260, 378),
    CropPreset("一寸", 295, 413, 295, 413),
    CropPreset("大一寸", 390, 567, 390, 567),
    CropPreset("小二寸", 413, 531, 413, 531),
    CropPreset("二寸", 413, 579, 413, 579),
    CropPreset("大二寸", 413, 626, 413, 626),
    CropPreset("护照", 390, 567, 390, 567),
    CropPreset("签证", 354, 472, 354, 472),
)

private fun cropSpec(preset: CropPreset, offsetX: Float, offsetY: Float): ImageToolbox.CropSpec? {
    if (preset.aspectWidth <= 0 || preset.aspectHeight <= 0) return null
    return ImageToolbox.CropSpec(
        aspectWidth = preset.aspectWidth,
        aspectHeight = preset.aspectHeight,
        targetWidth = preset.targetWidth,
        targetHeight = preset.targetHeight,
        offsetX = offsetX,
        offsetY = offsetY,
    )
}

private fun suggestedName(mode: ImageMode, format: ImageToolbox.Format): String {
    val prefix = when (mode) {
        ImageMode.CROP -> "crop"
        ImageMode.ROTATE -> "rotate"
        ImageMode.RESIZE -> "resize"
        ImageMode.COMPRESS -> "compress"
        ImageMode.COLLAGE -> "collage"
        ImageMode.LONG_IMAGE -> "long"
        ImageMode.WATERMARK -> "watermark"
        ImageMode.FILTER -> "filter"
        ImageMode.OCR -> "ocr"
        ImageMode.EXIF -> "exif"
        ImageMode.INFO -> "info"
    }
    return "qingfeng-$prefix-${System.currentTimeMillis()}.${format.extension}"
}

private fun sizeText(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    bytes < 1024L * 1024L * 1024L -> String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(java.util.Locale.getDefault(), "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageToolboxScreen(navController: NavController) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var modeName by rememberSaveable { mutableStateOf(ImageMode.CROP.name) }
    val mode = remember(modeName) {
        ImageMode.values().firstOrNull { it.name == modeName } ?: ImageMode.CROP
    }
    var images by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var meta by remember { mutableStateOf<ImageToolbox.Meta?>(null) }
    var metaLoading by remember { mutableStateOf(false) }
    var formatName by rememberSaveable { mutableStateOf(ImageToolbox.Format.JPEG.name) }
    val format = remember(formatName) {
        ImageToolbox.Format.values().firstOrNull { it.name == formatName } ?: ImageToolbox.Format.JPEG
    }
    var quality by rememberSaveable { mutableFloatStateOf(90f) }
    var rotation by rememberSaveable { mutableIntStateOf(0) }
    var flipHorizontal by rememberSaveable { mutableStateOf(false) }
    var cropPresetIndex by rememberSaveable { mutableIntStateOf(0) }
    // 证件照默认开人脸对齐；切到普通比例时自动关闭，避免误裁。
    var faceAlign by rememberSaveable { mutableStateOf(true) }
    var idPhotoSheet by rememberSaveable { mutableStateOf(false) }
    var cropOffsetX by rememberSaveable { mutableFloatStateOf(0f) }
    var cropOffsetY by rememberSaveable { mutableFloatStateOf(0f) }
    var resizePercent by rememberSaveable { mutableFloatStateOf(80f) }
    var collageLayoutName by rememberSaveable { mutableStateOf(ImageToolbox.Layout.GRID.name) }
    val collageLayout = remember(collageLayoutName) {
        ImageToolbox.Layout.values().firstOrNull { it.name == collageLayoutName } ?: ImageToolbox.Layout.GRID
    }
    var collageGapDp by rememberSaveable { mutableFloatStateOf(12f) }
    var longLayoutName by rememberSaveable { mutableStateOf(ImageToolbox.LongLayout.VERTICAL.name) }
    var longGapDp by rememberSaveable { mutableFloatStateOf(8f) }
    var watermarkText by rememberSaveable { mutableStateOf("清风工具箱") }
    var watermarkPosition by rememberSaveable { mutableStateOf("BOTTOM_RIGHT") }
    var watermarkOpacity by rememberSaveable { mutableFloatStateOf(55f) }
    var watermarkSize by rememberSaveable { mutableFloatStateOf(4f) }
    var watermarkRotation by rememberSaveable { mutableFloatStateOf(0f) }
    var watermarkTile by rememberSaveable { mutableStateOf(false) }
    var watermarkColorName by rememberSaveable { mutableStateOf("WHITE") }
    var filterName by rememberSaveable { mutableStateOf(ImageFilterEngine.Preset.ORIGINAL.name) }
    val filterPreset = remember(filterName) {
        ImageFilterEngine.Preset.values().firstOrNull { it.name == filterName }
            ?: ImageFilterEngine.Preset.ORIGINAL
    }
    var ocrLanguageName by rememberSaveable { mutableStateOf(ImageOcrEngine.Language.CHINESE_ENGLISH.name) }
    val ocrLanguage = remember(ocrLanguageName) {
        ImageOcrEngine.Language.values().firstOrNull { it.name == ocrLanguageName }
            ?: ImageOcrEngine.Language.CHINESE_ENGLISH
    }
    var ocrText by remember { mutableStateOf("") }
    var ocrConfidence by remember { mutableIntStateOf(0) }
    var ocrBusy by remember { mutableStateOf(false) }
    var exifDate by rememberSaveable { mutableStateOf("") }
    var exifMake by rememberSaveable { mutableStateOf("") }
    var exifModel by rememberSaveable { mutableStateOf("") }
    var exifSoftware by rememberSaveable { mutableStateOf("清风工具箱") }
    var exifDescription by rememberSaveable { mutableStateOf("") }
    var exifLatitude by rememberSaveable { mutableStateOf("") }
    var exifLongitude by rememberSaveable { mutableStateOf("") }
    var exifPrefilled by rememberSaveable { mutableStateOf(false) }
    var details by remember { mutableStateOf<ImageToolbox.Details?>(null) }
    var detailsLoading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val selectedPreset = cropPresets.getOrElse(cropPresetIndex.coerceIn(0, cropPresets.lastIndex)) { cropPresets[0] }

    fun optionsNow(): ImageToolbox.Options {
        val currentMode = ImageMode.values().firstOrNull { it.name == modeName } ?: ImageMode.CROP
        val currentPreset = cropPresets.getOrElse(cropPresetIndex.coerceIn(0, cropPresets.lastIndex)) { cropPresets[0] }
        val currentFormat = ImageToolbox.Format.values().firstOrNull { it.name == formatName } ?: ImageToolbox.Format.JPEG
        val currentLayout = ImageToolbox.Layout.values().firstOrNull { it.name == collageLayoutName } ?: ImageToolbox.Layout.GRID
        val currentGapPx = with(density) { collageGapDp.dp.roundToPx() }
        val currentLongGapPx = with(density) { longGapDp.dp.roundToPx() }
        val currentLongLayout = ImageToolbox.LongLayout.values().firstOrNull { it.name == longLayoutName }
            ?: ImageToolbox.LongLayout.VERTICAL
        val currentWatermarkColor = when (watermarkColorName) {
            "BLACK" -> 0xFF000000.toInt()
            "RED" -> 0xFFC62828.toInt()
            else -> 0xFFFFFFFF.toInt()
        }
        val currentExif = if (currentMode == ImageMode.EXIF) {
            ImageToolbox.ExifSpec(
                dateTimeOriginal = exifDate.trim(),
                make = exifMake.trim(),
                model = exifModel.trim(),
                software = exifSoftware.trim(),
                description = exifDescription.trim(),
                latitude = exifLatitude.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull(),
                longitude = exifLongitude.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull(),
            )
        } else null
        return ImageToolbox.Options(
            crop = if (currentMode == ImageMode.CROP) {
                cropSpec(currentPreset, cropOffsetX, cropOffsetY)?.copy(
                    faceAlign = faceAlign && currentPreset.targetWidth != null
                )
            } else null,
            idPhotoSheet = if (currentMode == ImageMode.CROP && currentPreset.targetWidth != null && idPhotoSheet) {
                ImageToolbox.IdPhotoSheetSpec()
            } else null,
            rotation = if (currentMode == ImageMode.ROTATE) rotation else 0,
            flipHorizontal = currentMode == ImageMode.ROTATE && flipHorizontal,
            resizePercent = if (currentMode == ImageMode.RESIZE) resizePercent.roundToInt() else null,
            collage = if (currentMode == ImageMode.COLLAGE) ImageToolbox.CollageSpec(currentLayout, currentGapPx) else null,
            longImage = if (currentMode == ImageMode.LONG_IMAGE) {
                ImageToolbox.LongImageSpec(currentLongLayout, currentLongGapPx, 0xFFFFFFFF.toInt())
            } else null,
            watermark = if (currentMode == ImageMode.WATERMARK) {
                ImageToolbox.WatermarkSpec(
                    text = watermarkText.trim(),
                    position = watermarkPosition,
                    opacity = (watermarkOpacity / 100f).coerceIn(0.05f, 1f),
                    sizePercent = watermarkSize,
                    rotation = watermarkRotation,
                    tile = watermarkTile,
                    color = currentWatermarkColor,
                )
            } else null,
            exif = currentExif,
            format = if (currentMode == ImageMode.EXIF) ImageToolbox.Format.JPEG else currentFormat,
            quality = quality.roundToInt(),
        )
    }
    val options = optionsNow()
    val planned = ImageToolbox.plannedSize(images.size, meta, options)

    fun validateExifInput() {
        if (mode != ImageMode.EXIF) return
        val date = exifDate.trim()
        if (date.isNotEmpty()) {
            require(Regex("""\d{4}:\d{2}:\d{2} \d{2}:\d{2}:\d{2}""").matches(date)) {
                "拍摄时间格式应为 yyyy:MM:dd HH:mm:ss"
            }
        }
        val latText = exifLatitude.trim()
        val lonText = exifLongitude.trim()
        require(latText.isNotEmpty() == lonText.isNotEmpty()) { "GPS 经纬度必须同时填写" }
        if (latText.isNotEmpty()) {
            val lat = latText.toDoubleOrNull() ?: error("GPS 纬度必须是数字")
            val lon = lonText.toDoubleOrNull() ?: error("GPS 经度必须是数字")
            require(lat in -90.0..90.0) { "GPS 纬度必须在 -90 到 90 之间" }
            require(lon in -180.0..180.0) { "GPS 经度必须在 -180 到 180 之间" }
        }
    }

    val inputPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        images = if (mode == ImageMode.COLLAGE || mode == ImageMode.LONG_IMAGE) {
            val limit = if (mode == ImageMode.COLLAGE) 4 else 8
            val merged = (images + uris).distinctBy { it.toString() }.take(limit)
            if (images.size + uris.size > limit) {
                status = if (mode == ImageMode.COLLAGE) "拼图最多 4 张，已保留前 4 张" else "长图最多 8 张，已保留前 8 张"
            }
            merged
        } else {
            uris.take(1)
        }
        status = null
    }

    val outputPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/*")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (images.isEmpty()) {
            status = "请先选择图片"
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            busy = true
            status = null
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    validateExifInput()
                    val currentOptions = optionsNow()
                    resolver.openOutputStream(uri, "w")?.use { output ->
                        when (mode) {
                            ImageMode.FILTER -> {
                                val filtered = ImageFilterEngine.process(
                                    context = context,
                                    resolver = resolver,
                                    uri = images.first(),
                                    preset = filterPreset,
                                    format = currentOptions.format,
                                    quality = currentOptions.quality,
                                    output = output,
                                )
                                ImageToolbox.Result(filtered.width, filtered.height, filtered.bytes)
                            }
                            ImageMode.OCR -> error("OCR 模式只输出文字，不保存图片")
                            else -> ImageToolbox.process(
                                resolver = resolver,
                                inputs = images,
                                options = currentOptions,
                                output = output,
                                cacheDir = context.cacheDir,
                            )
                        }
                    } ?: error("无法写入所选文件")
                }
            }
            busy = false
            outcome.onSuccess { result ->
                status = "已保存 ${result.width}×${result.height}，${sizeText(result.bytes)}"
            }.onFailure { failure ->
                status = "处理失败：${failure.message ?: "未知错误"}"
            }
        }
    }

    LaunchedEffect(images.firstOrNull()) {
        val uri = images.firstOrNull()
        exifPrefilled = false
        if (uri == null) {
            meta = null
            return@LaunchedEffect
        }
        metaLoading = true
        runCatching { ImageToolbox.readMeta(resolver, uri) }
            .onSuccess { meta = it }
            .onFailure {
                meta = null
                status = "无法读取图片尺寸：${it.message ?: "未知错误"}"
            }
        metaLoading = false
    }

    LaunchedEffect(modeName) {
        if (mode != ImageMode.COLLAGE && mode != ImageMode.LONG_IMAGE && images.size > 1) {
            images = images.take(1)
        }
    }

    LaunchedEffect(images.firstOrNull(), modeName) {
        val uri = images.firstOrNull()
        if ((mode != ImageMode.INFO && mode != ImageMode.EXIF) || uri == null) {
            details = null
            detailsLoading = false
            return@LaunchedEffect
        }
        detailsLoading = true
        runCatching { ImageToolbox.readDetails(resolver, uri) }
            .onSuccess {
                details = it
                if (mode == ImageMode.EXIF && !exifPrefilled) {
                    exifDate = it.dateTime
                    exifMake = it.make
                    exifModel = it.model
                    exifSoftware = it.software.ifBlank { "清风工具箱" }
                    val gps = it.gps.split(",").map { part -> part.trim() }
                    exifLatitude = gps.getOrNull(0).orEmpty()
                    exifLongitude = gps.getOrNull(1).orEmpty()
                    exifPrefilled = true
                }
            }
            .onFailure {
                details = null
                status = "读取图片信息失败：${it.message ?: "未知错误"}"
            }
        detailsLoading = false
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = { navController.popBackStack() },
                title = "图片工具箱",
                subtitle = "裁剪 · 旋转 · 缩放 · 拼图 · 长图 · 水印"
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                FeatureHero(
                    title = "把图片处理留在本机",
                    subtitle = "裁剪、拼图、长图、水印、滤镜、OCR、EXIF 与扩展元数据都在本机完成；不上传、不覆盖原图。",
                    icon = Icons.Default.PhotoLibrary,
                    eyebrow = "图片工具",
                )
            }
            item {
                QfCapabilityPanel(
                    listOf("按比例裁剪", "证件照人脸对齐", "旋转/镜像", "百分比缩放", "拼图/长图", "文字水印", "GPU 滤镜", "离线 OCR", "EXIF 编辑", "扩展元数据"),
                    status = "纯本地处理",
                )
            }
            item { QfSectionHeader("处理方式", "一次只做一个动作，参数不堆叠") }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ImageMode.values().forEach { item ->
                        MochiChip(
                            label = item.label,
                            selected = mode == item,
                            onClick = { modeName = item.name },
                            leadingIcon = { Icon(item.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                    }
                }
            }
            item { Text(mode.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PhotoLibrary, null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text("输入图片", fontWeight = FontWeight.SemiBold)
                                Text("已选 ${images.size} 张", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(if (metaLoading) "读取中…" else meta?.let { "${it.width}×${it.height}" } ?: "未选择", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (images.isEmpty()) {
                            OutlinedButton(onClick = { inputPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Add, null)
                                Spacer(Modifier.width(4.dp))
                                Text("选择图片")
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(images, key = { _, uri -> uri.toString() }) { index, uri ->
                                    Box(Modifier.size(116.dp)) {
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = "已选图片 ${index + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                        )
                                        Surface(
                                            onClick = { images = images.filterIndexed { i, _ -> i != index } },
                                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(26.dp),
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.58f),
                                        ) {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Close, contentDescription = "移除图片", tint = Color.White, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.Black.copy(alpha = 0.58f),
                                        ) {
                                            Text("${index + 1}", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                                if ((mode == ImageMode.COLLAGE && images.size < 4) || (mode == ImageMode.LONG_IMAGE && images.size < 8)) {
                                    item {
                                        OutlinedButton(
                                            onClick = { inputPicker.launch(arrayOf("image/*")) },
                                            modifier = Modifier.size(116.dp),
                                            contentPadding = PaddingValues(0.dp),
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(Icons.Default.Add, null)
                                                Text("添加", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick = { inputPicker.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f)) {
                                    Text(if (mode == ImageMode.COLLAGE || mode == ImageMode.LONG_IMAGE) "添加图片" else "更换图片")
                                }
                                if (images.isNotEmpty()) {
                                    OutlinedButton(onClick = { images = emptyList() }, modifier = Modifier.weight(1f)) { Text("清空") }
                                }
                            }
                        }
                        Text(
                            when (mode) {
                                ImageMode.COLLAGE -> "拼图最多 4 张，按选择顺序排列；空白区域会用白底补齐。"
                                ImageMode.LONG_IMAGE -> "长图最多 8 张，按选择顺序拼接；所有图片会按同一宽度或高度等比缩放。"
                                ImageMode.INFO -> "图片信息只读取第一张图片；不会修改文件，也不会申请存储权限。"
                                ImageMode.FILTER -> "滤镜只处理第一张图片；输出为新文件，原图不动。"
                                ImageMode.OCR -> "OCR 只处理第一张图片；首次识别会把内置模型解压到应用私有目录，之后可离线使用。"
                                ImageMode.EXIF -> "EXIF 编辑只处理第一张图片；输出 JPEG 副本，原图不改。"
                                else -> "裁剪、旋转、缩放、压缩只处理第一张图片；需要批量处理请用文件工具里的批量任务。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item { QfSectionHeader("参数", "只显示当前模式需要的参数") }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (mode) {
                            ImageMode.CROP -> CropSettings(
                                selected = selectedPreset,
                                onPreset = {
                                    cropPresetIndex = it
                                    faceAlign = cropPresets[it].targetWidth != null
                                },
                                offsetX = cropOffsetX,
                                offsetY = cropOffsetY,
                                onOffsetX = { cropOffsetX = it },
                                onOffsetY = { cropOffsetY = it },
                                faceAlign = faceAlign,
                                onFaceAlign = { faceAlign = it },
                                idPhotoSheet = idPhotoSheet,
                                onIdPhotoSheet = { idPhotoSheet = it },
                            )
                            ImageMode.ROTATE -> RotateSettings(
                                rotation = rotation,
                                onRotation = { rotation = it },
                                flipHorizontal = flipHorizontal,
                                onFlip = { flipHorizontal = it },
                            )
                            ImageMode.RESIZE -> ResizeSettings(
                                percent = resizePercent,
                                onPercent = { resizePercent = it },
                            )
                            ImageMode.COMPRESS -> Text(
                                "压缩效果由下面的输出格式与质量决定。JPEG / WebP 可调质量，PNG 为无损。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            ImageMode.COLLAGE -> CollageSettings(
                                layout = collageLayout,
                                onLayout = { collageLayoutName = it.name },
                                gapDp = collageGapDp,
                                onGap = { collageGapDp = it },
                            )
                            ImageMode.LONG_IMAGE -> LongImageSettings(
                                layoutName = longLayoutName,
                                onLayout = { longLayoutName = it },
                                gapDp = longGapDp,
                                onGap = { longGapDp = it },
                            )
                            ImageMode.WATERMARK -> WatermarkSettings(
                                text = watermarkText,
                                onText = { watermarkText = it },
                                position = watermarkPosition,
                                onPosition = { watermarkPosition = it },
                                colorName = watermarkColorName,
                                onColor = { watermarkColorName = it },
                                opacity = watermarkOpacity,
                                onOpacity = { watermarkOpacity = it },
                                size = watermarkSize,
                                onSize = { watermarkSize = it },
                                rotation = watermarkRotation,
                                onRotation = { watermarkRotation = it },
                                tile = watermarkTile,
                                onTile = { watermarkTile = it },
                            )
                            ImageMode.FILTER -> FilterSettings(
                                selected = filterPreset,
                                onSelected = { filterName = it.name },
                            )
                            ImageMode.OCR -> OcrSettings(
                                language = ocrLanguage,
                                onLanguage = { ocrLanguageName = it.name },
                                busy = ocrBusy,
                                text = ocrText,
                                confidence = ocrConfidence,
                                status = status,
                                onRecognize = {
                                    val uri = images.firstOrNull()
                                    if (uri == null) {
                                        status = "请先选择图片"
                                    } else {
                                        scope.launch {
                                            ocrBusy = true
                                            status = null
                                            val outcome = runCatching {
                                                ImageOcrEngine.recognize(context, resolver, uri, ocrLanguage)
                                            }
                                            ocrBusy = false
                                            outcome.onSuccess { result ->
                                                ocrText = result.text
                                                ocrConfidence = result.confidence
                                                status = if (result.text.isBlank()) {
                                                    "没有识别到文字；可尝试更清晰的图片或切换语言。"
                                                } else {
                                                    "识别完成：${result.text.length} 字，平均置信度 ${result.confidence}%"
                                                }
                                            }.onFailure {
                                                ocrText = ""
                                                ocrConfidence = 0
                                                status = "OCR 失败：${it.message ?: "未知错误"}"
                                            }
                                        }
                                    }
                                },
                                onCopy = {
                                    if (ocrText.isNotBlank()) {
                                        clipboardManager.setText(AnnotatedString(ocrText))
                                        status = "OCR 文字已复制"
                                    }
                                },
                            )
                            ImageMode.EXIF -> ExifSettings(
                                dateTime = exifDate,
                                onDateTime = { exifDate = it },
                                make = exifMake,
                                onMake = { exifMake = it },
                                model = exifModel,
                                onModel = { exifModel = it },
                                software = exifSoftware,
                                onSoftware = { exifSoftware = it },
                                description = exifDescription,
                                onDescription = { exifDescription = it },
                                latitude = exifLatitude,
                                onLatitude = { exifLatitude = it },
                                longitude = exifLongitude,
                                onLongitude = { exifLongitude = it },
                                details = details,
                            )
                            ImageMode.INFO -> Text(
                                "图片信息为只读；完整尺寸、文件、EXIF 与扩展元数据字段在下方单独展示。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (planned != null && mode != ImageMode.INFO && mode != ImageMode.OCR) {
                            Text(
                                "预计输出 ${planned.width} × ${planned.height} px",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else if (images.isNotEmpty() && metaLoading) {
                            Text("正在读取源图尺寸…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (mode == ImageMode.INFO) {
                item { QfSectionHeader("图片信息", "只读：尺寸、文件、EXIF 与扩展元数据") }
                item {
                    MochiListCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (images.isEmpty()) {
                                Text("先选择一张图片，再查看尺寸、EXIF 与扩展元数据。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else if (detailsLoading) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("正在读取图片信息…", style = MaterialTheme.typography.bodySmall)
                                }
                            } else {
                                InfoSettings(details = details, loading = false)
                            }
                            status?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = if (it.startsWith("读取图片信息失败")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            }
                            Text("EXIF 与扩展元数据由拍摄设备或编辑软件写入，缺失时显示“—”；GPS 只在文件本身含定位时显示。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else if (mode != ImageMode.OCR) {
            item { QfSectionHeader("输出", "先选格式；系统文件选择器决定保存位置") }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (mode != ImageMode.EXIF) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                ImageToolbox.Format.values().forEach { item ->
                                    MochiChip(
                                        label = item.label,
                                        selected = format == item,
                                        onClick = { formatName = item.name },
                                    )
                                }
                            }
                        } else {
                            Text(
                                "EXIF 写入只支持 JPEG 输出；其他格式会丢失元数据。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val effectiveFormat = if (mode == ImageMode.EXIF) ImageToolbox.Format.JPEG else format
                        Text(
                            when (effectiveFormat) {
                                ImageToolbox.Format.JPEG -> "JPEG：兼容性最好；透明区域会铺白底。"
                                ImageToolbox.Format.PNG -> "PNG：无损，透明通道保留，文件通常更大。"
                                ImageToolbox.Format.WEBP -> "WebP：同画质通常更小；部分旧应用或旧系统不支持。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (effectiveFormat != ImageToolbox.Format.PNG) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("质量", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.width(8.dp))
                                Text("${quality.roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            QfSlider(value = quality, onValueChange = { quality = it }, valueRange = 20f..100f)
                        }
                        Button(
                            onClick = { outputPicker.launch(suggestedName(mode, effectiveFormat)) },
                            enabled = !busy && images.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (busy) "处理中…" else "选择保存位置并处理")
                        }
                        if (busy) QfWavyLoadingProgress(modifier = Modifier.fillMaxWidth().height(16.dp))
                        status?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (it.startsWith("已保存")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        }
                        Text(
                            "不会覆盖原图；输出文件由系统文件选择器创建。大图会先按 12MP / 8192px 上限采样。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            }
            item {
                MochiListCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("处理边界", fontWeight = FontWeight.SemiBold)
                        Text("· 裁剪为居中窗口，可左右/上下微调；证件照只裁尺寸，不换背景、不修脸。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("· 旋转会同时修正手机照片的 EXIF 方向；拼图最多 4 张，长图最多 8 张。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("· 水印为文字水印，支持九宫格、平铺、透明度和旋转；不做图片 Logo 与矢量导出。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("· 滤镜需要设备支持 OpenGL ES 2.0；OCR 只做静态图片；EXIF 编辑只输出 JPEG 副本。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("· 不支持 RAW、动图逐帧和图层编辑；这些不会伪装成已支持。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun CropSettings(
    selected: CropPreset,
    onPreset: (Int) -> Unit,
    offsetX: Float,
    offsetY: Float,
    onOffsetX: (Float) -> Unit,
    onOffsetY: (Float) -> Unit,
    faceAlign: Boolean,
    onFaceAlign: (Boolean) -> Unit,
    idPhotoSheet: Boolean,
    onIdPhotoSheet: (Boolean) -> Unit,
) {
    Text("裁剪比例", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        cropPresets.forEachIndexed { index, preset ->
            MochiChip(
                label = preset.label,
                selected = selected == preset,
                onClick = { onPreset(index) },
            )
        }
    }
    if (selected.aspectWidth > 0) {
        Text("左右位置 ${(offsetX * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
        QfSlider(value = offsetX, onValueChange = onOffsetX, valueRange = -1f..1f)
        Text("上下位置 ${(offsetY * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
        QfSlider(value = offsetY, onValueChange = onOffsetY, valueRange = -1f..1f)
        if (selected.targetWidth != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("人脸对齐", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "按头高约 62%、眼线 42% 自动构图，失败时回退中心裁剪。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                QfSwitch(checked = faceAlign, onCheckedChange = onFaceAlign)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("6 寸排版照", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "1795×1205 白底画布，自动排最多张数，方便冲印。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                QfSwitch(checked = idPhotoSheet, onCheckedChange = onIdPhotoSheet)
            }
            Text(
                if (idPhotoSheet) {
                    "单张按 ${selected.targetWidth}×${selected.targetHeight} px 裁剪，再排到 1795×1205 的 6 寸白底画布；不自动换背景。"
                } else {
                    "目标 ${selected.targetWidth}×${selected.targetHeight} px；只裁剪与缩放，不自动换背景。" +
                        if (faceAlign) " 构图规则参考 HivisionIDPhotos（Apache-2.0），未引入其抠图模型。" else ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        Text("保持原图尺寸，只重新编码。选择比例后可微调裁剪位置。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RotateSettings(
    rotation: Int,
    onRotation: (Int) -> Unit,
    flipHorizontal: Boolean,
    onFlip: (Boolean) -> Unit,
) {
    Text("旋转角度", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        listOf(0, 90, 180, 270).forEach { angle ->
            MochiChip(
                label = if (angle == 0) "不旋转" else "$angle°",
                selected = rotation == angle,
                onClick = { onRotation(angle) },
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text("水平镜像", style = MaterialTheme.typography.labelMedium)
            Text("适合翻转自拍或扫描件", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        QfSwitch(checked = flipHorizontal, onCheckedChange = onFlip)
    }
}

@Composable
private fun ResizeSettings(percent: Float, onPercent: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("缩放比例", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text("${percent.roundToInt()}%", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
    }
    QfSlider(value = percent, onValueChange = onPercent, valueRange = 10f..200f)
    Text(
        "10%–200%；超过 100% 只是放大，不会增加细节。宽高比保持不变。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CollageSettings(
    layout: ImageToolbox.Layout,
    onLayout: (ImageToolbox.Layout) -> Unit,
    gapDp: Float,
    onGap: (Float) -> Unit,
) {
    Text("排列方式", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        ImageToolbox.Layout.values().forEach { item ->
            MochiChip(
                label = item.label,
                selected = layout == item,
                onClick = { onLayout(item) },
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("间距", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(8.dp))
        Text("${gapDp.roundToInt()} dp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
    QfSlider(value = gapDp, onValueChange = onGap, valueRange = 0f..32f)
    Text("白底、等大单元格；每张图按比例完整放入，不裁掉主体。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LongImageSettings(
    layoutName: String,
    onLayout: (String) -> Unit,
    gapDp: Float,
    onGap: (Float) -> Unit,
) {
    Text("拼接方向", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(ImageToolbox.LongLayout.VERTICAL, ImageToolbox.LongLayout.HORIZONTAL).forEach { item ->
            MochiChip(
                label = if (item == ImageToolbox.LongLayout.VERTICAL) "纵向长图" else "横向长图",
                selected = layoutName == item.name,
                onClick = { onLayout(item.name) },
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("间距", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(8.dp))
        Text("${gapDp.roundToInt()} dp", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
    QfSlider(value = gapDp, onValueChange = onGap, valueRange = 0f..24f)
    Text(
        "纵向以最宽图为基准统一宽度，横向以最高图为基准统一高度；按顺序排列，白底补边，不裁主体。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun WatermarkSettings(
    text: String,
    onText: (String) -> Unit,
    position: String,
    onPosition: (String) -> Unit,
    colorName: String,
    onColor: (String) -> Unit,
    opacity: Float,
    onOpacity: (Float) -> Unit,
    size: Float,
    onSize: (Float) -> Unit,
    rotation: Float,
    onRotation: (Float) -> Unit,
    tile: Boolean,
    onTile: (Boolean) -> Unit,
) {
    Text("水印文字", fontWeight = FontWeight.SemiBold)
    MochiTextField(
        value = text,
        onValueChange = { onText(it.take(40)) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = "输入最多 40 个字",
        singleLine = true,
    )
    Text("位置", style = MaterialTheme.typography.labelMedium)
    val positions = listOf(
        "TOP_LEFT" to "左上", "TOP_CENTER" to "上中", "TOP_RIGHT" to "右上",
        "CENTER_LEFT" to "左中", "CENTER" to "居中", "CENTER_RIGHT" to "右中",
        "BOTTOM_LEFT" to "左下", "BOTTOM_CENTER" to "下中", "BOTTOM_RIGHT" to "右下",
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        positions.chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { (key, label) ->
                    MochiChip(
                        label = label,
                        selected = position == key,
                        onClick = { onPosition(key) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    Text("颜色", style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("WHITE" to "白色", "BLACK" to "黑色", "RED" to "红色").forEach { (key, label) ->
            MochiChip(
                label = label,
                selected = colorName == key,
                onClick = { onColor(key) },
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("透明度", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(8.dp))
        Text("${opacity.roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
    QfSlider(value = opacity, onValueChange = onOpacity, valueRange = 5f..100f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("字号", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(8.dp))
        Text("${size.roundToInt()}% 短边", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
    QfSlider(value = size, onValueChange = onSize, valueRange = 2f..12f)
    Text("旋转角度", style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        listOf(0f, 15f, 30f, 45f, -30f).forEach { angle ->
            MochiChip(
                label = if (angle == 0f) "不旋转" else "${angle.roundToInt()}°",
                selected = rotation == angle,
                onClick = { onRotation(angle) },
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text("平铺水印", style = MaterialTheme.typography.labelMedium)
            Text("铺满整张图片；适合预览图与批量样片", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        QfSwitch(checked = tile, onCheckedChange = onTile)
    }
    if (text.isBlank()) {
        Text("文字为空时无法生成，请先输入水印内容。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun FilterSettings(
    selected: ImageFilterEngine.Preset,
    onSelected: (ImageFilterEngine.Preset) -> Unit,
) {
    Text("滤镜预设", fontWeight = FontWeight.SemiBold)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ImageFilterEngine.Preset.values().toList().chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { preset ->
                    MochiChip(
                        label = preset.label,
                        selected = selected == preset,
                        onClick = { onSelected(preset) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    Text(selected.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        "滤镜由 android-gpuimage 在保存时用 GPU 渲染；上方只显示原图预览，避免用假缩略图冒充结果。",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun OcrSettings(
    language: ImageOcrEngine.Language,
    onLanguage: (ImageOcrEngine.Language) -> Unit,
    busy: Boolean,
    text: String,
    confidence: Int,
    status: String?,
    onRecognize: () -> Unit,
    onCopy: () -> Unit,
) {
    Text("识别语言", fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        ImageOcrEngine.Language.values().forEach { item ->
            MochiChip(
                label = item.label,
                selected = language == item,
                onClick = { onLanguage(item) },
            )
        }
    }
    Button(onClick = onRecognize, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(if (busy) "识别中…" else "识别图片文字")
    }
    if (text.isNotBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "识别结果 · $confidence% 置信度 · ${text.length} 字",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onCopy) { Text("复制全文") }
        }
        SelectionContainer {
            Text(
                text = if (text.length > 20000) text.take(20000) else text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (text.length > 20000) {
            Text(
                "界面只显示前 20000 字；复制全文仍包含完整识别结果。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    status?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            color = if (it.startsWith("OCR 失败") || it.startsWith("没有识别到文字")) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
    }
    Text(
        "首次识别会把内置 chi_sim/eng 模型解压到应用私有目录；之后离线可用。模型约 6.3MB，不会上传图片。",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ExifSettings(
    dateTime: String,
    onDateTime: (String) -> Unit,
    make: String,
    onMake: (String) -> Unit,
    model: String,
    onModel: (String) -> Unit,
    software: String,
    onSoftware: (String) -> Unit,
    description: String,
    onDescription: (String) -> Unit,
    latitude: String,
    onLatitude: (String) -> Unit,
    longitude: String,
    onLongitude: (String) -> Unit,
    details: ImageToolbox.Details?,
) {
    Text("写入字段", fontWeight = FontWeight.SemiBold)
    Text(
        "EXIF 会写到新输出的 JPEG 副本；只写你填写的字段，未填写字段不会从原图继承。原图不会被修改。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    MochiTextField(
        value = dateTime,
        onValueChange = { onDateTime(it.take(19)) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = "yyyy:MM:dd HH:mm:ss",
        singleLine = true,
    )
    MochiTextField(
        value = make,
        onValueChange = { onMake(it.take(64)) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = "例如 Xiaomi",
        singleLine = true,
    )
    MochiTextField(
        value = model,
        onValueChange = { onModel(it.take(64)) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = "例如 23127PN0CC",
        singleLine = true,
    )
    MochiTextField(
        value = software,
        onValueChange = { onSoftware(it.take(64)) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = "软件 Software",
        singleLine = true,
    )
    MochiTextField(
        value = description,
        onValueChange = { onDescription(it.take(200)) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = "可选，最多 200 字",
        singleLine = false,
        maxLines = 4,
    )
    Text("GPS 坐标（可选，必须成对）", style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        MochiTextField(
            value = latitude,
            onValueChange = { onLatitude(it.take(20)) },
            modifier = Modifier.weight(1f),
            placeholder = "25.845",
            singleLine = true,
        )
        MochiTextField(
            value = longitude,
            onValueChange = { onLongitude(it.take(20)) },
            modifier = Modifier.weight(1f),
            placeholder = "114.935",
            singleLine = true,
        )
    }
    details?.let {
        Text(
            "当前文件：${it.width}×${it.height}，${it.mime.ifBlank { "未知格式" }}；拍摄时间 ${it.dateTime.ifBlank { "—" }}，GPS ${it.gps.ifBlank { "—" }}。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoSettings(details: ImageToolbox.Details?, loading: Boolean) {
    if (loading) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("正在读取图片信息…", style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    if (details == null) {
        Text("暂无图片信息。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    DetailRow("尺寸", "${details.width} × ${details.height} px")
    DetailRow("格式", details.mime.ifBlank { "—" })
    DetailRow("文件大小", sizeText(details.bytes))
    DetailRow("设备", listOf(details.make, details.model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "—" })
    DetailRow("拍摄时间", details.dateTime.ifBlank { "—" })
    DetailRow("方向", when (details.orientation) {
        1 -> "1 · 正常"
        3 -> "3 · 旋转 180°"
        6 -> "6 · 顺时针 90°"
        8 -> "8 · 逆时针 90°"
        else -> details.orientation.toString()
    })
    DetailRow("ISO", details.iso.ifBlank { "—" })
    DetailRow("光圈", details.aperture.ifBlank { "—" })
    DetailRow("快门", details.exposure.ifBlank { "—" })
    DetailRow("焦距", details.focalLength.ifBlank { "—" })
    DetailRow("闪光灯", when (details.flash) {
        "1" -> "已闪光"
        "0" -> "未闪光"
        else -> details.flash.ifBlank { "—" }
    })
    DetailRow("白平衡", details.whiteBalance.ifBlank { "—" })
    DetailRow("软件", details.software.ifBlank { "—" })
    DetailRow("GPS", details.gps.ifBlank { "—" })
    val meta = details.metadata
    DetailRow(
        "扩展元数据",
        if (meta == null) "未检测到或格式不受支持" else "${meta.totalTags} 项 · ${meta.directoryCount} 个目录",
    )
    if (meta != null) {
        if (meta.format.isNotBlank() && meta.format != "未知") DetailRow("检测格式", meta.format)
        if (meta.colorSpace.isNotBlank()) DetailRow("色彩空间", meta.colorSpace)
        if (meta.iccDescription.isNotBlank()) DetailRow("ICC 配置", meta.iccDescription)
        val sources = buildList {
            if (meta.hasXmp) add("XMP")
            if (meta.hasIptc) add("IPTC")
            if (meta.hasIcc) add("ICC")
            if (isEmpty()) add("EXIF / 文件结构")
        }.joinToString(" · ")
        DetailRow("元数据来源", sources)
        if (meta.items.isNotEmpty()) {
            var expanded by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (expanded) "收起元数据明细" else "展开元数据明细（${meta.items.size} 项）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "收起元数据明细" else "展开元数据明细",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            if (expanded) {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        meta.items.forEach { item -> MetadataTagRow(item) }
                    }
                }
                if (meta.truncated) {
                    Text(
                        "仅展示前 ${meta.items.size} 项，共 ${meta.totalTags} 项。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataTagRow(item: ImageMetadataItem) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "${item.directory} · ${item.tagName}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            item.value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(72.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}
