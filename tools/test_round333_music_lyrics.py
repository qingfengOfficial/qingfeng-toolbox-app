#!/usr/bin/env python3
"""R103 静态核对：歌词样式与操作（music_lyrics_* 69 条）。"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    MEDIA, check, check_brand_free, check_common, brackets_balanced, check_text_map, read,
)

check_text_map(MEDIA / "MusicLyricsText.kt", "music_lyrics", 68, extra={"TITLE": "歌词"})

new_files = [MEDIA / "MusicLyricsText.kt", MEDIA / "MusicLyrics.kt", MEDIA / "MusicLyricsSheet.kt"]
check_brand_free(new_files)
for path in new_files + [MEDIA / "MediaPlayerScreen.kt"]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

model_src = read(MEDIA / "MusicLyrics.kt")
for token in [
    "enum class MusicLyricsWeight { REGULAR, MEDIUM, BOLD, BLACK }",
    "enum class MusicLyricsColorSource { WHITE, ARTWORK, CUSTOM }",
    "enum class MusicLyricsFont { SYSTEM, MONO, SERIF, CUSTOM }",
    "data class MusicLyricsStyle(",
    "fun MusicLyricsStyle.sanitized()",
    "object MusicLyricsRules",
    'const val PREFS = "qf_music_lyrics_style"',
    'const val KEY = "style_json"',
    "const val MIN_FONT_SIZE = 14",
    "const val MAX_FONT_SIZE = 40",
    "const val MIN_LINE_HEIGHT = 100",
    "const val MAX_LINE_HEIGHT = 200",
    "const val MIN_BLUR = 0",
    "const val MAX_BLUR = 24",
    "const val MIN_SCROLL_DURATION = 0",
    "const val MAX_SCROLL_DURATION = 600",
    "fun sanitize(style: MusicLyricsStyle)",
    "fun styleSummary(style: MusicLyricsStyle)",
    "fun activeFontSize(style: MusicLyricsStyle)",
    "fun inactiveFontSize(style: MusicLyricsStyle)",
    "fun resolveTypeface(style: MusicLyricsStyle)",
    "object MusicLyricsStore",
    "fun reset(context: Context): MusicLyricsStyle",
    "data class LyricsFontImportResult(",
    "object MusicLyricsFontStore",
    'const val DIR_NAME = "lyrics-fonts"',
    "const val MAX_FONT_BYTES = 8L * 1024L * 1024L",
    "Typeface.createFromFile",
    "suspend fun importFont(context: Context, uri: Uri)",
    "fun deleteFont(path: String)",
]:
    check(token in model_src, f"MusicLyrics.kt missing: {token}")

sheet_src = read(MEDIA / "MusicLyricsSheet.kt")
for token in [
    "fun MusicLyricsSheet(",
    "ModalBottomSheet(",
    "MusicLyricsText.STYLE",
    "MusicLyricsText.SECTION_TEXT",
    "MusicLyricsText.SECTION_LAYOUT",
    "MusicLyricsText.SECTION_CAPTIONS",
    "MusicLyricsText.SECTION_COLOR",
    "MusicLyricsText.SECTION_FONT",
    "MusicLyricsText.SECTION_TIMING",
    "MusicLyricsText.SECTION_OTHER",
    "MusicLyricsText.SIMPLE_PAGE",
    "MusicLyricsText.BLUR",
    "MusicLyricsText.GLOW",
    "MusicLyricsText.MATCH",
    "当前版本仅展示，不会请求其他平台",
    "MusicLyricsText.FONT_IMPORT",
    "MusicLyricsText.FONT_DELETE",
    "MusicLyricsText.COPY",
    "MusicLyricsText.EXPORT",
    "MusicLyricsText.IMPORT",
    "MusicLyricsText.RESET_CONFIRM",
]:
    check(token in sheet_src, f"MusicLyricsSheet.kt missing: {token}")

player_src = read(MEDIA / "MediaPlayerScreen.kt")
for token in [
    "private fun LyricsPage(",
    "onTogglePlay: () -> Unit = {}",
    "MusicLyricsStore.load(context)",
    "MusicLyricsStore.save(context, next)",
    "MusicLyricsFontStore.importFont(context, picked)",
    "MusicLyricsFontStore.deleteFont(lyricStyle.customFontPath)",
    "MusicLyricsSheet(",
    "Icons.Default.Tune",
    "val copyLyrics: () -> Unit",
    "fontFamily: FontFamily? = null",
    "lineHeight: TextUnit = TextUnit.Unspecified",
    "letterSpacing: TextUnit = TextUnit.Unspecified",
    "shadow: Shadow? = null",
]:
    check(token in player_src, f"MediaPlayerScreen.kt missing R103 wiring: {token}")

check_common(
    "R103", "v2_6_music_lyrics_r103_2026_12_25", "v2_6_music_account_r102_2026_12_25",
    "ANNOUNCEMENT_BODY_2026_12_25_R103", "ANNOUNCEMENT_BODY_2026_12_25_R102",
    "R103 Voyage 1.1.5 歌词样式（字号字重 / 颜色发光 / 景深模糊 / 自定义字体）", "R102 Voyage 1.1.5 平台账号工具（核实登录 / Cookie 导入 / 错误映射）",
    "R103 增强（Voyage 1.1.5 歌词样式）", "R102 增强（Voyage 1.1.5 平台账号工具 / 核实登录与 Cookie 导入）",
    "CHANGELOG_v2.6_R103.md", "reports/ROUND333_R103_VOYAGE_MUSIC_LYRICS_20261225.md", "qingfeng-toolbox-r103-music-lyrics.md",
    ["歌词样式", "music_lyrics_*", "69 条", "MusicLyrics.kt", "MusicLyricsSheet.kt", "MediaPlayerScreen", "和声字号", "跨平台逐字歌词", "Typeface.createFromFile", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["music_lyrics_*", "69 条", "MusicLyrics.kt", "MusicLyricsSheet.kt", "MediaPlayerScreen", "lyrics-fonts", "未新增依赖/权限/Service/资产", "未接入参考在线接口"],
    ["CHANGELOG_v2.6_R103.md", "ROUND333_R103_VOYAGE_MUSIC_LYRICS_20261225.md", "MusicLyrics.kt", "MusicLyricsSheet.kt", "125 项", "未编译", "和声字号", "跨平台逐字歌词"],
    ["R103", "music_lyrics_*", "MusicLyrics.kt", "MusicLyricsStore", "MusicLyricsFontStore", "MusicLyricsSheet.kt", "MediaPlayerScreen", "未运行 Gradle", "69 条", "125 项", "和声字号", "Typeface.createFromFile"],
    ["ROUND333", "R103", "music_lyrics_*", "69 条", "未运行 Gradle", "125 项", "和声字号", "Typeface.createFromFile"],
)
print("PASS R103: music_lyrics_* 69 条静态核对")