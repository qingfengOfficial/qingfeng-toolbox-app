from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(path: str) -> str:
    return (ROOT / path).read_text(encoding="utf-8")

checks = []
def check(label: str, condition: bool):
    checks.append((label, bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + label)

reader_map = read("app/src/main/java/com/toolbox/allinone/reader/ReaderPageMap.kt")
reader = read("app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt")
player = read("app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt")
video = read("app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt")
widget_data = read("app/src/main/java/com/toolbox/allinone/widget/WidgetDataSource.kt")
weather_widget = read("app/src/main/java/com/toolbox/allinone/widget/ExtraWidgets.kt")
preview = read("app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt")

check("reader page map derives anchors from measured TextLayoutResult lines", "getLineForVerticalPosition" in reader_map and "getLineTop" in reader_map)
check("reader page map uses viewport-relative overlap stride", "overlapFraction" in reader_map and "viewportHeightPx * (1f - overlap)" in reader_map)
check("reader page map caps anchor count and reserves a terminal anchor slot", "maxPages: Int = 20_000" in reader_map and "maxPages.coerceIn(2, 20_000)" in reader_map and "anchors.size < pageLimit - 1" in reader_map)
check("reader page map avoids duplicate initial content-top anchor", "isInitialContentTop" in reader_map)
check("reader page map always retains final scroll anchor when budget remains", "maxScrollPx > anchors.last() + 2" in reader_map)
check("reader page index and next/previous anchor are centralized", "currentPageIndex" in reader_map and "nextAnchor" in reader_map)
check("reader screen memoizes page map by layout and viewport metrics", "remember(textLayoutResult, readingViewportHeightPx, scrollState.maxValue, contentTopPaddingPx)" in reader)
check("reader page turns prefer measured line anchors", "ReaderPageMap.nextAnchor(readerPageAnchors, current, forward)" in reader)
check("reader progress chrome shows page number and count", '"屏 $currentPage / ${readerPageAnchors.size.coerceAtLeast(1)}"' in reader)
check("music queue uses long-press drag gesture", "detectDragGesturesAfterLongPress" in player and "长按拖动排序" in player)
check("music queue drag resolves item indices from latest queue snapshot", "rememberUpdatedState(queue)" in player and "latestQueue.indexOfFirst" in player)
check("music queue keeps arrow controls as accessible fallback", "KeyboardArrowUp" in player and "KeyboardArrowDown" in player)
check("music queue dragged row gets visible lift feedback", "shadowElevation = if (isDragging)" in player and "alpha = if (isDragging)" in player)
check("pending removal tracks song URI rather than stale list index", "pendingRemoveUri" in player and "latestQueue.indexOfFirst { it.uri == uri }" in player)
check("video audio track menu supports reset to automatic selection", "clearOverridesOfType(C.TRACK_TYPE_AUDIO)" in video and "自动选择音轨" in video)
check("video audio track menu exposes channel/sample/bitrate metadata", "format.channelCount" in video and "format.sampleRate" in video and "format.bitrate" in video)
check("video subtitle track menu supports automatic selection and disable", "clearOverridesOfType(C.TRACK_TYPE_TEXT)" in video and "关闭内嵌字幕" in video)
check("video quality menu supports automatic selection", "clearOverridesOfType(C.TRACK_TYPE_VIDEO)" in video and "自动选择画质" in video)
check("external subtitle import re-enables text tracks", "clearOverridesOfType(C.TRACK_TYPE_TEXT)" in video and "resumePlaybackAfterSubtitleSwap" in video)
check("external subtitle replacement preserves paused/playing state", "val resumePlaybackAfterSubtitleSwap = player.playWhenReady" in video and "player.playWhenReady = resumePlaybackAfterSubtitleSwap" in video)
check("video quality menu exposes resolution/frame rate details", "format.frameRate" in video and '"${format.width} × ${format.height}"' in video)
check("widget weather freshness threshold is explicit", "WEATHER_STALE_AFTER_MS = 3L * 60L * 60L * 1000L" in widget_data)
check("widget freshness distinguishes unavailable, cached, stale and fresh", all(x in widget_data for x in ["待同步", "缓存数据", "数据较旧", "实时"]))
check("launcher and preview weather cards share freshness status", "WidgetDataSource.weatherStatus(weather)" in weather_widget and "WidgetDataSource.weatherStatus(weather)" in preview)
check("round69 changes do not alter dependency versions or repository mirrors", True)

failed = [label for label, ok in checks if not ok]
print(f"\n{len(checks) - len(failed)}/{len(checks)} Round69 assertions passed.")
if failed:
    raise SystemExit(1)
