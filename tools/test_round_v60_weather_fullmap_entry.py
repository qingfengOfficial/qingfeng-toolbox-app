#!/usr/bin/env python3
"""v60 静态验收：天气全屏地图入口从地图卡片迁到主界面右上角动作组（不编译）。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
card = (JAVA / "ui/screens/WeatherMapCardV3.kt").read_text(encoding="utf-8")
screen = (JAVA / "ui/screens/WeatherScreenV3.kt").read_text(encoding="utf-8")
checks = [
    ("地图卡片不再接收 onOpenFullMap 参数", "onOpenFullMap" not in card),
    ("地图卡片不再含全屏地图按钮/文案", "FullMapCornerButton" not in card and "全屏地图" not in card),
    ("地图卡片保留天气地图标题与刷新/图层", 'WeatherSectionV3("天气地图"' in card and "刷新全国天气" in card),
    ("主界面顶部 Hero 接收 onOpenFullMap 回调", "onOpenFullMap: () -> Unit," in screen),
    ("全屏地图入口位于右上角圆形动作组", 'HeroCircleAction(onClick = onOpenFullMap)' in screen and 'Icons.Default.Map, "全屏地图"' in screen),
    ("Hero 调用处绑定 showWeatherMapFull", "onOpenFullMap = { showWeatherMapFull = true }," in screen),
    ("地图卡片调用处不再传 onOpenFullMap", "WeatherMapCardV3(" in screen and screen[screen.index("WeatherMapCardV3("):screen.index("HourlyTrendCardV3(")].count("onOpenFullMap") == 0),
    ("全屏地图浮层仍由 showWeatherMapFull 控制", "if (showWeatherMapFull)" in screen and "WeatherMapFullScreenV3(" in screen),
    ("入口点击目标满足 44dp 触控热区", ".size(44.dp)" in screen),
]
passed = 0
for i, (name, ok) in enumerate(checks, 1):
    print(f"[{'PASS' if ok else 'FAIL'}] {i:02d} {name}")
    passed += bool(ok)
print(f"\n{passed}/{len(checks)} passed")
raise SystemExit(0 if passed == len(checks) else 1)
