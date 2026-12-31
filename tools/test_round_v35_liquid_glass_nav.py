#!/usr/bin/env python3
"""Round v35 静态回归：液态玻璃胶囊导航真实模糊与光学层。"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")

checks = []
def check(name: str, cond: bool):
    checks.append((name, bool(cond)))

main = read(APP / "ui/MainScreen.kt")
check("页面内容登记为 Haze 模糊源", "Modifier.haze(" in main and "state = qfHazeState" in main)
check("仅玻璃胶囊导航启用内容模糊源", "showBottomChrome && navStyle == NavigationStyle.GLASS && qfHazeState != null" in main)
check("Haze 源仅在根 Tab 壳层显示时启用", "showBottomChrome" in main)

nav = read(APP / "ui/LiquidCapsuleNav.kt")
check("胶囊应用 hazeChild 裁剪模糊", "hazeChild(state = hazeState, shape = shape)" in nav)
check("玻璃光学层使用 Canvas 绘制", "Canvas(Modifier.matchParentSize())" in nav)
check("镜面高光跟随选中项偏移", "lensCenter = Offset((animOffset + hPad + tabW / 2).toPx()" in nav)
check("存在环境折光斑与底部反射", "环境折光斑" in nav and "drawOval(" in nav)
check("外壳使用渐变折射边", "Brush.linearGradient(" in nav and "width = 1.1.dp" in nav)
check("内沿细高光与选中胶囊顶光", "padding(1.25.dp)" in nav and "镜面顶光" in nav)
check("支持模糊设备降低底色遮盖", "glassBrush(isDark, blurAvailable, glassStrength)" in nav and "if (blurAvailable) 0.56f else 0.88f" in nav)
check("无模糊设备自动兜底", "blurAvailable" in nav and "0.88f" in nav)
check("非玻璃主题不被光学层覆盖", "glassChrome = !isVoyage && !isIos && !isGoogle" in nav and "if (glassChrome) {" in nav)
check("填充布局导入已补齐", "import androidx.compose.foundation.layout.fillMaxWidth" in nav)

version = read(APP / "core/AppVersion.kt")
check("公告记录液态玻璃导航重做", "液态玻璃胶囊导航重做" in version and "镜面高光" in version)
check("版本保持 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
changelog = ROOT / "CHANGELOG_v2.6.md"
check("CHANGELOG 记录本轮", changelog.exists() and "液态玻璃胶囊导航重做" in read(changelog))

passed = sum(1 for _, ok in checks if ok)
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)