#!/usr/bin/env python3
"""Round115 source contract for viewport-owned cross-page long-press selection."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
READER = ROOT / "app/src/main/java/com/toolbox/allinone/reader"
SCREEN = (READER / "ReaderScreen.kt").read_text(encoding="utf-8")
SURFACE = (READER / "ReaderPaginatedSurface.kt").read_text(encoding="utf-8")
MATH = (READER / "ReaderSelectionMath.kt").read_text(encoding="utf-8")
CURL = (READER / "ReaderCurlTouchGate.kt").read_text(encoding="utf-8")
APP_VERSION = (ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
CHANGELOG = (ROOT / "CHANGELOG_v2.3.md").read_text(encoding="utf-8")
RELEASE = (ROOT / "docs/release/RELEASE_NOTES_v2.3.md").read_text(encoding="utf-8")
WRAPPER = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text(encoding="utf-8")

checks = {
    "selection gesture is owned by the viewport, not a disposable page item": "detectDragGesturesAfterLongPress(" in SCREEN and "Long-press selection is owned by ReaderScreen" in SURFACE and ".pointerInput(page.id, page.layoutRevision)" not in SURFACE,
    "selection pointer coroutine is not keyed by current paginated page index": "readingViewportWidthPx, readingViewportHeightPx, paginatedPages.size)" in SCREEN,
    "vertical selection resolves the visible lazy-list item and its local page Y": "readerLazyListState.layoutInfo.visibleItemsInfo" in SCREEN and "y - visibleItem.offset" in SCREEN,
    "selection pointer maps overflow into adjacent measured pages": "ReaderSelectionMath.pagePoint(" in SCREEN and "pageHeightPx = readingViewportHeightPx" in SCREEN,
    "selection endpoint preserves UTF-16 multi-unit text clusters": "ReaderSelectionMath.range(anchor, hit.first, hit.second)" in SCREEN,
    "vertical long-press selection auto-scrolls while held at viewport edge": "readerLazyListState.scrollBy(delta)" in SCREEN and "while (isActive && selectionDragActive" in SCREEN,
    "vertical auto-scroll recomputes endpoint while content moves beneath the pointer": "selectionHitAtPoint(selectionPointerX, selectionPointerY)?.let(::applySelectionEndpoint)" in SCREEN,
    "paged selection auto-turns pages and waits for completed destination": "turnReaderPage(forward)" in SCREEN and "snapshotFlow { currentPaginatedPageIndex }.first { it != previousIndex }" in SCREEN,
    "paged auto-turn extends selection to new page boundary": "setSelectionToPageEdge(forward)" in SCREEN,
    "curl receives consumed long-press stream as selection takeover": "if ((active.isConsumed || longPressElapsed) && manualDirection == null)" in SCREEN and "selectionGestureCancelledCurl" in SCREEN,
    "selection is cancelled and edge loop stops on pointer end": "selectionDragActive = false" in SCREEN and "selectionEdgeDirection = 0" in SCREEN,
    "selection state clears on book reload": "selectionAnchorOffset = -1" in SCREEN and "selectionDragActive = false" in SCREEN,
    "manual adjacent-page selection controls remain available": 'Text("前一页")' in SURFACE and 'Text("后一页")' in SURFACE,
    "selection math validates page geometry and NaN input": "!yInPage.isFinite()" in MATH and "pageCount <= 0" in MATH,
    "edge velocity is bounded by one page per frame": "frameMillis.coerceIn(8L, 40L)" in MATH,
    "Curl diagonal recognition remains protected": "kotlin.math.abs(deltaX) > kotlin.math.abs(deltaY)" in CURL,
    "reading Rhino and music QuickJS remain separate": "readerRhinoEngine" in (READER / "ReaderBookSourceRepository.kt").read_text(encoding="utf-8"),
    "no download URL encryption or legacy task migration added": all(term not in SCREEN + SURFACE + MATH for term in ["encryptDownloadUrl", "migrateEncryptedDownloadTasks", "Cipher.getInstance"]),
    "Gradle distribution mirror remains unchanged": "mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip" in WRAPPER,
    "Round123 is the newest announcement while historical Round122, Round121 and Round117 remain documented": APP_VERSION.index('id = "v2_3_round123_localsend_native_core_2026_11_30"') < APP_VERSION.index('id = "v2_3_round122_cloud_lan_download_integrity_2026_11_30"') < APP_VERSION.index('id = "v2_3_round121_reader_core_chain_2026_11_30"') < APP_VERSION.index('id = "v2_3_round118_about_update_2026_11_22"') < APP_VERSION.index('id = "v2_3_round117_reader_cross_chapter_login_cookie_rules_2026_11_22"') < APP_VERSION.index('id = "v2_3_round116_reader_selection_source_runtime_2026_11_22"') < APP_VERSION.index('id = "v2_3_round115_reader_continuous_selection_2026_11_21"') and "Round121" in CHANGELOG and "Round121" in RELEASE and "Round117" in CHANGELOG and "Round117" in RELEASE,
}

failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"{len(checks) - len(failed)}/{len(checks)} Round115 source-contract assertions passed")
if failed:
    raise SystemExit(1)
