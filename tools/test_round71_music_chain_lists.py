#!/usr/bin/env python3
"""Round71 music-chain and metadata-list static regression checks."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
checks = []


def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + name)


resolver = (MEDIA / "MusicPlaybackResolver.kt").read_text(encoding="utf-8")
coordinator = (MEDIA / "MusicRequestCoordinator.kt").read_text(encoding="utf-8")
cache = (MEDIA / "MusicUrlCache.kt").read_text(encoding="utf-8")
search = (MEDIA / "MusicSearchScreen.kt").read_text(encoding="utf-8")
playlist = (MEDIA / "PlaylistScreen.kt").read_text(encoding="utf-8")

# Candidate probing must progress through subsequent batches under one total deadline.
check("resolver gives each candidate batch a bounded wait window",
      "PROBE_BATCH_WINDOW_MS" in resolver and "minOf(left, PROBE_BATCH_WINDOW_MS)" in resolver)
check("resolver no longer spends the entire remaining budget on batch one",
      "withTimeoutOrNull(left) { fullWinner.await() }" not in resolver)
check("resolver retains the shared deadline and advances the candidate cursor",
      "remainingMs()" in resolver and "cursor += batch.size" in resolver)

# Shared in-flight requests must not be evicted by an individual waiter cancellation.
check("request coordinator registers shared tasks lazily before starting",
      "CoroutineStart.LAZY" in coordinator and "inFlight.putIfAbsent(key, created)" in coordinator)
check("request coordinator removes only its own task on completion",
      "inFlight.remove(key, created)" in coordinator)
check("request waiter cancellation is propagated without removing shared task",
      "return awaitQuietly(created)" in coordinator and "finally" not in coordinator)
check("shared request work has a finite hard TTL",
      "REQUEST_TTL_MS = 30_000L" in coordinator and "withTimeoutOrNull(REQUEST_TTL_MS)" in coordinator)

# Expired/future-dated signed URLs must not be resurrected from either cache layer.
check("URL cache freshness rejects zero and future timestamps",
      "savedAt > 0L && savedAt <= now && now - savedAt <= TTL_MS" in cache)
check("hot cache and persistent cache use the same freshness predicate",
      cache.count("isFresh(") >= 4)
check("cache sweep removes malformed, stale, and future-dated entries",
      "!isFresh(savedAt, now)" in cache)

# Search results are generation-guarded and show useful per-track information.
check("search results use generation tokens to reject stale requests",
      "searchGeneration" in search and "suggestionGeneration" in search)
check("suggestion refresh is guarded by its own generation and query",
      "suggestionRequestId" in search and "query.trim() == requestedQuery" in search)
check("search rows expose artist and album metadata",
      'joinToString(" · ")' in search and "song.album" in search)
check("search rows expose source, quality, and duration metadata",
      "song.platformTag" in search and "song.qualityTag" in search and "formatSearchDuration(song.durationMs)" in search)
check("catalog search scope is disclosed when selected source is not NetEase",
      "专辑、歌手和歌单检索目前使用网易云兼容目录接口" in search)
check("failed playback message no longer claims hidden retries are continuing",
      "暂时没有可用播放地址，请检查音源配置后重试" in search and "还在尝试" not in search)

# Playlist rows show actual duration already available in resolved metadata.
check("local playlist rows show each track duration",
      "formatPlaylistDuration(m?.third ?: 0L)" in playlist)
check("playlist duration formatter handles unknown and minute-second values",
      'return "--:--"' in playlist and '"%d:%02d"' in playlist)

failed = [name for name, ok in checks if not ok]
print(f"\nRound 71 music-chain/list checks: {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)
