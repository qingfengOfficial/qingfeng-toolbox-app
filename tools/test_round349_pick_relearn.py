#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R119 静态核对：首选失效后一键重学（单平台、面板触发、播放侧零请求）。"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    MEDIA, JAVA, read, check, check_common,
)

sc = read(MEDIA / "MusicSourceSelfCheck.kt")
pref = read(MEDIA / "MusicSourcePreference.kt")
sheet = read(MEDIA / "MusicEcosystemSheet.kt")
sched = read(MEDIA / "MusicSourceScheduler.kt")
resolver = read(MEDIA / "MusicPlaybackResolver.kt")

# ---- 1. 矩阵按平台过滤 ----
check("platforms: List<String> = PLATFORM_LABELS" in sc, "runMatrix 缺 platforms 参数（默认全平台）")
check("val total = sources.size * platforms.size" in sc, "进度分母未随平台过滤变化")
check("for (platformLabel in platforms)" in sc, "矩阵循环未改用 platforms")
# 默认值必须等于全平台，保证原调用点行为不变
check('val PLATFORM_LABELS: List<String> = listOf("QQ", "酷我", "酷狗", "网易云", "咪咕")' in sc,
      "平台常量丢失或改序（默认参数依赖它）")

# ---- 2. 待重学标记 ----
check('KEY_RELEARN_PREFIX = "relearn_"' in pref, "缺 relearn_ 键前缀")
check("fun pendingRelearn(context: Context): List<String>" in pref, "缺 pendingRelearn()")
check("fun clearRelearn(context: Context, platformLabel: String)" in pref, "缺 clearRelearn()")
# 撤销时写标记
check(pref.index("fun noteFailure(") < pref.index('editor.putLong(KEY_RELEARN_PREFIX + platform'),
      "撤销点未写待重学标记")
# 写新结论时清掉标记与失效说明（否则面板自相矛盾）
for key in ("editor.remove(KEY_RELEARN_PREFIX + pick.platformLabel)",
            "editor.remove(KEY_EXPIRED_PREFIX + pick.platformLabel)"):
    check(key in pref, "record 未清理：" + key)
check("startsWith(KEY_RELEARN_PREFIX)" in pref, "clear() 未连带清 relearn_")

# ---- 3. 播放侧零请求（本轮最重要的边界） ----
for name, body in (("MusicSourceScheduler", sched), ("MusicPlaybackResolver", resolver)):
    check("runMatrix" not in body, name + " 不得在播放路径调用 runMatrix（会产生额外网络请求）")
    check("MusicSourceSelfCheck" not in body or "picks" in body, name + " 不应依赖自检探测")
check("MusicSourcePreference.pendingRelearn(" not in sched, "调度器不应读待重学标记（无需参与排序）")

# ---- 4. 面板接线 ----
check("MusicSourcePreference.pendingRelearn(context)" in sheet, "面板未读待重学列表")
check("platforms = listOf(target)" in sheet, "重学未限定单平台")
check("MusicSourcePreference.clearRelearn(context, target)" in sheet, "重学后未清标记")
check("待重学：" in sheet and "重学 " in sheet, "面板缺待重学提示/按钮文案")
check("只测该平台" in sheet, "面板未说明重学范围（避免用户以为会全量重跑）")
check("relearning == null && !matrixRunning && !checkingAll" in sheet.replace("\n", " ").replace("  ", " "),
      "重学按钮未与矩阵/自检互斥")

# ---- 5. 通用口径 ----
ann = read(JAVA / "core" / "AppVersion.kt")
check(ann.index("v2_6_music_pick_relearn_r119_2026_12_26") <
      ann.index("v2_6_music_platform_pick_selfheal_r118_2026_12_26"), "R119 公告未排在 R118 之上")
oss = read(JAVA / "ui" / "screens" / "OpenSourceScreen.kt")
check("R119 失效后一键重学" in oss, "OpenSource 缺 R119 分组")
check(oss.index("R119 失效后一键重学") < oss.index("R118 首选源自愈"), "R119 分组未在 R118 之上")

check_common(
    "R119",
    "v2_6_music_pick_relearn_r119_2026_12_26",
    "v2_6_music_platform_pick_selfheal_r118_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R119",
    "ANNOUNCEMENT_BODY_2026_12_26_R118",
    "R119 失效后一键重学（单平台、面板触发）",
    "R118 首选源自愈（过期 + 连续失败撤销）",
    "R119 增强（失效后一键重学",
    "R118 增强（首选源自愈",
    "CHANGELOG_v2.6_R119.md",
    "reports/ROUND349_R119_PICK_RELEARN_20261226.md",
    "qingfeng-toolbox-r119-pick-relearn.md",
    ["重学", "只测该平台", "不自动", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["platforms", "pendingRelearn", "clearRelearn", "自有实现", "播放侧"],
    ["CHANGELOG_v2.6_R119.md", "ROUND349_R119_PICK_RELEARN_20261226.md",
     "platforms", "重学", "125 项", "未运行 Gradle"],
    ["R119", "重学", "platforms", "单平台", "125 项", "未运行 Gradle"],
    ["ROUND349", "R119", "重学", "单平台", "未运行 Gradle", "125 项"],
)
print("PASS R119: 失效后一键重学静态核对")
