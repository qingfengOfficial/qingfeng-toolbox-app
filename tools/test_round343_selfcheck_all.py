#!/usr/bin/env python3
"""R113 静态核对：全部自检（批量串行 + 汇总一句话 + 逐源落日志）。"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    doc_exists,
    JAVA, MEDIA, ROOT, check, check_brand_free, check_common, brackets_balanced, read,
)

self_src = read(MEDIA / "MusicSourceSelfCheck.kt")
sheet_src = read(MEDIA / "MusicEcosystemSheet.kt")

check_brand_free([MEDIA / "MusicSourceSelfCheck.kt", MEDIA / "MusicEcosystemSheet.kt"])
for path in [
    MEDIA / "MusicSourceSelfCheck.kt",
    MEDIA / "MusicEcosystemSheet.kt",
    JAVA / "core/AppVersion.kt",
    JAVA / "ui/screens/OpenSourceScreen.kt",
]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

# ---- 1. 汇总实现 ----
for token in [
    "fun summarize(outcomes: List<SelfCheckOutcome>): String",
    "没有可自检的音源（先获取或导入一个）",
    "个源：",
    " 通过",
    " 未通过（",
]:
    check(token in self_src, f"summarize missing: {token}")

# ---- 2. 面板接线 ----
for token in [
    "var checkingAll by remember",
    'Text(if (checkingAll) "自检中…" else "全部自检")',
    "val installedClouds = cloudSources.mapNotNull",
    "installedClouds.forEach { (cloud, src) ->",
    "MusicSourceSelfCheck.record(context, outcome)",
    '"全部自检：" + MusicSourceSelfCheck.summarize(outcomes)',
]:
    check(token in sheet_src, f"MusicEcosystemSheet missing: {token}")
# 只在有已安装源时出现
check('if (installedClouds.isNotEmpty()) {' in sheet_src, "全部自检 must be gated by installed sources")
# 串行：批量块里不得出现 async/launch 并发
block = sheet_src[sheet_src.index("val installedClouds"):sheet_src.index("全部自检\"", sheet_src.index("val installedClouds"))]
check("async(" not in block, "全部自检 must stay serial (no async)")
check("checkingAll = true" in block and "checkingAll = false" in block, "checkingAll state must reset")

# ---- 3. 文档与门禁 ----
check(doc_exists("CHANGELOG_v2.6_R113.md"), "missing CHANGELOG_v2.6_R113.md")
check((ROOT / "reports/ROUND343_R113_SELFCHECK_ALL_20261226.md").exists(), "missing ROUND343 report")

check_common(
    "R113", "v2_6_music_source_selfcheck_all_r113_2026_12_26", "v2_6_music_source_selfcheck_r112_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R113", "ANNOUNCEMENT_BODY_2026_12_26_R112",
    "R113 全部自检（批量取链 / 汇总一句话 / 逐源落日志）",
    "R112 音源自检（真实取链验证 / 固定样例曲 / 加密地址判定）",
    "R113 增强（全部自检 / 批量取链 / 一句汇总）",
    "R112 增强（音源自检 / 真取链验证 / 失败原因分类）",
    "CHANGELOG_v2.6_R113.md", "reports/ROUND343_R113_SELFCHECK_ALL_20261226.md",
    "qingfeng-toolbox-r113-selfcheck-all.md",
    ["全部自检", "汇总", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["全部自检", "summarize", "自有实现"],
    ["CHANGELOG_v2.6_R113.md", "ROUND343_R113_SELFCHECK_ALL_20261226.md", "全部自检", "summarize",
     "125 项", "未运行 Gradle"],
    ["R113", "全部自检", "summarize", "未运行 Gradle", "125 项"],
    ["ROUND343", "R113", "全部自检", "summarize", "未运行 Gradle", "125 项"],
)
print("PASS R113: 全部自检静态核对")
