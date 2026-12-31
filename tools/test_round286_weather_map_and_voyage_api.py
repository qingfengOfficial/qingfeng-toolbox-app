#!/usr/bin/env python3
"""Round286: 全国天气地图 + 国内公共天气/预警接口（静态契约 + 真实响应夹具）。"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "app/src/main/java/com/toolbox/allinone"
SERVICE = (BASE / "weather/WeatherService.kt").read_text(encoding="utf-8")
PROVIDER = (BASE / "weather/WeatherProviderSettings.kt").read_text(encoding="utf-8")
VOYAGE = (BASE / "weather/PublicWeatherApi.kt").read_text(encoding="utf-8")
MAP_GEO = (BASE / "weather/ChinaMapGeometry.kt").read_text(encoding="utf-8")
MAP_SVC = (BASE / "weather/WeatherMapService.kt").read_text(encoding="utf-8")
MAP_CARD = (BASE / "ui/screens/WeatherMapCardV3.kt").read_text(encoding="utf-8")
SCREEN = (BASE / "ui/screens/WeatherScreenV3.kt").read_text(encoding="utf-8")
SETTINGS_UI = (BASE / "ui/screens/WeatherScreen.kt").read_text(encoding="utf-8")
ASSET = ROOT / "app/src/main/assets/weather/china_map.json"
GRADLE = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
VERSION = (BASE / "core/AppVersion.kt").read_text(encoding="utf-8")

map_json = json.loads(ASSET.read_text(encoding="utf-8"))
provinces = map_json["provinces"]
province_names = {p["name"] for p in provinces}
map_cities = re.findall(r'MapCity\("([^"]+)",\s*"([^"]+)"', MAP_SVC)
weather_fixture = json.loads((ROOT / "tools/fixtures/public_weather_sample.json").read_text(encoding="utf-8"))
alert_fixture = json.loads((ROOT / "tools/fixtures/public_alert_sample.json").read_text(encoding="utf-8"))
result = weather_fixture["result"]

checks = {
    "china map asset comes from DataV.GeoAtlas with 34 province paths": len(provinces) == 34 and all(p["path"].startswith("M") for p in provinces),
    "china map asset keeps South China Sea inset": map_json["inset"]["frame"][2] > 0 and bool(map_json["inset"]["islands"]) and len(map_json["inset"]["dots"]) >= 8,
    "all 34 weather map points are present (unique provinces)": len(map_cities) == 34 and len({p for p, _ in map_cities}) == 34 and {p for p, _ in map_cities} == province_names,
    "map geometry parses M/l/z paths and uses calibrated Albers projection": "parseSvgPath" in MAP_GEO and "2886.54973" in MAP_GEO and "2721.65697286" in MAP_GEO and "fun provinceAt" in MAP_GEO,
    "map service batch-fetches Open-Meteo current weather + AQI with disk cache": "api.open-meteo.com/v1/forecast" in MAP_SVC and "air-quality-api.open-meteo.com/v1/air-quality" in MAP_SVC and "weather_map_cache" in MAP_SVC and "MAX_AGE_MS" in MAP_SVC,
    "map service falls back to cached snapshot on failure": "Result.success(cached.copy(fromCache = true))" in MAP_SVC,
    "map card has metric layers, legend, inset label and no third-party brand text": all(x in MAP_CARD for x in ["MapLayer", "气温", "降水", "空气", "风力", "layerLegend", "南海诸岛", "全国 34 省市"]) and not any(x in MAP_CARD for x in ["Voyage", "彩云", "Open-Meteo", "DataV"]),
    "map card supports tap-to-select province and pick city": "detectTapGestures" in MAP_CARD and "provinceAt" in MAP_CARD and "onPickCity" in MAP_CARD and "查看天气" in MAP_CARD,
    "weather V3 embeds the map card after the tip card": SCREEN.index("WeatherTipGlassCard(") < SCREEN.index("WeatherMapCardV3(") < SCREEN.index("HourlyTrendCardV3("),
    "weather V3 shows neutral domestic source attribution": 'providerId == "caiyun"' in SCREEN and "天气数据：国内天气接口" in SCREEN,
    "public weather + alert endpoints match source constants": "wrapper.cyapi.cn/v2.7/Y2FpeXVuIGFuZHJpb2QgYXBp/" in VOYAGE and "starplucker.cyapi.cn/v3/alert/location" in VOYAGE,
    "public weather API parses current, hourly, daily, AQI, indices, alerts": all(x in VOYAGE for x in ["fun current(", "fun hourly(", "fun daily(", "fun airQuality(", "fun lifeIndices(", "fun alerts(", "skycon_08h_20h", "life_index", "publish_time"]),
    "caiyun provider is selectable and keyless": '"caiyun"' in PROVIDER and '国内天气接口（免 Key）' in PROVIDER and '"caiyun" -> listOf(' in SETTINGS_UI,
    "caiyun provider does not read or save an API key": 'else -> ""' in PROVIDER and '"caiyun"' in PROVIDER,
    "WeatherService routes all six entry points to PublicWeatherApi": SERVICE.count('provider == "caiyun"') >= 6 and "PublicWeatherApi" in SERVICE and '国内天气接口' in SERVICE,
    "caiyun declares no unavailable sections and marks degraded sections independently": 'qweatherCredentials || provider == "caiyun"' in SERVICE and 'markDegraded("官方天气预警", error)' in SERVICE and 'markDegraded("生活指数", error)' in SERVICE,
    "settings sheet offers keyless domestic option with capability rows": "国内天气接口" in SETTINGS_UI and '国内 AQI（中国标准）' in SETTINGS_UI and '国内气象与预警公共接口' in SETTINGS_UI,
    "fixture: weather response status ok with realtime/hourly/daily/air/life": weather_fixture.get("status") == "ok" and result["realtime"]["temperature"] is not None and len(result["hourly"]["temperature"]) > 0 and len(result["daily"]["temperature"]) > 0 and result["realtime"]["air_quality"]["aqi"]["chn"] >= 0 and "dressing" in result["daily"]["life_index"],
    "fixture: alert response carries Chinese alert title and level": isinstance(alert_fixture.get("alerts"), list) and len(alert_fixture["alerts"]) > 0 and any(d.get("language_code", "").startswith("zh") and d.get("title") for a in alert_fixture["alerts"] for d in a.get("data", [])),
    "version stays frozen at 2.6 / 26": re.search(r'versionName\s*=\s*"2\.6"', GRADLE) is not None and re.search(r'versionCode\s*=\s*26', GRADLE) is not None and 'const val NAME = "2.6"' in VERSION and "const val CODE = 26" in VERSION,
}

failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{len(checks) - len(failed)}/{len(checks)} passed")
raise SystemExit(1 if failed else 0)
