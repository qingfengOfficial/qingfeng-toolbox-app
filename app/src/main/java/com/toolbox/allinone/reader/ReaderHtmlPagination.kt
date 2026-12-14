package com.toolbox.allinone.reader

import android.graphics.Paint
import android.graphics.Typeface
import io.legado.app.feature.reader.core.layout.ReaderImageScaleMode
import io.legado.app.feature.reader.core.layout.ReaderMeasuredBlock
import io.legado.app.feature.reader.core.layout.ReaderMeasuredInlineItem
import io.legado.app.feature.reader.core.layout.ReaderPaginationConfig
import io.legado.app.feature.reader.core.layout.ReaderPaginator
import io.legado.app.feature.reader.core.layout.ReaderTextAlignment as LegadoTextAlignment
import io.legado.app.feature.reader.core.model.ReaderPage
import io.legado.app.feature.reader.core.model.ReaderTextStyle
import io.legado.app.feature.reader.core.layout.clusterGlyphs
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.util.Locale
import kotlin.math.max

/**
 * Bounded HTML-to-Legado pagination bridge. It deliberately handles content markup only:
 * scripts, embedded documents and active form controls never enter the reader renderer.
 * Text offsets are UTF-16 offsets, matching ReaderElement.chapterPosition and the existing
 * bookmark/annotation coordinate space.
 */
internal object ReaderHtmlPagination {
    private data class InlineStyle(
        val color: Int? = null,
        val background: Int? = null,
        val weight: Int? = null,
        val italic: Boolean? = null,
        val underline: Boolean = false,
        val strike: Boolean = false,
        val fontScale: Float = 1f,
        val lineHeightPx: Float? = null,
        val family: String? = null,
        val baselineShift: Float = 0f,
        val marked: Boolean = false,
        val link: String? = null,
        val ruby: String? = null,
    )

    private data class CssRule(val selectors: List<String>, val declarations: Map<String, String>, val order: Int)
    private sealed interface Token {
        data class Text(val value: String, val style: InlineStyle) : Token
        data class Image(
            val source: String,
            val width: Float?,
            val height: Float,
            val link: String?,
            val pageBreakBefore: Boolean = false,
            val pageBreakAfter: Boolean = false,
        ) : Token
    }

    private sealed interface Block {
        data class Paragraph(val tokens: List<Token>, val alignment: LegadoTextAlignment, val indent: Boolean, val quote: Boolean) : Block
        data class Image(
            val source: String,
            val width: Float?,
            val height: Float,
            val link: String?,
            val pageBreakBefore: Boolean = false,
            val pageBreakAfter: Boolean = false,
        ) : Block
        data object Rule : Block
    }

    fun paginate(
        html: String,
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
        if (html.isBlank() || viewportWidthPx <= 0 || viewportHeightPx <= 0) return emptyList()
        val contentWidth = (viewportWidthPx - horizontalMarginPx.coerceAtLeast(0f) * 2f).coerceAtLeast(fontSizePx)
        val document = Jsoup.parseBodyFragment(html, baseUri)
        document.select("script,noscript,iframe,frame,frameset,object,embed,form,input,button,textarea,select,option,nav,svg,canvas,math,video,audio,source,track").remove()
        val cssRules = parseCssRules(document)
        document.select("style,link[rel=stylesheet]").remove()
        val parsed = parseBlocks(document.body(), cssRules, fontSizePx, contentWidth, trustedLocalAssetRoot)
        if (parsed.isEmpty()) return emptyList()

        val baseTypeface = typeface ?: Typeface.DEFAULT
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = fontSizePx.coerceIn(8f, 72f)
            this.typeface = baseTypeface
        }
        val baseMetrics = basePaint.fontMetrics
        val naturalLineHeight = (baseMetrics.descent - baseMetrics.ascent + baseMetrics.leading).coerceAtLeast(fontSizePx)
        val lineHeight = max(naturalLineHeight, fontSizePx * lineSpacing.coerceIn(1f, 2.8f))
        val baselineOffset = -baseMetrics.ascent + (lineHeight - naturalLineHeight) / 2f
        val pageBlocks = ArrayList<ReaderMeasuredBlock>(parsed.size)
        var chapterPosition = 0

        parsed.forEachIndexed { blockIndex, block ->
            when (block) {
                Block.Rule -> {
                    pageBlocks += ReaderMeasuredBlock.Rule(
                        colorArgb = (foregroundArgb and 0x00FFFFFF) or 0x55000000,
                        widthPx = contentWidth,
                        verticalPaddingPx = lineHeight * .45f,
                        chapterPosition = chapterPosition,
                    )
                }
                is Block.Image -> {
                    val explicitWidth = block.width?.coerceIn(1f, contentWidth) ?: contentWidth
                    // Unknown source dimensions get a stable landscape placeholder box. Coil later
                    // fits the decoded bitmap inside it without forcing an unbounded 1:1 image page.
                    val explicitHeight = (block.height.takeIf { it > 0f } ?: explicitWidth * .68f)
                        .coerceIn(1f, viewportHeightPx.toFloat())
                    pageBlocks += ReaderMeasuredBlock.Image(
                        source = block.source,
                        intrinsicWidthPx = explicitWidth,
                        intrinsicHeightPx = explicitHeight,
                        chapterPosition = chapterPosition,
                        horizontalAlignment = LegadoTextAlignment.CENTER,
                        scaleMode = ReaderImageScaleMode.FIT_WIDTH,
                        pageBreakBefore = block.pageBreakBefore,
                        pageBreakAfter = block.pageBreakAfter,
                        link = block.link,
                        dimensionsKnown = true,
                    )
                    chapterPosition += 1
                }
                is Block.Paragraph -> {
                    val items = ArrayList<ReaderMeasuredInlineItem>(block.tokens.size * 2)
                    var cursor = 0
                    var nextRubyGroupId = 1
                    block.tokens.forEach { token ->
                        when (token) {
                            is Token.Text -> {
                                val cleaned = token.value
                                if (cleaned.isNotEmpty()) {
                                    val style = makeTextStyle(token.style, fontSizePx, foregroundArgb)
                                    val textPaint = createPaint(style, baseTypeface)
                                    val widths = FloatArray(cleaned.length)
                                    textPaint.getTextWidths(cleaned, widths)
                                    val glyphs = clusterGlyphs(cleaned, widths)
                                    var localOffset = 0
                                    val rubyGroup = if (!token.style.ruby.isNullOrBlank()) nextRubyGroupId++ else 0
                                    glyphs.text.forEachIndexed { index, glyph ->
                                        items += ReaderMeasuredInlineItem.Text(
                                            value = glyph,
                                            widthPx = glyphs.widthsPx[index].coerceAtLeast(0f),
                                            style = style,
                                            chapterPosition = chapterPosition + cursor + localOffset,
                                            link = token.style.link,
                                            lineHeightPx = effectiveLineHeight(token.style, style.fontSizePx, fontSizePx, lineHeight, naturalLineHeight),
                                            baselineOffsetPx = effectiveBaselineOffset(token.style, style.fontSizePx, fontSizePx, baselineOffset, lineHeight, naturalLineHeight),
                                            baselineShiftPx = token.style.baselineShift * fontSizePx,
                                            rubyGroupId = rubyGroup,
                                            rubyText = token.style.ruby.takeIf { index == 0 },
                                            rubyFontSizePx = fontSizePx * .48f,
                                            rubyBaselineDeltaPx = -fontSizePx * .58f,
                                        )
                                        localOffset += glyph.length
                                    }
                                    cursor += cleaned.length
                                }
                            }
                            is Token.Image -> {
                                val imageWidth = (token.width ?: (fontSizePx * 1.8f)).coerceIn(1f, contentWidth)
                                val imageHeight = token.height.takeIf { it > 0f } ?: imageWidth * .72f
                                items += ReaderMeasuredInlineItem.Image(
                                    source = token.source,
                                    widthPx = imageWidth,
                                    heightPx = imageHeight.coerceIn(1f, viewportHeightPx.toFloat()),
                                    chapterPosition = chapterPosition + cursor,
                                    link = token.link,
                                )
                                cursor += 1
                            }
                        }
                    }
                    if (items.isNotEmpty()) {
                        val textOnly = block.tokens.filterIsInstance<Token.Text>().joinToString("") { it.value }
                        pageBlocks += ReaderMeasuredBlock.InlineParagraph(
                            items = items,
                            indentCharacters = if (firstLineIndent && block.indent && !block.quote && textOnly.isNotBlank()) 2 else 0,
                            alignment = when {
                                block.alignment != LegadoTextAlignment.START -> block.alignment
                                alignment == ReaderTextAlignment.JUSTIFY -> LegadoTextAlignment.JUSTIFY
                                else -> LegadoTextAlignment.START
                            },
                            lineHeightPx = lineHeight,
                            baselineOffsetPx = baselineOffset,
                            baseTextSizePx = fontSizePx,
                            lineSpacingMultiplier = 1f,
                        )
                        chapterPosition += cursor
                    } else {
                        pageBlocks += ReaderMeasuredBlock.BlankLine(chapterPosition, lineHeight, 1f)
                    }
                }
            }
            if (blockIndex < parsed.lastIndex && block !is Block.Rule) chapterPosition += 1
        }

        val revision = listOf(html.hashCode(), viewportWidthPx, viewportHeightPx, fontSizePx.toBits(),
            lineSpacing.toBits(), horizontalMarginPx.toBits(), verticalPaddingPx.toBits(), foregroundArgb,
            baseTypeface.hashCode(), firstLineIndent.hashCode(), alignment.hashCode(),
            paragraphSpacing.toBits(), letterSpacing.toBits()).fold(1469598103934665603L) { acc, value ->
            (acc xor value.toLong()) * 1099511628211L
        }
        return ReaderPaginator.paginateBlocks(
            pageBlocks,
            ReaderPaginationConfig(
                chapterIndex = chapterIndex,
                chapterTitle = chapterTitle,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx,
                paddingLeftPx = horizontalMarginPx.coerceAtLeast(0f),
                paddingTopPx = verticalPaddingPx.coerceAtLeast(0f),
                paddingRightPx = horizontalMarginPx.coerceAtLeast(0f),
                paddingBottomPx = verticalPaddingPx.coerceAtLeast(0f),
                lineHeightPx = lineHeight,
                baselineOffsetPx = baselineOffset,
                paragraphSpacingPx = lineHeight * paragraphSpacing.coerceIn(0f, 1.2f),
                letterSpacingPx = fontSizePx * letterSpacing.coerceIn(0f, 0.2f),
                revision = revision,
                continuousScroll = false,
            ),
        )
    }

    /**
     * Produces the exact UTF-16 text/placeholder stream used by measured-page chapter offsets.
     * Local HTML scroll/search/TTS and fixed-page selection therefore share one anchor space.
     */
    fun looksLikeHtml(content: String): Boolean = Regex(
        "(?is)<(?:p|div|section|article|span|a|b|strong|em|i|u|s|strike|del|ins|cite|dfn|mark|h[1-6]|br|hr|img|ul|ol|li|blockquote|pre|table|thead|tbody|tfoot|tr|td|th|figure|figcaption|address|header|footer|ruby|rt|font|small|big|center|code|tt|kbd|samp|abbr|dl|dt|dd|sup|sub|details|summary|html|head|body|style)\\b[^>]*>"
    ).containsMatchIn(content)

    fun extractPlainText(
        html: String,
        trustedLocalAssetRoot: String? = null,
        baseUri: String = "",
    ): String {
        if (html.isBlank()) return ""
        val document = Jsoup.parseBodyFragment(html, baseUri)
        // style/head/title 必须一起移除：正文里内联的 CSS 若留在这里，
        // 会被当成普通文本逐行排版，阅读页上就会出现一大段样式代码。
        document.select("script,noscript,style,head,meta,title,link,iframe,frame,frameset,object,embed,form,input,button,textarea,select,option,nav,svg,canvas,math,video,audio,source,track").remove()
        val blocks = parseBlocks(document.body(), parseCssRules(document), 17f, 1_000f, trustedLocalAssetRoot)
        return buildString {
            blocks.forEachIndexed { index, block ->
                when (block) {
                    is Block.Paragraph -> block.tokens.forEach { token ->
                        when (token) {
                            is Token.Text -> append(token.value)
                            is Token.Image -> append('\uFFFC')
                        }
                    }
                    is Block.Image -> append('\uFFFC')
                    Block.Rule -> Unit
                }
                if (index < blocks.lastIndex && block !is Block.Rule) append('\n')
            }
        }.trimEnd()
    }

    private fun parseBlocks(
        root: Element,
        cssRules: List<CssRule>,
        baseFontSizePx: Float,
        contentWidthPx: Float,
        trustedLocalAssetRoot: String?,
    ): List<Block> {
        val result = mutableListOf<Block>()
        var tokens = mutableListOf<Token>()
        var currentAlignment = LegadoTextAlignment.START
        var currentIndent = true
        var currentQuote = false

        fun flush() {
            while (tokens.firstOrNull() is Token.Text && (tokens.first() as Token.Text).value.isBlank()) tokens.removeAt(0)
            while (tokens.lastOrNull() is Token.Text && (tokens.last() as Token.Text).value.isBlank()) tokens.removeAt(tokens.lastIndex)
            if (tokens.isNotEmpty()) {
                val merged = mutableListOf<Token>()
                tokens.forEach { token ->
                    val last = merged.lastOrNull()
                    if (token is Token.Text && last is Token.Text && token.style == last.style) {
                        merged[merged.lastIndex] = last.copy(value = last.value + token.value)
                    } else merged += token
                }
                if (merged.size == 1 && merged[0] is Token.Image) {
                    val image = merged[0] as Token.Image
                    result += Block.Image(
                        source = image.source,
                        width = image.width,
                        height = image.height,
                        link = image.link,
                        pageBreakBefore = image.pageBreakBefore,
                        pageBreakAfter = image.pageBreakAfter,
                    )
                } else {
                    result += Block.Paragraph(merged, currentAlignment, currentIndent, currentQuote)
                }
                tokens = mutableListOf()
            }
        }

        fun visit(node: Node, inherited: InlineStyle, inPre: Boolean = false) {
            when (node) {
                is TextNode -> {
                    val raw = node.wholeText
                    if (inPre) {
                        val lines = raw.replace("\r\n", "\n").split('\n')
                        lines.forEachIndexed { index, line ->
                            if (line.isNotEmpty()) tokens += Token.Text(line, inherited)
                            if (index < lines.lastIndex) tokens += Token.Text("\n", inherited)
                        }
                    } else {
                        val value = raw.replace(Regex("[\\s\\u00A0]+"), " ")
                        if (value.isNotEmpty()) tokens += Token.Text(value, inherited)
                    }
                }
                is Element -> {
                    val tag = node.normalName().lowercase(Locale.ROOT)
                    val visibility = computedDeclarations(node, cssRules)
                    if (node.hasAttr("hidden") || visibility["display"].equals("none", true) ||
                        visibility["visibility"].equals("hidden", true) || visibility["visibility"].equals("collapse", true)
                    ) return
                    when (tag) {
                        "script", "style", "noscript", "iframe", "frame", "frameset", "object", "embed", "form", "input", "button", "textarea", "select", "option", "nav", "svg", "canvas", "math", "video", "audio", "source", "track" -> return
                        "br" -> { tokens += Token.Text("\n", inherited); return }
                        "hr" -> { flush(); result += Block.Rule; return }
                        "img" -> {
                            val src = sequenceOf("src", "data-src", "data-original", "data-lazy-src", "data-echo", "data-url")
                                .map { attribute ->
                                    val raw = node.attr(attribute).trim()
                                    if (raw.isBlank()) "" else node.absUrl(attribute).ifBlank { raw }
                                }.firstOrNull(String::isNotBlank).orEmpty()
                            if (src.isNotBlank() && isAllowedImageSource(src, trustedLocalAssetRoot)) tokens += Token.Image(
                                source = src,
                                width = parseImageDimension(node.attr("width"), contentWidthPx)
                                    ?: parseImageDimension(declaration(node.attr("style"), "width").orEmpty(), contentWidthPx),
                                height = parseLength(node.attr("height")) ?: parseLength(declaration(node.attr("style"), "height").orEmpty()) ?: 0f,
                                link = inherited.link,
                                pageBreakBefore = node.hasAttr("data-qf-page-break"),
                                pageBreakAfter = node.hasAttr("data-qf-page-break"),
                            ) else node.attr("alt").takeIf(String::isNotBlank)?.let { tokens += Token.Text(it, inherited) }
                            return
                        }
                        "ruby" -> {
                            val base = node.childNodes().filterNot { child -> child is Element && child.normalName() in setOf("rt", "rp") }
                                .joinToString("") { child -> if (child is TextNode) child.wholeText else (child as? Element)?.text().orEmpty() }
                            val ruby = node.selectFirst("rt")?.text().orEmpty()
                            if (base.isNotBlank()) {
                                val style = applyTagStyle(inherited, tag, node, cssRules, baseFontSizePx)
                                tokens += Token.Text(base, style.copy(ruby = ruby.takeIf(String::isNotBlank)))
                            }
                            return
                        }
                    }
                    val parentTag = node.parent()?.normalName()
                    // Common lists and tables wrap cell content in <p>. Keep that paragraph
                    // inline with its owning bullet/cell rather than flushing the prefix alone.
                    val isBlock = tag in BLOCK_TAGS && !(tag == "p" && parentTag in setOf("li", "td", "th"))
                    if (isBlock) flush()
                    var style = applyTagStyle(inherited, tag, node, cssRules, baseFontSizePx)
                    val oldAlignment = currentAlignment
                    val oldIndent = currentIndent
                    val oldQuote = currentQuote
                    if (isBlock) {
                        val blockDeclarations = computedDeclarations(node, cssRules)
                        currentAlignment = parseAlignment(blockDeclarations["text-align"])
                            ?: parseAlignment(node.attr("align"))
                            ?: if (tag == "center") LegadoTextAlignment.CENTER else oldAlignment
                        currentIndent = tag !in HEADING_TAGS && tag !in setOf("pre", "li", "dt", "dd")
                        currentQuote = tag == "blockquote" || oldQuote
                        if (tag == "li") {
                            val bullet = if (parentTag == "ol") "${orderedListNumber(node)}. " else "• "
                            tokens += Token.Text(bullet, style)
                        }
                    } else if (tag == "td" || tag == "th") {
                        if (tokens.isNotEmpty()) tokens += Token.Text("  ", style)
                        if (tag == "th") style = style.copy(weight = 700)
                    }
                    node.childNodes().forEach { child -> visit(child, style, inPre || tag == "pre") }
                    if (isBlock) {
                        flush()
                        currentAlignment = oldAlignment
                        currentIndent = oldIndent
                        currentQuote = oldQuote
                    }
                }
                else -> node.childNodes().forEach { child -> visit(child, inherited, inPre) }
            }
        }
        root.childNodes().forEach { visit(it, InlineStyle()) }
        flush()
        return result
    }

    private fun orderedListNumber(item: Element): Int {
        val list = item.parent() ?: return item.attr("value").toIntOrNull() ?: 1
        var number = list.attr("start").toIntOrNull() ?: 1
        list.children().take(item.elementSiblingIndex()).filter { it.normalName() == "li" }.forEach { previous ->
            number = (previous.attr("value").toIntOrNull() ?: number) + 1
        }
        return item.attr("value").toIntOrNull() ?: number
    }

    private fun applyTagStyle(parent: InlineStyle, tag: String, element: Element, rules: List<CssRule>, baseFontSizePx: Float): InlineStyle {
        val declarations = computedDeclarations(element, rules)
        var style = parent
        if (tag in setOf("b", "strong", "th")) style = style.copy(weight = 700)
        if (tag in setOf("i", "em", "cite", "dfn")) style = style.copy(italic = true)
        if (tag == "u" || tag == "ins") style = style.copy(underline = true)
        if (tag in setOf("s", "strike", "del")) style = style.copy(strike = true)
        if (tag in setOf("code", "tt", "kbd", "samp")) style = style.copy(family = "monospace")
        if (tag == "small") style = style.copy(fontScale = parent.fontScale * .82f)
        if (tag == "big") style = style.copy(fontScale = parent.fontScale * 1.18f)
        if (tag == "mark") style = style.copy(background = 0x66FFEB3B, marked = true)
        if (tag == "sup") style = style.copy(fontScale = parent.fontScale * .75f, baselineShift = -.32f)
        if (tag == "sub") style = style.copy(fontScale = parent.fontScale * .75f, baselineShift = .22f)
        if (tag in HEADING_TAGS) style = style.copy(weight = 700, fontScale = parent.fontScale * headingScale(tag))
        if (tag == "font") {
            element.attr("color").takeIf(String::isNotBlank)?.let { parseCssColor(it) }?.let { style = style.copy(color = it) }
            element.attr("face").takeIf(String::isNotBlank)?.let { style = style.copy(family = it.trim().substringBefore(',').trim('\'', '\"')) }
            element.attr("size").toIntOrNull()?.let { htmlSize ->
                val scale = when (htmlSize) { 1 -> .72f; 2 -> .82f; 3 -> 1f; 4 -> 1.18f; 5 -> 1.42f; 6 -> 1.72f; 7 -> 2f; else -> 1f }
                style = style.copy(fontScale = parent.fontScale * scale)
            }
        }
        declarations["color"]?.let { parseCssColor(it) }?.let { style = style.copy(color = it) }
        if (declarations.containsKey("background-color")) {
            style = style.copy(background = declarations["background-color"]?.let(::parseCssColor))
        }
        declarations["font-weight"]?.let { value ->
            style = style.copy(weight = when {
                value.equals("bold", true) || value.equals("bolder", true) -> 700
                value.equals("normal", true) || value.equals("lighter", true) -> 400
                else -> value.toIntOrNull()?.coerceIn(100, 900) ?: style.weight
            })
        }
        declarations["font-style"]?.let { style = style.copy(italic = it.equals("italic", true) || it.equals("oblique", true)) }
        declarations["text-decoration"]?.let { value ->
            style = if (value.equals("none", true)) style.copy(underline = false, strike = false) else style.copy(
                underline = style.underline || value.contains("underline", true),
                strike = style.strike || value.contains("line-through", true),
            )
        }
        declarations["font-size"]?.let { parseFontScale(it, baseFontSizePx) }?.let { scale ->
            val rawSize = declarations["font-size"].orEmpty().trim().lowercase(Locale.ROOT)
            val absolute = rawSize.endsWith("px") || rawSize.endsWith("pt")
            style = style.copy(fontScale = ((if (absolute) 1f else parent.fontScale) * scale).coerceIn(.55f, 2.6f))
        }
        declarations["line-height"]?.let { rawLineHeight ->
            val currentFontSize = baseFontSizePx * style.fontScale
            if (rawLineHeight.equals("normal", true)) {
                style = style.copy(lineHeightPx = null)
            } else {
                parseLineHeight(rawLineHeight, currentFontSize)?.let { style = style.copy(lineHeightPx = it) }
            }
        }
        declarations["font-family"]?.let { rawFamily ->
            val family = rawFamily.trim().substringBefore(',').trim().removeSurrounding("'").removeSurrounding("\"")
            if (family.isNotBlank() && !family.equals("inherit", true) && !family.equals("initial", true) && !family.equals("unset", true)) {
                style = style.copy(family = family)
            }
        }
        element.attr("href").takeIf(String::isNotBlank)?.let { raw ->
            style = style.copy(link = element.absUrl("href").ifBlank { raw.trim() })
        }
        return style
    }

    private fun makeTextStyle(style: InlineStyle, baseSize: Float, foreground: Int) = ReaderTextStyle(
        colorArgb = style.color ?: foreground,
        fontSizePx = (baseSize * style.fontScale).coerceIn(baseSize * .55f, baseSize * 2.6f),
        fontWeight = style.weight ?: 400,
        italic = style.italic ?: false,
        backgroundArgb = style.background,
        fontFamily = style.family ?: "sans-serif",
        strikeThrough = style.strike,
        nativeUnderline = style.underline,
        marked = style.marked,
    )

    private fun effectiveLineHeight(style: InlineStyle, styledFontSizePx: Float, baseFontSizePx: Float, baseLineHeightPx: Float, naturalLineHeightPx: Float): Float {
        val scale = styledFontSizePx / baseFontSizePx.coerceAtLeast(1f)
        val naturalScaled = naturalLineHeightPx * scale
        return (style.lineHeightPx ?: baseLineHeightPx * scale).coerceIn(styledFontSizePx * .75f, styledFontSizePx * 3.5f)
            .coerceAtLeast(naturalScaled.coerceAtMost(styledFontSizePx * 3.5f))
    }

    private fun effectiveBaselineOffset(style: InlineStyle, styledFontSizePx: Float, baseFontSizePx: Float, baseBaselinePx: Float, baseLineHeightPx: Float, naturalLineHeightPx: Float): Float {
        val scale = styledFontSizePx / baseFontSizePx.coerceAtLeast(1f)
        val naturalScaled = naturalLineHeightPx * scale
        val targetLine = effectiveLineHeight(style, styledFontSizePx, baseFontSizePx, baseLineHeightPx, naturalLineHeightPx)
        return (baseBaselinePx * scale + (targetLine - naturalScaled) / 2f).coerceIn(0f, targetLine)
    }

    private fun createPaint(style: ReaderTextStyle, baseTypeface: Typeface) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textSize = style.fontSizePx
        val family = Typeface.create(style.fontFamily, Typeface.NORMAL)
        val resolved = if (style.fontFamily == "sans-serif") baseTypeface else family
        val typefaceStyle = when {
            style.fontWeight >= 600 && style.italic -> Typeface.BOLD_ITALIC
            style.fontWeight >= 600 -> Typeface.BOLD
            style.italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        typeface = Typeface.create(resolved, typefaceStyle)
    }

    private fun computedDeclarations(element: Element, rules: List<CssRule>): Map<String, String> {
        val declarations = linkedMapOf<String, String>()
        rules.mapNotNull { rule ->
            val matchedSpecificity = rule.selectors.asSequence()
                .filter { selector -> runCatching { element.`is`(selector) }.getOrDefault(false) }
                .maxOfOrNull(::specificity)
            matchedSpecificity?.let { it to rule }
        }.sortedWith(compareBy<Pair<Int, CssRule>>({ it.first }, { it.second.order }))
            .forEach { (_, rule) -> declarations.putAll(rule.declarations) }
        declarations.putAll(parseDeclarations(element.attr("style")))
        return declarations
    }

    /** Remote book markup must not turn the image loader into a localhost/private-network probe. */
    private fun isAllowedImageSource(raw: String, trustedLocalAssetRoot: String?): Boolean {
        if (raw.startsWith("data:image/", ignoreCase = true)) {
            val header = raw.substringBefore(',').lowercase(Locale.ROOT)
            return raw.length <= 2 * 1024 * 1024 && !header.contains("svg")
        }
        return runCatching {
            val uri = java.net.URI(raw)
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return@runCatching false
            if (scheme == "file") {
                val root = trustedLocalAssetRoot?.let { java.io.File(it).canonicalFile } ?: return@runCatching false
                val asset = java.io.File(uri).canonicalFile
                return@runCatching asset.path.startsWith(root.path + java.io.File.separator) && asset.isFile
            }
            if (scheme != "http" && scheme != "https") return@runCatching false
            if (uri.rawUserInfo != null || (scheme == "https" && uri.port !in listOf(-1, 443)) ||
                (scheme == "http" && uri.port !in listOf(-1, 80))) return@runCatching false
            val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return@runCatching false
            if (host.isBlank() || host == "localhost" || host.endsWith(".localhost") ||
                host.endsWith(".local") || host.endsWith(".internal") || host.endsWith(".lan")) return@runCatching false
            val addresses = java.net.InetAddress.getAllByName(host)
            addresses.isNotEmpty() && addresses.none(::isNonPublicImageAddress)
        }.getOrDefault(false)
    }

    private fun isNonPublicImageAddress(address: java.net.InetAddress): Boolean {
        val bytes = address.address
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress) return true
        if (bytes.size == 4) {
            val a = bytes[0].toInt() and 0xFF
            val b = bytes[1].toInt() and 0xFF
            val c = bytes[2].toInt() and 0xFF
            return a == 0 || a == 10 || a == 127 || a >= 224 ||
                (a == 100 && b in 64..127) || (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) || (a == 192 && b == 168) ||
                (a == 192 && b == 0 && c in setOf(0, 2)) ||
                (a == 198 && (b in 18..19 || (b == 51 && c == 100))) ||
                (a == 203 && b == 0 && c == 113)
        }
        if (bytes.size == 16) {
            val first = bytes[0].toInt() and 0xFF
            val second = bytes[1].toInt() and 0xFF
            return (first and 0xFE) == 0xFC || (first == 0x20 && second == 0x01 &&
                (bytes[2].toInt() and 0xFF) == 0x0D && (bytes[3].toInt() and 0xFF) == 0xB8)
        }
        return true
    }

    private fun parseCssRules(document: org.jsoup.nodes.Document): List<CssRule> {
        val result = mutableListOf<CssRule>()
        var order = 0
        document.select("style").forEach { style ->
            val css = style.data().ifBlank { style.html() }
            Regex("(?s)([^{}]+)\\{([^{}]*)}").findAll(css).forEach ruleLoop@ { match ->
                val selector = match.groupValues[1].trim()
                if (selector.startsWith("@") || selector.length > 180) return@ruleLoop
                val selectors = selector.split(',').map(String::trim).filter { it.isNotBlank() && it.length <= 100 }
                val declarations = parseDeclarations(match.groupValues[2])
                if (selectors.isNotEmpty() && declarations.isNotEmpty()) result += CssRule(selectors, declarations, order++)
            }
        }
        return result
    }

    private fun parseDeclarations(raw: String): Map<String, String> = raw.split(';').mapNotNull { item ->
        val colon = item.indexOf(':')
        if (colon <= 0) null else item.substring(0, colon).trim().lowercase(Locale.ROOT) to item.substring(colon + 1).trim().removeSuffix("!important").trim()
    }.toMap()

    private fun declaration(style: String, property: String): String? = parseDeclarations(style)[property]

    private fun parseCssColor(raw: String): Int? {
        val value = raw.trim().lowercase(Locale.ROOT)
        if (value.isBlank() || value == "transparent" || value == "inherit" || value == "currentcolor" || value == "initial" || value == "unset") return null
        if (value.startsWith("rgb(")) {
            val parts = value.removePrefix("rgb(").removeSuffix(")").split(',').mapNotNull { it.trim().toFloatOrNull() }
            if (parts.size == 3) return android.graphics.Color.rgb(parts[0].toInt().coerceIn(0, 255), parts[1].toInt().coerceIn(0, 255), parts[2].toInt().coerceIn(0, 255))
        }
        return runCatching { android.graphics.Color.parseColor(value) }.getOrNull()
    }

    private fun parseFontScale(raw: String, baseFontSizePx: Float): Float? {
        val value = raw.trim().lowercase(Locale.ROOT)
        val number = Regex("^([0-9]+(?:\\.[0-9]+)?)(px|pt|em|rem|%)?$").matchEntire(value) ?: return null
        val amount = number.groupValues[1].toFloatOrNull() ?: return null
        return when (number.groupValues[2]) {
            "px" -> amount / baseFontSizePx.coerceAtLeast(1f)
            "pt" -> amount * 96f / 72f / baseFontSizePx.coerceAtLeast(1f)
            "em", "rem" -> amount
            "%" -> amount / 100f
            else -> if (amount in .5f..3f) amount else amount / 17f
        }.coerceIn(.55f, 2.6f)
    }

    private fun parseLineHeight(raw: String, fontSizePx: Float): Float? {
        val value = raw.trim().lowercase(Locale.ROOT)
        val match = Regex("^([0-9]+(?:\\.[0-9]+)?)(px|pt|em|%)?$").matchEntire(value) ?: return null
        val amount = match.groupValues[1].toFloatOrNull() ?: return null
        val pixels = when (match.groupValues[2]) {
            "px" -> amount
            "pt" -> amount * 96f / 72f
            "em" -> amount * fontSizePx
            "%" -> amount * fontSizePx / 100f
            else -> amount * fontSizePx
        }
        return pixels.takeIf { it.isFinite() && it > 0f }?.coerceIn(fontSizePx * .75f, fontSizePx * 3.5f)
    }

    private fun parseImageDimension(raw: String, availableWidthPx: Float): Float? {
        val value = raw.trim().lowercase(Locale.ROOT)
        if (value.endsWith("%")) {
            val percent = value.removeSuffix("%").toFloatOrNull() ?: return null
            return (availableWidthPx * percent.coerceIn(1f, 100f) / 100f).takeIf { it > 0f }
        }
        return parseLength(value)
    }

    private fun parseLength(raw: String): Float? {
        val value = raw.trim().lowercase(Locale.ROOT)
        val number = Regex("^([0-9]+(?:\\.[0-9]+)?)(px|dp|sp)?$").matchEntire(value) ?: return null
        return number.groupValues[1].toFloatOrNull()?.takeIf { it > 0f }
    }

    private fun parseAlignment(raw: String?): LegadoTextAlignment? = when (raw?.trim()?.lowercase(Locale.ROOT)) {
        "center" -> LegadoTextAlignment.CENTER
        "right", "end" -> LegadoTextAlignment.END
        "left", "start" -> LegadoTextAlignment.START
        "justify" -> LegadoTextAlignment.JUSTIFY
        else -> null
    }

    private fun headingScale(tag: String): Float = when (tag) {
        "h1" -> 1.65f
        "h2" -> 1.45f
        "h3" -> 1.3f
        "h4" -> 1.18f
        "h5" -> 1.08f
        else -> 1f
    }

    private fun specificity(selector: String): Int = selector.count { it == '#' } * 100 + selector.count { it == '.' || it == '[' } * 10 + selector.count { it.isLetter() }

    private val HEADING_TAGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val BLOCK_TAGS = HEADING_TAGS + setOf("p", "div", "section", "article", "blockquote", "ul", "ol", "li", "pre", "figure", "figcaption", "dt", "dd", "dl", "address", "header", "footer", "center", "table", "thead", "tbody", "tfoot", "tr", "details", "summary")
}
