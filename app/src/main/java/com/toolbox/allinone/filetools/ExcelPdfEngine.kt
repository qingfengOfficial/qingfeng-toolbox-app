package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 把 .xlsx 工作表按页面栅格化后写入 PDF。
 *
 * 使用 Android Canvas 绘制中文，避免 PDFBox 标准字体缺少 CJK 字形；
 * 因此导出的表格文字是图片，不可复制/检索，但版式、边框、底色和分页稳定。
 */
object ExcelPdfEngine {
    private const val HEADER_HEIGHT = 14f
    private const val FOOTER_HEIGHT = 12f
    private const val MAX_PAGES = 300
    private const val EXPORT_DPI = 150
    private const val PREVIEW_DPI = 96

    enum class Paper(val label: String, val width: Float, val height: Float) {
        A4("A4", 595.28f, 841.89f),
        LETTER("Letter", 612f, 792f),
    }

    data class Options(
        val paper: Paper = Paper.A4,
        val landscape: Boolean = false,
        val marginMm: Int = 12,
        val scalePercent: Int = 100,
        val repeatHeader: Boolean = true,
        val gridlines: Boolean = true,
    )

    data class LayoutInfo(
        val pages: List<IntRange>,
        val scale: Float,
        val pageWidth: Float,
        val pageHeight: Float,
        val margin: Float,
        val contentTop: Float,
        val contentHeight: Float,
        val columnX: FloatArray,
        val rowHeights: FloatArray,
    ) {
        val pageCount: Int get() = pages.size
    }

    data class ExportResult(val pageCount: Int, val bytes: Long)

    fun layout(sheet: ExcelWorkbookReader.Sheet, options: Options): LayoutInfo {
        val pageWidth = if (options.landscape) options.paper.height else options.paper.width
        val pageHeight = if (options.landscape) options.paper.width else options.paper.height
        val margin = options.marginMm.coerceIn(5, 30) * 72f / 25.4f
        val contentWidth = max(24f, pageWidth - margin * 2)
        val contentHeight = max(24f, pageHeight - margin * 2 - HEADER_HEIGHT - FOOTER_HEIGHT)
        val totalWidth = sheet.colWidths.sum().coerceAtLeast(1f)
        val fitScale = contentWidth / totalWidth
        val requested = options.scalePercent.coerceIn(30, 200) / 100f
        val scale = min(requested, fitScale).coerceIn(0.12f, 2.5f)
        val heights = FloatArray(sheet.rowCount) { index ->
            max(10f, sheet.rowHeights.getOrElse(index) { 15f } * scale)
        }
        val columnX = FloatArray(sheet.columnCount + 1)
        var x = 0f
        for (i in 0 until sheet.columnCount) {
            columnX[i] = x
            x += sheet.colWidths.getOrElse(i) { 64f } * scale
        }
        columnX[sheet.columnCount] = x

        val pages = mutableListOf<IntRange>()
        var start = 0
        if (sheet.rowCount == 0) {
            pages += 0 until 0
        } else {
            while (start < sheet.rowCount) {
                var y = 0f
                if (options.repeatHeader && start > 0) y += heights[0]
                var end = start
                while (end < sheet.rowCount) {
                    val h = heights[end]
                    if (end > start && y + h > contentHeight + 0.01f) break
                    y += h
                    end++
                    if (end == start + 1 && y > contentHeight) break
                }
                if (end == start) end = start + 1
                pages += start until end
                start = end
                if (pages.size > MAX_PAGES) {
                    error("分页超过 $MAX_PAGES 页，请减少行数或调低缩放比例")
                }
            }
        }
        return LayoutInfo(
            pages = pages,
            scale = scale,
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            margin = margin,
            contentTop = margin + HEADER_HEIGHT,
            contentHeight = contentHeight,
            columnX = columnX,
            rowHeights = heights,
        )
    }

    fun preview(
        sheet: ExcelWorkbookReader.Sheet,
        options: Options,
        pageIndex: Int = 0,
    ): Bitmap {
        val layout = layout(sheet, options)
        val safeIndex = pageIndex.coerceIn(0, max(0, layout.pageCount - 1))
        return renderPage(sheet, options, layout, safeIndex, PREVIEW_DPI)
    }

    suspend fun export(
        resolver: ContentResolver,
        uri: Uri,
        workbook: ExcelWorkbookReader.Workbook,
        sheetIndex: Int,
        options: Options,
    ): ExportResult = withContext(Dispatchers.IO) {
        val sheet = workbook.sheets.getOrNull(sheetIndex) ?: error("工作表不存在")
        val layout = layout(sheet, options)
        val document = PDDocument()
        try {
            layout.pages.forEachIndexed { index, _ ->
                val bitmap = renderPage(sheet, options, layout, index, EXPORT_DPI)
                try {
                    val page = PDPage(PDRectangle(layout.pageWidth, layout.pageHeight))
                    document.addPage(page)
                    val image = JPEGFactory.createFromImage(document, bitmap, 0.9f)
                    PDPageContentStream(document, page).use { stream ->
                        stream.drawImage(image, 0f, 0f, layout.pageWidth, layout.pageHeight)
                    }
                } finally {
                    bitmap.recycle()
                }
            }
            var bytes = 0L
            resolver.openOutputStream(uri, "w")?.use { output ->
                val counter = CountingOutputStream(output)
                document.save(counter)
                bytes = counter.count
            } ?: error("无法创建 PDF 文件")
            ExportResult(layout.pageCount, bytes)
        } finally {
            runCatching { document.close() }
        }
    }

    private class CountingOutputStream(private val target: OutputStream) : OutputStream() {
        var count: Long = 0

        override fun write(b: Int) {
            target.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            target.write(b, off, len)
            count += len
        }

        override fun flush() {
            target.flush()
        }

        override fun close() {
            target.close()
        }
    }

    private fun renderPage(
        sheet: ExcelWorkbookReader.Sheet,
        options: Options,
        layout: LayoutInfo,
        pageIndex: Int,
        dpi: Int,
    ): Bitmap {
        val pxPerPt = dpi / 72f
        val width = (layout.pageWidth * pxPerPt).roundToInt().coerceAtLeast(1)
        val height = (layout.pageHeight * pxPerPt).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.save()
        canvas.scale(pxPerPt, pxPerPt)
        drawPageHeader(canvas, sheet, layout, pageIndex)
        val range = layout.pages.getOrNull(pageIndex) ?: (0 until 0)
        var y = layout.contentTop
        if (options.repeatHeader && range.first > 0 && sheet.rowCount > 0) {
            drawRow(canvas, sheet, options, layout, 0, y)
            y += layout.rowHeights[0]
        }
        val end = min(range.last + 1, sheet.rowCount)
        for (row in range.first until end) {
            drawRow(canvas, sheet, options, layout, row, y)
            y += layout.rowHeights.getOrElse(row) { 15f * layout.scale }
        }
        canvas.restore()
        return bitmap
    }

    private fun drawPageHeader(
        canvas: Canvas,
        sheet: ExcelWorkbookReader.Sheet,
        layout: LayoutInfo,
        pageIndex: Int,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 120, 120)
            textSize = 8f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        canvas.drawText(sheet.name, layout.margin, layout.margin + 8f, paint)
        val right = "Excel 转 PDF"
        canvas.drawText(right, layout.pageWidth - layout.margin - paint.measureText(right), layout.margin + 8f, paint)
        val footer = "第 ${pageIndex + 1} / ${layout.pageCount} 页"
        canvas.drawText(footer, layout.pageWidth / 2f - paint.measureText(footer) / 2f, layout.pageHeight - layout.margin + 8f, paint)
    }

    private fun drawRow(
        canvas: Canvas,
        sheet: ExcelWorkbookReader.Sheet,
        options: Options,
        layout: LayoutInfo,
        row: Int,
        top: Float,
    ) {
        val rowCells = sheet.rows.getOrNull(row) ?: return
        val rowHeight = layout.rowHeights.getOrElse(row) { 15f * layout.scale }
        for (col in rowCells.indices) {
            val cell = rowCells.getOrNull(col) ?: continue
            if (cell.covered) continue
            val left = layout.margin + layout.columnX.getOrElse(col) { 0f }
            val right = layout.margin + layout.columnX.getOrElse(min(col + cell.colSpan, sheet.columnCount)) { 0f }
            val width = right - left
            if (width <= 0.2f) continue
            var h = 0f
            val rowEnd = min(row + cell.rowSpan, sheet.rowCount)
            for (r in row until rowEnd) h += layout.rowHeights.getOrElse(r) { 15f * layout.scale }
            if (h <= 0.2f) h = rowHeight
            drawCell(canvas, sheet, options, layout, cell, left, top, width, h)
        }
    }

    private fun drawCell(
        canvas: Canvas,
        sheet: ExcelWorkbookReader.Sheet,
        options: Options,
        layout: LayoutInfo,
        cell: ExcelWorkbookReader.Cell,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
    ) {
        val style = cell.style
        val rect = RectF(left, top, left + width, top + height)
        style.fill?.let {
            if (it ushr 24 != 0) {
                val paint = Paint().apply { color = it; this.style = Paint.Style.FILL }
                canvas.drawRect(rect, paint)
            }
        }
        drawBorders(canvas, style, rect, options.gridlines)
        if (cell.text.isBlank()) return

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.font.color
            textSize = style.font.size.coerceIn(6f, max(6f, min(22f, height * 0.72f)))
            typeface = Typeface.create(
                "sans-serif",
                when {
                    style.font.bold && style.font.italic -> Typeface.BOLD_ITALIC
                    style.font.bold -> Typeface.BOLD
                    style.font.italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                },
            )
        }
        val padding = 2f
        val availableWidth = width - padding * 2
        val availableHeight = height - padding
        if (availableWidth <= 1f || availableHeight <= 1f) return
        val lines = wrapText(cell.text.take(2000), paint, availableWidth)
        if (lines.isEmpty()) return
        val metrics = paint.fontMetrics
        val lineHeight = (metrics.descent - metrics.ascent + 0.8f).coerceAtLeast(1f)
        val maxLines = max(1, (availableHeight / lineHeight).toInt())
        val visible = if (lines.size > maxLines) {
            lines.take(maxLines).toMutableList().also { list ->
                list[list.lastIndex] = ellipsize(list.last(), paint, availableWidth)
            }
        } else lines
        val textHeight = visible.size * lineHeight
        val startBaseline = when (style.vertical.uppercase()) {
            "CENTER", "MIDDLE" -> top + padding + (availableHeight - textHeight) / 2f - metrics.ascent
            "TOP" -> top + padding - metrics.ascent
            else -> top + height - padding - textHeight - metrics.descent + lineHeight
        }
        val align = when {
            style.horizontal.equals("CENTER", true) || style.horizontal.equals("CENTER_CONTINUOUS", true) -> Paint.Align.CENTER
            style.horizontal.equals("RIGHT", true) -> Paint.Align.RIGHT
            style.horizontal.equals("GENERAL", true) && cell.numeric != null -> Paint.Align.RIGHT
            else -> Paint.Align.LEFT
        }
        paint.textAlign = align
        val textX = when (align) {
            Paint.Align.CENTER -> left + width / 2f
            Paint.Align.RIGHT -> left + width - padding
            else -> left + padding
        }
        canvas.save()
        canvas.clipRect(rect)
        visible.forEachIndexed { index, line ->
            canvas.drawText(line, textX, startBaseline + index * lineHeight, paint)
        }
        canvas.restore()
    }

    private fun drawBorders(
        canvas: Canvas,
        style: ExcelWorkbookReader.CellStyle,
        rect: RectF,
        gridlines: Boolean,
    ) {
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(216, 216, 216)
            strokeWidth = 0.35f
            this.style = Paint.Style.STROKE
        }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.style = Paint.Style.STROKE }
        fun line(side: ExcelWorkbookReader.BorderSide, x1: Float, y1: Float, x2: Float, y2: Float, fallback: Boolean) {
            if (side.width > 0f) {
                border.color = side.color
                border.strokeWidth = side.width.coerceIn(0.25f, 2.2f)
                canvas.drawLine(x1, y1, x2, y2, border)
            } else if (fallback) {
                canvas.drawLine(x1, y1, x2, y2, grid)
            }
        }
        line(style.border.top, rect.left, rect.top, rect.right, rect.top, gridlines)
        line(style.border.bottom, rect.left, rect.bottom, rect.right, rect.bottom, gridlines)
        line(style.border.left, rect.left, rect.top, rect.left, rect.bottom, gridlines)
        line(style.border.right, rect.right, rect.top, rect.right, rect.bottom, gridlines)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            if (paragraph.isEmpty()) {
                result += ""
                return@forEach
            }
            var line = StringBuilder()
            for (ch in paragraph) {
                val candidate = line.toString() + ch
                if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                    result += line.toString()
                    line = StringBuilder().append(ch)
                } else {
                    line.append(ch)
                }
            }
            if (line.isNotEmpty()) result += line.toString()
        }
        return result
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val suffix = "…"
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + suffix) > maxWidth) end--
        return text.substring(0, end) + suffix
    }
}
