#!/usr/bin/env python3
"""v66 静态验收：FeelCurve jelly-toggle / draw-checkbox / text-scramble / scroll-velocity-skew / bulk-action-bar。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
FEEL = JAVA / "feel"
JELLY = FEEL / "FeelCurveJellyToggle.kt"
CHECK = FEEL / "FeelCurveDrawCheckbox.kt"
SCRAMBLE = FEEL / "FeelCurveScrambleText.kt"
SKEW = FEEL / "FeelCurveScrollVelocitySkew.kt"
BULK = FEEL / "FeelCurveBulkActionBar.kt"
NOTI = JAVA / "ui/screens/NotificationCenterScreen.kt"
TODO = JAVA / "ui/screens/TodoScreen.kt"
OPEN = JAVA / "ui/screens/OpenSourceScreen.kt"
FEATURE = JAVA / "ui/theme/FeatureUi.kt"
CLEANER = JAVA / "filetools/FileCleanerScreen.kt"

checks = []
def check(cond, msg):
    checks.append((bool(cond), msg))

for p in (JELLY, CHECK, SCRAMBLE, SKEW, BULK, NOTI, TODO, OPEN, FEATURE, CLEANER):
    check(p.exists(), f"missing {p.name}")

jelly = JELLY.read_text(encoding="utf-8")
check_src = CHECK.read_text(encoding="utf-8")
scramble = SCRAMBLE.read_text(encoding="utf-8")
skew = SKEW.read_text(encoding="utf-8")
bulk = BULK.read_text(encoding="utf-8")
noti = NOTI.read_text(encoding="utf-8")
todo = TODO.read_text(encoding="utf-8")
opensrc = OPEN.read_text(encoding="utf-8")
feature = FEATURE.read_text(encoding="utf-8")
cleaner = CLEANER.read_text(encoding="utf-8")

# --- jelly-toggle component ---
check("object QfJellyToggleDefaults" in jelly, "jelly: defaults object")
check("const val DurationMs: Int = 350" in jelly, "jelly: duration 350")
check("const val Stretch: Float = 0.38f" in jelly, "jelly: stretch 0.38")
check("const val MaxStretch: Float = 11f" in jelly, "jelly: maxStretch 11")
check("const val DragSlop: Float = 3f" in jelly, "jelly: dragSlop 3")
check("const val VelocityThreshold: Float = 350f" in jelly, "jelly: velocity threshold 350")
check("const val MaxVelocity: Float = 1400f" in jelly, "jelly: max velocity 1400")
check("const val SampleWindowMs: Long = 90L" in jelly, "jelly: 90ms sample window")
check("const val ThumbRatio: Float = 36f / 48f" in jelly, "jelly: thumb 36/48 ratio")
check("const val PaddingRatio: Float = 6f / 48f" in jelly, "jelly: padding 6/48 ratio")
check("const val MaxStretchRatio: Float = 11f / 36f" in jelly, "jelly: stretch 11/36 ratio")
check("val TrackWidth: Dp = 104.dp" in jelly and "val TrackHeight: Dp = 48.dp" in jelly, "jelly: official track size recorded")
check("fun settleSpec(): FiniteAnimationSpec<Float>" in jelly and "spring(dampingRatio = 0.82f, stiffness = 520f)" in jelly, "jelly: spring settle")
check("fun QfJellyToggle(" in jelly, "jelly: composable")
check("checked: Boolean," in jelly and "onCheckedChange: (Boolean) -> Unit" in jelly, "jelly: params")
check("width: Dp = 64.dp" in jelly and "height: Dp = 32.dp" in jelly, "jelly: scaled defaults")
check("maxOf(height, 44.dp)" in jelly, "jelly: 44dp touch target")
check("Role.Switch" in jelly and "toggleable(" in jelly, "jelly: switch semantics")
check("awaitEachGesture" in jelly and "awaitFirstDown(requireUnconsumed = false)" in jelly, "jelly: pointer gesture")
check("positionChange()" in jelly and "change.consume()" in jelly, "jelly: drag consumption")
check("val dragSlopPx = QfJellyToggleDefaults.DragSlop * density" in jelly, "jelly: drag slop px")
check("abs(velocityDp) > QfJellyToggleDefaults.VelocityThreshold" in jelly, "jelly: velocity decides target")
check("if (dragFraction > 0.5f) 1f else 0f" in jelly, "jelly: half travel decides target")
check("val capPx = thumbPx * QfJellyToggleDefaults.MaxStretchRatio" in jelly, "jelly: stretch capped by ratio")
check("min(capPx, abs(dxPx) * speed)" in jelly, "jelly: stretch from displacement")
check("1f + 0.2f * min(1f, abs(velocityDpPerSec) / QfJellyToggleDefaults.MaxVelocity)" in jelly, "jelly: speed boost formula")
check("val scaleX = 1f + stretchPx / thumbPx" in jelly, "jelly: scaleX elongation")
check("(1f - stretchAmount * stretchPx / thumbPx).coerceAtLeast(0.6f)" in jelly, "jelly: scaleY squash")
check("dragDirection > 0 -> thumbLeft" in jelly and "dragDirection < 0 -> thumbLeft + thumbPx" in jelly, "jelly: trailing edge origin")
check("withTransform({" in jelly and "scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset(originX, cy))" in jelly, "jelly: transform draw")
check("drawRoundRect(" in jelly and "Stroke(width = 1.dp.toPx())" in jelly, "jelly: track + 1dp border")
check("if (!feel.enabled)" in jelly, "jelly: reduced motion")
check("rememberUpdatedState(checked)" in jelly and "rememberUpdatedState(onCheckedChange)" in jelly, "jelly: latest state callbacks")
check("TODO" not in jelly and "FIXME" not in jelly, "jelly: no TODO")

# --- jelly integration: NotificationCenter ---
check("import com.toolbox.allinone.feel.QfJellyToggle" in noti, "noti: jelly import")
check("QfJellyToggle(" in noti and "checked = historyEnabled" in noti, "noti: jelly wired")
check("putBoolean(\"notification_history\", it)" in noti, "noti: pref write retained")
check("QfSwitch" not in noti, "noti: old switch replaced")
check("MochiListCard(Modifier.fillMaxWidth())" in noti, "noti: cards retained")

# --- draw-checkbox component ---
check("object QfDrawCheckboxDefaults" in check_src, "check: defaults object")
check("val Size: Dp = 36.dp" in check_src, "check: size 36")
check("const val DrawMs: Int = 360" in check_src, "check: draw 360ms")
check("const val Bounce: Float = 1.04f" in check_src, "check: bounce 1.04")
check("const val BoxRadiusRatio: Float = 8f / 36f" in check_src, "check: radius 8/36")
check("const val StrokeRatio: Float = 3f / 36f" in check_src, "check: stroke 3/36")
check("fun QfDrawCheckbox(" in check_src, "check: composable")
check("checked: Boolean," in check_src and "onCheckedChange: () -> Unit" in check_src, "check: params")
check("Role.Checkbox" in check_src and "toggleable(" in check_src, "check: checkbox semantics")
check("val safeSize = size.coerceIn(18.dp, 48.dp)" in check_src and "maxOf(safeSize, 44.dp)" in check_src, "check: bounds + touch target")
check("bounce.animateTo(" in check_src and "QfDrawCheckboxDefaults.Bounce" in check_src, "check: bounce animation")
check("progress.animateTo(" in check_src and "tween(feel.ms(QfDrawCheckboxDefaults.DrawMs), easing = DrawCheckEase)" in check_src, "check: path draw timing")
check("fillVisible = false" in check_src and "fillVisible = checked" in check_src, "check: reverse clears fill after retract")
check("PathMeasure().apply { setPath(path, false) }" in check_src, "check: path measure")
check("measure.getSegment(0f, total * drawProgress, segment, true)" in check_src, "check: check path draws progressively")
check("StrokeCap.Round" in check_src and "StrokeJoin.Round" in check_src, "check: round stroke")
check("onFocusChanged { focused = it.isFocused }" in check_src and "if (focused)" in check_src and "ringGap" in check_src, "check: focus ring outside box")
check("var initialized by remember { mutableStateOf(false) }" in check_src and "if (!initialized) {" in check_src, "check: no first-frame bounce on existing checked rows")
check("if (!feel.enabled)" in check_src and "progress.snapTo(target)" in check_src, "check: reduced motion snap")
check("TODO" not in check_src and "FIXME" not in check_src, "check: no TODO")

# --- draw-checkbox integration: TodoScreen ---
check("import com.toolbox.allinone.feel.QfDrawCheckbox" in todo, "todo: checkbox import")
check("QfDrawCheckbox(checked = item.done, onCheckedChange = { onToggleDone() }, size = 28.dp)" in todo, "todo: draw checkbox wired")
check("FeelCheckBox(" not in todo, "todo: old checkbox replaced")
check("BurstStar(" in todo, "todo: important burst retained")

# --- text-scramble component ---
check("object QfScrambleTextDefaults" in scramble, "scramble: defaults")
check("const val DurationMs: Int = 1200" in scramble, "scramble: duration 1200")
check("const val Frequency: Int = 18" in scramble, "scramble: frequency 18")
check("const val Density: Int = 85" in scramble, "scramble: density 85")
check("const val Glyphs: String = \"ABCDEFHJKLMNPQRTUVWXYZ23456789#%+?\"" in scramble, "scramble: glyph set")
check("internal fun splitQfScrambleGraphemes(text: String): List<String>" in scramble, "scramble: grapheme splitter")
check("BreakIterator.getCharacterInstance()" in scramble and "iterator.setText(text)" in scramble and "end != BreakIterator.DONE" in scramble, "scramble: BreakIterator")
check("internal fun qfScrambleGlyph(seed: Int): String" in scramble, "scramble: glyph helper")
check("fun QfScrambleText(" in scramble, "scramble: composable")
check("text: String," in scramble and "replayKey: Any? = null" in scramble and "replayOnClick: Boolean = true" in scramble, "scramble: params")
check("durationMs.coerceIn(120, 4000)" in scramble and "frequency.coerceIn(1, 60)" in scramble and "density.coerceIn(0, 100)" in scramble, "scramble: bounds")
check("floor(graphemes.size * progress).toInt().coerceIn(0, graphemes.size)" in scramble, "scramble: lock floor(N*progress)")
check("Random(tick * 31 + index * 17 + text.length).nextInt(100) < safeDensity" in scramble, "scramble: density probability")
check("qfScrambleGlyph(tick * 131 + index * 17 + 7)" in scramble, "scramble: glyph per tick/index")
check("Modifier.alpha(if (showOriginal) 1f else 0f)" in scramble, "scramble: original placeholder")
check("Modifier.matchParentSize()" in scramble and "Alignment.CenterStart" in scramble, "scramble: overlay absolute over original")
check("clearAndSetSemantics { contentDescription = text }" in scramble, "scramble: read once semantics")
check("FlowRow(" in scramble, "scramble: wrap layout")
check("detectTapGestures" in scramble and "localReplay += 1" in scramble, "scramble: click replay")
check("if (!feel.enabled || totalMs <= 0)" in scramble, "scramble: reduced motion")
check("TODO" not in scramble and "FIXME" not in scramble, "scramble: no TODO")

# --- text-scramble integration: OpenSource hero ---
check("import com.toolbox.allinone.feel.QfScrambleText" in opensrc, "open: scramble import")
check("QfScrambleText(" in opensrc and "text = \"源码参考与使用\"" in opensrc, "open: hero title scramble")
check("titleContent = {" in opensrc, "open: hero titleContent wired")
check("titleContent: (@Composable () -> Unit)? = null" in feature, "feature: optional titleContent")
check("if (titleContent != null) {" in feature and "maxLines = 2," in feature, "feature: fallback title kept")

# --- scroll-velocity-skew component ---
check("object QfScrollVelocitySkewDefaults" in skew, "skew: defaults")
check("const val MaxSkew: Float = 4f" in skew, "skew: maxSkew 4")
check("const val Damping: Float = 0.16f" in skew, "skew: damping 0.16")
check("const val NormalizePx: Float = 26f" in skew, "skew: normalize 26")
check("const val StopThreshold: Float = 0.001f" in skew, "skew: stop threshold")
check("class QfScrollVelocitySkewState" in skew, "skew: state class")
check("var skewDegrees by mutableFloatStateOf(0f)" in skew, "skew: draw-phase readable state")
check("val topDelta = -consumedY" in skew, "skew: delta from scrollTop")
check("(topDelta / (QfScrollVelocitySkewDefaults.NormalizePx * densityPx))" in skew, "skew: instant normalized")
check("velocity * 0.35f + instant * 0.65f" in skew, "skew: velocity smoothing")
check("skewDegrees = velocity * QfScrollVelocitySkewDefaults.MaxSkew" in skew, "skew: skew mapping")
check("withFrameNanos" in skew, "skew: frame decay")
check("(1f - damping).pow(dt / 16.67f)" in skew, "skew: damping decay")
check("abs(next) < QfScrollVelocitySkewDefaults.StopThreshold" in skew, "skew: decay stop")
check("if ((topDelta < 0f && !canScrollBackward) || (topDelta > 0f && !canScrollForward))" in skew, "skew: boundary reset")
check("fun rememberQfScrollVelocitySkewState()" in skew, "skew: state remember")
check("fun rememberQfScrollVelocitySkewConnection(" in skew, "skew: connection helper")
check("override fun onPostScroll(" in skew and "listState.canScrollBackward, listState.canScrollForward" in skew, "skew: nested scroll wired")
check("fun Modifier.qfScrollVelocitySkew(" in skew, "skew: modifier")
check("drawWithContent" in skew, "skew: draw only")
check("tan(skew.toDouble() * (PI / 180.0)).toFloat()" in skew, "skew: tan factor")
check("val shiftPx = skew * (if (index % 2 == 0) 0.55f else -0.45f) * density" in skew, "skew: alternating shift")
check("canvas.skew(skewFactor, 0f)" in skew and "canvas.restore()" in skew, "skew: canvas skew transform")
check("TODO" not in skew and "FIXME" not in skew, "skew: no TODO")

# --- scroll-velocity-skew integration: OpenSource list ---
check("import com.toolbox.allinone.feel.qfScrollVelocitySkew" in opensrc, "open: skew modifier import")
check("rememberQfScrollVelocitySkewState()" in opensrc and "rememberQfScrollVelocitySkewConnection(skewState, listState)" in opensrc, "open: skew state wired")
check(".nestedScroll(skewConnection)" in opensrc, "open: skew input wired")
check("itemsIndexed(group.items) { index, item ->" in opensrc, "open: indexed rows")
check("Modifier.fillMaxWidth().qfScrollVelocitySkew(skewState, index)" in opensrc, "open: each row skews")
check("OssRow(item)" in opensrc and "LicenseCard()" in opensrc and "UsageNotesCard()" in opensrc, "open: existing content retained")
check("contentPadding = PaddingValues(start = 16.dp, top = topInset + 10.dp, end = 16.dp, bottom = 28.dp)" in opensrc, "open: top inset padding retained")
check("state = listState" in opensrc, "open: list state retained")
check("statusBarsPadding" not in opensrc, "open: no duplicate status bar padding")

# --- bulk-action-bar component ---
check("object QfBulkActionBarDefaults" in bulk, "bulk: defaults")
check("val Lift: Dp = 20.dp" in bulk, "bulk: lift 20dp")
check("const val DurationMs: Int = 320" in bulk, "bulk: duration 320")
check("CubicBezierEasing(0.22f, 0.74f, 0.22f, 1f)" in bulk, "bulk: ease")
check("fun QfBulkActionBar(" in bulk, "bulk: composable")
check("visible: Boolean," in bulk and "lift: Dp = QfBulkActionBarDefaults.Lift" in bulk and "durationMs: Int = QfBulkActionBarDefaults.DurationMs" in bulk, "bulk: params")
check("lift.coerceIn(0.dp, 20.dp)" in bulk and "durationMs.coerceIn(120, 640)" in bulk, "bulk: bounds")
check("var rendered by remember { mutableStateOf(visible) }" in bulk, "bulk: rendered state")
check("if (!rendered) return" in bulk, "bulk: unmount after exit")
check("if (visible) {" in bulk and "rendered = true" in bulk, "bulk: enter raises rendered")
check("progress.animateTo(0f, tween(feel.ms(safeDuration), easing = BulkBarEase))" in bulk, "bulk: exit animation")
check("translationY = (1f - p) * liftPx" in bulk and "alpha = p" in bulk, "bulk: slide + fade")
check("if (!feel.enabled)" in bulk and "progress.snapTo(" in bulk, "bulk: reduced motion")
check("clearAndSetSemantics { }" in bulk, "bulk: hidden semantics inert")
check("TODO" not in bulk and "FIXME" not in bulk, "bulk: no TODO")

# --- bulk-action-bar integration: FileCleaner ---
check("import com.toolbox.allinone.feel.QfBulkActionBar" in cleaner, "cleaner: bulk import")
check("QfBulkActionBar(visible = selectedItems.isNotEmpty()) {" in cleaner, "cleaner: bottom bar wired")
check("AnimatedVisibility(visible = selectedItems.isNotEmpty()" not in cleaner, "cleaner: old bottom AnimatedVisibility replaced")
check("QfStorageQuota(" in cleaner and "totalBytes = storage.totalBytes" in cleaner, "cleaner: v64 quota retained")
check("本次扫描 ${formatBytes(it.scannedBytes)}" in cleaner, "cleaner: scan summary retained")

# --- shared hygiene ---
for name, src in (("jelly", jelly), ("check", check_src), ("scramble", scramble), ("skew", skew), ("bulk", bulk)):
    check("import androidx.compose.material3.Button\n" not in src, f"{name}: no raw button import")
    check("GlobalScope" not in src and "Timer(" not in src and "Handler(" not in src, f"{name}: no leaked timers")

passed = sum(1 for ok, _ in checks if ok)
failed = [msg for ok, msg in checks if not ok]
for msg in failed:
    print("FAIL:", msg)
print(f"v66 static checks: {passed}/{len(checks)}")
raise SystemExit(0 if not failed else 1)
