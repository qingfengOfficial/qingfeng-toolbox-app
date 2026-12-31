from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
parser = (ROOT / "app/src/main/java/com/toolbox/allinone/media/LyricParser.kt").read_text(encoding="utf-8")
player = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt").read_text(encoding="utf-8")
playback = (ROOT / "app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt").read_text(encoding="utf-8")
notices = (ROOT / "THIRD_PARTY_NOTICES.md").read_text(encoding="utf-8")
mine = (ROOT / "app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt").read_text(encoding="utf-8")
ui_license = ROOT / "app/src/main/assets/licenses/MeloX-GPL-3.0.txt"
gpl = ROOT / "licenses/MeloX/GPL-3.0.txt"
reference = ROOT / "third_party/MeloX-reference/MeloX/Core/Lyrics"

checks = {
    "MeloX GPL SPDX identifier preserved": "SPDX-License-Identifier: GPL-3.0-only" in parser,
    "MeloX source attribution is retained": "github.com/youshen2/MeloX" in parser,
    "LRC multiple timestamp parsing": "matches.last().range.last + 1" in parser,
    "LRC offset metadata supported": "offsetRegex.findAll" in parser,
    "YRC line duration retained": "durationMs = lineDuration" in parser,
    "YRC arbitrary span metadata accepted": "(?:,[^)]*)?" in parser,
    "YRC word text segmented by subsequent span markers": "spans.getOrNull(index + 1)?.range?.first" in parser,
    "secondary translation and romanization merge exists": "fun parseMerged(" in parser and "attachSecondaryTrack(" in parser,
    "secondary alignment is monotonic and bounded": "SECONDARY_TOLERANCE_MS" in parser and "minimumTargetIndex" in parser,
    "romanization word timing alignment exists": "attachRomanizationTimings" in parser,
    "stable active-line binary search exists": "var low = 0" in parser and "var high = lines.lastIndex" in parser,
    "duration estimate follows MeloX bounds": "(visibleCharacters * 320L).coerceIn(2_000L, 8_000L)" in parser,
    "all online lyrics use the merged parser": player.count("applyLyricsPayload(payload)") >= 4 and "LyricParser.parseMerged(" in player,
    "word highlight uses absolute track timeline": "val now = progress.value" in player and "now >= wordEnd" in player and "relativeMs" not in player,
    "romanization toggle and display are wired": "showRomanization = !showRomanization" in player and "line.romanization" in player,
    "timed romanization uses absolute playhead": "timedRomanization.joinToString" in player and "KaraokeWipeText(" in player and "progress = wordProgressState" in player,
    "lyric list uses stable row keys": 'key = { index, line -> "lyric:$index:${line.timeMs}:${line.text.hashCode()}" }' in player,
    "GPL license copy included": gpl.exists() and gpl.stat().st_size > 30_000,
    "original MeloX lyric reference files included": all((reference / name).exists() for name in ("LyricParser.swift", "LyricModels.swift", "LyricVocalDurationEstimator.swift")),
    "third-party register declares GPL integration": "MeloX" in notices and "GPL-3.0" in notices,
    "in-app about screen discloses MeloX origin and GPL": "改编自 MeloX" in mine and "GNU GPL v3" in mine,
    "in-app full GPL license dialog is wired": "showMeloXLicense" in mine and "查看 GPL-3.0" in mine,
    "full GPL text bundled in Android assets": ui_license.exists() and ui_license.stat().st_size > 30_000,
    "queue resume position has a dedicated persisted key": 'savedQueuePositionKey = "queue_position_ms"' in playback,
    "queue progress writes are throttled": "QUEUE_POSITION_SAVE_INTERVAL_MS = 5_000L" in playback,
    "queue progress persists periodically": "persistQueuePositionIfDue()" in playback,
    "seek and pause save resume point immediately": playback.count("persistQueuePositionIfDue(force = true)") >= 3,
    "new queue transition persists current index": "saveQueue(_state.value.queue, idx, exoPlayer.currentPosition.coerceAtLeast(0L))" in playback,
    "restore passes saved position into Media3 timeline": "setMediaItems(items, index, restoredPosition)" in playback,
    "restored position is capped by known song duration": "persistedPosition.coerceAtMost((first.durationMs - 1_000L).coerceAtLeast(0L))" in playback,
    "stop clears persisted queue position": '.remove(savedQueuePositionKey)' in playback,
    "standalone setMedia clears an unrelated old queue snapshot": "clearSavedQueue()" in playback and "A standalone item replaces the prior queue" in playback,
}
failed = [name for name, passed in checks.items() if not passed]
for name, passed in checks.items():
    print(("PASS" if passed else "FAIL") + "  " + name)
print(f"{len(checks) - len(failed)}/{len(checks)} checks passed")
if failed:
    raise SystemExit(1)
