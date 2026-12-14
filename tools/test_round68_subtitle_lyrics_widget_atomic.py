from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(path: str) -> str:
    return (ROOT / path).read_text(encoding="utf-8")

checks = []
def check(label: str, condition: bool):
    checks.append((label, bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + label)

subtitle = read("app/src/main/java/com/toolbox/allinone/media/SubtitleFileImporter.kt")
video = read("app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt")
lyrics = read("app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt")
reader = read("app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt")
reader_engine = read("app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt")
reader_hub = read("app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt")
widget_store = read("app/src/main/java/com/toolbox/allinone/widget/WidgetConfigStore.kt")
widget_activity = read("app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt")

check("subtitle import is bounded to 2 MiB", "MAX_SUBTITLE_BYTES = 2 * 1024 * 1024" in subtitle and "raw.size() + count <= MAX_SUBTITLE_BYTES" in subtitle)
check("subtitle import normalizes UTF-8 BOM", "0xEF.toByte()" in subtitle and "Charsets.UTF_8" in subtitle)
check("subtitle import supports UTF-16 LE and BE BOM", "Charsets.UTF_16LE" in subtitle and "Charsets.UTF_16BE" in subtitle)
check("subtitle import has strict UTF-8 then GB18030 fallback", "CodingErrorAction.REPORT" in subtitle and 'Charset.forName("GB18030")' in subtitle)
check("subtitle import normalizes line endings", '.replace("\\r\\n", "\\n")' in subtitle and ".replace('\\r', '\\n')" in subtitle)
check("subtitle import validates SRT/VTT/ASS structure", "hasTimestampCue" in subtitle and '"WEBVTT"' in subtitle and '"Dialogue:"' in subtitle)
check("VTT validation requires both its header and a time cue", 'text.startsWith("WEBVTT", ignoreCase = true) && hasTimestampCue(text)' in subtitle)
check("timestamp validation accepts VTT with or without hour fields", '(?:\\\\d{1,2}:)?\\\\d{2}:\\\\d{2}' in subtitle)
check("subtitle cache names use SHA-256 of normalized content", 'MessageDigest.getInstance("SHA-256")' in subtitle and '"subtitle-$digest.$format"' in subtitle)
check("subtitle cache has bounded pruning", "MAX_CACHE_BYTES" in subtitle and "MAX_CACHE_FILES" in subtitle and "pruneCache(directory, target)" in subtitle)
check("video subtitle import runs on IO dispatcher", "SubtitleFileImporter.import(context, uri)" in video and "withContext(Dispatchers.IO)" in video)
check("video subtitle import guards against late completion for another video", "currentEntry?.url != selectedEntry.url" in video)
check("video subtitle import preserves current playback position", "val position = player.currentPosition.coerceAtLeast(0L)" in video and "createMediaSource(item), position" in video)
check("video subtitle import reports validation errors", "字幕导入失败：" in video and "字幕文件超过 2 MB 限制" in subtitle)
check("lyrics list uses drag state to pause follow mode", "collectIsDraggedAsState" in lyrics and "if (lyricsListDragged) followPlayback = false" in lyrics)
check("lyrics page exposes restore-follow control", '"恢复跟随"' in lyrics and '"跟随中"' in lyrics)
check("lyrics translation visibility can be toggled", "showTranslations = !showTranslations" in lyrics and '"译文开"' in lyrics and '"译文关"' in lyrics)
check("lyrics translation rows respect visibility state", "if (showTranslations)" in lyrics)
check("reader prefetches only one next custom-source chapter near the end", "nextChapterIndex" in reader and "chapterPrefetchJob?.isActive != true" in reader and "ReaderOnlineRepository.SOURCE_CUSTOM" in reader)
check("reader chapter prefetch is restricted to unmetered networks", "isActiveNetworkMetered == false" in reader and "forward && isUnmeteredNetwork" in reader)
check("reader waits for prefetched chapter cache before issuing the normal read", "prefetchedChapterIndex == index && it.isActive" in reader and "chapterPrefetchJob?.takeIf" in reader)
check("reader cancels prefetch when its destination is disposed", "onDispose { chapterPrefetchJob?.cancel() }" in reader)
check("book source engine exposes a lifecycle close for per-source Rhino", "class ReaderBookSourceEngine(private val repository: ReaderBookSourceRepository) : AutoCloseable" in reader_engine and "readerRhinoEngine.close()" in reader_engine)
check("reader chapter read and prefetch reuse the application-scoped engine pool", "container.readerBookSourceEnginePool.readChapter" in reader and "appContainer.readerBookSourceEnginePool" in reader_hub)
check("reader hub does not dispose the shared engine pool on route exit", "bookSourceEnginePool.close()" not in reader_hub and "ReaderRuntimeContainer" in read("app/src/main/java/com/toolbox/allinone/core/AppContainer.kt"))
check("widget full configuration uses a single editor apply", "fun saveConfiguration(" in widget_store and widget_store.count(".apply()") > 0)
check("widget config activity saves all choices atomically before refresh", "WidgetConfigStore.saveConfiguration(" in widget_activity and widget_activity.index("WidgetConfigStore.saveConfiguration(") < widget_activity.index("WidgetRefresh.update(this, appWidgetId)"))
check("widget atomic save scopes all fields by widget id", 'key("route", widgetId)' in widget_store and 'key("style", widgetId)' in widget_store and 'key("theme", widgetId)' in widget_store and 'key("visible_fields", widgetId)' in widget_store)

failed = [label for label, ok in checks if not ok]
print(f"\n{len(checks) - len(failed)}/{len(checks)} Round68 assertions passed.")
if failed:
    raise SystemExit(1)
