#!/usr/bin/env python3
"""Round82 music queue consistency / metadata / cancellation regression checks."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
DATA = ROOT / "app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt"
checks: list[tuple[str, bool]] = []


def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + name)

models = (MEDIA / "MediaModels.kt").read_text(encoding="utf-8")
controller = (MEDIA / "MusicPlaybackController.kt").read_text(encoding="utf-8")
prefetch = (MEDIA / "MusicQueuePrefetcher.kt").read_text(encoding="utf-8")
coordinator = (MEDIA / "MusicOnlineQueueCoordinator.kt").read_text(encoding="utf-8")
repository = DATA.read_text(encoding="utf-8")
player_ui = (MEDIA / "MediaPlayerScreen.kt").read_text(encoding="utf-8")

# Metadata survives every queue path, persistence and transition.
check("QueueSong has backward-compatible album metadata", 'val album: String = ""' in models)
check("manual online playback attaches album", "album = song.album" in controller)
check("background prefetch attaches album", "album = song.album" in prefetch)
check("background prefetch preserves cancellation instead of swallowing it", "catch (cancelled: CancellationException)" in prefetch and "throw cancelled" in prefetch and "runCatching {\n                                    MusicApiClient.resolveUrlAnySource" not in prefetch)
check("background prefetch checks coroutine activity before remembering resolved URL", "currentCoroutineContext().ensureActive()" in prefetch)
check("on-demand next-track resolution attaches album", "album = song.album" in coordinator)
check("Media3 transition updates current album", "album = song.album" in repository)
check("Media3 transition does not leak previous track source/quality labels", "playbackSource = song.playbackSource," in repository and "playbackQuality = song.playbackQuality," in repository and "ifBlank { _state.value.playbackSource }" not in repository)
check("initial queue state exposes album", "album = first.album" in repository)
check("queue persistence writes and reads album", 'put("album", s.album)' in repository and 'album = o.optString("album", "")' in repository)
check("restored queue state exposes album", repository.count("album = first.album") >= 2)

# Queue resolution must preserve song identity alongside the actual successful URL.
check("resolved candidates retain their originating OnlineSong", "data class ResolvedCandidate" in coordinator and "song = song" in coordinator)
check("failed first candidate cannot be registered as current", "resolved.first().song.id" in coordinator and "candidateSongs.first().id" not in coordinator)
check("current URL mapping is accepted only when it belongs to the registered list", "songs.any { it.id == resolvedId }" in coordinator)
check("registered ID is reconciled against Media3 current URI", "actualUri" in coordinator and "it.queueSong.uri == actualUri" in coordinator)
check("queue additions use resolved candidates only", "resolved.filter { it.queueSong.uri !in existingUris }" in coordinator)

# Cancellation is propagated; stale requests are invalidated and cannot append.
check("next requests are guarded by a monotonic sequence", "requestSequence = AtomicLong(0L)" in coordinator)
check("new requests cancel the previous active job", "activeJob?.cancel()" in coordinator)
check("network resolve rethrows CancellationException", "catch (cancelled: CancellationException)" in coordinator and "throw cancelled" in coordinator)
check("cancelled jobs check coroutine activity before/after resolution", coordinator.count("currentCoroutineContext().ensureActive()") >= 3)
check("stale job token is checked before mutating queue", "requestSequence.get() != token" in coordinator)
check("playback generation and URI both guard queue append", "latest.playbackGeneration != generation" in coordinator and "latest.uri?.toString() != currentUri" in coordinator)
check("latest job is lazy-started after activeJob installation", "CoroutineStart.LAZY" in coordinator and "activeJob = job" in coordinator and "job.start()" in coordinator)

# Player-facing information panel uses real playback metadata and safe host-only diagnostics.
check("player header exposes a dedicated track-info entry", 'showTrackInfo = true' in player_ui and '"歌曲信息"' in player_ui)
check("track info sheet is connected to the player state", "TrackInfoSheet(" in player_ui and "state = state" in player_ui)
check("track info shows actual source and quality rather than only preferences", 'TrackInfoRow("实际音源", source)' in player_ui and 'TrackInfoRow("实际音质", quality)' in player_ui)
check("track info includes album, position, queue and media format", all(k in player_ui for k in ("state.album", 'TrackInfoRow("播放进度"', 'TrackInfoRow("播放队列"', 'TrackInfoRow("媒体格式"')))
check("online diagnostics show host only, never full signed stream URL", 'uri?.host' in player_ui and 'uri.toString()' not in player_ui[player_ui.find('private fun TrackInfoSheet'):player_ui.find('// ===== 视频区 =====')])
check("network information labels data estimate as approximate", "实际流量会随码率、缓存命中和网络波动变化" in player_ui and "estimatedTraffic" in player_ui)

failed = [name for name, ok in checks if not ok]
print(f"\nRound82 queue-state checks: {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)
