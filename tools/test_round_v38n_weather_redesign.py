#!/usr/bin/env python3
"""Round v38n 静态回归：天气页视觉重构、手绘图标系统、卡片容器与地图空态。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

checks = []


def check(name: str, cond: bool):
    checks.append((name, bool(cond)))


v3 = (APP / "ui/screens/WeatherScreenV3.kt").read_text(encoding="utf-8")
map_card = (APP / "ui/screens/WeatherMapCardV3.kt").read_text(encoding="utf-8")
preview = (ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/FeatureTourPart2ScreenshotTest.kt").read_text(encoding="utf-8")

# 卡片设计语言
check("存在统一卡片容器 WeatherCardContainerV3 / WeatherTileCardV3", 'private fun WeatherCardContainerV3(' in v3 and 'private fun WeatherTileCardV3(' in v3)
check("卡片使用不透明深蓝实底，避免透出背景装饰", 'Color(0xFF0F2A40)' in v3 and 'Color(0xFF102B41)' in v3)
check("存在彩色渐变图标徽章 AccentGlyphBadge 与指标配色表", 'private fun AccentGlyphBadge(' in v3 and 'private fun metricAccent(' in v3)

# 图标系统
check("WeatherGlyphV3 为自绘 Canvas 天气图标", 'private fun WeatherGlyphV3(' in v3 and 'drawSunGlyph(' in v3 and 'drawSoftCloud(' in v3 and 'drawSnowflake(' in v3)
check("Hero 使用 142dp 手绘天气图标", 'WeatherGlyphV3(glyphKey, Modifier.size(142.dp))' in v3)
check("小时预报使用 26dp 手绘图标", 'WeatherGlyphV3(weatherIconKey(item.icon), Modifier.size(26.dp))' in v3)
check("逐日预报使用 28dp 手绘图标", 'WeatherGlyphV3(weatherIconKey(day.iconDay), Modifier.size(28.dp))' in v3)
check("页面不再调用 emoji 天气图标与旧矢量图标", v3.count('weatherEmoji(') == 1 and v3.count('weatherIcon(') == 1)
check("MetricGlyphV3 扩展 hourly/calendar/map/sunrise/moon/life 图标", all(k in v3 for k in ['"hourly"', '"calendar"', '"map"', '"sunrise"', '"moon"', '"life"']))
check("生活指数含舒适度自绘图标", 'name.contains("舒适")' in v3 and 'private fun LifeIconV3(' in v3)

# 核心分区
check("Hero 使用玻璃胶囊与圆形操作按钮", 'private fun HeroInfoPill(' in v3 and 'private fun HeroCircleAction(' in v3 and 'private fun TemperatureRangeBar(' in v3)
check("小时趋势 y 轴标签按实测布局绘制，避免裁切", 'val labelLayout = textMeasurer.measure(' in v3 and 'size = Size(size.width.coerceAtLeast(1f), 18f)' not in v3)
check("小时趋势当前温度/极值标签按实测布局绘制", 'val curLayout = textMeasurer.measure(' in v3 and 'val maxLayout = textMeasurer.measure(' in v3 and 'val minLayout = textMeasurer.measure(' in v3)
check("风向风力/气压/紫外线为自绘卡片", 'private fun WindCardV3(' in v3 and 'private fun PressureCardV3(' in v3 and 'private fun UvCardV3(' in v3 and 'private fun GaugeV3(value: Int, modifier: Modifier = Modifier)' in v3)
check("空气质量卡含品质环与 2x2 污染物格", 'private fun AirQualityCardV3(' in v3 and 'private fun PollutantV3(' in v3 and '主要污染物' in v3)
check("日出日落卡含日月弧与 SunriseTimeTile", 'private fun SunriseSunsetCardV3(' in v3 and 'private fun SunriseTimeTile(' in v3 and 'iconKind = "sunrise"' in v3)
check("月相盘重写为 Path 晨昏线", 'private fun MoonDisc(' in v3 and 'Path.combine' in v3 and 'iconKind = "moon"' in v3)
check("生活指数改为 2 列 LifeIndexTileV3", 'private fun LifeIndexGridV3(' in v3 and 'private fun LifeIndexTileV3(' in v3 and '生活建议' in v3)
check("预警卡改为渐变描边 AlertCardV3", 'private fun AlertCardV3(' in v3 and '"天气预警" + if (alert.type.isNotBlank())' in v3)
check("夜间背景不再调用重复月亮绘制", v3.count('drawMoonScene(') == 1 and '背景不再重复绘制月亮' in v3)

# 天气地图卡
check("地图卡使用 map 分区图标", 'WeatherSectionV3("天气地图"' in map_card and 'iconKind = "map"' in map_card)
check("地图空态为 142dp 紧凑省界预览", '.height(142.dp)' in map_card and 'provinces' in map_card)
check("地图空态含加载按钮与加载/失败文案", '加载全国天气地图' in map_card and '正在加载全国天气…' in map_card and '重新加载全国天气' in map_card)
check("地图页脚空态不再显示 更新 --:--", '全国 34 省市实时地图 · 点击地图或刷新按钮加载' in map_card and '更新 --:--' not in map_card)

# 预览截图
check("预览含天气数据卡下半截图且高度 1980dp", 'fun WeatherLowerTourScreenshot()' in preview and 'heightDp = 1980' in preview)
check("预览注入起始分区为 6（体感/湿度）", 'previewStartItemIndex = 6' in preview)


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