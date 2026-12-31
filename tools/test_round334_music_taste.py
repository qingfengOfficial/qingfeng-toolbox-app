#!/usr/bin/env python3
"""R104 静态核对：推荐偏好与首次引导（music_taste_* 9 + music_onboarding_* 8 条）。"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    MEDIA, check, check_brand_free, check_common, brackets_balanced, check_text_map, read,
)

check_text_map(MEDIA / "MusicTasteText.kt", "music_taste", 9)
check_text_map(MEDIA / "MusicOnboardingText.kt", "music_onboarding", 8)

new_files = [
    MEDIA / "MusicTasteText.kt", MEDIA / "MusicOnboardingText.kt",
    MEDIA / "MusicTaste.kt", MEDIA / "MusicTasteSheet.kt",
]
check_brand_free(new_files)
for path in new_files + [MEDIA / "MusicDailyPicks.kt", MEDIA / "MusicDailyScreen.kt", MEDIA / "MusicMineScreen.kt"]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

model_src = read(MEDIA / "MusicTaste.kt")
for token in [
    "data class MusicTasteSettings(",
    "val likedArtists: Set<String> = emptySet()",
    "val likedLanguages: Set<String> = emptySet()",
    "val onboardingDone: Boolean = false",
    "fun MusicTasteSettings.sanitized()",
    "object MusicTasteRules",
    'const val PREFS = "qf_music_taste"',
    'const val KEY = "taste_json"',
    "const val MIN_ARTISTS = 1",
    "const val MAX_CANDIDATES = 24",
    "fun candidateArtists(",
    "fun selectedArtistsSummary(settings: MusicTasteSettings)",
    "fun selectedLanguagesSummary(settings: MusicTasteSettings)",
    "fun mergeIntoDaily(prefs: DailyPreferences, taste: MusicTasteSettings)",
    "object MusicTasteStore",
    "fun markOnboardingDone(context: Context, settings: MusicTasteSettings)",
    "internal fun encode(settings: MusicTasteSettings)",
    "internal fun decode(raw: String?)",
    "put(\"onboardingDone\", safe.onboardingDone)",
]:
    check(token in model_src, f"MusicTaste.kt missing: {token}")

picks_src = read(MEDIA / "MusicDailyPicks.kt")
for token in [
    "val DAILY_LANGUAGES: List<String>",
    "val likedArtists: Set<String> = emptySet()",
    "val likedLanguages: Set<String> = emptySet()",
    "likedLanguages = likedLanguages.filter { it in DAILY_LANGUAGES }.toSet()",
    'put("likedArtists", jsonArrayOfStrings(safe.likedArtists))',
    'put("likedLanguages", jsonArrayOfStrings(safe.likedLanguages))',
    "likedArtists = json.optStringSet(\"likedArtists\")",
    "likedLanguages = json.optStringSet(\"likedLanguages\")",
    "fun inferDailyLanguage(",
    "val likedArtistNorms = safe.likedArtists.map { normalizeDailyName(it) }.toSet()",
    "val likedLanguages = safe.likedLanguages",
    ".putString(KEY, encode(prefs.sanitized()))",
    ".commit()",
]:
    check(token in picks_src, f"MusicDailyPicks.kt missing: {token}")

sheet_src = read(MEDIA / "MusicTasteSheet.kt")
for token in [
    "fun MusicTasteSheet(",
    "ModalBottomSheet(",
    "MusicOnboardingText.TITLE",
    "MusicTasteText.TITLE",
    "MusicTasteText.LANGUAGES",
    "MusicTasteText.ARTISTS",
    "MusicTasteText.DATA",
    "MusicOnboardingText.SKIP",
    "MusicOnboardingText.DONE",
    "MusicOnboardingText.SAVE",
    "MusicTasteText.RECOMMEND",
    "MusicOnboardingText.FAILED",
    "MusicTasteText.SAVE_FAILED",
    "val ok = onSave(next)",
    "onOpenTasteData",
]:
    check(token in sheet_src, f"MusicTasteSheet.kt missing: {token}")

daily_src = read(MEDIA / "MusicDailyScreen.kt")
for token in [
    "var tasteOnboarding by remember { mutableStateOf(!tasteSettings.onboardingDone) }",
    "var showTasteSheet by remember { mutableStateOf(!tasteSettings.onboardingDone) }",
    "MusicTasteRules.candidateArtists(history, library, favorites)",
    "MusicTasteRules.mergeIntoDaily(prefs, saved)",
    "MusicTasteRules.mergeIntoDaily(fresh, tasteSettings)",
    "MusicTasteSheet(",
    "onboarding = tasteOnboarding",
    "onSave = { applyTaste(it) }",
    "MusicTasteStore.markOnboardingDone(context, tasteSettings)",
    "MusicTasteText.TITLE",
    "MusicOnboardingText.DONE",
    "QfRoutes.MUSIC_PROFILE",
]:
    check(token in daily_src, f"MusicDailyScreen.kt missing R104 wiring: {token}")

mine_src = read(MEDIA / "MusicMineScreen.kt")
for token in [
    "MusicTasteText.TITLE",
    "MusicTasteSheet(",
    "MusicTasteRules.candidateArtists(",
    "history = PlayHistory.load(context)",
    "favorites = MusicFavorites.load(context)",
    "MusicTasteRules.mergeIntoDaily(MusicDailyStore.load(context), saved)",
    "showTasteSheet = true",
]:
    check(token in mine_src, f"MusicMineScreen.kt missing R104 wiring: {token}")

check_common(
    "R104", "v2_6_music_taste_r104_2026_12_25", "v2_6_music_lyrics_r103_2026_12_25",
    "ANNOUNCEMENT_BODY_2026_12_25_R104", "ANNOUNCEMENT_BODY_2026_12_25_R103",
    "R104 Voyage 1.1.5 推荐偏好与首次引导（喜欢的歌手 / 语种加权）", "R103 Voyage 1.1.5 歌词样式（字号字重 / 颜色发光 / 景深模糊 / 自定义字体）",
    "R104 增强（Voyage 1.1.5 推荐偏好与首次引导）", "R103 增强（Voyage 1.1.5 歌词样式）",
    "CHANGELOG_v2.6_R104.md", "reports/ROUND334_R104_VOYAGE_MUSIC_TASTE_20261225.md", "qingfeng-toolbox-r104-music-taste.md",
    ["推荐偏好", "music_taste_*", "9 条", "music_onboarding_*", "8 条", "MusicTaste.kt", "MusicTasteSheet.kt", "MusicDailyPicks.kt", "MusicDailyScreen", "MusicMineScreen", "音频声学识别", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["music_taste_*", "9 条", "music_onboarding_*", "8 条", "MusicTaste.kt", "MusicTasteSheet.kt", "MusicDailyPicks.kt", "MusicDailyScreen", "MusicMineScreen", "未新增依赖/权限/Service/资产", "未接入参考在线接口"],
    ["CHANGELOG_v2.6_R104.md", "ROUND334_R104_VOYAGE_MUSIC_TASTE_20261225.md", "MusicTaste.kt", "MusicTasteSheet.kt", "MusicDailyPicks.kt", "125 项", "未编译", "音频声学识别"],
    ["R104", "music_taste_*", "music_onboarding_*", "9 条", "8 条", "MusicTaste.kt", "MusicTasteStore", "MusicTasteSheet.kt", "MusicDailyPicks.kt", "未运行 Gradle", "125 项", "音频声学识别"],
    ["ROUND334", "R104", "music_taste_*", "music_onboarding_*", "17 条", "未运行 Gradle", "125 项", "音频声学识别"],
)
print("PASS R104: music_taste_* 9 + music_onboarding_* 8 条静态核对")