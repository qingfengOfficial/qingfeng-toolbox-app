#!/usr/bin/env python3
"""Static contract checks for the first Round111 Legado measured-page renderer increment."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RENDERER = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderPaginatedSurface.kt").read_text(encoding="utf-8")
CURL = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderIosCurlPaginatedSurface.kt").read_text(encoding="utf-8")
MODEL = (ROOT / "app/src/main/java/io/legado/app/feature/reader/core/model/ReaderPage.kt").read_text(encoding="utf-8")
ANNOTATIONS = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderAnnotationStore.kt").read_text(encoding="utf-8")
SCREEN = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt").read_text(encoding="utf-8")
APP_VERSION = (ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
CHANGELOG = (ROOT / "CHANGELOG_v2.3.md").read_text(encoding="utf-8")

checks = {
    "image model rendered with Coil painter": "ReaderPageImageElement(image, page.contentLeftPx, page.contentTopPx)" in RENDERER and "rememberAsyncImagePainter(model = element.source)" in RENDERER,
    "inline image preserves measured width and source aspect ratio": "element.inline && imageWidth > 0f && imageHeight > 0f" in RENDERER,
    "measured image bounds are honored": "element.useMeasuredBounds -> rect" in RENDERER,
    "text background image runs are grouped": "buildTextBackgroundImageRuns(page.elements)" in RENDERER and "previous!!.style.backgroundImage == image" in RENDERER,
    "rich text background and border bands are drawn": "drawTextBackgroundBands(native, textElements)" in RENDERER and "borderRadiusPx" in RENDERER,
    "custom underline modes 1 through 7 are handled": all(f"{mode} ->" in RENDERER for mode in range(1, 8)),
    "font path, weight and italic styles are resolved": "resolvePageTypeface(context, style.fontPath, typeface, style.fontFamily)" in RENDERER and "style.fontWeight.coerceIn(1, 1000)" in RENDERER,
    "ruby and emphasis annotations are drawn": "element.rubyText" in RENDERER and "element.emphasisUnderline" in RENDERER,
    "search and selected spans have visual highlights": "page.searchMatches(element)" in RENDERER and "selectionRange != null" in RENDERER,
    "viewport long-press drag selection uses chapter character offsets": "detectDragGesturesAfterLongPress" in SCREEN and "selectionAnchorOffset" in SCREEN and "ReaderSelectionMath.range" in SCREEN,
    "selected content can be copied": "clipboard.setText(AnnotatedString(selectedText))" in RENDERER,
    "header/footer tips and dividers are rendered": "page.decoration.header" in RENDERER and "page.decoration.footer" in RENDERER and "row.dividerColorArgb" in RENDERER,
    "bookmark badge decoration is rendered": "page.decoration.bookmarkBadge" in RENDERER and "drawPath(path, paint)" in RENDERER,
    "reader element variants have explicit rendering paths": all(token in RENDERER for token in ["ReaderElement.Text", "ReaderElement.Image", "ReaderElement.Review", "ReaderElement.Action", "ReaderElement.RoleCast", "ReaderElement.BgmScene", "ReaderElement.Spacer", "ReaderElement.ParagraphMarker", "ReaderElement.Rule"]),
    "page body honors measured content clip": "page.contentLeftPx" in RENDERER and "page.contentRightPx" in RENDERER and "page.contentTopPx" in RENDERER and "page.contentBottomPx" in RENDERER,
    "body image and background layers share the measured viewport clip": RENDERER.count(".clipToBounds()") >= 3 and "run.contentBounds.relativeTo(page.contentLeftPx, page.contentTopPx)" in RENDERER,
    "NinePatch backgrounds use Legado nine-slice geometry": "ReaderNineSliceLayout.cells(" in RENDERER and "image.fit" in RENDERER,
    "background fit covers center, crop, nine-slice and repeat": "1 ->" in RENDERER and "2 ->" in RENDERER and "3 ->" in RENDERER and "Shader.TileMode.REPEAT" in RENDERER,
    "background assets decode as software bitmaps through Coil": "context.imageLoader.execute(request)" in RENDERER and ".allowHardware(false)" in RENDERER and "SuccessResult" in RENDERER,
    "Round111 announcement remains in history below Round122/Round121/Round118 through Round112": 'ANNOUNCEMENT_ID = "v2_3_round123_localsend_native_core_2026_11_30"' in APP_VERSION and APP_VERSION.index('id = "v2_3_round123_localsend_native_core_2026_11_30"') < APP_VERSION.index('id = "v2_3_round122_cloud_lan_download_integrity_2026_11_30"') < APP_VERSION.index('id = "v2_3_round121_reader_core_chain_2026_11_30"') < APP_VERSION.index('id = "v2_3_round118_about_update_2026_11_22"') and APP_VERSION.index('id = "v2_3_round118_about_update_2026_11_22"') < APP_VERSION.index('id = "v2_3_round117_reader_cross_chapter_login_cookie_rules_2026_11_22"') < APP_VERSION.index('id = "v2_3_round116_reader_selection_source_runtime_2026_11_22"') < APP_VERSION.index('id = "v2_3_round115_reader_continuous_selection_2026_11_21"') < APP_VERSION.index('id = "v2_3_round114_saf_vertical_reader_2026_11_21"') < APP_VERSION.index('id = "v2_3_round113_local_html_epub_2026_11_21"') < APP_VERSION.index('id = "v2_3_round112_reader_html_2026_11_21"') < APP_VERSION.index('id = "v2_3_round111_reader_canvas_2026_11_21"') < APP_VERSION.index('id = "v2_3_round110_reader_source_curl_2026_11_21"'),
    "Round111 changelog is updated": (
        "Legado 阅读绘制体系第一轮 Round111" in CHANGELOG
        and "33/33" in CHANGELOG.split("## Legado 阅读绘制体系第一轮 Round111", 1)[1].split("\n## ", 1)[0]
    ),
    "Curl snapshot continues using the measured page renderer": "ReaderPaginatedSurface(" in CURL,
    "reader page model includes decoration and search metadata": "val decoration: ReaderPageDecoration" in MODEL and "val searchStart: Int?" in MODEL,
    "annotations persist locally per book and chapter": "reader_annotations_v1" in ANNOTATIONS and "chapterIndex" in ANNOTATIONS and "SharedPreferences" in ANNOTATIONS,
    "annotation content is stored as readable JSON, not encrypted": "JSONObject()" in ANNOTATIONS and "Cipher" not in ANNOTATIONS and "EncryptedSharedPreferences" not in ANNOTATIONS,
    "selected quote can be saved as a note": "ReaderAnnotationStore.add(" in RENDERER and "quote = selectedText" in RENDERER and "note = annotationDraft" in RENDERER,
    "saved annotations can be listed and removed": "annotationListOpen" in RENDERER and "ReaderAnnotationStore.remove(" in RENDERER,
    "saved note ranges are pre-indexed outside the Curl draw loop": "remember(annotations, textElements, page.id.chapterIndex)" in RENDERER and "element.chapterPosition in annotatedGlyphPositions" in RENDERER,
    "saved note ranges render before text glyphs": RENDERER.index("drawAnnotationHighlight(native, element, element.chapterPosition in annotatedGlyphPositions)") < RENDERER.index("native.drawText(", RENDERER.index("drawAnnotationHighlight(native, element, element.chapterPosition in annotatedGlyphPositions)")),
    "Curl snapshot cache invalidates after annotation changes": "annotationVisualRevision++" in CURL and "revision = page.revision + annotationVisualRevision" in CURL,
    "book URI is passed to both paginated renderer modes": SCREEN.count("annotationBookKey = uri.toString()") >= 2,
    "annotation changes invalidate Curl page snapshots": "onAnnotationChanged = { annotationVisualRevision++ }" in CURL and "revision = page.revision + annotationVisualRevision" in CURL,
    "long-press selection consumption is isolated from Curl and tap zones": "var selectionGestureConsumed = false" in SCREEN and "if ((active.isConsumed || longPressElapsed) && manualDirection == null)" in SCREEN and "!selectionGestureConsumed && !active.isConsumed" in SCREEN and "iosCurlTurn.reset()" in SCREEN,
}

for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + "  " + label)

failed = [label for label, passed in checks.items() if not passed]
print(f"{len(checks) - len(failed)}/{len(checks)} Round111 reader renderer contract assertions passed")
raise SystemExit(1 if failed else 0)
