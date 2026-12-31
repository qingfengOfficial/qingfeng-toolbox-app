#!/usr/bin/env python3
"""Round v38g: verify colormath advanced color spaces wiring."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
checks = []


def check(name, cond):
    checks.append((name, bool(cond)))
    print(("PASS: " if cond else "FAIL: ") + name)


def text(path):
    return path.read_text(encoding="utf-8")


gradle = text(ROOT / "app/build.gradle.kts")
check("依赖已声明 colormath 3.7.0", "com.github.ajalt.colormath:colormath:3.7.0" in gradle)

conv = text(APP / "color/ColorSpaceConverter.kt")
for token in ["RGB.from255", "toLAB", "toLCHab", "toOklch", "toXYZ", "toHCT", "normalizeHue", "labText", "lchText", "oklchText", "xyzText", "hctText"]:
    check(f"色彩转换接入 {token}", token in conv)

screen = text(APP / "ui/screens/ColorScreen.kt")
for token in ["ColorSpaceConverter", "advancedColors.labText", "advancedColors.lchText", "advancedColors.oklchText", "advancedColors.xyzText", "advancedColors.hctText", 'ColorCodeRow("Lab"', 'ColorCodeRow("LCH"', 'ColorCodeRow("OKLCH"', 'ColorCodeRow("XYZ"', 'ColorCodeRow("HCT"']:
    check(f"颜色工具界面接入 {token}", token in screen)

oss = text(APP / "ui/screens/OpenSourceScreen.kt")
check("开源合规页登记 Colormath", "Colormath 3.7.0" in oss and "ajalt/colormath" in oss)
notices = text(ROOT / "THIRD_PARTY_NOTICES.md")
check("第三方声明包含 Round v38g", "Round v38g" in notices and "colormath" in notices)
for lic in ["licenses/Colormath/MIT.txt", "app/src/main/assets/licenses/COLORMATH_MIT.txt"]:
    p = ROOT / lic
    check(f"许可文件存在且非空 {Path(lic).name}", p.is_file() and p.stat().st_size > 0)
check("色彩组件单元测试存在", (ROOT / "app/src/test/java/com/toolbox/allinone/color/ColorSpaceConverterTest.kt").is_file())
check("公告包含颜色工具更新", "颜色工具色彩空间" in text(APP / "core/AppVersion.kt"))
check("变更日志包含 Round v38g", "Round v38g" in text(ROOT / "CHANGELOG_v2.6.md"))

failed = [n for n, ok in checks if not ok]
print(f"\nRound v38g colormath: {len(checks) - len(failed)}/{len(checks)} PASS")
raise SystemExit(1 if failed else 0)