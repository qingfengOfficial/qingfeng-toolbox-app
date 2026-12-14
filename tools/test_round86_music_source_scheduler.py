#!/usr/bin/env python3
"""Round86 unified source scheduler, per-candidate health, dedupe mode and stale-switch guards."""
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
read = lambda name: (MEDIA / name).read_text(encoding="utf-8")
health = read("MusicSourceHealthManager.kt")
scheduler = read("MusicSourceScheduler.kt")
resolver = read("MusicPlaybackResolver.kt")
probe = read("MusicUrlProbe.kt")
lx_runtime = read("LxRuntime.kt")
coordinator = read("MusicRequestCoordinator.kt")
api = read("MusicApiClient.kt")
player = read("MediaPlayerScreen.kt")
checks: list[tuple[str, bool]] = []

def check(name: str, ok: bool) -> None:
    checks.append((name, bool(ok)))
    print(("PASS" if ok else "FAIL") + " | " + name)

# Unified scheduler inputs and ranking semantics.
check("scheduler is the single candidate ordering entrypoint", "MusicSourceScheduler.plan(" in resolver and "object MusicSourceScheduler" in scheduler)
check("scheduler reads health snapshot only once per candidate set", "MusicSourceHealthManager.snapshot(context, labels)" in scheduler and "sortedWith(" in scheduler)
check("user-selected source is kept first but fallback candidates remain ranked", "preferred = preference != null && preference == label" in scheduler and "compareByDescending<Indexed<T>> { it.decision.preferred }" in scheduler)
check("last successful platform is remembered only outside cooldown", "MusicToggleSourceMemory.get(context, songId)" in scheduler and "remembered = remembered != null && remembered == label && !cooling" in scheduler)
check("cooling sources are deferred rather than permanently excluded", "thenBy { it.decision.coolingDown }" in scheduler and "cooldownRemainingMs" in scheduler)
check("adaptive concurrency follows network policy", "MusicNetworkPolicy.maxRaceCandidates(context)" in scheduler and "plan.maxConcurrentProbes" in resolver)
check("scheduler logs the resolved candidate order and concurrency", '"scheduler.plan"' in scheduler and "concurrency=$maxConcurrent" in scheduler)

# Health manager avoids unknown-source bias and has bounded, recent-sensitive health stats.
check("unknown sources receive neutral score rather than score zero", "if (sampleCount == 0) return 1_200L" in health)
check("latency uses EWMA and bounded samples", "((old.avgLatencyMs * 7L) + sample) / 8L" in health and "coerceIn(0L, 120_000L)" in health)
check("success and failure counters are bounded", "coerceAtMost(100_000)" in health and "consecutiveFailures = (old.consecutiveFailures + 1).coerceAtMost(100)" in health)
check("circuit cooldown remains temporary and has remaining-time reporting", "cooldownRemainingMs" in health and "isCoolingDown" in health and "5 * 60_000L" in health)

# Per-candidate probe results feed source health and detailed diagnosis.
check("probe emits HTTP status, content type, sample length, host and failure reason", all(k in probe for k in ("data class ProbeResult", "statusCode", "contentType", "bytesRead", "failureReason", "host")))
check("probe classifies auth/missing/rate-limit/server/network failures", all(k in probe for k in ("http_auth", "http_missing", "http_rate_limited", "http_server", "dns", "tls", "timeout")))
check("probe always disconnects and propagates cancellation", "finally" in probe and "connection?.disconnect()" in probe and "catch (cancelled: CancellationException)" in probe and "throw cancelled" in probe)
check("resolver records per-candidate success and categorized failure", "recordProbeSuccess(context, candidate.source, probe.latencyMs" in resolver and "probe.failureReason.ifBlank" in resolver)
check("trial fragments are recorded as source-quality failures", '"trial_fragment"' in resolver)
check("LX musicUrl empty/error results feed platform health statistics", 'recordProbeFailure(context, sourceId, "lx_music_url_empty"' in lx_runtime and 'recordProbeFailure(context, item.platform, "lx_${error.javaClass.simpleName}"' in lx_runtime)
check("candidate diagnostics never emit complete playback URL", "host=${probe.host}" in resolver and "candidate.url}" not in resolver)

# Coalescing/cache correctness and stale UI result protection.
check("normal and force-refresh calls use different in-flight keys", 'val key = "$songId|$br|$normalizedSource|$normalizedMode"' in coordinator and 'requestMode = if (bypassCache) "force_refresh" else "normal"' in api)
check("shared requests remain lazy-started and atomically removed", "CoroutineStart.LAZY" in coordinator and "inFlight.remove(key, created)" in coordinator)
check("manual source/quality switching has an independent sequence", "mediaSwitchSequence" in player and "AtomicLong(0L)" in player)
check("late source/quality result checks URI, playback generation and switch token", player.count("mediaSwitchSequence.get() != switchToken") >= 2 and player.count("latest.uri?.toString() != targetUri") >= 2 and player.count("latest.playbackGeneration != targetGeneration") >= 2)
check("switch message cleanup only clears the same still-visible message", player.count("if (downloadMessage == switchMessage) downloadMessage = null") >= 4)
check("source/quality switching preserves latest seek position and play/pause intent", player.count("positionMs = latest.positionMs.coerceAtLeast(0L)") >= 2 and player.count("if (latest.isPlaying) container.media.play() else container.media.pause()") >= 2)

failed = [name for name, ok in checks if not ok]
print(f"\nRound86 source scheduler checks: {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)
