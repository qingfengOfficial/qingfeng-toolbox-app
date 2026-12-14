#!/usr/bin/env python3
"""Round133 source-contract checks for progressive video offline downloads."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
helper = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoDownload.kt").read_text(encoding="utf-8")
screen = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt").read_text(encoding="utf-8")
checks: list[tuple[str, bool]] = []


def check(label: str, condition: bool) -> None:
    checks.append((label, bool(condition)))
    print(f"{'PASS' if condition else 'FAIL'}  {label}")


check("offline download uses Android system DownloadManager", "DownloadManager.Request(uri)" in helper and "manager.enqueue(request)" in helper)
check("download destination is Movies/Qingfeng cinema folder", 'Environment.DIRECTORY_MOVIES' in helper and '"清风影厅/$fileName"' in helper)
check("system completion notification is enabled", "VISIBILITY_VISIBLE_NOTIFY_COMPLETED" in helper)
check("metered networks are allowed while roaming is disabled", "setAllowedOverMetered(true)" in helper and "setAllowedOverRoaming(false)" in helper)
check("local media is rejected", 'require(!entry.local)' in helper)
check("URL must pass the existing HTTP safety policy", "require(isHttpUrl(rawUrl))" in helper)
check("HLS and DASH manifests are rejected", 'setOf("m3u8", "m3u", "mpd", "ism", "isml")' in helper and "extension !in manifestExtensions" in helper)
check("only enumerated progressive video extensions are accepted", all(ext in helper for ext in ("mp4", "m4v", "mkv", "mov", "webm", "avi", "ts", "3gp", "mpeg", "mpg")) and "extension in progressiveVideoExtensions" in helper)
check("download headers have a 32-entry limit", "json.length() <= 32" in helper)
check("download headers validate names and reject transport-controlled fields", "[A-Za-z0-9-]{1,80}" in helper and "restrictedDownloadHeaders" in helper)
check("download headers reject line breaks and oversized values", "value.length <= 4096" in helper and "it == '\\r' || it == '\\n'" in helper)
check("download file name strips path and control characters", "buildVideoDownloadFileName" in helper and 'Regex("[\\\\u0000-\\\\u001F' in helper)
check("player page exposes download only for non-local entries", "if (!entry.local)" in screen and 'Text("下载到本机")' in screen)
check("screen enqueues outside the main thread and reports DownloadManager id", "withContext(Dispatchers.IO)" in screen and "enqueueVideoDownload(" in screen and "receipt.downloadId" in screen)
check("existing source credentials remain origin scoped", "sameVideoOrigin(source.endpoint, entry.url)" in screen and "sameVideoOrigin(server.baseUrl, entry.url)" in screen)
check("reader and music runtime files are not referenced by the download helper", "Reader" not in helper and "QuickJS" not in helper and "LxJsEngine" not in helper)

failures = [label for label, passed in checks if not passed]
print(f"\n{len(checks) - len(failures)}/{len(checks)} Round133 video offline-download assertions passed.")
if failures:
    print("Failed checks:", "; ".join(failures))
    sys.exit(1)
