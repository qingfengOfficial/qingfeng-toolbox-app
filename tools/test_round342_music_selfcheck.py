#!/usr/bin/env python3
"""R112 静态核对：音源自检（真实取链）+ 失败原因分类 + 卡片接线。"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    doc_exists,
    JAVA, MEDIA, ROOT, check, check_brand_free, check_common, brackets_balanced, read,
)

self_src = read(MEDIA / "MusicSourceSelfCheck.kt")
engine_src = read(MEDIA / "LxJsEngine.kt")
sheet_raw = read(MEDIA / "MusicEcosystemSheet.kt")
sheet_src = __import__("qf_static_common").strip_kotlin(sheet_raw)

check_brand_free([MEDIA / "MusicSourceSelfCheck.kt", MEDIA / "LxJsEngine.kt", MEDIA / "MusicEcosystemSheet.kt"])
for path in [
    MEDIA / "MusicSourceSelfCheck.kt",
    MEDIA / "LxJsEngine.kt",
    MEDIA / "MusicEcosystemSheet.kt",
    JAVA / "core/AppVersion.kt",
    JAVA / "ui/screens/OpenSourceScreen.kt",
]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

# ---- 1. 自检实现 ----
for token in [
    "data class SelfCheckOutcome(",
    "fun oneLine(): String",
    'const val KEYWORD: String = "晴天"',
    'const val QUALITY: String = "128k"',
    "suspend fun run(context: Context, source: LxJsSource",
    "suspend fun runAll(context: Context, sources: List<LxJsSource>)",
    "LxRuntime.engineFor(context, source)",
    "LxMusicResolver.search(meta.id, keyword, 5)",
    "LxMusicResolver.resolveUrl(engine, meta.id, item, quality, null)",
    'listOf("tx", "qq", "kw", "kuwo", "kg", "kugou", "wy", "netease", "mg", "migu")',
    "fun record(context: Context, outcome: SelfCheckOutcome)",
    "fun lastLine(context: Context, sourceId: String): String?",
]:
    check(token in self_src, f"MusicSourceSelfCheck missing: {token}")

# 失败原因必须齐全
for reason in [
    "encrypted_unsupported",
    "timeout",
    "empty",
    "invalid_result",
    "脚本未声明 musicUrl",
    "搜不到「",
]:
    check(reason in self_src, f"self-check reason missing: {reason}")

# 不得带 Cookie / 会员凭据 / 上传
# 自检不得自己拼请求头/带凭据/上传（Cookie 只在注释里作为"不注入"出现）
for banned in ["addHeader", "setRequestProperty", "CookieManager", "HttpURLConnection", "jsonObject.put(\"cookie\"", "上传"]:
    check(banned not in self_src, f"self-check must not touch {banned}")

# ---- 2. 引擎结局记录 ----
for token in [
    "private val lastOutcomes = ConcurrentHashMap<String, String>()",
    'lastOutcomes[sourceId + "|" + action] = outcome',
    "fun lastActionOutcome(sourceId: String, action: String = \"musicUrl\"): String?",
]:
    check(token in engine_src, f"LxJsEngine missing: {token}")

# ---- 3. 面板接线 ----
for token in [
    "var checkingCloudId by remember",
    "onSelfCheck = installed?.let { src ->",
    "MusicSourceSelfCheck.run(context, src)",
    "MusicSourceSelfCheck.record(context, outcome)",
    "selfCheckText = installed?.let { selfCheckLines[it.id] }",
]:
    check(token in sheet_src, f"MusicEcosystemSheet missing: {token}")
# R114 把按钮从右侧竖排改成卡片底部动作行，文案由动作表注册（字面量查原文，strip 会抹掉引号内容）
check('add("自检" to it)' in sheet_raw, "卡片动作行缺少自检按钮")

# 单源卡片回调里自己发起自检（R113 的批量入口在别处，不能用来判定顺序）
cb_start = sheet_src.index("onSelfCheck = installed?.let")
cb_slice = sheet_src[cb_start:cb_start + 900]
check("MusicSourceSelfCheck.run(context, src)" in cb_slice, "单源卡片回调里必须调用自检")
check("checkingCloudId = cloud.id" in cb_slice, "单源自检必须置 checkingCloudId")

# ---- 4. 文档与门禁 ----
check(doc_exists("CHANGELOG_v2.6_R112.md"), "missing CHANGELOG_v2.6_R112.md")
check((ROOT / "reports/ROUND342_R112_MUSIC_SELFCHECK_20261226.md").exists(), "missing ROUND342 report")

check_common(
    "R112", "v2_6_music_source_selfcheck_r112_2026_12_26", "v2_6_music_source_integrity_r111_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R112", "ANNOUNCEMENT_BODY_2026_12_26_R111",
    "R112 音源自检（真实取链验证 / 固定样例曲 / 加密地址判定）",
    "R111 音源清单独立仓库（qingfeng-music-sources / 脚本 sha256 / 加密源识别）",
    "R112 增强（音源自检 / 真取链验证 / 失败原因分类）",
    "R111 增强（音源清单独立仓库 / 脚本 sha256 校验 / 加密源识别）",
    "CHANGELOG_v2.6_R112.md", "reports/ROUND342_R112_MUSIC_SELFCHECK_20261226.md",
    "qingfeng-toolbox-r112-music-selfcheck.md",
    ["自检", "musicUrl", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["自检", "MusicSourceSelfCheck", "LxMusicResolver", "自有实现"],
    ["CHANGELOG_v2.6_R112.md", "ROUND342_R112_MUSIC_SELFCHECK_20261226.md", "MusicSourceSelfCheck.kt",
     "自检", "125 项", "未运行 Gradle"],
    ["R112", "MusicSourceSelfCheck.kt", "自检", "未运行 Gradle", "125 项"],
    ["ROUND342", "R112", "自检", "MusicSourceSelfCheck.kt", "未运行 Gradle", "125 项"],
)
print("PASS R112: 音源自检静态核对")
