#!/usr/bin/env python3
"""Offline source-level regression checks for the 2026-10-11 remediation.
These assertions do not replace Kotlin compilation, unit tests, or device testing.
"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
VIDEO = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt").read_text(encoding="utf-8")
VIDEO_STORE = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterStore.kt").read_text(encoding="utf-8")
READER = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt").read_text(encoding="utf-8")
LOADER = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderLocalBookLoader.kt").read_text(encoding="utf-8")
VAULT = (ROOT / "app/src/main/java/com/toolbox/allinone/security/SecureVaultStore.kt").read_text(encoding="utf-8")
MANIFEST = (ROOT / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")

checks = []
def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))

check("VideoCenterScreen has exactly one strict URL validator", len(re.findall(r"(?:private|internal) fun isHttpUrl\s*\(", VIDEO)) == 1)
check("Video APIs do not automatically follow HTTP redirects", "instanceFollowRedirects = true" not in VIDEO and VIDEO.count("instanceFollowRedirects = false") >= 4)
check("Video endpoint URL userInfo is rejected", "if (authority.isBlank() || authority.contains('@')) return false" in VIDEO)
check("OVP URL export uses allow-listed query parameters", "safeQueryKeys" in VIDEO and "if (key in safeQueryKeys)" in VIDEO)
check("OVP export downgrades credential-bearing POST templates", "sanitizeVideoPostBodyTemplate(source.postBodyTemplate)" in VIDEO_STORE and "credentialQuery" in VIDEO and "bearerLiteral" in VIDEO)
check("Public HTTP is rejected for video source URLs", 'if (scheme != "http") return false' in VIDEO and "return isLocalNetworkHost(host)" in VIDEO)
check("Credentials are only attached to matching video origin", "sameVideoOrigin(source.endpoint, entry.url)" in VIDEO and "sameVideoOrigin(server.baseUrl, entry.url)" in VIDEO)
check("Private IPv6 HTTP check parses literal IPv6 addresses", "java.net.Inet6Address" in VIDEO and "host.contains(':')" in VIDEO)
check("Local media library is separate from recent list and capped", 'LOCAL_LIBRARY = "video_local_library"' in VIDEO_STORE and ".take(500)" in VIDEO_STORE and "fun localLibrary(context: Context)" in VIDEO_STORE)
check("Local playback progress is synchronized back to the durable local library", 'if (updated.local && updated.url.startsWith("content:"))' in VIDEO_STORE and 'saved.copy(\n                            positionMs = updated.positionMs,\n                            durationMs = updated.durationMs,' in VIDEO_STORE and 'writeLocalLibrary(' in VIDEO_STORE[VIDEO_STORE.index('fun updateProgress(context: Context, entry: VideoEntry)'):VIDEO_STORE.index('fun favorites(context: Context)')])
check("Playback queue is captured independently", "var playbackQueue by remember" in VIDEO and "val candidateQueue = queueOverride ?: when (selectedTab)" in VIDEO)
check("Local TXT/Markdown uses incremental chunks", "readTextChunk(context, uri" in LOADER and "INITIAL_TEXT_CHUNK_CHARS" in LOADER)
check("Fixed full-render 600k cutoff is removed", "MAX_RENDER_CHARS" not in READER and ".take(MAX_RENDER_CHARS)" not in READER)
check("Reader provides incremental loading and warns search scope is partial", "loadMoreLocalText" in READER and "仅搜索已载入正文" in READER)
check("Vault mutation and read operations use one lock", "fun put(context: Context, key: String, value: String) = synchronized(mutationLock)" in VAULT and "fun remove(context: Context, key: String) = synchronized(mutationLock)" in VAULT and "fun get(context: Context, key: String): String? = synchronized(mutationLock)" in VAULT)
check("Cleartext exception is documented as a remaining app-wide debt", "usesCleartextTraffic=\"true\"" in MANIFEST and "Cleartext remains enabled" in MANIFEST)
check("OVP preview explicitly warns about missing signature verification", "尚无数字签名信任验证" in VIDEO)

failed = [name for name, passed in checks if not passed]
for name, passed in checks:
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} source-level regression checks passed.")
if failed:
    print("These are text/structure checks only; failures must be reviewed in source.", file=sys.stderr)
    sys.exit(1)
print("Static assertions only; this does not establish Kotlin compilability, runtime correctness, or network behavior.")
