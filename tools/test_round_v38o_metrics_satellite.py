#!/usr/bin/env python3
"""Round v38o/v38r 静态回归：天气数据指标卡升级 + 自绘写实天气场景背景（不再加载卫星位图）。"""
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

# ---- 自绘写实天气场景背景（不依赖位图素材） ----
check("新增真实卫星云图仓库", repo_path.exists() and 'object SatelliteCloudRepository' in repo)
check("云图数据源为 GIBS 葵花卫星洁净红外 WMS", 'gibs.earthdata.nasa.gov/wms/epsg4326/best/wms.cgi' in repo and 'Himawari_AHI_Band13_Clean_Infrared' in repo)
check("云图按 10 分钟时次取最近两帧", 'private const val STEP_MS = 10 * 60 * 1000L' in repo and 'fetchFrames(' in repo and 'newestTs - STEP_MS' in repo)
check("云图按城市经纬度裁出竖屏区域", 'private fun buildBbox(lat: Double, lon: Double)' in repo and 'latHalf = 8.0' in repo and 'FRAME_W.toDouble() / FRAME_H.toDouble()' in repo)
check("天气页不再加载卫星云图位图帧", 'SatelliteCloudRepository' not in v3 and 'cloudFrames' not in v3 and 'weather_satellite_cloud' not in v3 and 'BitmapFactory' not in v3)
check("背景类型覆盖晴/多云/雨/雪/雷暴/雾霾/夜", all(x in v3 for x in [
    'enum class BackdropKind', 'SUNNY, CLOUDY, RAIN, SNOW, STORM, FOG, NIGHT'
]))
check("天气类型映射到写实场景", all(x in v3 for x in [
    '雷', '雪', '冰', '霰', '雨', '雾', '霾', '沙', '浮尘', 'BackdropKind.FOG', 'BackdropKind.STORM'
]))
check("背景切换使用 Crossfade 场景过渡", 'targetState = kind' in v3 and 'label = "weatherSceneCrossfade"' in v3 and 'drawWeatherScene(' in v3)
check("七类自绘天气场景函数齐全", all(x in v3 for x in [
    'DrawScope.drawSunnyScene(', 'DrawScope.drawCloudyScene(',
    'DrawScope.drawRainScene(', 'DrawScope.drawSnowScene(',
    'DrawScope.drawStormScene(', 'DrawScope.drawFogScene(',
    'DrawScope.drawNightScene(',
]))
check("写实场景辅助层齐全（羽化云/山脊/雾带/雨丝/雪粒/闪电）", all(x in v3 for x in [
    'DrawScope.drawFeatheredCloud(', 'DrawScope.drawRidgeLayer(',
    'DrawScope.drawHorizonMist(', 'DrawScope.drawRainDeck(',
    'DrawScope.drawRainCurtains(', 'DrawScope.drawRainStreaks(',
    'DrawScope.drawSnowFlakes(', 'DrawScope.drawFogBands(',
    'DrawScope.drawLightning(',
]))
check("背景调用为两参（kind + noAnim），不再传位图帧", 'WeatherBackdropV3(\n            kind = if (data.current.isValid)' in v3 and 'cloudFrames = cloudFrames' not in v3 and 'if (kind) {}' not in v3)
check("卫星云图辅助函数保留但带 FOG 分支且夜间星点位于场景底层", 'BackdropKind.FOG' in v3 and 'drawStarField(phase, w, h)' in v3 and v3.count('drawMoonScene(') == 1)
# ---- v38r 追加：全屏地图右上角入口 + 音乐模块统一圆角三点菜单 ----
map_card = (APP / "ui/screens/WeatherMapCardV3.kt").read_text(encoding="utf-8")
check("全屏地图入口改为地图预览右上角悬浮胶囊", 'private fun FullMapCornerButton(' in map_card and 'Modifier.align(Alignment.TopEnd).padding(10.dp)' in map_card and 'trailing = fullMapAction' not in map_card and 'val fullMapAction' not in map_card)
check("已加载地图与空态预览均提供右上角全屏入口", map_card.count('FullMapCornerButton(') >= 3)
menu_wrapper = (APP / "media/MusicDropdownMenu.kt").read_text(encoding="utf-8")
check("音乐模块菜单封装走主题弹窗圆角", 'internal fun MusicDropdownMenu(' in menu_wrapper and 'shape = QfPopupDefaults.dialogShape' in menu_wrapper and 'surfaceContainerHigh' in menu_wrapper)
media_files = ["MusicDailyScreen.kt", "MusicDiscoverScreen.kt", "MusicLibraryScreen.kt", "MusicSearchScreen.kt", "MusicVoyageComponents.kt"]
raw_menus = []
for fn in media_files:
    txt = (APP / "media" / fn).read_text(encoding="utf-8")
    if any(line.strip().startswith("DropdownMenu(") for line in txt.splitlines()):
        raw_menus.append(fn)
check("音乐列表 7 处三点菜单全部替换为统一圆角组件", not raw_menus and sum((APP / "media" / fn).read_text(encoding="utf-8").count("MusicDropdownMenu(") for fn in media_files) >= 7)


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