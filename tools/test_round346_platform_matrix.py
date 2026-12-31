#!/usr/bin/env python3
"""R116 静态核对：平台矩阵自检（每源 × 每平台真跑一次 + 按平台汇总）。

矩阵的字符串逻辑用 Python 复刻验证过（见报告第 2 节），本文件只做结构与口径断言。
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    JAVA, MEDIA, check, check_brand_free, check_common, brackets_balanced, read,
)

SELF_PATH = MEDIA / "MusicSourceSelfCheck.kt"
SHEET_PATH = MEDIA / "MusicEcosystemSheet.kt"
self_raw = read(SELF_PATH)   # 含字符串字面量，strip_kotlin 会抹掉内容，查原文
sheet_raw = read(SHEET_PATH)

check_brand_free([SELF_PATH, SHEET_PATH])
for path in [SELF_PATH, SHEET_PATH, JAVA / "core/AppVersion.kt"]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

# ---- 1. 矩阵核心接口 ----
for token in [
    'val PLATFORM_LABELS: List<String> = listOf("QQ", "酷我", "酷狗", "网易云", "咪咕")',
    'private fun aliasesOf(platformLabel: String): List<String>',
    'suspend fun runMatrix(',
    'onProgress: (String) -> Unit = {}',
    'private suspend fun probePlatform(',
    'fun summarizeByPlatform(outcomes: List<SelfCheckOutcome>): List<String>',
    'fun summarizeMatrix(outcomes: List<SelfCheckOutcome>, sources: Int): String',
]:
    check(token in self_raw, f"MusicSourceSelfCheck missing: {token}")

# 别名表必须覆盖 LX 协议里的两套写法，否则 QQ 会被拆成两列
for alias_pair in [('"QQ" -> listOf("tx", "qq")', 'QQ 别名'),
                   ('"酷我" -> listOf("kw", "kuwo")', '酷我别名'),
                   ('"酷狗" -> listOf("kg", "kugou")', '酷狗别名'),
                   ('"网易云" -> listOf("wy", "netease")', '网易云别名'),
                   ('"咪咕" -> listOf("mg", "migu")', '咪咕别名')]:
    check(alias_pair[0] in self_raw, f"缺少{alias_pair[1]}映射")

# 矩阵必须遍历「源 × 平台」，不是「源」
matrix_at = self_raw.index("suspend fun runMatrix(")
matrix_body = self_raw[matrix_at:matrix_at + 1400]
check("for (source in sources)" in matrix_body, "矩阵必须逐源遍历")
# R119 起矩阵改为遍历 platforms 参数（默认 PLATFORM_LABELS），语义仍是「逐平台遍历」
check("for (platformLabel in platforms)" in matrix_body, "矩阵必须逐平台遍历")
check("platforms: List<String> = PLATFORM_LABELS" in matrix_body, "platforms 默认值必须是全部平台")
check("sources.size * platforms.size" in matrix_body, "进度总数应为 源数 × 平台数")
# 引擎只建一次、整源跳过：失败不能变成 5 次重复失败
check("engine?.lastSources ?: emptyList()" in matrix_body, "引擎失败应整源跳过，不该逐格重建")
# 串行：矩阵内不得出现并发原语
for banned in ["async", "launch {", "coroutineScope"]:
    check(banned not in matrix_body, f"矩阵必须串行，不应出现：{banned}")

# ---- 2. 分母口径：未声明不等于失败 ----
sum_at = self_raw.index("fun summarizeByPlatform(")
sum_body = self_raw[sum_at:sum_at + 1600]
check('val declared = rows.filterNot { it.headline.contains("脚本未声明") }' in sum_body,
      "分母必须剔除「脚本未声明」的行")
check("val ok = declared.filter { it.ok }" in sum_body, "通过数只能从已声明的行里数")
check('append("；未声明：")' in sum_body, "未声明的源必须单独记在括号外")
check("shortReason(row)" in sum_body, "失败原因必须压缩到一行能放下")

# 失败分类与「全部自检」同一套：两处口径不能漂移
for reason in ["encrypted_unsupported", "timeout", "empty", "invalid_result"]:
    check(self_raw.count('"' + reason + '"') >= 2, f"失败分类 {reason} 必须在 run 与 probePlatform 中都出现")

# ---- 3. 面板接线 ----
for token in [
    "var matrixRunning by remember",
    "var matrixProgress by remember",
    "var matrixLines by remember",
    "var matrixOpen by remember",
    "MusicSourceSelfCheck.runMatrix(context, targets)",
    "matrixProgress = line",
    "MusicSourceSelfCheck.summarizeByPlatform(outcomes)",
    "MusicSourceSelfCheck.summarizeMatrix(outcomes, targets.size)",
    "Text(if (matrixRunning) \"矩阵中…\" else \"平台矩阵\")",
    "Text(\"收起矩阵\")",
]:
    check(token in sheet_raw, f"MusicEcosystemSheet missing: {token}")

# 四个动作互斥：矩阵运行中其它按钮必须禁用
check("enabled = !matrixRunning && !checkingAll && checkingCloudId == null" in sheet_raw,
      "矩阵运行时应禁用其它自检/更新动作")
check("enabled = !updatingAll && !cloudLoading && installingCloudId == null" in sheet_raw,
      "更新全部按钮保持原禁用条件")

check_common(
    "R116",
    "v2_6_music_platform_matrix_r116_2026_12_26",
    "v2_6_music_catalog_signature_r115_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R116",
    "ANNOUNCEMENT_BODY_2026_12_26_R115",
    "R116 平台矩阵自检",
    "R115 清单分离签名",
    "R116 增强（平台矩阵自检",
    "R115 增强（音源清单签名",
    "CHANGELOG_v2.6_R116.md",
    "reports/ROUND346_R116_PLATFORM_MATRIX_20261226.md",
    "qingfeng-toolbox-r116-platform-matrix.md",
    ["平台矩阵", "未声明", "源数 × 5", "串行", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["lx.send", "musicUrl", "自有实现", "分母"],
    ["CHANGELOG_v2.6_R116.md", "ROUND346_R116_PLATFORM_MATRIX_20261226.md", "平台矩阵",
     "QQ", "125 项", "未运行 Gradle"],
    ["R116", "平台矩阵", "未声明", "QQ", "未运行 Gradle", "125 项"],
    ["ROUND346", "R116", "平台矩阵", "分母", "未运行 Gradle", "125 项"],
)
print("PASS R116: 平台矩阵自检静态核对")
