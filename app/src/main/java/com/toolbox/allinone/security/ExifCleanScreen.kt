package com.toolbox.allinone.security

import com.toolbox.allinone.ui.theme.QfSurface
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ui.feice.mochi.basic.MochiChip


private val EXIF_GPS_TAGS = listOf(
    ExifInterface.TAG_GPS_VERSION_ID,
    ExifInterface.TAG_GPS_LATITUDE_REF,
    ExifInterface.TAG_GPS_LATITUDE,
    ExifInterface.TAG_GPS_LONGITUDE_REF,
    ExifInterface.TAG_GPS_LONGITUDE,
    ExifInterface.TAG_GPS_ALTITUDE_REF,
    ExifInterface.TAG_GPS_ALTITUDE,
    ExifInterface.TAG_GPS_TIMESTAMP,
    ExifInterface.TAG_GPS_DATESTAMP,
    ExifInterface.TAG_GPS_SATELLITES,
    ExifInterface.TAG_GPS_STATUS,
    ExifInterface.TAG_GPS_MEASURE_MODE,
    ExifInterface.TAG_GPS_DOP,
    ExifInterface.TAG_GPS_SPEED_REF,
    ExifInterface.TAG_GPS_SPEED,
    ExifInterface.TAG_GPS_TRACK_REF,
    ExifInterface.TAG_GPS_TRACK,
    ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
    ExifInterface.TAG_GPS_IMG_DIRECTION,
    ExifInterface.TAG_GPS_MAP_DATUM,
    ExifInterface.TAG_GPS_PROCESSING_METHOD,
    ExifInterface.TAG_GPS_AREA_INFORMATION,
    ExifInterface.TAG_GPS_DEST_LATITUDE_REF,
    ExifInterface.TAG_GPS_DEST_LATITUDE,
    ExifInterface.TAG_GPS_DEST_LONGITUDE_REF,
    ExifInterface.TAG_GPS_DEST_LONGITUDE,
    ExifInterface.TAG_GPS_DEST_BEARING_REF,
    ExifInterface.TAG_GPS_DEST_BEARING,
    ExifInterface.TAG_GPS_DEST_DISTANCE_REF,
    ExifInterface.TAG_GPS_DEST_DISTANCE,
)

private val EXIF_DEVICE_TAGS = listOf(
    ExifInterface.TAG_MAKE,
    ExifInterface.TAG_MODEL,
    ExifInterface.TAG_SOFTWARE,
    ExifInterface.TAG_LENS_MODEL,
    ExifInterface.TAG_ARTIST,
    ExifInterface.TAG_COPYRIGHT,
    ExifInterface.TAG_BODY_SERIAL_NUMBER,
    ExifInterface.TAG_LENS_SERIAL_NUMBER,
)

private data class ExifRow(val label: String, val value: String, val sensitive: Boolean = false)

private data class ExifSnapshot(
    val rows: List<ExifRow>,
    val hasGps: Boolean,
    val hasDevice: Boolean,
    val dimensions: String,
)

private data class PendingExifOp(
    val sourceUri: Uri,
    val sourceName: String,
    val fullReencode: Boolean,
    val jpeg: Boolean,
)

/**
 * R72：EXIF 隐私清理。
 *
 * 使用 AndroidX ExifInterface（Apache-2.0，androidx/androidx）读取/改写 EXIF，
 * 不新增依赖；两种清除方式：
 * 1) 仅清除 GPS 与设备标识（流复制 + ExifInterface.saveAttributes，保留原始压缩画质）；
 * 2) 全部清除并重新编码（ImageDecoder 解码后输出 PNG/JPG，不携带任何原元数据）。
 * 原图只读，不覆盖；输出通过 SAF CreateDocument 另存。
 */
@Composable
fun ExifCleanScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var imageName by remember { mutableStateOf("") }
    var snapshot by remember { mutableStateOf<ExifSnapshot?>(null) }
    var fullReencode by rememberSaveable { mutableStateOf(false) }
    var formatName by rememberSaveable { mutableStateOf("PNG") }
    var busy by remember { mutableStateOf(false) }
    var pendingOp by remember { mutableStateOf<PendingExifOp?>(null) }
    var status by remember { mutableStateOf("") }
    var statusIsError by remember { mutableStateOf(false) }
    var savedMessage by remember { mutableStateOf("") }

    fun updateStatus(message: String, error: Boolean = false) {
        status = message
        statusIsError = error
    }

    val docSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/*")
    ) { destUri ->
        val pending = pendingOp
        pendingOp = null
        if (pending == null) return@rememberLauncherForActivityResult
        if (destUri == null) {
            busy = false
            updateStatus("已取消保存")
            return@rememberLauncherForActivityResult
        }
        busy = true
        updateStatus("正在清除 EXIF 并写入副本…")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (pending.fullReencode) {
                        val bitmap = ImageStegoEngine.loadBitmap(context, pending.sourceUri)
                        try {
                            val format = if (pending.jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
                            val quality = if (pending.jpeg) 95 else 100
                            context.contentResolver.openOutputStream(destUri)?.use { output ->
                                if (!bitmap.compress(format, quality, output)) error("图片编码失败")
                            } ?: error("无法打开输出文件")
                            "${if (pending.jpeg) "JPG 95%" else "PNG 无损"} ${bitmap.width}×${bitmap.height}"
                        } finally {
                            bitmap.recycle()
                        }
                    } else {
                        val temp = File.createTempFile("qf_exif_clean_", ".img", context.cacheDir)
                        try {
                            context.contentResolver.openInputStream(pending.sourceUri)?.use { input ->
                                temp.outputStream().use { output -> input.copyTo(output) }
                            } ?: error("无法读取原图")
                            val exif = ExifInterface(temp.absolutePath)
                            EXIF_GPS_TAGS.forEach { exif.setAttribute(it, null) }
                            EXIF_DEVICE_TAGS.forEach { exif.setAttribute(it, null) }
                            exif.saveAttributes()
                            context.contentResolver.openOutputStream(destUri)?.use { output ->
                                temp.inputStream().use { input -> input.copyTo(output) }
                            } ?: error("无法打开输出文件")
                            "保留原始压缩数据（${temp.length()} 字节）"
                        } finally {
                            runCatching { temp.delete() }
                        }
                    }
                }
            }
            busy = false
            result.onSuccess { detail ->
                savedMessage = "已保存：${pending.sourceName.substringBeforeLast('.').ifBlank { "image" }}-隐私副本（$detail）"
                updateStatus("EXIF 清理完成，原图未修改")
            }.onFailure { error ->
                val message = error.message ?: "未知错误"
                val hint = if (!pending.fullReencode && message.contains("JPEG", ignoreCase = true)) {
                    "：该图片格式不支持保留画质的 EXIF 改写，请改用「全部清除并重新编码」"
                } else ""
                updateStatus("处理失败：$message$hint", true)
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || busy) return@rememberLauncherForActivityResult
        busy = true
        savedMessage = ""
        updateStatus("正在读取 EXIF 信息…")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = queryExifImageName(context, uri)
                    val snap = readExifSnapshot(context, uri)
                    name to snap
                }
            }
            busy = false
            result.onSuccess { (name, snap) ->
                imageUri = uri
                imageName = name
                snapshot = snap
                updateStatus("已载入：$name，共发现 ${snap.rows.size} 项可读元数据")
            }.onFailure {
                imageUri = null
                snapshot = null
                updateStatus("读取失败：${it.message ?: "不支持的图片格式或文件无法读取"}", true)
            }
        }
    }

    Scaffold(
        topBar = {
            QfTopAppBarBack(
                onBack = onBack,
                title = "EXIF 隐私清理",
                subtitle = "AndroidX ExifInterface · GPS / 设备信息清理",
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FeatureHero(
                title = "发图之前，先把位置和设备信息拿掉",
                subtitle = "读取并展示照片里的 EXIF；支持只清除 GPS 与设备标识（保留原图压缩画质），或全部清除并重新编码为 PNG/JPG。基于 AndroidX ExifInterface（Apache-2.0）官方开源库，原图只读不覆盖。",
                icon = Icons.Default.Security,
                eyebrow = "安全 · 隐私",
            )

            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("选择图片", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = { picker.launch(arrayOf("image/*")) },
                            enabled = !busy,
                        ) {
                            Text(if (imageUri == null) "选择图片" else "更换图片")
                        }
                    }
                    if (imageName.isNotBlank()) {
                        Text(
                            "文件：$imageName${snapshot?.dimensions?.takeIf { it.isNotBlank() }?.let { "（$it）" } ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        Text(
                            "支持 JPEG、PNG、WebP、HEIF 等系统可解码且 ExifInterface 可读取的图片。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            val current = snapshot
            if (current != null) {
                QfSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("发现的 EXIF", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            when {
                                current.hasGps -> Text(
                                    "包含 GPS 位置",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                current.hasDevice -> Text(
                                    "包含设备信息",
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                else -> Text(
                                    "未发现敏感字段",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                        if (current.hasGps) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.WarningAmber,
                                    null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "这张图片带有拍摄位置（GPS），公开分享前建议清除。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        if (current.rows.isEmpty()) {
                            Text(
                                "未读取到常见 EXIF 字段；可能是截图、已被平台压缩转载，或元数据只存在于其他容器块中。仍可用下方「全部清除并重新编码」保证输出不带原元数据。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            current.rows.forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        row.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (row.sensitive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(92.dp),
                                    )
                                    Text(
                                        row.value,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            QfSurface(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("清除方式", fontWeight = FontWeight.Bold)
                    MochiChip(
                        label = "仅清除 GPS 与设备信息（保留画质）",
                        selected = !fullReencode,
                        onClick = { fullReencode = false },
                        enabled = !busy,
                    )
                    MochiChip(
                        label = "全部清除并重新编码",
                        selected = fullReencode,
                        onClick = { fullReencode = true },
                        enabled = !busy,
                    )
                    if (fullReencode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("PNG", "JPG").forEach { item ->
                                MochiChip(
                                    label = if (item == "PNG") "PNG 无损" else "JPG 95%",
                                    selected = formatName == item,
                                    onClick = { formatName = item },
                                    enabled = !busy,
                                )
                            }
                        }
                        Text(
                            "全部清除会解码像素后重新编码，不携带任何原 EXIF/XMP/IPTC；会按 EXIF 方向自动摆正画面，选图上限 800 万像素。JPG 重新压缩有轻微画质损失，PNG 无损但体积更大。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            "只移除 GPS 位置、设备品牌/型号/镜头/序列号、软件、作者与版权字段，保留其余 EXIF 与原始 JPEG 压缩数据；需要 JPEG 格式支持，PNG/WebP 等格式请改用「全部清除并重新编码」。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = {
                            val sourceUri = imageUri
                            if (sourceUri == null) {
                                updateStatus("请先选择一张图片", true)
                            } else {
                                savedMessage = ""
                                val jpeg = formatName == "JPG"
                                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                                val ext = if (!fullReencode) {
                                    imageName.substringAfterLast('.', "jpg").ifBlank { "jpg" }
                                } else if (jpeg) "jpg" else "png"
                                val fileName = "qingfeng-exif-clean-$stamp.$ext"
                                pendingOp = PendingExifOp(
                                    sourceUri = sourceUri,
                                    sourceName = imageName.ifBlank { "image.$ext" },
                                    fullReencode = fullReencode,
                                    jpeg = jpeg,
                                )
                                docSaver.launch(fileName)
                            }
                        },
                        enabled = !busy && imageUri != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (busy) "处理中…" else "清除并另存副本")
                    }
                }
            }

            if (savedMessage.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(savedMessage, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (status.isNotBlank()) {
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "说明：部分相机/应用会把位置写入 XMP 或厂商私有块；「仅清除 GPS 与设备信息」只处理 ExifInterface 可枚举的标准 EXIF 标签。需要最彻底的清理时请选择「全部清除并重新编码」。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun queryExifImageName(context: Context, uri: Uri): String = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}.getOrNull() ?: uri.lastPathSegment ?: "图片"

private fun readExifSnapshot(context: Context, uri: Uri): ExifSnapshot {
    var width = 0
    var height = 0
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        width = bounds.outWidth
        height = bounds.outHeight
    }

    val exif = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
        ?: error("无法打开图片输入流")
    val rows = mutableListOf<ExifRow>()

    fun add(label: String, tag: String, sensitive: Boolean = false) {
        val value = exif.getAttribute(tag)?.trim().orEmpty()
        if (value.isNotEmpty()) rows += ExifRow(label, value, sensitive)
    }

    add("品牌", ExifInterface.TAG_MAKE, true)
    add("型号", ExifInterface.TAG_MODEL, true)
    add("镜头", ExifInterface.TAG_LENS_MODEL, true)
    add("序列号", ExifInterface.TAG_BODY_SERIAL_NUMBER, true)
    add("镜头序列号", ExifInterface.TAG_LENS_SERIAL_NUMBER, true)
    add("软件", ExifInterface.TAG_SOFTWARE, true)
    add("作者", ExifInterface.TAG_ARTIST, true)
    add("版权", ExifInterface.TAG_COPYRIGHT, true)
    add("描述", ExifInterface.TAG_IMAGE_DESCRIPTION)

    val orientation = runCatching {
        exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val orientationText = when (orientation) {
        1 -> "1（正常）"
        2 -> "2（水平镜像）"
        3 -> "3（旋转 180°）"
        4 -> "4（垂直镜像）"
        5 -> "5（转置）"
        6 -> "6（顺时针 90°）"
        7 -> "7（横向转置）"
        8 -> "8（逆时针 90°）"
        else -> orientation.toString()
    }
    rows += ExifRow("方向", orientationText)

    add("拍摄时间", ExifInterface.TAG_DATETIME_ORIGINAL)
    add("数字化时间", ExifInterface.TAG_DATETIME_DIGITIZED)
    add("修改时间", ExifInterface.TAG_DATETIME)
    add("时区", ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
    add("光圈", ExifInterface.TAG_F_NUMBER)
    add("快门", ExifInterface.TAG_EXPOSURE_TIME)
    add("ISO", ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
    add("焦距", ExifInterface.TAG_FOCAL_LENGTH)
    add("等效焦距", ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM)
    add("曝光补偿", ExifInterface.TAG_EXPOSURE_BIAS_VALUE)
    add("白平衡", ExifInterface.TAG_WHITE_BALANCE)
    add("闪光灯", ExifInterface.TAG_FLASH)
    add("测光模式", ExifInterface.TAG_METERING_MODE)

    val lat = parseExifGpsDegrees(exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
    val latRef = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE_REF)?.trim().orEmpty()
    val lon = parseExifGpsDegrees(exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE))
    val lonRef = exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF)?.trim().orEmpty()
    val hasRawGps = lat != null && lon != null
    if (hasRawGps) {
        val signedLat = if (latRef.equals("S", ignoreCase = true)) -lat!! else lat!!
        val signedLon = if (lonRef.equals("W", ignoreCase = true)) -lon!! else lon!!
        rows += ExifRow("GPS 坐标", String.format(Locale.US, "%.6f, %.6f", signedLat, signedLon), true)
    }
    val altitude = parseExifRational(exif.getAttribute(ExifInterface.TAG_GPS_ALTITUDE))
    if (altitude != null) {
        val below = exif.getAttributeInt(ExifInterface.TAG_GPS_ALTITUDE_REF, 0) == 1
        rows += ExifRow("GPS 海拔", String.format(Locale.US, "%.1f m%s", if (below) -altitude else altitude, if (below) "（低于海平面）" else ""), true)
    }
    add("GPS 时间", ExifInterface.TAG_GPS_TIMESTAMP, true)
    add("GPS 日期", ExifInterface.TAG_GPS_DATESTAMP, true)
    add("GPS 处理方法", ExifInterface.TAG_GPS_PROCESSING_METHOD, true)
    add("GPS 方向", ExifInterface.TAG_GPS_IMG_DIRECTION, true)

    val hasGps = hasRawGps || EXIF_GPS_TAGS.any { !exif.getAttribute(it).isNullOrBlank() }
    val hasDevice = EXIF_DEVICE_TAGS.any { !exif.getAttribute(it).isNullOrBlank() }
    val dims = if (width > 0 && height > 0) "$width×$height" else ""
    return ExifSnapshot(rows = rows, hasGps = hasGps, hasDevice = hasDevice, dimensions = dims)
}

private fun parseExifRational(raw: String?): Double? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return null
    return runCatching {
        if (text.contains('/')) {
            val parts = text.split('/')
            parts[0].toDouble() / parts[1].toDouble()
        } else {
            text.toDouble()
        }
    }.getOrNull()
}

private fun parseExifGpsDegrees(raw: String?): Double? {
    val parts = raw?.split(',')?.map { it.trim() } ?: return null
    if (parts.size != 3) return null
    val d = parseExifRational(parts[0]) ?: return null
    val m = parseExifRational(parts[1]) ?: return null
    val s = parseExifRational(parts[2]) ?: return null
    return d + m / 60.0 + s / 3600.0
}