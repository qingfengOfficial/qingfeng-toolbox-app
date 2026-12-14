#!/usr/bin/env python3
"""Round131 static contracts for bounded SAF directory sizing and ZIP creation."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
tools = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileBrowserTools.kt").read_text(encoding="utf-8")
screen = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt").read_text(encoding="utf-8")
checks = {
    "directory size traversal has an explicit entry budget": "MAX_PROPERTY_ENTRIES = 10_000" in tools and "visitedEntries <= MAX_PROPERTY_ENTRIES" in tools,
    "directory size traversal has an explicit depth budget": "MAX_PROPERTY_DEPTH = 128" in tools and "depth <= MAX_PROPERTY_DEPTH" in tools,
    "directory size traversal has an explicit aggregate byte budget": "MAX_PROPERTY_BYTES = 2L * 1024L * 1024L * 1024L" in tools and "MAX_PROPERTY_BYTES - total" in tools,
    "directory size traversal checks coroutine cancellation": "suspend fun walk(current: DocumentFile, depth: Int)" in tools and "currentCoroutineContext().ensureActive()" in tools,
    "directory size traversal guards repeated SAF directory identities": "visitedDirectories.add(identity)" in tools,
    "ZIP creation has entry, depth and byte budgets": all(x in tools for x in ("MAX_COMPRESS_ENTRIES = 10_000", "MAX_COMPRESS_DEPTH = 128", "MAX_COMPRESS_BYTES = 2L * 1024L * 1024L * 1024L")),
    "ZIP creation checks both declared and actual streamed bytes": "reportedSize <= MAX_COMPRESS_BYTES - totalSourceBytes" in tools and "actual reads of the compression source" not in tools and "实际读取的压缩源数据超过 2 GB 上限" in tools,
    "ZIP creation guards repeated SAF directory identities": "visitedDirectories.add(identity)" in tools,
    "ZIP creation retains cancellation checks": "addEntry(file: DocumentFile, entryPath: String, depth: Int)" in tools and "currentCoroutineContext().ensureActive()" in tools,
    "ZIP creation retains temporary archive cleanup": "tempZip?.delete()" in tools,
    "property UI surfaces traversal-limit failures instead of losing busy state": "属性统计未完成：" in screen and "finally {\n            busy = false\n        }" in screen,
    "property UI rethrows coroutine cancellation": "catch (cancelled: kotlinx.coroutines.CancellationException)" in screen and "throw cancelled" in screen,
    "ZIP extraction traversal and decompression limits remain intact": all(x in tools for x in ("MAX_ZIP_ENTRIES = 10_000", "MAX_ZIP_ENTRY_BYTES = 512L * 1024L * 1024L", "MAX_ZIP_TOTAL_BYTES = 2L * 1024L * 1024L * 1024L", "safeZipEntryPath")),
}
failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + ": " + name)
print(f"\nRound131 file-browser safety: {len(checks)-len(failed)}/{len(checks)} PASS")
if failed:
    raise SystemExit(1)
