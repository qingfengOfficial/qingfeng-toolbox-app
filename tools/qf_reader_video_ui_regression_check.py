#!/usr/bin/env python3
"""Focused offline regression assertions for the reader/video visual refinement."""
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
reader = (ROOT / "app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt").read_text(encoding="utf-8")
video = (ROOT / "app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt").read_text(encoding="utf-8")
nav = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/FeatureLiquidGlassCapsuleNav.kt").read_text(encoding="utf-8")
checks = [
    ("Reader uses its own paper/ink palette", "readerColorScheme(isDark)" in reader and "private fun readerColorScheme" in reader),
    ("Video uses its own cinema palette", "videoColorScheme(cinemaDark)" in video and "private fun videoColorScheme" in video),
    ("Both feature hubs use the independent liquid-glass capsule", reader.count("FeatureLiquidGlassCapsuleNav(") >= 1 and video.count("FeatureLiquidGlassCapsuleNav(") >= 1),
    ("Capsule component does not read music theme state", "import com.toolbox.allinone.ui.theme.MusicThemeState" not in nav and "val musicThemeState" not in nav),
    ("Book covers are varied deterministically by book metadata", "READER_COVER_PALETTES" in reader and "Math.floorMod((book.title + book.author + book.kind).hashCode()" in reader),
    ("List and grid book progress are clamped", reader.count("book.progress.coerceIn(0, 100) / 100f") >= 2),
    ("Video cover art fills poster ratio instead of letterboxing", "contentScale = ContentScale.Crop" in video[video.index("private fun VideoPosterCard"):video.index("private fun VideoEntryCard")]),
    ("Video poster controls receive contrast scrim", "A subtle bottom scrim" in video and "Color.Black.copy(alpha = 0.64f)" in video),
    ("Video local/online origin label stays visible", 'entry.local -> "本地"' in video and 'else -> "在线"' in video),
    ("Playback progress is clamped before display", "coerceIn(0.0, 1.0).toFloat()" in video and "progress = watchProgress" in video),
    ("Poster title occupies a consistent two-line slot", "minLines = 2" in video[video.index("private fun VideoPosterCard"):video.index("private fun VideoEntryCard")]),
]
failed = []
for label, passed in checks:
    print(f"{'PASS' if passed else 'FAIL'}  {label}")
    if not passed:
        failed.append(label)
print(f"\n{len(checks) - len(failed)}/{len(checks)} focused reader/video UI assertions passed.")
if failed:
    sys.exit(1)
