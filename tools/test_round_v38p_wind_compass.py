#!/usr/bin/env python3
"""Round v38p 静态回归：天气页风向风力指针与罗盘仪表重做。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

checks = []


def check(name: str, cond: bool):
    checks.append((name, bool(cond)))


v3 = (APP / "ui/screens/WeatherScreenV3.kt").read_text(encoding="utf-8")

# ---- 卡片结构与数据解析 ----
check("风向风力卡仍使用独立卡片与 168dp 行高", 'private fun WindCardV3(' in v3 and 'WindCardV3(data.current, Modifier.weight(1f).height(168.dp))' in v3)
check("风向风力卡接入新罗盘与风级条", 'WindCompassV3(pointerAngle.value, Modifier.size(98.dp))' in v3 and 'WindForceBarV3(scale, accent, Modifier.weight(1f).height(5.dp))' in v3)
check("风级从 windScale 解析并支持按风速回退", 'private fun windScaleFrom(text: String, speedKmh: Double): Int' in v3 and 'Regex("\\\\d+")' in v3 and 'speedKmh < 12 -> 3' in v3 and 'speedKmh < 103 -> 11' in v3)
check("风级中文名映射完整", all(x in v3 for x in ['0 -> "无风"', '3 -> "微风"', '6 -> "强风"', '9 -> "烈风"', 'else -> "飓风"']))
check("头部使用状态胶囊显示风级", 'val pillText = current.windScale.ifBlank { "${scale}级" }' in v3 and 'MetricStatusPill(pillText, levelAccent)' in v3)
check("高风级胶囊与风级条切换警示色", 'scale >= 8 -> Color(0xFFFF9F6B)' in v3 and 'scale >= 6 -> Color(0xFFFFD166)' in v3)
check("底部风级条两侧显示风名与量程", 'Text(windForceName(scale), color = Color.White.copy(.52f)' in v3 and 'Text("0–12", color = accent.copy(alpha = .82f)' in v3)

# ---- 罗盘仪表 ----
check("新增风向罗盘组件 WindCompassV3", 'private fun WindCompassV3(angleDeg: Float, modifier: Modifier = Modifier)' in v3)
check("罗盘为 48 根细刻度（每 7.5°）", 'for (i in 0 until 48)' in v3 and 'i * 7.5 - 90.0' in v3)
check("罗盘含 24 点外圈虚线轨与玻璃径向表盘", 'for (i in 0 until 24)' in v3 and 'Color(0xFF1D4C68).copy(alpha = .82f)' in v3 and 'Color(0xFF0A2337).copy(alpha = .94f)' in v3)
check("罗盘四方位字 北东南西 独立绘制", 'listOf("北" to 0f, "东" to 90f, "南" to 180f, "西" to 270f)' in v3)
check("指针指向处有外环高亮弧", 'angleDeg - 90f - 21f, 42f' in v3 and 'Stroke(5.dp.toPx()' in v3 and 'Stroke(2.dp.toPx()' in v3)
check("指针为浅色主叶片+深色尾翼双色结构", 'val pointer = Path().apply {' in v3 and 'val tail = Path().apply {' in v3 and 'cubicTo(' in v3 and 'Color(0xFF123B50)' in v3)
check("主指针带白→冰青→薄荷渐变与中心脊线", 'listOf(Color.White, ice, accent, Color(0xFF17997A))' in v3 and 'Color.White.copy(alpha = .55f)' in v3)
check("指针带投影与中心轴双层环", 'pointerShadow' in v3 and 'tailShadow' in v3 and 'drawCircle(Color(0xFF0A2436)' in v3)
check("指针保留最短路径弹簧旋转动画", 'var delta = (t - cur) % 360f' in v3 and 'if (delta > 180f) delta -= 360f' in v3 and 'DampingRatioMediumBouncy' in v3)

# ---- 蒲福风级条 ----
check("新增 13 格蒲福风级分段条", 'private fun WindForceBarV3(' in v3 and 'val n = 13' in v3 and 'val active = i <= scale' in v3)
check("风级条按等级青→琥珀→橙红分段配色", all(x in v3 for x in ['Color(0xFFFF7E6B)', 'Color(0xFFFFA45C)', 'Color(0xFFFFD166)', 'Color(0xFF7CE3C3)']))


def main():
    failed = 0
    for name, ok in checks:
        print(("PASS " if ok else "FAIL ") + name)
        if not ok:
            failed += 1
    print(f"{len(checks) - failed}/{len(checks)} passed")
    raise SystemExit(1 if failed else 0)


if __name__ == "__main__":
    main()