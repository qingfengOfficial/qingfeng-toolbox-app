package com.toolbox.allinone.reader

import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import io.legado.app.feature.reader.PageSnapshotBitmapPool
import io.legado.app.feature.reader.PageSnapshotKey
import io.legado.app.feature.reader.components.ioscurl.IosCurlPageStack
import io.legado.app.feature.reader.components.ioscurl.IosCurlTurn
import io.legado.app.feature.reader.core.model.ReaderPage
import io.legado.app.feature.reader.core.model.ReaderPageWindow
import io.legado.app.feature.reader.core.transition.ReaderTurnDirection

/** Adapts Legado's original iOS curl page stack to the Toolbox measured-page host. */
@Composable
internal fun ReaderIosCurlPaginatedSurface(
    pages: List<ReaderPage>,
    pageIndex: Int,
    direction: ReaderTurnDirection?,
    turn: IosCurlTurn,
    background: Color,
    typeface: Typeface?,
    annotationBookKey: String,
    chapterText: String? = null,
    sharedSelectionRange: IntRange? = null,
    crossChapterSelection: ReaderCrossChapterSelection? = null,
    selectedTextOverride: String? = null,
    onSelectionRangeChange: ((IntRange?) -> Unit)? = null,
    onExtendSelection: ((Boolean) -> Unit)? = null,
    furniture: (ReaderPage) -> ReaderPageFurniture? = { null },
    modifier: Modifier = Modifier,
) {
    val current = pages.getOrNull(pageIndex) ?: return
    var annotationVisualRevision by remember(current.id.chapterIndex) { mutableIntStateOf(0) }
    val window = remember(pages, pageIndex) {
        ReaderPageWindow(
            previous = pages.getOrNull(pageIndex - 1),
            current = current,
            next = pages.getOrNull(pageIndex + 1),
        )
    }
    val snapshots = remember { PageSnapshotBitmapPool() }
    val baseLayer = rememberGraphicsLayer()
    val revealLayer = rememberGraphicsLayer()
    val redrawSignal = rememberUpdatedState(
        current.revision * 31L + current.layoutRevision + current.elements.hashCode().toLong() +
            annotationVisualRevision + (sharedSelectionRange?.hashCode()?.toLong() ?: 0L)
    )
    DisposableEffect(snapshots) {
        onDispose { snapshots.clear() }
    }

    Box(modifier.fillMaxSize().background(background)) {
        IosCurlPageStack(
            pages = window,
            direction = direction,
            turn = turn,
            redrawSignal = redrawSignal,
            snapshots = snapshots,
            baseLayer = baseLayer,
            revealLayer = revealLayer,
            background = background,
            snapshotKey = { page, width, height ->
                PageSnapshotKey(
                    pageId = page.id,
                    revision = page.revision + annotationVisualRevision,
                    layoutRevision = page.layoutRevision,
                    elementsHash = page.elements.hashCode(),
                    backgroundArgb = background.toArgb(),
                    widthPx = width,
                    heightPx = height,
                )
            },
            // The measured-page drawing host produces a deterministic layer for a fixed page and annotation revision.
            settled = { true },
        ) { page ->
            Box(Modifier.fillMaxSize().background(background)) {
                ReaderPaginatedSurface(
                    page = page,
                    typeface = typeface,
                    annotationBookKey = annotationBookKey,
                    onAnnotationChanged = { annotationVisualRevision++ },
                    chapterText = chapterText,
                    sharedSelectionRange = sharedSelectionRange,
                    crossChapterSelection = crossChapterSelection,
                    selectedTextOverride = selectedTextOverride,
                    onSelectionRangeChange = onSelectionRangeChange,
                    onExtendSelection = onExtendSelection,
                    showSelectionToolbar = page.id.pageIndex == pageIndex,
                    furniture = furniture(page),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
