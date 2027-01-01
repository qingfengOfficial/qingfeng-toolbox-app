#!/usr/bin/env python3
"""v67 静态验收：FeelCurve password-visibility / notification-bell / flip-card-reveal / swipe-to-delete / progress-steps。"""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/toolbox/allinone"
FEEL = JAVA / "feel"
PASSWORD = FEEL / "FeelCurvePasswordVisibility.kt"
BELL = FEEL / "FeelCurveNotificationBell.kt"
FLIP = FEEL / "FeelCurveFlipCard.kt"
SWIPE = FEEL / "FeelCurveSwipeToDelete.kt"
STEPS = FEEL / "FeelCurveProgressSteps.kt"
VAULT = JAVA / "ui/screens/SecretVaultScreen.kt"
SETTINGS = JAVA / "ui/screens/SettingsScreen.kt"
OPEN = JAVA / "ui/screens/OpenSourceScreen.kt"
TODO = JAVA / "ui/screens/TodoScreen.kt"
BACKUP = JAVA / "ui/screens/BackupRestoreScreen.kt"

checks = []
def check(cond, msg):
    checks.append((bool(cond), msg))

for p in (PASSWORD, BELL, FLIP, SWIPE, STEPS, VAULT, SETTINGS, OPEN, TODO, BACKUP):
    check(p.exists(), f"missing {p.name}")

password = PASSWORD.read_text(encoding="utf-8")
bell = BELL.read_text(encoding="utf-8")
flip = FLIP.read_text(encoding="utf-8")
swipe = SWIPE.read_text(encoding="utf-8")
steps = STEPS.read_text(encoding="utf-8")
vault = VAULT.read_text(encoding="utf-8")
settings = SETTINGS.read_text(encoding="utf-8")
opensrc = OPEN.read_text(encoding="utf-8")
todo = TODO.read_text(encoding="utf-8")
backup = BACKUP.read_text(encoding="utf-8")

# --- password-visibility component ---
check("object QfPasswordVisibilityDefaults" in password, "pwd: defaults object")
check("const val Angle: Float = 45f" in password, "pwd: angle 45")
check("const val DurationMs: Int = 320" in password, "pwd: duration 320")
check("const val StaggerMs: Int = 30" in password, "pwd: stagger 30")
check("const val RiseDp: Float = 8f" in password, "pwd: rise 8")
check("const val TimeoutSeconds: Int = 6" in password, "pwd: timeout 6")
check("val ButtonSize = 44.dp" in password, "pwd: 44dp button")
check("internal fun splitQfPasswordGraphemes(text: String): List<String>" in password, "pwd: grapheme splitter")
check("BreakIterator.getCharacterInstance()" in password and "end != BreakIterator.DONE" in password, "pwd: BreakIterator")
check("fun QfPasswordVisibilityButton(" in password, "pwd: button composable")
check("open: Boolean," in password and "onOpenChange: (Boolean) -> Unit" in password, "pwd: button params")
check("timeoutSeconds: Int = QfPasswordVisibilityDefaults.TimeoutSeconds" in password and "onTimeout: (() -> Unit)? = null" in password, "pwd: timeout params")
check("delay(timeoutSeconds * 1000L)" in password and "if (callback != null) callback() else onOpenChangeLatest.value(false)" in password, "pwd: auto hide timeout")
check("IconButton(" in password and "contentDescription = if (open) \"隐藏密码\" else \"显示密码\"" in password, "pwd: accessible button")
check("stateDescription = if (open) \"已显示\" else \"已隐藏\"" in password, "pwd: button state semantics")
check("onFocusChanged { focused = it.isFocused }" in password and "if (focused) 2.dp else 0.dp" in password, "pwd: focus ring")
check("Canvas(Modifier.size(24.dp))" in password and "quadraticBezierTo(" in password, "pwd: eye canvas")
check("rotate(degrees = -safeAngle * (1f - progress), pivot = center)" in password, "pwd: slash rotates by angle")
check("scale(scaleX = 1f, scaleY = slashScale, pivot = center)" in password and "slashScale = (1f - progress)" in password, "pwd: slash collapses")
check("tween(feel.ms(safeDuration), easing = QfPasswordEase)" in password and "if (feel.enabled)" in password, "pwd: duration + reduced motion")
check("fun QfPasswordRevealText(" in password, "pwd: reveal text composable")
check("visible: Boolean," in password and "plain: String," in password and "masked: String = \"••••••••••••\"" in password, "pwd: reveal params")
check("FlowRow(" in password and "ExperimentalLayoutApi" in password, "pwd: FlowRow wrap")
check("contentDescription = \"密钥已隐藏\"" in password and "contentDescription = plain" in password, "pwd: hidden/revealed semantics")
check("liveRegion = LiveRegionMode.Polite" in password, "pwd: live region")
check("clearAndSetSemantics" in password, "pwd: reveal children semantics cleared")
check("remember { Animatable(if (enabled) 0f else 1f) }" in password, "pwd: per-cell Animatable")
check("alpha = p" in password and "translationY = (1f - p) * risePx" in password, "pwd: cell fade + rise")
check("val scale = 0.65f + 0.35f * p" in password and "scaleX = scale" in password and "scaleY = scale" in password, "pwd: cell scale")
check("delayMillis = (index * staggerMs).coerceAtMost(600)" in password, "pwd: stagger delay")
check("progress.snapTo(1f)" in password and "if (!enabled)" in password, "pwd: reduced motion direct")
check("TODO" not in password and "FIXME" not in password, "pwd: no TODO")

# --- password integration: SecretVault ---
check("import com.toolbox.allinone.feel.QfPasswordVisibilityButton" in vault, "vault: visibility import")
check("import com.toolbox.allinone.feel.QfPasswordRevealText" in vault, "vault: reveal import")
check("QfPasswordRevealText(" in vault and "visible = revealed" in vault and "plain = displayValue" in vault, "vault: reveal text wired")
check("QfPasswordVisibilityButton(" in vault and "open = secretVisible" in vault, "vault: visibility button wired")
check("timeoutSeconds = 6" in vault and "onTimeout = { secretVisible = false }" in vault, "vault: 6s auto hide wired")
check("secure = !secretVisible" in vault, "vault: secure flag really toggles")
check("secure = true," not in vault, "vault: old fixed secure removed")
check("IconButton(onClick = { secretVisible = !secretVisible })" not in vault, "vault: old icon-only toggle removed")
check("密钥已明文显示，6 秒后自动隐藏" in vault, "vault: auto hide hint")
check("已显示的密钥 15 秒后自动隐藏" in vault, "vault: 15s card hint retained")

# --- notification-bell component ---
check("object QfNotificationBellDefaults" in bell, "bell: defaults object")
check("const val Angle: Float = 20f" in bell, "bell: angle 20")
check("const val DurationMs: Int = 320" in bell, "bell: duration 320")
check("val Size = 48.dp" in bell and "val IconSize = 36.dp" in bell, "bell: 48dp touch, 36dp icon")
check("floatArrayOf(0f, 1f, -0.8f, 0.55f, -0.29f, 0.12f, 0f)" in bell, "bell: body swing keyframes")
check("floatArrayOf(0f, -0.75f, 0.65f, -0.42f, 0.21f, 0f)" in bell, "bell: tongue keyframes")
check("0.72f + 0.41f * fraction.coerceIn(0f, 1f)" in bell, "bell: wave scale")
check("if (f < 0.35f) f / 0.35f else 1f - (f - 0.35f) / 0.65f" in bell, "bell: wave alpha")
check("fun QfNotificationBellToggle(" in bell, "bell: toggle composable")
check("checked: Boolean," in bell and "onCheckedChange: (Boolean) -> Unit" in bell, "bell: params")
check("angle: Float = QfNotificationBellDefaults.Angle" in bell and "durationMs: Int = QfNotificationBellDefaults.DurationMs" in bell, "bell: default params")
check("toggleable(" in bell and "role = Role.Switch" in bell, "bell: switch semantics")
check("contentDescription = contentDescription" in bell and "stateDescription = if (checked) \"已开启\" else \"已关闭\"" in bell, "bell: accessible text")
check("onFocusChanged { focused = it.isFocused }" in bell and "if (focused) 2.dp else 0.dp" in bell, "bell: focus ring")
check("var initialized by remember { mutableStateOf(false) }" in bell and "if (!initialized) {" in bell, "bell: skip first-frame animation")
check("total * 0.14f" in bell and "total * 0.86f" in bell and "total * 0.16f" in bell, "bell: tongue/wave offsets")
check("swing.animateTo(1f, tween(total, easing = LinearEasing))" in bell, "bell: swing animation")
check("Canvas(Modifier.size(QfNotificationBellDefaults.IconSize))" in bell, "bell: vector bell canvas")
check("scaleX = dotScale" in bell and "alpha = dotScale" in bell, "bell: dot scale animation")
check("if (!feel.enabled)" in bell and "snapTo(0f)" in bell, "bell: reduced motion")
check("POST_NOTIFICATIONS" not in bell and "requestPermission" not in bell, "bell: no permission request")
check("TODO" not in bell and "FIXME" not in bell, "bell: no TODO")

# --- notification-bell integration: Settings ---
check("import com.toolbox.allinone.feel.QfNotificationBellToggle" in settings, "settings: bell import")
check('SettingsNotificationBellRow("通知开关", "天气预警、计时器、测速结果等状态通知", Icons.Default.Notifications, showNotif) { showNotif = it; save("show_notif", it) }' in settings, "settings: bell row wired")
check('save("show_notif", it)' in settings and "show_notif" in settings, "settings: pref write retained")
check("private fun SettingsNotificationBellRow(" in settings and "MochiListRow(" in settings, "settings: row helper")
check("QfNotificationBellToggle(" in settings and "contentDescription = title" in settings, "settings: bell toggle in row")
check("fun SettingsSwitch(" in settings and "MochiSwitchControl(" in settings, "settings: generic switch unchanged")

# --- flip-card-reveal component ---
check("object QfFlipCardDefaults" in flip, "flip: defaults object")
check("const val FlipMs: Int = 520" in flip, "flip: 520ms")
check("const val Perspective: Float = 1000f" in flip, "flip: perspective 1000")
check("val Lift: Dp = 6.dp" in flip, "flip: lift 6dp")
check("CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)" in flip, "flip: official ease")
check("fun QfFlipCard(" in flip, "flip: composable")
check("flipMs: Int = QfFlipCardDefaults.FlipMs" in flip and "perspective: Float = QfFlipCardDefaults.Perspective" in flip and "lift: Dp = QfFlipCardDefaults.Lift" in flip, "flip: params")
check("var flipped by remember { mutableStateOf(false) }" in flip, "flip: internal state")
check("targetValue = if (flipped) 180f else 0f" in flip, "flip: 0..180 angle")
check("graphicsLayer {" in flip and "rotationY = currentAngle" in flip and "rotationY = currentAngle - 180f" in flip, "flip: front/back rotation")
check("cameraDistance = cameraDistancePx" in flip and "safePerspective * densityState.density" in flip, "flip: perspective camera")
check("-liftPx * sin(currentAngle * PI / 180.0).toFloat()" in flip, "flip: lift by sine")
check("alpha = if (currentAngle <= 90f) 1f else 0f" in flip and "alpha = if (currentAngle > 90f) 1f else 0f" in flip, "flip: face alpha switch")
check("height(IntrinsicSize.Max)" in flip and "fillMaxHeight()" in flip, "flip: equal height faces")
check("clearAndSetSemantics {}" in flip, "flip: hidden face semantics inert")
check("Key.Escape" in flip and "onPreviewKeyEvent" in flip, "flip: Escape flips back")
check("role = Role.Button" in flip and "clickable(" in flip, "flip: button semantics")
check("stateDescription = if (flipped) backDescription else frontDescription" in flip, "flip: state description")
check("if (feel.enabled) tween(feel.ms(safeFlipMs), easing = QfFlipEase) else tween(0)" in flip, "flip: reduced motion")
check("TODO" not in flip and "FIXME" not in flip, "flip: no TODO")

# --- flip-card integration: OpenSource LicenseCard ---
check("import com.toolbox.allinone.feel.QfFlipCard" in opensrc, "open: flip import")
check("LicenseCard()" in opensrc and "QfFlipCard(" in opensrc, "open: license card uses flip")
check("frontDescription = \"本项目许可摘要，点按查看许可文件\"" in opensrc, "open: front description")
check("backDescription = \"许可文件清单，点按翻回摘要\"" in opensrc, "open: back description")
check("清风工具箱以 AGPL-3.0 发布。上游代码的版权归各自作者所有，本项目的修改不改变其原有许可；" in opensrc, "open: first license paragraph retained")
check("分发本应用时应同时提供本项目的完整源码。" in opensrc, "open: first paragraph ending retained")
check("许可全文与 NOTICE 随源码提供：licenses/、reader-core/NOTICE/、app/src/main/assets/licenses/FASTSHARE_MIT.txt、LYRICO_APACHE-2.0.txt、GARBAGE_SORT_NOTICE.txt、MOODIST_MIT.txt、BAZI_NOTICE.txt、MOLAN_NOTICE.txt、CALC_REF_GPL-3.0.txt、UNIT_REF_GPL-3.0.txt。" in opensrc, "open: second license paragraph retained")
check("点按查看许可文件" in opensrc and "点按翻回摘要" in opensrc, "open: flip hints")
check("RoundedCornerShape(22.dp)" in opensrc and "primary.copy(alpha = 0.10f)" in opensrc and "primary.copy(alpha = 0.22f)" in opensrc, "open: original card visual retained")
check("OssRow(item)" in opensrc and "UsageNotesCard()" in opensrc, "open: existing content retained")

# --- swipe-to-delete component ---
check("object QfSwipeToDeleteDefaults" in swipe, "swipe: defaults object")
check("const val ThresholdPercent: Float = 0.6f" in swipe, "swipe: 60% threshold")
check("const val SnapMs: Int = 280" in swipe, "swipe: 280ms snap")
check("val Travel: Dp = 96.dp" in swipe, "swipe: travel 96")
check("val ActionWidth: Dp = 84.dp" in swipe, "swipe: action 84")
check("val MinHeight: Dp = 56.dp" in swipe, "swipe: min height 56")
check("fun QfSwipeToDeleteRow(" in swipe, "swipe: row composable")
check("open: Boolean," in swipe and "onOpenChange: (Boolean) -> Unit" in swipe and "onDelete: () -> Unit" in swipe, "swipe: params")
check("detectHorizontalDragGestures(" in swipe, "swipe: horizontal drag")
check("(dragAccumulated - drag).coerceIn(0f, travelPx)" in swipe, "swipe: drag clamped to travel")
check("travelPx * thresholdPercent.coerceIn(0.2f, 0.9f)" in swipe, "swipe: threshold formula")
check("settle(settled, settled >= thresholdPx)" in swipe, "swipe: release threshold")
check("settle(dragX.floatValue, openLatest.value)" in swipe, "swipe: cancel restores previous state")
check("Key.Escape" in swipe and "onPreviewKeyEvent" in swipe, "swipe: Escape cancels drag")
check("dragJob[0]?.cancel()" in swipe and "onOpenChangeLatest.value(targetOpen)" in swipe, "swipe: job cancel + open sync")
check("translationX = -reveal()" in swipe, "swipe: only content translationX")
check("graphicsLayer { translationX = -reveal() }" in swipe, "swipe: layer transform")
check("MaterialTheme.colorScheme.error" in swipe and "Icons.Default.Delete" in swipe, "swipe: delete action")
check("Modifier.clearAndSetSemantics {}" in swipe and "if (open)" in swipe, "swipe: closed action semantics inert")
check("stateDescription = if (open) \"已展开删除操作\" else \"未展开删除操作\"" in swipe, "swipe: row state description")
check("if (!feel.enabled) offset.snapTo(target)" in swipe, "swipe: reduced motion snap")
check("TODO" not in swipe and "FIXME" not in swipe, "swipe: no TODO")

# --- swipe integration: TodoScreen ---
check("import com.toolbox.allinone.feel.QfSwipeToDeleteRow" in todo, "todo: swipe import")
check("var swipedId by remember { mutableStateOf<Long?>(null) }" in todo, "todo: single open id")
check("QfSwipeToDeleteRow(" in todo and "open = swipedId == item.id" in todo, "todo: row wired")
check("swipedId = when {" in todo and "open -> item.id" in todo and "swipedId == item.id -> null" in todo, "todo: single open coordination")
check("modifier = Modifier.animateItem()," in todo, "todo: animateItem on swipe wrapper")
check("TodoRow(" in todo and "modifier = Modifier," in todo, "todo: animateItem moved off TodoRow")
check("LaunchedEffect(filter)" in todo and "swipedId = null" in todo, "todo: filter change clears swipe state")
check("QfDrawCheckbox(checked = item.done, onCheckedChange = { onToggleDone() }, size = 28.dp)" in todo, "todo: v66 draw checkbox retained")
check("BurstStar(" in todo, "todo: important burst retained")
check("Icon(Icons.Default.DeleteOutline, \"删除\"" in todo, "todo: row delete button retained")
check("if (swipedId == item.id) swipedId = null" in todo, "todo: delete clears swipe state")

# --- progress-steps component ---
check("object QfProgressStepsDefaults" in steps, "steps: defaults object")
check("const val Steps: Int = 4" in steps, "steps: 4 steps")
check("const val LineMs: Int = 380" in steps, "steps: 380ms line")
check("val NodeSize: Dp = 28.dp" in steps, "steps: node 28")
check("fun QfProgressSteps(" in steps, "steps: composable")
check("labels: List<String>," in steps and "currentStep: Int," in steps and "hints: List<String> = emptyList()" in steps, "steps: params")
check("onStepChange: ((Int) -> Unit)? = null" in steps and "lineMs: Int = QfProgressStepsDefaults.LineMs" in steps, "steps: optional controls")
check("animateFloatAsState(" in steps and "easing = LinearEasing" in steps, "steps: linear progress")
check("val fraction = (animatedStep - index).coerceIn(0f, 1f)" in steps, "steps: line fill fraction")
check("fraction > 0f" in steps and "Offset(start + (end - start) * fraction, y)" in steps, "steps: active line draw")
check("done = index < safeCurrent" in steps and "current = index == safeCurrent" in steps, "steps: done/current derivation")
check("targetValue = if (current) 1.12f else 1f" in steps, "steps: current scale 1.12")
check("Icons.Default.Check" in steps, "steps: check icon")
check("nodeSize * 0.5f" in steps, "steps: icon size")
check("maxOf(44.dp, safeNode + 12.dp)" in steps, "steps: 44dp touch row")
check("clickable(role = Role.Button, onClick = onClick)" in steps, "steps: clickable nodes")
check('contentDescription = "第 ${index + 1} 步，共 $count 步：$label"' in steps, "steps: node a11y")
check("stateDescription = state" in steps, "steps: node state a11y")
check("enabled = safeCurrent > 0" in steps and "enabled = safeCurrent < last" in steps, "steps: prev/next bounds")
check("hints.getOrNull(safeCurrent)" in steps, "steps: current hint")
check("if (feel.enabled) tween(moveMs, easing = FastOutSlowInEasing) else tween(0)" in steps, "steps: reduced motion")
check("else tween<Color>(0)" in steps, "steps: reduced motion colors")
check("TODO" not in steps and "FIXME" not in steps, "steps: no TODO")

# --- progress-steps integration: BackupRestore ---
check("import com.toolbox.allinone.feel.QfProgressSteps" in backup, "backup: steps import")
check("val restoreStep = when {" in backup and "busy -> 2" in backup, "backup: step derivation")
check('status?.startsWith("恢复完成") == true && !isError -> 3' in backup, "backup: complete step")
check("pendingImport != null -> 1" in backup, "backup: preview step")
check('status?.startsWith("恢复失败") == true -> 2' in backup, "backup: failure step")
check('labels = listOf("选择备份", "核对内容", "合并恢复", "完成")' in backup, "backup: labels")
check("currentStep = restoreStep" in backup, "backup: step wired")
check('"选择要恢复的备份文件并解析预览"' in backup and '"核对备份内容与数量，确认后才会写入"' in backup, "backup: hints wired")
check(backup.index("FeatureHero(") < backup.index("QfProgressSteps("), "backup: steps placed after hero")
check('title = "重要数据，自己掌控"' in backup and "创建备份文件" in backup and "选择备份文件并预览" in backup, "backup: existing actions retained")

# --- shared hygiene ---
for name, src in (("password", password), ("bell", bell), ("flip", flip), ("swipe", swipe), ("steps", steps)):
    check("import androidx.compose.material3.Button\n" not in src, f"{name}: no raw button import")
    check("GlobalScope" not in src and "Timer(" not in src and "Handler(" not in src, f"{name}: no leaked timers")
    check("Color(0x" not in src, f"{name}: no hardcoded colors")
    check("QfButton as Button" in src or name not in ("steps",), f"{name}: theme button alias where needed")
    check("rememberFeelConfig()" in src, f"{name}: uses shared feel config")

passed = sum(1 for ok, _ in checks if ok)
failed = [msg for ok, msg in checks if not ok]
for msg in failed:
    print("FAIL:", msg)
print(f"v67 static checks: {passed}/{len(checks)}")
raise SystemExit(0 if not failed else 1)
