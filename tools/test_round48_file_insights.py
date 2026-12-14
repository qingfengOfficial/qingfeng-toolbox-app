#!/usr/bin/env python3
"""Offline static checks for Round48 file analysis limits and cancellation."""
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
s = (ROOT / "app/src/main/java/com/toolbox/allinone/filetools/FileInsightsScreen.kt").read_text(encoding="utf-8")
checks = [
    ("file traversal has a fixed maximum file count", "MAX_SCANNED_FILES = 5_000" in s and "output.size >= MAX_SCANNED_FILES" in s),
    ("per-file hashing limit is explicit", "MAX_HASHED_FILE_BYTES = 128L * 1024 * 1024" in s),
    ("aggregate hashing budget is explicit", "MAX_TOTAL_HASH_BYTES = 512L * 1024 * 1024" in s),
    ("hash budget skips candidates without hiding them from total file statistics", "skippedHashFiles++" in s and "totalBytes = output.sumOf" in s),
    ("scan and hash loops check coroutine cancellation", s.count("currentCoroutineContext().ensureActive()") >= 3),
    ("cancellation is rethrown rather than treated as an unreadable file", "catch (cancelled: CancellationException)" in s and "throw cancelled" in s),
    ("UI exposes a cancel action during scan", 'Icon(Icons.Default.Close, "取消扫描")' in s and "scanJob?.cancel()" in s),
    ("scan generation prevents an old cancelled job from clearing a new scan state", "generation == scanGeneration" in s),
    ("summary discloses incomplete duplicate checks when hash budget is reached", "未参与重复校验" in s and "重复校验说明" in s),
    ("scanner remains SAF-scoped and does not delete or upload user files", "DocumentFile.fromTreeUri(context, treeUri)" in s and "不会上传文件内容" in s and "delete()" not in s),
]
for name, passed in checks:
    print(("PASS" if passed else "FAIL") + "  " + name)
print(f"{sum(ok for _, ok in checks)}/{len(checks)} Round48 static assertions passed")
if not all(ok for _, ok in checks):
    raise SystemExit(1)
