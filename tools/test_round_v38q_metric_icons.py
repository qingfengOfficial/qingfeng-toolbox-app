#!/usr/bin/env python3
"""Round v38q/v38r 静态回归：天气页卡片图标改为无边框柔光晕 + 统一 24 网格线性图标（定型版）。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

checks = []


def check(name: str, cond: bool):
    checks.append((name, bool(cond)))


v3 = (APP / "ui/screens/WeatherScreenV3.kt").read_text(encoding="utf-8")
glyph_start = v3.find("private fun MetricGlyphV3(")
glyph_end = v3.find("// ================= 手绘精致天气图标", glyph_start)
glyph = v3[glyph_start:glyph_end] if glyph_start >= 0 and glyph_end > glyph_start else ""
badge_start = v3.find("private fun AccentHaloBadge(")
badge_end = v3.find("private fun WeatherCardContainerV3(", badge_start)
badge = v3[badge_start:badge_end] if badge_start >= 0 and badge_end > badge_start else ""
life_start = v3.find("private fun LifeIconV3(")
life_end = v3.find("// ================= 生活指数卡", life_start)
life = v3[life_start:life_end] if life_start >= 0 and life_end > life_start else ""
tip_start = v3.find("private fun WeatherTipGlassCard(")
tip_end = v3.find("// ================= 24 小时趋势卡", tip_start)
tip = v3[tip_start:tip_end] if tip_start >= 0 and tip_end > tip_start else ""
alert_start = v3.find("private fun AlertCardV3(")
alert_end = v3.find("// ================= 收藏城市快速切换", alert_start)
alert = v3[alert_start:alert_end] if alert_start >= 0 and alert_end > alert_start else ""
tile_start = v3.find("private fun LifeIndexTileV3(")
tile_end = v3.find("// ================= 预警卡", tile_start)
tile = v3[tile_start:tile_end] if tile_start >= 0 and tile_end > tile_start else ""

# ---- 徽章容器：去掉方框底板，只留径向柔光晕 ----
check("徽章改为 AccentHaloBadge 径向柔光晕", "private fun AccentHaloBadge(" in badge and "Brush.radialGradient(" in badge)
check("光晕三段透明度 .24 → .09 → 透明", "accent.copy(alpha = .24f), accent.copy(alpha = .09f), Color.Transparent" in badge)
check("徽章区域已无 .clip/.border/.background 方形底板", all(tok not in badge for tok in [".clip(", ".border(", ".background("]))
check("图标占比提升到 0.78", "MetricGlyphV3(kind, Modifier.size(size * 0.78f))" in badge)

# ---- 统一 24 网格线框语言 ----
kinds = ["feels", "humidity", "visibility", "pressure", "wind", "uv", "aqi", "hourly", "calendar", "map", "sunrise", "moon", "life"]
check("13 种卡片图标全部实现", all(f'"{k}" -> {{' in glyph for k in kinds))
check("统一 24 网格归一化坐标", "val u = size.minDimension / 24f" in glyph and "val ox = (size.width - 24f * u) / 2f" in glyph and "val oy = (size.height - 24f * u) / 2f" in glyph)
check("统一圆头线框辅助函数（ln/ring/stroke/arc）", all(tok in glyph for tok in ["fun ln(", "fun ring(", "fun stroke(", "fun arc(", "StrokeCap.Round", "StrokeJoin.Round"]))
check("主题色取自 metricAccent 且不再使用大面积填充渐变", "val tint = metricAccent(kind)" in glyph and "Brush." not in glyph)

# ---- 逐图标要点 ----
check("体感：单轮廓温度计一体化圆弧 + 水银柱 + 两档刻度", "val thermo = Path().apply {" in glyph and "arcTo(androidx.compose.ui.geometry.Rect(o(8.6f, 13.8f), o(15.4f, 20.6f)), -47.4f, 274.8f, false)" in glyph and "dot(12f, 17.2f, 1.35f)" in glyph and "ln(16.7f, 6.8f, 18.8f, 6.8f" in glyph)
check("湿度：水滴单轮廓 + 内侧高光弧", "val drop = Path().apply {" in glyph and "val gloss = Path().apply {" in glyph and "stroke(gloss, w = 1.7f, a = .72f)" in glyph)
check("能见度：杏仁眼轮廓 + 虹膜环 + 瞳孔实心点", "val eye = Path().apply {" in glyph and "ring(12f, 12f, 3.15f, w = 2.05f)" in glyph and "dot(12f, 12f, 1.15f)" in glyph)
check("气压：开口表盘弧 + 三处外刻度 + 指针 + 轴心点", "arc(12f, 12.3f, 8.0f, 140f, 260f, w = 2.1f)" in glyph and "listOf(140f, 270f, 400f)" in glyph and "ln(12f, 12.3f, 15.6f, 7.7f, w = 2.15f)" in glyph)
check("风：三条水平线 + 三处回卷", all(tok in glyph for tok in ["ln(3.0f, 6.8f, 10.4f, 6.8f", "arc(10.4f, 4.4f, 2.4f, 90f, 260f", "ln(1.8f, 12.0f, 17.6f, 12.0f", "arc(17.6f, 8.8f, 3.2f, 90f, 265f", "arc(13.8f, 19.8f, 2.6f, -90f, 265f"]))
check("紫外线：八道对称日芒 + 日核圆环 + 淡填充", "for (i in 0 until 8)" in glyph and "i * 45.0 - 90.0" in glyph and "drawCircle(tint.copy(alpha = .16f), 4.0f * u" in glyph)
check("空气质量：圆环 + 叶片轮廓 + 叶脉", "ring(12f, 12f, 8.9f, w = 1.95f, a = .92f)" in glyph and "val leaf = Path().apply {" in glyph and "ln(9.2f, 14.8f, 13.8f, 10.2f, w = 1.7f, a = .85f)" in glyph)
check("24 小时：极简时钟（圆环 + 两针 + 轴心点）", "ring(12f, 12f, 8.7f, w = 2.1f)" in glyph and "ln(12f, 12f, 12f, 7.1f, w = 2.1f)" in glyph and "ln(12f, 12f, 15.8f, 13.9f, w = 2.1f)" in glyph)
check("未来天气：圆角日历框 + 双挂环 + 分隔线 + 三点", "drawRoundRect(" in glyph and "ln(8.4f, 2.9f, 8.4f, 7.2f" in glyph and "ln(4.3f, 10.2f, 19.7f, 10.2f" in glyph and "dot(12f, 14.8f, 1.15f)" in glyph)
check("天气地图：折叠地图 + 镂空定位针", "val mapShape = Path().apply {" in glyph and "Path.combine(PathOperation.Difference, pin, hole)" in glyph)
check("日出日落：地平线 + 半日弧 + 五道扇形光芒", "ln(2.6f, 18.4f, 21.4f, 18.4f, w = 2.15f)" in glyph and "arc(12f, 18.4f, 4.9f, 180f, 180f, w = 2.1f)" in glyph and "listOf(-150f, -120f, -90f, -60f, -30f)" in glyph)
check("月相：布尔差集月牙 + 四角星芒 + 伴星点", "Path.combine(PathOperation.Difference, outer, cut)" in glyph and "val sparkle = Path().apply {" in glyph and "dot(20.4f, 10.6f, .85f, .7f)" in glyph)
check("生活指数卡头：叶片轮廓 + 主脉 + 叶柄", "val leaf = Path().apply {" in glyph and "val vein = Path().apply {" in glyph and "ln(4.8f, 19.0f, 3.0f, 20.8f, w = 1.9f)" in glyph)

# ---- 其他功能卡片同步统一 ----
check("生活指数线性子图标：24 网格 + 主题色 + 无渐变", "val tint = lifeAccent(name)" in life and "val u = size.minDimension / 24f" in life and "Brush." not in life and "drawPath(star, tint)" in life)
check("生活指数 9 类图标分支齐全", all(tok in life for tok in ["穿衣", "防晒", "旅游", "运动", "钓鱼", "洗车", "过敏", "感冒", "舒适"]))
check("生活指数子项改为光晕 + 线性图标（无方框）", "AccentHaloBadge(accent, 36.dp)" in tile and "LifeIconV3(item.name, Modifier.size(26.dp))" in tile and "iconShape" not in tile)
check("实时提示卡改为光晕 + 线性图标（去除 Material 方框图标）", "AccentHaloBadge(accent, 36.dp)" in tip and 'MetricGlyphV3(if (tip.contains("雨")) "humidity" else "uv", Modifier.size(28.dp))' in tip and "Icons.Default.WbSunny" not in tip and "iconShape" not in tip)
check("天气预警卡改为线性三角感叹号 + 光晕（去除实心方框）", "WarningGlyphV3" in v3 and "AccentHaloBadge(accent, 36.dp)" in alert and "WarningGlyphV3(accent, Modifier.size(28.dp))" in alert and "WarningAmber" not in alert and "iconShape" not in alert)
check("整页不再残留 12dp 圆角方形图标底板", "val iconShape = RoundedCornerShape(12.dp)" not in v3 and v3.count("iconShape") == 0)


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