#!/usr/bin/env python3
"""Round v37 静态回归：Shimmer 依赖、骨架屏、波浪进度与顶栏统一。"""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"

def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")

checks = []
def check(name: str, cond: bool):
    checks.append((name, bool(cond)))

gradle = read(ROOT / "app/build.gradle.kts")
check("引入 compose-shimmer 1.5.0 依赖", 'com.valentinilk.shimmer:compose-shimmer:1.5.0' in gradle)

shimmer = read(APP / "ui/theme/QfShimmer.kt")
check("骨架屏使用 rememberShimmer 与 shimmer 修饰符", "rememberShimmer(shimmerBounds = ShimmerBounds.Window)" in shimmer and "Modifier.shimmer(activeShimmer)" in shimmer)
check("关闭动效退回静态占位", "if (motionEnabled) Modifier.shimmer(activeShimmer) else Modifier" in shimmer)
check("提供通用列表骨架屏", "fun QfSkeletonList(" in shimmer and "QfSurface(modifier = Modifier.fillMaxWidth())" in shimmer)

for name in ["StatisticsScreen.kt", "DataCenterScreen.kt", "GlobalSearchScreen.kt", "AppSearchScreen.kt"]:
    src = read(APP / "ui/screens" / name)
    check(f"{name} 加载态接入骨架屏", "QfSkeletonList(" in src)

wavy_files = {
    "filetools/BatchTaskScreen.kt": "QfWavyProgress(",
    "filetools/ConversionTaskScreen.kt": "QfWavyProgress(",
    "filetools/FileShareUi.kt": "QfWavyLoadingProgress(",
    "filetools/cloud/CloudDriveScreen.kt": "QfWavyProgress(",
    "media/MusicDownloadScreen.kt": "waving = false",
    "media/VideoDownloadQueue.kt": "QfWavyLoadingProgress(",
    "media/videotools/VideoToolkitScreen.kt": "QfWavyProgress(",
    "devtools/ApiDebuggerScreen.kt": "QfWavyLoadingProgress(",
    "ui/screens/QuickToolPickerScreen.kt": "waving = full",
}
for rel, token in wavy_files.items():
    check(f"{rel} 接入波浪进度", token in read(APP / rel) and "LinearProgressIndicator(" not in read(APP / rel))

for rel, title in {
    "filetools/FileBrowserScreen.kt": "双窗口文件浏览",
    "filetools/FileCleanerScreen.kt": "垃圾清理",
    "filetools/FileToolsScreen.kt": "文件与文档",
    "filetools/ImageToolboxScreen.kt": "图片工具箱",
    "filetools/PdfToolboxScreen.kt": "PDF 工具箱",
    "ui/screens/PhoneLabScreen.kt": "手机检测",
}.items():
    src = read(APP / rel)
    check(f"{rel} 改用卡片式返回顶栏", "QfTopAppBarBack(" in src and f'title = "{title}"' in src and "            TopAppBar(" not in src)

oss = read(APP / "ui/screens/OpenSourceScreen.kt")
check("开源合规页登记 Compose Shimmer", 'OssItem("Compose Shimmer", "Apache-2.0"' in oss and "valentinilk/compose-shimmer" in oss)

preview = read(APP / "ui/screens/DesignSystemPreviewScreen.kt")
check("设计预览展示微光骨架屏", "QfShimmerPlaceholder(" in preview)

version = read(APP / "core/AppVersion.kt")
check("公告记录依赖组件与 UI 增强", "依赖组件与全面 UI 增强" in version and "Compose Shimmer" in version)
check("版本保持 2.6 / 26", 'NAME = "2.6"' in version and "CODE = 26" in version)
changelog = ROOT / "CHANGELOG_v2.6.md"
check("CHANGELOG 记录本轮", changelog.exists() and "依赖组件引入与全面 UI 增强" in read(changelog))
check("新增代码不含第三方品牌名", not any(b in shimmer + preview for b in ["Voyage", "voyages", "MeloX", "Moodist"]))

passed = sum(1 for _, ok in checks if ok)
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"\n{passed}/{len(checks)} passed")
sys.exit(0 if passed == len(checks) else 1)
