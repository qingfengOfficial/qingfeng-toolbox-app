#!/usr/bin/env python3
"""Round v57 静态契约：全屏天气地图与指标完善 / 逐字歌词平滑时钟 / 多平台排行榜 / 影探片帝源适配。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


weather_service = read(JAVA / "weather/WeatherMapService.kt")
weather_card = read(JAVA / "ui/screens/WeatherMapCardV3.kt")
weather_full = read(JAVA / "ui/screens/WeatherMapFullScreenV3.kt")
weather_screen = read(JAVA / "ui/screens/WeatherScreenV3.kt")
player = read(JAVA / "media/MediaPlayerScreen.kt")
clock = read(JAVA / "media/LyricPlaybackClock.kt")
lx = read(JAVA / "media/LxMusicResolver.kt")
api = read(JAVA / "media/MusicApiClient.kt")
video = read(JAVA / "media/VideoCenterScreen.kt")
yingtan = read(JAVA / "media/YingtanVideoSources.kt")

checks = {
    # 天气数据完善
    "WeatherMapPoint carries enriched metrics": all(
        key in weather_service for key in [
            "val feelsLike: Double", "val pressure: Double", "val windGust: Double", "val dewPoint: Double",
            "val tempMax: Double", "val tempMin: Double", "val uvIndexMax: Double", "val precipProbabilityMax: Int",
            "val sunrise: String", "val sunset: String", "val pm25: Double", "val pm10: Double",
            "val ozone: Double", "val no2: Double", "val so2: Double", "val co: Double", "val europeanAqi: Int",
        ]
    ),
    "WeatherMapService requests current/daily/air detail fields": all(
        key in weather_service for key in [
            "apparent_temperature", "pressure_msl", "wind_gusts_10m",
            "daily=temperature_2m_max,temperature_2m_min,uv_index_max,precipitation_probability_max,sunrise,sunset",
            "us_aqi,european_aqi,pm2_5,pm10,ozone,nitrogen_dioxide,sulphur_dioxide,carbon_monoxide",
            "dewPointMagnus", "forecast_days=1",
        ]
    ),
    "Weather cache encode/decode persists enriched fields": all(
        key in weather_service for key in ['put("feelsLike"', 'put("uvIndexMax"', 'o.optDouble("feelsLike"', 'o.optDouble("pm25"']
    ),
    # 可以打开的地图
    "Weather home top-right exposes full-map action": "FullMapCornerButton" not in weather_card and "onOpenFullMap" not in weather_card and 'HeroCircleAction(onClick = onOpenFullMap)' in weather_screen and 'Icons.Default.Map, "全屏地图"' in weather_screen,
    "WeatherScreen wires full-screen map overlay": "showWeatherMapFull" in weather_screen and "WeatherMapFullScreenV3(" in weather_screen and "onOpenFullMap = { showWeatherMapFull = true }" in weather_screen,
    "Full-screen map supports zoom/pan/tap/province quick select": all(
        key in weather_full for key in [
            "detectTransformGestures" if False else "awaitEachGesture", "calculateZoom", "calculatePan",
            "geometry.provinceAt", "coerceIn(1f, 5f)", "省份快选", "BackHandler(onBack = onDismiss)",
            "layerLegend(layer)", "WeatherMapService.load(context, force = refreshTick > 0)",
        ]
    ),
    "Full-screen map renders full metric panel": all(
        key in weather_full for key in [
            "体感", "降水概率", "云量", "气压", "风向", "阵风", "露点", "今日高低温", "紫外线峰值",
            "日出", "日落", "PM2.5", "PM10", "臭氧 O₃", "二氧化氮 NO₂", "二氧化硫 SO₂", "一氧化碳 CO", "欧洲 AQI",
        ]
    ),
    "Weather map layers add feels-like and pressure": 'FEELS("体感"' in weather_card and 'PRESSURE("气压"' in weather_card,

    # 逐字歌词平滑
    "Lyric clock uses continuous rate correction instead of tick reset": all(
        key in clock for key in ["rate", "SNAP_THRESHOLD_MS = 450L", "RATE_GAIN_PER_MS", "abs(drift) > SNAP_THRESHOLD_MS", "anchorPositionMs = predicted"]
    ),
    "LyricPage no longer restarts frame loop on every 500ms position tick": (
        "LaunchedEffect(state.uri, state.positionMs, state.isPlaying, state.speed, state.durationMs, hasWordTiming)" not in player
        and "LaunchedEffect(state.uri, state.isPlaying, hasWordTiming)" in player
        and "lyricClock.sync(state.positionMs" in player
        and "clampLyricPosition(lyricClock.positionAt" in player
    ),

    # 排行榜多平台
    "Kuwo ranking uses working mobile kbangserver endpoint and page mapping": (
        "kbangserver.kuwo.cn/ksong.s" in lx and "when (category) { 2 -> 17; 4 -> 93; 5 -> 284; else -> 16 }" in lx
        and 'optJSONArray("musiclist")' in lx
    ),
    "Kugou ranking switches to reachable HTTP mobilecdn host": (
        "http://mobilecdn.kugou.com/api/v3/rank/song?rankid=$rankId&page=$page&pagesize=$safeLimit" in lx
        and "optJSONObject(\"data\")?.optJSONArray(\"info\")" in lx
    ),
    "QQ ranking falls back to platform search": 'discoverQqToplist(when (category) { 2 -> 27; 4 -> 62; 5 -> 52; else -> 26 }, safeLimit, safeOffset)' in lx and 'searchQq(keyword, fetchLimit).drop(safeOffset)' in lx,
    "MusicApiClient falls back per platform instead of leaving only NetEase": (
        "LxMusicResolver.searchByPlatform(platform, keyword, fetchLimit)" in api
        and ".ifEmpty {" in api
    ),

    # 影探4K 视频源适配
    "Yingtan adapter registers built-in PD source": all(
        key in yingtan for key in [
            'const val KIND = "YINGTAN"', 'const val PD_SOURCE_ID = "yingtan:pd"', 'name = "影探·片帝4K"',
            'endpoint = "yingtan://pd"', "https://dongpian17.com", "dongpian$n.com",
            "8b9a908a05eac640e1ee06f52acaa741bfe4ba9e004eeffdbeb635e532e06666",
            "x-ai-movie-signature", "x-ai-movie-build-version",
        ]
    ),
    "Yingtan adapter implements search/detail/lines/resolve/relay": all(
        key in yingtan for key in [
            "/v1/browse/catalog?", "/v1/catalog/", "/episodes?limit=48&offset=",
            "/v1/playback/resolve/", "/v1/playback/resolve-line?view=compact",
            "https://ag.fakage.com/pdline", "://play/pd?token=", "resolve://", "isOfficialLine",
        ]
    ),
    "VideoCenter wires YINGTAN fetch and deferred playback resolution": all(
        key in video for key in [
            "YingtanVideoSources.builtInSources()", "YingtanVideoSources.KIND -> YingtanVideoSources.fetch(source, keyword, page)",
            "internal suspend fun fetchVideoEntries", "YingtanVideoSources.isDeferredUrl(entry.url)",
            "YingtanVideoSources.resolvePlaybackUrl(entry.url)", "play(updated, updatedQueue)",
        ]
    ),
    "Yingtan adapter does not fake unimplemented sources": "影探·小山" not in yingtan and "尚未完成协议适配" in yingtan,
}

failed = []
for name, ok in checks.items():
    print(("PASS " if ok else "FAIL ") + name)
    if not ok:
        failed.append(name)
print(f"RESULT: {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)