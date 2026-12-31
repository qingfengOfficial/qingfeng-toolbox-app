#!/usr/bin/env python3
"""R105 静态核对：不感兴趣原因与反馈管理（music_dislike_* 9 + music_feedback_* 9 条）。"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    MEDIA, check, check_brand_free, check_common, brackets_balanced, check_text_map, read,
)

check_text_map(MEDIA / "MusicDislikeText.kt", "music_dislike", 9)
check_text_map(MEDIA / "MusicFeedbackText.kt", "music_feedback", 9)

new_files = [
    MEDIA / "MusicDislikeText.kt", MEDIA / "MusicFeedbackText.kt",
    MEDIA / "MusicFeedback.kt", MEDIA / "MusicFeedbackSheet.kt",
]
check_brand_free(new_files)
for path in new_files + [MEDIA / "MusicDailyScreen.kt", MEDIA / "MusicMineScreen.kt"]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

model_src = read(MEDIA / "MusicFeedback.kt")
for token in [
    "enum class MusicDislikeReason { TRACK, ARTIST, WRONG, QUALITY, TIRED }",
    "enum class MusicFeedbackType { TRACK, ARTIST }",
    "data class MusicFeedbackRecord(",
    "data class DislikeTarget(",
    "data class DislikeOption(",
    "data class FeedbackReconcileResult(",
    "object MusicDislikeRules",
    "fun optionsFor(target: DislikeTarget): List<DislikeOption>",
    "fun reasonLabel(reason: MusicDislikeReason, artist: String = \"\"): String",
    "fun durationDays(reason: MusicDislikeReason, type: MusicFeedbackType): Int",
    "type == MusicFeedbackType.ARTIST -> 90",
    "reason == MusicDislikeReason.QUALITY -> 30",
    "reason == MusicDislikeReason.TIRED -> 30",
    "else -> 7",
    "fun newRecord(",
    "fun untilLabel(record: MusicFeedbackRecord",
    "MusicFeedbackText.UNTIL",
    "fun activeRecords(records: List<MusicFeedbackRecord>",
    "fun reconcile(prefs: DailyPreferences, records: List<MusicFeedbackRecord>, nowMs: Long): FeedbackReconcileResult",
    "MusicFeedbackType.TRACK -> nextPrefs.copy(blockedTracks = nextPrefs.blockedTracks - record.key)",
    "fun MusicFeedbackRecord.sanitized()",
    "object MusicFeedbackStore",
    'const val PREFS = "qf_music_feedback"',
    'const val KEY = "records_json"',
    "internal fun encode(records: List<MusicFeedbackRecord>)",
    "internal fun decode(raw: String?): List<MusicFeedbackRecord>",
    ".distinctBy { it.type to it.key }.take(300)",
    "object MusicFeedbackController",
    "fun undo(context: Context, record: MusicFeedbackRecord): Boolean",
    "fun reconcile(context: Context, prefs: DailyPreferences, nowMs: Long = System.currentTimeMillis()): FeedbackReconcileResult",
    "MusicDailyStore.save(context, prefs.sanitized())",
    "MusicTasteStore.save(context, nextTaste)",
]:
    check(token in model_src, f"MusicFeedback.kt missing: {token}")

sheet_src = read(MEDIA / "MusicFeedbackSheet.kt")
for token in [
    "fun MusicDislikeDialog(",
    "fun MusicFeedbackSheet(",
    "AlertDialog(",
    "ModalBottomSheet(",
    "MusicDislikeRules.optionsFor(target)",
    "MusicDislikeText.TITLE",
    "MusicDislikeText.CONFIRM",
    "enabled = selected != null",
    "MusicFeedbackText.SUPPRESSED",
    "MusicFeedbackText.UNDO",
    "MusicFeedbackText.UNDONE",
    "MusicFeedbackText.UNDO_FAILED",
    "MusicFeedbackText.EMPTY",
    "MusicDislikeRules.typeLabel(type)",
    "MusicDislikeRules.untilLabel(record)",
    "var localRecords by remember(records) { mutableStateOf(records) }",
]:
    check(token in sheet_src, f"MusicFeedbackSheet.kt missing: {token}")

daily_src = read(MEDIA / "MusicDailyScreen.kt")
for token in [
    "var pendingDislike by remember { mutableStateOf<DislikeTarget?>(null) }",
    "var showFeedbackSheet by remember { mutableStateOf(false) }",
    "var feedbackRecords by remember { mutableStateOf(MusicFeedbackStore.load(context)) }",
    "MusicFeedbackController.reconcile(context, MusicDailyStore.load(context))",
    "fun applyDislike(target: DislikeTarget, reason: MusicDislikeReason)",
    "MusicDislikeRules.newRecord(actualType, key, label, reason)",
    "MusicFeedbackController.add(context, record)",
    "fun undoFeedback(record: MusicFeedbackRecord): Boolean",
    "MusicFeedbackController.undo(context, record)",
    "MusicDislikeText.DONE",
    "MusicFeedbackText.SUPPRESSED",
    "MusicFeedbackText.TITLE",
    "MusicFeedbackStore.clear(context)",
    "onDislikeTrack = {",
    "onDislikeArtist = {",
    "MusicDislikeDialog(",
    "MusicFeedbackSheet(",
]:
    check(token in daily_src, f"MusicDailyScreen.kt missing R105 wiring: {token}")

mine_src = read(MEDIA / "MusicMineScreen.kt")
for token in [
    "var showFeedbackSheet by remember { mutableStateOf(false) }",
    "MusicFeedbackText.TITLE",
    "MusicFeedbackSheet(",
    "MusicFeedbackController.undo(context, record)",
    "showFeedbackSheet = true",
]:
    check(token in mine_src, f"MusicMineScreen.kt missing R105 wiring: {token}")

check_common(
    "R105", "v2_6_music_dislike_r105_2026_12_25", "v2_6_music_taste_r104_2026_12_25",
    "ANNOUNCEMENT_BODY_2026_12_25_R105", "ANNOUNCEMENT_BODY_2026_12_25_R104",
    "R105 Voyage 1.1.5 不感兴趣原因与反馈管理（原因确认 / 到期恢复 / 撤销）", "R104 Voyage 1.1.5 推荐偏好与首次引导（喜欢的歌手 / 语种加权）",
    "R105 增强（Voyage 1.1.5 不感兴趣原因与反馈管理）", "R104 增强（Voyage 1.1.5 推荐偏好与首次引导）",
    "CHANGELOG_v2.6_R105.md", "reports/ROUND335_R105_VOYAGE_MUSIC_FEEDBACK_20261225.md", "qingfeng-toolbox-r105-music-feedback.md",
    ["不感兴趣", "music_dislike_*", "9 条", "music_feedback_*", "MusicFeedback.kt", "MusicFeedbackSheet.kt", "MusicDailyScreen", "MusicMineScreen", "撤销", "90 天", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["music_dislike_*", "9 条", "music_feedback_*", "MusicFeedback.kt", "MusicFeedbackSheet.kt", "MusicDailyScreen", "MusicMineScreen", "未新增依赖/权限/Service/资产", "未接入参考在线接口"],
    ["CHANGELOG_v2.6_R105.md", "ROUND335_R105_VOYAGE_MUSIC_FEEDBACK_20261225.md", "MusicFeedback.kt", "MusicFeedbackSheet.kt", "MusicDailyScreen", "MusicMineScreen", "125 项", "未编译", "风格不推荐"],
    ["R105", "music_dislike_*", "music_feedback_*", "9 条", "MusicFeedback.kt", "MusicDislikeRules", "MusicFeedbackStore", "MusicFeedbackController", "MusicFeedbackSheet.kt", "未运行 Gradle", "7 天", "30 天", "90 天", "125 项"],
    ["ROUND335", "R105", "music_dislike_*", "music_feedback_*", "9 条", "18 条", "未运行 Gradle", "125 项", "风格"],
)
print("PASS R105: music_dislike_* 9 + music_feedback_* 9 条静态核对")