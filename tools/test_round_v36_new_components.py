#!/usr/bin/env python3
"""Round v36 静态回归：悬浮工具条、分体按钮与容器式形变加载器。"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")

checks = []
def check(name: str, cond: bool):
    checks.append((name, bool(cond)))

exp = read(APP / "ui/theme/QfExpressiveComponents.kt")
check("封装 HorizontalFloatingToolbar", "HorizontalFloatingToolbar(" in exp and "fun QfFloatingToolbar(" in exp)
check("悬浮工具栏统一容器色与投影", "standardFloatingToolbarColors(" in exp and "expandedShadowElevation = 6.dp" in exp)
check("封装 SplitButtonLayout 分体按钮", "SplitButtonLayout(" in exp and "fun QfSplitButton(" in exp)
check("分体按钮含下拉菜单与禁用态", "DropdownMenu(expanded = expanded" in exp and "enabled = item.enabled" in exp)
check("封装 ContainedLoadingIndicator", "ContainedLoadingIndicator(" in exp and "fun QfContainedLoadingMark(" in exp)
check("加载器显式使用 MaterialShapes 多边形", "MaterialShapes.Cookie4Sided" in exp and "MaterialShapes.Cookie9Sided" in exp)

browser = read(APP / "filetools/FileBrowserScreen.kt")
check("文件浏览多选栏接入悬浮工具条", "QfFloatingToolbar(modifier = Modifier.fillMaxWidth())" in browser)
check("多选栏保留全部七项操作与横向滚动", all(x in browser for x in ["复制", "移动", "删除", "重命名", "分享", "压缩", "属性"]) and "horizontalScroll(rememberScrollState())" in browser)
check("多选操作项保留禁用透明度", "if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)" in browser)

theme = read(APP / "ui/screens/ThemeStudioScreen.kt")
check("主题工作室保存使用 FeelCurve 分区保存按钮", "QfSplitSaveButton(" in theme and 'label = "保存方案"' in theme)
check("分体按钮下拉支持保存并立即应用", "保存并立即应用" in theme and "saveCurrentProfile(true)" in theme)
check("方案名称输入框整行显示", "modifier = Modifier.fillMaxWidth(),\n                            label = { Text(\"方案名称\") }" in theme)

product = read(APP / "ui/theme/QfProductUi.kt")
check("通用加载面板改用容器式加载器", "QfContainedLoadingMark(modifier = Modifier.size(44.dp))" in product)

preview = read(APP / "ui/screens/DesignSystemPreviewScreen.kt")
check("预览页展示新组件", "悬浮工具栏与分体按钮" in preview and "QfSplitButton(" in preview and "QfFloatingToolbar(" in preview)

version = read(APP / "core/AppVersion.kt")
check("公告记录悬浮组件更新", "悬浮组件与分体按钮" in version and "保存并立即应用" in version)
check("版本保持 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
changelog = ROOT / "CHANGELOG_v2.6.md"
check("CHANGELOG 记录本轮", changelog.exists() and "悬浮工具条、分体按钮与容器式形变加载器" in read(changelog))
check("新增文案不含第三方品牌名", not any(b in exp + browser + theme + preview for b in ["Voyage", "voyages", "MeloX", "Moodist"]))

passed = sum(1 for _, ok in checks if ok)
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)
