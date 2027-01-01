#!/usr/bin/env python3
"""v64 静态验收：FeelCurve character-counter / input-error-shake / storage-quota。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
CC = JAVA / "feel/FeelCurveCharacterCounter.kt"
SHAKE = JAVA / "feel/FeelCurveInputErrorShake.kt"
QUOTA = JAVA / "feel/FeelCurveStorageQuota.kt"
AUTO = JAVA / "automation/AutomationScreen.kt"
TIMER = JAVA / "ui/screens/TimerScreen.kt"
CLEANER = JAVA / "filetools/FileCleanerScreen.kt"

checks = []
def check(cond, msg):
    checks.append((bool(cond), msg))

for p in (CC, SHAKE, QUOTA, AUTO, TIMER, CLEANER):
    check(p.exists(), f"missing {p.name}")

cc = CC.read_text(encoding="utf-8")
shake = SHAKE.read_text(encoding="utf-8")
quota = QUOTA.read_text(encoding="utf-8")
auto = AUTO.read_text(encoding="utf-8")
timer = TIMER.read_text(encoding="utf-8")
cleaner = CLEANER.read_text(encoding="utf-8")

# --- character-counter component ---
check("package com.toolbox.allinone.feel" in cc, "cc: package")
check("object QfCharacterCounterDefaults" in cc, "cc: defaults object")
check("const val DefaultLimit: Int = 60" in cc, "cc: official limit 60")
check("const val DurationMs: Int = 240" in cc, "cc: official duration 240")
check("CubicBezierEasing(0.22f, 0.74f, 0.22f, 1f)" in cc, "cc: ease curve")
check("fun countQfCharacters(text: String): Int" in cc, "cc: grapheme counter")
check("BreakIterator.getCharacterInstance()" in cc, "cc: grapheme boundary")
check("iterator.setText(text)" in cc, "cc: iterator text")
check("boundary != BreakIterator.DONE" in cc, "cc: iterate boundaries")
check("text.codePointCount(0, text.length)" in cc, "cc: codepoint fallback")
check("runCatching" in cc, "cc: safe fallback")
check("fun isQfCharacterCountOver(text: String, limit: Int): Boolean" in cc, "cc: over helper")
check("limit > 0 && countQfCharacters(text) > limit" in cc, "cc: over is strictly greater")
check("fun QfCharacterCounter(" in cc, "cc: composable")
check("text: String," in cc and "limit: Int," in cc and "showProgress: Boolean = true" in cc, "cc: params")
check("durationMs.coerceIn(80, 800)" in cc, "cc: duration bounds")
check("limit.coerceIn(1, 10_000)" in cc, "cc: limit guard")
check("val over = count > safeLimit" in cc, "cc: over state")
check("(count.toFloat() / safeLimit.toFloat()).coerceIn(0f, 1f)" in cc, "cc: progress min(1, count/limit)")
check("animateFloatAsState(" in cc and "animateColorAsState(" in cc, "cc: animated progress & color")
check("rememberFeelConfig()" in cc, "cc: motion switch")
check("if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary" in cc, "cc: error color")
check("val label = if (over) \"超出 $overBy 字\" else \"$count / $safeLimit\"" in cc, "cc: count/limit or over by")
check("clearAndSetSemantics" in cc and "contentDescription = description" in cc, "cc: accessible reads once")
check(".semantics { if (over) error(" in cc, "cc: error semantics")
check("TODO" not in cc and "FIXME" not in cc, "cc: no TODO")

# --- character-counter integration: AutomationEditorDialog ---
check("import com.toolbox.allinone.feel.QfCharacterCounter" in auto, "auto: counter import")
check("import com.toolbox.allinone.feel.countQfCharacters" in auto, "auto: count import")
check("import androidx.compose.foundation.verticalScroll" in auto, "auto: scroll import")
check("import androidx.compose.ui.semantics.error" in auto and "import androidx.compose.ui.semantics.semantics" in auto, "auto: semantics imports")
check("val nameLimit = 40" in auto and "val messageLimit = 240" in auto, "auto: model limits")
check("val nameCount = countQfCharacters(name)" in auto and "val messageCount = countQfCharacters(message)" in auto, "auto: live counts")
check("val nameOver = nameCount > nameLimit" in auto and "val messageOver = messageCount > messageLimit" in auto, "auto: over flags")
check("!nameOver && !messageOver" in auto, "auto: save blocked over limit")
check("QfCharacterCounter(text = name, limit = nameLimit)" in auto, "auto: name counter used")
check("QfCharacterCounter(text = message, limit = messageLimit)" in auto, "auto: message counter used")
check("error(\"规则名称超出 ${nameCount - nameLimit} 字\")" in auto, "auto: name error semantics")
check("error(\"通知内容超出 ${messageCount - messageLimit} 字\")" in auto, "auto: message error semantics")
check("modifier = Modifier.verticalScroll(rememberScrollState())" in auto, "auto: dialog scrollable")
check(auto.index("QfCharacterCounter(text = name") < auto.index("OutlinedButton(onClick = { showTimePicker = true }"), "auto: name counter before time button")
check(auto.index("QfCharacterCounter(text = message") < auto.index("Text(\"动作\""), "auto: message counter before action")
for token in ["规则名称", "通知内容", "保存", "取消", "创建自动化", "编辑自动化", "AutomationRoutes.normalize(route)", "repeatDays.toMutableSet()"]:
    check(token in auto, f"auto: retained {token}")

# --- input-error-shake component ---
check("object QfInputErrorShakeDefaults" in shake, "shake: defaults")
check("const val Shakes: Int = 3" in shake, "shake: official shakes 3")
check("val Amplitude: Dp = 10.dp" in shake, "shake: official amp 10dp")
check("const val DurationMs: Int = 420" in shake, "shake: official duration 420")
check("CubicBezierEasing(0f, 0f, 0.58f, 1f)" in shake, "shake: ease-out")
check("internal fun qfInputErrorShakeOffsets(shakes: Int, ampPx: Float): List<Float>" in shake, "shake: pure offsets")
check("val direction = if (index % 2 == 1) 1f else -1f" in shake, "shake: alternating direction")
check("val decay = 1f - (index - 1).toFloat() / (steps + 1).toFloat()" in shake, "shake: official decay")
check("direction * ampPx * decay" in shake, "shake: offset value")
check("class QfInputErrorShakeState" in shake, "shake: state class")
check("var key by mutableIntStateOf(0)" in shake, "shake: token state")
check("fun shake()" in shake and "key += 1" in shake, "shake: retrigger even same error")
check("fun rememberQfInputErrorShakeState()" in shake, "shake: state remember")
check("fun QfInputErrorShakeBox(" in shake, "shake: composable box")
check("active: Boolean = true" in shake, "shake: active cancel flag")
check("shakes.coerceIn(1, 6)" in shake and "durationMs.coerceIn(120, 900)" in shake, "shake: bounds")
check("amplitude.coerceIn(2.dp, 20.dp).toPx()" in shake, "shake: amplitude bounds px")
check("LaunchedEffect(shakeKey, active, feel.enabled, safeShakes, safeDuration, amplitudePx)" in shake, "shake: effect keys")
check("if (!active || shakeKey <= 0 || !feel.enabled)" in shake, "shake: skip reduced/canceled")
check("offsetX.snapTo(0f)" in shake, "shake: snap cancel")
check("val spec = keyframes<Float>" in shake, "shake: keyframes spec")
check("InputErrorShakeEase.transform(rawFraction)" in shake, "shake: ease-out timing")
check("value at time" in shake and "0f at totalMs" in shake, "shake: return to zero")
check("offsetX.animateTo(0f, spec)" in shake, "shake: play")
check("graphicsLayer { translationX = offsetX.value }" in shake, "shake: transform only")
check("BoxScope" in shake, "shake: wraps field shell")
check("TODO" not in shake and "FIXME" not in shake, "shake: no TODO")

# --- input-error-shake integration: TimerCountdownTab ---
check("import com.toolbox.allinone.feel.QfInputErrorShakeBox" in timer, "timer: box import")
check("import com.toolbox.allinone.feel.rememberQfInputErrorShakeState" in timer, "timer: state import")
check("val inputShake = rememberQfInputErrorShakeState()" in timer, "timer: state created")
check("QfInputErrorShakeBox(" in timer and "shakeKey = inputShake.key" in timer, "timer: box wired")
check("active = inputError != null" in timer, "timer: editing cancels")
check("inputShake.shake()" in timer, "timer: invalid click triggers")
check("val nextError = when {" in timer, "timer: unified validation")
check("inputError = nextError" in timer and "inputShake.shake()" in timer, "timer: error + shake")
check("applyDuration(h * 3600 + m * 60 + s)" in timer, "timer: valid apply retained")
for token in ["DurationField(inputH,", "DurationField(inputM,", "DurationField(inputS,", "分和秒需在 0–59 之间", "时长需要大于 0 秒", "inputError = null"]:
    check(token in timer, f"timer: retained {token}")
check(timer.index("QfInputErrorShakeBox(") < timer.index("DurationField(inputH,"), "timer: box wraps fields")
check(timer.index("inputError?.let") > timer.index("QfInputErrorShakeBox("), "timer: error text outside shake box")
check("QfInputErrorShakeBox(" in timer and timer.count("QfInputErrorShakeBox(") == 1, "timer: single shake shell")

# --- storage-quota component ---
check("data class QfStorageSegment(" in quota, "quota: segment model")
check("val label: String," in quota and "val bytes: Long," in quota and "val color: Color," in quota, "quota: segment fields")
check("object QfStorageQuotaDefaults" in quota, "quota: defaults")
check("val Lift: Dp = 10.dp" in quota, "quota: official lift 10dp")
check("const val DurationMs: Int = 320" in quota, "quota: official duration 320")
check("val TrackHeight: Dp = 44.dp" in quota, "quota: official track height 44")
check("CubicBezierEasing(0.22f, 0.74f, 0.22f, 1f)" in quota, "quota: ease curve")
check("fun QfStorageQuota(" in quota, "quota: composable")
check("segments: List<QfStorageSegment>" in quota and "totalBytes: Long" in quota and "valueFormatter: (Long) -> String" in quota, "quota: params")
check("lift.coerceIn(0.dp, 20.dp)" in quota and "durationMs.coerceIn(160, 640)" in quota, "quota: bounds")
check("(segment.bytes.coerceAtLeast(0L).toDouble() / safeTotal.toDouble())" in quota, "quota: fraction from bytes")
check("var selectedLabel by remember { mutableStateOf(initialLabel) }" in quota, "quota: selected state keeps label identity")
check("LaunchedEffect(segments.map { it.label })" in quota, "quota: keep selection across 2<->3 segment list changes")
check("segments.none { it.label == selectedLabel }" in quota, "quota: clamp selection when label disappears")
check("onClick = { selectedLabel = segment.label }" in quota, "quota: legend selects segment by label")
check(".semantics { selected = active }" in quota, "quota: selected semantics")
check("role = Role.Button" in quota, "quota: button role")
check(".heightIn(min = 44.dp)" in quota, "quota: 44dp legend touch")
check("QfStorageQuotaBar(" in quota, "quota: segment bar")
check("Modifier\n            .weight(animatedFraction.coerceAtLeast(0.0001f))" in quota, "quota: animated weight")
check("animateFloatAsState(" in quota and "animateColorAsState(" in quota, "quota: animations")
check("translationY = animatedLift" in quota, "quota: selected segment lifts")
check("alpha = animatedAlpha" in quota, "quota: zero segment hides")
check(".shadow(if (selected) 6.dp else 0.dp, shape, clip = false)" in quota, "quota: selected shadow")
check("Color.White.copy(alpha = 0.26f)" in quota, "quota: stripe highlight")
check("Brush.verticalGradient(" in quota, "quota: top sheen")
check("clearAndSetSemantics { contentDescription = \"存储容量：$trackDescription\" }" in quota, "quota: track description")
check("rememberFeelConfig()" in quota, "quota: motion switch")
check("+5" not in quota and "-5" not in quota, "quota: no fake allocation steppers")
check("TODO" not in quota and "FIXME" not in quota, "quota: no TODO")

# --- storage-quota integration: CleanerStorageCard ---
check("import com.toolbox.allinone.feel.QfStorageQuota" in cleaner, "cleaner: quota import")
check("import com.toolbox.allinone.feel.QfStorageSegment" in cleaner, "cleaner: segment import")
check("summary?.reclaimableBytes ?: 0L" in cleaner, "cleaner: reclaimable source")
check(".coerceIn(0L, usedBytes)" in cleaner, "cleaner: reclaimable clamped")
check("QfStorageSegment(\"已用\", (usedBytes - reclaimableBytes).coerceAtLeast(0L), usedColor)" in cleaner, "cleaner: used-minus-reclaim segment")
check("QfStorageSegment(\"可清理\", reclaimableBytes, reclaimColor)" in cleaner, "cleaner: reclaim segment")
check("QfStorageSegment(\"可用\", storage.freeBytes.coerceAtLeast(0L), freeColor)" in cleaner, "cleaner: free segment")
check("if (reclaimableBytes > 0L)" in cleaner, "cleaner: 3rd segment only when present")
check("QfStorageQuota(" in cleaner and "totalBytes = storage.totalBytes" in cleaner, "cleaner: quota wired")
check("valueFormatter = { formatBytes(it) }" in cleaner, "cleaner: real formatter")
check("private fun StorageValue(" not in cleaner, "cleaner: old flat bar/value row removed")
check("存储与扫描范围" in cleaner and "共享存储" in cleaner and "最近扫描 $lastScanLabel" in cleaner, "cleaner: card retained")
check("本次扫描 ${formatBytes(it.scannedBytes)}" in cleaner, "cleaner: scan summary retained")

# --- shared hygiene ---
for name, src in (("cc", cc), ("shake", shake), ("quota", quota)):
    check("import androidx.compose.material3.Button\n" not in src, f"{name}: no raw button import")
    check("GlobalScope" not in src and "Timer(" not in src and "Handler(" not in src, f"{name}: no leaked timers")
for name, src in (("cc", cc), ("quota", quota)):
    check("androidx.compose.material3.MaterialTheme" in src, f"{name}: uses MaterialTheme")

passed = sum(1 for ok, _ in checks if ok)
failed = [msg for ok, msg in checks if not ok]
for msg in failed:
    print("FAIL:", msg)
print(f"v64 static checks: {passed}/{len(checks)}")
raise SystemExit(0 if not failed else 1)
