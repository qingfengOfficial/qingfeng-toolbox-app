#!/usr/bin/env python3
"""Round v34 静态回归：胶囊导航动效、卡片柔光、连接式按钮与设计预览深化。"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")

checks = []
def check(name: str, cond: bool):
    checks.append((name, bool(cond)))

nav = read(APP / "ui/LiquidCapsuleNav.kt")
check("导航选中图标弹性放大", "capsuleNavIconScale" in nav and "1.10f" in nav and "graphicsLayer" in nav)
check("导航标签透明度过渡", "capsuleNavLabelAlpha" in nav and "alpha = labelAlpha" in nav)
check("导航切换轻触感", "LocalHapticFeedback" in nav and "HapticFeedbackType.TextHandleMove" in nav)
check("导航选中层渐变与描边", "brush = when" in nav and "SolidColor" in nav and "0.7.dp" in nav)
check("导航外壳顶部细高光", "细高光" in nav and "Brush.horizontalGradient" in nav)
check("导航遵循动效开关", "if (motionEnabled) spring(" in nav and "else snap()" in nav and "if (motionEnabled) haptics" in nav)

design = read(APP / "ui/theme/QfDesignSystem.kt")
check("卡片新增顶部柔光层", "sheenAlpha" in design and "顶部柔光" in design and "startY = 0f" in design)
check("暖纸与圆角卡片保持纯平面", "ThemeStyle.IOS, ThemeStyle.VOYAGE -> 0f" in design)

studio = read(APP / "ui/screens/ThemeStudioScreen.kt")
check("主题导入导出使用连接式按钮组", "ButtonGroup(" in studio and "connectedLeadingButtonShape" in studio and "connectedTrailingButtonShape" in studio)
check("导入导出带图标与均分宽度", "Icons.Default.FileDownload" in studio and "Icons.Default.FileUpload" in studio and "modifier = Modifier.weight(1f)" in studio)
check("主题工作室声明 Expressive 实验注解", "ExperimentalMaterial3ExpressiveApi::class" in studio)

preview = read(APP / "ui/screens/DesignSystemPreviewScreen.kt")
check("设计预览新增 Expressive 组件卡片", "Expressive 新组件" in preview)
check("设计预览展示四类新组件", all(x in preview for x in ["QfSegmentedTabs(", "QfLoadingMark(", "QfWavyProgress(", "QfExpressiveEmptyArt("]))
check("设计预览分段切换有交互反馈", "demoSegment" in preview and "已切换到" in preview)

version = read(APP / "core/AppVersion.kt")
check("公告记录导航与卡片深化", "底部玻璃胶囊导航升级" in version and "设计规范预览新增" in version)
check("版本保持 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
changelog = ROOT / "CHANGELOG_v2.6.md"
check("CHANGELOG 记录本轮", changelog.exists() and "导航动效、卡片柔光与组件展示深化" in read(changelog))

passed = sum(1 for _, ok in checks if ok)
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)