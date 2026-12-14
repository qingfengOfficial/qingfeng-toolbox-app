#!/usr/bin/env python3
"""Round94 static regression checks; these do not replace Android compilation/device tests."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
reader = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt").read_text(encoding="utf-8")
models = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderModels.kt").read_text(encoding="utf-8")
page_map = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderPageMap.kt").read_text(encoding="utf-8")
prefs = (ROOT / "app/src/main/java/com/toolbox/allinone/data/reader/ReaderPreferencesRepository.kt").read_text(encoding="utf-8")
repo = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/cloud/CloudDriveRepository.kt").read_text(encoding="utf-8")
screen = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/cloud/CloudDriveScreen.kt").read_text(encoding="utf-8")
routes = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt").read_text(encoding="utf-8")
file_tools = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileToolsScreen.kt").read_text(encoding="utf-8")

checks = {
    "page-turn modes are modeled": all(x in models for x in ("TAP_ZONES", "HORIZONTAL_SWIPE", "VERTICAL_SCROLL")),
    "page-turn preference is persisted and restored": "pageTurnMode =" in prefs and 'putString(key(uri, "pageTurnMode")' in prefs,
    "default page-turn preference is persisted": 'putString("page_turn_mode"' in (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderDefaultPreferencesStore.kt").read_text(encoding="utf-8"),
    "tap zones are conditional on selected mode": "preferences.pageTurnMode == ReaderPageTurnMode.TAP_ZONES" in reader,
    "horizontal swipe is conditional on selected mode": "preferences.pageTurnMode == ReaderPageTurnMode.HORIZONTAL_SWIPE" in reader,
    "horizontal swipe threshold is density-aware": "56.dp.toPx()" in reader and "horizontalSwipeThresholdPx" in reader,
    "vertical scroll remains available in the reading body": ".verticalScroll(scrollState)" in reader,
    "page map work is bounded and catches bad layout data": "maxPages.coerceIn(2, 20_000)" in page_map and ".getOrElse { listOf(0, terminal).distinct().sorted() }" in page_map,
    "page index lookup uses binary search": "while (low <= high)" in page_map and "anchors[mid] <= target + 2" in page_map,
    "progress restore has layout failure fallback": "val safeTop = runCatching" in reader,
    "visible character anchor has fallback": "return runCatching" in reader and "textContent.length * fraction" in reader,
    "cloud drive is separate from LAN share route": "QfRoutes.CLOUD_DRIVE" in routes and "QfRoutes.FILE_SHARE" in routes,
    "legacy cloud-drive route resolves into the unified transfer center": "QfRoutes.CLOUD_DRIVE" in routes and 'composable(QfRoutes.CLOUD_LAN_SHARE) { com.toolbox.allinone.filetools.LocalTransferCenterScreen(navController) }' in routes,
    "file tools expose both modes through one transfer-center entry": 'FileToolAction("局域网传输中心"' in file_tools and "云枢目录共享" not in file_tools,
    "cloud login requires HTTPS": 'require(url.scheme == "https")' in repo,
    "session cookie storage uses Android Keystore AES-GCM": "AndroidKeyStore" in repo and "AES/GCM/NoPadding" in repo,
    "expired session restores to login state": "connected = false" in screen and "repository.session()" in screen,
    "CSRF Origin is sent on writes": 'header("Origin", originHeader())' in repo and 'builder.header("Origin", originHeader())' in repo,
    "upload uses E32 chunked upload endpoint": '"/files/$itemId/uploads"' in repo and '"/uploads/$uploadId/parts/$part"' in repo and '"/uploads/$uploadId/complete"' in repo,
    "upload uses SHA-256 deduplication": '"/uploads/check"' in repo and 'MessageDigest.getInstance("SHA-256")' in repo,
    "upload resumes server-reported received chunks": 'optJSONArray("received")' in repo and "completedParts" in repo,
    "stale local upload marker is checked against remote files": "val stillExists = listFiles().any" in repo,
    "IPv6 Origin authority is bracketed": '"[${url.host}]"' in repo,
    "download uses persistent E30 queue": '"/downloads"' in repo and '"/downloads/$finalJobId/content"' in repo,
    "folder entries can be downloaded as ZIP": 'if (entry.isFolder) "打包下载文件夹"' in screen,
    "download persists range before ACK": "file.fd.sync()" in repo and '"action", "ack"' in repo,
    "download verifies final SHA-256": "hashFile(staged).equals(expectedSha" in repo,
    "download lands in Android Downloads collection": "MediaStore.Downloads.EXTERNAL_CONTENT_URI" in repo,
    "cloud manager has folder creation rename move and deletion": all(x in repo for x in ("createFolder(", "rename(", "move(", "delete(")),
    "cloud manager exposes remote files, upload and download UI": all(x in screen for x in ("listFiles()", "uploadUri(", "downloadToDownloads(", "新建文件夹", "上传文件")),
    "incomplete uploads are displayed as resumable rather than downloadable": "上传未完成 · 重新选择同一文件可续传" in screen and "!entry.hasContent" in repo,
    "cloud item deletion warns that folder delete is recursive": "其内部文件也会一并删除" in screen,
}

for name, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " " + name)
failed = [name for name, passed in checks.items() if not passed]
print(f"{len(checks)-len(failed)}/{len(checks)} Round94 static assertions passed")
raise SystemExit(1 if failed else 0)
