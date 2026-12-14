#!/usr/bin/env python3
"""Round 41 source-contract regression checks for cache invalidation and video progress IO."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
cache = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicLyricsCache.kt").read_text()
video = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt").read_text()
checks = []

def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))
    print(f"{'PASS' if condition else 'FAIL'}  {name}")

# A write must never claim it persisted the newer generation when the write started
# under an older generation. If clear races with saveDisk, remove the stale snapshot.
write_block_start = cache.find("saveDisk(context, merged)")
write_block_end = cache.find("/** Returns an inexpensive count", write_block_start)
write_block = cache[write_block_start:write_block_end] if write_block_start >= 0 and write_block_end > write_block_start else ""
check("lyrics writes record the generation that created the snapshot", "persistedGeneration = operationGeneration" in write_block)
check("lyrics write detects clear racing after disk write", "if (operationGeneration != generation.get())" in write_block)
check("raced stale lyric snapshot is removed before releasing disk mutex", "prepareDiskGeneration(context)" in write_block and write_block.find("saveDisk(context, merged)") < write_block.find("prepareDiskGeneration(context)"))
check("normal lyric write updates disk count only for current generation", "diskCount = merged.size.coerceAtMost(MAX_DISK)" in write_block and "else {" in write_block)

# UI-triggered progress save must snapshot the player, persist on IO, and defer navigation
# until persistence has completed so old progress cannot reorder the Recent list.
save_start = video.find("fun saveCurrentProgress(afterSaved")
save_end = video.find("fun applyExternalSubtitle", save_start)
save_block = video[save_start:save_end] if save_start >= 0 and save_end > save_start else ""
check("manual video progress save dispatches JSON store work to IO", "withContext(Dispatchers.IO)" in save_block and "VideoCenterStore.updateProgress(context, progressEntry)" in save_block)
check("video progress values are captured before asynchronous save", "val progressEntry = entry.copy(" in save_block and "player.currentPosition.coerceAtLeast(0L)" in save_block)
check("navigation callback runs after progress persistence attempt", save_block.find("snapshots.onSuccess") < save_block.rfind("afterSaved?.invoke()"))
check("progress-save error feedback survives next/previous navigation", save_block.rfind("afterSaved?.invoke()") < save_block.find("snapshots.onFailure"))
check("manual progress save refreshes both recent and local library snapshots", "VideoCenterStore.recent(context) to if (entry.local) VideoCenterStore.localLibrary(context) else null" in save_block)
check("BackHandler waits for progress save before leaving player", "saveCurrentProgress {" in video[video.find("BackHandler(enabled = currentEntry") : video.find("if (showSourceEditor")])
check("previous/next actions wait for progress save before changing item", "onPlayPrevious = {\n                val index" in video and "onPlayNext = {\n                val index" in video and video.count("saveCurrentProgress {") >= 4)

failures = [name for name, passed in checks if not passed]
print(f"\n{len(checks) - len(failures)}/{len(checks)} Round 41 maturity assertions passed.")
if failures:
    print("Failed checks:", "; ".join(failures))
    sys.exit(1)
