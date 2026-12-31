#!/usr/bin/env python3
"""Round v38t 设计统一与可访问性静态回归。

覆盖本轮「全面检查设计问题和优化」：
- 全局弹出菜单走 QfDropdownMenu（统一 QfPopupDefaults 圆角 / 表面 / 阴影）
- 货币页锚定下拉菜单走同一圆角规范
- 低触控热区提升到 44dp（不牺牲视觉尺寸）
- 页面卡片改用 QfSurface，不再混用 ElevatedCard
- 图标按钮无障碍描述补齐
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/toolbox/allinone"
passed = 0
failed: list[str] = []


def check(name: str, cond: bool) -> None:
    global passed
    if cond:
        passed += 1
        print("PASS ", name)
    else:
        failed.append(name)
        print("FAIL ", name)


def read(rel: str) -> str:
    return (ROOT / rel).read_text(encoding="utf-8", errors="ignore")


def strip_comments(src: str) -> str:
    out: list[str] = []
    i = 0
    while i < len(src):
        if src.startswith("//", i):
            j = src.find("\n", i)
            i = len(src) if j < 0 else j
            continue
        if src.startswith("/*", i):
            j = src.find("*/", i + 2)
            i = len(src) if j < 0 else j + 2
            continue
        out.append(src[i])
        i += 1
    return "".join(out)


# ── 1. 全局菜单包装 ──────────────────────────────────────────────
popup = ROOT / "ui/theme/QfPopupMenu.kt"
check("QfDropdownMenu 包装文件存在", popup.is_file())
popup_src = popup.read_text(encoding="utf-8", errors="ignore") if popup.is_file() else ""
check("QfDropdownMenu 使用 QfPopupDefaults.dialogShape", "QfPopupDefaults.dialogShape" in popup_src)
check("QfDropdownMenu 统一 surfaceContainerHigh", "surfaceContainerHigh" in popup_src)
check("QfDropdownMenu 统一阴影/最小宽度", "shadowElevation = 12.dp" in popup_src and "minWidth: Dp = 172.dp" in popup_src)
check("QfDropdownMenu 支持全宽菜单 fillWidth", "fillWidth: Boolean = false" in popup_src)

raw_menus: list[str] = []
for path in sorted(ROOT.rglob("*.kt")):
    rel = path.relative_to(ROOT).as_posix()
    if rel == "ui/theme/QfPopupMenu.kt":
        continue
    src = strip_comments(path.read_text(encoding="utf-8", errors="ignore"))
    if re.search(r"(?<![A-Za-z0-9_])DropdownMenu\s*\(", src):
        raw_menus.append(rel)
check("除 QfPopupMenu 外无原生 DropdownMenu", not raw_menus)

music_menu = read("media/MusicDropdownMenu.kt")
check("音乐菜单委托 QfDropdownMenu", "QfDropdownMenu(" in music_menu and "material3.DropdownMenu" not in music_menu)

split_src = strip_comments(read("ui/theme/QfExpressiveComponents.kt"))
check("QfSplitButton 下拉走 QfDropdownMenu", "QfDropdownMenu(expanded = expanded" in split_src)

for rel, count in {
    "filetools/FilePreviewScreen.kt": 2,
    "filetools/MtFileBrowserUi.kt": 3,
    "filetools/cloud/CloudDriveScreen.kt": 1,
    "imageviewer/ImageViewerScreen.kt": 1,
    "media/onlinecinema/OnlineCinemaPlayerScreen.kt": 2,
    "reader/ReaderHubScreen.kt": 2,
    "ui/screens/ConverterScreen.kt": 1,
    "ui/screens/MemoScreen.kt": 2,
}.items():
    check(f"{rel} 菜单全部接入 QfDropdownMenu({count})", read(rel).count("QfDropdownMenu(") == count)

conv = read("ui/screens/ConverterScreen.kt")
check("单位菜单全宽填充", "minWidth = 0.dp" in conv and "fillWidth = true" in conv)

currency = read("ui/screens/CurrencyScreen.kt")
check(
    "货币页 ExposedDropdownMenu 走统一圆角",
    "ExposedDropdownMenu(" in currency
    and "QfPopupDefaults.dialogShape" in currency
    and "shadowElevation = 12.dp" in currency,
)

# ── 2. 44dp 触控热区 ────────────────────────────────────────────
weather = read("ui/screens/WeatherScreenV3.kt")
check("天气 Hero 圆形按钮 44dp", re.search(r"private fun HeroCircleAction[\s\S]{0,260}\.size\(44\.dp\)", weather) is not None)
check("收藏城市芯片高度 44dp", re.search(r"\.height\(44\.dp\)", weather) is not None)
check("收藏城市移除按钮 44dp", re.search(r"isOnRemove|onRemove != null\) \{[\s\S]{0,220}Modifier\.size\(44\.dp\)", weather) is not None)

reader_src = read("reader/ReaderScreen.kt")
check("章节搜索清除 44dp", re.search(r"章节搜索|onQueryChange\(\"\"\)[\s\S]{0,80}", reader_src) is not None and re.search(r"\.size\(44\.dp\)\s*\n\s*\.clip\(CircleShape\)\s*\n\s*\.clickable \{ onQueryChange\(\"\"\) \}", reader_src) is not None)

memo = read("ui/screens/MemoScreen.kt")
check("备忘录配色 44dp 热区", ".size(44.dp)" in memo and ".selectable(" in memo)
check("备忘录配色 28dp 视觉圆点", ".size(28.dp)" in memo)
check("备忘录配色带单选语义", "Role.RadioButton" in memo and "备忘录颜色" in memo)

theme_studio = read("ui/screens/ThemeStudioScreen.kt")
check("主题工作室收藏 44dp 热区", ".size(44.dp)" in theme_studio and ".size(24.dp)" in theme_studio)

cinema = read("media/onlinecinema/CinemaHallUi.kt")
check("直播历史卡移除按钮 44dp 热区", ".align(Alignment.TopEnd)" in cinema and ".size(44.dp)" in cinema)

check("手感评分按钮 44dp", ".size(44.dp)" in read("feel/FeelLabControls.kt"))
check("音乐主播放按钮 44dp", ".size(44.dp)" in read("media/MusicVoyageComponents.kt"))
check("歌单页返回按钮 44dp", ".size(44.dp)" in read("media/PlaylistScreen.kt"))
check("天气瓦片地图按钮 44dp", ".size(44.dp)" in read("ui/screens/WeatherRealTileMap.kt"))
mini = read("media/MediaMiniPlayer.kt")
check("迷你播放器操作按钮 44dp", mini.count("Modifier.size(44.dp)") >= 4)

# ── 3. 卡片表面统一到 QfSurface ─────────────────────────────────
for rel in [
    "ui/screens/RandomScreen.kt",
    "ui/screens/CalendarScreen.kt",
    "ui/screens/ClockScreen.kt",
    "ui/screens/CompassScreen.kt",
    "ui/screens/FlashScreen.kt",
    "ui/screens/LevelScreen.kt",
    "ui/screens/PasswordScreen.kt",
    "ui/screens/QRCodeScreen.kt",
    "ui/screens/SpeedScreen.kt",
    "ui/screens/ThemeStudioScreen.kt",
    "ui/screens/ToolIndexScreen.kt",
    "ui/screens/InfraredRemoteScreen.kt",
    "filetools/FileCleanerScreen.kt",
    "automation/AutomationScreen.kt",
]:
    src = read(rel)
    check(f"{rel} 已迁移 QfSurface 卡片", "QfSurface(" in src)

remaining_elevated = []
for path in sorted(ROOT.rglob("*.kt")):
    rel = path.relative_to(ROOT).as_posix()
    if rel.startswith("ui/theme/"):
        continue
    if re.search(r"(?<![A-Za-z0-9_])ElevatedCard\s*\(", strip_comments(path.read_text(encoding="utf-8", errors="ignore"))):
        remaining_elevated.append(rel)
allowed = {
    "ui/screens/ClockScreen.kt",
    "ui/screens/DeviceScreen.kt",
    "ui/screens/InfraredRemoteScreen.kt",
    "ui/screens/MemoScreen.kt",
    "filetools/FileCleanerScreen.kt",
}
check("剩余 ElevatedCard 仅限定制色彩/交互卡片", set(remaining_elevated) <= allowed)

# ── 4. 无障碍描述补齐 ───────────────────────────────────────────
check("阅读页错误关闭按钮有描述", "关闭错误提示" in reader_src)
health = read("ui/screens/HealthScreen.kt")
check("健康目标 +/- 有描述", "减少目标步数" in health and "增加目标步数" in health)
check("红外搜索清空有描述", "清空搜索" in read("ui/screens/InfraredRemoteScreen.kt"))

# ── 5. 审计脚本覆盖下拉菜单 ─────────────────────────────────────
audit = (Path(__file__).resolve().parent / "audit_popup_shapes.py").read_text(encoding="utf-8", errors="ignore")
check("弹层审计覆盖 DropdownMenu", "MENU_RE" in audit and "QfDropdownMenu" in audit)
check("弹层审计覆盖 ExposedDropdownMenu", "EXPOSED_MENU_RE" in audit)

print(f"\n{passed}/{passed + len(failed)} Round v38t design polish assertions passed.")
sys.exit(0 if not failed else 1)
