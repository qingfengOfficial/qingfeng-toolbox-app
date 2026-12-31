#!/usr/bin/env python3
"""Round v38o 静态回归：天气数据指标卡升级 + 真实卫星云图动态背景。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

checks = []


def check(name: str, cond: bool):
    checks.append((name, bool(cond)))


v3 = (APP / "ui/screens/WeatherScreenV3.kt").read_text(encoding="utf-8")
repo_path = APP / "weather/SatelliteCloudRepository.kt"
repo = repo_path.read_text(encoding="utf-8") if repo_path.exists() else ""
raw_a = ROOT / "app/src/main/res/raw/weather_satellite_cloud_a.png"
raw_b = ROOT / "app/src/main/res/raw/weather_satellite_cloud_b.png"

# ---- 数据指标卡 ----
check("新增统一状态胶囊与刻度条组件", 'private fun MetricStatusPill(' in v3 and 'private fun MetricScaleBar(' in v3)
check("环境指标卡改为数值+单位+刻度条+状态胶囊", all(x in v3 for x in [
    'private fun EnvMetricCardV3(', 'unit: String', 'status: String', 'progress: Float', 'rangeHint: String',
    'MetricScaleBar(', 'MetricStatusPill(status, accent)'
]))
check("体感卡带舒适区间与刻度映射", 'bandStart = 28f / 50f' in v3 and 'rangeHint = "舒适 ${WeatherUnits.value(18)}–${WeatherUnits.value(26)}°"' in v3)
check("湿度卡使用百分比刻度与舒适区间", 'progress = humidityPct / 100f' in v3 and 'rangeHint = "舒适 40–65%"' in v3)
check("能见度卡按可见距离给出分级状态", 'visibilityKm >= 20.0 -> "通透"' in v3 and 'visibilityKm >= 10.0 -> "良好"' in v3 and 'rangeHint = "0–30 km"' in v3)
check("紫外线卡重做为分级胶囊+分段刻度条", 'private fun UvScaleBar(' in v3 and 'MetricStatusPill(label, levelColor)' in v3 and '今日紫外线指数' in v3 and '0–11' in v3)
check("气压卡增加正常/偏高/偏低状态与渐变仪表", 'safePressure > 1030 -> "偏高"' in v3 and 'safePressure < 970 -> "偏低"' in v3 and 'Brush.linearGradient(listOf(Color(0xFF4FC3F7), Color(0xFF4DD0E1), Color(0xFFFFD166), Color(0xFFFFB74D))' in v3)
check("污染物小格展示名称/数值/单位/迷你条", 'private fun PollutantV3(name: String, value: Double, accent: Color, maxValue: Float' in v3 and 'μg/m³' in v3 and 'showMarker = false' in v3)
check("AQI 污染物格按各自配色显示", all(c in v3 for c in ['Color(0xFF6FD3FF)', 'Color(0xFF6FE0C0)', 'Color(0xFFFFD166)', 'Color(0xFFB8A1FF)']))

# ---- 真实卫星云图背景 ----
check("新增真实卫星云图仓库", repo_path.exists() and 'object SatelliteCloudRepository' in repo)
check("云图数据源为 GIBS 葵花卫星洁净红外 WMS", 'gibs.earthdata.nasa.gov/wms/epsg4326/best/wms.cgi' in repo and 'Himawari_AHI_Band13_Clean_Infrared' in repo)
check("云图按 10 分钟时次取最近两帧", 'private const val STEP_MS = 10 * 60 * 1000L' in repo and 'fetchFrames(' in repo and 'newestTs - STEP_MS' in repo)
check("云图按城市经纬度裁出竖屏区域", 'private fun buildBbox(lat: Double, lon: Double)' in repo and 'latHalf = 8.0' in repo and 'FRAME_W.toDouble() / FRAME_H.toDouble()' in repo)
check("原始红外观测转为透明蓝白云层", 'fun styleCloudBitmap(src: Bitmap): Bitmap' in repo and 'Bitmap.Config.ARGB_8888' in repo and 'cold' in repo)
check("网络失败返回空列表可回退程序化云层", 'getOrDefault(emptyList())' in repo and 'return emptyList()' in repo)
check("天气页按城市异步加载真实云图帧", 'SatelliteCloudRepository.fetchFrames(city.lat, city.lon).map { it.bitmap.asImageBitmap() }' in v3)
check("预览模式注入内置真实卫星云图样本", all(x in v3 for x in [
    'R.raw.weather_satellite_cloud_a', 'R.raw.weather_satellite_cloud_b', 'previewCloudFrames', 'cloudFrames = cloudFrames'
]))
check("两张真实卫星云图样本资源存在", raw_a.exists() and raw_b.exists() and raw_a.stat().st_size > 50_000 and raw_b.stat().st_size > 50_000)
check("背景云层支持两帧循环叠化+横向漂移", 'drawSatelliteCloudFrame(' in v3 and 'satPhase' in v3 and 'val mix = ((frac - 0.72f) / 0.28f)' in v3 and 'BlendMode.Screen' in v3)
check("云图强度与色调随天气类型变化", 'private fun satelliteCloudAlpha(kind: BackdropKind): Float' in v3 and all(x in v3 for x in [
    'BackdropKind.SUNNY -> 0.24f', 'BackdropKind.CLOUDY -> 0.42f', 'BackdropKind.RAIN -> 0.40f', 'BackdropKind.STORM -> 0.46f', 'BackdropKind.SNOW -> 0.44f', 'BackdropKind.NIGHT -> 0.30f'
]))
check("有真实云图时跳过重复程序化云层并保留雨雪雷特效", 'if (!hasSatellite) drawMovingCloudLayers' in v3 and 'if (!hasSatellite) drawRainCloudLayers' in v3 and 'if (!hasSatellite) {' in v3)
check("夜间星点绘制在真实云层下方", 'if (kind == BackdropKind.NIGHT) drawStarField(phase, size.width, size.height)' in v3)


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