#!/usr/bin/env python3
"""Static contract checks for Round112's remote source HTML-to-pagination bridge.

These are source-contract checks. They do not execute Jsoup, Android graphics, Coil,
Compose, a real book-source site, or a physical device.
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
READER = ROOT / "app/src/main/java/com/toolbox/allinone/reader"
HTML = (READER / "ReaderHtmlPagination.kt").read_text(encoding="utf-8")
PAGINATION = (READER / "ReaderLegadoPagination.kt").read_text(encoding="utf-8")
REPOSITORY = (READER / "ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
SCREEN = (READER / "ReaderScreen.kt").read_text(encoding="utf-8")
CURL = (READER / "ReaderIosCurlPaginatedSurface.kt").read_text(encoding="utf-8")
APP_VERSION = (ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
CHANGELOG = (ROOT / "CHANGELOG_v2.3.md").read_text(encoding="utf-8")
RELEASE_NOTES = (ROOT / "docs/release/RELEASE_NOTES_v2.3.md").read_text(encoding="utf-8")
GRADLE_WRAPPER = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text(encoding="utf-8")

checks = {
    "HTML content uses a dedicated parser adapter": "internal object ReaderHtmlPagination" in HTML,
    "HTML fragments are parsed with Jsoup body-fragment semantics": "Jsoup.parseBodyFragment(html, baseUri)" in HTML,
    "active document and media elements are removed before layout": all(
        tag in HTML for tag in ["script,noscript,iframe", "form,input,button", "svg,canvas,math,video,audio"]
    ),
    "inline style blocks are parsed before removal": HTML.index("parseCssRules(document)") < HTML.index('document.select("style,link[rel=stylesheet]").remove()'),
    "CSS selector cascade uses matched selector specificity": "matchedSpecificity" in HTML and "element.`is`(selector)" in HTML,
    "inline declarations are applied after matched stylesheet declarations": "declarations.putAll(parseDeclarations(element.attr(\"style\")))" in HTML,
    "br and preformatted newlines remain standalone measured clusters": 'Token.Text("\\n", inherited)' in HTML and "cluster == \"\\n\"" in (ROOT / "app/src/main/java/io/legado/app/feature/reader/core/layout/ChineseLineBreaker.kt").read_text(encoding="utf-8") and "0x000A, 0x000D" in (ROOT / "app/src/main/java/io/legado/app/feature/reader/core/layout/ReaderLayoutMath.kt").read_text(encoding="utf-8"),
    "paragraph, heading, list, quote and preformatted blocks are mapped": all(
        tag in HTML for tag in ['"p"', '"blockquote"', '"pre"', '"ul"', '"ol"', '"li"', '"h1"']
    ),
    "table rows and cells preserve readable separators": all(tag in HTML for tag in ['"table"', '"tr"', '"td"', '"th"', 'Token.Text("  ", style)']),
    "ordered lists respect ol start and continuing li value attributes": 'attr("start")' in HTML and 'attr("value")' in HTML and "orderedListNumber(item: Element)" in HTML,
    "paragraphs nested inside list/table cells stay with their prefix/cell": 'tag == "p" && parentTag in setOf("li", "td", "th")' in HTML,
    "legacy font color face and size are mapped": all(token in HTML for token in ['attr("color")', 'attr("face")', 'attr("size")']),
    "CSS line-height is measured into each inline glyph run": "parseLineHeight(rawLineHeight, currentFontSize)" in HTML and "lineHeightPx = effectiveLineHeight(" in HTML,
    "percentage image widths are resolved against the reader content width": 'parseImageDimension(node.attr("width"), contentWidthPx)' in HTML and 'value.endsWith("%")' in HTML,
    "font family weight italic underline and strike are mapped": all(
        token in HTML for token in ['"font-family"', '"font-weight"', '"font-style"', '"text-decoration"', 'strike =']
    ),
    "transparent background and text-decoration none can reset inherited marks": 'containsKey("background-color")' in HTML and 'value.equals("none", true)' in HTML,
    "sup sub and ruby preserve annotation offsets": all(token in HTML for token in ['"sup"', '"sub"', 'rubyGroupId = rubyGroup', 'rubyText =']),
    "inline and standalone images enter measured page blocks": all(
        token in HTML for token in ['ReaderMeasuredBlock.Image(', 'ReaderMeasuredInlineItem.Image(', 'ReaderImageScaleMode.FIT_WIDTH']
    ),
    "image URL policy limits schemes ports and private-address targets": all(
        token in HTML for token in ['scheme != "http"', 'uri.rawUserInfo', 'localhost', 'isNonPublicImageAddress', 'isLinkLocalAddress', 'isSiteLocalAddress']
    ),
    "SVG data images are rejected and data payloads are bounded": 'header.contains("svg")' in HTML and '2 * 1024 * 1024' in HTML,
    "HTML parser ends in Legado ReaderPaginator measured layout": "ReaderPaginator.paginateBlocks(" in HTML and "ReaderPaginationConfig(" in HTML,
    "plain text remains on the existing paginator path": "if (!htmlLike) return paginate(" in PAGINATION,
    "full document wrappers and inline styles are recognized as HTML input": all(token in PAGINATION for token in ['|html|head|body|style)']),
    "HTML tag detection includes semantic table and rich-text elements": all(
        token in PAGINATION for token in ['|figure|', '|thead|', '|td|', '|sup|', '|sub|', '|details|']
    ),
    "fixed-page screen now paginates source content through HTML-aware entry": "ReaderLegadoPagination.paginateContent(" in SCREEN,
    "Curl continues to render the same measured ReaderPage surface": "ReaderPaginatedSurface(" in CURL,
    "book-source body extraction still supports the html selector mode": '"html" -> element.html()' in REPOSITORY,
    "readChapter keeps HTML fragments and resolves them against the response URL": "cleanContentForReader(chunk, finalUrl)" in REPOSITORY,
    "readBook direct and multi-chapter results keep HTML fragments": REPOSITORY.count("cleanContentForReader(direct,") >= 2 and "cleanContentForReader(chapterText, chapterFinalUrl)" in REPOSITORY,
    "relative image and anchor paths are resolved using the final response base URL": "Jsoup.parseBodyFragment(trimmed, baseUrl)" in REPOSITORY and 'element.absUrl("src")' in REPOSITORY and 'anchor.absUrl("href")' in REPOSITORY,
    "common lazy image data attributes are promoted when src is absent": all(token in REPOSITORY and token in HTML for token in ["data-src", "data-original", "data-lazy-src", "data-echo", "data-url"]),
    "active content is stripped from remote HTML before it reaches pagination": "iframe,frame,frameset,object,embed,form" in REPOSITORY and "svg,canvas,math,video,audio" in REPOSITORY,
    "legacy flattened chapter cache is invalidated by reader HTML schema suffix": 'repository.ruleSignature(rawJson) + ":reader-html-v2"' in REPOSITORY,
    "readChapter cache read and write use the updated renderer signature": "readCachedContent(source.id, cacheKey, ruleSignature)" in REPOSITORY and "cacheContent(source.id, cacheKey, ruleSignature, text)" in REPOSITORY,
    "reader extraction remains separate from the music QuickJS runtime": "readerRhinoEngine" in REPOSITORY and "QuickJSContext" not in REPOSITORY and "com.whl.quickjs" not in REPOSITORY,
    "this change does not add URL encryption or old-task migration to reader repository": all(
        token not in REPOSITORY for token in ["EncryptedSharedPreferences", "Cipher.getInstance", "encryptDownloadUrl", "migrateEncryptedDownloadTasks"]
    ),
    "Round112 remains in announcement history below Round122/Round121/Round118/117/116/115/114/113": 'ANNOUNCEMENT_ID = "v2_3_round123_localsend_native_core_2026_11_30"' in APP_VERSION and APP_VERSION.index('id = "v2_3_round123_localsend_native_core_2026_11_30"') < APP_VERSION.index('id = "v2_3_round122_cloud_lan_download_integrity_2026_11_30"') < APP_VERSION.index('id = "v2_3_round121_reader_core_chain_2026_11_30"') < APP_VERSION.index('id = "v2_3_round118_about_update_2026_11_22"') and APP_VERSION.index('id = "v2_3_round118_about_update_2026_11_22"') < APP_VERSION.index('id = "v2_3_round117_reader_cross_chapter_login_cookie_rules_2026_11_22"') < APP_VERSION.index('id = "v2_3_round116_reader_selection_source_runtime_2026_11_22"') < APP_VERSION.index('id = "v2_3_round115_reader_continuous_selection_2026_11_21"') < APP_VERSION.index('id = "v2_3_round114_saf_vertical_reader_2026_11_21"') < APP_VERSION.index('id = "v2_3_round113_local_html_epub_2026_11_21"') < APP_VERSION.index('id = "v2_3_round112_reader_html_2026_11_21"') < APP_VERSION.index('id = "v2_3_round111_reader_canvas_2026_11_21"'),
    "Round112 changelog and release notes disclose the incomplete CSS/browser and device scope": "HTML/CSS 正文到分页链路 Round112" in CHANGELOG and "不是完整浏览器排版" in CHANGELOG and "Round112" in RELEASE_NOTES,
    "Gradle mirror URL remains the existing Tencent distribution": "https\\://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip" in GRADLE_WRAPPER,
}

for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + "  " + label)
failed = [label for label, passed in checks.items() if not passed]
print(f"{len(checks) - len(failed)}/{len(checks)} Round112 HTML pagination contract assertions passed")
raise SystemExit(1 if failed else 0)
