#!/usr/bin/env python3
"""Round v62 static acceptance: FeelCurve undo-delete / accordion / floating-label-input (no compile)."""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
FEEL = APP / "feel"
passed = 0
failed = 0


def check(name: str, cond: bool) -> None:
    global passed, failed
    if cond:
        passed += 1
        print(f"  PASS {name}")
    else:
        failed += 1
        print(f"  FAIL {name}")


def read(rel: str) -> str:
    return (APP / rel).read_text(encoding="utf-8")


undo_file = FEEL / "FeelCurveUndoDelete.kt"
accordion_file = FEEL / "FeelCurveAccordion.kt"
float_file = FEEL / "FeelCurveFloatingLabelInput.kt"
queue = read("media/MusicQueuePanelSheet.kt")
log_console = read("ui/screens/LogConsoleScreen.kt")
studio = read("ui/screens/ThemeStudioScreen.kt")

# ---------- undo-delete component ----------
check("QfUndoDeleteItem/Bar files exist", undo_file.exists())
undo = undo_file.read_text(encoding="utf-8") if undo_file.exists() else ""
check("undo-delete official defaults travel 36dp duration 320ms",
      "travel: Dp = 36.dp" in undo and "durationMs: Int = 320" in undo)
check("undo-delete clamps travel 12..72 duration 100..1200",
      "travel.coerceIn(12.dp, 72.dp)" in undo and "durationMs.coerceIn(100, 1200)" in undo)
check("undo-delete uses official ease cubic-bezier(.25,.1,.25,1)",
      "CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)" in undo)
check("undo-delete row slides out + collapses + fades",
      all(t in undo for t in [
          "fun QfUndoDeleteItem(", "slideInHorizontally(", "slideOutHorizontally(",
          "expandVertically(", "shrinkVertically(", "fadeIn(", "fadeOut(",
      ]))
check("undo-delete keeps row in original list index and restores by state",
      "visible = !removed" in undo and "initialOffsetX = { -travelPx }" in undo
      and "targetOffsetX = { -travelPx }" in undo)
check("undo-delete respects reduced motion via LocalMotionEnabled + feel.ms",
      "LocalMotionEnabled.current" in undo and "rememberFeelConfig()" in undo
      and "if (effectiveMs <= 0)" in undo)
check("undo-delete bar has accessible 48dp action + polite live region",
      "fun QfUndoDeleteBar(" in undo and "heightIn(min = 48.dp)" in undo
      and "liveRegion = LiveRegionMode.Polite" in undo
      and 'actionLabel: String = "撤销"' in undo)
check("undo-delete bar uses QfTextButton alias rather than raw Material3 button",
      "import com.toolbox.allinone.ui.theme.QfTextButton as TextButton" in undo
      and "TextButton(onClick = onUndo)" in undo)

# ---------- accordion component ----------
check("QfAccordionItem file exists", accordion_file.exists())
accordion = accordion_file.read_text(encoding="utf-8") if accordion_file.exists() else ""
check("accordion defaults gap 6dp duration 360ms",
      "val Gap: Dp = 6.dp" in accordion and "const val DurationMs = 360" in accordion
      and "durationMs: Int = QfAccordionDefaults.DurationMs" in accordion)
check("accordion clamps duration 200..700",
      "durationMs.coerceIn(200, 700)" in accordion)
check("accordion official body/arrow curves present",
      "CubicBezierEasing(0.22f, 1f, 0.36f, 1f)" in accordion
      and "CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)" in accordion
      and "val fadeMs = (effectiveMs - 60).coerceAtLeast(1)" in accordion)
check("accordion expands variable height with collapse out of composition",
      "AnimatedVisibility(" in accordion and "expandVertically(" in accordion
      and "shrinkVertically(" in accordion and "if (expanded) body()" in accordion)
check("accordion arrow rotates 180deg in graphics layer",
      "targetValue = if (expanded) 180f else 0f" in accordion
      and "rotationZ = rotation()" in accordion)
check("accordion header 48dp + role Button + focus ring + stateDescription",
      "heightIn(min = 48.dp)" in accordion and "role = Role.Button" in accordion
      and "Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)" in accordion
      and 'stateDescription = if (expanded) "已展开" else "已收起"' in accordion)
check("accordion 14dp shape + 18dp leading icon + 16dp chevron",
      "RoundedCornerShape(14.dp)" in accordion and "Modifier.size(18.dp)" in accordion
      and ".size(16.dp)" in accordion)
check("accordion reduced motion bypasses transition",
      "if (effectiveMs <= 0)" in accordion and "LocalMotionEnabled.current" in accordion)

# ---------- queue panel wiring ----------
check("queue panel imports QfUndoDeleteItem/Bar",
      "import com.toolbox.allinone.feel.QfUndoDeleteItem" in queue
      and "import com.toolbox.allinone.feel.QfUndoDeleteBar" in queue)
check("queue row wrapped by QfUndoDeleteItem bound to pendingRemoveUri",
      "QfUndoDeleteItem(" in queue and "removed = pendingRemoveUri == song.uri" in queue
      and "travel = 36.dp" in queue and "durationMs = 320" in queue)
check("queue keeps drag animateItem/zIndex contract on item wrapper",
      ".then(if (isDragging) Modifier else Modifier.animateItem())" in queue
      and ".zIndex(if (isDragging) 1f else 0f)" in queue)
check("queue row removal no longer leaves inline undo text button",
      "TextButton(onClick = { pendingRemoveUri = null })" not in queue
      and "pendingRemoveUri = song.uri" in queue)
check("queue 3s undo window and deferred removal preserved",
      "delay(3000)" in queue and "pendingRemoveUri = null" in queue
      and "onRemove(index)" in queue and "MusicQueueText.REMOVE" in queue)
check("queue shows QfUndoDeleteBar with cached title and undo restores row",
      "pendingRemoveTitle" in queue
      and 'message = "已移出「$pendingRemoveTitle」"' in queue
      and "visible = pendingRemoveUri != null" in queue
      and "onUndo = { pendingRemoveUri = null }" in queue)

# ---------- crash log accordion wiring ----------
check("crash tab switches to QfAccordionItem single-open state",
      "QfAccordionItem(" in log_console
      and 'expanded = open' in log_console
      and 'onToggle = { expanded = if (open) null else file.name }' in log_console)
check("crash accordion preserves bug icon, size subtitle, copy/refresh and body",
      "leadingIcon = Icons.Default.BugReport" in log_console
      and 'subtitle = "${file.length() / 1024}KB"' in log_console
      and "SelectionContainer {" in log_console
      and 'TextButton(onClick = { copyToClipboard(context, content) }) { Text("复制") }' in log_console
      and 'Text("刷新")' in log_console)
check("crash tab removes old manual 查看/收起 TextButton row and QfSurface",
      'Text(if (open) "收起" else "查看")' not in log_console
      and "import com.toolbox.allinone.ui.theme.QfSurface" not in log_console)

# ---------- floating-label-input component ----------
check("QfFloatingLabelInput file exists", float_file.exists())
fl = float_file.read_text(encoding="utf-8") if float_file.exists() else ""
check("floating label official defaults offset 14dp duration 220ms label 12sp",
      "offset: Dp = 14.dp" in fl and "durationMs: Int = 220" in fl
      and "labelSize: TextUnit = 12.sp" in fl)
check("floating label clamps 10..20dp / 140..360ms / 11..14sp",
      "offset.coerceIn(10.dp, 20.dp)" in fl and "durationMs.coerceIn(140, 360)" in fl
      and "labelSize.value.coerceIn(11f, 14f)" in fl)
check("floating label uses official cubic-bezier(.2,.75,.2,1)",
      "CubicBezierEasing(0.2f, 0.75f, 0.2f, 1f)" in fl)
check("floating label 62dp fixed field and float on focus or content",
      "height(62.dp)" in fl and "val floated = focused || value.isNotEmpty()" in fl
      and "targetValue = if (floated) 1f else 0f" in fl)
check("floating label translates/scales in graphicsLayer without per-frame recomposition",
      "graphicsLayer {" in fl and "val progress = floatProgress" in fl
      and "scaleX = 1f + (ratio - 1f) * progress" in fl
      and "translationY = 22.dp.toPx() - lift.toPx() * progress" in fl
      and "TransformOrigin(0f, 0f)" in fl)
check("floating label has error + supporting status and semantics",
      "errorText: String? = null" in fl and "supportingText: String? = null" in fl
      and "if (errorText != null) error(errorText)" in fl
      and "liveRegion = LiveRegionMode.Polite" in fl)
check("floating label respects enabled and reduced motion",
      "enabled: Boolean = true" in fl
      and "if (enabled) MaterialTheme.colorScheme.surfaceContainerLow" in fl
      and "LocalMotionEnabled.current" in fl and "rememberFeelConfig()" in fl)
check("floating label uses BasicTextField and async focus tracking",
      "BasicTextField(" in fl and "onFocusChanged { focused = it.isFocused }" in fl
      and "KeyboardOptions" in fl and "KeyboardActions" in fl)

# ---------- theme studio wiring ----------
check("theme studio imports and calls QfFloatingLabelInput twice",
      "import com.toolbox.allinone.feel.QfFloatingLabelInput" in studio
      and studio.count("QfFloatingLabelInput(") == 2)
check("theme studio HEX field retains label, error, supporting text and palette icon",
      'label = "自定义 HEX"' in studio and '"输入有误"' in studio
      and '"例如 #00A6B7；应用后自动生成整套主题色阶"' in studio
      and "leadingIcon = Icons.Default.Palette" in studio)
check("theme studio profile name field uses floating label and limit hint",
      'label = "方案名称"' in studio and '"例如：夜间暖纸 · 最多 24 个字符"' in studio
      and "if (it.length <= 24) profileName = it" in studio)
check("theme studio no longer uses plain MochiTextField",
      "MochiTextField(" not in studio and "import ui.feice.mochi.basic.MochiTextField" not in studio)
check("theme studio split-save enable contract preserved",
      studio.count("enabled = profileName.isNotBlank()") >= 2)
check("theme studio still shows custom HEX and profile store logic",
      "自定义 HEX" in studio and "ThemeProfileStore" in studio)

# ---------- general guards ----------
for path in [undo_file, accordion_file, float_file]:
    src = path.read_text(encoding="utf-8") if path.exists() else ""
    check(f"no TODO/any/FIXME in {path.name}", "TODO" not in src and "FIXME" not in src and ": any" not in src)
    check(f"balanced braces in {path.name}", src.count("{") == src.count("}"))

check("file browser untouched", "MtFileBrowserUi" not in undo + accordion + fl)
check("no new dependency added", "feelcurve" not in (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8").lower())

print(f"\n{passed}/{passed + failed} passed")
sys.exit(0 if failed == 0 else 1)
