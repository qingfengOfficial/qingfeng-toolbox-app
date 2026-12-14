#!/usr/bin/env python3
"""Round 42 source-contract checks for video-center startup and media-store IO."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
video = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt").read_text()
checks: list[tuple[str, bool]] = []

def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))
    print(f"{'PASS' if condition else 'FAIL'}  {name}")

# Startup state must not parse the SharedPreferences-backed JSON in remember initializers.
check("startup media lists use empty local defaults", all(x in video for x in (
    'mutableStateOf<List<VideoApiSource>>(emptyList())',
    'mutableStateOf<List<VideoServerProfile>>(emptyList())',
    'mutableStateOf<List<VideoEntry>>(emptyList())',
)))
check("startup snapshot reads all media collections", all(x in video for x in (
    'posterDensity = VideoCenterStore.posterDensity(context)',
    'sources = VideoCenterStore.sources(context)',
    'servers = VideoCenterStore.servers(context)',
    'recents = VideoCenterStore.recent(context)',
    'localLibrary = VideoCenterStore.localLibrary(context)',
    'favorites = VideoCenterStore.favorites(context)',
)))
load_start = video.find('LaunchedEffect(context, videoStoreMutex)')
load_end = video.find('val player = remember(context)', load_start)
load = video[load_start:load_end] if load_start >= 0 and load_end > load_start else ""
check("startup storage snapshot is dispatched to IO", "withContext(Dispatchers.IO)" in load and "VideoCenterSnapshot(" in load)
check("startup and writes share one coroutine mutex", "val videoStoreMutex = remember { Mutex() }" in video and "videoStoreMutex.withLock" in video)
check("startup loading state is visible until hydration completes", 'if (!storeReady)' in video and '正在载入本地影厅' in video and 'storeReady = true' in load)

# Click-path writes and larger JSON reads are off the Compose main thread.
play_start = video.find('fun play(entry: VideoEntry)')
play_end = video.find('fun toggleFavorite(entry: VideoEntry)', play_start)
play_block = video[play_start:play_end] if play_start >= 0 and play_end > play_start else ""
check("play starts immediately while recent-history write runs asynchronously", "currentEntry = playable" in play_block and "scope.launch" in play_block and "VideoCenterStore.remember(context, playable)" in play_block and "withContext(Dispatchers.IO)" in play_block)
fav_start = video.find('fun toggleFavorite(entry: VideoEntry)')
fav_end = video.find('fun saveCurrentProgress', fav_start)
fav_block = video[fav_start:fav_end] if fav_start >= 0 and fav_end > fav_start else ""
check("favorite JSON read-modify-write runs on IO", "scope.launch" in fav_block and "withContext(Dispatchers.IO)" in fav_block and "VideoCenterStore.toggleFavorite(context, entry)" in fav_block)
check("periodic progress writes are serialized and off main", "videoStoreMutex.withLock" in video and 'VideoCenterStore.updateProgress(context, entry.copy(positionMs = position, durationMs = duration))' in video and "withContext(Dispatchers.IO)" in video)
check("manual progress persistence remains serialized on IO", 'fun saveCurrentProgress(afterSaved' in video and 'videoStoreMutex.withLock' in video and 'VideoCenterStore.updateProgress(context, progressEntry)' in video)
check("local media add waits for IO persistence before starting playback", "VideoCenterStore.addLocalMedia(context, entry)" in video and "withContext(Dispatchers.IO) { VideoCenterStore.addLocalMedia" in video and "savedLibrary.onSuccess" in video)
check("local media removal runs on IO and reports failure", "withContext(Dispatchers.IO) { VideoCenterStore.removeLocalMedia(context, entry.url) }" in video and "移除失败" in video)
local_picker_start = video.find('val localVideoPicker = rememberLauncherForActivityResult')
local_picker_end = video.find('val exportOvpLauncher', local_picker_start)
local_picker = video[local_picker_start:local_picker_end] if local_picker_start >= 0 and local_picker_end > local_picker_start else ""
check("document-provider display-name query is kept off the main thread", "val name = withContext(Dispatchers.IO)" in local_picker and "contentResolver.query(uri" in local_picker)
check("shared store IO path surfaces persistence errors to the user", "无法更新最近播放" in video and "更新收藏失败" in video and "读取本地媒体资料失败" in video)

failures = [name for name, passed in checks if not passed]
print(f"\n{len(checks) - len(failures)}/{len(checks)} Round 42 video IO assertions passed.")
if failures:
    print("Failed checks:", "; ".join(failures))
    sys.exit(1)
