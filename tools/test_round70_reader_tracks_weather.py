#!/usr/bin/env python3
"""Round70 static regression checks for bounded reader anchors, subtitle metadata and widget clock sanity."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

def read(path: str) -> str:
    return (ROOT / path).read_text(encoding="utf-8")

checks: list[tuple[str, bool]] = []
def check(label: str, condition: bool) -> None:
    checks.append((label, bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + label)

reader_map = read("app/src/main/java/com/toolbox/allinone/reader/ReaderPageMap.kt")
video = read("app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt")
widget = read("app/src/main/java/com/toolbox/allinone/widget/WidgetDataSource.kt")
widget_remote = read("app/src/main/java/com/toolbox/allinone/widget/ExtraWidgets.kt")
widget_preview = read("app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt")

check("reader anchor budget is clamped to a safe 2..20,000 range", "maxPages.coerceIn(2, 20_000)" in reader_map)
check("reader anchor loop reserves one slot for the terminal anchor", "anchors.size < pageLimit - 1" in reader_map)
check("reader always appends terminal scroll position when it is not already represented", "if (terminal > anchors.last() + 2 && anchors.size < pageLimit) anchors += terminal" in reader_map)
check("reader no longer gates terminal anchor on unused budget", "anchors.size < maxPages && maxScrollPx" not in reader_map)
check("reader retains viewport-relative overlap", "viewportHeightPx * (1f - overlap)" in reader_map)
check("reader preserves zero-height and invalid viewport fallback", "layout == null || viewportHeightPx <= 0 || terminal <= 0" in reader_map)
check("reader anchor generation retains progress guard", "candidate.isFinite() && candidate > probeY" in reader_map and "else probeY + stride" in reader_map)
check("reader exposes stable current-page lookup", "fun currentPageIndex(anchors: List<Int>, scrollY: Int): Int" in reader_map)
check("reader supports both next and previous page anchors", "val target = if (forward) current + 1 else current - 1" in reader_map)

check("subtitle tracks display language metadata", "format.language?.takeIf { it.isNotBlank() }?.let(::add)" in video)
check("subtitle tracks display MIME/container hint", "format.sampleMimeType?.takeIf { it.isNotBlank() }?.let(::add)" in video)
check("subtitle tracks identify default tracks", "C.SELECTION_FLAG_DEFAULT" in video and 'add("默认")' in video)
check("subtitle tracks identify forced tracks", "C.SELECTION_FLAG_FORCED" in video and 'add("强制字幕")' in video)
check("subtitle tracks identify auto-select eligibility", "C.SELECTION_FLAG_AUTOSELECT" in video and 'add("可自动选择")' in video)
check("subtitle details are rendered below the track label", "if (subtitleDetails.isNotBlank()) Text(subtitleDetails" in video)
check("subtitle selection still re-enables the text track", ".setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()" in video)
check("automatic subtitle selection still clears the previous override", ".clearOverridesOfType(C.TRACK_TYPE_TEXT)" in video)

check("widget freshness has a bounded future-clock tolerance", "WEATHER_FUTURE_CLOCK_TOLERANCE_MS = 5L * 60L * 1000L" in widget)
check("widget detects refresh timestamps too far in the future", 'weather.lastRefreshAt - nowMs > WEATHER_FUTURE_CLOCK_TOLERANCE_MS -> "时间异常"' in widget)
check("widget keeps stale-cache threshold independent of clock-skew handling", "nowMs - weather.lastRefreshAt > WEATHER_STALE_AFTER_MS -> \"数据较旧\"" in widget)
check("launcher weather card labels clock anomalies", '"时间异常" -> "设备时间异常 · "' in widget_remote)
check("preview weather card labels clock anomalies", '"时间异常" -> "设备时间异常 · "' in widget_preview)
check("launcher and preview continue to share the same weather-status function", "WidgetDataSource.weatherStatus(weather)" in widget_remote and "WidgetDataSource.weatherStatus(weather)" in widget_preview)

failed = [label for label, ok in checks if not ok]
print(f"\n{len(checks) - len(failed)}/{len(checks)} Round70 assertions passed.")
if failed:
    raise SystemExit(1)
