#!/usr/bin/env python3
"""R106 静态核对：听歌画像（music_profile_* 25 条）。"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    JAVA, MEDIA, check, check_brand_free, check_common, brackets_balanced, check_text_map, read,
)

check_text_map(MEDIA / "MusicProfileText.kt", "music_profile", 25)

new_files = [MEDIA / "MusicProfileText.kt", MEDIA / "MusicProfile.kt", MEDIA / "MusicProfileScreen.kt"]
check_brand_free(new_files)
for path in new_files + [
    MEDIA / "MusicMineScreen.kt",
    JAVA / "domain/MediaRepository.kt",
    JAVA / "data/db/PreviewUsageDao.kt",
    JAVA / "data/repository/PreviewUsageRepository.kt",
    JAVA / "ui/QfRoutes.kt",
    JAVA / "ui/MainScreen.kt",
]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

model_src = read(MEDIA / "MusicProfile.kt")
for token in [
    "data class MusicProfileRank(",
    "data class MusicProfileBucket(",
    "data class MusicPortrait(",
    "object MusicProfileRules",
    "fun formatDays(days: Int): String",
    "MusicProfileText.DAYS_YEAR",
    "fun formatMinutes(minutes: Int): String",
    "fun formatPlays(plays: Int): String",
    "fun formatPeak(hour: Int?): String?",
    "MusicProfileText.PEAK",
    "fun sourceLabel(uri: String): String",
    'value.startsWith("content://") || value.startsWith("file://") -> "本机"',
    'value.startsWith("http://") || value.startsWith("https://")',
    "fun build(sessions: List<MusicReportSession>, nowMs: Long = System.currentTimeMillis()): MusicPortrait",
    "val activeDayKeys = linkedSetOf<String>()",
    "val weekdayCounts = IntArray(7)",
    "ChronoUnit.DAYS.between(prev, curr) == 1L",
    "completionRate = (completedCount * 100 / total)",
    "skipRate = ((total - completedCount) * 100 / total)",
    "val weekdayBuckets = WEEKDAYS.mapIndexed",
    "val topArtists = artistCounts.entries",
    "val topTracks = trackCounts.entries",
    ".take(5)",
]:
    check(token in model_src, f"MusicProfile.kt missing: {token}")
check("MusicProfileText.SIGNED_OUT" not in model_src and "MusicProfileText.SIGN_IN" not in model_src,
      "MusicProfile.kt must not fake signed-out/sign-in flow")

screen_src = read(MEDIA / "MusicProfileScreen.kt")
for token in [
    "fun MusicProfileScreen(",
    "QfTopAppBarBack(",
    "container.previewUsage.mediaSessions(0L, endMs)",
    "PlayHistory.load(context)",
    "MusicProfileRules.build(sessions, endMs)",
    "container.previewUsage.clearMediaSessions()",
    "if (!cleared) error(\"preview_usage clear failed\")",
    "PlayHistory.clear(context)",
    "MusicFeedbackStore.clear(context)",
    "MusicDailyStore.reset(context, keepEnabled = daily.enabled)",
    "taste.copy(likedArtists = emptySet(), likedLanguages = emptySet()).sanitized()",
    "MusicProfileText.TITLE",
    "MusicProfileText.EMPTY",
    "MusicProfileText.EMPTY_DETAIL",
    "MusicProfileText.METRIC_ACTIVE_DAYS",
    "MusicProfileText.METRIC_STREAK",
    "MusicProfileText.METRIC_PLAYS",
    "MusicProfileText.METRIC_MINUTES",
    "MusicProfileText.METRIC_COMPLETION",
    "MusicProfileText.METRIC_SKIP",
    "MusicProfileText.TOP_ARTISTS",
    "MusicProfileText.TOP_TRACKS",
    "MusicProfileText.SOURCES",
    "MusicProfileText.WEEKDAYS",
    "MusicProfileText.CLEAR",
    "MusicProfileText.CLEAR_ACTION",
    "MusicProfileText.CLEAR_CONFIRM",
    "MusicProfileText.CLEARED",
    "MusicProfileText.CLEAR_FAILED",
    "AlertDialog(",
    "本机听歌数据 · 无需登录",
    "不会请求服务器",
]:
    check(token in screen_src, f"MusicProfileScreen.kt missing: {token}")

dao_src = read(JAVA / "data/db/PreviewUsageDao.kt")
check('@Query("DELETE FROM preview_usage WHERE usageType = \'media\'")' in dao_src, "PreviewUsageDao missing media-only delete query")
check("suspend fun deleteMediaSessions(): Int" in dao_src, "PreviewUsageDao missing deleteMediaSessions")
repo_src = read(JAVA / "data/repository/PreviewUsageRepository.kt")
check("override suspend fun clearMediaSessions(): Boolean" in repo_src, "PreviewUsageRepository missing clearMediaSessions")
check("dao.deleteMediaSessions() >= 0" in repo_src, "PreviewUsageRepository must check delete result")
gateway_src = read(JAVA / "domain/MediaRepository.kt")
check("suspend fun clearMediaSessions(): Boolean = false" in gateway_src, "PreviewUsageGateway missing default clearMediaSessions")
routes_src = read(JAVA / "ui/QfRoutes.kt")
check('const val MUSIC_PROFILE = "music_profile"' in routes_src, "QfRoutes missing MUSIC_PROFILE")
main_src = read(JAVA / "ui/MainScreen.kt")
check("composable(QfRoutes.MUSIC_PROFILE)" in main_src, "MainScreen missing MUSIC_PROFILE route")
check("com.toolbox.allinone.media.MusicProfileScreen(navController, appContainer)" in main_src,
      "MainScreen missing MusicProfileScreen binding")
mine_src = read(MEDIA / "MusicMineScreen.kt")
for token in ["MusicProfileText.TITLE", "QfRoutes.MUSIC_PROFILE"]:
    check(token in mine_src, f"MusicMineScreen.kt missing R106 entry: {token}")

check_common(
    "R106", "v2_6_music_profile_r106_2026_12_25", "v2_6_music_dislike_r105_2026_12_25",
    "ANNOUNCEMENT_BODY_2026_12_25_R106", "ANNOUNCEMENT_BODY_2026_12_25_R105",
    "R106 Voyage 1.1.5 听歌画像（活跃天数 / 完播率 / 音源与榜单）", "R105 Voyage 1.1.5 不感兴趣原因与反馈管理（原因确认 / 到期恢复 / 撤销）",
    "R106 增强（Voyage 1.1.5 听歌画像 / 活跃天数与完播率）", "R105 增强（Voyage 1.1.5 不感兴趣原因与反馈管理）",
    "CHANGELOG_v2.6_R106.md", "reports/ROUND336_R106_VOYAGE_MUSIC_PROFILE_20261225.md", "qingfeng-toolbox-r106-music-profile.md",
    ["听歌画像", "music_profile_*", "25 条", "MusicProfile.kt", "MusicProfileScreen.kt", "PreviewUsageDao.deleteMediaSessions", "QfRoutes.MUSIC_PROFILE", "MainScreen", "MusicMineScreen", "本机", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["music_profile_*", "25 条", "MusicProfile.kt", "MusicProfileScreen.kt", "PreviewUsageDao.deleteMediaSessions", "QfRoutes.MUSIC_PROFILE", "MusicMineScreen", "未新增依赖/权限/Service/资产", "未接入参考在线接口"],
    ["CHANGELOG_v2.6_R106.md", "ROUND336_R106_VOYAGE_MUSIC_PROFILE_20261225.md", "MusicProfile.kt", "MusicProfileScreen.kt", "125 项", "未编译", "无登录/云同步"],
    ["R106", "music_profile_*", "25 条", "MusicProfileText.kt", "MusicProfile.kt", "MusicProfileRules", "MusicProfileScreen.kt", "PreviewUsageDao", "QfRoutes.MUSIC_PROFILE", "未运行 Gradle", "125 项", "本机"],
    ["ROUND336", "R106", "music_profile_*", "25 条", "未运行 Gradle", "125 项", "PreviewUsageDao", "无登录"],
)
print("PASS R106: music_profile_* 25 条静态核对")