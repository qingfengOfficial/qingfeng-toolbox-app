from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]

def read(rel):
    return (ROOT / rel).read_text(encoding="utf-8")

data = read("app/src/main/java/com/toolbox/allinone/widget/WidgetDataSource.kt")
engine = read("app/src/main/java/com/toolbox/allinone/widget/WidgetRenderEngine.kt")
extra = read("app/src/main/java/com/toolbox/allinone/widget/ExtraWidgets.kt")
preview = read("app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt")
music_receiver = read("app/src/main/java/com/toolbox/allinone/widget/MusicWidgetReceiver.kt")
cover = read("app/src/main/java/com/toolbox/allinone/media/SongCoverImage.kt")
refresh = read("app/src/main/java/com/toolbox/allinone/widget/WidgetRefresh.kt")
notifier = read("app/src/main/java/com/toolbox/allinone/media/MediaSessionNotifier.kt")
reader = read("app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt")
video = read("app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt")

checks = {
    "weather reads hourly forecasts from persisted full cache": "WeatherCache.load(context)" in data and "cached?.hourly.orEmpty()" in data,
    "weather chooses upcoming local hours": "firstFutureIndex" in data and "hourly.drop(firstFutureIndex).take(4)" in data,
    "weather includes sunrise and sunset": "sunrise = sunrise" in data and "sunset = sunset" in data,
    "temperature displays feels-like instead of repeating current temperature": "体感 ${weather.feelsLike}°" in extra and "体感 ${weather.feelsLike}°" in preview,
    "weather widgets render forecast and daylight": "weatherForecast(this, weather)" in extra and "widget_weather_hour_4" in engine and "widget_weather_sun_times" in engine,
    "weather stats hide zero placeholders before first sync": "if (!weather.available)" in engine and "widget_weather_stats, View.GONE" in engine,
    "weather illustration hides while data is unavailable": "widget_weather_scene, View.GONE" in engine,
    "compact weather XML has safe optional forecast ids": all(x in read("app/src/main/res/layout/widget_weather_small.xml") for x in ["widget_weather_forecast", "widget_weather_hour_1", "widget_weather_sun_times"]),
    "full weather XML contains four forecast cells": all(x in read("app/src/main/res/layout/widget_weather.xml") for x in ["widget_weather_hour_1", "widget_weather_hour_2", "widget_weather_hour_3", "widget_weather_hour_4"]),
    "music widget has cover art and real progress controls": all(x in read("app/src/main/res/layout/widget_music.xml") for x in ["widget_music_cover", "widget_music_progress", "widget_music_time"]),
    "compact music layout keeps the same RemoteViews contract": all(x in read("app/src/main/res/layout/widget_music_small.xml") for x in ["widget_root", "widget_header", "widget_music_cover", "widget_primary", "widget_secondary", "widget_music_progress", "widget_music_time", "widget_music_prev", "widget_music_toggle", "widget_music_next", "widget_footer"]),
    "music provider starts with the compact-safe layout": 'android:initialLayout="@layout/widget_music_small"' in read("app/src/main/res/xml/qingfeng_widget_music_info.xml"),
    "music real widget and preview share responsive layout mapping": "fun musicLayoutForDimensions(widthDp: Int, heightDp: Int)" in engine and "musicLayoutForDimensions(widthDp, heightDp)" in music_receiver and "musicLayoutForDimensions(widthDp, heightDp)" in preview,
    "music widget cover and title open player": all(x in music_receiver for x in ["R.id.widget_root, openPlayer", "R.id.widget_music_cover, openPlayer", "R.id.widget_primary, openPlayer"]),
    "desktop music cover path never triggers network": "loadCoverCachedPublic" in music_receiver and "fetchCoverPublic" not in music_receiver and "AudioMetadataExtractor.readEmbeddedCover" in cover,
    "widget cover bitmap is capped to a 256px edge": "val maxEdge = 256" in cover and "Bitmap.createScaledBitmap" in cover,
    "music widget update throttled": "MUSIC_REFRESH_INTERVAL_MS = 30_000L" in refresh and "musicIfDue" in notifier,
    "music progress is normalized and time formatted": "duration > 0L" in music_receiver and "formatMusicWidgetTime" in music_receiver,
    "health widget uses ring rather than bar progress": "ringProgress(this, ratio, context, WidgetDesign.GREEN)" in extra and "hide(this, R.id.widget_progress_container)" in extra,
    "health and steps previews use ring renderer": 'type == "health" || type == "exercise" || type == "steps"' in preview and '"health" -> {' in preview and 'ringProgress(views, ratio, context, WidgetDesign.GREEN)' in preview,
    "preview data and local cover reads are off the main thread": "produceState<RemoteViews?>" in preview and "withContext(Dispatchers.IO)" in preview and "loadCoverCachedPublic" in preview,
    "density dashboard does not show incompatible progress IDs": "if (isWeather)" in engine and "else if (isMusic)" in engine and "else if (!isRing)" in engine,
    "step widget is recognized as ring provider": "provider == StepWidgetReceiver::class.java.name" in engine,
    "reader book cover has motion-aware press feedback": "reader_cover_press_scale" in reader and "LocalMotionEnabled.current" in reader and "coverPressed" in reader,
    "video play control has motion-aware press feedback": "video_primary_play_press_scale" in video and "primaryPlayPressed" in video and "LocalMotionEnabled.current" in video,
    "reader and video keep separate feature implementations": "GridShelfBookCard" in reader and "VideoPlayerPage" in video,
}

for name, ok in checks.items():
    print(("PASS" if ok else "FAIL") + " | " + name)

# Verify the changed widget XML is well-formed independently of Android resource compilation.
for rel in [
    "app/src/main/res/layout/widget_weather.xml",
    "app/src/main/res/layout/widget_weather_small.xml",
    "app/src/main/res/layout/widget_music.xml",
    "app/src/main/res/layout/widget_music_small.xml",
    "app/src/main/res/xml/qingfeng_widget_music_info.xml",
]:
    try:
        ET.parse(ROOT / rel)
        checks[f"XML parses: {rel}"] = True
        print(f"PASS | XML parses: {rel}")
    except ET.ParseError as exc:
        checks[f"XML parses: {rel}"] = False
        print(f"FAIL | XML parses: {rel} | {exc}")

if not all(checks.values()):
    raise SystemExit(1)
