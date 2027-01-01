#!/usr/bin/env python3
"""v50 静态验收：音乐模块其余弹层/弹窗/卡片的音乐主题风格统一（不编译）。"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone/media"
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


def read(name):
    return (APP / name).read_text()


glass = read("MusicGlass.kt")
sheet_files = sorted(p for p in APP.glob("Music*Sheet.kt") if p.name not in {"MusicEcosystemSheet.kt", "MusicLxSheet.kt", "MusicThemeSheet.kt"})
all_music = {p.name: p.read_text() for p in APP.glob("Music*.kt")}

# ── 统一包装器 ──────────────────────────────────────────────
check("MusicGlass 提供音乐主题底部弹层包装器",
      "fun MusicThemeBottomSheet(" in glass
      and "shape = musicSheetShape()" in glass
      and "containerColor = musicSheetCanvasColor()" in glass
      and "contentColor = MaterialTheme.colorScheme.onSurface" in glass)
check("MusicGlass 提供音乐主题弹窗包装器",
      "fun MusicThemeAlertDialog(" in glass
      and "shape = musicDialogShape()" in glass
      and "containerColor = musicSheetCardColor()" in glass
      and "tonalElevation = 0.dp" in glass)
check("MusicGlass 提供卡片描边令牌", "fun musicSheetCardBorder(): BorderStroke?" in glass
      and "musicSheetCardBorderColor()?.let { BorderStroke(1.dp, it) }" in glass)
check("音乐弹层包装器在 MusicHomeScreen 作用域外也会显式包音乐配色",
      "musicColorScheme(LocalThemeDark.current)" in glass
      and glass.count("musicColorScheme(LocalThemeDark.current)") >= 2)

# ── 底部弹层全覆盖 ──────────────────────────────────────────
mbs_left = []
mbs_calls = 0
for p in sheet_files:
    s = p.read_text()
    if "ModalBottomSheet(" in s or "QfPopupDefaults.sheetShape" in s:
        mbs_left.append(p.name)
    mbs_calls += s.count("MusicThemeBottomSheet(")
check("Music*Sheet 不再直接使用 ModalBottomSheet / QfPopupDefaults.sheetShape",
      not mbs_left, )
if mbs_left:
    print("    remaining:", mbs_left)
check("22 处音乐底部弹层已切到 MusicThemeBottomSheet", mbs_calls >= 22)
check("音源工作台/自定义音源仍保留自己的显式音乐主题包裹",
      "musicColorScheme(LocalThemeDark.current)" in read("MusicEcosystemSheet.kt")
      and "musicColorScheme(LocalThemeDark.current)" in read("MusicLxSheet.kt"))
check("队列侧栏底色跟随音乐主题画布",
      "color = musicSheetCanvasColor()" in read("MusicQueuePanelSheet.kt"))

# ── 弹窗全覆盖 ──────────────────────────────────────────────
ad_left = []
for p in sheet_files:
    s = p.read_text()
    if "QfPopupDefaults.dialogShape" in s or re.search(r'(?<![A-Za-z0-9_])AlertDialog\(', s):
        ad_left.append(p.name)
check("音乐弹层不再直接使用 Material AlertDialog / QfPopupDefaults.dialogShape",
      not ad_left)
if ad_left:
    print("    remaining:", ad_left)
check("提醒/下载/导航/我的等页面弹窗切到 MusicThemeAlertDialog",
      all("MusicThemeAlertDialog(" in read(n) for n in (
          "MusicCacheSheet.kt", "MusicLyricsSheet.kt", "MusicMineScreen.kt",
          "MusicProfileScreen.kt", "MusicQueuePanelSheet.kt", "MusicQueuesSheet.kt",
          "MusicStatusSheet.kt", "MusicDownloadUi.kt", "MusicDailyScreen.kt",
          "MusicRecognizeScreen.kt", "MusicAccountCenterSheet.kt",
      )))
check("提醒时间/日期选择弹窗也包音乐配色并使用音乐弹窗圆角",
      "MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current))" in read("MusicReminderSheet.kt")
      and "shape = musicDialogShape()" in read("MusicReminderSheet.kt"))
check("账号中心登录 WebView 弹窗包音乐配色并走音乐圆角/卡片底色",
      "MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current))" in read("MusicAccountCenterSheet.kt")
      and "shape = musicDialogShape()" in read("MusicAccountCenterSheet.kt")
      and "color = musicSheetCardColor()" in read("MusicAccountCenterSheet.kt"))

# ── 卡片表面令牌 ────────────────────────────────────────────
check("所有音乐弹层卡片已改用 musicSheetCardColor",
      all("musicSheetCardColor" in read(p.name) for p in sheet_files if p.name not in {
          "MusicPlaylistSongPickerSheet.kt", "MusicEqualizerSheet.kt", "MusicSoundSheet.kt",
          "MusicLyricsSheet.kt", "MusicPlaylistEditorSheet.kt", "MusicQueuePanelSheet.kt",
      }))
legacy = []
for name, s in all_music.items():
    if name in {"MusicGlass.kt", "MusicDiscoverScreen.kt", "MusicPlatformSwitch.kt"}:
        continue
    if "surfaceVariant.copy" in s or "surfaceContainerLow" in s:
        legacy.append(name)
check("除发现页骨架闪烁与主题切换控件外，音乐 UI 不再使用通用 surfaceVariant/surfaceContainerLow",
      not legacy)
if legacy:
    print("    legacy:", legacy)
check("重点弹层卡片改走音乐主题圆角与描边",
      all("musicSurfaceShape()" in read(n) and "musicSheetCardBorder()" in read(n) for n in (
          "MusicCacheSheet.kt", "MusicFocusSheet.kt", "MusicImportSheet.kt",
          "MusicReminderSheet.kt", "MusicSleepSheet.kt", "MusicStatusSheet.kt",
          "MusicMineScreen.kt", "MusicProfileScreen.kt", "MusicDownloadUi.kt",
          "MusicSourceQualitySheet.kt", "MusicCatalogScreens.kt",
      )))

print(f"\n{ok}/{ok + fail} passed")
sys.exit(0 if fail == 0 else 1)
