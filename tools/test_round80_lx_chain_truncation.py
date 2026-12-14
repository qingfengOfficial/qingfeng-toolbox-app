from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
read = lambda n: (MEDIA / n).read_text(encoding="utf-8")

resolver = read("MusicPlaybackResolver.kt")
api = read("MusicApiClient.kt")
runtime = read("LxRuntime.kt")
engine = read("LxJsEngine.kt")
search = read("MusicSearchScreen.kt")
coord = read("MusicRequestCoordinator.kt")
memory = read("MusicToggleSourceMemory.kt")
notices = (ROOT / "THIRD_PARTY_NOTICES.md").read_text(encoding="utf-8")

checks = {
    # --- compile fixes ---
    "LxJsEngine uses containsKey on the ConcurrentHashMap<String, Call>": "activeHttpCalls.containsKey(requestKey)" in engine and "requestKey in activeHttpCalls" not in engine,
    "LxRuntime imports kotlinx.coroutines.delay": "import kotlinx.coroutines.delay" in runtime and "delay(160)" in runtime,
    "MusicSearchScreen results are vars with defaults": "var songRes: List<OnlineSong> = emptyList()" in search and "var catalogRes: List<MusicCatalogEntry> = emptyList()" in search,
    "no val songRes/catalogRes remain": "val songRes" not in search and "val catalogRes" not in search,
    # --- gate / fallback reserve ---
    "gate = chain budget + reserved NetEase fallback": "val budgetMs = chainBudgetMs + fallbackReserveMs" in api and "fallbackReserveMs = 6_000L" in api,
    "chain deadline is derived from the gate start": "gateDeadlineAt - android.os.SystemClock.elapsedRealtime() - fallbackReserveMs" in api,
    "resolver no longer receives the full gate budget": "budgetMs = chainLeftMs" in api and "budgetMs = budgetMs)" not in api,
    "truncation log still compares against the gate": "取链总闸截断" in api and ">= budgetMs" in api,
    "request coordinator hard cap covers the gate": "REQUEST_TTL_MS = 30_000L" in coord,
    # --- resolveUrlAll idle wait ---
    "resolveUrlAll closes the channel when every source finished": "results.close()" in runtime and "jobs.forEach { it.join() }" in runtime and "closer.cancel()" in runtime,
    "resolveUrlAll uses receiveCatching (no ClosedReceiveChannelException)": runtime.count("results.receiveCatching().getOrNull()") == 2 and "results.receive()" not in runtime,
    # --- resolver layers ---
    "layers get bounded time slices": all(k in resolver for k in ("fun sliceMs(share: Float, minMs: Long)", "sliceMs(0.5f, 8_500L)", "sliceMs(0.3f, 4_000L)", "sliceMs(0.6f, 6_000L)")),
    "no layer still takes the whole remaining budget except the explicit last one": len(re.findall(r"withTimeoutOrNull\(remainingMs\(\)\)", resolver)) == 1,
    "cross-source searches have a per-platform cap": resolver.count("withTimeoutOrNull(searchCapMs)") == 4,
    "cross-source URL tasks have a per-platform cap": resolver.count("withTimeoutOrNull(urlCapMs)") == 4,
    "R75 structure kept (parallel tasks + awaitAll)": all(k in resolver for k in ("val kwTask = async", "val ncmTask = async", "tasks.awaitAll().flatten()")),
    # --- trial detection ---
    "trial check uses the candidate's real quality": "trialReferenceBr(candidate.quality, br)" in resolver and "isTrialFragment(contentLength, duration, br)" not in resolver,
    "lossless is estimated at a conservative 320k floor": "q.startsWith(\"flac\")" in resolver and "-> 320_000" in resolver,
    "unknown quality falls back to the lowest 128k estimate": "else -> 128_000" in resolver,
    # --- leftovers ---
    "unprobed candidates are collected on budget exhaustion": "unprobed += ranked.subList(cursor, ranked.size)" in resolver and "unprobed += nativeCandidates" in resolver and "unprobed += fallbackCandidates" in resolver,
    "unprobed last resort is returned after all layers fail": "unprobed.firstOrNull()" in resolver,
    # --- LX toggleMusicInfo behavior ---
    "remembered alternative source is probed first": "MusicSourceScheduler.plan(" in resolver and "MusicToggleSourceMemory.get(context, songId)" in (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicSourceScheduler.kt").read_text(encoding="utf-8") and "thenByDescending { it.decision.remembered }" in (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicSourceScheduler.kt").read_text(encoding="utf-8"),
    "success path remembers or forgets the alternative source": "MusicToggleSourceMemory.remember(ctx, songId, resolvedLabel)" in api and "MusicToggleSourceMemory.forget(ctx, songId)" in api,
    "memory stores labels only and is bounded": "MAX_ENTRIES = 200" in memory and "http" not in memory.split("*/", 1)[1],
    # --- licensing ---
    "notices record the Round80 behavior adaptation": "Round80" in notices,
}

failed = [n for n, ok in checks.items() if not ok]
for n, ok in checks.items():
    print(("PASS" if ok else "FAIL") + "  " + n)
print(f"{len(checks) - len(failed)}/{len(checks)} checks passed")
if failed:
    raise SystemExit(1)
