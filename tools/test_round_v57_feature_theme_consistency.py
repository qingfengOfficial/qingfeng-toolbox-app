#!/usr/bin/env python3
"""v57 静态验收：功能内自有主题统一（不编译）。

- 视频中心/短剧/云端影视源弹窗统一走视频自有配色；
- 阅读换源更新页回到阅读暖纸主题与阅读顶部栏；
- 其余全局页面不再残留原生 TopAppBar，全部走 Qf 顶栏；
- 云枢局域网共享正文卡片统一走 QfSurface。
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
checks = []


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


def check(name: str, cond: bool) -> None:
    checks.append((name, bool(cond)))


# 视频自有主题
check("视频中心配色开放为模块内可见", "internal fun videoColorScheme(isDark: Boolean)" in read("media/VideoCenterScreen.kt"))
check("新增视频主题作用域并注入视频配色", "internal fun VideoThemeScope(" in read("media/VideoTheme.kt")
      and "colorScheme = videoColorScheme(dark)" in read("media/VideoTheme.kt")
      and "VideoThemeScope(LocalThemeDark.current, content)" in read("media/VideoTheme.kt"))
check("云端影视源提醒弹窗包裹视频主题", "VideoThemeScope {\n    AlertDialog(" in read("media/VideoCloudSourcesUi.kt"))
short = read("media/VideoShortDramaScreen.kt")
check("短剧上线提醒弹窗包裹视频主题", "if (showReleasedDialog) {\n        VideoThemeScope {" in short)
check("短剧选集面板包裹视频主题", "VideoThemeScope {\n        ModalBottomSheet(" in short)

# 阅读自有主题
hub = read("reader/ReaderHubScreen.kt")
check("阅读配色/背景/顶部栏开放给模块内复用",
      "internal fun readerColorScheme(isDark: Boolean)" in hub
      and "internal fun readerBackgroundColors(isDark: Boolean)" in hub
      and "internal fun ReaderHubTopBar(" in hub)
center = read("reader/ReaderSourceCenterScreen.kt")
check("阅读换源更新页包裹阅读暖纸配色", "ReaderHubTheme {" in center)
check("阅读换源更新页使用阅读暖纸渐变背景", "Brush.verticalGradient(readerBackgroundColors(isDark))" in center)
check("阅读换源更新页使用阅读顶部栏", "ReaderHubTopBar(" in center and "QfTopAppBar" not in center)
check("阅读换源更新页卡片使用 18dp 暖纸圆角", "shape = RoundedCornerShape(18.dp)" in center and "QfSurface(" not in center)

# 全局页面 TopAppBar 统一
raw_topbars = []
for p in APP.rglob("*.kt"):
    rel = p.relative_to(APP).as_posix()
    if rel.startswith("ui/theme/"):
        continue
    for line in p.read_text(encoding="utf-8", errors="ignore").splitlines():
        s = line.strip()
        if s.startswith("//") or s.startswith("*"):
            continue
        if ("TopAppBar(" in s and "QfTopAppBar(" not in s and "fun " not in s):
            raw_topbars.append(f"{rel}: {s}")
check("屏幕层不再残留原生 TopAppBar", not raw_topbars)

# 云枢局域网共享卡片
cloud = read("filetools/cloudlan/CloudLanShareScreen.kt")
check("云枢局域网共享正文卡片统一 QfSurface", cloud.count("QfSurface(") >= 9
      and "Card(" not in cloud and "surfaceContainerHigh" not in cloud)
check("云枢局域网共享顶栏走 QfTopAppBarBack", "QfTopAppBarBack(" in cloud)

# 审计脚本
check("功能主题审计脚本存在", (ROOT / "tools/audit_feature_themes.py").exists())
check("版本号仍为 2.6 / 26", 'versionName = "2.6"' in (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
      and "versionCode = 26" in (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8"))

passed = sum(1 for _, ok in checks if ok)
for i, (name, ok) in enumerate(checks, 1):
    print(f"[{'PASS' if ok else 'FAIL'}] {i:02d} {name}")
if raw_topbars:
    for item in raw_topbars[:10]:
        print("  raw:", item)
print(f"\n{passed}/{len(checks)} passed")
raise SystemExit(0 if passed == len(checks) else 1)
