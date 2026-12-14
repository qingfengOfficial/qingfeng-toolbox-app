#!/usr/bin/env python3
"""Round114 SAF asset-folder, EPUB anchors and measured-page vertical reader checks."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
READER = ROOT / "app/src/main/java/com/toolbox/allinone/reader"
SCREEN = (READER / "ReaderScreen.kt").read_text(encoding="utf-8")
SAF = (READER / "ReaderSafAssetResolver.kt").read_text(encoding="utf-8")
SAF_PATH = (READER / "ReaderSafAssetPath.kt").read_text(encoding="utf-8")
LOADER = (READER / "ReaderLocalBookLoader.kt").read_text(encoding="utf-8")
EPUB_PATH = (READER / "ReaderEpubPathResolver.kt").read_text(encoding="utf-8")
MODELS = (READER / "ReaderModels.kt").read_text(encoding="utf-8")
PREFS = (ROOT / "app/src/main/java/com/toolbox/allinone/data/reader/ReaderPreferencesRepository.kt").read_text(encoding="utf-8")
APP_VERSION = (ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
CHANGELOG = (ROOT / "CHANGELOG_v2.3.md").read_text(encoding="utf-8")
RELEASE = (ROOT / "docs/release/RELEASE_NOTES_v2.3.md").read_text(encoding="utf-8")
WRAPPER = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text(encoding="utf-8")

checks = {
    "SAF uses the user-selected document tree and same content provider": "DocumentFile.fromTreeUri" in SAF and "sourceUri.authority" in SAF and "DocumentsContract.getTreeDocumentId" in SAF,
    "SAF document must be a descendant of the granted root": "ReaderSafAssetPath.isWithinTree(rootId, sourceId)" in SAF and "source.startsWith(\"$root/\")" in SAF_PATH,
    "SAF image references are normalized and traversal-safe": "ReaderSafAssetPath.resolveRelativePath" in SAF and "segment.contains(':')" in SAF_PATH and '".." -> if' in SAF_PATH,
    "SAF image copying is bounded and uses app-private cache": all(x in SAF for x in ["MAX_IMAGES", "MAX_IMAGE_BYTES", "MAX_TOTAL_BYTES", "reader_saf_assets/", "FileOutputStream"]),
    "SAF folder grant is persisted per book and passed to loader": "assetTreeUri: String?" in MODELS and 'key(uri, "assetTreeUri")' in PREFS and "loadedPreferences.assetTreeUri" in SCREEN,
    "SAF user grants persistable read access and offers detach/relink": "takePersistableUriPermission" in SCREEN and "persistedUriPermissions" in SCREEN and "取消关联" in SCREEN,
    "Replacing a SAF tree releases the previous persisted grant": "val oldTreeUri = preferences.assetTreeUri" in SCREEN and "releasePersistableUriPermission" in SCREEN and "oldTreeUri != treeUri.toString()" in SCREEN,
    "EPUB internal fragment links use private reader scheme": "qfreader://anchor/" in EPUB_PATH and "decodeInternalAnchorUri" in SCREEN,
    "EPUB spine anchors map to measured chapter offsets": "internalLinkOffsets = internalLinks" in LOADER and "anchorKey(chapterPath, fragment)" in LOADER,
    "EPUB fragment decoding preserves literal plus signs": 'it.replace("+", "%2B")' in LOADER,
    "Vertical mode measures content and draws HTML/images via LazyColumn": "itemsIndexed(" in SCREEN and "ReaderPaginatedSurface(" in SCREEN and "rememberLazyListState()" in SCREEN,
    "Vertical page layout keeps actual images/styles instead of flattening to Text": "ReaderPaginatedSurface(" in SCREEN and "page = page" in SCREEN and "chapterText = textContent" in SCREEN,
    "Vertical progress and bookmarks use LazyList position": "firstVisibleItemScrollOffset" in SCREEN and "saveScroll(scrollPosition)" in SCREEN and "measuredPageCharacterOffsetAtY" in SCREEN,
    "Vertical progress resolves character offsets within a partially visible measured page": "measuredPageCharacterOffsetAtY(page, readerLazyListState.firstVisibleItemScrollOffset.toFloat())" in SCREEN and "yPx <= it.second" in SCREEN,
    "Vertical page navigation handles chapter/stream boundaries": "hasMoreLocalText -> loadMoreLocalText()" in SCREEN and "openRemoteChapter(activeRemoteChapterIndex + 1)" in SCREEN,
    "Vertical link taps resolve the visible page and local page coordinates": "readerLazyListState.layoutInfo.visibleItemsInfo" in SCREEN and "y - (item?.offset ?: 0)" in SCREEN,
    "Vertical navigation restores by text anchor": "readerLazyListState.scrollToItem(targetPage)" in SCREEN and "readerLazyListState.animateScrollToItem(verticalPageTarget)" in SCREEN,
    "Settings expose only one SAF directory section": SCREEN.count('Text("本地 HTML 图片目录"') == 1,
    "Reader runtime remains Rhino-only and music remains isolated": "readerRhinoEngine" in (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt").read_text(encoding="utf-8"),
    "No direct-link encryption or legacy download migration was introduced": all(x not in SAF + SAF_PATH + LOADER + SCREEN for x in ["encryptDownloadUrl", "migrateEncryptedDownloadTasks", "Cipher.getInstance"]),
    "Gradle mirror remains untouched": "mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip" in WRAPPER,
    "Round114 remains in announcement history below Round122/Round121/Round118/Round117/Round116/Round115 and above Round113": 'ANNOUNCEMENT_ID = "v2_3_round123_localsend_native_core_2026_11_30"' in APP_VERSION and APP_VERSION.index('id = "v2_3_round123_localsend_native_core_2026_11_30"') < APP_VERSION.index('id = "v2_3_round122_cloud_lan_download_integrity_2026_11_30"') < APP_VERSION.index('id = "v2_3_round121_reader_core_chain_2026_11_30"') < APP_VERSION.index('id = "v2_3_round118_about_update_2026_11_22"') and APP_VERSION.index('id = "v2_3_round118_about_update_2026_11_22"') < APP_VERSION.index('id = "v2_3_round117_reader_cross_chapter_login_cookie_rules_2026_11_22"') < APP_VERSION.index('id = "v2_3_round116_reader_selection_source_runtime_2026_11_22"') < APP_VERSION.index('id = "v2_3_round115_reader_continuous_selection_2026_11_21"') < APP_VERSION.index('id = "v2_3_round114_saf_vertical_reader_2026_11_21"') < APP_VERSION.index('id = "v2_3_round113_local_html_epub_2026_11_21"'),
    "Round114 limitations and compile boundary appear in release documentation": "Round114" in CHANGELOG and "Round114" in RELEASE and "未生成 APK" in CHANGELOG and "Round112" in RELEASE,
    "Historical Round113 announcement uses escaped Kotlin line breaks": r'SAF content:// 单文件没有被擅自扩大文件授权，其相对兄弟图片资源仍需后续通过授权树 URI 专门接入。\n\n" +' in APP_VERSION,
}

failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + name)
print(f"{len(checks) - len(failed)}/{len(checks)} Round114 source-contract assertions passed")
if failed:
    raise SystemExit(1)
