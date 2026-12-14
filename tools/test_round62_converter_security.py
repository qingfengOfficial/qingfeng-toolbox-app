#!/usr/bin/env python3
"""Round62 regression checks for cancellable media conversion and bounded PDF extraction."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]

def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8")

converter = read("app/src/main/java/com/toolbox/allinone/filetools/FileConverter.kt")
queue = read("app/src/main/java/com/toolbox/allinone/filetools/ConversionQueue.kt")
share = read("app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt")
reader_js = read("app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt")
task_screen = read("app/src/main/java/com/toolbox/allinone/filetools/ConversionTaskScreen.kt")

checks = {
    "media conversion uses FFmpeg async session API with statistics callback": "FFmpegKit.executeAsync(" in converter and "statistics ->" in converter and "FFmpegKit.execute(command)" not in converter,
    "WorkManager cancellation cancels exact FFmpeg session": "FFmpegKit.cancel(session.sessionId)" in converter and "invokeOnCancellation" in converter,
    "media input and output streaming check coroutine cancellation": converter.count("currentCoroutineContext().ensureActive()") >= 3,
    "worker preserves cancellation state separately from failure": 'catch (cancelled: CancellationException)' in queue and '"CANCELLED"' in queue and queue.index('catch (cancelled: CancellationException)') < queue.index('catch (t: Throwable)'),
    "cancelled conversion deletes partial destination and persists terminal state": 'contentResolver.delete(Uri.parse(outputUri), null, null)' in queue and "withContext(NonCancellable)" in queue and '"CANCELLED"' in queue,
    "conversion task screen offers single-task cancellation": 'ConversionQueue.cancel(context, task.id)' in task_screen and 'contentDescription = "取消转换"' in task_screen,
    "clear-history action cancels active conversion work first": 'tasks.filter { it.status == "QUEUED" || it.status == "RUNNING" }' in task_screen and task_screen.index('ConversionQueue.cancel(context, task.id)') < task_screen.index('container.conversionTasks.clear()'),
    "cancelled task receives readable status": '"CANCELLED" -> "已取消"' in task_screen,
    "PDF text extraction rejects known oversized files early": "MAX_PDF_TEXT_INPUT_BYTES" in converter and "if (source.size > MAX_PDF_TEXT_INPUT_BYTES)" in converter,
    "PDF stream with unknown size remains byte bounded": "copied <= MAX_PDF_TEXT_INPUT_BYTES" in converter,
    "PDF page count is checked before text extraction": "pageCount in 1..MAX_PDF_TEXT_PAGES" in converter and converter.index("pageCount in 1..MAX_PDF_TEXT_PAGES") < converter.index("stripper.writeText(document, writer)"),
    "PDFBox scratch storage is capped and moved off heap": "setupTempFileOnly(128L * 1024L * 1024L)" in converter and "setTempDir(tempPdf.parentFile)" in converter,
    "PDF character budget is enforced during glyph parsing": "override fun processTextPosition(text: TextPosition)" in converter and "observedChars > maxChars" in converter,
    "PDF extraction observes coroutine cancellation": "activeJob?.isActive == false" in converter and 'CancellationException("PDF 文本提取已取消")' in converter,
    "reader JS runtime is Rhino-only and not music QuickJS": "RhinoScriptEngine()" in reader_js and "com.whl.quickjs" not in reader_js and "QuickJSContext" not in reader_js,
    "reader JS bridge exposes only bounded Reader ajax": "fun ajax(url: String, options: Any? = null): String? = readerAjax(url, options)" in reader_js and "isAllowedReaderUrl(current)" in reader_js and "MAX_AJAX_RESPONSE_BYTES" in reader_js and "MAX_AJAX_REQUEST_BYTES" in reader_js,
    "reader Rhino evaluation is serialized": "synchronized(executionLock)" in reader_js,
    "LAN screen explains PIN is not transport encryption": "不能代替 TLS" in share and "HTTP 兼容设备" in share and "传输内容未加密" in share,
}

for label, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " - " + label)

# Validate all app XML after source modifications.
xml_files = list((ROOT / "app/src/main").rglob("*.xml"))
for path in xml_files:
    ET.parse(path)
print(f"PASS - {len(xml_files)} Android XML files parse")
print(f"{sum(checks.values())}/{len(checks)} Round62 assertions passed")
if not all(checks.values()):
    raise SystemExit(1)
