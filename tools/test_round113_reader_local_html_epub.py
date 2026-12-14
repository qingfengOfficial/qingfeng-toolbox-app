#!/usr/bin/env python3
"""Round113 source-contract and real ZIP-fixture checks for local HTML/EPUB reader paths.

The Python fixture part opens the real EPUB 2/3 archives. Source-contract checks do not
execute Android SAF, Jsoup, Coil, Compose, or a physical device.
"""
from pathlib import Path
import re
import zipfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
READER = ROOT / "app/src/main/java/com/toolbox/allinone/reader"
LOADER = (READER / "ReaderLocalBookLoader.kt").read_text(encoding="utf-8")
HTML = (READER / "ReaderHtmlPagination.kt").read_text(encoding="utf-8")
PAGINATION = (READER / "ReaderLegadoPagination.kt").read_text(encoding="utf-8")
SCREEN = (READER / "ReaderScreen.kt").read_text(encoding="utf-8")
SURFACE = (READER / "ReaderPaginatedSurface.kt").read_text(encoding="utf-8")
CURL = (READER / "ReaderIosCurlPaginatedSurface.kt").read_text(encoding="utf-8")
ANNOTATIONS = (READER / "ReaderAnnotationStore.kt").read_text(encoding="utf-8")
REPOSITORY = (READER / "ReaderBookSourceRepository.kt").read_text(encoding="utf-8")
PATH_RESOLVER = (READER / "ReaderEpubPathResolver.kt").read_text(encoding="utf-8")
APP_VERSION = (ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
CHANGELOG = (ROOT / "CHANGELOG_v2.3.md").read_text(encoding="utf-8")
RELEASE = (ROOT / "docs/release/RELEASE_NOTES_v2.3.md").read_text(encoding="utf-8")
WRAPPER = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text(encoding="utf-8")
FIXTURE_DIR = ROOT / "app/src/test/resources/reader/semantic"

checks = {
    "local HTML and XHTML preserve source markup for fixed-page parsing": "paginationContent = html" in LOADER and "paginationContent = html" in LOADER,
    "local HTML extraction shares the parser's canonical text/placeholder stream": "ReaderHtmlPagination.extractPlainText" in LOADER and "Token.Image -> append('\\uFFFC')" in HTML,
    "local file-scheme HTML receives a bounded sibling asset root": "trustedLocalAssetRoot(uri)" in LOADER and 'uri.scheme.equals("file", true)' in LOADER,
    "local HTML and remote chapters preserve a base URI": "htmlBaseUri = uri.toString()" in LOADER and "htmlBaseUri = toc[storedIndex].url" in SCREEN and "paginationBaseUri = chapter.url" in SCREEN,
    "plain text and HTML use the same measured pagination entry with URI context": "baseUri = baseUri" in PAGINATION and "baseUri = paginationBaseUri" in SCREEN,
    "EPUB archive entries are normalized before capture": "ReaderEpubPathResolver.normalizeArchiveEntry(entry.name)" in LOADER,
    "EPUB path resolver rejects absolute paths, drive paths, NUL, and traversal": all(token in PATH_RESOLVER for token in ["path.startsWith('/')", "^[A-Za-z]:", "\\u0000", 'it == ".."']),
    "EPUB reader bounds entry count and total expanded bytes": all(token in LOADER for token in ["MAX_EPUB_ENTRIES", "MAX_EPUB_TOTAL_BYTES", "MAX_EPUB_ENTRY_BYTES", "MAX_EPUB_IMAGE_BYTES", "MAX_EPUB_CSS_BYTES"]),
    "EPUB reads OPF manifest and spine in reading order": 'Regex("(?is)<itemref\\\\b' in LOADER and "orderedPaths.ifEmpty" in LOADER,
    "EPUB nav document is not indiscriminately appended when a spine exists": "orderedPaths.ifEmpty { fallbackHtmlPaths }" in LOADER,
    "EPUB image resources are materialized under a canonical app-cache root": "reader_epub/$bookKey/assets" in LOADER and "target.path.startsWith(assetRoot.path + File.separator)" in LOADER,
    "EPUB image paths are rewritten to trusted file URIs": "image.attr(\"src\", local.toURI().toString())" in LOADER and "trustedLocalAssetRoot = assetRoot.absolutePath" in LOADER,
    "EPUB linked CSS is resolved relative to each chapter and only local manifest CSS is used": "link[rel][href]" in LOADER and "resolvePackageReference(" in LOADER and "path?.let(stylesheets::get)" in LOADER,
    "EPUB active embedded documents, forms, nav and executable media are removed": "document.select(\"script,noscript,iframe" in LOADER and "nav,svg,canvas,math,video,audio" in LOADER,
    "HTML CSS-hidden elements are omitted from both plain-text extraction and page generation": 'visibility["display"].equals("none", true)' in HTML and 'visibility["visibility"].equals("hidden", true)' in HTML,
    "link targets are measured with text/image elements and opened only after parent tap routing": "element.link" in SURFACE and "readerLinkAt(page" in SURFACE and "readerLinkAt(it, downX, downY)" in SCREEN and "fun handleReaderTap(x: Float, y: Float)" in SCREEN and "readerLinkAt(it, x, localY)" in SCREEN,
    "external link action rejects all schemes except HTTP and HTTPS": 'scheme !in setOf("http", "https")' in SURFACE and "rawUserInfo" in SURFACE,
    "link taps and long-press selection stay in the viewport gesture router": "detectDragGesturesAfterLongPress(" in SCREEN and ".pointerInput(page.id, page.layoutRevision)" not in SURFACE and "detectTapGestures" not in SURFACE,
    "shared selection range is passed through Curl and flat-page surfaces": "sharedSelectionRange = sharedSelectionRange" in CURL and "onSelectionRangeChange = onSelectionRangeChange" in CURL,
    "selection extension merges adjacent page UTF-16 offsets then navigates": "extendSelectionToAdjacentPage" in SCREEN and "minOf(currentRange.first, pageStart)..maxOf(currentRange.last, pageEnd)" in SCREEN,
    "selected text is reconstructed from full chapter text for cross-page ranges": "chapterText.substring(start, endExclusive)" in SURFACE,
    "annotation records can be edited and exported as versioned JSON": "fun update(" in ANNOTATIONS and 'qf-reader-annotations-v1' in ANNOTATIONS and "fun exportJson(" in ANNOTATIONS,
    "annotation list UI exposes edit, delete and export actions": all(token in SURFACE for token in ['Text("编辑")', 'Text("删除")', 'Text("导出")']),
    "head inline CSS is retained by remote chapter sanitization": 'document.select("head style")' in REPOSITORY and '"<style>$headStyles</style>\\n$body"' in REPOSITORY,
    "reader source runtime remains Rhino-only and isolated from music QuickJS": "readerRhinoEngine" in REPOSITORY and "QuickJSContext" not in REPOSITORY and "com.whl.quickjs" not in REPOSITORY,
    "this reader change adds no direct-link encryption or old download migration": all(token not in REPOSITORY + LOADER + ANNOTATIONS for token in ["encryptDownloadUrl", "migrateEncryptedDownloadTasks", "Cipher.getInstance"]),
    "Gradle mirror distribution URL stays unchanged": "mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip" in WRAPPER,
    "Round113 remains in announcement history below Round122, Round121, Round118, Round117, Round116 and Round115": 'ANNOUNCEMENT_ID = "v2_3_round123_localsend_native_core_2026_11_30"' in APP_VERSION and APP_VERSION.index('id = "v2_3_round123_localsend_native_core_2026_11_30"') < APP_VERSION.index('id = "v2_3_round122_cloud_lan_download_integrity_2026_11_30"') < APP_VERSION.index('id = "v2_3_round121_reader_core_chain_2026_11_30"') < APP_VERSION.index('id = "v2_3_round118_about_update_2026_11_22"') and APP_VERSION.index('id = "v2_3_round118_about_update_2026_11_22"') < APP_VERSION.index('id = "v2_3_round117_reader_cross_chapter_login_cookie_rules_2026_11_22"') < APP_VERSION.index('id = "v2_3_round116_reader_selection_source_runtime_2026_11_22"') < APP_VERSION.index('id = "v2_3_round115_reader_continuous_selection_2026_11_21"') < APP_VERSION.index('id = "v2_3_round114_saf_vertical_reader_2026_11_21"') < APP_VERSION.index('id = "v2_3_round113_local_html_epub_2026_11_21"') < APP_VERSION.index('id = "v2_3_round112_reader_html_2026_11_21"'),
    "Round113 scope and compile limitations are disclosed in the changelog and release notes": "Round113" in CHANGELOG and "Round113" in RELEASE and "未生成 APK" in CHANGELOG,
}

for label, passed in checks.items():
    print(("PASS" if passed else "FAIL") + "  " + label)
failed = [label for label, passed in checks.items() if not passed]

# Inspect two real semantic fixtures copied byte-for-byte from the supplied Legado source.
fixture_checks = 0
for epub_name, version in [("epub2.epub", "2.0"), ("epub3.epub", "3.0")]:
    path = FIXTURE_DIR / epub_name
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        container = ET.fromstring(archive.read("META-INF/container.xml"))
        opf_path = container.find(".//{*}rootfile").attrib["full-path"]
        package = ET.fromstring(archive.read(opf_path))
        ns = {"opf": "http://www.idpf.org/2007/opf"}
        manifest = {item.attrib["id"]: item.attrib for item in package.findall(".//opf:manifest/opf:item", ns)}
        spine_ids = [item.attrib["idref"] for item in package.findall(".//opf:spine/opf:itemref", ns)]
        body_path = str(Path(opf_path).parent / manifest[spine_ids[0]]["href"]).replace("\\", "/")
        body = archive.read(body_path).decode("utf-8")
        css_path = str(Path(opf_path).parent / manifest["css"]["href"]).replace("\\", "/")
        css = archive.read(css_path).decode("utf-8")
        fixture_checks += 1
        assert package.attrib["version"] == version
        fixture_checks += 1
        assert manifest[spine_ids[0]]["media-type"] == "application/xhtml+xml"
        fixture_checks += 1
        assert "../Images/p.png" in body and any(name.endswith("Images/p.png") for name in names)
        fixture_checks += 1
        assert "../Styles/book.css" in body and ".hidden { display: none; }" in css
        fixture_checks += 1
        if version == "3.0":
            fixture_checks += 1
            assert any(item.get("properties") == "nav" for item in manifest.values())
            fixture_checks += 1
            assert any(name.endswith("nav.xhtml") for name in names)
        print(f"PASS  real EPUB {version} fixture: spine, linked CSS, relative image" + (", nav metadata" if version == "3.0" else ""))

print(f"{len(checks) - len(failed)}/{len(checks)} Round113 source-contract assertions passed")
print(f"{fixture_checks}/{fixture_checks} real EPUB fixture structure assertions passed")
if failed:
    raise SystemExit(1)
