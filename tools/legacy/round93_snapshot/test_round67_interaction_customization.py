from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]

def read(path: str) -> str:
    return (ROOT / path).read_text(encoding="utf-8")

checks = []
def check(label: str, condition: bool):
    checks.append((label, bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + label)

reader = read("app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt")
video = read("app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt")
store = read("app/src/main/java/com/toolbox/allinone/widget/WidgetConfigStore.kt")
config = read("app/src/main/java/com/toolbox/allinone/widget/WidgetConfigActivity.kt")
engine = read("app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt")
preview = read("app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt")

check("reader measures its viewport for screen-sized page turns", "readingViewportHeightPx" in reader and "onSizeChanged { size ->" in reader)
check("reader supports left/right edge tap navigation", "detectTapGestures" in reader and "offset.x <= readingViewportWidthPx * 0.22f" in reader and "offset.x >= readingViewportWidthPx * 0.78f" in reader)
check("reader supports horizontal swipe page turns", "detectHorizontalDragGestures" in reader and "turnReaderPage(forward = horizontalDistance < 0f)" in reader)
check("reader overlaps adjacent screens and animates page movement", "* 0.84f" in reader and "scrollState.animateScrollTo" in reader)
check("reader advances remote chapters and loads more local text at boundaries", "openRemoteChapter(activeRemoteChapterIndex + 1)" in reader and "hasMoreLocalText -> loadMoreLocalText()" in reader)
check("reader keeps center tap for toolbar visibility", "else -> readerChromeVisible = !readerChromeVisible" in reader)

check("fullscreen video supports horizontal timeline gesture", "detectDragGestures" in video and "targetPosition = (startPosition + offsetMs).coerceIn(0L, duration)" in video)
check("fullscreen video maps left vertical gesture to window brightness", "dragStartX < width / 2f" in video and "attributes.screenBrightness = next" in video)
check("fullscreen video maps right vertical gesture to media volume", "audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)" in video)
check("fullscreen gesture overlay shows transient feedback", "visible = gestureHint.isNotBlank()" in video and "LaunchedEffect(gestureHintRevision)" in video)
check("fullscreen exit restores the original window brightness", "attributes.screenBrightness = originalScreenBrightness" in video)
check("subtitle style is persisted per video under a SHA-256 URL digest", 'videoPreferenceKey("subtitle_text_size_sp", entry.url)' in video and 'videoPreferenceKey("subtitle_background_opacity", entry.url)' in video and 'MessageDigest.getInstance("SHA-256")' in video and "putFloat(subtitleTextSizeKey" in video and "putFloat(subtitleBackgroundOpacityKey" in video)
check("subtitle appearance is applied to both fullscreen and portrait PlayerView", video.count("applySubtitleAppearance(this)") >= 2 and video.count("applySubtitleAppearance(it)") >= 2)
check("subtitle style editor is reachable from playback settings", "showSubtitleAppearance = true" in video and 'Text("字幕样式")' in video)

check("widget visible fields are stored per AppWidgetId", 'key("visible_fields", widgetId)' in store and "saveVisibleFields" in store)
check("weather widget offers forecast, stats and daylight visibility controls", '"forecast"' in store and '"daylight"' in store and '"stats"' in store)
check("music widget offers cover, artist, progress and transport visibility controls", '"cover"' in store and '"artist"' in store and '"controls"' in store)
check("widget configuration exposes per-type display field chips", 'Text("显示内容"' in config and "visibleFieldOptions" in config and "FilterChip(" in config)
check("widget preview follows selected visible fields immediately", "visibleFields = visibleFields" in config and "visibleFields: Set<String>? = null" in preview)
check("real widget refresh applies the same visible field rules", "applyVisibleFields(views, WidgetConfigStore.visibleFields" in engine)
check("widget deletion clears stored visible field selections", 'editor.remove(key("visible_fields", id))' in store)

# Parse all widget XML layouts touched by the RemoteViews field visibility selectors.
for name in ("widget_weather.xml", "widget_weather_small.xml", "widget_music.xml", "widget_music_small.xml", "widget_unified.xml", "widget_unified_compact.xml", "widget_unified_small.xml", "widget_unified_wide.xml"):
    path = ROOT / "app/src/main/res/layout" / name
    try:
        ET.parse(path)
        check(f"XML parses: {name}", True)
    except Exception as exc:
        check(f"XML parses: {name} ({exc})", False)

failed = [label for label, ok in checks if not ok]
print(f"\n{len(checks) - len(failed)}/{len(checks)} Round67 assertions passed.")
if failed:
    raise SystemExit(1)
