package com.toolbox.allinone.filetools

import org.apache.poi.hslf.usermodel.HSLFSlideShow
import org.apache.poi.hslf.usermodel.HSLFTextParagraph
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.hwpf.extractor.WordExtractor
import org.apache.poi.ss.usermodel.DataFormatter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

data class OfficeExtractResult(
    val kind: String,
    val sheets: List<OfficeSheet> = emptyList(),
    val text: String = "",
)

data class OfficeSheet(val name: String, val rows: List<List<String>>)

/**
 * R77 / 开源清单 #39：Apache POI 6.0.0（poi + poi-scratchpad，Apache-2.0）薄封装。
 * 仅覆盖旧版二进制格式 .xls / .doc / .ppt；OOXML（.xlsx/.docx/.pptx）需 poi-ooxml，
 * 不在本清单依赖内，页面中会显式提示而非假装支持。
 */
object OfficeLegacyEngine {
    private const val MAX_ROWS_PER_SHEET = 500
    private const val MAX_COLS = 40

    fun extract(fileName: String, bytes: ByteArray): OfficeExtractResult {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "xls" -> readXls(bytes)
            "doc" -> readDoc(bytes)
            "ppt" -> readPpt(bytes)
            else -> throw IllegalArgumentException("仅支持 .xls / .doc / .ppt（旧版二进制 Office 格式）")
        }
    }

    private fun readXls(bytes: ByteArray): OfficeExtractResult {
        HSSFWorkbook(ByteArrayInputStream(bytes)).use { workbook ->
            val formatter = DataFormatter()
            val sheets = ArrayList<OfficeSheet>()
            for (i in 0 until workbook.numberOfSheets) {
                val sheet = workbook.getSheetAt(i)
                val rows = ArrayList<List<String>>()
                val lastRow = minOf(sheet.lastRowNum, MAX_ROWS_PER_SHEET - 1)
                for (r in 0..lastRow) {
                    val row = sheet.getRow(r) ?: continue
                    val lastCol = minOf(row.lastCellNum.toInt().coerceAtLeast(0), MAX_COLS)
                    val cells = ArrayList<String>(lastCol)
                    for (c in 0 until lastCol) {
                        cells.add(formatter.formatCellValue(row.getCell(c)))
                    }
                    rows.add(cells)
                }
                sheets.add(OfficeSheet(sheet.sheetName, rows))
            }
            return OfficeExtractResult(kind = "Excel 97-2003 (.xls)", sheets = sheets)
        }
    }

    private fun readDoc(bytes: ByteArray): OfficeExtractResult {
        WordExtractor(ByteArrayInputStream(bytes)).use { extractor ->
            return OfficeExtractResult(kind = "Word 97-2003 (.doc)", text = extractor.text.orEmpty())
        }
    }

    private fun readPpt(bytes: ByteArray): OfficeExtractResult {
        HSLFSlideShow(ByteArrayInputStream(bytes)).use { show ->
            val sb = StringBuilder()
            show.slides.forEachIndexed { index, slide ->
                sb.append("— 第 ${index + 1} 页 —\n")
                val paragraphs = slide.textParagraphs.flatten()
                sb.append(HSLFTextParagraph.getText(paragraphs).orEmpty())
                sb.append("\n\n")
            }
            return OfficeExtractResult(kind = "PowerPoint 97-2003 (.ppt)", text = sb.toString().trim())
        }
    }

    /** 解析带引号与逗号的简单 CSV，生成真正的 BIFF8 .xls 字节。 */
    fun csvToXls(csv: String, sheetName: String = "Sheet1"): ByteArray {
        require(csv.isNotBlank()) { "CSV 内容为空" }
        val rows = parseCsv(csv)
        require(rows.size <= 65_535) { "CSV 行数超过 .xls 单表上限 65535 行" }
        HSSFWorkbook().use { workbook ->
            val safeName = sheetName.trim().ifBlank { "Sheet1" }.take(31).replace(Regex("[\\\\/?*\\[\\]:]"), "_")
            val sheet = workbook.createSheet(safeName)
            rows.forEachIndexed { r, cells ->
                val row = sheet.createRow(r)
                cells.forEachIndexed { c, value -> row.createCell(c).setCellValue(value) }
            }
            val out = ByteArrayOutputStream()
            workbook.write(out)
            return out.toByteArray()
        }
    }

    private fun parseCsv(input: String): List<List<String>> {
        val result = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        row.add(cell.toString())
                        cell.setLength(0)
                    }
                    '\r' -> Unit
                    '\n' -> {
                        row.add(cell.toString())
                        cell.setLength(0)
                        result.add(row)
                        row = ArrayList()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString())
            result.add(row)
        }
        return result
    }
}
