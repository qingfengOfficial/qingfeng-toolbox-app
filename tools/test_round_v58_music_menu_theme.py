#!/usr/bin/env python3
"""v58 静态验收：音乐下拉菜单与各主题 surfaceContainer 色角色统一（不编译）。

截图反馈发现页歌曲「更多」菜单在暖纸音乐主题下呈 M3 默认紫色浮层：
根因是音乐 voyage / native 与全局 native 配色只写了 surface，未写 surfaceContainer* 角色，
M3 会回退到紫色基线 #ECE6F0；同时音乐菜单此前委托全局 QfDropdownMenu，形状也不跟随音乐主题。
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
checks = []


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


def check(name: str, cond: bool) -> None:
    checks.append((name, bool(cond)))


# 全局原生配色补角色
theme = read("ui/theme/Theme.kt")
light = theme[theme.index("private fun buildLightScheme("):theme.index("private fun buildDarkScheme(")]
dark = theme[theme.index("private fun buildDarkScheme("):theme.index("// iOS 主题色板")]
for label, block in (("原生浅色", light), ("原生深色", dark)):
    check(f"{label}补 surfaceContainerLowest", "surfaceContainerLowest =" in block)
    check(f"{label}补 surfaceContainerHigh", "surfaceContainerHigh =" in block)
    check(f"{label}补 surfaceContainerHighest", "surfaceContainerHighest =" in block)
    check(f"{label}补 surfaceDim/Bright", "surfaceDim =" in block and "surfaceBright =" in block)

# 音乐 voyage / native 配色补角色
glass = read("media/MusicGlass.kt")
voy = glass[glass.index("private fun voyageColorScheme("):glass.index("fun musicColorScheme(")]
check("音乐暖纸浅色补 surfaceContainerHigh", voy.count("surfaceContainerHigh =") >= 2)
check("音乐暖纸深色补 surfaceContainerLow", voy.count("surfaceContainerLow =") >= 2)
check("音乐暖纸补 inverseSurface/scrim", "inverseSurface =" in voy and "scrim = Color.Black" in voy)
music_scheme = glass[glass.index("fun musicColorScheme("):glass.index("private fun musicBlend(")]
check("音乐原生分支不再依赖 M3 默认 surfaceContainer", music_scheme.count("surfaceContainerHigh =") >= 2)

# 音乐菜单走音乐主题令牌
menu = read("media/MusicDropdownMenu.kt")
check("MusicDropdownMenu 直接使用 DropdownMenu 自绘模块主题", "DropdownMenu(" in menu and "QfDropdownMenu(" not in menu)
check("音乐菜单形状走 musicDialogShape", "shape = musicDialogShape()" in menu)
check("音乐菜单底色区分暖纸/iOS/玻璃/原生", "musicMenuContainerColor(" in menu
      and "MusicVoyage.card(dark)" in menu
      and "MusicThemeState.isIos() || MusicThemeState.style == \"glass\"" in menu
      and "MaterialTheme.colorScheme.surfaceContainerHigh" in menu)
check("音乐菜单显式包音乐配色", "MaterialTheme(colorScheme = musicColorScheme(dark))" in menu)
check("音乐菜单内容色取音乐 onSurface", "LocalContentColor provides MaterialTheme.colorScheme.onSurface" in menu)

# 审计白名单
audit = (ROOT / "tools/audit_popup_shapes.py").read_text(encoding="utf-8")
check("弹窗审计允许音乐菜单包装器", '"media/MusicDropdownMenu.kt"' in audit)

# 歌曲更多菜单仍统一走 MusicDropdownMenu
check("发现页与歌曲行使用 MusicDropdownMenu",
      "MusicDropdownMenu(" in read("media/MusicDiscoverScreen.kt")
      and "MusicDropdownMenu(" in read("media/MusicVoyageComponents.kt"))

passed = sum(1 for _, ok in checks if ok)
for i, (name, ok) in enumerate(checks, 1):
    print(f"[{'PASS' if ok else 'FAIL'}] {i:02d} {name}")
print(f"\n{passed}/{len(checks)} passed")
raise SystemExit(0 if passed == len(checks) else 1)
