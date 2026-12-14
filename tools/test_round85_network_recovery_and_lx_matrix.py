#!/usr/bin/env python3
"""Round85 checks: validated-network resume, LX capability matrix and cancellation."""
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
REPO = ROOT / "app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt"
repo = REPO.read_text(encoding="utf-8")
lx = (MEDIA / "LxRuntime.kt").read_text(encoding="utf-8")
probe = (MEDIA / "MusicUrlProbe.kt").read_text(encoding="utf-8")
engine = (MEDIA / "LxJsEngine.kt").read_text(encoding="utf-8")
health = (MEDIA / "MusicSourceHealthManager.kt").read_text(encoding="utf-8")
checks = []
def check(name, condition):
    checks.append((name, bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + name)

check("network recovery is registered with Android default-network callback", "registerDefaultNetworkCallback(callback)" in repo and "unregisterNetworkCallback(callback)" in repo)
check("resume waits for INTERNET and VALIDATED capabilities", "NET_CAPABILITY_INTERNET" in repo and "NET_CAPABILITY_VALIDATED" in repo and "awaitingValidatedNetwork" in repo)
check("Wi-Fi-only policy does not auto-resume on cellular", "mode(appContext) !=" in repo and "TRANSPORT_WIFI" in repo)
check("manual pause/stop cancels deferred network resume", repo.count("awaitingValidatedNetwork = false") >= 4 and "override fun pause()" in repo and "override fun stop()" in repo)
check("network restoration reuses guarded recovery path exactly once", repo.count("attemptOnlineRecovery(current)") == 1 and "playbackGeneration" in repo and "queueIndex" in repo)
check("network callback unregistered when repository releases", "unregisterNetworkRecoveryCallback()" in repo and "fun release()" in repo)
check("changing queue item invalidates an old pending network resume", "awaitingValidatedNetwork = false" in repo[repo.index("override fun onMediaItemTransition"):repo.index("scope.launch", repo.index("override fun onMediaItemTransition"))])
check("recovery invalidation clears deferred network intent", "private fun invalidatePendingOnlineRecovery()" in repo and "awaitingValidatedNetwork = false" in repo[repo.index("private fun invalidatePendingOnlineRecovery()"):repo.index("/** UI 手动", repo.index("private fun invalidatePendingOnlineRecovery()"))])
check("LX compatibility matrix enumerates enabled scripts", "suspend fun inspectCompatibility(context: Context)" in lx and "MusicSourceStore.activeSources(context)" in lx)
check("matrix reports playback/lyrics/cover actions and quality choices", all(k in lx for k in ("supportsMusicUrl", "supportsLyrics", "supportsCover", "qualities")))
check("matrix only performs runtime handshake; no resolveUrl/search call", "inspectCompatibility(context: Context)" in lx and "LxMusicResolver.resolveUrl(engine" not in lx[lx.index("suspend fun inspectCompatibility(context: Context)"):lx.index("/** 可用的音质列表", lx.index("suspend fun inspectCompatibility(context: Context)"))])
check("matrix identifies engine-capacity and missing action cases", "引擎容量限制" in lx and "不支持播放取链" in lx)
check("URL probe rethrows coroutine cancellation", "catch (cancelled: CancellationException)" in probe and "throw cancelled" in probe)
check("URL probe checks cancellation after blocking response headers", probe.count("currentCoroutineContext().ensureActive()") >= 4)
check("URL probe always disconnects connections", "connection?.disconnect()" in probe and "finally" in probe and "conn.disconnect()" in probe)
check("Range probe does not swallow 416 as input-stream failure", "statusOk && code != 416" in probe)
check("LX engine initialization rethrows coroutine cancellation", "catch (cancelled: CancellationException)" in engine and "throw cancelled" in engine[engine.index("suspend fun init(script: String)"):engine.index("/** LX 原生协议")])
check("source health failure reason is sanitized before persistence", "MusicLogSanitizer.sanitize(reason).take(64)" in health)

failed = [name for name, ok in checks if not ok]
print(f"\nRound85 recovery/matrix checks: {len(checks)-len(failed)}/{len(checks)} passed")
if failed:
    raise SystemExit(1)
