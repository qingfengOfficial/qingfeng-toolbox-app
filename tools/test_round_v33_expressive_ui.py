#!/usr/bin/env python3
"""Round v33 静态回归：Material 3 Expressive 新组件接入。"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")

checks = []
def check(name: str, cond: bool):
    checks.append((name, bool(cond)))

theme = read(APP / "ui/theme/Theme.kt")
check("主题接入 MaterialExpressiveTheme", "import androidx.compose.material3.MaterialExpressiveTheme" in theme and "MaterialExpressiveTheme(" in theme)
check("全局注入 Expressive 弹簧动效", "MotionScheme.expressive()" in theme and "QfExpressiveMotionScheme" in theme)
check("关闭动效时退回标准动效", "MotionScheme.standard()" in theme and "if (motionEnabled) QfExpressiveMotionScheme else QfStandardMotionScheme" in theme)
check("主题入口声明 Expressive 实验注解", "@OptIn(ExperimentalMaterial3ExpressiveApi::class)\n@Composable\nfun ToolboxTheme" in theme)

exp = APP / "ui/theme/QfExpressiveComponents.kt"
check("新组件文件存在", exp.exists())
if exp.exists():
    e = read(exp)
    check("形状形变加载指示器", "fun QfLoadingMark(" in e and "LoadingIndicator(" in e)
    check("确定进度波浪条支持停波", "fun QfWavyProgress(" in e and "amplitude = { if (waving) 1f else 0f }" in e)
    check("不确定进度波浪条", "fun QfWavyLoadingProgress(" in e and "LinearWavyProgressIndicator(" in e)
    check("空态几何光晕插图", "fun QfExpressiveEmptyArt(" in e and "rememberInfiniteTransition" in e and "rotate(rotation" in e)
    check("空态插图尊重动效开关", "if (motionEnabled) 360f else 0f" in e)

feature = read(APP / "ui/theme/FeatureUi.kt")
check("分段控件改用连接式按钮组", "ButtonGroup(" in feature and "ToggleButton(" in feature)
check("选中态使用胶囊形变", "connectedButtonCheckedShape" in feature and "connectedLeadingButtonShapes" in feature and "connectedTrailingButtonShapes" in feature)
check("分段控件保留多选项滚动回退", "items.size <= 4" in feature and "horizontalScroll(rememberScrollState())" in feature)
check("分段控件触控高度 44dp", "heightIn(min = 44.dp)" in feature)

product = read(APP / "ui/theme/QfProductUi.kt")
check("加载面板改用 Expressive 加载器", "QfLoadingMark(" in product and "CircularProgressIndicator" not in product)
check("空面板改用 Expressive 插图", "QfExpressiveEmptyArt(" in product and "正在准备内容，请稍候" in product)
check("指标图标容器增加描边层次", "border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))" in product)

studio = read(APP / "ui/screens/ThemeStudioScreen.kt")
check("主题工作室演示进度改用波浪条", "QfWavyProgress(" in studio and "LinearProgressIndicator(progress = 0.72f" not in studio)

settings = read(APP / "ui/screens/SettingsScreen.kt")
check("设置页风格名称中性化", "iOS 风格" not in settings and "Google 风格" not in settings and "圆角卡片" in settings and "清朗风格" in settings)

version = read(APP / "core/AppVersion.kt")
check("公告记录新组件更新", "Material 3 Expressive" in version and "连接式按钮组" in version)
check("版本仍冻结为 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
changelog = ROOT / "CHANGELOG_v2.6.md"
check("CHANGELOG 记录本轮", changelog.exists() and "Material 3 Expressive 新组件接入" in read(changelog))

passed = sum(1 for _, ok in checks if ok)
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)