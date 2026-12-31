package com.toolbox.allinone.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * 听歌报告分享图：纯 Android Canvas 在本地绘制 1080x1440 图片，
 * 保存到应用 cache/logs/music_report/ 后通过既有 FileProvider 交给系统分享面板。
 */
object MusicReportImage {
    const val WIDTH = 1080
    const val HEIGHT = 1440

    private val COLOR_BG_TOP = 0xFF14151C.toInt()
    private val COLOR_BG_BOTTOM = 0xFF0B0C11.toInt()
    private val COLOR_CARD = 0xFF1D1F2A.toInt()
    private val COLOR_CARD_LINE = 0xFF303342.toInt()
    private val COLOR_INK = 0xFFF5F3EE.toInt()
    private val COLOR_MUTED = 0xFFA9ABBA.toInt()
    private val COLOR_ACCENT = 0xFFE9BE73.toInt()

    fun renderToFile(context: Context, report: MusicReport): File {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            drawBackground(canvas)
            drawHeader(canvas, report)
            drawSummary(canvas, report)
            drawTopTracks(canvas, report)
            drawTopArtists(canvas, report)
            drawHighlights(canvas, report)
            drawFooter(canvas)

            val dir = File(File(context.cacheDir, "logs"), "music_report").apply { mkdirs() }
            val file = File(
                dir,
                "music_report_${report.period.name.lowercase(Locale.ROOT)}_${report.range.endMs}.png",
            )
            dir.listFiles()?.forEach { old ->
                if (old.isFile && old.name != file.name) {
                    runCatching { old.delete() }
                }
            }
            FileOutputStream(file).use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            }
            return file
        } finally {
            bitmap.recycle()
        }
    }

    fun shareIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun drawBackground(canvas: Canvas) {
        val bg = Paint().apply {
            isAntiAlias = true
            shader = LinearGradient(
                0f,
                0f,
                0f,
                HEIGHT.toFloat(),
                intArrayOf(COLOR_BG_TOP, COLOR_BG_BOTTOM),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bg)
        val glow = Paint().apply {
            isAntiAlias = true
            color = COLOR_ACCENT
            alpha = 26
        }
        canvas.drawCircle(920f, 120f, 260f, glow)
        val card = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
            color = COLOR_CARD
        }
        canvas.drawRoundRect(44f, 44f, WIDTH - 44f, HEIGHT - 44f, 52f, 52f, card)
        val line = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = COLOR_CARD_LINE
        }
        canvas.drawRoundRect(44f, 44f, WIDTH - 44f, HEIGHT - 44f, 52f, 52f, line)
    }

    private fun drawHeader(canvas: Canvas, report: MusicReport) {
        val kicker = paint(COLOR_ACCENT, 27f, bold = true)
        canvas.drawText("QINGFENG MUSIC · 听歌报告", 92f, 138f, kicker)
        val accentLine = Paint().apply {
            isAntiAlias = true
            color = COLOR_ACCENT
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(92f, 166f, 236f, 166f, accentLine)

        drawFitted(canvas, report.range.label, 92f, 242f, 820f, paint(COLOR_INK, 62f, bold = true))
        drawFitted(
            canvas,
            "${report.period.label}度听歌回顾 · 较 ${report.previousRange.label} · ${report.changeText}",
            92f,
            296f,
            850f,
            paint(COLOR_MUTED, 27f),
        )

        val bigNumber = "${report.minutes}"
        val bigPaint = paint(COLOR_INK, 154f, bold = true)
        canvas.drawText(bigNumber, 92f, 478f, bigPaint)
        val unitX = 92f + bigPaint.measureText(bigNumber) + 20f
        canvas.drawText(MusicReportText.MINUTES_UNIT, unitX, 452f, paint(COLOR_MUTED, 40f))
        canvas.drawText(
            report.changeText,
            unitX,
            492f,
            paint(if (report.changeKind == "flat") COLOR_MUTED else COLOR_ACCENT, 26f, bold = true),
        )
    }

    private fun drawSummary(canvas: Canvas, report: MusicReport) {
        val divider = Paint().apply {
            isAntiAlias = true
            color = COLOR_CARD_LINE
            strokeWidth = 2f
        }
        canvas.drawLine(92f, 548f, WIDTH - 92f, 548f, divider)
        val columns = listOf(
            MusicReportText.PLAYS to "${report.plays} 次",
            MusicReportText.ACTIVE_DAYS to "${report.activeDays} 天",
            MusicReportText.TRACKS to "${report.trackCount} 首",
            MusicReportText.ARTISTS to "${report.artistCount} 位",
        )
        val colWidth = (WIDTH - 184f) / 4f
        columns.forEachIndexed { index, (label, value) ->
            val x = 92f + index * colWidth
            drawFitted(canvas, label, x, 600f, colWidth - 12f, paint(COLOR_MUTED, 23f))
            drawFitted(canvas, value, x, 650f, colWidth - 12f, paint(COLOR_INK, 36f, bold = true))
        }
    }

    private fun drawTopTracks(canvas: Canvas, report: MusicReport) {
        canvas.drawText(MusicReportText.TOP_TRACKS, 92f, 748f, paint(COLOR_INK, 34f, bold = true))
        val items = report.topTracks.take(3)
        if (items.isEmpty()) {
            canvas.drawText("—", 92f, 810f, paint(COLOR_MUTED, 28f))
            return
        }
        items.forEachIndexed { index, item ->
            val baseline = 812f + index * 62f
            canvas.drawText(
                "${index + 1}",
                92f,
                baseline,
                paint(COLOR_ACCENT, 30f, bold = true),
            )
            val titleX = 134f
            val playsText = "${item.plays} 次"
            val playsPaint = paint(COLOR_MUTED, 26f)
            val playsWidth = playsPaint.measureText(playsText)
            drawFitted(
                canvas,
                if (item.subtitle.isBlank()) item.name else "${item.name} · ${item.subtitle}",
                titleX,
                baseline,
                WIDTH - 92f - titleX - playsWidth - 30f,
                paint(COLOR_INK, 29f, bold = index == 0),
            )
            canvas.drawText(playsText, WIDTH - 92f - playsWidth, baseline, playsPaint)
        }
    }

    private fun drawTopArtists(canvas: Canvas, report: MusicReport) {
        canvas.drawText(MusicReportText.TOP_ARTISTS, 92f, 1000f, paint(COLOR_INK, 34f, bold = true))
        val items = report.topArtists.take(3)
        if (items.isEmpty()) {
            canvas.drawText("—", 92f, 1062f, paint(COLOR_MUTED, 28f))
            return
        }
        items.forEachIndexed { index, item ->
            val baseline = 1062f + index * 54f
            canvas.drawText(
                "${index + 1}",
                92f,
                baseline,
                paint(COLOR_ACCENT, 28f, bold = true),
            )
            val playsText = "${item.plays} 次"
            val playsPaint = paint(COLOR_MUTED, 25f)
            val playsWidth = playsPaint.measureText(playsText)
            drawFitted(
                canvas,
                item.name,
                134f,
                baseline,
                WIDTH - 92f - 134f - playsWidth - 30f,
                paint(COLOR_INK, 28f, bold = index == 0),
            )
            canvas.drawText(playsText, WIDTH - 92f - playsWidth, baseline, playsPaint)
        }
    }

    private fun drawHighlights(canvas: Canvas, report: MusicReport) {
        val divider = Paint().apply {
            isAntiAlias = true
            color = COLOR_CARD_LINE
            strokeWidth = 2f
        }
        canvas.drawLine(92f, 1180f, WIDTH - 92f, 1180f, divider)
        val leftX = 92f
        val rightX = 566f
        val colWidth = 450f
        drawFitted(
            canvas,
            MusicReportText.FIRST_TRACK,
            leftX,
            1230f,
            colWidth,
            paint(COLOR_MUTED, 22f),
        )
        drawFitted(
            canvas,
            report.firstTrack?.let { if (it.subtitle.isBlank()) it.name else "《${it.name}》· ${it.subtitle}" } ?: "—",
            leftX,
            1272f,
            colWidth,
            paint(COLOR_INK, 27f, bold = true),
        )
        drawFitted(
            canvas,
            MusicReportText.PEAK_DAY,
            rightX,
            1230f,
            colWidth,
            paint(COLOR_MUTED, 22f),
        )
        drawFitted(
            canvas,
            report.peakDay?.let { "${it.label} · ${it.plays} 次" } ?: "—",
            rightX,
            1272f,
            colWidth,
            paint(COLOR_INK, 27f, bold = true),
        )
        drawFitted(
            canvas,
            MusicReportText.LATEST_NIGHT,
            leftX,
            1326f,
            colWidth,
            paint(COLOR_MUTED, 22f),
        )
        drawFitted(
            canvas,
            report.latestNightText,
            leftX,
            1368f,
            colWidth,
            paint(COLOR_INK, 27f, bold = true),
        )
        drawFitted(
            canvas,
            MusicReportText.MOST_REPEATED,
            rightX,
            1326f,
            colWidth,
            paint(COLOR_MUTED, 22f),
        )
        drawFitted(canvas, report.repeatText, rightX, 1368f, colWidth, paint(COLOR_INK, 27f, bold = true))
    }

    private fun drawFooter(canvas: Canvas) {
        val footer = paint(COLOR_MUTED, 22f)
        footer.textAlign = Paint.Align.CENTER
        canvas.drawText(MusicReportText.SHARE_FOOTER, WIDTH / 2f, 1412f, footer)
    }

    private fun paint(color: Int, size: Float, bold: Boolean = false): Paint =
        Paint().apply {
            isAntiAlias = true
            this.color = color
            textSize = size
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

    private fun drawFitted(
        canvas: Canvas,
        text: String,
        x: Float,
        baseline: Float,
        maxWidth: Float,
        paint: Paint,
    ) {
        var fitted = text
        if (paint.measureText(fitted) > maxWidth) {
            val ellipsis = "…"
            while (fitted.length > 1 && paint.measureText(fitted + ellipsis) > maxWidth) {
                fitted = fitted.dropLast(1)
            }
            fitted += ellipsis
        }
        canvas.drawText(fitted, x, baseline, paint)
    }
}