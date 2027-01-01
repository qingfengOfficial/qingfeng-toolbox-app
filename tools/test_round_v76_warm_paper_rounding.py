#!/usr/bin/env python3
"""v76：暖纸主题圆角统一放大，解决按钮/筛选片/卡片/弹窗偏方的问题。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"


def read(rel: str) -> str:
    return (JAVA / rel).read_text(encoding="utf-8")


passed = 0


def check(name: str, ok: bool) -> None:
    global passed
    if not ok:
        raise SystemExit(f"FAIL {name}")
    passed += 1
    print(f"  PASS {name}")


theme = read("ui/theme/Theme.kt")
check("全局暖纸标准圆角为 14/18/24/28/34",
      "ThemeStyle.VOYAGE -> QfShapeScale(\n                    extraSmall = 14.dp, small = 18.dp, medium = 24.dp, large = 28.dp, extraLarge = 34.dp" in theme)
check("显式 square 偏好保持不变",
      '"square" -> QfShapeScale(\n                extraSmall = 2.dp, small = 4.dp, medium = 7.dp, large = 10.dp, extraLarge = 14.dp' in theme)
check("暖纸按钮继续走 extraSmall 令牌（已放大到 14dp）", "ThemeStyle.VOYAGE -> QfShape.extraSmall" in read("ui/theme/QfButtons.kt"))

design = read("ui/theme/QfDesignSystem.kt")
check("暖纸预览卡展示 24dp 圆角",
      "shape = RoundedCornerShape(24.dp)" in design and "米纸衬线 · 24dp 圆角" in design)

music = read("media/MusicGlass.kt")
check("音乐暖纸作用域圆角放大",
      "MusicThemeState.isVoyage() -> QfShapeScale(extraSmall = 14.dp, small = 18.dp, medium = 24.dp, large = 28.dp, extraLarge = 32.dp)" in music)
check("音乐平台切换暖纸圆角放大", "ThemeStyle.VOYAGE -> RoundedCornerShape(14.dp)" in read("media/MusicPlatformSwitch.kt"))

for rel in ("reader/ReaderPalette.kt", "reader/ReaderHubScreen.kt"):
    check(f"{rel} 暖纸阅读圆角放大",
          "QfShapeScale(extraSmall = 14.dp, small = 18.dp, medium = 24.dp, large = 28.dp, extraLarge = 34.dp)" in read(rel))
    check(f"{rel} 保留 24dp 弹窗圆角", "LocalQfPopupCorner provides 24.dp" in read(rel))

print(f"\n{passed}/{passed} passed")
