package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.FaceDetector
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Local-only image editing engine.
 *
 * It deliberately keeps the Android Bitmap work on Dispatchers.IO and never
 * uploads source pixels. All dimensions are clamped before allocation so a
 * compressed camera photo cannot turn into an unbounded heap allocation.
 */
object ImageToolbox {
    private const val MAX_PIXELS = 12_000_000L
    private const val MAX_EDGE = 8192
    private const val COLLAGE_PIXELS = 4_000_000L
    private const val COLLAGE_EDGE = 2400
    private const val COLLAGE_CELL = 900
    private const val COLLAGE_MAX_GAP = 120
    private const val LONG_IMAGE_PIXELS = 3_000_000L
    private const val LONG_IMAGE_EDGE = 2400
    private val EXIF_DATE_PATTERN = Regex("""\d{4}:\d{2}:\d{2} \d{2}:\d{2}:\d{2}""")

    // 证件照构图参数，参考 HivisionIDPhotos (Apache-2.0) 的 photo_adjuster。
    // 上游参数是 head_measure_ratio=0.20、head_height_ratio=0.45，但它的 retinaface
    // 人脸框和 Android FaceDetector 的“瞳距估算框”口径不同，直接套 0.20 会把头拍小。
    // 这里按其“头部约占画面六成、眼线略高于中线”的构图意图，换算为头高 62%、眼线 42%。
    // 上游还会用 MODNet 抠图做第二次边界校正；本实现只做纯本地人脸对齐，
    // 不引入 ONNX / MODNet 权重，也不改变背景。
    private const val ID_HEAD_HEIGHT_RATIO = 0.62
    private const val ID_FACE_CENTER_RATIO = 0.42
    private const val FACE_DETECT_MAX_EDGE = 1024

    data class Meta(val width: Int, val height: Int)

    data class CropSpec(
        val aspectWidth: Int,
        val aspectHeight: Int,
        val targetWidth: Int? = null,
        val targetHeight: Int? = null,
        val offsetX: Float = 0f,
        val offsetY: Float = 0f,
        /** 证件照模式：用系统人脸检测把面部放到 45% 高度，并按人脸面积估算裁剪框。 */
        val faceAlign: Boolean = false,
    )

    enum class Layout(val label: String) {
        HORIZONTAL("横向"),
        VERTICAL("纵向"),
        GRID("网格"),
    }

    data class CollageSpec(
        val layout: Layout,
        val gapPx: Int = 24,
    )

    enum class LongLayout(val label: String) {
        VERTICAL("纵向"),
        HORIZONTAL("横向"),
    }

    data class LongImageSpec(
        val layout: LongLayout,
        val gapPx: Int = 12,
        val background: Int = Color.WHITE,
    )

    data class IdPhotoSheetSpec(
        val width: Int = 1795,
        val height: Int = 1205,
        val gapPx: Int = 30,
        val marginX: Int = 70,
        val marginY: Int = 50,
    )

    data class WatermarkSpec(
        val text: String,
        val position: String = "BOTTOM_RIGHT",
        val opacity: Float = 0.55f,
        val sizePercent: Float = 4f,
        val rotation: Float = 0f,
        val tile: Boolean = false,
        val color: Int = Color.WHITE,
    )

    /**
     * 输出副本的 EXIF 写入参数。空字段不写入；经纬度必须成对。
     * 这里只覆盖常见字段，不做完整元数据编辑器。
     */
    data class ExifSpec(
        val dateTimeOriginal: String = "",
        val make: String = "",
        val model: String = "",
        val software: String = "",
        val description: String = "",
        val latitude: Double? = null,
        val longitude: Double? = null,
    ) {
        fun isEmpty(): Boolean = dateTimeOriginal.isBlank() &&
            make.isBlank() &&
            model.isBlank() &&
            software.isBlank() &&
            description.isBlank() &&
            latitude == null &&
            longitude == null
    }

    data class Details(
        val width: Int,
        val height: Int,
        val mime: String,
        val bytes: Long,
        val make: String,
        val model: String,
        val dateTime: String,
        val orientation: Int,
        val iso: String,
        val aperture: String,
        val exposure: String,
        val focalLength: String,
        val flash: String,
        val whiteBalance: String,
        val software: String,
        val gps: String,
        val metadata: ImageMetadataSummary? = null,
    )

    enum class Format(val label: String, val extension: String, val mime: String) {
        JPEG("JPEG", "jpg", "image/jpeg"),
        PNG("PNG", "png", "image/png"),
        WEBP("WebP", "webp", "image/webp"),
    }

    data class Options(
        val crop: CropSpec? = null,
        val rotation: Int = 0,
        val flipHorizontal: Boolean = false,
        val resizePercent: Int? = null,
        val collage: CollageSpec? = null,
        val longImage: LongImageSpec? = null,
        val idPhotoSheet: IdPhotoSheetSpec? = null,
        val watermark: WatermarkSpec? = null,
        val exif: ExifSpec? = null,
        val format: Format = Format.JPEG,
        val quality: Int = 90,
    )

    data class Result(val width: Int, val height: Int, val bytes: Long)

    suspend fun readMeta(resolver: ContentResolver, uri: Uri): Meta = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        } ?: error("无法读取图片")
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "图片格式无效或无法读取尺寸" }
        val orientation = readOrientation(resolver, uri)
        if (orientation in 5..8) Meta(bounds.outHeight, bounds.outWidth)
        else Meta(bounds.outWidth, bounds.outHeight)
    }

    /** 读取尺寸、文件信息与常见 EXIF 字段；只读，不修改原图。 */
    suspend fun readDetails(resolver: ContentResolver, uri: Uri): Details = withContext(Dispatchers.IO) {
        val meta = readMeta(resolver, uri)
        val bytes = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L
            }
        }.getOrNull() ?: 0L
        val exif = runCatching {
            resolver.openInputStream(uri)?.use { ExifInterface(it) }
        }.getOrNull()
        val latLong = FloatArray(2)
        val hasGps = runCatching { exif?.getLatLong(latLong) == true }.getOrDefault(false)
        val metadata = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                ImageMetadataExtractor.extract(readMetadataBytes(input))
            }
        }.getOrNull()
        Details(
            width = meta.width,
            height = meta.height,
            mime = resolver.getType(uri).orEmpty(),
            bytes = bytes,
            make = exif?.getAttribute(ExifInterface.TAG_MAKE).orEmpty(),
            model = exif?.getAttribute(ExifInterface.TAG_MODEL).orEmpty(),
            dateTime = (
                exif?.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif?.getAttribute(ExifInterface.TAG_DATETIME)
                ).orEmpty(),
            orientation = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) ?: 1,
            iso = exif?.getAttribute("PhotographicSensitivity").orEmpty(),
            aperture = exif?.getAttribute(ExifInterface.TAG_F_NUMBER).orEmpty(),
            exposure = exif?.getAttribute(ExifInterface.TAG_EXPOSURE_TIME).orEmpty(),
            focalLength = exif?.getAttribute(ExifInterface.TAG_FOCAL_LENGTH).orEmpty(),
            flash = exif?.getAttribute(ExifInterface.TAG_FLASH).orEmpty(),
            whiteBalance = exif?.getAttribute(ExifInterface.TAG_WHITE_BALANCE).orEmpty(),
            software = exif?.getAttribute(ExifInterface.TAG_SOFTWARE).orEmpty(),
            gps = if (hasGps) String.format(Locale.US, "%.6f, %.6f", latLong[0], latLong[1]) else "",
            metadata = metadata,
        )
    }

    /** 只读取前 16 MiB 用于元数据解析，避免超大图片一次读入过多内存。 */
    private fun readMetadataBytes(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var remaining = 16 * 1024 * 1024
        while (remaining > 0) {
            val count = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (count < 0) break
            out.write(buffer, 0, count)
            remaining -= count
        }
        return out.toByteArray()
    }

    suspend fun process(
        resolver: ContentResolver,
        inputs: List<Uri>,
        options: Options,
        output: OutputStream,
        cacheDir: File? = null,
    ): Result = withContext(Dispatchers.IO) {
        require(inputs.isNotEmpty()) { "请先选择图片" }
        val bitmap = when {
            options.longImage != null -> buildLongImage(resolver, inputs, options.longImage)
            options.collage != null -> buildCollage(resolver, inputs, options.collage)
            else -> {
                var current = decode(resolver, inputs.first(), MAX_PIXELS, MAX_EDGE)
                if (options.rotation != 0 || options.flipHorizontal) {
                    current = rotateAndFlip(current, options.rotation, options.flipHorizontal)
                }
                options.crop?.let { current = crop(current, it) }
                options.resizePercent?.let { current = resize(current, it) }
                options.watermark?.let { current = addWatermark(current, it) }
                options.idPhotoSheet?.let { current = buildIdPhotoSheet(current, it) }
                current
            }
        }
        try {
            val exif = options.exif
            if (exif != null && !exif.isEmpty()) {
                require(options.format == Format.JPEG) { "EXIF 写入只支持 JPEG 输出" }
                val dir = requireNotNull(cacheDir) { "缺少缓存目录，无法写入 EXIF" }
                val temp = File.createTempFile("qf-exif-", ".jpg", dir)
                try {
                    temp.outputStream().use { fileOut ->
                        encode(bitmap, Format.JPEG, options.quality.coerceIn(1, 100), fileOut)
                    }
                    applyExif(temp, exif)
                    temp.inputStream().use { it.copyTo(output) }
                    Result(bitmap.width, bitmap.height, temp.length())
                } finally {
                    temp.delete()
                }
            } else {
                val bytes = encode(bitmap, options.format, options.quality, output)
                Result(bitmap.width, bitmap.height, bytes)
            }
        } finally {
            bitmap.recycle()
        }
    }

    /** 供滤镜/OCR 模块复用的解码入口；仍走同一套 12MP / 8192px 上限。 */
    suspend fun loadForEdit(resolver: ContentResolver, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        decode(resolver, uri, MAX_PIXELS, MAX_EDGE)
    }

    /** 供滤镜模块复用的编码入口，字节数按实际写入统计。 */
    suspend fun encodeBitmap(
        bitmap: Bitmap,
        format: Format,
        quality: Int,
        output: OutputStream,
    ): Long = withContext(Dispatchers.IO) {
        encode(bitmap, format, quality, output)
    }


    /**
     * Pure dimension estimate for the Compose screen. It follows the same
     * clamp rules as [process], so the preview is not a fictional promise.
     */
    fun plannedSize(inputCount: Int, first: Meta?, options: Options): Meta? {
        options.idPhotoSheet?.let { return Meta(it.width, it.height) }
        if (options.longImage != null) return null
        if (options.collage != null) {
            if (inputCount <= 0) return null
            val dimensions = collageDimensions(inputCount, options.collage)
            return Meta(dimensions.first, dimensions.second)
        }
        val source = first ?: return null
        val sample = sampleSize(source.width, source.height, MAX_PIXELS, MAX_EDGE)
        var width = (source.width / sample).coerceAtLeast(1)
        var height = (source.height / sample).coerceAtLeast(1)
        options.crop?.let { spec ->
            val rect = cropRect(width, height, spec, null)
            width = rect.width
            height = rect.height
            if (spec.targetWidth != null && spec.targetHeight != null) {
                width = spec.targetWidth.coerceIn(1, MAX_EDGE)
                height = spec.targetHeight.coerceIn(1, MAX_EDGE)
            }
        }
        if (((options.rotation % 360) + 360) % 360 in setOf(90, 270)) {
            val swap = width
            width = height
            height = swap
        }
        options.resizePercent?.let { percent ->
            val scale = (percent.coerceIn(5, 200) / 100.0).coerceAtMost(
                min(MAX_EDGE.toDouble() / width, MAX_EDGE.toDouble() / height)
            )
            width = (width * scale).roundToInt().coerceIn(1, MAX_EDGE)
            height = (height * scale).roundToInt().coerceIn(1, MAX_EDGE)
        }
        return Meta(width, height)
    }

    private fun sampleSize(width: Int, height: Int, maxPixels: Long, maxEdge: Int): Int {
        val requiredScale = maxOf(
            1.0,
            width.toDouble() / maxEdge,
            height.toDouble() / maxEdge,
            sqrt(width.toLong() * height.toLong() / maxPixels.toDouble()),
        )
        var sample = 1
        while (sample < requiredScale && sample <= (1 shl 29)) sample *= 2
        return sample
    }

    private fun decode(
        resolver: ContentResolver,
        uri: Uri,
        maxPixels: Long,
        maxEdge: Int,
    ): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        } ?: error("无法读取图片")
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "图片格式无效或无法读取尺寸" }

        val sample = sampleSize(bounds.outWidth, bounds.outHeight, maxPixels, maxEdge)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        } ?: error("图片解码失败（可能尺寸过大或格式不受支持）")
        return applyOrientation(decoded, readOrientation(resolver, uri))
    }

    @Suppress("DEPRECATION")
    private fun readOrientation(resolver: ContentResolver, uri: Uri): Int = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        if (orientation == ExifInterface.ORIENTATION_NORMAL ||
            orientation == ExifInterface.ORIENTATION_UNDEFINED
        ) return bitmap
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun rotateAndFlip(bitmap: Bitmap, rotation: Int, flipHorizontal: Boolean): Bitmap {
        val normalized = ((rotation % 360) + 360) % 360
        if (normalized == 0 && !flipHorizontal) return bitmap
        val matrix = Matrix()
        if (flipHorizontal) matrix.postScale(-1f, 1f)
        if (normalized != 0) matrix.postRotate(normalized.toFloat())
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private data class CropRect(val left: Int, val top: Int, val width: Int, val height: Int)

    private data class FaceBox(
        val centerX: Float,
        val centerY: Float,
        val width: Float,
        val height: Float,
    )

    private fun cropRect(width: Int, height: Int, spec: CropSpec, face: FaceBox?): CropRect {
        require(spec.aspectWidth > 0 && spec.aspectHeight > 0) { "裁剪比例无效" }
        val targetRatio = spec.aspectWidth.toDouble() / spec.aspectHeight.toDouble()
        val sourceRatio = width.toDouble() / height.toDouble()
        var cropWidth: Int
        var cropHeight: Int
        if (face != null) {
            // 头部（发顶到下巴）约占成片高度的 62%，再按目标宽高比定裁剪宽度。
            cropHeight = (face.height / ID_HEAD_HEIGHT_RATIO).roundToInt().coerceIn(1, height)
            cropWidth = (cropHeight * targetRatio).roundToInt().coerceIn(1, width)
            // 宽被源图夹住后，按宽回算高，保证输出比例不漂。
            cropHeight = (cropWidth / targetRatio).roundToInt().coerceIn(1, height)
        } else if (sourceRatio > targetRatio) {
            cropHeight = height
            cropWidth = (height * targetRatio).roundToInt()
        } else {
            cropWidth = width
            cropHeight = (width / targetRatio).roundToInt()
        }
        cropWidth = cropWidth.coerceIn(1, width)
        cropHeight = cropHeight.coerceIn(1, height)

        val baseLeft = if (face != null) {
            face.centerX.toDouble() - cropWidth / 2.0
        } else {
            (width - cropWidth) / 2.0
        }
        val baseTop = if (face != null) {
            face.centerY.toDouble() - cropHeight * ID_FACE_CENTER_RATIO
        } else {
            (height - cropHeight) / 2.0
        }
        val maxShiftX = ((width - cropWidth) / 2.0).coerceAtLeast(0.0)
        val maxShiftY = ((height - cropHeight) / 2.0).coerceAtLeast(0.0)
        val left = (baseLeft + spec.offsetX.coerceIn(-1f, 1f) * maxShiftX)
            .roundToInt().coerceIn(0, width - cropWidth)
        val top = (baseTop + spec.offsetY.coerceIn(-1f, 1f) * maxShiftY)
            .roundToInt().coerceIn(0, height - cropHeight)
        return CropRect(left, top, cropWidth, cropHeight)
    }

    /**
     * Android 平台的 FaceDetector（RGB_565，只能找正脸）只用于证件照构图，
     * 不参与美颜、抠图或身份识别。检测不到时返回 null，裁剪退回中心构图。
     */
    @Suppress("DEPRECATION")
    private fun detectFaceBox(bitmap: Bitmap): FaceBox? {
        val longest = max(bitmap.width, bitmap.height).coerceAtLeast(1)
        val scale = min(1f, FACE_DETECT_MAX_EDGE.toFloat() / longest)
        val targetWidth = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } else {
            bitmap
        }
        val rgb = if (small.config == Bitmap.Config.RGB_565) {
            small
        } else {
            val converted = small.copy(Bitmap.Config.RGB_565, false)
            if (converted == null) {
                if (small !== bitmap) small.recycle()
                return null
            }
            converted
        }
        return try {
            val detector = FaceDetector(rgb.width, rgb.height, 1)
            val faces = arrayOfNulls<FaceDetector.Face>(1)
            val count = detector.findFaces(rgb, faces)
            if (count <= 0) return null
            val found = faces[0] ?: return null
            val mid = PointF()
            found.getMidPoint(mid)
            val eyeDistance = found.eyesDistance()
            if (eyeDistance <= 1f || mid.x.isNaN() || mid.y.isNaN()) return null
            // FaceDetector 只给中点与瞳距；按瞳距估算脸部外接框，
            // 约为 2.1 倍瞳距宽、2.9 倍瞳距高（含额头与下巴）。
            FaceBox(
                centerX = mid.x / scale,
                centerY = mid.y / scale,
                width = (eyeDistance * 2.1f) / scale,
                height = (eyeDistance * 2.9f) / scale,
            )
        } catch (_: Throwable) {
            null
        } finally {
            if (rgb !== small) rgb.recycle()
            if (small !== bitmap) small.recycle()
        }
    }

    private fun crop(bitmap: Bitmap, spec: CropSpec): Bitmap {
        val face = if (spec.faceAlign) detectFaceBox(bitmap) else null
        val rect = cropRect(bitmap.width, bitmap.height, spec, face)
        var result = if (rect.left == 0 && rect.top == 0 &&
            rect.width == bitmap.width && rect.height == bitmap.height
        ) bitmap else Bitmap.createBitmap(bitmap, rect.left, rect.top, rect.width, rect.height)
        if (result !== bitmap) bitmap.recycle()
        val targetWidth = spec.targetWidth
        val targetHeight = spec.targetHeight
        if (targetWidth != null && targetHeight != null) {
            val scaled = Bitmap.createScaledBitmap(
                result,
                targetWidth.coerceIn(1, MAX_EDGE),
                targetHeight.coerceIn(1, MAX_EDGE),
                true,
            )
            if (scaled !== result) result.recycle()
            result = scaled
        }
        return result
    }

    private fun resize(bitmap: Bitmap, percent: Int): Bitmap {
        val safePercent = percent.coerceIn(5, 200)
        if (safePercent == 100) return bitmap
        val scale = (safePercent / 100.0).coerceAtMost(
            min(MAX_EDGE.toDouble() / bitmap.width, MAX_EDGE.toDouble() / bitmap.height)
        )
        val width = (bitmap.width * scale).roundToInt().coerceIn(1, MAX_EDGE)
        val height = (bitmap.height * scale).roundToInt().coerceIn(1, MAX_EDGE)
        if (width == bitmap.width && height == bitmap.height) return bitmap
        val resized = Bitmap.createScaledBitmap(bitmap, width, height, true)
        if (resized !== bitmap) bitmap.recycle()
        return resized
    }

    /**
     * 6 寸排版照：把单张证件照按 1795×1205（300 dpi）白底画布排列。
     * 参数与横竖两种排法取较多的策略参考 HivisionIDPhotos 的 layout_calculator.py；
     * 这里不画裁剪线，也不做多张不同尺寸混排。
     */
    private fun buildIdPhotoSheet(photo: Bitmap, spec: IdPhotoSheetSpec): Bitmap {
        val width = spec.width.coerceIn(1, MAX_EDGE)
        val height = spec.height.coerceIn(1, MAX_EDGE)
        val gap = spec.gapPx.coerceAtLeast(0)
        val limitW = width - spec.marginX * 2
        val limitH = height - spec.marginY * 2

        fun fit(w: Int, h: Int): Pair<Int, Int> {
            if (w <= 0 || h <= 0 || limitW <= 0 || limitH <= 0) return 0 to 0
            val cols = ((limitW + gap) / (w + gap)).coerceAtLeast(0)
            val rows = ((limitH + gap) / (h + gap)).coerceAtLeast(0)
            return cols to rows
        }

        val normal = fit(photo.width, photo.height)
        val rotated = fit(photo.height, photo.width)
        val useRotated = rotated.first * rotated.second > normal.first * normal.second
        val cols: Int
        val rows: Int
        if (useRotated) {
            cols = rotated.first
            rows = rotated.second
        } else {
            cols = normal.first
            rows = normal.second
        }

        val sheet = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val drawable = if (useRotated) {
            Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, Matrix().apply { postRotate(90f) }, true)
        } else {
            photo
        }
        try {
            val cellW = drawable.width
            val cellH = drawable.height
            val safeCols = cols.coerceAtLeast(1)
            val safeRows = rows.coerceAtLeast(1)
            val blockW = safeCols * cellW + (safeCols - 1) * gap
            val blockH = safeRows * cellH + (safeRows - 1) * gap
            val startX = ((width - blockW) / 2).coerceAtLeast(0)
            val startY = ((height - blockH) / 2).coerceAtLeast(0)
            for (row in 0 until safeRows) {
                for (col in 0 until safeCols) {
                    val left = startX + col * (cellW + gap)
                    val top = startY + row * (cellH + gap)
                    if (left + cellW > width || top + cellH > height) continue
                    canvas.drawBitmap(
                        drawable,
                        null,
                        RectF(left.toFloat(), top.toFloat(), (left + cellW).toFloat(), (top + cellH).toFloat()),
                        paint,
                    )
                }
            }
        } catch (error: Throwable) {
            sheet.recycle()
            throw error
        } finally {
            if (drawable !== photo) drawable.recycle()
            photo.recycle()
        }
        return sheet
    }

    private fun buildCollage(
        resolver: ContentResolver,
        inputs: List<Uri>,
        spec: CollageSpec,
    ): Bitmap {
        val selected = inputs.take(4)
        val bitmaps = selected.map { decode(resolver, it, COLLAGE_PIXELS, COLLAGE_EDGE) }
        try {
            val dimensions = collageDimensions(selected.size, spec)
            val width = dimensions.first
            val height = dimensions.second
            val canvasBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            canvasBitmap.eraseColor(Color.WHITE)
            val canvas = Canvas(canvasBitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val columns = when (spec.layout) {
                Layout.HORIZONTAL -> selected.size
                Layout.VERTICAL -> 1
                Layout.GRID -> if (selected.size <= 2) selected.size else 2
            }.coerceAtLeast(1)
            val gap = spec.gapPx.coerceIn(0, COLLAGE_MAX_GAP)
            bitmaps.forEachIndexed { index, bitmap ->
                val column = index % columns
                val row = index / columns
                val left = gap + column * (COLLAGE_CELL + gap)
                val top = gap + row * (COLLAGE_CELL + gap)
                val scale = min(
                    COLLAGE_CELL.toFloat() / bitmap.width,
                    COLLAGE_CELL.toFloat() / bitmap.height,
                )
                val drawWidth = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
                val drawHeight = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
                val destination = RectF(
                    left + (COLLAGE_CELL - drawWidth) / 2f,
                    top + (COLLAGE_CELL - drawHeight) / 2f,
                    left + (COLLAGE_CELL + drawWidth) / 2f,
                    top + (COLLAGE_CELL + drawHeight) / 2f,
                )
                canvas.drawBitmap(bitmap, null as Rect?, destination, paint)
            }
            return canvasBitmap
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    private fun collageDimensions(count: Int, spec: CollageSpec): Pair<Int, Int> {
        val safeCount = count.coerceIn(1, 4)
        val columns = when (spec.layout) {
            Layout.HORIZONTAL -> safeCount
            Layout.VERTICAL -> 1
            Layout.GRID -> if (safeCount <= 2) safeCount else 2
        }.coerceAtLeast(1)
        val rows = ceil(safeCount.toDouble() / columns).toInt().coerceAtLeast(1)
        val gap = spec.gapPx.coerceIn(0, COLLAGE_MAX_GAP)
        val width = columns * COLLAGE_CELL + (columns + 1) * gap
        val height = rows * COLLAGE_CELL + (rows + 1) * gap
        return width.coerceAtMost(MAX_EDGE) to height.coerceAtMost(MAX_EDGE)
    }

    /**
     * 长图拼接：所有图片按同一宽度（纵向）或同一高度（横向）等比缩放，
     * 再按顺序排列。先算最终尺寸再分配 Canvas，避免先建一张超大图。
     */
    private fun buildLongImage(
        resolver: ContentResolver,
        inputs: List<Uri>,
        spec: LongImageSpec,
    ): Bitmap {
        val selected = inputs.take(8)
        require(selected.size >= 2) { "长图拼接至少需要 2 张图片" }
        val bitmaps = selected.map { decode(resolver, it, LONG_IMAGE_PIXELS, LONG_IMAGE_EDGE) }
        try {
            val gap = spec.gapPx.coerceIn(0, 120).toDouble()
            val count = bitmaps.size
            val rawWidth: Double
            val rawHeight: Double
            val scale: Double
            if (spec.layout == LongLayout.VERTICAL) {
                val targetWidth = bitmaps.maxOf { it.width }.toDouble()
                val heights = bitmaps.map { it.height.toDouble() * targetWidth / it.width.toDouble() }
                rawWidth = targetWidth
                rawHeight = heights.sum() + gap * (count - 1)
                scale = min(
                    1.0,
                    min(
                        MAX_EDGE.toDouble() / rawWidth,
                        MAX_EDGE.toDouble() / rawHeight,
                    ).coerceAtMost(sqrt(MAX_PIXELS.toDouble() / (rawWidth * rawHeight))),
                )
                val canvasWidth = (rawWidth * scale).roundToInt().coerceIn(1, MAX_EDGE)
                val canvasHeight = (rawHeight * scale).roundToInt().coerceIn(1, MAX_EDGE)
                val result = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
                result.eraseColor(spec.background)
                val canvas = Canvas(result)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                var y = 0f
                bitmaps.forEachIndexed { index, bitmap ->
                    val height = (heights[index] * scale).toFloat()
                    val destination = RectF(0f, y, canvasWidth.toFloat(), y + height)
                    canvas.drawBitmap(bitmap, null as Rect?, destination, paint)
                    y += height + (gap * scale).toFloat()
                }
                return result
            } else {
                val targetHeight = bitmaps.maxOf { it.height }.toDouble()
                val widths = bitmaps.map { it.width.toDouble() * targetHeight / it.height.toDouble() }
                rawWidth = widths.sum() + gap * (count - 1)
                rawHeight = targetHeight
                scale = min(
                    1.0,
                    min(
                        MAX_EDGE.toDouble() / rawWidth,
                        MAX_EDGE.toDouble() / rawHeight,
                    ).coerceAtMost(sqrt(MAX_PIXELS.toDouble() / (rawWidth * rawHeight))),
                )
                val canvasWidth = (rawWidth * scale).roundToInt().coerceIn(1, MAX_EDGE)
                val canvasHeight = (rawHeight * scale).roundToInt().coerceIn(1, MAX_EDGE)
                val result = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
                result.eraseColor(spec.background)
                val canvas = Canvas(result)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                var x = 0f
                bitmaps.forEachIndexed { index, bitmap ->
                    val width = (widths[index] * scale).toFloat()
                    val destination = RectF(x, 0f, x + width, canvasHeight.toFloat())
                    canvas.drawBitmap(bitmap, null as Rect?, destination, paint)
                    x += width + (gap * scale).toFloat()
                }
                return result
            }
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    /** 文字水印：支持九宫格位置、旋转、平铺；绘制到独立 Bitmap 后再编码。 */
    private fun addWatermark(bitmap: Bitmap, spec: WatermarkSpec): Bitmap {
        require(spec.text.isNotBlank()) { "水印文字不能为空" }
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.color
            alpha = (spec.opacity.coerceIn(0.05f, 1f) * 255f).roundToInt()
            textSize = (min(bitmap.width, bitmap.height) * spec.sizePercent.coerceIn(1f, 20f) / 100f)
                .coerceIn(12f, 260f)
            typeface = Typeface.DEFAULT
        }
        val metrics = paint.fontMetrics
        val textWidth = paint.measureText(spec.text)
        val textHeight = metrics.descent - metrics.ascent
        val margin = min(bitmap.width, bitmap.height) * 0.04f
        if (spec.tile) {
            val stepX = (textWidth * 1.6f).coerceAtLeast(1f)
            val stepY = (textHeight * 2.6f).coerceAtLeast(1f)
            var top = margin
            while (top < bitmap.height) {
                var left = margin
                while (left < bitmap.width) {
                    drawWatermarkText(canvas, paint, metrics, spec.text, left, top, spec.rotation)
                    left += stepX
                }
                top += stepY
            }
        } else {
            val (left, top) = watermarkPosition(
                spec.position,
                bitmap.width,
                bitmap.height,
                textWidth,
                textHeight,
                margin,
            )
            drawWatermarkText(canvas, paint, metrics, spec.text, left, top, spec.rotation)
        }
        bitmap.recycle()
        return result
    }

    private fun drawWatermarkText(
        canvas: Canvas,
        paint: Paint,
        metrics: Paint.FontMetrics,
        text: String,
        left: Float,
        top: Float,
        rotation: Float,
    ) {
        val baseline = top - metrics.ascent
        canvas.save()
        canvas.rotate(rotation, left + paint.measureText(text) / 2f, top + (metrics.descent - metrics.ascent) / 2f)
        canvas.drawText(text, left, baseline, paint)
        canvas.restore()
    }

    private fun watermarkPosition(
        position: String,
        width: Int,
        height: Int,
        textWidth: Float,
        textHeight: Float,
        margin: Float,
    ): Pair<Float, Float> = when (position) {
        "TOP_LEFT" -> margin to margin
        "TOP_CENTER" -> (width - textWidth) / 2f to margin
        "TOP_RIGHT" -> width - margin - textWidth to margin
        "CENTER_LEFT" -> margin to (height - textHeight) / 2f
        "CENTER_RIGHT" -> width - margin - textWidth to (height - textHeight) / 2f
        "BOTTOM_LEFT" -> margin to height - margin - textHeight
        "BOTTOM_CENTER" -> (width - textWidth) / 2f to height - margin - textHeight
        "BOTTOM_RIGHT" -> width - margin - textWidth to height - margin - textHeight
        else -> (width - textWidth) / 2f to (height - textHeight) / 2f
    }

    @Suppress("DEPRECATION")
    private fun applyExif(file: File, spec: ExifSpec) {
        val exif = ExifInterface(file.absolutePath)
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        spec.dateTimeOriginal.trim().takeIf { it.isNotEmpty() }?.let { value ->
            require(EXIF_DATE_PATTERN.matches(value)) { "拍摄时间格式应为 yyyy:MM:dd HH:mm:ss" }
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, value)
            exif.setAttribute(ExifInterface.TAG_DATETIME, value)
        }
        spec.make.trim().takeIf { it.isNotEmpty() }?.let {
            exif.setAttribute(ExifInterface.TAG_MAKE, it)
        }
        spec.model.trim().takeIf { it.isNotEmpty() }?.let {
            exif.setAttribute(ExifInterface.TAG_MODEL, it)
        }
        spec.software.trim().takeIf { it.isNotEmpty() }?.let {
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, it)
        }
        spec.description.trim().takeIf { it.isNotEmpty() }?.let {
            exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, it)
        }
        val latitude = spec.latitude
        val longitude = spec.longitude
        if (latitude != null || longitude != null) {
            val safeLatitude = requireNotNull(latitude) { "GPS 经纬度必须同时填写" }
            val safeLongitude = requireNotNull(longitude) { "GPS 经纬度必须同时填写" }
            require(safeLatitude in -90.0..90.0) { "GPS 纬度必须在 -90 到 90 之间" }
            require(safeLongitude in -180.0..180.0) { "GPS 经度必须在 -180 到 180 之间" }
            exif.setLatLong(safeLatitude, safeLongitude)
        }
        exif.saveAttributes()
    }

    @Suppress("DEPRECATION")
    private fun encode(bitmap: Bitmap, format: Format, quality: Int, output: OutputStream): Long {
        val counted = ImageCountingOutputStream(output)
        val flattened = if (format == Format.JPEG && bitmap.hasAlpha()) flattenOnWhite(bitmap) else bitmap
        try {
            val compressFormat = when (format) {
                Format.JPEG -> Bitmap.CompressFormat.JPEG
                Format.PNG -> Bitmap.CompressFormat.PNG
                Format.WEBP -> if (Build.VERSION.SDK_INT >= 30) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    Bitmap.CompressFormat.WEBP
                }
            }
            val safeQuality = if (format == Format.PNG) 100 else quality.coerceIn(1, 100)
            check(flattened.compress(compressFormat, safeQuality, counted)) { "图片编码失败" }
        } finally {
            if (flattened !== bitmap) flattened.recycle()
        }
        return counted.count
    }

    private fun flattenOnWhite(bitmap: Bitmap): Bitmap {
        val flattened = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flattened)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        return flattened
    }
}

private class ImageCountingOutputStream(output: OutputStream) : FilterOutputStream(output) {
    var count: Long = 0L
        private set

    override fun write(value: Int) {
        out.write(value)
        count++
    }

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        out.write(buffer, offset, length)
        count += length.toLong()
    }
}
