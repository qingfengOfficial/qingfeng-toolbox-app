#!/usr/bin/env python3
"""Static regression checks for Round78 performance work (no Android runtime claims)."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
checks = []

def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))

cover = (ROOT / "app/src/main/java/com/toolbox/allinone/media/SongCoverImage.kt").read_text(encoding="utf-8")
file_browser = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt").read_text(encoding="utf-8")
widget_center = (ROOT / "app/src/main/java/com/toolbox/allinone/widget/WidgetCenterScreen.kt").read_text(encoding="utf-8")
music_library = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicLibraryScreen.kt").read_text(encoding="utf-8")
music_history = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicHistoryScreen.kt").read_text(encoding="utf-8")

check("cover network payload has a hard byte ceiling", "MAX_COVER_DOWNLOAD_BYTES = 5 * 1024 * 1024" in cover and "if (total > MAX_COVER_DOWNLOAD_BYTES) return null" in cover)
check("cover decode checks dimensions before bitmap allocation", "MAX_COVER_DECODE_PIXELS" in cover and "inJustDecodeBounds = true" in cover)
check("HTTP responses are checked and connections closed", "connection.responseCode !in 200..299" in cover and "connection.disconnect()" in cover)
check("same-URL cover requests are coalesced", "inFlightRemoteCovers.putIfAbsent" in cover and "existing.get(15, TimeUnit.SECONDS)" in cover)
check("different URL downloads have a concurrency ceiling", "Semaphore(3)" in cover and "coverDownloadSemaphore.acquire()" in cover)
check("memory cache has a byte budget and LRU trimming", "MAX_COVER_MEMORY_BYTES = 24L * 1024L * 1024L" in cover and "iterator.remove()" in cover)
check("disk cache naming avoids String.hashCode collisions", "MessageDigest.getInstance(\"SHA-256\")" in cover)
check("disk cache writes finish before cache file replacement", 'File(dir, "$fileName.tmp")' in cover and "temp.renameTo(out)" in cover)
check("song cover data work stays off the Compose main thread", "withContext(Dispatchers.IO)" in cover and "fetchCover(context, uri, coverUrl)" in cover)
check("small song thumbnails do not each run infinite shimmer", ".shimmer(bitmap == null && size >= 96.dp)" in cover)
check("file browser removed static item size animation", ".animateContentSize()" not in file_browser)
check("file browser rows and grid cells declare stable key and content type", file_browser.count("contentType = { if (it.isDir)") >= 2 and "key = { it.file.uri.toString() }" in file_browser)
check("widget center rows and category chips have stable keys", "row.joinToString(separator = \"|\") { it.id }" in widget_center and "items(categories, key = { it }" in widget_center)
check("music library rows declare stable content type", 'contentType = { "local-song-row" }' in music_library)
check("music history rows declare stable content type", 'contentType = { "music-history-row" }' in music_history)

failed = [name for name, ok in checks if not ok]
for name, ok in checks:
    print(f"{'PASS' if ok else 'FAIL'} | {name}")
print(f"RESULT | {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)
