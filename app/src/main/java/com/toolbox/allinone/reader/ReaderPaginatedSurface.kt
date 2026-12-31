package com.toolbox.allinone.reader

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.content.Context
import android.content.Intent
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.widget.TextView
import android.graphics.DashPathEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import com.toolbox.allinone.ui.theme.QfButton as Button
import ui.feice.mochi.basic.MochiTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.ContentScale
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import io.legado.app.feature.reader.core.model.ReaderElement
import io.legado.app.feature.reader.core.model.ReaderPage
import io.legado.app.feature.reader.core.model.ReaderTextBackgroundImage
import io.legado.app.feature.reader.core.model.ReaderNineSliceLayout
import io.legado.app.feature.reader.core.model.ReaderRect
import io.legado.app.feature.reader.core.model.ReaderTextStyle
import io.legado.app.feature.reader.core.model.ReaderTipAlignment
import io.legado.app.feature.reader.core.model.ReaderTipRow
import io.legado.app.feature.reader.core.model.ReaderTipVisual
import io.legado.app.feature.reader.core.model.ReaderUnderline
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import java.util.Locale

/**
 * Toolbox host for Legado measured pages.
 *
 * This surface deliberately renders the page model rather than flattening it back into a Text.
 * Images are Compose children so Coil can decode URL/content/file sources asynchronously; all
 * text and vector decorations are drawn into the same page layer and therefore participate in
 * the Curl page snapshot.
 */
/**
 * 页眉页脚数据：章节名、页码、本章/全书进度、时间与电量。
 * 由宿主页计算，绘制层只负责排版，不碰系统状态。
 */
data class ReaderPageFurniture(
    val chapterTitle: String,
    val pageNumber: Int,
    val pageCount: Int,
    val chapterPercent: Int,
    val bookPercent: Int,
    val clock: String,
    val batteryPercent: Int = -1,
)

@Composable
fun ReaderPaginatedSurface(
    page: ReaderPage,
    typeface: Typeface?,
    annotationBookKey: String,
    onAnnotationChanged: () -> Unit = {},
    chapterText: String? = null,
    sharedSelectionRange: IntRange? = null,
    onSelectionRangeChange: ((IntRange?) -> Unit)? = null,
    onExtendSelection: ((Boolean) -> Unit)? = null,
    showSelectionToolbar: Boolean = true,
    crossChapterSelection: ReaderCrossChapterSelection? = null,
    selectedTextOverride: String? = null,
    furniture: ReaderPageFurniture? = null,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var localSelectionRange by remember(page.id, page.layoutRevision) { mutableStateOf<IntRange?>(null) }
    val selectionRange = if (onSelectionRangeChange != null) sharedSelectionRange else localSelectionRange
    fun updateSelectionRange(range: IntRange?) {
        if (onSelectionRangeChange != null) onSelectionRangeChange(range) else localSelectionRange = range
    }
    var annotations by remember(annotationBookKey, page.id.chapterIndex) {
        mutableStateOf(ReaderAnnotationStore.load(context, annotationBookKey, page.id.chapterIndex))
    }
    var annotationEditorOpen by remember(page.id, annotationBookKey) { mutableStateOf(false) }
    var annotationListOpen by remember(page.id, annotationBookKey) { mutableStateOf(false) }
    var annotationImportOpen by remember(page.id, annotationBookKey) { mutableStateOf(false) }
    var annotationImportText by remember(page.id, annotationBookKey) { mutableStateOf("") }
    var annotationImportStatus by remember(page.id, annotationBookKey) { mutableStateOf<String?>(null) }
    var annotationDraft by remember(page.id, annotationBookKey) { mutableStateOf("") }
    var systemSelectionOpen by remember(page.id, annotationBookKey) { mutableStateOf(false) }
    var editingAnnotation by remember(page.id, annotationBookKey) { mutableStateOf<ReaderAnnotationRecord?>(null) }
    val textElements = remember(page.elements) { page.elements.filterIsInstance<ReaderElement.Text>() }
    val paints = remember(page.elements, typeface) {
        textElements.map { it.style }.distinct().associateWith { style ->
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = style.colorArgb
                textSize = style.fontSizePx.coerceAtLeast(1f)
                val styleBits = when {
                    style.fontWeight >= 600 && style.italic -> Typeface.BOLD_ITALIC
                    style.fontWeight >= 600 -> Typeface.BOLD
                    style.italic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
                val baseTypeface = resolvePageTypeface(context, style.fontPath, typeface, style.fontFamily)
                this.typeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && style.fontWeight != 400) {
                    Typeface.create(baseTypeface, style.fontWeight.coerceIn(1, 1000), style.italic)
                } else Typeface.create(baseTypeface, styleBits)
                isLinearText = style.linearText
                isStrikeThruText = style.strikeThrough
                isUnderlineText = style.nativeUnderline && style.underline == null
                style.shadow?.let { setShadowLayer(it.radiusPx, it.dxPx, it.dyPx, it.colorArgb) }
            }
        }
    }
    val backgroundRuns = remember(page.elements) { buildTextBackgroundImageRuns(page.elements) }
    val annotatedGlyphPositions = remember(annotations, textElements, page.id.chapterIndex) {
        textElements.asSequence()
            .filter { element ->
                annotations.any { annotation ->
                    val chapter = page.id.chapterIndex
                    if (chapter !in annotation.chapterIndex..annotation.endChapterIndex) false
                    else {
                        val start = if (chapter == annotation.chapterIndex) annotation.startOffset else 0
                        val end = if (chapter == annotation.endChapterIndex) annotation.endChapterOffset else Int.MAX_VALUE
                        element.chapterPosition <= end &&
                            element.chapterPosition + element.value.length - 1 >= start
                    }
                }
            }
            .map { it.chapterPosition }
            .toSet()
    }
    val localSelectedText = remember(textElements, selectionRange, chapterText) {
        selectionRange?.let { range ->
            if (chapterText != null && chapterText.isNotEmpty()) {
                val start = range.first.coerceIn(0, chapterText.length)
                val endExclusive = (range.last.toLong() + 1L).coerceIn(start.toLong(), chapterText.length.toLong()).toInt()
                chapterText.substring(start, endExclusive)
            } else {
                textElements.asSequence()
                    .filter { overlaps(range, it.chapterPosition, it.value.length) }
                    .sortedBy { it.chapterPosition }
                    .mapNotNull { element ->
                        val start = (range.first - element.chapterPosition).coerceAtLeast(0)
                        val endExclusive = (range.last - element.chapterPosition + 1).coerceAtMost(element.value.length)
                        element.value.substring(start.coerceAtMost(endExclusive), endExclusive)
                    }
                    .joinToString("")
            }
        }.orEmpty()
    }
    val selectedText = selectedTextOverride ?: localSelectedText

    // 预计算每个文本元素的字符前缀宽度：选区拖拽时二分定位字符，不再逐字 measureText 造成卡顿
    val glyphPrefixWidths = remember(textElements, paints) {
        textElements.map { element ->
            val elementPaint = paints[element.style]
            if (elementPaint == null || element.value.isEmpty()) {
                floatArrayOf(0f)
            } else {
                val widths = FloatArray(element.value.length)
                elementPaint.getTextWidths(element.value, widths)
                val prefix = FloatArray(element.value.length + 1)
                for (i in widths.indices) prefix[i + 1] = prefix[i] + widths[i]
                prefix
            }
        }
    }

    fun selectionHandlePoint(offset: Int, isEnd: Boolean): Pair<Float, Float>? {
        val elementIndex = textElements.indexOfFirst { text ->
            offset >= text.chapterPosition && offset <= text.chapterPosition + text.value.length
        }
        if (elementIndex < 0) return null
        val element = textElements[elementIndex]
        val prefix = glyphPrefixWidths.getOrNull(elementIndex) ?: return null
        val local = (offset - element.chapterPosition + if (isEnd) 1 else 0).coerceIn(0, element.value.length)
        val x = element.bounds.left + element.glyphOffsetX + prefix[local.coerceIn(0, prefix.lastIndex)]
        val y = element.baselinePx + max(6f, element.style.fontSizePx * 0.35f)
        return x to y
    }

    fun selectionOffsetAt(x: Float, y: Float): Int? {
        val elementIndex = textElements.indices.minByOrNull { index ->
            val text = textElements[index]
            val dy = when {
                y < text.bounds.top -> text.bounds.top - y
                y > text.bounds.bottom -> y - text.bounds.bottom
                else -> 0f
            }
            val dx = when {
                x < text.bounds.left -> text.bounds.left - x
                x > text.bounds.right -> x - text.bounds.right
                else -> 0f
            }
            dy * 2f + dx
        } ?: return null
        val element = textElements[elementIndex]
        val prefix = glyphPrefixWidths.getOrNull(elementIndex) ?: return null
        if (prefix.size <= 1) return element.chapterPosition
        val targetX = (x - element.bounds.left - element.glyphOffsetX).coerceAtLeast(0f)
        var low = 0
        var high = prefix.lastIndex
        while (low < high) {
            val mid = (low + high) ushr 1
            if (prefix[mid] < targetX) low = mid + 1 else high = mid
        }
        var bestIndex = low
        if (low > 0 && kotlin.math.abs(prefix[low - 1] - targetX) <= kotlin.math.abs(prefix[low] - targetX)) {
            bestIndex = low - 1
        }
        val maxOffset = element.value.length - 1
        return (element.chapterPosition + bestIndex.coerceIn(0, maxOffset))
            .coerceIn(element.chapterPosition, element.chapterPosition + maxOffset)
    }

    // Long-press selection is owned by ReaderScreen; endpoint handles are rendered and dragged
    // here so users can make precise character-level adjustments after the initial selection.
    // 用 rememberUpdatedState 读取最新选区：拖动过程中范围变化不会重启 pointerInput 手势协程
    val latestSelectionRange = rememberUpdatedState(selectionRange)
    val latestOnSelectionRangeChange = rememberUpdatedState(onSelectionRangeChange)
    val latestCrossChapterSelection = rememberUpdatedState(crossChapterSelection)
    val selectionHandleModifier = if (selectionRange != null && onSelectionRangeChange != null) {
        Modifier.pointerInput(page.id, textElements, paints, glyphPrefixWidths) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val rangeAtDown = latestSelectionRange.value ?: return@awaitEachGesture
                val cross = latestCrossChapterSelection.value
                val startAllowed = cross == null || page.id.chapterIndex == cross.start.chapterIndex
                val endAllowed = cross == null || page.id.chapterIndex == cross.end.chapterIndex
                val startPoint = if (startAllowed) selectionHandlePoint(rangeAtDown.first, isEnd = false) else null
                val endPoint = if (endAllowed) selectionHandlePoint(rangeAtDown.last, isEnd = true) else null
                val radius = 28.dp.toPx()
                val startHit = startPoint?.let { kotlin.math.hypot(down.position.x - it.first, down.position.y - it.second) <= radius } == true
                val endHit = endPoint?.let { kotlin.math.hypot(down.position.x - it.first, down.position.y - it.second) <= radius } == true
                val dragStart = when {
                    startHit -> false
                    endHit -> true
                    else -> null
                }
                if (dragStart != null) {
                    down.consume()
                    drag(down.id) { change ->
                        val hit = selectionOffsetAt(change.position.x, change.position.y)
                        val current = latestSelectionRange.value
                        if (hit != null && current != null) {
                            val updated = if (dragStart) minOf(current.first, hit)..maxOf(current.first, hit)
                            else minOf(hit, current.last)..maxOf(hit, current.last)
                            latestOnSelectionRangeChange.value?.invoke(updated)
                        }
                        change.consume()
                    }
                }
            }
        }
    } else Modifier

    val startHandlePoint = if (selectionRange != null &&
        (crossChapterSelection == null || page.id.chapterIndex == crossChapterSelection.start.chapterIndex)
    ) selectionHandlePoint(selectionRange.first, isEnd = false) else null
    val endHandlePoint = if (selectionRange != null &&
        (crossChapterSelection == null || page.id.chapterIndex == crossChapterSelection.end.chapterIndex)
    ) selectionHandlePoint(selectionRange.last, isEnd = true) else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .then(selectionHandleModifier),
    ) {
        // Keep body images inside the same measured viewport clip as Canvas text. Their
        // model coordinates are page-relative, so translate them into this clipped child box.
        val density = LocalDensity.current
        val bodyWidth = (page.contentRightPx - page.contentLeftPx).coerceAtLeast(0f)
        val bodyHeight = (page.contentBottomPx - page.contentTopPx).coerceAtLeast(0f)
        Box(
            Modifier
                .offset { IntOffset(page.contentLeftPx.roundToInt(), page.contentTopPx.roundToInt()) }
                .size(with(density) { bodyWidth.toDp() }, with(density) { bodyHeight.toDp() })
                .clipToBounds(),
        ) {
            // Styled background images are below glyphs. Adjacent glyphs with the same source
            // are grouped into one run rather than issuing an image request per character.
            backgroundRuns.forEach { run ->
                ReaderTextBackgroundImageLayer(
                    run = run.copy(
                        contentBounds = run.contentBounds.relativeTo(page.contentLeftPx, page.contentTopPx),
                        frameBounds = run.frameBounds.relativeTo(page.contentLeftPx, page.contentTopPx),
                    ),
                )
            }
        }

        val glyphScene = remember(page, paints, textElements) {
            ReaderGlyphScene(
                page = page,
                elements = page.elements,
                textElements = textElements,
                paints = paints,
            )
        }
        // 正文与高亮/选区拆成两个绘制层：选区拖动只重绘轻量覆盖层，正文排版与字形绘制保持缓存
        PageGlyphLayer(scene = glyphScene, modifier = Modifier.fillMaxSize())
        PageOverlayLayer(
            page = page,
            textElements = textElements,
            paints = paints,
            annotatedGlyphPositions = annotatedGlyphPositions,
            selectionRange = selectionRange,
            furniture = furniture,
            startHandle = startHandlePoint,
            endHandle = endHandlePoint,
            modifier = Modifier.fillMaxSize(),
        )

        // Image elements sit above the glyph canvas but remain clipped to the reader content box.
        Box(
            Modifier
                .offset { IntOffset(page.contentLeftPx.roundToInt(), page.contentTopPx.roundToInt()) }
                .size(with(density) { bodyWidth.toDp() }, with(density) { bodyHeight.toDp() })
                .clipToBounds(),
        ) {
            page.elements.filterIsInstance<ReaderElement.Image>().forEach { image ->
                ReaderPageImageElement(image, page.contentLeftPx, page.contentTopPx)
            }
        }
        page.decoration.bookmarkBadge?.takeIf { it.imageSource.isNotBlank() }?.let { badge ->
            ReaderPositionedImage(
                source = badge.imageSource,
                rect = ReaderRect(
                    badge.leftPx,
                    badge.topPx,
                    badge.leftPx + badge.widthPx,
                    badge.topPx + badge.heightPx,
                ),
                fit = 1,
                scale = 1f,
            )
        }

        if (showSelectionToolbar && selectionRange != null && selectedText.isNotBlank()) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(8.dp),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(selectedText)) }) { Text("复制") }
                    TextButton(onClick = { systemSelectionOpen = true }) { Text("系统选择") }
                    TextButton(onClick = { editingAnnotation = null; annotationDraft = ""; annotationEditorOpen = true }) { Text("批注") }
                    if (onExtendSelection != null) {
                        TextButton(onClick = { onExtendSelection(false) }) { Text("前一页") }
                        TextButton(onClick = { onExtendSelection(true) }) { Text("后一页") }
                    }
                    TextButton(onClick = { updateSelectionRange(null) }) { Text("关闭") }
                }
            }
        }

        if (showSelectionToolbar) {
            TextButton(
                onClick = { annotationListOpen = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
            ) { Text("批注 ${annotations.size}") }
        }

        if (annotationEditorOpen && (selectionRange != null || editingAnnotation != null)) {
            AlertDialog(
                onDismissRequest = { annotationEditorOpen = false; editingAnnotation = null },
                title = { Text(if (editingAnnotation == null) "添加阅读批注" else "编辑阅读批注") },
                text = {
                    Column {
                        Text((editingAnnotation?.quote ?: selectedText).take(240), maxLines = 5)
                        Spacer(Modifier.height(10.dp))
                        MochiTextField(
                            value = annotationDraft,
                            onValueChange = { annotationDraft = it.take(2_000) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "写下你的批注",
                            singleLine = false,
                            maxLines = 6,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = annotationDraft.isNotBlank(),
                        onClick = {
                            val editing = editingAnnotation
                            annotations = if (editing != null) {
                                ReaderAnnotationStore.update(context, annotationBookKey, editing.id, annotationDraft)
                                    .filter { page.id.chapterIndex in it.chapterIndex..it.endChapterIndex }
                            } else {
                                val cross = crossChapterSelection
                                val range = selectionRange
                                if (cross != null) {
                                    ReaderAnnotationStore.addCrossChapter(
                                        context = context,
                                        bookKey = annotationBookKey,
                                        startChapterIndex = cross.start.chapterIndex,
                                        startOffset = cross.start.charOffset,
                                        endChapterIndex = cross.end.chapterIndex,
                                        endOffset = cross.end.charOffset,
                                        quote = selectedText,
                                        note = annotationDraft,
                                    ).filter { page.id.chapterIndex in it.chapterIndex..it.endChapterIndex }
                                } else if (range == null) annotations else ReaderAnnotationStore.add(
                                    context = context,
                                    bookKey = annotationBookKey,
                                    chapterIndex = page.id.chapterIndex,
                                    startOffset = range.first,
                                    endOffset = range.last,
                                    quote = selectedText,
                                    note = annotationDraft,
                                )
                            }
                            onAnnotationChanged()
                            annotationEditorOpen = false
                            editingAnnotation = null
                            updateSelectionRange(null)
                        },
                    ) { Text("保存批注") }
                },
                dismissButton = { TextButton(onClick = { annotationEditorOpen = false; editingAnnotation = null }) { Text("取消") } },
            )
        }

        if (systemSelectionOpen) {
            val platformTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.toArgb()
            val platformSurfaceColor = androidx.compose.material3.MaterialTheme.colorScheme.surface.toArgb()
            AlertDialog(
                onDismissRequest = { systemSelectionOpen = false },
                title = { Text("Android 系统文本选择") },
                text = {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                        factory = { viewContext -> TextView(viewContext).apply {
                            setTextIsSelectable(true)
                            textSize = 16f
                            setTextColor(platformTextColor)
                            setBackgroundColor(platformSurfaceColor)
                            setPadding(12, 12, 12, 12)
                        } },
                        update = { view -> view.text = selectedText },
                    )
                },
                confirmButton = { TextButton(onClick = { systemSelectionOpen = false }) { Text("完成") } },
            )
        }

        if (annotationListOpen) {
            AlertDialog(
                onDismissRequest = { annotationListOpen = false },
                title = { Text("本章批注 · ${annotations.size}") },
                text = {
                    if (annotations.isEmpty()) {
                        Text("本章还没有批注")
                    } else {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            annotations.forEach { annotation ->
                                Text(annotation.quote.take(180), color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
                                if (annotation.note.isNotBlank()) Text(annotation.note)
                                Row {
                                    TextButton(onClick = {
                                        editingAnnotation = annotation
                                        annotationDraft = annotation.note
                                        annotationListOpen = false
                                        annotationEditorOpen = true
                                    }) { Text("编辑") }
                                    TextButton(onClick = {
                                        annotations = ReaderAnnotationStore.remove(context, annotationBookKey, annotation.id)
                                            .filter { page.id.chapterIndex in it.chapterIndex..it.endChapterIndex }
                                        onAnnotationChanged()
                                    }) { Text("删除") }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                },
                confirmButton = {
                    Row {
                        if (annotations.isNotEmpty()) TextButton(onClick = { shareReaderAnnotations(context, annotationBookKey) }) { Text("导出") }
                        TextButton(onClick = { annotationImportText = ""; annotationImportStatus = null; annotationImportOpen = true }) { Text("导入/同步") }
                        TextButton(onClick = { annotationListOpen = false }) { Text("完成") }
                    }
                },
            )
        }

        if (annotationImportOpen) {
            AlertDialog(
                onDismissRequest = { annotationImportOpen = false },
                title = { Text("导入或合并批注") },
                text = {
                    Column {
                        Text("粘贴另一台设备导出的清风阅读批注 JSON。相同 ID 按更新时间合并，删除记录会保留同步标记。")
                        Spacer(Modifier.height(8.dp))
                        MochiTextField(
                            value = annotationImportText,
                            onValueChange = { annotationImportText = it.take(8 * 1024 * 1024) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "批注 JSON",
                            singleLine = false,
                            maxLines = 9,
                        )
                        annotationImportStatus?.let { Text(it) }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = annotationImportText.isNotBlank(),
                        onClick = {
                            val result = ReaderAnnotationStore.importAndMergeJson(context, annotationBookKey, annotationImportText)
                            if (result.errors.isEmpty()) {
                                annotations = ReaderAnnotationStore.load(context, annotationBookKey, page.id.chapterIndex)
                                onAnnotationChanged()
                                annotationImportStatus = "新增 ${result.added} 条，更新 ${result.updated} 条，跳过 ${result.skipped} 条"
                                annotationImportOpen = false
                                annotationListOpen = true
                            } else {
                                annotationImportStatus = result.errors.joinToString("；")
                            }
                        },
                    ) { Text("合并导入") }
                },
                dismissButton = { TextButton(onClick = { annotationImportOpen = false }) { Text("取消") } },
            )
        }
    }
}

internal fun readerLinkAt(page: ReaderPage, x: Float, y: Float): String? {
    val linkedText = page.elements.asSequence()
        .filterIsInstance<ReaderElement.Text>()
        .firstOrNull { !it.link.isNullOrBlank() && it.bounds.contains(x, y) }
        ?.link
    if (!linkedText.isNullOrBlank()) return linkedText
    return page.elements.asSequence()
        .filterIsInstance<ReaderElement.Image>()
        .firstOrNull { !it.link.isNullOrBlank() && (it.touchBounds.contains(x, y) || it.bounds.contains(x, y)) }
        ?.link
}

/** Only explicit user-tapped web links are handed to another app; executable/local schemes are rejected. */
internal fun openExternalReaderLink(context: Context, raw: String) {
    val parsed = runCatching { java.net.URI(raw.trim()) }.getOrNull() ?: return
    val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return
    if (scheme !in setOf("http", "https") || parsed.rawUserInfo != null || parsed.host.isNullOrBlank()) return
    if (parsed.toString().any { it.isWhitespace() || it.code < 0x20 }) return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(parsed.toASCIIString()))
    if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun shareReaderAnnotations(context: Context, bookKey: String) {
    val payload = ReaderAnnotationStore.exportJson(context, bookKey)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_SUBJECT, "清风阅读批注")
        putExtra(Intent.EXTRA_TEXT, payload)
    }
    val chooser = Intent.createChooser(intent, "导出阅读批注")
    if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(chooser) }
}

private fun resolvePageTypeface(
    context: android.content.Context,
    fontPath: String,
    fallback: Typeface?,
    family: String,
): Typeface {
    val custom = if (fontPath.isBlank()) null else runCatching {
        when {
            fontPath.startsWith("content://", ignoreCase = true) ->
                context.contentResolver.openFileDescriptor(Uri.parse(fontPath), "r")?.use {
                    Typeface.Builder(it.fileDescriptor).build()
                }
            fontPath.startsWith("file://", ignoreCase = true) ->
                Uri.parse(fontPath).path?.let { java.io.File(it) }?.takeIf(java.io.File::isFile)
                    ?.let { Typeface.createFromFile(it) }
            else -> java.io.File(fontPath).takeIf(java.io.File::isFile)?.let { Typeface.createFromFile(it) }
        }
    }.getOrNull()
    return custom ?: fallback ?: Typeface.create(family, Typeface.NORMAL)
}

private const val SELECTION_COLOR = 0x665B8DEF
private val SELECTION_HANDLE_COLOR = android.graphics.Color.rgb(45, 125, 245)
private const val SEARCH_HIGHLIGHT_COLOR = 0x55FFB300

private fun ReaderRect.relativeTo(originX: Float, originY: Float): ReaderRect = copy(
    left = left - originX,
    top = top - originY,
    right = right - originX,
    bottom = bottom - originY,
)

private data class ReaderTextBackgroundImageRun(
    /** Text's measured line box; for fit=3 this is the nine-slice content centre. */
    val contentBounds: ReaderRect,
    /** Outer area including the measured top/bottom/left/right frame. */
    val frameBounds: ReaderRect,
    val image: ReaderTextBackgroundImage,
)

private fun buildTextBackgroundImageRuns(elements: List<ReaderElement>): List<ReaderTextBackgroundImageRun> {
    val runs = mutableListOf<ReaderTextBackgroundImageRun>()
    var previous: ReaderElement.Text? = null
    elements.forEach { element ->
        val text = element as? ReaderElement.Text
        val image = text?.style?.backgroundImage
        if (text == null || image == null) {
            previous = null
            return@forEach
        }
        val last = runs.lastOrNull()
        val sameLine = previous != null &&
            abs(previous!!.bounds.top - text.bounds.top) < 0.5f &&
            abs(previous!!.bounds.bottom - text.bounds.bottom) < 0.5f
        val adjacent = previous != null && abs(previous!!.bounds.right - text.bounds.left) < 1.5f
        if (last != null && sameLine && adjacent && previous!!.style.backgroundImage == image) {
            runs[runs.lastIndex] = last.copy(
                contentBounds = last.contentBounds.copy(
                    right = text.bounds.right,
                    top = min(last.contentBounds.top, text.bounds.top),
                    bottom = max(last.contentBounds.bottom, text.bounds.bottom),
                ),
                frameBounds = last.frameBounds.copy(
                    right = text.bounds.right + text.backgroundFrameRightPx,
                    top = min(last.frameBounds.top, text.bounds.top - text.backgroundFrameTopPx),
                    bottom = max(last.frameBounds.bottom, text.bounds.bottom + text.backgroundFrameBottomPx),
                ),
            )
        } else {
            runs += ReaderTextBackgroundImageRun(
                contentBounds = text.bounds,
                frameBounds = ReaderRect(
                    text.bounds.left - text.backgroundFrameLeftPx,
                    text.bounds.top - text.backgroundFrameTopPx,
                    text.bounds.right + text.backgroundFrameRightPx,
                    text.bounds.bottom + text.backgroundFrameBottomPx,
                ),
                image = image,
            )
        }
        previous = text
    }
    return runs
}

@Composable
private fun ReaderPageImageElement(element: ReaderElement.Image, originX: Float, originY: Float) {
    if (element.source.isBlank() || element.bounds.width <= 0f || element.bounds.height <= 0f) return
    val painter = rememberAsyncImagePainter(model = element.source)
    val intrinsic = painter.intrinsicSize
    val imageWidth = intrinsic.width.takeIf { it.isFinite() && it > 0f } ?: 0f
    val imageHeight = intrinsic.height.takeIf { it.isFinite() && it > 0f } ?: 0f
    val rect = element.bounds
    val layout = when {
        element.useMeasuredBounds -> rect
        element.inline && imageWidth > 0f && imageHeight > 0f -> {
            val fittedHeight = rect.width * imageHeight / imageWidth
            ReaderRect(rect.left, rect.top + (rect.height - fittedHeight) / 2f, rect.right,
                rect.top + (rect.height + fittedHeight) / 2f)
        }
        imageWidth > 0f && imageHeight > 0f -> {
            val factor = min(rect.width / imageWidth, rect.height / imageHeight)
            val width = imageWidth * factor
            val height = imageHeight * factor
            ReaderRect(rect.left + (rect.width - width) / 2f, rect.top + (rect.height - height) / 2f,
                rect.left + (rect.width + width) / 2f, rect.top + (rect.height + height) / 2f)
        }
        else -> rect
    }
    val density = LocalDensity.current
    Image(
        painter = painter,
        contentDescription = null,
        modifier = Modifier
            .offset { IntOffset((layout.left - originX).roundToInt(), (layout.top - originY).roundToInt()) }
            .size(with(density) { layout.width.toDp() }, with(density) { layout.height.toDp() }),
        contentScale = ContentScale.FillBounds,
    )
}

@Composable
private fun ReaderTextBackgroundImageLayer(run: ReaderTextBackgroundImageRun) {
    val context = LocalContext.current
    val bitmap = produceState<Bitmap?>(initialValue = null, run.image.source) {
        value = runCatching {
            val request = ImageRequest.Builder(context)
                .data(run.image.source)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request)
            (result as? SuccessResult)?.drawable?.toBitmap()
        }.getOrNull()
    }.value ?: return
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG).apply { isAntiAlias = false } }
    Canvas(Modifier.fillMaxSize()) {
        drawIntoCanvas { composeCanvas ->
            drawTextBackground(
                canvas = composeCanvas.nativeCanvas,
                bitmap = bitmap,
                content = run.contentBounds,
                frame = run.frameBounds,
                image = run.image,
                paint = paint,
            )
        }
    }
}

@Immutable
private class ReaderGlyphScene(
    val page: ReaderPage,
    val elements: List<ReaderElement>,
    val textElements: List<ReaderElement.Text>,
    val paints: Map<ReaderTextStyle, Paint>,
)

/**
 * 正文层：只依赖页面模型与画笔，不读取选区/批注/页眉等易变状态。
 * 标注为 @Immutable 的 scene 在跨重组时保持相等，选区拖动或页眉刷新不会让它重绘。
 */
@Composable
private fun PageGlyphLayer(scene: ReaderGlyphScene, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val page = scene.page
        // 纸面氛围：顶部微光与两侧极淡暗角，给纯色底一点纸张层次（不压字、不改主题底色）
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.028f),
                0.32f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.028f),
            )
        )
        val edge = (size.width * 0.022f).coerceAtLeast(1f)
        drawRect(
            brush = Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.035f), 1f to Color.Transparent),
            size = Size(edge, size.height),
        )
        drawRect(
            brush = Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.035f)),
            topLeft = Offset(size.width - edge, 0f),
            size = Size(edge, size.height),
        )
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val save = native.save()
            try {
                // Body content is clipped to the measured reader viewport; header/footer
                // and bookmark decorations are deliberately drawn outside this clip.
                val bodySave = native.save()
                native.clipRect(
                    page.contentLeftPx,
                    page.contentTopPx,
                    page.contentRightPx,
                    page.contentBottomPx,
                )
                drawTextBackgroundBands(native, scene.textElements)
                val aux = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
                scene.elements.forEach { element ->
                    when (element) {
                        is ReaderElement.Text -> {
                            val paint = scene.paints[element.style] ?: return@forEach
                            paint.color = when {
                                element.link != null -> 0xFF3977C5.toInt()
                                page.searchMatches(element) -> 0xFFB56A00.toInt()
                                else -> element.style.colorArgb
                            }
                            paint.isUnderlineText = (element.style.nativeUnderline && element.style.underline == null) ||
                                element.link != null
                            native.drawText(
                                element.value,
                                element.bounds.left + element.glyphOffsetX,
                                element.baselinePx,
                                paint,
                            )
                            element.rubyText?.takeIf(String::isNotBlank)?.let { ruby ->
                                aux.reset()
                                aux.flags = Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG
                                aux.color = paint.color
                                aux.textSize = element.rubyFontSizePx.takeIf { it > 0f } ?: paint.textSize * .5f
                                aux.typeface = paint.typeface
                                native.drawText(ruby, element.rubyCenterX, element.rubyBaselinePx, aux)
                            }
                            element.emphasisUnderline?.let { underline ->
                                aux.reset()
                                aux.flags = Paint.ANTI_ALIAS_FLAG
                                aux.color = underline.colorArgb
                                aux.strokeWidth = underline.widthPx.coerceAtLeast(1f)
                                val y = element.bounds.bottom - underline.bottomOffsetPx
                                native.drawLine(element.bounds.left, y, element.bounds.right, y, aux)
                            }
                            element.style.underline?.let { underline ->
                                drawStyledUnderline(native, element.bounds, underline)
                            }
                        }
                        is ReaderElement.Rule -> {
                            aux.reset()
                            aux.flags = Paint.ANTI_ALIAS_FLAG
                            aux.color = element.colorArgb
                            aux.strokeWidth = element.widthPx.coerceAtLeast(1f)
                            if (element.dashed) aux.pathEffect = DashPathEffect(
                                floatArrayOf(element.dashOnPx.coerceAtLeast(1f), element.dashOffPx.coerceAtLeast(1f)),
                                0f,
                            )
                            aux.style = Paint.Style.STROKE
                            native.drawLine(element.bounds.left, element.bounds.top, element.bounds.right, element.bounds.bottom, aux)
                        }
                        is ReaderElement.ParagraphMarker -> drawParagraphMarker(native, element)
                        is ReaderElement.Review -> drawReviewMarker(native, element, scene.paints.values.firstOrNull()?.color ?: 0xFF777777.toInt())
                        is ReaderElement.Action -> drawActionMarker(native, element)
                        is ReaderElement.RoleCast -> drawCapsule(native, element.bounds, element.name.ifBlank { element.voicePoolLabel }, 0xFF526B86.toInt())
                        is ReaderElement.BgmScene -> drawCapsule(native, element.bounds, "♫ ${element.poolName.ifBlank { element.trackName }}", 0xFF647D65.toInt())
                        is ReaderElement.Image, is ReaderElement.Spacer -> Unit
                    }
                }
                native.restoreToCount(bodySave)
            } finally {
                native.restoreToCount(save)
            }
        }
    }
}

/**
 * 覆盖层：批注/搜索/选区高亮 + 页眉页脚 + 选区手柄 + 页面装饰。
 * 拖动选区手柄时只重绘这一层（矩形与圆点），不会重新排版或重绘整页文字。
 */
@Composable
private fun PageOverlayLayer(
    page: ReaderPage,
    textElements: List<ReaderElement.Text>,
    paints: Map<ReaderTextStyle, Paint>,
    annotatedGlyphPositions: Set<Int>,
    selectionRange: IntRange?,
    furniture: ReaderPageFurniture?,
    startHandle: Pair<Float, Float>?,
    endHandle: Pair<Float, Float>?,
    modifier: Modifier = Modifier,
) {
    val selectionPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SELECTION_COLOR } }
    val searchPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SEARCH_HIGHLIGHT_COLOR } }
    val annotationFill = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x335B8DEF } }
    val annotationUnderline = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC5279C7.toInt() } }
    val handlePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SELECTION_HANDLE_COLOR } }
    val rect = remember { RectF() }
    Canvas(modifier) {
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val save = native.save()
            try {
                val bodySave = native.save()
                native.clipRect(
                    page.contentLeftPx,
                    page.contentTopPx,
                    page.contentRightPx,
                    page.contentBottomPx,
                )
                textElements.forEach { element ->
                    val matchedAnnotation = element.chapterPosition in annotatedGlyphPositions
                    drawAnnotationHighlight(native, element, matchedAnnotation, annotationFill, annotationUnderline)
                    if (selectionRange != null && overlaps(selectionRange, element.chapterPosition, element.value.length)) {
                        native.drawRect(element.bounds.left, element.bounds.top, element.bounds.right, element.bounds.bottom, selectionPaint)
                    } else if (element.selected || page.searchMatches(element)) {
                        rect.set(element.bounds.left, element.bounds.top, element.bounds.right, element.bounds.bottom)
                        native.drawRoundRect(rect, 2f, 2f, if (element.selected) selectionPaint else searchPaint)
                    }
                }
                native.restoreToCount(bodySave)
                furniture?.let { drawPageFurniture(native, page, it, paints) }
                val radius = 5.5f * density
                startHandle?.let { native.drawCircle(it.first, it.second, radius, handlePaint) }
                endHandle?.let { native.drawCircle(it.first, it.second, radius, handlePaint) }
                drawReaderPageDecorations(native, page, size.width, size.height)
            } finally {
                native.restoreToCount(save)
            }
        }
    }
}

/**
 * 页眉页脚绘制。正文被裁切在 contentTop..contentBottom 之间，这两条带子留在页面上下
 * 边距里，所以不会压住字。颜色取正文色的低透明度，保持“同一本书”的观感。
 */
private fun drawPageFurniture(
    native: android.graphics.Canvas,
    page: ReaderPage,
    furniture: ReaderPageFurniture,
    paints: Map<io.legado.app.feature.reader.core.model.ReaderTextStyle, Paint>,
) {
    val bodyPaint = paints.values.firstOrNull() ?: return
    val baseColor = bodyPaint.color
    val textColor = (baseColor and 0x00FFFFFF) or (0x8A shl 24)
    val lineColor = (baseColor and 0x00FFFFFF) or (0x22 shl 24)
    val bodySize = bodyPaint.textSize
    val size = (bodySize * 0.66f).coerceIn(9f, 15f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color = textColor
        textSize = size
        typeface = bodyPaint.typeface
        // 页眉页脚用轻微字距，和正文的密排区分开，像纸书的天头地脚。
        letterSpacing = 0.04f
    }
    val rules = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = lineColor
        strokeWidth = 1f
    }
    val left = page.contentLeftPx.coerceAtLeast(6f)
    val right = page.contentRightPx.coerceAtMost(page.widthPx.toFloat() - 6f)
    val metric = paint.fontMetrics
    val textOffset = -(metric.ascent + metric.descent) / 2f

    val headerBand = page.contentTopPx
    if (headerBand > size * 1.2f) {
        val baseline = headerBand / 2f + textOffset
        val rightText = if (furniture.pageCount > 1) {
            "${furniture.pageNumber.toString().padStart(2, '0')} / ${furniture.pageCount}"
        } else ""
        val rightWidth = if (rightText.isEmpty()) 0f else paint.measureText(rightText)
        val titleMax = (right - left - rightWidth - size).coerceAtLeast(size)
        val title = android.text.TextUtils.ellipsize(
            furniture.chapterTitle,
            android.text.TextPaint(paint),
            titleMax,
            android.text.TextUtils.TruncateAt.END,
        ).toString()
        native.drawText(title, left, baseline, paint)
        if (rightText.isNotEmpty()) native.drawText(rightText, right - rightWidth, baseline, paint)
        // 短刻度线只压在标题下方，避免整幅横线把正文切成两半。
        native.drawLine(left, headerBand - 0.5f, left + size * 2.6f, headerBand - 0.5f, rules)
    }

    val footerTop = page.contentBottomPx
    val footerBand = page.heightPx - footerTop
    if (footerBand > size * 1.2f) {
        val baseline = footerTop + footerBand / 2f + textOffset
        val leftText = "本章 ${furniture.chapterPercent}%"
        val battery = furniture.batteryPercent
        val rightText = buildString {
            append(furniture.clock)
            if (battery >= 0) append(" · ").append(battery).append('%')
        }
        val rightWidth = paint.measureText(rightText)
        native.drawLine(right - size * 2.6f, footerTop + 0.5f, right, footerTop + 0.5f, rules)
        native.drawText(leftText, left, baseline, paint)
        native.drawText(rightText, right - rightWidth, baseline, paint)
        if (furniture.bookPercent in 0..100) {
            val center = "全书 ${furniture.bookPercent}%"
            native.drawText(center, (page.widthPx - paint.measureText(center)) / 2f, baseline, paint)
        }
    }
}

private fun drawTextBackground(
    canvas: android.graphics.Canvas,
    bitmap: Bitmap,
    content: ReaderRect,
    frame: ReaderRect,
    image: ReaderTextBackgroundImage,
    paint: Paint,
) {
    if (content.width <= 0f || content.height <= 0f || bitmap.isRecycled) return
    val destination = RectF(content.left, content.top, content.right, content.bottom)
    paint.shader = null
    paint.isAntiAlias = false
    val scale = image.scale.coerceIn(0.1f, 5f)
    when (image.fit) {
        1 -> {
            val width = content.width * scale
            val height = content.height * scale
            val target = RectF(
                content.left + (content.width - width) / 2f,
                content.top + (content.height - height) / 2f,
                content.left + (content.width + width) / 2f,
                content.top + (content.height + height) / 2f,
            )
            canvas.save()
            canvas.clipRect(destination)
            canvas.drawBitmap(bitmap, null, target, paint)
            canvas.restore()
        }
        2 -> {
            val fittedScale = max(content.width / bitmap.width, content.height / bitmap.height) * scale
            val width = bitmap.width * fittedScale
            val height = bitmap.height * fittedScale
            val target = RectF(
                content.left + (content.width - width) / 2f,
                content.top + (content.height - height) / 2f,
                content.left + (content.width + width) / 2f,
                content.top + (content.height + height) / 2f,
            )
            canvas.save()
            canvas.clipRect(destination)
            canvas.drawBitmap(bitmap, null, target, paint)
            canvas.restore()
        }
        3 -> {
            ReaderNineSliceLayout.cells(
                bitmap.width,
                bitmap.height,
                content,
                frame,
                image,
            ).forEach { cell ->
                val save = canvas.save()
                try {
                    canvas.clipRect(
                        cell.destination.left,
                        cell.destination.top,
                        cell.destination.right,
                        cell.destination.bottom,
                    )
                    canvas.drawBitmap(
                        bitmap,
                        android.graphics.Rect(cell.source.left, cell.source.top, cell.source.right, cell.source.bottom),
                        RectF(cell.painted.left, cell.painted.top, cell.painted.right, cell.painted.bottom),
                        paint,
                    )
                } finally {
                    canvas.restoreToCount(save)
                }
            }
        }
        else -> {
            val shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(content.left, content.top)
            }
            shader.setLocalMatrix(matrix)
            paint.shader = shader
            canvas.drawRect(destination, paint)
            paint.shader = null
        }
    }
}

@Composable
private fun ReaderPositionedImage(
    source: String,
    rect: ReaderRect,
    fit: Int,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    if (source.isBlank() || rect.width <= 0f || rect.height <= 0f) return
    val density = LocalDensity.current
    val width = (rect.width * scale.coerceIn(0.1f, 5f)).coerceAtLeast(1f)
    val height = (rect.height * scale.coerceIn(0.1f, 5f)).coerceAtLeast(1f)
    AsyncImage(
        model = source,
        contentDescription = null,
        modifier = modifier
            .offset { IntOffset((rect.left - (width - rect.width) / 2f).roundToInt(), (rect.top - (height - rect.height) / 2f).roundToInt()) }
            .size(with(density) { width.toDp() }, with(density) { height.toDp() }),
        contentScale = when (fit) {
            1 -> ContentScale.Fit
            2 -> ContentScale.Crop
            else -> ContentScale.FillBounds
        },
    )
}

private fun drawTextBackgroundBands(canvas: android.graphics.Canvas, elements: List<ReaderElement.Text>) {
    var index = 0
    while (index < elements.size) {
        val first = elements[index]
        val style = first.style
        val color = if (style.backgroundImage != null) null
            else style.backgroundArgb ?: if (style.marked) 0x55FFCA28 else null
        val hasBorder = style.borderColorArgb != null && style.borderWidthPx > 0f
        if (color == null && !hasBorder) {
            index++
            continue
        }
        var left = first.bounds.left
        var top = first.bounds.top
        var right = first.bounds.right
        var bottom = first.bounds.bottom
        var end = index + 1
        while (end < elements.size) {
            val next = elements[end]
            val sameStyle = next.style.backgroundArgb == style.backgroundArgb &&
                next.style.backgroundImage == style.backgroundImage &&
                next.style.marked == style.marked &&
                next.style.borderColorArgb == style.borderColorArgb &&
                next.style.borderWidthPx == style.borderWidthPx &&
                next.style.borderRadiusPx == style.borderRadiusPx &&
                next.style.backgroundImage == null
            val sameRow = abs(next.bounds.top - top) < 0.5f && abs(next.bounds.bottom - bottom) < 0.5f
            val adjacent = next.bounds.left <= right + max(1f, first.bounds.height * .5f)
            if (!sameStyle || !sameRow || !adjacent || next.style.backgroundImage != null) break
            right = max(right, next.bounds.right)
            left = min(left, next.bounds.left)
            end++
        }
        val rect = RectF(left, top, right, bottom)
        val radius = style.borderRadiusPx.coerceAtLeast(0f)
        if (color != null) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            canvas.drawRoundRect(rect, radius, radius, fill)
        }
        if (hasBorder) {
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = style.borderColorArgb!!
                strokeWidth = style.borderWidthPx.coerceAtLeast(1f)
                this.style = Paint.Style.STROKE
            }
            canvas.drawRoundRect(rect, radius, radius, border)
        }
        index = end
    }
}

private fun drawStyledUnderline(canvas: android.graphics.Canvas, bounds: ReaderRect, underline: ReaderUnderline) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = underline.colorArgb
        strokeWidth = underline.widthPx.coerceAtLeast(1f)
        style = Paint.Style.STROKE
    }
    val left = bounds.left
    val right = bounds.right
    val y = bounds.bottom + underline.offsetPx
    when (underline.mode) {
        1 -> canvas.drawLine(left, y, right, y, paint)
        2 -> {
            val on = underline.dashOnPx.coerceAtLeast(1f)
            val off = underline.dashOffPx.coerceAtLeast(1f)
            var x = left
            while (x < right) {
                canvas.drawLine(x, y, min(x + on, right), y, paint)
                x += on + off
            }
        }
        3 -> {
            val path = Path().apply {
                moveTo(left, y)
                var x = left
                var high = true
                val length = underline.waveLengthPx.coerceAtLeast(2f)
                while (x < right) {
                    val next = min(x + length, right)
                    quadTo((x + next) / 2f, y + if (high) -underline.waveAmplitudePx else underline.waveAmplitudePx, next, y)
                    high = !high
                    x = next
                }
            }
            canvas.drawPath(path, paint)
        }
        4 -> {
            canvas.drawLine(left, y, right, y, paint)
            canvas.drawLine(left, y + underline.doubleLineGapPx + underline.widthPx, right, y + underline.doubleLineGapPx + underline.widthPx, paint)
        }
        5 -> canvas.drawLine(left, y, right, y, paint) // SVG underline falls back safely when no path parser is attached.
        6 -> canvas.drawLine(left, bounds.top + bounds.height * .52f, right, bounds.top + bounds.height * .52f, paint)
        7 -> {
            paint.style = Paint.Style.FILL
            canvas.drawRect(left, bounds.top + bounds.height * .5f, right, bounds.bottom, paint)
        }
    }
}

private fun drawParagraphMarker(canvas: android.graphics.Canvas, marker: ReaderElement.ParagraphMarker) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = marker.colorArgb
        strokeWidth = marker.strokeWidthPx.coerceAtLeast(1f)
        style = if (marker.circular && marker.label == null) Paint.Style.FILL else Paint.Style.STROKE
    }
    if (marker.label != null) {
        paint.style = Paint.Style.FILL
        paint.textSize = marker.textSizePx.takeIf { it > 0f } ?: marker.bounds.height
        canvas.drawText(marker.label, marker.bounds.right, marker.bounds.bottom, paint)
    } else if (marker.circular) {
        canvas.drawCircle(marker.bounds.left, marker.bounds.bottom, (marker.strokeWidthPx / 2f).coerceAtLeast(1f), paint)
    } else {
        canvas.drawLine(marker.bounds.left, marker.bounds.top, marker.bounds.right, marker.bounds.bottom, paint)
    }
}

private fun drawReviewMarker(canvas: android.graphics.Canvas, review: ReaderElement.Review, color: Int) {
    if (review.count <= 0) return
    val height = review.bounds.height.coerceAtLeast(10f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    canvas.drawRoundRect(
        review.bounds.left, review.bounds.top, review.bounds.right, review.bounds.bottom,
        height / 2f, height / 2f, paint,
    )
    paint.color = android.graphics.Color.WHITE
    paint.textSize = review.textSizePx.coerceAtLeast(height * .55f)
    paint.textAlign = Paint.Align.CENTER
    val baseline = review.baselinePx - (paint.fontMetrics.ascent + paint.fontMetrics.descent) / 2f
    canvas.drawText(review.count.coerceAtMost(999).toString(), (review.bounds.left + review.bounds.right) / 2f, baseline, paint)
}

private fun drawActionMarker(canvas: android.graphics.Canvas, action: ReaderElement.Action) {
    val b = action.bounds
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x553F6F99 }
    canvas.drawRoundRect(b.left, b.top, b.right, b.bottom, b.height / 4f, b.height / 4f, paint)
    paint.color = 0xFF315F88.toInt()
    paint.textSize = b.height * .62f
    paint.textAlign = Paint.Align.CENTER
    canvas.drawText(action.key.take(3), (b.left + b.right) / 2f, b.bottom - b.height * .2f, paint)
}

private fun drawCapsule(canvas: android.graphics.Canvas, bounds: ReaderRect, label: String, color: Int) {
    if (bounds.width <= 0f || bounds.height <= 0f) return
    val radius = bounds.height / 2f
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = (color and 0x00FFFFFF) or (0x2A shl 24) }
    canvas.drawRoundRect(bounds.left, bounds.top, bounds.right, bounds.bottom, radius, radius, fill)
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = bounds.height * .55f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(label, (bounds.left + bounds.right) / 2f, bounds.top + bounds.height / 2f - (text.fontMetrics.ascent + text.fontMetrics.descent) / 2f, text)
}

private fun drawReaderPageDecorations(canvas: android.graphics.Canvas, page: ReaderPage, width: Float, height: Float) {
    page.decoration.header?.takeIf { it.visible }?.let { drawTipRow(canvas, it, top = true, pageHeight = height) }
    page.decoration.footer?.takeIf { it.visible }?.let { drawTipRow(canvas, it, top = false, pageHeight = height) }
    page.decoration.bookmarkBadge?.takeIf { it.imageSource.isBlank() }?.let { badge ->
        val path = Path().apply {
            moveTo(badge.leftPx, badge.topPx)
            lineTo(badge.leftPx + badge.widthPx, badge.topPx)
            lineTo(badge.leftPx + badge.widthPx, badge.topPx + badge.heightPx)
            lineTo(badge.leftPx + badge.widthPx / 2f, badge.topPx + badge.heightPx * .78f)
            lineTo(badge.leftPx, badge.topPx + badge.heightPx)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFC107.toInt() }
        canvas.drawPath(path, paint)
    }
}

private fun drawTipRow(canvas: android.graphics.Canvas, row: ReaderTipRow, top: Boolean, pageHeight: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color = row.colorArgb
        textSize = row.fontSizePx.coerceAtLeast(1f)
        typeface = if (row.fontPath.isNotBlank()) runCatching { Typeface.createFromFile(row.fontPath) }.getOrNull()
            else Typeface.create(row.fontFamily, Typeface.NORMAL)
    }
    val metrics = paint.fontMetrics
    val baseline = if (top) row.paddingTopPx - metrics.ascent else pageHeight - row.paddingBottomPx - metrics.descent
    val left = row.paddingLeftPx + row.insetLeftPx
    val right = (canvas.width.toFloat() - row.paddingRightPx - row.insetRightPx).coerceAtLeast(left)
    row.tips.forEach { tip ->
        paint.textSize = row.fontSizePx.coerceAtLeast(1f)
        val text = tip.text
        val x = when (tip.alignment) {
            ReaderTipAlignment.START -> left
            ReaderTipAlignment.CENTER -> (canvas.width - paint.measureText(text)) / 2f
            ReaderTipAlignment.END -> right - paint.measureText(text)
        }
        if (tip.visual == ReaderTipVisual.ARROW) {
            paint.textSize = row.fontSizePx * 1.15f
        }
        canvas.drawText(text, x, baseline, paint)
        if (tip.visual == ReaderTipVisual.BATTERY_OUTER || tip.visual == ReaderTipVisual.BATTERY_CLASSIC) {
            val x0 = x + paint.measureText(text) + row.fontSizePx * .35f
            val y0 = baseline - row.fontSizePx * .72f
            val battery = RectF(x0, y0, x0 + row.fontSizePx * 1.15f, y0 + row.fontSizePx * .62f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = (row.fontSizePx * .08f).coerceAtLeast(1f)
            canvas.drawRoundRect(battery, 2f, 2f, paint)
            paint.style = Paint.Style.FILL
            val level = tip.batteryPercent.coerceIn(0, 100) / 100f
            canvas.drawRect(battery.left + 2f, battery.top + 2f, battery.left + 2f + (battery.width() - 4f) * level, battery.bottom - 2f, paint)
        }
    }
    row.dividerColorArgb?.let { color ->
        val y = if (top) row.paddingTopPx + metrics.descent - metrics.ascent + row.paddingBottomPx
        else pageHeight - (row.paddingTopPx + metrics.descent - metrics.ascent + row.paddingBottomPx)
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; strokeWidth = 1f }
        canvas.drawLine(left, y, right, y, divider)
    }
}

private fun ReaderPage.searchMatches(element: ReaderElement.Text): Boolean {
    val start = searchStart ?: return false
    val end = searchEndInclusive ?: return false
    if (element.emphasized != searchIsTitle) return false
    val elementEnd = element.chapterPosition + element.value.length - 1
    return element.chapterPosition <= max(start, end) && elementEnd >= min(start, end)
}

private fun drawAnnotationHighlight(
    canvas: android.graphics.Canvas,
    element: ReaderElement.Text,
    matched: Boolean,
    fill: Paint,
    underline: Paint,
) {
    if (!matched) return
    canvas.drawRoundRect(
        RectF(element.bounds.left, element.bounds.top, element.bounds.right, element.bounds.bottom),
        2f, 2f, fill,
    )
    underline.strokeWidth = max(1f, element.bounds.height * .045f)
    canvas.drawLine(element.bounds.left, element.bounds.bottom - 1f, element.bounds.right, element.bounds.bottom - 1f, underline)
}

private fun overlaps(range: IntRange, start: Int, length: Int): Boolean {
    if (length <= 0) return false
    val end = start + length - 1
    return start <= range.last && end >= range.first
}

internal fun nearestTextElement(elements: List<ReaderElement.Text>, x: Float, y: Float): ReaderElement.Text? {
    if (elements.isEmpty()) return null
    val inside = elements.firstOrNull { it.bounds.contains(x, y) }
    if (inside != null) return inside
    val nearest = elements.minByOrNull { element ->
        val dx = when {
            x < element.bounds.left -> element.bounds.left - x
            x > element.bounds.right -> x - element.bounds.right
            else -> 0f
        }
        val dy = when {
            y < element.bounds.top -> element.bounds.top - y
            y > element.bounds.bottom -> y - element.bounds.bottom
            else -> 0f
        }
        hypot(dx, dy)
    } ?: return null
    val tolerance = max(24f, nearest.bounds.height * 1.6f)
    return nearest.takeIf {
        val dx = max(max(it.bounds.left - x, x - it.bounds.right), 0f)
        val dy = max(max(it.bounds.top - y, y - it.bounds.bottom), 0f)
        hypot(dx, dy) <= tolerance
    }
}
