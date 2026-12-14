from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA = ROOT / "app/src/main/java/com/toolbox/allinone/media"
read = lambda p: p.read_text(encoding="utf-8")

eq = read(MEDIA / "MusicEqualizer.kt")
sheet = read(MEDIA / "MusicEqualizerSheet.kt")
lrclib = read(MEDIA / "LrcLibLyricsClient.kt")
player = read(MEDIA / "MediaPlayerScreen.kt")
repo = read(ROOT / "app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt")
notices = read(ROOT / "THIRD_PARTY_NOTICES.md")
privacy = read(ROOT / "PRIVACY.md")
ref = ROOT / "third_party/MeloX-Android-reference"

checks = {
    # --- licensing / attribution ---
    "equalizer file keeps GPL SPDX + MeloX-Android attribution": "SPDX-License-Identifier: GPL-3.0-only" in eq and "lladlam/MeloX-Android" in eq,
    "equalizer sheet keeps GPL SPDX": "SPDX-License-Identifier: GPL-3.0-only" in sheet,
    "LrcLib file keeps GPL SPDX + attribution": "SPDX-License-Identifier: GPL-3.0-only" in lrclib and "lladlam/MeloX-Android" in lrclib,
    "upstream reference files are included": all((ref / n).exists() for n in (
        "playback/MeloXEqualizerController.kt", "core/lyrics/LrcLibLyricsClient.kt", "core/lyrics/LyricAvailability.kt")),
    "notices register the Round79 port and the unresolved license conflict": "Round79" in notices and "冲突仍未解决" in notices,
    "privacy statement discloses the lrclib.net request": "lrclib.net" in privacy,
    # --- equalizer model ---
    "10 target bands 31Hz-16kHz": "floatArrayOf(31f, 62f, 125f, 250f, 500f, 1_000f, 2_000f, 4_000f, 8_000f, 16_000f)" in eq,
    "built-in presets and Custom preset exist": all(f'"{n}" to floatArrayOf' in eq for n in ("Flat", "Bass", "Vocal", "Treble", "Electronic", "Rock", "Classical")) and "PRESET_CUSTOM to floatArrayOf" in eq,
    "gains and preamp are clamped to +-12 dB on load and save": eq.count("coerceIn(-GAIN_LIMIT_DB, GAIN_LIMIT_DB)") >= 4,
    "unknown stored preset falls back to Flat": "if (PRESETS.containsKey(rawPreset)) rawPreset else PRESET_FLAT" in eq,
    "log-frequency interpolation onto device bands": "ln(centerHz)" in eq and "fun interpolatedGain(" in eq,
    "device band level is clamped to the effect's range": "coerceIn(range[0].toInt(), range[1].toInt())" in eq,
    "effect is only created while enabled (no cost when off)": "if (!settings.enabled)" in eq and "releaseEffect()" in eq,
    "effect creation failure is logged and survivable": "runCatching { Equalizer(0, sessionId) }" in eq and "MusicLog.w(\"equalizer\"" in eq,
    "update failure releases the effect": "更新均衡器失败" in eq,
    "controller methods are synchronized": eq.count("@Synchronized") >= 3,
    # --- playback wiring ---
    "repository owns one controller": "MusicEqualizerController(appContext)" in repo,
    "repository attaches on audio session id change": "onAudioSessionIdChanged(audioSessionId: Int)" in repo and "equalizer.attach(audioSessionId)" in repo,
    "repository attaches the initial session and registers the hub": "MusicEqualizerHub.controller = equalizer" in repo and "equalizer.attach(exoPlayer.audioSessionId)" in repo,
    "repository releases the equalizer before the player": repo.index("equalizer.release()") < repo.index("exoPlayer.release()\n        musicCache.release()"),
    "hub clears controller on release": "MusicEqualizerHub.controller = null" in repo,
    # --- UI wiring ---
    "player more-sheet exposes the equalizer entry": "showEqualizer = true" in player and "MusicEqualizerSheet(onDismiss = { showEqualizer = false })" in player,
    "sheet persists and re-applies on change": "MusicEqualizerPreferences.save(context, next)" in sheet and "MusicEqualizerHub.reapply()" in sheet,
    "slider drags persist only when finished": sheet.count("onValueChangeFinished = { commit(settings) }") >= 2,
    "editing a built-in preset forks it into Custom": "copy(preset = MusicEqualizerPreferences.PRESET_CUSTOM" in sheet,
    "sheet warns that some outputs may not support the system EQ": "可能不支持系统均衡器" in sheet,
    # --- lyric fallback ---
    "LrcLib retries without duration": "url(cleanTitle, cleanArtist, null)" in lrclib,
    "LrcLib only accepts HTTP 200 and bounds the body": "responseCode != 200" in lrclib and "MAX_BODY_BYTES" in lrclib,
    "LrcLib uses only synced lyrics": 'optString("syncedLrc")' in lrclib and "plainLyrics" not in lrclib,
    "LrcLib caches misses and bounds the cache": "removeEldestEntry" in lrclib and "cache[key] = found.orEmpty()" in lrclib,
    "LrcLib sends no cookies or account data": "Cookie" not in lrclib and "Authorization" not in lrclib,
    "placeholder list covers 纯音乐/暂无歌词": "纯音乐请欣赏" in lrclib and "暂无歌词" in lrclib,
    "player falls back only when lyrics are empty or placeholders": "lyrics.isEmpty() || LyricPlaceholders.onlyPlaceholders(lyrics)" in player,
    "fallback requires a known artist": 'fallbackArtist != "未知歌手"' in player,
    "fallback replaces lyrics only on a real hit": "parsed.isNotEmpty() && !LyricPlaceholders.onlyPlaceholders(parsed)" in player,
    "fallback runs before loading is cleared": player.index("LrcLibLyricsClient.syncedLrc") < player.index("        loading = false\n    }\n\n    // Repository position remains the only authoritative anchor"),
}

failed = [name for name, passed in checks.items() if not passed]
for name, passed in checks.items():
    print(("PASS" if passed else "FAIL") + "  " + name)
print(f"{len(checks) - len(failed)}/{len(checks)} checks passed")
if failed:
    raise SystemExit(1)
