#!/usr/bin/env python3
"""Static checks for Round v2.6 follow-up: white noise and backup/restore upgrades."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCREENS = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens"
VERSION = ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt"
CHANGELOG = ROOT / "CHANGELOG_v2.6.md"

noise = (SCREENS / "WhiteNoiseScreen.kt").read_text()
backup = (SCREENS / "BackupRestoreScreen.kt").read_text()
version = VERSION.read_text()
changelog = CHANGELOG.read_text()

checks = [
    ("white noise remembers type volume timer and fade setting",
     'NOISE_PREFS = "toolbox_white_noise"' in noise
     and 'putString("type", type.name)' in noise
     and 'putFloat("volume", volume)' in noise
     and 'putInt("timer", timerMinutes)' in noise
     and 'putBoolean("fade_out", fadeOutEnabled)' in noise),
    ("white noise has eight preset timers and custom minute input",
     "SLEEP_PRESETS = listOf(0, 10, 15, 20, 30, 45, 60, 90)" in noise
     and 'label = { Text("自定义分钟") }' in noise
     and "value !in 1..240" in noise),
    ("white noise fades out in final fifteen seconds",
     "FADE_OUT_MS = 15_000L" in noise
     and "leftMillis <= FADE_OUT_MS" in noise
     and "volume * (leftMillis.toFloat() / FADE_OUT_MS.toFloat())" in noise
     and "Switch(checked = fadeOutEnabled" in noise),
    ("white noise adds breathing pulse and animated type switch",
     "rememberInfiniteTransition" in noise and "graphicsLayer" in noise
     and "AnimatedContent(" in noise and "noiseTypeTransition" in noise),
    ("white noise removes upstream brand from UI and comments",
     "Moodist" not in noise and "内置的 5 段音频" in noise),
    ("backup previews metadata before writing",
     "BackupPreview(" in backup and "inspectBackup(context, uri)" in backup
     and 'pendingImport = it' in backup and 'title = { Text("确认恢复此备份？") }' in backup
     and "finishRestore(preview)" in backup),
    ("backup preview enforces size format and version limits",
     "total <= 20 * 1024 * 1024" in backup
     and 'root.optString("format") == BACKUP_FORMAT' in backup
     and "version in 1..1" in backup),
    ("backup keeps recent history without file paths",
     "BACKUP_MAX_HISTORY = 6" in backup
     and 'put("time", item.time)' in backup and 'put("action", item.action)' in backup
     and 'put("detail", item.detail.take(180))' in backup and 'put("success", item.success)' in backup
     and 'put("uri"' not in backup and 'put("path"' not in backup),
    ("backup records export restore success and failure with clear action",
     'action = "导出备份"' in backup and 'action = "恢复备份"' in backup
     and "success = it.message" not in backup and "clearBackupHistory(context)" in backup
     and '"最近备份与恢复"' in backup),
    ("announcement records white noise and backup upgrades",
     "白噪音增强：新增 8 档定时预设" in version and "备份恢复增强：选择备份文件后先解析预览" in version),
    ("changelog records white noise and backup upgrades",
     "白噪音：新增 8 档定时预设" in changelog and "备份恢复：选择备份文件后先解析预览" in changelog),
]

passed = 0
for name, ok in checks:
    print(("PASS  " if ok else "FAIL  ") + name)
    passed += 1 if ok else 0
print(f"{passed}/{len(checks)} noise/backup checks passed")
raise SystemExit(0 if passed == len(checks) else 1)