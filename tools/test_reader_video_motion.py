#!/usr/bin/env python3
"""Static motion regression assertions for reader/video polish round 38."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
reader_hub = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt").read_text()
reader_screen = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt").read_text()
video = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt").read_text()
checks = [
    (
        "Reader hub tab transition combines slide, fade and subtle scale",
        all(x in reader_hub for x in (
            "slideInHorizontally(", "slideOutHorizontally(",
            "scaleIn(initialScale = 0.985f", "scaleOut(targetScale = 0.995f",
        )) and "EnterTransition.None togetherWith ExitTransition.None" in reader_hub,
    ),
    (
        "Video hub has its own directional transition",
        all(x in video for x in (
            'label = "video_center_tab_transition"', "slideInHorizontally(",
            "slideOutHorizontally(", "scaleIn(initialScale = 0.988f",
        )) and "EnterTransition.None togetherWith ExitTransition.None" in video,
    ),
    (
        "Reader top chrome animates in and out",
        "visible = readerChromeVisible" in reader_screen
        and "slideInVertically(animationSpec = tween((190 * motionScale).toInt().coerceAtLeast(1))) { -it / 4 }" in reader_screen
        and "slideOutVertically(animationSpec = tween((140 * motionScale).toInt().coerceAtLeast(1))) { -it / 5 }" in reader_screen,
    ),
    (
        "Reader progress chrome animates without animating the long reading text",
        "visible = readerChromeVisible && !loading && error == null && textContent.isNotBlank()" in reader_screen,
    ),
    (
        "Reader bottom chrome has a separate gentle entrance",
        "slideInVertically(animationSpec = tween((190 * motionScale).toInt().coerceAtLeast(1))) { it / 4 }" in reader_screen,
    ),
    (
        "Reader loading view includes a progress indicator",
        "正在整理正文与阅读进度" in reader_screen and "CircularProgressIndicator(" in reader_screen,
    ),
    (
        "Shelf and grid progress fills interpolate",
        reader_hub.count("animateFloatAsState(") >= 2
        and "reader_shelf_progress" in reader_hub and "reader_grid_progress" in reader_hub,
    ),
    (
        "Video playback progress interpolates over a short duration",
        'label = "video_playback_progress"' in video
        and "(240 * motionScale).toInt().coerceAtLeast(1)" in video
        and "progress = animatedProgress" in video,
    ),
    (
        "Poster cards have a pressed scale response",
        "video_poster_press_scale" in video and "posterScale" in video
        and "interactionSource = posterInteraction" in video
        and "if (motionEnabled && posterPressed) 0.975f else 1f" in video,
    ),
    (
        "Player timer notice uses transient enter/exit motion",
        "visible = timerNotice.isNotBlank()" in video
        and "slideInVertically(animationSpec = tween((180 * motionScale).toInt().coerceAtLeast(1))) { it / 5 }" in video,
    ),
    (
        "Playback status and retry controls animate as one grouped panel",
        "visible = statusMessage.isNotBlank()" in video
        and "expandVertically(animationSpec = tween((190 * motionScale).toInt().coerceAtLeast(1)))" in video
        and "VideoStatusCard(statusMessage, warning = statusIsError)" in video,
    ),
    (
        "Motion respects the user setting and no perpetual animation loop was introduced",
        all(x in reader_hub for x in ("LocalMotionEnabled.current", "LocalMotionScale.current"))
        and all(x in reader_screen for x in ("LocalMotionEnabled.current", "LocalMotionScale.current", "EnterTransition.None", "ExitTransition.None"))
        and all(x in video for x in ("LocalMotionEnabled.current", "LocalMotionScale.current", "EnterTransition.None", "ExitTransition.None"))
        and "infiniteRepeatable(" not in reader_hub
        and "infiniteRepeatable(" not in reader_screen
        and "infiniteRepeatable(" not in video,
    ),
]
failed = 0
for label, passed in checks:
    print(("PASS" if passed else "FAIL") + "  " + label)
    failed += not passed
print(f"\n{len(checks) - failed}/{len(checks)} motion regression assertions passed.")
raise SystemExit(1 if failed else 0)
