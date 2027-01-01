#!/usr/bin/env python3
"""v44 静态验收：FeelCurve `split-save` 分区保存按钮接入主题工坊。"""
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


comp_path = APP / "feel/FeelCurveSplitSaveButton.kt"
check("新增 FeelCurveSplitSaveButton 组件文件", comp_path.exists())
src = comp_path.read_text() if comp_path.exists() else ""

check("导出 QfSplitSaveButton", "fun QfSplitSaveButton(" in src)
check("props 含 label/onSave/menuItems/ enabled/travel/durationMs",
      all(k in src for k in ["label: String", "onSave: () -> Unit", "menuItems: List<QfSplitMenuItem>", "enabled: Boolean = true", "travel: Dp = 16.dp", "durationMs: Int = 320"]))
check("另存结果文案支持自定义", 'primaryResultLabel: String = "已保存"' in src and 'secondaryResultLabel: String = "副本"' in src and 'moreDescription: String = "其他操作"' in src)
check("位移夹取 6..30dp、时长夹取 100..1200ms", "travel.coerceIn(6.dp, 30.dp)" in src and "durationMs.coerceIn(100, 1200)" in src)
check("主键 108×48dp 与箭头键 44×48dp", ".width(108.dp)" in src and src.count(".height(48.dp)") >= 2 and ".width(44.dp)" in src)
check("两键间距 2dp", "Arrangement.spacedBy(2.dp)" in src)
check("主键圆角 14/3/3/14 与箭头 3/14/14/3",
      "RoundedCornerShape(topStart = 14.dp, topEnd = 3.dp, bottomEnd = 3.dp, bottomStart = 14.dp)" in src
      and "RoundedCornerShape(topStart = 3.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 3.dp)" in src)
check("双键使用主题 primary/onPrimary", "MaterialTheme.colorScheme.primary" in src and "MaterialTheme.colorScheme.onPrimary" in src)
check("箭头键含其他操作与展开状态无障碍语义", "contentDescription = moreDescription" in src and 'stateDescription = if (expanded) "已展开" else "已收起"' in src)
check("主键与选项点击计数 +1", src.count("count += 1") == 2)
check("主键保存标记非另存并回调 onSave", "lastWasSecondary = false" in src and "onSave()" in src)
check("选项点击先收起归还焦点再回调", "closeAndFocusArrow()" in src and "item.onClick()" in src)
check("收起时 FocusRequester 归还箭头焦点", "arrowFocusRequester.requestFocus()" in src)
check("Escape 关闭菜单并归还焦点", "event.key == Key.Escape" in src and "onPreviewKeyEvent" in src)
check("选项 disabled 时不可点击", "enabled = item.enabled" in src)
check("菜单用 AnimatedVisibility 从 -travel 上移淡入", "AnimatedVisibility(" in src and "initialOffsetY = { -travelPx.roundToInt() }" in src and "targetOffsetY = { -travelPx.roundToInt() }" in src)
check("结果标签用 Animatable 从 +travel 滑入", "outputAnim.animateTo(1f" in src and "translationY = (1f - progress) * travelPx" in src and "alpha = progress" in src)
check("结果标签播报 liveRegion Polite", "LiveRegionMode.Polite" in src)
check("关闭动效 ms=0 且瞬间显示结果", "if (motionEnabled) durationMs.coerceIn(100, 1200) else 0" in src and "outputAnim.snapTo(1f)" in src)
check("无 DropdownMenu / Popup 叠加", "DropdownMenu(" not in src and "Popup(" not in src)
check("无 TODO / console / any", not any(x in src for x in ["TODO", "console.", ": any"]))

theme = read("ui/screens/ThemeStudioScreen.kt")
check("主题工坊接入 QfSplitSaveButton", "QfSplitSaveButton(" in theme and 'label = "保存方案"' in theme)
check("主键原保存回调保留", "onSave = { saveCurrentProfile(false) }" in theme)
check("菜单保留保存并立即应用", 'label = "保存并立即应用"' in theme and "saveCurrentProfile(true)" in theme)
check("主题工坊另存结果显示已应用", 'secondaryResultLabel = "已应用"' in theme)
check("主题工坊不再引用旧 QfSplitButton", "QfSplitButton(" not in theme)
check("仍检查方案名非空禁用", theme.count("enabled = profileName.isNotBlank()") >= 2)
check("未修改文件浏览器", "QfSplitSaveButton" not in read("filetools/MtFileBrowserUi.kt"))
check("未引入第三方品牌名", not any(b in src + theme for b in ["Voyage", "voyages", "MeloX", "Moodist"]))

print(f"\n{ok}/{ok + fail} passed")
sys.exit(0 if fail == 0 else 1)
