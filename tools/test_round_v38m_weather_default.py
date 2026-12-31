#!/usr/bin/env python3
"""Round v38m 静态回归：天气默认数据源切到国内免 Key 接口、日出日落兜底与天气页预览样例数据。"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

checks = []


def check(name: str, cond: bool):
    checks.append((name, bool(cond)))


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


settings = read("weather/WeatherProviderSettings.kt")
service = read("weather/WeatherService.kt")
wscreen = read("ui/screens/WeatherScreen.kt")
v3 = read("ui/screens/WeatherScreenV3.kt")
preview = (ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/FeatureTourPart2ScreenshotTest.kt").read_text(encoding="utf-8")
unit = ROOT / "app/src/test/java/com/toolbox/allinone/weather/PublicWeatherApiTest.kt"
weather_fixture = ROOT / "app/src/test/resources/weather/cyapi_weather_sample.json"
alert_fixture = ROOT / "app/src/test/resources/weather/cyapi_alert_sample.json"

check("天气设置默认数据源为国内免 Key 接口", 'val provider: String = "caiyun"' in settings)
check("load 默认读取 caiyun 并兼容旧版和风 Key 用户", 'val storedProvider = prefs.getString("provider", null)' in settings and 'if (SecureVaultStore.get(context, KEY_QWEATHER).isNullOrBlank()) "caiyun" else "qweather"' in settings)
check("WeatherService 默认 provider 同步 caiyun", 'private var provider: String = "caiyun"' in service)
check("天气页脚标使用实际 apiSettings.provider", '数据源：${apiSettings.provider} · 最近更新' in wscreen)
check("V3 页脚 providerId 使用实际 apiSettings.provider", 'val providerId = apiSettings.provider' in v3 and 'prefs.getString("provider", "auto")' not in v3)
check("旧天气页不再用未保存的 auto 默认值", 'prefs.getString("provider", "auto")' not in wscreen)
check("V3 日出日落支持本地天文计算兜底", 'astronomy?.sunrise?.takeIf { it.isNotBlank() }' in v3 and 'astronomy?.sunset?.takeIf { it.isNotBlank() }' in v3)
check("天气页预览改用应用实际使用的 WeatherScreenV3", 'fun WeatherTourScreenshot() = tour { WeatherScreenV3(previewData = previewWeatherData()) }' in preview and 'fun WeatherTourScreenshot() = tour { WeatherScreen() }' not in preview)
check("天气页预览样例包含实时/小时/逐日/AQI/生活指数/预警", all(x in preview for x in [
    'condition = "阴"', 'val hourly = List(24)', 'val daily = days.mapIndexed', 'aqi = 13, level = "一级"',
    'LifeIndex(name = "防晒"', 'WeatherAlert(', 'alertsAvailable = true'
]))
check("天气解析单测与真实响应样本已加入", unit.exists() and weather_fixture.exists() and alert_fixture.exists())
if weather_fixture.exists() and alert_fixture.exists():
    w = json.loads(weather_fixture.read_text(encoding="utf-8"))
    a = json.loads(alert_fixture.read_text(encoding="utf-8"))
    check("国内天气样本 status=ok 且包含 realtime/hourly/daily", w.get("status") == "ok" and all(k in (w.get("result") or {}) for k in ["realtime", "hourly", "daily"]))
    check("国内预警样本包含 alerts 数组", isinstance(a.get("alerts"), list) and len(a.get("alerts", [])) >= 1)


def main():
    failed = 0
    for name, ok in checks:
        print(("PASS " if ok else "FAIL ") + name)
        if not ok:
            failed += 1
    print(f"\n{len(checks) - failed}/{len(checks)} passed")
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())