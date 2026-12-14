#!/usr/bin/env python3
"""Round269 iOS 2.0 系统控件静态审计。

不跑 Gradle。检查：
1. QfSwitch / QfSlider / QfDatePickerDialog 存在，且只在 iOS 分支接管外观。
2. app 模块不再直接导入 Material3 Switch / Slider；调用点走 Qf alias。
3. 三个日期页改用 QfDatePickerDialog，不再直接使用 Material DatePickerDialog。
4. iOS 深色首页、控件画廊和截图测试入口存在。
5. 关键尺寸与 iOS 语义 token 存在。
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
CONTROLS = JAVA / "ui/theme/QfIosControls.kt"
HOME = JAVA / "ui/HomeScreen.kt"
PREVIEW = JAVA / "ui/screens/DesignSystemPreviewScreen.kt"
SCREENSHOT = ROOT / "app/src/screenshotTest/kotlin/com/toolbox/allinone/ui/preview/GoogleThemeScreenshotTest.kt"
DATE_SCREENS = [
    JAVA / "ui/screens/BaziScreen.kt",
    JAVA / "ui/screens/CountdownScreen.kt",
    JAVA / "ui/screens/LifeToolsScreen.kt",
]

failures: list[str] = []


def need(path: Path, token: str, label: str) -> None:
    if not path.exists():
        failures.append(f"{label}：缺少文件 {path.relative_to(ROOT)}")
        return
    if token not in path.read_text(encoding="utf-8"):
        failures.append(f"{label}：未找到 {token!r}（{path.relative_to(ROOT)}）")


def main() -> None:
    controls = CONTROLS.read_text(encoding="utf-8") if CONTROLS.exists() else ""
    for token, label in [
        ("fun QfSwitch(", "QfSwitch 缺失"),
        ("fun QfSlider(", "QfSlider 缺失"),
        ("fun QfDatePickerDialog(", "QfDatePickerDialog 缺失"),
        ("fun QfIosDatePickerCard(", "QfIosDatePickerCard 缺失"),
        ("ThemeStyle.IOS", "缺少 iOS 分支"),
        ("width = 51.dp", "开关宽度不是 51dp"),
        ("height(31.dp)", "开关轨道高度不是 31dp"),
        ("size(27.dp)", "开关圆钮不是 27dp"),
        ("height = 44.dp", "开关触控高度不是 44dp"),
        ("height(28.dp)", "滑杆圆钮高度不是 28dp"),
        ("PageSize.Fixed(44.dp)", "日期滚轮行高不是 44dp"),
        ("contentPadding = PaddingValues(vertical = 88.dp)", "日期滚轮没有上下留白"),
        ("Role.Switch", "开关缺少 Switch 语义"),
        ("isDragging", "滑杆没有拖动放大状态"),
        ("yearRange", "日期选择器没有年份范围"),
    ]:
        if token not in controls:
            failures.append(f"{label}：QfIosControls.kt 未找到 {token!r}")

    if "ThemeStyle.IOS" not in controls or "MaterialSwitch(" not in controls:
        failures.append("QfSwitch 必须同时有 iOS 自绘和 Material 回退")
    if "VerticalPager(" not in controls:
        failures.append("QfDatePickerDialog 必须使用 VerticalPager 滚轮")

    for path in sorted(JAVA.rglob("*.kt")):
        if path == CONTROLS:
            continue
        text = path.read_text(encoding="utf-8")
        if re.search(r"^import androidx\.compose\.material3\.Switch$", text, re.M):
            failures.append(f"仍有 Material3 Switch 导入：{path.relative_to(ROOT)}")
        if re.search(r"^import androidx\.compose\.material3\.Slider$", text, re.M):
            failures.append(f"仍有 Material3 Slider 导入：{path.relative_to(ROOT)}")
        if "androidx.compose.material3.Switch(" in text:
            failures.append(f"仍有全限定 Switch 调用：{path.relative_to(ROOT)}")
        if "androidx.compose.material3.Slider(" in text:
            failures.append(f"仍有全限定 Slider 调用：{path.relative_to(ROOT)}")
        if re.search(r"(?<![\w.])Switch\s*\(", text) and "QfSwitch as Switch" not in text:
            failures.append(f"Switch 调用未走 Qf alias：{path.relative_to(ROOT)}")
        if re.search(r"(?<![\w.])Slider\s*\(", text) and "QfSlider as Slider" not in text:
            failures.append(f"Slider 调用未走 Qf alias：{path.relative_to(ROOT)}")

    for path in DATE_SCREENS:
        need(path, "QfDatePickerDialog(", "日期页未接入 QfDatePickerDialog")
        if re.search(r"(?<!Qf)DatePickerDialog\s*\(", path.read_text(encoding="utf-8")):
            failures.append(f"日期页仍有 Material DatePickerDialog：{path.relative_to(ROOT)}")

    need(HOME, "IosHomeDarkPreview", "缺少 iOS 深色首页预览")
    need(PREVIEW, "IosControlsPreview", "缺少 iOS 控件画廊预览")
    need(SCREENSHOT, "IosHomeDarkScreenshot", "缺少 iOS 深色首页截图测试")
    need(SCREENSHOT, "IosControlsScreenshot", "缺少 iOS 控件画廊截图测试")
    need(JAVA / "ui/theme/QfDesignSystem.kt", "RoundedCornerShape(14.dp)", "iOS 弹窗 14dp 圆角缺失")

    if failures:
        print("未通过：")
        for item in failures:
            print(" -", item)
        sys.exit(1)
    print("iOS 2.0 控件审计通过：QfSwitch / QfSlider / QfDatePickerDialog / 深色首页 / 控件画廊")


if __name__ == "__main__":
    main()
