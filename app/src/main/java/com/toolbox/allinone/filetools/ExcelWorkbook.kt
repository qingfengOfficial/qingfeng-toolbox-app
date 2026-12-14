package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 轻量 OOXML（.xlsx）读取器。
 *
 * 只读取单元格值、常用样式、列宽/行高、合并单元格和缓存公式值；
 * 不执行宏，不解析图表、图片、批注、透视表和条件格式。
 */
object ExcelWorkbookReader {
    private const val MAX_ENTRY_BYTES = 24 * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 80 * 1024 * 1024
    private const val MAX_ROWS = 5000
    private const val MAX_COLS = 100
    private const val MAX_CELLS = 200_000
    private const val REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    data class FontStyle(
        val size: Float = 11f,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val color: Int = 0xFF000000.toInt(),
    )

    data class BorderSide(val width: Float = 0f, val color: Int = 0xFF000000.toInt())

    data class BorderStyle(
        val left: BorderSide = BorderSide(),
        val right: BorderSide = BorderSide(),
        val top: BorderSide = BorderSide(),
        val bottom: BorderSide = BorderSide(),
    )

    data class CellStyle(
        val font: FontStyle = FontStyle(),
        val fill: Int? = null,
        val border: BorderStyle = BorderStyle(),
        val horizontal: String = "GENERAL",
        val vertical: String = "BOTTOM",
        val wrap: Boolean = false,
        val numberFormat: String? = null,
        val numFmtId: Int = 0,
    )

    data class Cell(
        val text: String,
        val numeric: Double? = null,
        val style: CellStyle = CellStyle(),
        val formula: String? = null,
        val colSpan: Int = 1,
        val rowSpan: Int = 1,
        val covered: Boolean = false,
    )

    data class MergeRange(val top: Int, val bottom: Int, val left: Int, val right: Int)

    data class Sheet(
        val name: String,
        val rows: List<List<Cell?>>,
        val colWidths: List<Float>,
        val rowHeights: List<Float>,
        val merges: List<MergeRange>,
        val defaultRowHeight: Float,
    ) {
        val rowCount: Int get() = rows.size
        val columnCount: Int get() = colWidths.size
        val usedRows: Int by lazy { rows.indexOfLast { row -> row.any { it != null } } + 1 }
        val usedColumns: Int by lazy { rows.maxOfOrNull { row -> row.indexOfLast { it != null } + 1 } ?: 0 }
    }

    data class Workbook(
        val fileName: String,
        val sheets: List<Sheet>,
        val date1904: Boolean,
    )

    private data class SheetRef(val name: String, val target: String)

    private data class Xf(
        var numFmtId: Int = 0,
        var fontId: Int = 0,
        var fillId: Int = 0,
        var borderId: Int = 0,
        var horizontal: String = "GENERAL",
        var vertical: String = "BOTTOM",
        var wrap: Boolean = false,
    )

    private data class RawCell(val row: Int, val col: Int, val cell: Cell)

    suspend fun load(resolver: ContentResolver, uri: Uri): Workbook = withContext(Dispatchers.IO) {
        val name = displayName(resolver, uri)
        val entries = readEntries(resolver, uri)
        val workbookBytes = entries["xl/workbook.xml"]
            ?: error("不是有效的 .xlsx：缺少 workbook.xml（.xls 暂不支持）")
        val rels = entries["xl/_rels/workbook.xml.rels"]?.let(::parseRelationships).orEmpty()
        val (sheetRefs, date1904) = parseWorkbook(workbookBytes)
        require(sheetRefs.isNotEmpty()) { "工作簿没有工作表" }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val styles = entries["xl/styles.xml"]?.let(::parseStyles) ?: listOf(CellStyle())
        val sheets = sheetRefs.mapIndexed { index, ref ->
            val path = resolvePath("xl", rels[ref.target] ?: ref.target)
            val bytes = entries[path]
                ?: entries["xl/worksheets/sheet${index + 1}.xml"]
                ?: error("找不到工作表「${ref.name}」")
            parseSheet(bytes, ref.name, sharedStrings, styles, date1904)
        }
        Workbook(name, sheets, date1904)
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull().orEmpty().ifBlank { uri.lastPathSegment.orEmpty().ifBlank { "工作簿.xlsx" } }

    private fun readEntries(resolver: ContentResolver, uri: Uri): Map<String, ByteArray> {
        val map = linkedMapOf<String, ByteArray>()
        var total = 0
        var count = 0
        resolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(BufferedInputStream(raw)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    count++
                    if (count > 2500) error("工作簿条目过多，已停止读取")
                    val path = entry.name.replace('\\', '/')
                    if (path == "EncryptedPackage" || path == "EncryptionInfo") {
                        error("加密工作簿暂不支持，请先在 Excel 中另存为未加密的 .xlsx")
                    }
                    if (isRelevant(path)) {
                        val bytes = zip.readLimited(MAX_ENTRY_BYTES)
                        total += bytes.size
                        if (total > MAX_TOTAL_BYTES) error("工作簿解压后超过 80 MB，已停止读取")
                        map[path] = bytes
                    }
                    zip.closeEntry()
                }
            }
        } ?: error("无法打开文件")
        return map
    }

    private fun isRelevant(path: String): Boolean =
        path == "xl/workbook.xml" ||
            path == "xl/_rels/workbook.xml.rels" ||
            path == "xl/sharedStrings.xml" ||
            path == "xl/styles.xml" ||
            (path.startsWith("xl/worksheets/") && path.endsWith(".xml"))

    private fun InputStream.readLimited(limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read <= 0) break
            total += read
            if (total > limit) error("工作簿内单个 XML 超过 24 MB，已停止读取")
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun parser(bytes: ByteArray): XmlPullParser =
        XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }

    private fun attr(p: XmlPullParser, name: String): String? = p.getAttributeValue(null, name)

    private fun attrNs(p: XmlPullParser, ns: String, name: String): String? {
        for (i in 0 until p.attributeCount) {
            if (p.getAttributeNamespace(i) == ns && p.getAttributeName(i) == name) return p.getAttributeValue(i)
        }
        return null
    }

    private fun readElementText(p: XmlPullParser, tag: String): String {
        val builder = StringBuilder()
        var event = p.next()
        while (true) {
            when (event) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.ENTITY_REF -> builder.append(p.text)
                XmlPullParser.END_TAG -> if (p.name == tag) break
                XmlPullParser.END_DOCUMENT -> break
            }
            event = p.next()
        }
        return builder.toString()
    }

    private fun parseWorkbook(bytes: ByteArray): Pair<List<SheetRef>, Boolean> {
        val sheets = mutableListOf<SheetRef>()
        var date1904 = false
        val p = parser(bytes)
        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (p.name) {
                    "workbookPr" -> date1904 = attr(p, "date1904") == "1" || attr(p, "date1904") == "true"
                    "sheet" -> {
                        val name = attr(p, "name") ?: "Sheet${sheets.size + 1}"
                        val target = attrNs(p, REL_NS, "id") ?: attr(p, "r:id")
                        if (!target.isNullOrBlank()) sheets += SheetRef(name, target)
                    }
                }
            }
            event = p.next()
        }
        return sheets to date1904
    }

    private fun parseRelationships(bytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val p = parser(bytes)
        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && p.name == "Relationship") {
                val id = attr(p, "Id")
                val target = attr(p, "Target")
                if (!id.isNullOrBlank() && !target.isNullOrBlank()) result[id] = target
            }
            event = p.next()
        }
        return result
    }

    private fun resolvePath(base: String, target: String): String {
        val combined = if (target.startsWith("/")) target.trimStart('/') else "$base/$target"
        val stack = mutableListOf<String>()
        combined.split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
                else -> stack += part
            }
        }
        return stack.joinToString("/")
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val p = parser(bytes)
        var event = p.eventType
        var inItem = false
        val builder = StringBuilder()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "si" -> {
                        inItem = true
                        builder.setLength(0)
                    }
                    "t" -> if (inItem) builder.append(readElementText(p, "t"))
                }
                XmlPullParser.END_TAG -> if (p.name == "si" && inItem) {
                    strings += builder.toString()
                    inItem = false
                }
            }
            event = p.next()
        }
        return strings
    }

    private fun parseStyles(bytes: ByteArray): List<CellStyle> {
        val fonts = mutableListOf<FontStyle>()
        val fills = mutableListOf<Int?>()
        val borders = mutableListOf<BorderStyle>()
        val numFmts = mutableMapOf<Int, String>()
        val xfs = mutableListOf<Xf>()

        var currentFont: FontStyle? = null
        var currentFill: Int? = null
        var currentBorder: BorderStyle? = null
        var currentXf: Xf? = null
        var side: String? = null
        var sideWidth = 0f
        var sideColor = 0xFF000000.toInt()
        var inCellXfs = false

        val p = parser(bytes)
        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "numFmt" -> {
                        val id = attr(p, "numFmtId")?.toIntOrNull()
                        val code = attr(p, "formatCode")
                        if (id != null && code != null) numFmts[id] = code
                    }
                    "font" -> currentFont = FontStyle()
                    "b" -> currentFont = currentFont?.copy(bold = true)
                    "i" -> currentFont = currentFont?.copy(italic = true)
                    "sz" -> currentFont = currentFont?.copy(size = attr(p, "val")?.toFloatOrNull() ?: 11f)
                    "color" -> {
                        val color = colorOf(attr(p, "rgb"))
                        if (color != null) {
                            if (side != null) sideColor = color
                            else currentFont = currentFont?.copy(color = color)
                        }
                    }
                    "fill" -> currentFill = null
                    "patternFill" -> if (attr(p, "patternType") == "solid") currentFill = currentFill
                    "fgColor" -> colorOf(attr(p, "rgb"))?.let { currentFill = it }
                    "border" -> currentBorder = BorderStyle()
                    "left", "right", "top", "bottom" -> {
                        side = p.name
                        sideWidth = 0f
                        sideColor = 0xFF000000.toInt()
                    }
                    "style" -> if (side != null) {
                        sideWidth = when (attr(p, "val")) {
                            "thin" -> 0.5f
                            "medium" -> 1.1f
                            "thick" -> 1.8f
                            "hair" -> 0.25f
                            else -> 0f
                        }
                    }
                    "cellXfs" -> inCellXfs = true
                    "xf" -> if (inCellXfs) {
                        currentXf = Xf(
                            numFmtId = attr(p, "numFmtId")?.toIntOrNull() ?: 0,
                            fontId = attr(p, "fontId")?.toIntOrNull() ?: 0,
                            fillId = attr(p, "fillId")?.toIntOrNull() ?: 0,
                            borderId = attr(p, "borderId")?.toIntOrNull() ?: 0,
                        )
                    }
                    "alignment" -> currentXf?.let { xf ->
                        currentXf = xf.copy(
                            horizontal = attr(p, "horizontal") ?: xf.horizontal,
                            vertical = attr(p, "vertical") ?: xf.vertical,
                            wrap = attr(p, "wrapText") == "1" || attr(p, "wrapText") == "true",
                        )
                    }
                }
                XmlPullParser.END_TAG -> when (p.name) {
                    "font" -> currentFont?.let {
                        fonts += it
                        currentFont = null
                    }
                    "fill" -> {
                        fills += currentFill
                        currentFill = null
                    }
                    "left", "right", "top", "bottom" -> {
                        val b = currentBorder ?: BorderStyle()
                        val borderSide = BorderSide(sideWidth, sideColor)
                        currentBorder = when (side) {
                            "left" -> b.copy(left = borderSide)
                            "right" -> b.copy(right = borderSide)
                            "top" -> b.copy(top = borderSide)
                            "bottom" -> b.copy(bottom = borderSide)
                            else -> b
                        }
                        side = null
                    }
                    "border" -> currentBorder?.let {
                        borders += it
                        currentBorder = null
                    }
                    "xf" -> currentXf?.let {
                        if (inCellXfs) xfs += it
                        currentXf = null
                    }
                    "cellXfs" -> inCellXfs = false
                }
            }
            event = p.next()
        }

        if (xfs.isEmpty()) return listOf(CellStyle())
        return xfs.map { xf ->
            CellStyle(
                font = fonts.getOrElse(xf.fontId) { FontStyle() },
                fill = fills.getOrNull(xf.fillId),
                border = borders.getOrElse(xf.borderId) { BorderStyle() },
                horizontal = xf.horizontal,
                vertical = xf.vertical,
                wrap = xf.wrap,
                numberFormat = numFmts[xf.numFmtId] ?: builtInNumberFormat(xf.numFmtId),
                numFmtId = xf.numFmtId,
            )
        }
    }

    private fun builtInNumberFormat(id: Int): String? = when (id) {
        0 -> null
        1 -> "0"
        2 -> "0.00"
        3 -> "#,##0"
        4 -> "#,##0.00"
        5 -> "$#,##0"
        6 -> "$#,##0.00"
        7 -> "$#,##0.00"
        8 -> "$#,##0.00"
        9 -> "0%"
        10 -> "0.00%"
        14 -> "m/d/yyyy"
        15 -> "d-mmm-yy"
        16 -> "d-mmm"
        17 -> "mmm-yy"
        18 -> "h:mm AM/PM"
        19 -> "h:mm:ss AM/PM"
        20 -> "h:mm"
        21 -> "h:mm:ss"
        22 -> "m/d/yyyy h:mm"
        45 -> "mm:ss"
        46 -> "[h]:mm:ss"
        47 -> "mmss.0"
        49 -> "@"
        else -> null
    }

    private fun parseSheet(
        bytes: ByteArray,
        name: String,
        sharedStrings: List<String>,
        styles: List<CellStyle>,
        date1904: Boolean,
    ): Sheet {
        val rawCells = mutableListOf<RawCell>()
        val merges = mutableListOf<MergeRange>()
        val colWidths = mutableMapOf<Int, Float>()
        val rowHeights = mutableMapOf<Int, Float>()
        var defaultRowHeight = 15f
        var maxRow = -1
        var maxCol = -1
        var currentRow = 0
        var currentCol = 0
        var inRow = false
        var inCell = false
        var cellRow = 0
        var cellCol = 0
        var cellType = ""
        var cellStyleId = 0
        var cellFormula: String? = null
        val value = StringBuilder()
        val inlineText = StringBuilder()

        val p = parser(bytes)
        var event = p.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "sheetFormatPr" -> defaultRowHeight = attr(p, "defaultRowHeight")?.toFloatOrNull() ?: 15f
                    "col" -> {
                        val min = attr(p, "min")?.toIntOrNull() ?: 0
                        val max = attr(p, "max")?.toIntOrNull() ?: min
                        val width = attr(p, "width")?.toFloatOrNull() ?: 8.43f
                        for (col in min..max) {
                            if (col in 1..MAX_COLS) colWidths[col - 1] = ((width * 7f + 5f) * 0.75f).coerceIn(10f, 180f)
                        }
                    }
                    "row" -> {
                        currentRow = (attr(p, "r")?.toIntOrNull() ?: (currentRow + 1)) - 1
                        if (currentRow < 0) currentRow = 0
                        if (currentRow >= MAX_ROWS) error("工作表超过 5000 行，已停止读取")
                        attr(p, "ht")?.toFloatOrNull()?.let { rowHeights[currentRow] = it.coerceIn(8f, 300f) }
                        inRow = true
                    }
                    "c" -> if (inRow) {
                        val ref = attr(p, "r")
                        val parsed = ref?.let(::parseCellRef)
                        if (parsed != null) {
                            cellRow = parsed.first
                            cellCol = parsed.second
                        } else {
                            cellRow = currentRow
                            cellCol = currentCol
                        }
                        currentCol = cellCol + 1
                        if (cellRow >= MAX_ROWS || cellCol >= MAX_COLS) {
                            inCell = false
                        } else {
                            cellType = attr(p, "t").orEmpty()
                            cellStyleId = attr(p, "s")?.toIntOrNull() ?: 0
                            cellFormula = null
                            value.setLength(0)
                            inlineText.setLength(0)
                            inCell = true
                        }
                    }
                    "f" -> if (inCell) cellFormula = readElementText(p, "f")
                    "v" -> if (inCell) value.append(readElementText(p, "v"))
                    "t" -> if (inCell) inlineText.append(readElementText(p, "t"))
                    "mergeCell" -> attr(p, "ref")?.let { ref ->
                        val parts = ref.split(':')
                        if (parts.size == 2) {
                            val a = parseCellRef(parts[0])
                            val b = parseCellRef(parts[1])
                            if (a != null && b != null) {
                                merges += MergeRange(
                                    top = min(a.first, b.first),
                                    bottom = max(a.first, b.first),
                                    left = min(a.second, b.second),
                                    right = max(a.second, b.second),
                                )
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> when (p.name) {
                    "c" -> if (inCell) {
                        val text = when (cellType) {
                            "s" -> value.toString().toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                            "inlineStr" -> inlineText.toString()
                            "str" -> value.toString()
                            "b" -> if (value.toString() == "1") "TRUE" else "FALSE"
                            "e" -> value.toString()
                            "d" -> value.toString()
                            else -> value.toString()
                        }
                        val numeric = if (cellType == "s" || cellType == "inlineStr" || cellType == "str" || cellType == "e" || cellType == "d") {
                            null
                        } else {
                            value.toString().toDoubleOrNull()
                        }
                        val style = styles.getOrElse(cellStyleId.coerceAtLeast(0)) { styles.firstOrNull() ?: CellStyle() }
                        val display = if (numeric != null) formatNumber(numeric, style, date1904) else text
                        if (rawCells.size >= MAX_CELLS) error("单元格超过 20 万个，已停止读取")
                        rawCells += RawCell(cellRow, cellCol, Cell(display, numeric, style, cellFormula))
                        maxRow = max(maxRow, cellRow)
                        maxCol = max(maxCol, cellCol)
                        inCell = false
                    }
                    "row" -> inRow = false
                }
            }
            event = p.next()
        }

        merges.forEach {
            maxRow = max(maxRow, it.bottom)
            maxCol = max(maxCol, it.right)
        }
        if (maxRow < 0) maxRow = 0
        if (maxCol < 0) maxCol = 0
        maxRow = min(maxRow, MAX_ROWS - 1)
        maxCol = min(maxCol, MAX_COLS - 1)

        val rows = MutableList(maxRow + 1) { MutableList<Cell?>(maxCol + 1) { null } }
        rawCells.forEach { raw ->
            if (raw.row <= maxRow && raw.col <= maxCol) rows[raw.row][raw.col] = raw.cell
        }
        merges.forEach { merge ->
            val top = merge.top.coerceIn(0, maxRow)
            val bottom = merge.bottom.coerceIn(0, maxRow)
            val left = merge.left.coerceIn(0, maxCol)
            val right = merge.right.coerceIn(0, maxCol)
            if (bottom > top || right > left) {
                val current = rows[top][left] ?: Cell("", style = styles.firstOrNull() ?: CellStyle())
                rows[top][left] = current.copy(colSpan = right - left + 1, rowSpan = bottom - top + 1)
                for (r in top..bottom) {
                    for (c in left..right) {
                        if (r == top && c == left) continue
                        rows[r][c] = Cell("", covered = true, style = current.style)
                    }
                }
            }
        }

        evaluateFormulas(rows, date1904)

        val widths = List(maxCol + 1) { index -> colWidths[index] ?: 48f }
        val heights = List(maxRow + 1) { index -> rowHeights[index] ?: defaultRowHeight }
        return Sheet(
            name = name,
            rows = rows,
            colWidths = widths,
            rowHeights = heights,
            merges = merges,
            defaultRowHeight = defaultRowHeight,
        )
    }

    /**
     * 只处理算术和 SUM/AVERAGE/MIN/MAX/COUNT/COUNTA 这类基础公式。
     * Excel 生成的文件通常带缓存值；没有缓存时才走到这里。
     */
    private fun evaluateFormulas(rows: List<MutableList<Cell?>>, date1904: Boolean) {
        val cache = mutableMapOf<Long, Double?>()
        val visiting = mutableSetOf<Long>()
        for (r in rows.indices) {
            for (c in rows[r].indices) {
                val cell = rows[r][c] ?: continue
                if (cell.covered || cell.formula.isNullOrBlank() || cell.numeric != null || cell.text.isNotBlank()) continue
                val value = evalCell(rows, r, c, cache, visiting)
                if (value != null) {
                    rows[r][c] = cell.copy(numeric = value, text = formatNumber(value, cell.style, date1904))
                } else {
                    rows[r][c] = cell.copy(text = "=" + cell.formula.trim().removePrefix("="))
                }
            }
        }
    }

    private fun evalCell(
        rows: List<MutableList<Cell?>>,
        row: Int,
        col: Int,
        cache: MutableMap<Long, Double?>,
        visiting: MutableSet<Long>,
    ): Double? {
        val key = (row.toLong() shl 32) or (col.toLong() and 0xFFFFFFFFL)
        if (cache.containsKey(key)) return cache[key]
        val cell = rows.getOrNull(row)?.getOrNull(col) ?: return null
        if (cell.numeric != null) return cell.numeric
        val formula = cell.formula?.trim()?.removePrefix("=")?.takeIf { it.isNotBlank() } ?: return null
        if (!visiting.add(key)) return null
        val value = runCatching {
            FormulaParser(formula, rows, cache, visiting).parse()
        }.getOrNull()
        visiting.remove(key)
        cache[key] = value
        return value
    }

    private class FormulaParser(
        private val source: String,
        private val rows: List<MutableList<Cell?>>,
        private val cache: MutableMap<Long, Double?>,
        private val visiting: MutableSet<Long>,
    ) {
        private var index = 0

        fun parse(): Double? {
            val value = expression() ?: return null
            skipSpaces()
            return if (index == source.length) value else null
        }

        private fun expression(): Double? {
            var value = term() ?: return null
            while (true) {
                skipSpaces()
                val op = source.getOrNull(index)
                if (op != '+' && op != '-') return value
                index++
                val right = term() ?: return null
                value = if (op == '+') value + right else value - right
            }
        }

        private fun term(): Double? {
            var value = factor() ?: return null
            while (true) {
                skipSpaces()
                val op = source.getOrNull(index)
                if (op != '*' && op != '/') return value
                index++
                val right = factor() ?: return null
                if (op == '/' && right == 0.0) return null
                value = if (op == '*') value * right else value / right
            }
        }

        private fun factor(): Double? {
            skipSpaces()
            if (index >= source.length) return null
            val ch = source[index]
            if (ch == '+') {
                index++
                return factor()
            }
            if (ch == '-') {
                index++
                return factor()?.let { -it }
            }
            if (ch == '(') {
                index++
                val value = expression() ?: return null
                skipSpaces()
                if (source.getOrNull(index) != ')') return null
                index++
                return value
            }
            if (ch.isDigit() || ch == '.') {
                val start = index
                while (index < source.length && (source[index].isDigit() || source[index] == '.')) index++
                return source.substring(start, index).toDoubleOrNull()
            }
            if (ch.isLetter() || ch == '$') {
                val start = index
                while (index < source.length && (source[index].isLetterOrDigit() || source[index] == '$')) index++
                val token = source.substring(start, index)
                skipSpaces()
                if (source.getOrNull(index) == '(') {
                    return function(token.uppercase(Locale.US))
                }
                val ref = parseCellRef(token) ?: return null
                return resolveCell(ref.first, ref.second)
            }
            return null
        }

        private fun function(name: String): Double? {
            if (source.getOrNull(index) != '(') return null
            index++
            val values = mutableListOf<Double>()
            val textCounts = mutableListOf<Int>()
            skipSpaces()
            if (source.getOrNull(index) == ')') {
                index++
                return when (name) {
                    "SUM", "COUNT", "COUNTA" -> 0.0
                    else -> null
                }
            }
            while (true) {
                skipSpaces()
                val range = readRange()
                if (range != null) {
                    var count = 0
                    for (r in range.first.first..range.second.first) {
                        for (c in range.first.second..range.second.second) {
                            val cell = rows.getOrNull(r)?.getOrNull(c) ?: continue
                            val v = resolveCell(r, c)
                            if (v != null) values += v
                            if (cell.text.isNotBlank() || cell.numeric != null) count++
                        }
                    }
                    textCounts += count
                } else {
                    val value = expression() ?: return null
                    values += value
                    textCounts += 1
                }
                skipSpaces()
                when (source.getOrNull(index)) {
                    ',' -> index++
                    ')' -> {
                        index++
                        break
                    }
                    else -> return null
                }
            }
            return when (name) {
                "SUM" -> values.sum()
                "AVERAGE" -> if (values.isEmpty()) null else values.average()
                "MIN" -> values.minOrNull()
                "MAX" -> values.maxOrNull()
                "COUNT" -> values.size.toDouble()
                "COUNTA" -> textCounts.sum().toDouble()
                else -> null
            }
        }

        private fun readRange(): Pair<Pair<Int, Int>, Pair<Int, Int>>? {
            val save = index
            skipSpaces()
            val start = readRef()
            if (start == null) {
                index = save
                return null
            }
            skipSpaces()
            if (source.getOrNull(index) != ':') {
                index = save
                return null
            }
            index++
            val end = readRef()
            if (end == null) {
                index = save
                return null
            }
            return (min(start.first, end.first) to min(start.second, end.second)) to
                (max(start.first, end.first) to max(start.second, end.second))
        }

        private fun readRef(): Pair<Int, Int>? {
            skipSpaces()
            val start = index
            if (source.getOrNull(index) == '$') index++
            val lettersStart = index
            while (index < source.length && source[index].isLetter()) index++
            if (index == lettersStart) {
                index = start
                return null
            }
            if (source.getOrNull(index) == '$') index++
            val digitsStart = index
            while (index < source.length && source[index].isDigit()) index++
            if (index == digitsStart) {
                index = start
                return null
            }
            return parseCellRef(source.substring(start, index))
        }

        private fun resolveCell(row: Int, col: Int): Double? {
            val cell = rows.getOrNull(row)?.getOrNull(col) ?: return null
            if (cell.numeric != null) return cell.numeric
            val formula = cell.formula?.trim()?.removePrefix("=")?.takeIf { it.isNotBlank() } ?: return null
            val key = (row.toLong() shl 32) or (col.toLong() and 0xFFFFFFFFL)
            if (cache.containsKey(key)) return cache[key]
            if (!visiting.add(key)) return null
            val value = runCatching { FormulaParser(formula, rows, cache, visiting).parse() }.getOrNull()
            visiting.remove(key)
            cache[key] = value
            return value
        }

        private fun skipSpaces() {
            while (index < source.length && source[index].isWhitespace()) index++
        }
    }

    private fun parseCellRef(ref: String): Pair<Int, Int>? {
        val clean = ref.replace("$", "").uppercase(Locale.US)
        val match = Regex("^([A-Z]+)(\\d+)$").find(clean) ?: return null
        var col = 0
        for (ch in match.groupValues[1]) {
            col = col * 26 + (ch - 'A' + 1)
        }
        val row = match.groupValues[2].toIntOrNull() ?: return null
        if (col <= 0 || row <= 0) return null
        return (row - 1) to (col - 1)
    }

    private fun colorOf(rgb: String?): Int? {
        if (rgb.isNullOrBlank()) return null
        val hex = rgb.removePrefix("#").trim()
        return when (hex.length) {
            8 -> hex.toLongOrNull(16)?.toInt()
            6 -> hex.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
            else -> null
        }
    }

    private fun formatNumber(value: Double, style: CellStyle, date1904: Boolean): String {
        val format = style.numberFormat?.lowercase(Locale.US).orEmpty()
        if (isDateFormat(style.numFmtId, format)) {
            val date = excelDate(value, date1904)
            val pattern = datePattern(format)
            return runCatching { SimpleDateFormat(pattern, Locale.US).format(date) }.getOrElse { value.toString() }
        }
        if (format.contains("%")) {
            val decimals = decimalPlaces(format)
            return String.format(Locale.US, "%.${decimals}f%%", value * 100.0)
        }
        if (format.contains("¥") || format.contains("￥")) {
            return "¥" + DecimalFormat(decimalPattern(format)).format(value)
        }
        if (format.contains("$")) {
            return "$" + DecimalFormat(decimalPattern(format)).format(value)
        }
        if (format.contains("€")) {
            return "€" + DecimalFormat(decimalPattern(format)).format(value)
        }
        if (format.contains("£")) {
            return "£" + DecimalFormat(decimalPattern(format)).format(value)
        }
        if (format.isNotBlank() && style.numFmtId != 0 && style.numFmtId != 49) {
            return runCatching { DecimalFormat(decimalPattern(format)).format(value) }.getOrElse { plainNumber(value) }
        }
        return plainNumber(value)
    }

    private fun isDateFormat(id: Int, format: String): Boolean =
        id in 14..22 || id == 45 || id == 46 || id == 47 ||
            (format.contains("yy") && !format.contains("0.00")) ||
            format.contains("m/d") || format.contains("d-m") || format.contains("h:mm")

    private fun datePattern(format: String): String {
        val f = format.lowercase(Locale.US)
        return when {
            f.contains("yyyy-mm-dd") && (f.contains("h:mm") || f.contains("hh:mm")) -> "yyyy-MM-dd HH:mm"
            f.contains("yyyy-mm-dd") -> "yyyy-MM-dd"
            f.contains("m/d/yyyy") && f.contains("h:mm") -> "M/d/yyyy H:mm"
            f.contains("m/d/yyyy") -> "M/d/yyyy"
            f.contains("d-mmm-yy") -> "d-MMM-yy"
            f.contains("d-mmm") -> "d-MMM"
            f.contains("mmm-yy") -> "MMM-yy"
            f.contains("h:mm:ss") -> "H:mm:ss"
            f.contains("h:mm") -> "H:mm"
            f.contains("mm:ss") -> "mm:ss"
            else -> "yyyy-MM-dd"
        }
    }

    private fun decimalPlaces(format: String): Int {
        val dot = format.indexOf('.')
        if (dot < 0) return 0
        return format.substring(dot + 1).takeWhile { it == '0' || it == '#' }.count { it == '0' }.coerceIn(0, 6)
    }

    private fun decimalPattern(format: String): String {
        val decimals = decimalPlaces(format)
        val grouping = format.contains("#,##")
        return when {
            grouping && decimals > 0 -> "#,##0." + "0".repeat(decimals)
            grouping -> "#,##0"
            decimals > 0 -> "0." + "0".repeat(decimals)
            else -> "0"
        }
    }

    private fun plainNumber(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')

    private fun excelDate(serial: Double, date1904: Boolean): Date {
        val epoch = if (date1904) LocalDate.of(1904, 1, 1) else LocalDate.of(1899, 12, 30)
        val days = serial.toLong()
        val fraction = serial - days
        val date = epoch.plusDays(days)
        val seconds = (fraction * 86_400.0).roundToInt().coerceIn(0, 86_399)
        val dateTime = LocalDateTime.of(date, LocalTime.ofSecondOfDay(seconds.toLong()))
        return Date.from(dateTime.atZone(java.time.ZoneId.systemDefault()).toInstant())
    }
}
