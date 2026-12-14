#!/usr/bin/env python3
"""Round76 regression checks for LX capability, metadata, and engine-thread hardening."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import textwrap

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
quality = (MEDIA / "LxQualityPolicy.kt").read_text(encoding="utf-8")
runtime = (MEDIA / "LxRuntime.kt").read_text(encoding="utf-8")
engine = (MEDIA / "LxJsEngine.kt").read_text(encoding="utf-8")
music_log = (MEDIA / "MusicLog.kt").read_text(encoding="utf-8")

checks = []
def check(name: str, condition: bool) -> None:
    checks.append((name, bool(condition)))
    print(("PASS" if condition else "FAIL") + " | " + name)

check("quality parser maps upstream flac32bit legacy tag", '"flac32bit" -> "flac24bit"' in quality)
check("quality parser normalizes separator variants", 'replace(Regex("[\\\\s_-]+"), "")' in quality)
check("quality parser still rejects unknown labels", 'else -> compact.takeIf { it in qualityOrder }' in quality)
check("runtime checks musicUrl action before resolving multi-source candidates and records an explicit skip reason", 'if (!sourceMeta.supportsMusicUrl())' in runtime and 'music_url_unsupported' in runtime)
check("runtime checks musicUrl action before resolving single-source candidates", '未声明 musicUrl 播放能力' in runtime)
check("empty actions retain only legacy musicUrl compatibility", 'if (actions.isEmpty()) action.equals("musicUrl", ignoreCase = true)' in runtime)
check("lyric and pic require explicit capability declarations", 'actions.any { it.equals(action, ignoreCase = true) }' in runtime)
check("quality selector only exposes musicUrl-capable sources", 'lastSources.firstOrNull { it.supportsMusicUrl() }?.qualitys' in runtime)
check("QuickJS cross-thread handoff uses CountDownLatch", 'CountDownLatch(1)' in engine and 'completed.await(5, TimeUnit.SECONDS)' in engine)
check("QuickJS handoff no longer uses unsynchronized done flag", 'var done = false' not in engine and 'notifyAll()' not in engine)
check("script reload fingerprint uses SHA-256", 'MessageDigest.getInstance("SHA-256")' in engine and 'script.hashCode().toString()' not in engine)
check("rate-limit table evicts earliest-expiring entry", 'minByOrNull { it.value.untilElapsedMs }' in engine)
check("MusicLog provides a real Warning method and Android warning level", 'fun w(tag: String, msg: String) = log("W", tag, msg)' in music_log and '"W" -> Log.w(TAG' in music_log)
check("LX script init timeout uses monotonic elapsed time", 'val initDeadline = SystemClock.elapsedRealtime() + 3_000L' in engine)
check("LX script-file content cache uses monotonic TTL", 'val now = SystemClock.elapsedRealtime()' in runtime and 'snap.loadedAtElapsedMs' in runtime)

# Compile and execute pure Kotlin domain behavior against the real production sources.
if shutil.which("kotlinc"):
    with tempfile.TemporaryDirectory(prefix="qf-round76-") as td:
        temp = Path(td)
        stub = temp / "LxMusicResolver.kt"
        main = temp / "Round76DomainTest.kt"
        stub.write_text(textwrap.dedent("""
            package com.toolbox.allinone.media
            object LxMusicResolver {
                data class LxSearchItem(
                    val title: String,
                    val artist: String,
                    val album: String = "",
                    val songmid: String? = null,
                    val durationMs: Long = 0L,
                    val coverUrl: String? = null,
                    val platform: String = "",
                    val hash: String? = null,
                )
            }
        """), encoding="utf-8")
        main.write_text(textwrap.dedent("""
            import com.toolbox.allinone.media.LxMusicMatching
            import com.toolbox.allinone.media.LxMusicResolver
            import com.toolbox.allinone.media.LxQualityPolicy

            fun song(title: String, artist: String, album: String = "", duration: Long = 180_000L) =
                LxMusicResolver.LxSearchItem(title, artist, album, durationMs = duration)

            fun main() {
                check(LxQualityPolicy.normalize("flac32bit") == "flac24bit")
                check(LxQualityPolicy.normalize("FLAC 32 bit") == "flac24bit")
                check(LxQualityPolicy.normalize("flac_24bit") == "flac24bit")
                check(LxQualityPolicy.normalize("320 kbps") == "320k")
                check(LxQualityPolicy.normalize("unknown-lossless-pro") == null)
                check(LxQualityPolicy.select("flac", listOf("flac32bit")) == "flac24bit")
                check(LxQualityPolicy.select("320k", listOf("flac", "128k")) == "128k")
                check(LxQualityPolicy.select("flac", emptyList()) == "flac")
                check(LxQualityPolicy.isSupported("flac32bit", listOf("flac24bit")))

                val target = song("Instant Crush", "Daft Punk", "Random Access Memories", 337_000L)
                val exact = song("Instant Crush", "Daft Punk", "Random Access Memories", 339_000L)
                val wrongArtist = song("Instant Crush", "Different Artist", "Random Access Memories", 337_000L)
                val live = song("Instant Crush Live", "Daft Punk", "Random Access Memories", 337_000L)
                check(LxMusicMatching.score(target, exact) <= 55)
                check(LxMusicMatching.score(target, wrongArtist) > 55)
                check(LxMusicMatching.score(target, live) > 55)
                check(LxMusicMatching.bestMatch(target, listOf(wrongArtist, exact)) == exact)

                val instantCrushAgain = song("Instant Crush", "Daft Punk", "", 337_000L)
                check(LxMusicMatching.score(target, instantCrushAgain) <= 55)
                println("Round76 Kotlin domain assertions: 14/14 passed")
            }
        """), encoding="utf-8")
        jar = temp / "round76-domain-tests.jar"
        command = [
            "kotlinc",
            str(MEDIA / "LxQualityPolicy.kt"),
            str(MEDIA / "LxMusicMatching.kt"),
            str(stub), str(main), "-include-runtime", "-d", str(jar),
        ]
        compiled = subprocess.run(command, text=True, capture_output=True, timeout=45)
        if compiled.returncode != 0:
            print(compiled.stdout)
            print(compiled.stderr)
            raise SystemExit("Kotlin domain test compilation failed")
        executed = subprocess.run(["java", "-jar", str(jar)], text=True, capture_output=True, timeout=15)
        print(executed.stdout.strip())
        if executed.returncode != 0:
            print(executed.stderr)
            raise SystemExit("Kotlin domain assertions failed")
else:
    print("SKIP | kotlinc not installed; pure Kotlin domain test not executed")

failed = [name for name, ok in checks if not ok]
print(f"Round76 LX runtime hardening: {len(checks) - len(failed)}/{len(checks)} static checks passed")
if failed:
    raise SystemExit(1)
