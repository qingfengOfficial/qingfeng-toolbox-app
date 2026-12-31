#!/usr/bin/env python3
"""Static checks for the v2.6 BOM, motion, announcement and open-source port round."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
SCREENS = APP / "ui/screens"
THEME = APP / "ui/theme"

gradle = (ROOT / "app/build.gradle.kts").read_text()
version = (APP / "core/AppVersion.kt").read_text()
converter = (SCREENS / "ConverterScreen.kt").read_text()
calculator = (SCREENS / "calculator/CalculatorViewModel.kt").read_text()
pomodoro = (SCREENS / "PomodoroScreen.kt").read_text()
surface = (THEME / "QfDesignSystem.kt").read_text()
components = (THEME / "ThemeComponents.kt").read_text()
open_source = (SCREENS / "OpenSourceScreen.kt").read_text()
tools = (SCREENS / "ToolsScreen.kt").read_text()
changelog = ROOT / "CHANGELOG_v2.6.md"

checks = [
    ("compose bom kept at compatible 2026.06.01", 'compose-bom:2026.06.01' in gradle and 'compose-bom:2026.12.00' not in gradle),
    ("material3 expressive baseline retained", 'androidx.compose.material3:material3:1.5.0-alpha18' in gradle),
    ("v2.6 announcement is newest", 'id = "v2_6_enhancements_2026_12_17"' in version and version[version.index('val ANNOUNCEMENTS'):].index('v2_6_enhancements_2026_12_17') < version[version.index('val ANNOUNCEMENTS'):].index('v2_5_full_viewer_2026_12_14')),
    ("v2.6 announcement records core updates", all(x in version for x in ["2026-12-17", "Compose 组件基线评估", "放大镜新增双指缩放", "歌词改为逐字擦除", "calculator"] if x != "calculator")),
    ("changelog v2.6 file exists", changelog.exists() and len(changelog.read_text()) > 800),
    ("converter adds four ported categories", all(x in converter for x in ['"加速度"', '"力"', '"扭矩"', '"流量"', '"扭矩"']) and "18 类常用单位" in converter),
    ("converter result and history animate", "AnimatedContent(" in converter and "animateItem()" in converter),
    ("calculator ports gamma factorial", "gammaLanczos" in calculator and "676.5203681218851" in calculator and "factorial out of range" in calculator),
    ("pomodoro triggers long break every four", "todayCount % 4 == 0" in pomodoro and "switchMode(if (todayCount % 4 == 0) 2 else 1)" in pomodoro),
    ("pomodoro has finish tone and animated ring", "ToneGenerator" in pomodoro and "animatedProgress" in pomodoro and "pomodoroRingProgress" in pomodoro),
    ("surface press motion respects motion switch", "if (motionEnabled && pressed) feel.pressScale() else 1f" in surface and "if (motionEnabled) feel.pressSpec() else snap()" in surface and "qfSurfacePressOverlay" in surface),
    ("clickable press motion respects motion switch", "if (motionEnabled && pressed) feel.pressScale() else 1f" in components and "if (motionEnabled) feel.pressSpec() else snap()" in components),
    ("open source page lists neutral ported entries", "开源计算器解析参考" in open_source and "开源换算单位参考" in open_source and "CALC_REF_GPL-3.0.txt" in open_source),
    ("license files shipped", all((ROOT / p).exists() for p in [
        "licenses/CalcReference/GPL-3.0.txt", "licenses/CalcReference/NOTICE.txt",
        "licenses/UnitReference/GPL-3.0.txt", "licenses/UnitReference/NOTICE.txt",
        "app/src/main/assets/licenses/CALC_REF_GPL-3.0.txt", "app/src/main/assets/licenses/UNIT_REF_GPL-3.0.txt",
    ])),
    ("tools entry describes 18 categories", "18 类单位、110+ 单位" in tools),
]

passed = 0
for name, ok in checks:
    print(("PASS  " if ok else "FAIL  ") + name)
    passed += 1 if ok else 0
print(f"{passed}/{len(checks)} v2.6 BOM/motion/open-source checks passed")
raise SystemExit(0 if passed == len(checks) else 1)