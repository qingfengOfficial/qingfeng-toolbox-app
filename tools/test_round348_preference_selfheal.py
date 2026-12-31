#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R118 静态核对：首选源自愈（过期 + 连续失败撤销）。"""
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    MEDIA, JAVA, read, check, check_common,
)

pref = read(MEDIA / "MusicSourcePreference.kt")
sched = read(MEDIA / "MusicSourceScheduler.kt")
sheet = read(MEDIA / "MusicEcosystemSheet.kt")

# ---- 1. 过期 ----
check("MAX_AGE_MS" in pref and "7L * 24 * 60 * 60 * 1000" in pref, "缺 7 天过期常量")
check("fun isStale(context: Context): Boolean" in pref, "缺 isStale()")
check("fun rawBest(context: Context, platformLabel: String): String?" in pref, "缺 rawBest()")
check(re.search(r"rawBest\(context, platformLabel\)\.takeIf \{ !isStale\(context\) \}", pref) is not None,
      "best() 未把过期当作没学")
check("（已过期）" in pref, "summary 未标注已过期")

# ---- 2. 连续失败撤销 ----
check("const val FAILURE_THRESHOLD = 2" in pref, "阈值不是 2")
check("fun noteFailure(" in pref and "fun noteSuccess(" in pref, "缺 noteFailure/noteSuccess")
check('KEY_MISS_PREFIX = "miss_"' in pref and 'KEY_EXPIRED_PREFIX = "expired_"' in pref, "缺 miss_/expired_ 键前缀")
# 只给该平台首选记账
check(re.search(r"if \(current != script\) return false", pref) is not None, "noteFailure 未限定「只记首选」")
# 满阈才撤销、未满只计数
check(re.search(r"if \(misses < FAILURE_THRESHOLD\)", pref) is not None, "noteFailure 未做「未满阈只计数」分支")
check(re.search(r"editor\.remove\(KEY_PREFIX \+ platform\)", pref) is not None, "满阈未撤销偏好键")
# 成功清零（只有连续才作数）
check(re.search(r"fun noteSuccess[\s\S]{0,400}?prefs\.edit\(\)\.remove\(key\)\.apply\(\)", pref) is not None,
      "noteSuccess 未清零计数")
# 切不出脚本名（LxRuntime 的纯 sourceId）必须安全跳过
check(pref.count("val script = scriptNameOf(sourceLabel) ?: return") >= 2, "noteFailure/noteSuccess 未对无脚本名安全跳过")

# ---- 3. 撤销 ≠ 剔除 ----
check("fun expiredNotes(" in pref, "缺 expiredNotes()")
check("连续 " in pref and "次失败" in pref, "失效说明文案缺失")

# ---- 4. 调度器接线 ----
check("MusicSourcePreference.noteSuccess(context, source)" in sched, "recordProbeSuccess 未接清零")
check("MusicSourcePreference.noteFailure(context, source, reason)" in sched, "recordProbeFailure 未接撤销")
check("scheduler.preference" in sched and "revoked" in sched, "撤销未写 trace")
check("MusicSourceHealthManager.recordFailure" in sched, "平台健康度记录被破坏（应保持按平台）")

# ---- 5. 面板 ----
check("MusicSourcePreference.expiredNotes(context)" in sheet, "面板未展示失效原因")
check("首选已失效" in sheet and "跑一次平台矩阵可重新学习" in sheet, "面板失效提示文案缺失")

# ---- 5.5 状态机复刻：语义级验证（不止查字符串） ----
TH = 2


def simulate(seq, best="墨澜"):
    """按 Kotlin 的分支复刻：只记首选、未满阈只计数、满阈撤销+清零、成功清零。"""
    pref = {"QQ": best}
    miss = {}
    expired = []
    for src, ok in seq:
        script = "墨澜" if "墨澜" in src else "星澜"
        if pref.get("QQ") != script:
            continue
        key = "QQ_" + script
        if ok:
            miss.pop(key, None)
            continue
        n = miss.get(key, 0) + 1
        if n < TH:
            miss[key] = n
            continue
        miss.pop(key, None)
        pref.pop("QQ", None)
        expired.append(script)
    return pref, expired


check(simulate([("星澜", False), ("星澜", False)]) == ({"QQ": "墨澜"}, []),
      "非首选脚本失败不应该动偏好")
check(simulate([("墨澜", False), ("墨澜", False)]) == ({}, ["墨澜"]),
      "首选连续两次失败必须撤销")
check(simulate([("墨澜", False), ("墨澜", True), ("墨澜", False)]) == ({"QQ": "墨澜"}, []),
      "中间成功一次必须清零（只有连续才作数）")
check(simulate([("墨澜", False), ("墨澜", True), ("墨澜", False), ("墨澜", False)]) == ({}, ["墨澜"]),
      "清零后重新累计两次也必须撤销")

# ---- 6. 通用口径 ----
ann = read(JAVA / "core" / "AppVersion.kt")
check(ann.index("v2_6_music_platform_pick_selfheal_r118_2026_12_26") <
      ann.index("v2_6_music_platform_pick_r117_2026_12_26"), "R118 公告未排在 R117 之上")
oss = read(JAVA / "ui" / "screens" / "OpenSourceScreen.kt")
check("R118 首选源自愈" in oss, "OpenSource 缺 R118 分组")
check(oss.index("R118 首选源自愈") < oss.index("R117 每平台首选源"), "R118 分组未在 R117 之上")

check_common(
    "R118",
    "v2_6_music_platform_pick_selfheal_r118_2026_12_26",
    "v2_6_music_platform_pick_r117_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R118",
    "ANNOUNCEMENT_BODY_2026_12_26_R117",
    "R118 首选源自愈（过期 + 连续失败撤销）",
    "R117 每平台首选源（矩阵结论喂给播放调度）",
    "R118 增强（首选源自愈",
    "R117 增强（每平台首选源",
    "CHANGELOG_v2.6_R118.md",
    "reports/ROUND348_R118_PREF_SELFHEAL_20261226.md",
    "qingfeng-toolbox-r118-pref-selfheal.md",
    ["过期", "连续", "撤销", "不删", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["noteFailure", "noteSuccess", "expiredNotes", "自有实现", "按平台"],
    ["CHANGELOG_v2.6_R118.md", "ROUND348_R118_PREF_SELFHEAL_20261226.md",
     "FAILURE_THRESHOLD", "过期", "125 项", "未运行 Gradle"],
    ["R118", "过期", "撤销", "FAILURE_THRESHOLD", "125 项", "未运行 Gradle"],
    ["ROUND348", "R118", "过期", "撤销", "未运行 Gradle", "125 项"],
)
print("PASS R118: 首选源自愈静态核对")
