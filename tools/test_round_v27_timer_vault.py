#!/usr/bin/env python3
"""Static checks for Round v2.6 follow-up: timer redesign and secret vault enhancements."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCREENS = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens"
VERSION = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
CHANGELOG = ROOT / "CHANGELOG_v2.6.md"

timer = (SCREENS / "TimerScreen.kt").read_text()
vault = (SCREENS / "SecretVaultScreen.kt").read_text()
version = VERSION.read_text()
changelog = CHANGELOG.read_text()

checks = [
    ("timer uses shared back top bar and animated tab transition",
     "QfTopAppBarBack(" in timer and "AnimatedContent(" in timer and "timerTabTransition" in timer),
    ("stopwatch supports pause resume and lap split deltas",
     "data class LapEntry(val totalMs: Long, val splitMs: Long)" in timer
     and 'Text(if (elapsed > 0L) "继续" else "开始")' in timer
     and "val split = (now - previousTotal).coerceAtLeast(0L)" in timer),
    ("stopwatch marks fastest and slowest laps",
     "val bestSplit = if (laps.size >= 2)" in timer
     and "val worstSplit = if (laps.size >= 2)" in timer
     and '"最快"' in timer and '"最慢"' in timer),
    ("countdown provides nine preset durations",
     timer.count(' to "') >= 9 and '"25 分钟"' in timer and '"1 小时"' in timer),
    ("countdown supports hour minute second custom input",
     'DurationField(inputH,' in timer and 'DurationField(inputM,' in timer and 'DurationField(inputS,' in timer
     and "分和秒需在 0–59 之间" in timer),
    ("countdown draws animated ring progress",
     "Canvas(Modifier.fillMaxSize())" in timer and "drawArc(" in timer and "countdownRing" in timer),
    ("countdown rings haptic feedback and remembers duration",
     "ToneGenerator(AudioManager.STREAM_ALARM, 85)" in timer
     and "HapticFeedbackType.LongPress" in timer
     and "KEY_LAST_DURATION" in timer and "prefs.edit().putInt(KEY_LAST_DURATION, safe)" in timer),
    ("vault adds search tag filter and sorting",
     'placeholder = { Text("搜索名称、分类或备注") }' in vault
     and "selectedTag" in vault and "sortRecent" in vault and '"最近更新"' in vault and '"按名称"' in vault),
    ("vault filters metadata only and keeps older backups compatible",
     "item.name.lowercase(Locale.getDefault()).contains(keyword)" in vault
     and "item.updatedAt > 0L" in vault
     and 'it.optLong("updatedAt", 0L)' in vault
     and 'put("updatedAt", item.updatedAt)' in vault),
    ("vault auto hides revealed secrets after fifteen seconds",
     "LaunchedEffect(revealed)" in vault and "delay(15_000)" in vault and "revealed = emptySet()" in vault),
    ("vault delete asks for confirmation",
     'title = { Text("删除密钥？") }' in vault and "pendingDelete" in vault and "AlertDialog(" in vault),
    ("vault editor validates input and can toggle secret visibility",
     '"请填写名称"' in vault and '"请填写密钥内容"' in vault
     and "secretVisible = !secretVisible" in vault and "PasswordVisualTransformation()" in vault),
    ("vault list animates and uses scaffold snackbar host",
     ".animateItem()" in vault and "SnackbarHost(snackbarHostState)" in vault and "snackbarHost =" in vault),
    ("announcement records timer and vault upgrades",
     "计时器重做：秒表支持暂停/继续" in version and "密钥保管箱增强：新增搜索、分类筛选" in version),
    ("changelog records timer and vault upgrades",
     "计时器：秒表支持暂停/继续" in changelog and "密钥保管箱：新增搜索、分类筛选" in changelog),
]

passed = 0
for name, ok in checks:
    print(("PASS  " if ok else "FAIL  ") + name)
    passed += 1 if ok else 0
print(f"{passed}/{len(checks)} timer/vault checks passed")
raise SystemExit(0 if passed == len(checks) else 1)