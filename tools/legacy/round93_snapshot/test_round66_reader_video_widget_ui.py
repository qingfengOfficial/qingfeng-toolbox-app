from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]

def read(rel):
    return (ROOT / rel).read_text(encoding="utf-8")

reader = read("app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt")
reader_hub = read("app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt")
video = read("app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt")
center = read("app/src/main/java/com/toolbox/allinone/widget/WidgetCenterScreen.kt")
preview = read("app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt")
engine = read("app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt")

checks = {
    "reader table of contents supports chapter title search": "placeholder = { Text(\"搜索章节名称\") }" in reader and "item.title.contains(query.trim(), ignoreCase = true)" in reader,
    "reader TOC identifies the chapter nearest current reading offset": "currentItemPosition" in reader and "lastOrNull { it.position <= position }" in reader,
    "reader TOC preserves original numbering after filtering": "indexedItem.first + 1" in reader and "items.indexOf(item)" not in reader,
    "custom book-source TOC also supports chapter search": "var chapterQuery by remember(book.id)" in reader_hub and "visibleChapters" in reader_hub and "chapter.title.contains(chapterQuery.trim(), ignoreCase = true)" in reader_hub,
    "custom source shelf highlights last-read chapter": "上次阅读位置" in reader_hub and "isResumeChapter" in reader_hub,
    "fullscreen player disables duplicate Media3 controls": "useController = false" in video,
    "fullscreen player has motion-aware auto-hide controls": "delay(4_500L)" in video and "fullscreenControlsVisible" in video and "LocalMotionEnabled.current" in video,
    "fullscreen controls seek actual player timeline": "scrubProgress" in video and "player.seekTo((duration * progress).toLong()" in video,
    "fullscreen player exposes play pause and queue navigation": "contentDescription = \"上一条\"" in video and "contentDescription = \"下一条\"" in video and "Icons.Default.Pause" in video,
    "fullscreen controller is revealed again whenever fullscreen is entered": "LaunchedEffect(isFullscreen)" in video and "if (isFullscreen) revealFullscreenControls()" in video,
    "widget preview now shares canonical size mapping": "WidgetPreviewRenderer.effectiveDimensions(selected.id, selectedSize.id)" in center and "fun effectiveDimensions(widgetType: String, sizeId: String)" in preview,
    "Glance pilot preview retains its declared minimum height": 'type == "glance_pilot"' in preview and "type == \"glance_pilot\" || \"glance\" in type -> 100" in preview,
    "weather and music size-specific layout mapping remains intact": "weatherLayoutForDimensions(widthDp, heightDp)" in preview and "musicLayoutForDimensions(widthDp, heightDp)" in preview and "fun musicLayoutForDimensions" in engine,
    "feature modules keep independent reader and cinema palettes": "readerColorScheme(isDark)" in reader_hub and "videoColorScheme(cinemaDark)" in video,
}

for label, ok in checks.items():
    print(f"{'PASS' if ok else 'FAIL'} | {label}")

xml_files = [
    "app/src/main/res/layout/widget_music.xml",
    "app/src/main/res/layout/widget_music_small.xml",
    "app/src/main/res/layout/widget_weather.xml",
    "app/src/main/res/layout/widget_weather_small.xml",
]
for rel in xml_files:
    try:
        ET.parse(ROOT / rel)
        print(f"PASS | XML parses: {rel}")
    except ET.ParseError as exc:
        checks[f"XML parses: {rel}"] = False
        print(f"FAIL | XML parses: {rel} | {exc}")

if not all(checks.values()):
    raise SystemExit(1)
print(f"\n{sum(checks.values()) + len(xml_files)}/{len(checks) + len(xml_files)} Round66 focused UI assertions passed.")
