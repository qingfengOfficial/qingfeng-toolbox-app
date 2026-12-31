#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R117 静态核对：每平台首选源（矩阵结论 → 播放调度）。"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    MEDIA, JAVA, ROOT, read, check, check_common,
)

sc = read(MEDIA / "MusicSourceSelfCheck.kt")
pref = read(MEDIA / "MusicSourcePreference.kt")
sched = read(MEDIA / "MusicSourceScheduler.kt")
sheet = read(MEDIA / "MusicEcosystemSheet.kt")

# ---- 1. 自检结果：resolveMs 只算取链段 ----
check("val resolveMs: Long = 0L" in sc, "SelfCheckOutcome 缺 resolveMs 默认值")
check(re.search(r"resolveMs\s*=\s*cost", sc) is not None, "probePlatform 未把 cost 填进 resolveMs")
check("data class PlatformPick(" in sc, "缺 PlatformPick")
check("fun picks(outcomes" in sc, "缺 picks()")
check("fun summarizePicks(picks" in sc, "缺 summarizePicks()")
check("hasPick" in sc, "PlatformPick 缺 hasPick")
check(re.search(r"if \(it\.resolveMs > 0L\) it\.resolveMs else it\.elapsedMs", sc) is not None,
      "picks 未按 resolveMs 优先 / elapsedMs 兜底")
check("脚本未声明" in sc, "picks 未沿用 R116「未声明」排除口径")
check("fun seconds(" in sc, "缺 seconds() 格式化")

# ---- 2. 偏好存储 ----
for name in ("fun record(", "fun best(", "fun rankOf(", "fun scriptNameOf(",
             "fun summary(", "fun clear("):
    check(name in pref, "MusicSourcePreference 缺 " + name)
check('KEY_PREFIX = "pref_"' in pref, "偏好键前缀不是 pref_")
check("KEY_LEARNED_AT" in pref, "缺 learned_at")
check(re.search(r"editor\.remove\(key\)", pref) is not None, "无可用源时未移除旧偏好")
check('it != "JS"' in pref and 'it != "原生"' in pref, "scriptNameOf 会把 JS/原生 当脚本名")
check("parts.size < 2" in pref, "scriptNameOf 未处理非复合串")
check("MusicPlaybackResolver.platformLabel(sourceLabel)" in pref, "rankOf 未走 platformLabel 归一")
check("PLATFORM_LABELS" in pref, "clear 未按平台清单清理")

# ---- 3. 调度排序链：位置是关键断言 ----
check("val scriptRank: Int = 1" in sched, "Decision 缺 scriptRank 默认值")
check("MusicSourcePreference.rankOf(" in sched and "MusicSourcePreference.scriptNameOf(" in sched,
      "plan 未调用偏好 / 脚本名解析")
key = ".thenBy { it.decision.scriptRank }"
check(key in sched, "排序链缺 scriptRank 一位")
cool_at = sched.index(".thenBy { it.decision.coolingDown }")
score_at = sched.index(".thenBy { it.decision.score }")
script_at = sched.index(key)
index_at = sched.index(".thenBy { it.index }")
check(cool_at < score_at < script_at < index_at,
      f"排序链位置错：coolingDown={cool_at} score={score_at} scriptRank={script_at} index={index_at}")
check("(pref)" in sched, "trace 未标记 (pref)")
# 只改次序，不许顺手改预算
check("maxConcurrent" in sched, "并发上限字段丢失")

# ---- 4. 面板接线 ----
check("MusicSourceSelfCheck.picks(outcomes)" in sheet, "矩阵结束后未算 picks")
check("MusicSourcePreference.record(context, picks)" in sheet, "矩阵结束后未落偏好")
check("MusicSourcePreference.clear(context)" in sheet, "缺清空首选入口")
check("MusicSourcePreference.summary(context)" in sheet, "面板缺首选源摘要行")
check("首选 · " in sheet, "结果区缺首选行文案")

# ---- 5. 公告 / 致谢 ----
ann = read(JAVA / "core" / "AppVersion.kt")
check(ann.index("v2_6_music_platform_pick_r117_2026_12_26") <
      ann.index("v2_6_music_platform_matrix_r116_2026_12_26"), "R117 公告未排在 R116 之上")
oss = read(JAVA / "ui" / "screens" / "OpenSourceScreen.kt")
check("R117 每平台首选源" in oss, "OpenSource 缺 R117 分组")
check(oss.index("R117 每平台首选源") < oss.index("R116 平台矩阵"), "R117 分组未在 R116 之上")

# ---- 6. 通用口径（版本/工具数/权限/文档/经验） ----
check_common(
    "R117",
    "v2_6_music_platform_pick_r117_2026_12_26",
    "v2_6_music_platform_matrix_r116_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R117",
    "ANNOUNCEMENT_BODY_2026_12_26_R116",
    "R117 每平台首选源（矩阵结论喂给播放调度）",
    "R116 平台矩阵自检",
    "R117 增强（每平台首选源",
    "R116 增强（平台矩阵自检",
    "CHANGELOG_v2.6_R117.md",
    "reports/ROUND347_R117_PLATFORM_PICK_20261226.md",
    "qingfeng-toolbox-r117-platform-pick.md",
    ["每平台首选源", "首选源", "清空首选", "resolveMs", "125 项",
     "2.6 / versionCode 26", "未运行 Gradle"],
    ["scriptNameOf", "scriptRank", "自有实现", "冷却"],
    ["CHANGELOG_v2.6_R117.md", "ROUND347_R117_PLATFORM_PICK_20261226.md",
     "scriptRank", "首选源", "125 项", "未运行 Gradle"],
    ["R117", "scriptRank", "首选源", "125 项", "未运行 Gradle"],
    ["ROUND347", "R117", "首选源", "排序链", "未运行 Gradle", "125 项"],
)
print("PASS R117: 每平台首选源静态核对")
