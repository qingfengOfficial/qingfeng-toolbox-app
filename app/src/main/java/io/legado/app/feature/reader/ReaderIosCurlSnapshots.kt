package io.legado.app.feature.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.legado.app.feature.reader.core.model.ReaderPageId

/** Compact snapshot identity for the Toolbox reader's text-only page surface. */
internal data class PageSnapshotKey(
    val pageId: ReaderPageId,
    val revision: Long,
    val layoutRevision: Long,
    val elementsHash: Int,
    val backgroundArgb: Int,
    val widthPx: Int,
    val heightPx: Int,
)

/** Small LRU-like pool: only the current and adjacent page snapshots are retained. */
internal class PageSnapshotBitmapPool {
    private val entries = LinkedHashMap<PageSnapshotKey, ImageBitmap>(4, .75f, true)

    fun get(key: PageSnapshotKey): ImageBitmap? = entries[key]

    fun put(key: PageSnapshotKey, bitmap: ImageBitmap) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return
        entries[key] = bitmap
        while (entries.size > 3) {
            val oldest = entries.entries.iterator()
            if (!oldest.hasNext()) break
            oldest.next()
            oldest.remove()
        }
    }

    suspend fun capture(layer: GraphicsLayer, key: PageSnapshotKey, settled: Boolean): ImageBitmap? {
        if (!settled) return null
        entries[key]?.let { return it }
        val image = runCatching { layer.toImageBitmap() }.getOrNull() ?: return null
        if (image.width <= 0 || image.height <= 0) return null
        put(key, image)
        return image
    }

    fun clear() = entries.clear()
}

internal fun DrawScope.drawPageSnapshot(
    image: ImageBitmap?,
    layer: GraphicsLayer,
    widthPx: Int,
    heightPx: Int,
) {
    if (image != null) {
        drawImage(image, dstOffset = IntOffset.Zero, dstSize = IntSize(widthPx, heightPx))
    } else {
        drawLayer(layer)
    }
}

@Composable
internal fun PageSnapshotLayer(
    layer: GraphicsLayer,
    redrawSignal: State<Long>,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { }
            .drawWithContent {
                redrawSignal.value
                layer.record { this@drawWithContent.drawContent() }
            }
    ) {
        content()
    }
}
