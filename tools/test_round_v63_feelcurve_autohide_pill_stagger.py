#!/usr/bin/env python3
"""v63 静态验收：FeelCurve auto-hide-nav / expandable-status-pill / staggered-text。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
AUTO = JAVA / "feel/FeelCurveAutoHideNav.kt"
PILL = JAVA / "feel/FeelCurveExpandableStatusPill.kt"
STAG = JAVA / "feel/FeelCurveStaggeredText.kt"
OPEN = JAVA / "ui/screens/OpenSourceScreen.kt"
NOTI = JAVA / "ui/screens/NotificationCenterScreen.kt"
SETTINGS = JAVA / "ui/screens/SettingsScreen.kt"

checks = []
def check(cond, msg):
    checks.append((bool(cond), msg))

for p in (AUTO, PILL, STAG, OPEN, NOTI, SETTINGS):
    check(p.exists(), f"missing {p.name}")

auto = AUTO.read_text(encoding="utf-8")
pill = PILL.read_text(encoding="utf-8")
stag = STAG.read_text(encoding="utf-8")
opensrc = OPEN.read_text(encoding="utf-8")
noti = NOTI.read_text(encoding="utf-8")
settings = SETTINGS.read_text(encoding="utf-8")

# --- auto-hide-nav component ---
check("data class QfAutoHideNavState(" in auto, "auto: state data class")
check("internal fun qfAutoHideNavStep(" in auto, "auto: pure navState step")
check("if (top <= 0) return QfAutoHideNavState(0, false)" in auto, "auto: top forces visible")
check("val next = if (hidden) max(anchor, top) else min(anchor, top)" in auto, "auto: anchor min/max")
check("if (abs(top - next) >= threshold)" in auto, "auto: threshold gate")
check("return QfAutoHideNavState(top, !hidden)" in auto, "auto: toggle at threshold")
check("threshold: Dp = 35.dp" in auto, "auto: threshold default 35")
check("hideMs: Int = 220" in auto, "auto: hideMs default 220")
check("showMs: Int = 160" in auto, "auto: showMs default 160")
check("CubicBezierEasing(0f, 0f, 0.58f, 1f)" in auto, "auto: css ease-out curve")
check("hideMs.coerceIn(80, 800)" in auto and "showMs.coerceIn(60, 800)" in auto, "auto: duration bounds")
check("object : NestedScrollConnection" in auto, "auto: nested scroll connection")
check("if (consumed.y == 0f) return Offset.Zero" in auto, "auto: ignore zero consumed scroll")
check("val nextScrollTop = (scrollTop - consumed.y).coerceAtLeast(0f)" in auto, "auto: consumed scroll accumulates")
check("if (!motionEnabled || barFocused) return Offset.Zero" in auto, "auto: paused when motion off/focused")
check("LaunchedEffect(barFocused, motionEnabled, thresholdPx)" in auto, "auto: reset anchor on focus/motion/threshold")
check("hidden = false" in auto, "auto: reset shows bar")
check("animateFloatAsState(" in auto, "auto: animated translation")
check("targetValue = if (hidden && !barFocused && motionEnabled) -barHeightPx.toFloat() else 0f" in auto, "auto: hide target")
check("graphicsLayer { translationY = barOffset }" in auto, "auto: graphic layer only")
check("onSizeChanged { barHeightPx = it.height }" in auto, "auto: measure bar height")
check("val topInset = if (barHeightPx > 0) measuredInset else statusTop + 72.dp" in auto, "auto: fallback top inset")
check("focusGroup()" in auto and "onFocusChanged { barFocused = it.hasFocus }" in auto, "auto: focus inside pauses")
check("LocalMotionEnabled.current" in auto, "auto: reduced motion")
check("TODO" not in auto and "FIXME" not in auto, "auto: no TODO")

# --- auto-hide-nav integration: OpenSourceScreen ---
check("val listState = rememberLazyListState()" in opensrc, "open: list state")
check("QfAutoHideNavHost(" in opensrc, "open: host used")
check("topBar = {" in opensrc and "QfTopAppBarBack(" in opensrc, "open: top bar in host")
check("state = listState" in opensrc, "open: list state wired")
check("contentPadding = PaddingValues(start = 16.dp, top = topInset + 10.dp, end = 16.dp, bottom = 28.dp)" in opensrc, "open: top inset padding")
check("statusBarsPadding" not in opensrc, "open: no duplicate status bar padding")
check(opensrc.index("QfAutoHideNavHost(") < opensrc.index("LazyColumn("), "open: top bar overlay before list")
check("FeatureHero(" in opensrc and "LicenseCard()" in opensrc and "OssRow(item)" in opensrc, "open: existing content retained")
check("UsageNotesCard()" in opensrc, "open: usage notes retained")

# --- expandable-status-pill component ---
check("fun QfExpandableStatusPill(" in pill, "pill: composable")
check("messages: List<String>" in pill and "onReadFirst: () -> Unit" in pill, "pill: stateless messages")
check("width: Dp = 244.dp" in pill, "pill: width default 244")
check("durationMs: Int = 240" in pill, "pill: duration default 240")
check("RoundedCornerShape(24.dp)" in pill, "pill: 24dp shape")
check("width.coerceIn(200.dp, 320.dp)" in pill, "pill: width bounds")
check("targetValue = if (open) safeWidth else 148.dp" in pill, "pill: collapsed width 148")
check("targetValue = if (open) 142.dp else 48.dp" in pill, "pill: 48 <-> 142 height")
check(".height(48.dp)" in pill, "pill: 48dp header touch target")
check("CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)" in pill, "pill: ease transition")
check("durationMs.coerceIn(80, 800)" in pill and "snap<Dp>()" in pill, "pill: reduced snap")
check("role = Role.Button" in pill, "pill: button role")
check("stateDescription = if (open) \"已展开\" else \"已收起\"" in pill, "pill: expanded semantics")
check("Key.Escape" in pill, "pill: Escape closes")
check("triggerFocusRequester.requestFocus()" in pill, "pill: focus restore")
check("LiveRegionMode.Polite" in pill, "pill: polite live region")
check("messages.firstOrNull() ?: \"全部已读\"" in pill, "pill: all caught up")
check("\"标为已读\"" in pill and "\"收起\"" in pill, "pill: action labels")
check("import com.toolbox.allinone.ui.theme.QfButton as Button" in pill, "pill: QfButton alias")
check("import androidx.compose.material3.Button" not in pill, "pill: no raw Material3 Button")
check("LocalMotionEnabled.current" in pill, "pill: reduced motion")
check("clearAndSetSemantics { }" in pill, "pill: collapsed content inert semantics")
check("enabled = open" in pill, "pill: collapsed content disabled")
check("TODO" not in pill and "FIXME" not in pill, "pill: no TODO")

# --- pill integration: NotificationCenterScreen ---
check("import com.toolbox.allinone.feel.QfExpandableStatusPill" in noti, "noti: pill import")
check("val unreadRecords = remember(records) { records.filter { !it.read } }" in noti, "noti: unread records")
check("val unreadTitles = remember(unreadRecords)" in noti, "noti: unread titles")
check("item(key = \"unread_status_pill\")" in noti, "noti: stable pill item key")
check("if (historyEnabled && records.isNotEmpty())" in noti, "noti: show pill when history has records")
check("QfExpandableStatusPill(" in noti, "noti: pill call")
check("messages = unreadTitles" in noti, "noti: pill messages wired")
check("onReadFirst = {" in noti, "noti: read callback")
check("container.notifications.markRead(first.id)" in noti, "noti: marks first unread")
check("unreadRecords.firstOrNull()?.let" in noti, "noti: safe first unread")
check("MochiListCard(Modifier.fillMaxWidth())" in noti, "noti: original cards retained")

# --- staggered-text component ---
check("fun QfStaggeredText(" in stag, "stag: composable")
check("staggerMs: Int = 45" in stag, "stag: stagger 45")
check("durationMs: Int = 520" in stag, "stag: duration 520")
check("rise: Dp = 22.dp" in stag, "stag: rise 22")
check("blur: Dp = 6.dp" in stag, "stag: blur 6")
check("maxDelayMs: Int = 0" in stag, "stag: maxDelay default 0")
check("CubicBezierEasing(0.22f, 1f, 0.36f, 1f)" in stag, "stag: official easing")
check("internal fun resolveQfStaggerStagger(" in stag, "stag: stagger resolver")
check("min(staggerMs.toFloat(), maxDelayMs.toFloat() / (visibleCount - 1))" in stag, "stag: maxDelay cap")
check("(durationMs * 0.7f).roundToInt()" in stag, "stag: blur 70 percent")
check("internal fun splitQfStaggerLine(" in stag, "stag: split line")
check("split(Regex(\"\\\\r\\\\n?|\\\\n\"))" in stag, "stag: line splitting")
check("(cp in 0x4E00..0x9FFF)" in stag and "(cp in 0x3400..0x4DBF)" in stag, "stag: CJK ranges")
check("(cp in 0xFF00..0xFFEF)" in stag and "(cp in 0x3000..0x303F)" in stag, "stag: CJK punctuation ranges")
check("units.add(QfStaggerUnit(part, visible = false))" in stag, "stag: whitespace static unit")
check("Character.NON_SPACING_MARK" in stag and "prevCp == QF_STAGGER_ZWJ" in stag, "stag: grapheme combining/ZWJ guard")
check("QfStaggerUnitText(" in stag, "stag: unit view")
check("translationY = (1f - progress.value) * risePx" in stag, "stag: translate only")
check("alpha = progress.value" in stag, "stag: alpha progress")
check("if (blur > 0.dp)" in stag and "unitModifier.blur(remainingBlur)" in stag, "stag: conditional blur")
check("clearAndSetSemantics { contentDescription = label }" in stag, "stag: reads once")
check("FlowRow(" in stag, "stag: wrap layout")
check("key(lineIndex, unitIndex, text, replayKey)" in stag, "stag: remount replay")
check("LocalMotionEnabled.current" in stag, "stag: reduced motion")
check("GlobalScope" not in stag and "Timer(" not in stag and "Handler(" not in stag, "stag: no leaked timers")
check("animateContentSize" not in stag, "stag: no layout animation")
check("TODO" not in stag and "FIXME" not in stag, "stag: no TODO")

# --- staggered-text integration: Settings About title ---
check("import com.toolbox.allinone.feel.QfStaggeredText" in settings, "settings: staggered import")
check("QfStaggeredText(" in settings, "settings: staggered usage")
check("text = \"清风工具箱\"" in settings, "settings: title text")
check("MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)" in settings, "settings: title typography")
check("Text(\"清风工具箱\"" not in settings, "settings: old title replaced")

# --- shared hygiene ---
for name, src in (("auto", auto), ("pill", pill), ("stag", stag)):
    check("import androidx.compose.material3.Button\n" not in src, f"{name}: no raw button import")
check("import androidx.compose.material3.HorizontalDivider" not in pill, "pill: no raw divider import")

passed = sum(1 for ok, _ in checks if ok)
failed = [msg for ok, msg in checks if not ok]
for msg in failed:
    print("FAIL:", msg)
print(f"v63 static checks: {passed}/{len(checks)}")
raise SystemExit(0 if not failed else 1)
