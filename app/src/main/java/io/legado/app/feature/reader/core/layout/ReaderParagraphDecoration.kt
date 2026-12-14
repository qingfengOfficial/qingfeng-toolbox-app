/*
 * Adapted from the user-supplied Legado MD3 source (GPL-3.0).
 * Keep this model in sync with ReaderPaginator's upstream contract.
 */
package io.legado.app.feature.reader.core.layout

enum class ReaderParagraphDecorationKind { QUOTE, BULLET }

data class ReaderParagraphDecoration(
    val kind: ReaderParagraphDecorationKind,
    val colorArgb: Int?,
    val sizePx: Float,
    val leadingOffsetPx: Float = 0f,
    val label: String? = null,
)
