#!/usr/bin/env python3
"""Static checks for Round v2.6 follow-up: diagnostic log screen enhancements."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCREEN = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/ErrorLogScreen.kt"
VERSION = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
CHANGELOG = ROOT / "CHANGELOG_v2.6.md"

code = SCREEN.read_text()
version = VERSION.read_text()
changelog = CHANGELOG.read_text()

checks = [
    ("diagnostic logs load asynchronously with preview and counters",
     "withContext(Dispatchers.IO) { loadLogEntries(context) }" in code
     and "PREVIEW_MAX_CHARS = 120_000" in code and "val errorCount: Int" in code
     and "val warnCount: Int" in code and "val isCrash: Boolean" in code),
    ("diagnostic logs search filename and preview content",
     'placeholder = { Text("搜索文件名或日志内容") }' in code
     and "entry.name.lowercase(Locale.getDefault()).contains(keyword)" in code
     and "entry.preview.lowercase(Locale.getDefault()).contains(keyword)" in code),
    ("diagnostic logs filter crash error and warning with counts",
     '"崩溃" to entries.count { it.isCrash }' in code
     and '"含错误" to entries.count { it.errorCount > 0 }' in code
     and '"含警告" to entries.count { it.warnCount > 0 }' in code
     and 'LogBadge("崩溃"' in code),
    ("diagnostic log item shows size time and snippet",
     'formatSize(entry.sizeBytes)' in code and 'formatLogTime(entry.modifiedAt)' in code
     and "firstOrNull { it.isNotEmpty() }" in code),
    ("diagnostic logs support confirmed single delete and full clear",
     'title = { Text("删除该日志？") }' in code and "entry.file.delete()" in code
     and "HoldToConfirmButton(" in code and "AppLogger.clear(context)" in code),
    ("copy share export read full logs off main thread with feedback",
     "withContext(Dispatchers.IO) { AppLogger.read(entry.file) }" in code
     and 'notify("已复制全部日志内容")' in code
     and 'notify("诊断日志已导出")' in code
     and 'notify("导出失败：' in code),
    ("filtered empty state clears both filters",
     '"没有匹配的日志"' in code and 'query = ""; filter = "全部"' in code),
    ("announcement records diagnostic log upgrades",
     "诊断日志增强：异步读取与文件名/内容搜索" in version),
    ("changelog records diagnostic log upgrades",
     "诊断日志：异步读取与文件名/内容搜索" in changelog),
]

passed = 0
for name, ok in checks:
    print(("PASS  " if ok else "FAIL  ") + name)
    passed += 1 if ok else 0
print(f"{passed}/{len(checks)} diagnostic-log checks passed")
raise SystemExit(0 if passed == len(checks) else 1)