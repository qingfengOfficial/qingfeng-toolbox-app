#!/usr/bin/env python3
"""R114 静态核对：音源管理闭环（强制刷新 / 线路可观测 / 防降级 / 回滚 / 删除 / 批量更新）。"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    JAVA, MEDIA, check, check_brand_free, check_common, brackets_balanced, read,
)

CLOUD_PATH = MEDIA / "MusicCloudSources.kt"
SHEET_PATH = MEDIA / "MusicEcosystemSheet.kt"
# URL 里含 `://`，strip_kotlin 会把 `//` 之后当注释删掉，所以查地址要用原文
cloud_raw = read(CLOUD_PATH)
sheet_raw = read(SHEET_PATH)
cloud_src = __import__("qf_static_common").strip_kotlin(cloud_raw)
sheet_src = __import__("qf_static_common").strip_kotlin(sheet_raw)

check_brand_free([CLOUD_PATH, SHEET_PATH])
for path in [CLOUD_PATH, SHEET_PATH, JAVA / "core/AppVersion.kt"]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

# ---- 1. 清单读取可观测 + 强制刷新 ----
for token in [
    "val origin: String = \"\"",
    "val updated: String = \"\"",
    "val fetchedAt: Long = 0L",
    "val forced: Boolean = false",
    "suspend fun loadCatalog(context: Context): MusicCloudCatalog",
    "suspend fun refreshCatalog(context: Context): MusicCloudCatalog",
    "private suspend fun readCatalog(context: Context, force: Boolean): MusicCloudCatalog",
    "GithubAccel.invalidate(primary)",
    "GithubAccel.orderedUrls(primary, force)",
    "purgeOk = purgeJsdelivr()",
    "private suspend fun purgeJsdelivr(): Boolean",
    "private fun withCacheBuster(url: String): String",
    "fun originLabel(url: String): String",
    "fun catalogLine(catalog: MusicCloudCatalog): String",
    "fun parseCatalogDocument(text: String): Pair<List<MusicCloudSource>, String>",
]:
    check(token in cloud_src, f"MusicCloudSources missing: {token}")

# jsDelivr 是唯一可主动清缓存的线路：强制刷新要先 purge 再把它提到前面
check("purge.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources" in cloud_raw,
      "常见清缓存入口缺失：PURGE_URL 必须指向本清单")
check("if (force) addAll(jsdelivrFirst)" in cloud_src, "强制刷新必须把 jsDelivr 提到最前")
check("raw.githubusercontent.com" in cloud_raw and "nocache=" in cloud_raw,
      "raw 线路需要带 nocache 时间戳")
# GitHub API 在真机上不可用（Accept 头 415 + 未认证限额按 IP 计），不得回退到它
check("api.github.com" not in cloud_raw, "不要再依赖 GitHub Contents API（415 / 60 次每小时按 IP 计）")

# 字面量内容（strip_kotlin 会抹掉字符串内容，必须查原文）
for token, where in [
    ("已阻止降级", cloud_raw),
    ("确需旧版请用「回滚到兜底」", cloud_raw),
    ("不会改动云端清单", sheet_raw),
    ("已请求 jsDelivr 清缓存", cloud_raw),
    ("清单内容与上次完全一致", cloud_raw),
    ("更新全部 ", sheet_raw),
    ('add("回滚到兜底" to it)', sheet_raw),
    ('add("删除" to it)', sheet_raw),
    ('NOT_INSTALLED -> "获取"', sheet_raw),
    ('OUTDATED -> "更新到 v"', sheet_raw),
    ('INSTALLED -> "重新获取"', sheet_raw),
]:
    check(token in where, f"缺少字面量: {token}")

# ---- 2. 防降级 / 回滚 / 删除 ----
for token in [
    # R120 起枚举多行声明（新增 CONTENT_CHANGED），逐个状态校验
    "enum class MusicCloudState {",
    "    LOCAL_NEWER,",
    "cmp > 0 -> MusicCloudState.LOCAL_NEWER",
    # 中文/地址等「字面量」内容在 strip_kotlin 后会被抹掉，统一用 raw 校验

    "fun fallbackOf(sourceId: String): MusicCloudSource?",
    "suspend fun rollbackToFallback(context: Context, cloud: MusicCloudSource): Result<LxJsSource>",
    "fun removeInstalled(context: Context, cloud: MusicCloudSource): Boolean",
    "private suspend fun download(context: Context, cloud: MusicCloudSource): Result<LxJsSource>",
]:
    check(token in cloud_src, f"MusicCloudSources missing: {token}")

# 回滚必须落到「代码内置的兜底条目」，而不是拿云端清单里的同一条重下（那等于没回滚）
rollback_start = cloud_src.index("suspend fun rollbackToFallback")
rollback_slice = cloud_src[rollback_start:rollback_start + 800]
check("FALLBACK.firstOrNull { it.id == cloud.id }" in rollback_slice, "回滚必须取内置兜底条目")
check("return download(context, builtin)" in rollback_slice, "回滚必须走下载（仍做 sha256 校验）")

# ---- 3. 面板：刷新 / 批量更新 / 卡片动作 / 删除确认 ----
for token in [
    "var cloudCatalog by remember { mutableStateOf<MusicCloudCatalog?>(null) }",
    "MusicCloudSources.refreshCatalog(context)",
    "MusicCloudSources.catalogLine(catalog)",
    "var updatingAll by remember",
    "var cloudDeleteTarget by remember { mutableStateOf<MusicCloudSource?>(null) }",
    "val outdatedClouds = cloudSources.filter",
    "val targets = outdatedClouds",
    "val outdatedClouds = cloudSources.filter",
    "MusicCloudSources.removeInstalled(context, target)",
    "MusicCloudSources.rollbackToFallback(context, cloud)",
    "MusicCloudState.LOCAL_NEWER -> null",
    "primaryLabel = primaryLabel",
    "onPrimary = primaryLabel?.let",
    "onRollback = if (installed != null && MusicCloudSources.fallbackOf(cloud.id) != null)",
    "onDelete = installed?.let",
]:
    check(token in sheet_src, f"MusicEcosystemSheet missing: {token}")

# LOCAL_NEWER 不给一键覆盖（结构性判定留在 stripped 文本里）
check("MusicCloudState.LOCAL_NEWER -> null" in sheet_src, "LOCAL_NEWER 必须没有主按钮")

# 批量更新必须串行：并发会互相抢上游限流，失败原因也会串味
upd_start = sheet_src.index("val targets = outdatedClouds")
upd_slice = sheet_src[upd_start:upd_start + 1200]
check("async" not in upd_slice, "更新全部必须串行，不能用 async")

check_common(
    "R114",
    "v2_6_music_cloud_manage_r114_2026_12_26",
    "v2_6_music_source_selfcheck_all_r113_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R114",
    "ANNOUNCEMENT_BODY_2026_12_26_R113",
    "R114 清单强制刷新与音源管理闭环",
    "R113 全部自检",
    "R114 增强（音源管理闭环",
    "R113 增强（全部自检",
    "CHANGELOG_v2.6_R114.md",
    "reports/ROUND344_R114_CLOUD_MANAGE_20261226.md",
    "qingfeng-toolbox-r114-cloud-manage.md",
    ["强制刷新", "jsDelivr", "已阻止降级", "回滚到兜底", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["jsDelivr", "purge", "自有实现", "415"],
    ["CHANGELOG_v2.6_R114.md", "ROUND344_R114_CLOUD_MANAGE_20261226.md", "强制刷新", "已阻止降级",
     "125 项", "未运行 Gradle"],
    ["R114", "强制刷新", "purge", "已阻止降级", "未运行 Gradle", "125 项"],
    ["ROUND344", "R114", "强制刷新", "jsDelivr", "未运行 Gradle", "125 项"],
)
print("PASS R114: 音源管理闭环静态核对")
