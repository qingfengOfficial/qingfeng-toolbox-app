package com.toolbox.allinone.reader

import android.graphics.Paint
import android.graphics.Typeface
import android.util.LruCache
import io.legado.app.feature.reader.core.layout.ReaderMeasuredBlock
import io.legado.app.feature.reader.core.layout.ReaderMeasuredInlineItem
import io.legado.app.feature.reader.core.layout.ReaderPaginationConfig
import io.legado.app.feature.reader.core.layout.ReaderPaginator
import io.legado.app.feature.reader.core.layout.ReaderTextAlignment as LegadoTextAlignment
import io.legado.app.feature.reader.core.layout.clusterGlyphs
import io.legado.app.feature.reader.core.model.ReaderPage
import io.legado.app.feature.reader.core.model.ReaderTextStyle
import kotlin.math.max

/**
 * Thin Android adapter around Legado's platform-free pagination engine.
 * Book/source loading remains owned by the existing Toolbox reader repositories.
 */
object ReaderLegadoPagination {
    // 章内分页是纯 CPU 活：同一章、同一排版参数重复进入时直接复用页面列表。
    // 只留 4 章，避免长章节的 span/页面对象把阅读器内存顶高。
    private const val PAGE_CACHE_ENTRIES = 4
    private val pageCache = LruCache<String, List<ReaderPage>>(PAGE_CACHE_ENTRIES)

    private fun pageCacheKey(
        content: String,
        chapterIndex: Int,
        chapterTitle: String,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        horizontalMarginPx: Float,
        verticalPaddingPx: Float,
        fontSizePx: Float,
        lineSpacing: Float,
        foregroundArgb: Int,
        typeface: Typeface?,
        firstLineIndent: Boolean,
        alignment: ReaderTextAlignment,
        baseUri: String,
        trustedLocalAssetRoot: String?,
        paragraphSpacing: Float,
        letterSpacing: Float,
    ): String = buildString(128) {
        append(content.length).append(':').append(content.hashCode())
        append(':').append(chapterIndex).append(':').append(chapterTitle.hashCode())
        append(':').append(viewportWidthPx).append('x').append(viewportHeightPx)
        append(':').append(horizontalMarginPx.toBits()).append(':').append(verticalPaddingPx.toBits())
        append(':').append(fontSizePx.toBits()).append(':').append(lineSpacing.toBits())
        append(':').append(foregroundArgb).append(':').append(typeface?.hashCode() ?: 0)
        append(':').append(firstLineIndent).append(':').append(alignment)
        append(':').append(baseUri.hashCode()).append(':').append(trustedLocalAssetRoot?.hashCode() ?: 0)
        append(':').append(paragraphSpacing.toBits()).append(':').append(letterSpacing.toBits())
    }

    /**
     * Source content may be plain text or an HTML fragment returned by a Legado `@html` rule.
     * Keep the old text paginator as the deterministic fallback for ordinary chapters.
     */
    fun paginateContent(
        content: String,
        chapterIndex: Int,
        chapterTitle: String,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        horizontalMarginPx: Float,
        verticalPaddingPx: Float,
        fontSizePx: Float,
        lineSpacing: Float,
        foregroundArgb: Int,
        typeface: Typeface?,
        firstLineIndent: Boolean,
        alignment: ReaderTextAlignment,
        baseUri: String = "",
        trustedLocalAssetRoot: String? = null,
        paragraphSpacing: Float = 0.45f,
        letterSpacing: Float = 0.02f,
    ): List<ReaderPage> {
        val key = pageCacheKey(
            content = content,
            chapterIndex = chapterIndex,
            chapterTitle = chapterTitle,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            horizontalMarginPx = horizontalMarginPx,
            verticalPaddingPx = verticalPaddingPx,
            fontSizePx = fontSizePx,
            lineSpacing = lineSpacing,
            foregroundArgb = foregroundArgb,
            typeface = typeface,
            firstLineIndent = firstLineIndent,
            alignment = alignment,
            baseUri = baseUri,
            trustedLocalAssetRoot = trustedLocalAssetRoot,
            paragraphSpacing = paragraphSpacing,
            letterSpacing = letterSpacing,
        )
        pageCache.get(key)?.let { return it }

        val htmlLike = Regex("(?is)<(?:p|div|section|article|span|a|b|strong|em|i|u|s|strike|del|ins|cite|dfn|mark|h[1-6]|br|hr|img|ul|ol|li|blockquote|pre|table|thead|tbody|tfoot|tr|td|th|figure|figcaption|address|header|footer|ruby|rt|font|small|big|center|code|tt|kbd|samp|abbr|dl|dt|dd|sup|sub|details|summary|html|head|body|style)\\b[^>]*>")
            .containsMatchIn(content)
        val pages = if (!htmlLike) {
            paginate(
                text = content,
                chapterIndex = chapterIndex,
                chapterTitle = chapterTitle,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx,
                horizontalMarginPx = horizontalMarginPx,
                verticalPaddingPx = verticalPaddingPx,
                fontSizePx = fontSizePx,
                lineSpacing = lineSpacing,
                foregroundArgb = foregroundArgb,
                typeface = typeface,
                firstLineIndent = firstLineIndent,
                alignment = alignment,
                paragraphSpacing = paragraphSpacing,
                letterSpacing = letterSpacing,
            )
        } else {
            ReaderHtmlPagination.paginate(
                html = content,
                chapterIndex = chapterIndex,
                chapterTitle = chapterTitle,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx,
                horizontalMarginPx = horizontalMarginPx,
                verticalPaddingPx = verticalPaddingPx,
                fontSizePx = fontSizePx,
                lineSpacing = lineSpacing,
                foregroundArgb = foregroundArgb,
                typeface = typeface,
                firstLineIndent = firstLineIndent,
                alignment = alignment,
                baseUri = baseUri,
                trustedLocalAssetRoot = trustedLocalAssetRoot,
                paragraphSpacing = paragraphSpacing,
                letterSpacing = letterSpacing,
            )
        }
        if (pages.isNotEmpty()) pageCache.put(key, pages)
        return pages
    }
    fun paginate(
        text: String,
        chapterIndex: Int,
        chapterTitle: String,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        horizontalMarginPx: Float,
        verticalPaddingPx: Float,
        fontSizePx: Float,
        lineSpacing: Float,
        foregroundArgb: Int,
        typeface: Typeface?,
        firstLineIndent: Boolean,
        alignment: ReaderTextAlignment,
        paragraphSpacing: Float = 0.45f,
        letterSpacing: Float = 0.02f,
    ): List<ReaderPage> {
        if (text.isEmpty() || viewportWidthPx <= 0 || viewportHeightPx <= 0) return emptyList()

        val resolvedTypeface = typeface ?: Typeface.DEFAULT
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = fontSizePx.coerceIn(8f, 72f)
            this.typeface = resolvedTypeface
        }
        val metrics = paint.fontMetrics
        val naturalLineHeight = (metrics.descent - metrics.ascent + metrics.leading).coerceAtLeast(fontSizePx)
        val lineHeight = max(naturalLineHeight, fontSizePx * lineSpacing.coerceIn(1f, 2.8f))
        val baselineOffset = -metrics.ascent + (lineHeight - naturalLineHeight) / 2f
        val textStyle = ReaderTextStyle(
            colorArgb = foregroundArgb,
            fontSizePx = paint.textSize,
            fontWeight = if (resolvedTypeface.isBold) 700 else 400,
            italic = resolvedTypeface.isItalic,
        )

        val blocks = ArrayList<ReaderMeasuredBlock>(text.count { it == '\n' } + 1)
        var paragraphStart = 0
        while (paragraphStart <= text.length) {
            val newline = text.indexOf('\n', paragraphStart).let { if (it < 0) text.length else it }
            var paragraphEnd = newline
            if (paragraphEnd > paragraphStart && text[paragraphEnd - 1] == '\r') paragraphEnd--
            val paragraph = text.substring(paragraphStart, paragraphEnd)
            if (paragraph.isEmpty()) {
                blocks += ReaderMeasuredBlock.BlankLine(
                    chapterPosition = paragraphStart,
                    lineHeightPx = lineHeight,
                    lineSpacingMultiplier = 1f,
                )
            } else {
                val widths = FloatArray(paragraph.length)
                paint.getTextWidths(paragraph, widths)
                val glyphs = clusterGlyphs(paragraph, widths)
                val items = ArrayList<ReaderMeasuredInlineItem.Text>(glyphs.text.size)
                var charOffset = 0
                glyphs.text.forEachIndexed { index, glyph ->
                    items += ReaderMeasuredInlineItem.Text(
                        value = glyph,
                        widthPx = glyphs.widthsPx[index].coerceAtLeast(0f),
                        style = textStyle,
                        chapterPosition = paragraphStart + charOffset,
                    )
                    charOffset += glyph.length
                }
                blocks += ReaderMeasuredBlock.InlineParagraph(
                    items = items,
                    indentCharacters = if (firstLineIndent) 2 else 0,
                    alignment = if (alignment == ReaderTextAlignment.JUSTIFY) LegadoTextAlignment.JUSTIFY else LegadoTextAlignment.START,
                    lineHeightPx = lineHeight,
                    baselineOffsetPx = baselineOffset,
                    baseTextSizePx = fontSizePx,
                )
            }
            if (newline >= text.length) break
            paragraphStart = newline + 1
        }

        val horizontal = horizontalMarginPx.coerceAtLeast(0f)
        val vertical = verticalPaddingPx.coerceAtLeast(0f)
        val revision = listOf(
            text.hashCode(), viewportWidthPx, viewportHeightPx,
            fontSizePx.toBits(), lineSpacing.toBits(), horizontal.toBits(), vertical.toBits(),
            foregroundArgb, resolvedTypeface.hashCode(), firstLineIndent.hashCode(), alignment.hashCode(),
            paragraphSpacing.toBits(), letterSpacing.toBits(),
        ).fold(1125899906842597L) { acc, value -> acc * 31L + value.toLong() }

        return ReaderPaginator.paginateBlocks(
            blocks = blocks,
            config = ReaderPaginationConfig(
                chapterIndex = chapterIndex,
                chapterTitle = chapterTitle,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx,
                paddingLeftPx = horizontal,
                paddingTopPx = vertical,
                paddingRightPx = horizontal,
                paddingBottomPx = vertical,
                lineHeightPx = lineHeight,
                baselineOffsetPx = baselineOffset,
                paragraphSpacingPx = lineHeight * paragraphSpacing.coerceIn(0f, 1.2f),
                letterSpacingPx = fontSizePx * letterSpacing.coerceIn(0f, 0.2f),
                revision = revision,
                continuousScroll = false,
            ),
        )
    }
}
