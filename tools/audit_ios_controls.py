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
MOTION = JAVA / "ui/theme/QfMochiMotion.kt"
THEME_COMPONENTS = JAVA / "ui/theme/ThemeComponents.kt"
DESIGN = JAVA / "ui/theme/QfDesignSystem.kt"
BUTTONS = JAVA / "ui/theme/QfButtons.kt"
NAV = JAVA / "ui/LiquidCapsuleNav.kt"
MAIN_SCREEN = JAVA / "ui/MainScreen.kt"
SETTINGS = JAVA / "ui/screens/SettingsScreen.kt"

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
    # R125：iOS 弹窗改用 QfShapes26.dialog（28dp 连续圆角），不再用旧 14dp 圆角。
    need(JAVA / "ui/theme/QfDesignSystem.kt", "QfShapes26.dialog", "iOS 弹窗连续 28dp 圆角缺失")
    need(CONTROLS, "0xFF0088FF", "iOS 系统蓝 tint 缺失")

    # R126：mochi-compose 0.7.0 弹簧档位 + 按压/开关/滑块/胶囊导航/设置分组列表。
    for token, label in [
        ("Page(0.42f, 1.00f)", "缺少 Page 弹簧档"),
        ("Present(0.42f, 0.86f)", "缺少 Present 弹簧档"),
        ("Pop(0.36f, 0.78f)", "缺少 Pop 弹簧档"),
        ("Control(0.34f, 0.86f)", "缺少 Control 弹簧档"),
        ("Settle(0.28f, 1.00f)", "缺少 Settle 弹簧档"),
        ("QuickSettle(0.16f, 1.00f)", "缺少 QuickSettle 弹簧档"),
        ("Bounce(0.34f, 0.55f)", "缺少 Bounce 弹簧档"),
        ("PressDown(0.22f, 0.62f)", "缺少 PressDown 弹簧档"),
        ("PressRelease(0.38f, 0.62f)", "缺少 PressRelease 弹簧档"),
        ("fun stiffness(response: Float): Float", "弹簧刚度公式缺失"),
        ("fun <T> qfMochiSpec(token: QfSpringToken)", "动效开关适配入口 qfMochiSpec 缺失"),
    ]:
        need(MOTION, token, label)
    for token, label in [
        ("draggable(", "QfSwitch 缺少水平拖动"),
        ("rememberDraggableState", "QfSwitch 缺少拖动状态"),
        ("rubberBandFraction(", "QfSwitch 缺少越界橡皮筋"),
        ("onDragStopped", "QfSwitch 缺少松手结算"),
        ("knobFraction.snapTo(dragDisplay)", "QfSwitch 松手未对齐当前位置"),
        ("QfMochiMotion.spec(QfSpringToken.Control, motionScale)", "QfSwitch 未用 Control 弹簧"),
        ("qfIosSliderTrackThickness", "QfSlider 拖动轨道加粗缺失"),
        ("trackThickness.toPx()", "QfSlider 轨道厚度未参与绘制"),
        ("qfIosSliderThumbElevation", "QfSlider 拖动抬升阴影缺失"),
        ("qfMochiSpec(QfSpringToken.Bounce)", "QfSliderThumb 未用 Bounce 弹簧"),
    ]:
        need(CONTROLS, token, label)
    for token in ("QfSpringToken.PressDown", "QfSpringToken.PressRelease"):
        need(THEME_COMPONENTS, token, f"qfClickable 未用 {token}")
        need(DESIGN, token, f"QfSurface 未用 {token}")
    need(THEME_COMPONENTS, "fun Modifier.qfPressScale(", "Material 按钮按压缩放 qfPressScale 缺失")
    need(BUTTONS, "qfPressScale(source", "QfButton 系列未接入按压缩放")
    need(NAV, "Animatable((tabW * selectedIndex).value)", "胶囊导航指示块未改 Animatable")
    need(NAV, "QfSpringToken.Pop", "胶囊导航未用 Pop 弹簧")
    need(NAV, "indicatorOffset.velocity", "胶囊导航缺少速度拉伸")
    need(MAIN_SCREEN, "QfSpringToken.Page", "根 Tab 转场未用 Page 弹簧")
    need(MAIN_SCREEN, "tabSwitchSpec", "根 Tab 转场缺少共享弹簧规格")
    # R130：设置页分组卡/行/开关改由组件库组件承担（MochiListCard 自带连续圆角分组卡、MochiListRow 自带按压反馈）
    need(SETTINGS, "MochiMaterialTheme(useMochiControls = true)", "设置页缺少组件库主题桥")
    need(SETTINGS, "MochiListCard(", "SettingsCard 未改用组件库分组卡")
    need(SETTINGS, "MochiListRow(", "SettingsItem 未改用组件库列表行")
    need(SETTINGS, "MochiSwitchControl(", "SettingsSwitch 未改用组件库开关")
    need(SETTINGS, "QfShapes26.small", "设置行图标块缺少 26dp 连续圆角")

    if failures:
        print("未通过：")
        for item in failures:
            print(" -", item)
        sys.exit(1)
    print("iOS 2.0 控件与 R126 动效审计通过：QfSwitch / QfSlider / QfDatePickerDialog / mochi 弹簧 / 胶囊导航 / 分组设置列表")


if __name__ == "__main__":
    main()
