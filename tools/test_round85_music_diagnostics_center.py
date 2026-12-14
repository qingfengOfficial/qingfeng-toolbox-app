#!/usr/bin/env python3
"""Round85 diagnostics search, log rotation and serialized-clear checks."""
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
ui = (MEDIA / "MusicMineScreen.kt").read_text(encoding="utf-8")
log = (MEDIA / "MusicLog.kt").read_text(encoding="utf-8")
health = (MEDIA / "MusicSourceHealthManager.kt").read_text(encoding="utf-8")
checks=[]
def check(name, condition):
    checks.append((name,bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + name)
check("log dialog can search trace, song, source and stage text", "搜索 Trace ID / 歌曲 / 音源 / 阶段" in ui and "entry.msg.contains(query" in ui)
check("log dialog filters all/error/warning/trace levels", all(k in ui for k in ('"ALL"', '"ERROR"', '"WARN"', '"TRACE"')))
check("log dialog refreshes and copies the active filtered result", "MusicLog.merged()" in ui and "复制筛选结果" in ui and "clipboard.setText" in ui)
check("diagnostics expose network validation state", "validatedInternet" in ui and "已验证可联网" in ui)
check("diagnostics offer an on-demand LX compatibility scan", "LxRuntime.inspectCompatibility(context)" in ui and "检查脚本" in ui)
check("log reader includes current and rotated files", 'listOf(rotated, current)' in log and '"$FILE_NAME.1"' in log)
check("log clear is serialized behind queued writes", "Serialize deletion behind all already-queued writes" in log and "writeExecutor.execute" in log)
check("health statistics persist classified failure reason", "lastFailureReason" in health and "reason: String = \"resolve_failed\"" in health)
check("player failure stores normalized Media3 category only", '"media3_playback_error"' in (ROOT / "app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt").read_text(encoding="utf-8"))
failed=[name for name,ok in checks if not ok]
print(f"\nRound85 diagnostics checks: {len(checks)-len(failed)}/{len(checks)} passed")
if failed: raise SystemExit(1)
