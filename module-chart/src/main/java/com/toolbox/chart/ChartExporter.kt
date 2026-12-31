package com.toolbox.chart

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Environment
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 本地生成分享卡片，不依赖联网服务。Android 10+ 直接使用 MediaStore 写入 Download。 */
object ChartExporter {
    fun renderShareCard(context: Context, dataset: ChartDataset, periodTitle: String): Bitmap {
        val width = 1080
        val height = 680
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(24, 28, 32)
            textSize = 52f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(92, 101, 112)
            textSize = 30f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        }
        canvas.drawText(dataset.title, 64f, 92f, titlePaint)
        canvas.drawText("$periodTitle · ${SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())}", 64f, 142f, metaPaint)
        drawDataset(canvas, dataset, 64f, 190f, width - 128f, 400f)
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(115, 122, 130)
            textSize = 24f
        }
        canvas.drawText("清风工具箱 · 本地统计", 64f, 635f, footer)
        return bitmap
    }

    fun saveToDownloads(context: Context, bitmap: Bitmap, displayName: String): Result<String> = runCatching {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, if (displayName.endsWith(".png", true)) displayName else "$displayName.png")
            put(MediaStore.Downloads.MIME_TYPE, "image/png")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/清风工具箱/photos")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("无法创建 Download 文件")
        try {
            resolver.openOutputStream(uri)?.use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
                ?: error("无法写入图片")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
        uri.toString()
    }

    private fun drawDataset(canvas: Canvas, dataset: ChartDataset, left: Float, top: Float, width: Float, height: Float) {
        when {
            dataset.line != null -> drawLine(canvas, dataset.line.points, left, top, width, height)
            dataset.bars.isNotEmpty() -> drawBars(canvas, dataset.bars, left, top, width, height)
            dataset.pie.isNotEmpty() -> drawPie(canvas, dataset.pie, left + width / 2f, top + height / 2f, minOf(width, height) * 0.34f)
            dataset.heat.isNotEmpty() -> drawHeat(canvas, dataset.heat, left, top, width, height)
            dataset.progress != null -> drawProgress(canvas, dataset.progress, left, top, width)
            else -> Unit
        }
    }

    private fun drawLine(canvas: Canvas, points: List<ChartPoint>, left: Float, top: Float, width: Float, height: Float) {
        if (points.isEmpty()) return
        val max = points.maxOf { it.value }.coerceAtLeast(1.0)
        val min = points.minOf { it.value }
        val range = (max - min).coerceAtLeast(1.0)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(0, 120, 145); strokeWidth = 8f; style = Paint.Style.STROKE }
        val path = android.graphics.Path()
        points.forEachIndexed { index, point ->
            val x = left + if (points.size == 1) width / 2f else width * index / (points.size - 1)
            val y = top + height - ((point.value - min) / range).toFloat() * height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            canvas.drawCircle(x, y, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paint.color; style = Paint.Style.FILL })
        }
        canvas.drawPath(path, paint)
    }

    private fun drawBars(canvas: Canvas, entries: List<ChartBarEntry>, left: Float, top: Float, width: Float, height: Float) {
        if (entries.isEmpty()) return
        val max = entries.maxOf { it.value }.coerceAtLeast(1.0)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(53, 107, 201) }
        val slot = width / entries.size
        entries.forEachIndexed { index, entry ->
            val barH = (entry.value / max).toFloat() * height
            val barW = slot * 0.58f
            val x = left + index * slot + (slot - barW) / 2f
            canvas.drawRoundRect(x, top + height - barH, x + barW, top + height, 18f, 18f, paint)
        }
    }

    private fun drawPie(canvas: Canvas, slices: List<ChartPieSlice>, cx: Float, cy: Float, radius: Float) {
        val total = slices.sumOf { it.value }.coerceAtLeast(1.0)
        val colors = intArrayOf(0xFF00788F.toInt(), 0xFF356BC9.toInt(), 0xFF7B56C1.toInt(), 0xFF238A63.toInt(), 0xFFBF5B13.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        var start = -90f
        slices.forEachIndexed { index, slice ->
            paint.color = colors[index % colors.size]
            val sweep = (slice.value / total * 360f).toFloat()
            canvas.drawArc(cx - radius, cy - radius, cx + radius, cy + radius, start, sweep, true, paint)
            start += sweep
        }
    }

    private fun drawHeat(canvas: Canvas, cells: List<ChartHeatCell>, left: Float, top: Float, width: Float, height: Float) {
        val max = cells.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
        val gap = 10f
        val cellW = (width - gap * 6) / 7f
        val cellH = (height - gap * 4) / 5f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        cells.sortedBy { it.timestamp }.takeLast(35).forEachIndexed { index, cell ->
            val alpha = (40 + (215 * (cell.value / max).coerceIn(0.1, 1.0))).toInt()
            paint.color = (alpha shl 24) or 0x00788F
            val x = left + (index % 7) * (cellW + gap)
            val y = top + (index / 7) * (cellH + gap)
            canvas.drawRoundRect(x, y, x + cellW, y + cellH, 16f, 16f, paint)
        }
    }

    private fun drawProgress(canvas: Canvas, progress: ChartProgress, left: Float, top: Float, width: Float) {
        val ratio = if (progress.max <= 0) 0.0 else (progress.value / progress.max).coerceIn(0.0, 1.0)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE1E5E9.toInt() }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00788F.toInt() }
        canvas.drawRoundRect(left, top + 150f, left + width, top + 190f, 20f, 20f, track)
        canvas.drawRoundRect(left, top + 150f, left + width * ratio.toFloat(), top + 190f, 20f, 20f, fill)
    }
}
