#!/usr/bin/env python3
"""v49 静态验收：音乐弹层（音源工作台等）样式跟随「音乐主题」，不再套用全局主题。"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
ok = 0
fail = 0


def check(name, cond):
    global ok, fail
    if cond:
        ok += 1
        print(f"  PASS {name}")
    else:
        fail += 1
        print(f"  FAIL {name}")


def read(path):
    return (APP / path).read_text()


glass = read("media/MusicGlass.kt")
eco = read("media/MusicEcosystemSheet.kt")
lx = read("media/MusicLxSheet.kt")
prompt = read("media/MusicSourcePrompt.kt")
theme = read("media/MusicThemeSheet.kt")

# ── 音乐主题表面令牌 ─────────────────────────────────────────
check("MusicGlass 新增音乐主题浮层表面令牌",
      all(k in glass for k in (
          "fun musicSheetCanvasColor()", "fun musicSheetCardColor(raised: Boolean = false)",
          "fun musicSheetCardBorderColor()", "fun musicSheetShape()",
          "fun musicDialogShape()", "fun musicSurfaceShape()",
      )))
check("暖纸画布/卡片/描边使用 MusicVoyage 纸感色",
      "MusicThemeState.isVoyage() -> MusicVoyage.paper(dark)" in glass
      and "MusicVoyage.card(dark).copy(alpha = if (dark) 0.92f else 0.86f)" in glass
      and "MusicThemeState.isVoyage() -> MusicVoyage.line(dark)" in glass)
check("液态玻璃与 iOS 使用纯黑/#F2F2F7 分组画布、#1C1C1E/#FFFFFF 实色分组卡、无描边",
      "if (dark) Color(0xFF000000) else Color(0xFFF2F2F7)" in glass
      and "if (raised) (if (dark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))" in glass
      and "else (if (dark) Color(0xFF1C1C1E) else Color.White)" in glass
      and "MusicThemeState.isIos() || MusicThemeState.style == \"glass\" -> null" in glass)
check("圆角按音乐主题：面板 28/26、弹窗 28/26、卡片 22/20/18/16",
      "QfContinuousShape(28.dp, topOnly = true)" in glass
      and "QfContinuousShape(26.dp, topOnly = true)" in glass
      and "QfContinuousShape(22.dp)" in glass
      and "QfContinuousShape(20.dp)" in glass
      and "MusicThemeState.isVoyage() -> RoundedCornerShape(18.dp)" in glass)

# ── 音源工作台 ──────────────────────────────────────────────
check("MusicEcosystemSheet 显式包音乐配色（musicColorScheme + LocalThemeDark）",
      "MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current))" in eco)
check("ModalBottomSheet 使用音乐主题形状/画布色",
      "shape = musicSheetShape()" in eco and "containerColor = musicSheetCanvasColor()" in eco)
check("分区卡、信息卡、指标卡、源卡片统一走音乐主题卡片底色与描边",
      eco.count("musicSheetCardColor(") >= 9 and eco.count("ecoCardBorder()") >= 8)
check("旧固定圆角常量与 tinted primaryContainer 卡片写法已移除",
      "EcoOuterShape" not in eco and "EcoItemShape" not in eco
      and "primaryContainer.copy(alpha = 0.34f)" not in eco
      and "primaryContainer.copy(alpha = 0.48f)" not in eco
      and "primaryContainer.copy(alpha = 0.45f)" not in eco)
check("音源工作台标题与分区标题使用 musicUiDisplayFamily（暖纸衬线、其余默认）",
      'Text("音源工作台", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, fontFamily = musicUiDisplayFamily())' in eco
      and "Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = musicUiDisplayFamily())" in eco)
check("弹窗统一走 musicDialogShape",
      eco.count("shape = musicDialogShape()") == 4 and "QfPopupDefaults" not in eco)

# ── 自定义音源 / 音源提醒 / 音乐主题弹窗 ─────────────────────
check("MusicLxSheet 包音乐配色并跟随音乐主题表面",
      "MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current))" in lx
      and "shape = musicSheetShape()" in lx and "containerColor = musicSheetCanvasColor()" in lx
      and "musicSheetCardColor(raised = true)" in lx and "musicSurfaceShape()" in lx)
check("MusicSourcePromptDialog 包音乐配色并使用音乐主题弹窗形状/底色",
      "MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current))" in prompt
      and "shape = musicDialogShape()" in prompt and "containerColor = musicSheetCardColor()" in prompt)
check("MusicThemeSheet 外层包音乐配色并使用音乐主题弹窗形状/底色",
      "MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current))" in theme
      and "shape = musicDialogShape()" in theme and "containerColor = musicSheetCardColor()" in theme)

# ── 边界 ────────────────────────────────────────────────────
check("音源脚本/安装逻辑未改动（只做样式主题化）",
      "MusicCloudSources.install(context, cloud" in eco
      and "MusicSourceSelfCheck.run(context, src)" in eco)
check("未修改文件浏览器",
      "MtFileBrowserUi" not in eco + lx + prompt + theme)

print(f"\n{ok}/{ok + fail} passed")
sys.exit(0 if fail == 0 else 1)
