#!/usr/bin/env python3
"""Round84 music pipeline tracing, cancellation and logging privacy regressions."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
log = (MEDIA / "MusicLog.kt").read_text(encoding="utf-8")
sanitizer = (MEDIA / "MusicLogSanitizer.kt").read_text(encoding="utf-8")
api = (MEDIA / "MusicApiClient.kt").read_text(encoding="utf-8")
resolver = (MEDIA / "MusicPlaybackResolver.kt").read_text(encoding="utf-8")
lx_runtime = (MEDIA / "LxRuntime.kt").read_text(encoding="utf-8")
engine = (MEDIA / "LxJsEngine.kt").read_text(encoding="utf-8")
checks: list[tuple[str, bool]] = []

def check(name: str, ok: bool) -> None:
    checks.append((name, bool(ok)))
    print(("PASS" if ok else "FAIL") + " | " + name)

# One trace starts at the online URL entry and crosses every resolver boundary.
check("play request creates a unique trace", "MusicLog.newTrace(songId, source, br)" in api and '"request.begin"' in api)
check("trace reaches the JS multi-source resolver", "traceId = trace.id" in api and "resolveUrlAll(context, item, quality, traceId)" in resolver)
check("trace reaches the LX musicUrl action payload", "invokeSourceAction(sourceId, \"musicUrl\", toLxMusicInfo(item), quality, traceId)" in (MEDIA / "LxMusicResolver.kt").read_text(encoding="utf-8"))
check("trace is carried into JS bridge request payload", "_qfTraceId" in engine and "globalThis.__lx_active_trace_id__" in engine and 'traceId: String(globalThis.__lx_active_trace_id__ || \'\')' in engine)
check("async result slot retains and logs its action trace", "asyncActionTraceIds[asyncId] = traceId" in engine and "asyncActionTraceIds.remove(id)" in engine and "async_result 回调" in engine)
check("serialized JS action lock records queue wait and cancellation", "lx.action.lock" in engine and "wait=${waitMs}ms" in engine and "throw cancelled" in engine)
check("async trace slots are cleaned on cancellation and engine close", "cancelled_before_wait" in engine and "asyncActionTraceIds.clear()" in engine and "asyncActionTraceIds.remove(asyncId)" in engine)

# Cancellation must not be converted into an ordinary empty result in suspend paths.
check("netease direct and proxy fallback preserve cancellation", "runCatchingCancellable { NcmDirectClient.songUrlGet" in api and "runCatchingCancellable { NcmDirectClient.songUrl" in api and "catch (cancelled: kotlinx.coroutines.CancellationException)" in api)
check("netease fallback logs each direct and proxy attempt", all(k in api for k in ("fallback.netease.direct_get", "fallback.netease.direct_api", "fallback.netease.proxy", "fallback.netease.end")))
check("outer request gate logs caller cancellation and rethrows", 'trace.event("request.end", "cancelled"' in api and "throw cancelled" in api)
check("LX lyric/pic actions use valid timeout labels and preserve cancellation", "return@async null" not in lx_runtime and "return@runCatching null" not in lx_runtime and "catch (cancelled: CancellationException)" in lx_runtime)
check("resolver cancellation wrapper explicitly rethrows", "private suspend fun <T> runCatchingCancellable" in resolver and "catch (cancelled: CancellationException)" in resolver and "throw cancelled" in resolver)
check("batch winner slot is created independently per probe batch", resolver.index("val fullWinner = CompletableDeferred<Result?>()") > resolver.index("while (cursor < ranked.size)"))
check("each LX script emits skip reason and final result", all(k in lx_runtime for k in ("engine_unavailable", "no_source_meta", "platform_unsupported", "music_url_unsupported", "lx.source.result")))

# HTTP diagnostics expose operational metadata only, not credentials or signed stream URLs.
check("HTTP logs contain status, byte count, redirects and elapsed time", all(k in engine for k in ("status=$statusCode", "bytes=${bytes.size}", "redirects=$redirectCount", "elapsed=")))
check("HTTP failure logs classify timeout, DNS, TLS and IO failures", all(k in engine for k in ('"timeout"', '"dns"', '"tls"', '"io"')))
check("HTTP rate-limit and redirect logs carry trace IDs", 'trace=${traceId.ifBlank { "-" }} HTTP 429' in engine and 'redirect status=${response.code}' in engine)
check("raw URL and URL hex payload logs are absent", "URL HEX=" not in engine and "url.take(60)" not in engine and "url=$url" not in engine)
check("async action logs record result length, never result content", "resultChars=${resultValue?.length ?: 0}" in engine and "resultValue.take(" not in engine)

# Log writer and sanitizer privacy hardening.
check("authorization bearer/basic value is redacted before generic key-value handling", "authorization\\\\s*[:=]" in sanitizer and sanitizer.index("authorization\\\\s*[:=]") < sanitizer.index("val secretKey"))
check("absolute URLs redact path and query values", "<redacted-path:" in sanitizer and "queryInfo" in sanitizer)
check("log entries cannot be forged with embedded newlines", "input.replace(\'\\r\', ' ').replace(\'\\n\', ' ')" in sanitizer)
check("log disk queue has a bounded capacity", "ArrayBlockingQueue(1_024)" in log and "DiscardOldestPolicy" in log)
check("Logcat and file output both use the extracted sanitizer", "MusicLogSanitizer.sanitize(msg)" in log and "internal object MusicLogSanitizer" in sanitizer)
check("removed legacy global trace field has no stale reference", "activeActionTraceId" not in engine)

failed = [name for name, ok in checks if not ok]
print(f"\nRound84 music trace pipeline checks: {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)
