#!/usr/bin/env python3
"""Round60 regression checks for independent home entries, forced dual panes and conversion safety."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
def read(rel):
    return (ROOT / rel).read_text(encoding="utf-8")

home = read("app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt")
browser = read("app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt")
converter = read("app/src/main/java/com/toolbox/allinone/filetools/FileConverter.kt")
device = read("app/src/main/java/com/toolbox/allinone/ui/screens/DeviceScreen.kt")
queue = read("app/src/main/java/com/toolbox/allinone/filetools/ConversionQueue.kt")
batch = read("app/src/main/java/com/toolbox/allinone/filetools/BatchTaskModels.kt")

checks = {
    "home restores independent shortcut card section": 'QfSectionHeader("常用功能"' in home and "NativeShortcutCard(shortcut" in home,
    "home does not restore Round58 combined common-entry rail": 'title = "常用入口"' not in home,
    "file manager has no single/dual toggle state": "useDualPane" not in browser,
    "file manager always composes left and right panes": "paneId = PaneId.LEFT" in browser and "paneId = PaneId.RIGHT" in browser,
    "left/right directories are independent pane state": "var left by remember(initialRoot)" in browser and "var right by remember(initialRoot)" in browser,
    "copy/move streams cooperatively check cancellation": "private suspend fun copyInto" in browser and "currentCoroutineContext().ensureActive()" in browser,
    "copy/move prevents recursive self-copy": "isSameOrDescendant" in browser and "DocumentsContract.getDocumentId" in browser,
    "copy/move has recursion, entry and byte budgets": "MAX_COPY_DEPTH" in browser and "MAX_COPY_ENTRIES" in browser and "MAX_COPY_BYTES" in browser and "sourceIdentity(source)" in browser,
    "copy failure rolls back created destination tree": "createdTargets.asReversed().forEach { deleteTree(it) }" in browser and "private fun deleteTree" in browser,
    "move reports source deletion failures honestly": "failedDeletes = sources.size - deleted" in browser and "原件删除失败" in browser,
    "SAF-only users can choose a folder without all-files permission": "onPickFolder = { chooseRoot.launch(null) }" in browser and "仅选择一个文件夹" in browser,
    "SAF mode hides absolute-path quick navigation": "showSystemQuickNav = allFilesGranted" in browser,
    "large directories render incrementally in 200-entry chunks": "take(displayLimit + 1)" in browser and "displayLimit += 200" in browser and "每次 200 项" in browser,
    "text input has a bounded byte size": "MAX_TEXT_INPUT_BYTES" in converter and "文本文件超过" in converter,
    "image decode uses sampling and a pixel budget": "decodeScaledBitmap" in converter and "MAX_BITMAP_PIXELS" in converter,
    "PDF raster export caps pages and output size": "MAX_PDF_PAGES_TO_IMAGE" in converter and "LimitedOutputStream(out, 512L" in converter,
    "CSV parser supports records spanning multiple lines": "parseCsvRecords" in converter and "quoted) ->" not in converter,
    "JSON conversion accepts object and array roots": "is org.json.JSONObject" in converter and "is org.json.JSONArray" in converter,
    "PDF text truncation is surfaced rather than silent": "文本内容超过 PDF 转换上限" in converter,
    "failed conversion removes partial output": "contentResolver.delete(Uri.parse(outputUri), null, null)" in queue,
    "failed batch WebP conversion removes partial output": "target.delete()" in batch and 'FileConverter.convert(resolver, descriptor, \"webp\"' in batch,
    "device core value is labeled as available processor cores": "CPU可用核心数" in device and "CPU核心数" not in device,
}

xml_files = list((ROOT / "app/src/main").rglob("*.xml"))
for file in xml_files:
    ET.parse(file)
checks["all Android XML resources parse"] = True

for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " - " + name)
failed = [name for name, ok in checks.items() if not ok]
print(f"{len(checks) - len(failed)}/{len(checks)} Round60 assertions passed; {len(xml_files)} XML files parsed")
if failed:
    raise SystemExit(1)
