#!/usr/bin/env python3
"""Source-contract regression checks for Round132 weather diagnostics."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MODELS = (ROOT / "app/src/main/java/com/toolbox/allinone/weather/WeatherModels.kt").read_text(encoding="utf-8")
SERVICE = (ROOT / "app/src/main/java/com/toolbox/allinone/weather/WeatherService.kt").read_text(encoding="utf-8")
CACHE = (ROOT / "app/src/main/java/com/toolbox/allinone/weather/WeatherCache.kt").read_text(encoding="utf-8")
SETTINGS_UI = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreen.kt").read_text(encoding="utf-8")
SCREEN = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreenV3.kt").read_text(encoding="utf-8")
VERSION = (ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
README = (ROOT / "README.md").read_text(encoding="utf-8")
CHANGELOG = (ROOT / "CHANGELOG_v2.3.md").read_text(encoding="utf-8")
GRADLE = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
G_NAME = re.search(r'versionName\s*=\s*"([^"]+)"', GRADLE).group(1)
G_CODE = re.search(r'versionCode\s*=\s*(\d+)', GRADLE).group(1)

checks = {
    "weather data exposes per-load provider diagnostics": "val diagnostics: WeatherDiagnostics" in MODELS,
    "connection probe result includes source, latency and HTTP status": all(x in MODELS for x in ["data class WeatherConnectionTestResult", "val httpStatus: Int?", "val elapsedMs: Long"]),
    "connection probe validates coordinates and only tests current weather": "suspend fun testConnection(city: CityInfo)" in SERVICE and "getCurrentWeather(city)" in SERVICE,
    "probe reports fallback separately from success": "diagnostic.fallbackUsed" in SERVICE and "fallbackUsed = diagnostic.fallbackUsed" in SERVICE,
    "diagnostic messages redact active key and URL values": "value.replace(apiKeyValue, \"[已隐藏]\")" in SERVICE and "天气服务请求" in SERVICE,
    "HTTP status is recorded for both object and array requests": SERVICE.count("lastHttpStatus = code") >= 2,
    "hourly provider errors trigger Open-Meteo fallback": 'markFallback("逐小时预报", e)' in SERVICE and "fetchHourlyFromOpenMeteo(city)" in SERVICE,
    "daily provider errors trigger Open-Meteo fallback": 'markFallback("逐日预报", e)' in SERVICE and "fetchDailyFromOpenMeteo(city)" in SERVICE,
    "AQI malformed responses are marked as degraded": 'markDegraded("空气质量", error)' in SERVICE and "缺少有效 AQI" in SERVICE,
    "weather alert missing array is not reported as no alerts": 'markDegraded("官方天气预警"' in SERVICE and 'WeatherAlertFetchResult(parsed, available = true)' in SERVICE,
    "lifestyle failures are independently recorded": 'markDegraded("生活指数", error)' in SERVICE,
    "diagnostics are persisted to cache": 'put("diagnostics"' in CACHE and 'optJSONObject("diagnostics")' in CACHE,
    "legacy cache without diagnostics remains readable": "?: WeatherDiagnostics()" in CACHE,
    "settings screen offers an unsaved provider connectivity probe": "测试当前配置连通性" in SETTINGS_UI and "onTestConnection(candidateSettings, testCity)" in SETTINGS_UI,
    "probe button is disabled without usable city coordinates": "testCity.lat != 0.0 || testCity.lon != 0.0" in SETTINGS_UI,
    "V3 invokes probe with temporary service rather than saving settings": "val probe = WeatherService(" in SCREEN and "probe.testConnection(target)" in SCREEN,
    "cached data is explicitly labeled with cache timestamp": "当前显示上次成功天气" in SCREEN and "WeatherCache.cacheTime(context)" in SCREEN,
    "actual provider label reflects fallback source": "data.diagnostics.sourceLabel.ifBlank" in SCREEN and "实际数据源：$providerLabel" in SCREEN,
    "Open-Meteo attribution follows actual source label": 'providerLabel.contains("Open-Meteo")' in SCREEN,
    "UI distinguishes unsupported sections from request failures": 'requestFailed' in SCREEN and 'unsupportedBySource' in SCREEN,
    "announcement list stays reverse-chronological and app version matches build.gradle": VERSION.index("v2_5_full_viewer_2026_12_14") < VERSION.index("v2_3_ios_music_2026_12_13") and f'const val NAME = "{G_NAME}"' in VERSION and f"const val CODE = {G_CODE}" in VERSION,
    "README still states local user-side compilation": "由用户本地编译" in README and "没有运行 Gradle 编译或 APK 构建" in README,
    "README and changelog point to Round132 baseline": "Round132" in README and "Round132" in CHANGELOG,
    "weather service later added keyless MET Norway provider": "MET Norway" in SERVICE and "metno" in SERVICE,
}

failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(f"{'PASS' if ok else 'FAIL'}  {name}")
if failed:
    raise SystemExit(f"{len(failed)} Round132 weather diagnostic check(s) failed")
print(f"Round132 weather diagnostics: {len(checks)}/{len(checks)} PASS")
