#!/usr/bin/env python3
"""Regression checks for video fullscreen controls and workspace-aware navigation motion."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
video = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt").read_text(encoding="utf-8")
main = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt").read_text(encoding="utf-8")
checks = [
    (
        "fullscreen back affordance exits fullscreen instead of stopping playback",
        'Surface(onClick = onToggleFullscreen, shape = CircleShape' in video
        and 'contentDescription = "退出全屏"' in video
        and 'contentDescription = "退出播放"' not in video,
    ),
    (
        "fullscreen controls do not expose two duplicate exit-fullscreen buttons",
        video.count('contentDescription = "退出全屏"') == 1
        and 'Icons.Default.FullscreenExit' not in video,
    ),
    (
        "sleep timer stays inset from the fullscreen display edge",
        'Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)' in video and 'onClick = { showSleepTimer = true; revealFullscreenControls() }' in video,
    ),
    (
        "forward navigation transition distinguishes fullscreen workspace routes",
        'val featureTransition = isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||\n                    isFullScreenFeatureRoute(targetState.destination.route.orEmpty())' in main
        and 'if (featureTransition) width / 48 else width / 28' in main,
    ),
    (
        "back navigation transition distinguishes fullscreen workspace routes",
        main.count('val featureTransition = isFullScreenFeatureRoute(initialState.destination.route.orEmpty()) ||') == 4
        and 'if (featureTransition) width / 64 else width / 36' in main
        and 'if (featureTransition) -width / 48 else -width / 28' in main,
    ),
    (
        "workspace transitions have bounded durations and retain user motion preference",
        'coerceIn(90, 260)' in main and 'coerceIn(80, 220)' in main
        and main.count('if (!motionEnabled) androidx.compose.animation.EnterTransition.None') >= 2
        and main.count('if (!motionEnabled) androidx.compose.animation.ExitTransition.None') >= 2,
    ),
]
failed = []
for label, passed in checks:
    print(("PASS" if passed else "FAIL") + "  " + label)
    if not passed:
        failed.append(label)
print(f"\n{len(checks) - len(failed)}/{len(checks)} Round51 video/navigation assertions passed.")
raise SystemExit(1 if failed else 0)
