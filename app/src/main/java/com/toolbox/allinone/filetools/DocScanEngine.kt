package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FilterOutputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * 文档扫描：把相册图片按页做轻量图像增强，再合成为多页 PDF。
 *
 * 这不是相机文档扫描器：不做自动边缘识别、透视矫正或 OCR。
 * 所有处理本地完成，逐页解码/编码，避免一次把所有原图载入内存。
 */
object DocScanEngine {
    private const val MAX_PIXELS = 4_000_000L
    private const val MAX_EDGE = 3000

    enum class Filter(val label: String, val hint: String) {
        ORIGINAL("原图", "只压缩，不改颜色"),
        GRAY("灰度", "去掉纸张偏色，适合文字页"),
        ENHANCE("增强", "提高对比度与亮度，压暗阴影"),
        BW("黑白", "阈值二值化，适合印刷体"),
    }

    enum class Paper(val label: String) {
        A4("A4"),
        LETTER("Letter"),
        IMAGE("适应图片"),
    }

    data class Options(
        val filter: Filter = Filter.ENHANCE,
        val paper: Paper = Paper.A4,
        val edgeTrimPercent: Float = 0f,
        val quality: Int = 85,
    )

    data class Result(val pages: Int, val bytes: Long)

    suspend fun exportPdf(
        resolver: ContentResolver,
        images: List<Uri>,
        options: Options,
        output: OutputStream,
    ): Result = withContext(Dispatchers.IO) {
        require(images.isNotEmpty()) { "请先选择至少 1 张图片" }
        require(images.size <= 20) { "一次最多导出 20 页" }
        val document = PDDocument()
        try {
            document.documentInformation.title = "清风扫描"
            document.documentInformation.creator = "清风工具箱"
            images.forEachIndexed { index, uri ->
                var bitmap = decode(resolver, uri)
                bitmap = applyFilter(bitmap, options.filter)
                bitmap = trim(bitmap, options.edgeTrimPercent)
                try {
                    val pageRect = pageRect(options.paper, bitmap)
                    val page = PDPage(pageRect)
                    document.addPage(page)
                    val opaque = flattenOnWhite(bitmap)
                    val image = JPEGFactory.createFromImage(document, opaque, (options.quality / 100f).coerceIn(0.4f, 1f))
                    if (opaque !== bitmap) opaque.recycle()
                    val margin = if (options.paper == Paper.IMAGE) 0f else 18f
                    val availableWidth = (pageRect.width - margin * 2f).coerceAtLeast(1f)
                    val availableHeight = (pageRect.height - margin * 2f).coerceAtLeast(1f)
                    val scale = min(availableWidth / image.width.toFloat(), availableHeight / image.height.toFloat())
                    val drawWidth = image.width * scale
                    val drawHeight = image.height * scale
                    PDPageContentStream(document, page).use { content ->
                        content.drawImage(
                            image,
                            (pageRect.width - drawWidth) / 2f,
                            (pageRect.height - drawHeight) / 2f,
                            drawWidth,
                            drawHeight,
                        )
                    }
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            }
            val counted = CountingOutputStream(output)
            document.save(counted)
            Result(images.size, counted.count)
        } finally {
            runCatching { document.close() }
        }
    }

    private fun pageRect(paper: Paper, bitmap: Bitmap): PDRectangle = when (paper) {
        Paper.A4 -> PDRectangle(595.28f, 841.89f)
        Paper.LETTER -> PDRectangle(612f, 792f)
        Paper.IMAGE -> {
            val longSide = max(bitmap.width, bitmap.height).toFloat().coerceAtLeast(1f)
            val scale = 1440f / longSide
            PDRectangle(bitmap.width * scale, bitmap.height * scale)
        }
    }

    private fun decode(resolver: ContentResolver, uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: error("无法读取图片")
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "图片格式无效" }
        val requiredScale = maxOf(
            1.0,
            bounds.outWidth.toDouble() / MAX_EDGE,
            bounds.outHeight.toDouble() / MAX_EDGE,
            kotlin.math.sqrt(bounds.outWidth.toLong() * bounds.outHeight.toLong() / MAX_PIXELS.toDouble()),
        )
        var sample = 1
        while (sample < requiredScale && sample <= (1 shl 28)) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("图片解码失败")
        return applyOrientation(decoded, readOrientation(resolver, uri))
    }

    private fun applyFilter(source: Bitmap, filter: Filter): Bitmap {
        if (filter == Filter.ORIGINAL) return source
        if (filter == Filter.BW) {
            val width = source.width
            val height = source.height
            val pixels = IntArray(width * height)
            source.getPixels(pixels, 0, width, 0, 0, width, height)
            for (index in pixels.indices) {
                val color = pixels[index]
                val luminance = 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)
                val value = if (luminance >= 168f) 255 else 0
                pixels[index] = Color.rgb(value, value, value)
            }
            val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            output.setPixels(pixels, 0, width, 0, 0, width, height)
            source.recycle()
            return output
        }
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(
            when (filter) {
                Filter.GRAY -> ColorMatrix().apply { setSaturation(0f) }
                Filter.ENHANCE -> ColorMatrix(
                    floatArrayOf(
                        1.35f, 0f, 0f, 0f, 8f,
                        0f, 1.35f, 0f, 0f, 8f,
                        0f, 0f, 1.35f, 0f, 8f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
                else -> ColorMatrix()
            },
        )
        canvas.drawBitmap(source, 0f, 0f, paint)
        source.recycle()
        return output
    }

    private fun trim(source: Bitmap, percent: Float): Bitmap {
        val safe = percent.coerceIn(0f, 12f)
        if (safe <= 0.01f) return source
        val cutX = (source.width * safe / 100f).toInt().coerceIn(0, source.width / 4)
        val cutY = (source.height * safe / 100f).toInt().coerceIn(0, source.height / 4)
        val width = source.width - cutX * 2
        val height = source.height - cutY * 2
        if (width <= 0 || height <= 0) return source
        val output = Bitmap.createBitmap(source, cutX, cutY, width, height)
        if (output !== source) source.recycle()
        return output
    }

    private fun flattenOnWhite(source: Bitmap): Bitmap {
        if (!source.hasAlpha()) return source
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, 0f, 0f, null)
        return output
    }

    private fun readOrientation(resolver: ContentResolver, uri: Uri): Int = runCatching {
        resolver.openInputStream(uri)?.use { input ->
            ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        if (orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED) return bitmap
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private class CountingOutputStream(output: OutputStream) : FilterOutputStream(output) {
        var count: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }
    }
}
