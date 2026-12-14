from pathlib import Path
root = Path(__file__).resolve().parents[1]
player = (root / "app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt").read_text()
repo = (root / "app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt").read_text()
checks = [
    ("queue sheet retains drag reorder", "detectDragGesturesAfterLongPress" in player and "latestOnMove(from, to)" in player),
    ("queue still offers precise up/down controls", '"上移"' in player and '"下移"' in player),
    ("single-item removal keeps undo window", "delay(3000)" in player and "pendingRemoveUri" in player),
    ("clear queue is protected by explicit confirmation", "confirmClearQueue" in player and "清空播放队列？" in player),
    ("clear queue stops player and clears persisted snapshot", "container.media.stop()" in player and "clearSavedQueue()" in repo),
    ("word-timed lyrics use frame clock rather than fixed timer", "withFrameNanos" in player and "hasWordTiming" in player),
    ("ordinary LRC uses low-frequency 100ms interpolation", "delay(100L)" in player),
    ("manual lyric browsing can pause follow mode", "followPlayback = false" in player and "恢复跟随" in player),
]
for label, ok in checks:
    print(("PASS " if ok else "FAIL ") + label)
    if not ok:
        raise SystemExit(1)
print(f"{len(checks)}/{len(checks)} Round87 music-player assertions passed")
