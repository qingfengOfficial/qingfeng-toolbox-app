#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R120 静态核对：音源更新按内容哈希判定（版本号只做语义区分）。"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    MEDIA, JAVA, read, check, check_common,
)

cloud = read(MEDIA / "MusicCloudSources.kt")
sheet = read(MEDIA / "MusicEcosystemSheet.kt")

# ---- 1. 新状态与统一判定 ----
check("CONTENT_CHANGED" in cloud, "缺 CONTENT_CHANGED 状态")
check("fun needsUpdate(state: MusicCloudState): Boolean" in cloud, "缺 needsUpdate()")
check("state == MusicCloudState.OUTDATED || state == MusicCloudState.CONTENT_CHANGED" in cloud,
      "needsUpdate 未覆盖两态")

# ---- 2. stateOf：哈希必须在版本号之前判定 ----
body_at = cloud.index("fun stateOf(")
body = cloud[body_at:body_at + 1800]
check("val cloudSha = cloud.sha256" in body, "stateOf 未取清单 sha256")
check("val localSha = contentSha(installed)" in body, "stateOf 未算本机内容哈希")
sha_cmp = body.index("if (localSha == cloudSha)")
ver_cmp = body.index("compareVersion(installed.version, cloud.version)")
check(sha_cmp < ver_cmp, f"哈希比较必须在版本号比较之前（sha={sha_cmp} ver={ver_cmp}）")
# 哈希不同才有 CONTENT_CHANGED / OUTDATED 的分叉，且 CONTENT_CHANGED 只在「版本不更低」时出现
hash_branch = body[sha_cmp:sha_cmp + 600]
check("MusicCloudState.OUTDATED" in hash_branch and "MusicCloudState.CONTENT_CHANGED" in hash_branch,
      "哈希不同时未按版本号区分 OUTDATED / CONTENT_CHANGED")
check(hash_branch.index("MusicCloudState.OUTDATED") < hash_branch.index("MusicCloudState.CONTENT_CHANGED"),
      "分支顺序应为「版本更高→OUTDATED，否则→CONTENT_CHANGED」")
# 无哈希时必须仍能退回版本号比较（不能在 cloudSha 为空时直接判 INSTALLED）
check("if (cloudSha != null && localSha != null)" in body, "缺「清单有哈希才做内容核对」的门")
tail = body[body.index("return when {"):]
check("MusicCloudState.INSTALLED" in tail, "无哈希时的版本号兜底分支缺失")

# ---- 3. 本机哈希来源 ----
check("fun contentSha(installed: LxJsSource): String?" in cloud, "缺 contentSha()")
# R122 起 contentSha 先过 LruCache 记忆化再算；断言改为「取 content → 空内容判空 → 未命中才 sha256Hex」
sha_at = cloud.index("fun contentSha(installed: LxJsSource): String?")
sha_body = cloud[sha_at:sha_at + 700]
check("val content = installed.content" in sha_body and "if (content.isBlank()) return null" in sha_body,
      "contentSha 未从 content 取文本 / 未处理空内容")
check("contentShaMemo.get(content)?.let { return it }" in sha_body and "sha256Hex(content)" in sha_body,
      "contentSha 未先查记忆化缓存或未计算 sha256")
check(sha_body.index("contentShaMemo.get(content)") < sha_body.index("sha256Hex(content)"),
      "contentSha 应先查缓存再计算")
check("fun contentVerified(installed: LxJsSource?, cloud: MusicCloudSource): Boolean" in cloud,
      "缺 contentVerified()")

# ---- 4. install 短路：内容一致不下载 ----
inst_at = cloud.index("suspend fun install(")
inst = cloud[inst_at:inst_at + 1200]
check("if (cloudSha != null && localSha != null && cloudSha == localSha) return Result.success(installed)" in inst,
      "install 未在内容一致时短路")
check(inst.index("return Result.success(installed)") < inst.index("return download(context, cloud)"),
      "短路必须在 download 之前")
check("compareVersion(installed.version, cloud.version) > 0" in inst, "防降级逻辑被破坏")

# ---- 5. 面板口径统一 ----
check("needsUpdate(MusicCloudSources.stateOf(lxSources, it))" in sheet, "「更新全部」未走 needsUpdate")
check('MusicCloudState.CONTENT_CHANGED -> "按内容更新"' in sheet, "缺「按内容更新」按钮文案")
check("contentSha(it)?.take(8)" in sheet, "statusText 未传本机摘要")
check("版本号没变，但内容已不同" in cloud, "CONTENT_CHANGED 文案缺失")
check("未声明校验值（只能比版本号）" in sheet, "无哈希时的说明缺失")
check("更新判定：内容哈希优先" in sheet, "面板未说明判定口径")

# ---- 6. 判定表复刻（与 Kotlin 分支一一对应） ----
INSTALLED, OUTDATED, LOCAL_NEWER, CONTENT_CHANGED, NOT_INSTALLED = range(5)


def state_of(local_sha, cloud_sha, cmp):
    """cmp: 本机版本与清单版本比较结果（<0 清单更高）。"""
    if local_sha is None and cloud_sha is None and cmp is None:
        return NOT_INSTALLED
    if cloud_sha is not None and local_sha is not None:
        if local_sha == cloud_sha:
            return INSTALLED
        # 与 Kotlin 一致：本机版本更高时防降级优先，不能退化成「按内容覆盖」
        if cmp < 0:
            return OUTDATED
        if cmp > 0:
            return LOCAL_NEWER
        return CONTENT_CHANGED
    if cmp < 0:
        return OUTDATED
    if cmp > 0:
        return LOCAL_NEWER
    return INSTALLED


check(state_of("A", "A", 0) == INSTALLED, "内容一致应判已一致")
check(state_of("A", "A", 1) == INSTALLED, "内容一致时不该因本机版本高判降级")
check(state_of("A", "B", -1) == OUTDATED, "哈希不同且清单版本更高应判有新版")
check(state_of("A", "B", 0) == CONTENT_CHANGED, "同版本哈希不同应判内容已变")
check(state_of("A", "B", 1) == LOCAL_NEWER, "哈希不同但本机版本更高应保持防降级")
check(state_of(None, "B", 0) == INSTALLED, "算不出本机哈希时应退回版本号比较")

# ---- 7. 通用口径 ----
ann = read(JAVA / "core" / "AppVersion.kt")
check(ann.index("v2_6_music_source_content_hash_r120_2026_12_27") <
      ann.index("v2_6_music_pick_relearn_r119_2026_12_26"), "R120 公告未排在 R119 之上")
oss = read(JAVA / "ui" / "screens" / "OpenSourceScreen.kt")
check("R120 音源更新按内容哈希判定" in oss, "OpenSource 缺 R120 分组")
check(oss.index("R120 音源更新按内容哈希判定") < oss.index("R119 失效后一键重学"), "R120 分组未在 R119 之上")

check_common(
    "R120",
    "v2_6_music_source_content_hash_r120_2026_12_27",
    "v2_6_music_pick_relearn_r119_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_27_R120",
    "ANNOUNCEMENT_BODY_2026_12_26_R119",
    "R120 音源更新按内容哈希判定",
    "R119 失效后一键重学（单平台、面板触发）",
    "R120 增强（音源更新按内容哈希判定",
    "R119 增强（失效后一键重学",
    "CHANGELOG_v2.6_R120.md",
    "reports/ROUND350_R120_CONTENT_HASH_20261227.md",
    "qingfeng-toolbox-r120-content-hash.md",
    ["内容哈希", "同版本", "版本号", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["CONTENT_CHANGED", "needsUpdate", "contentSha", "自有实现", "降级"],
    ["CHANGELOG_v2.6_R120.md", "ROUND350_R120_CONTENT_HASH_20261227.md",
     "CONTENT_CHANGED", "内容哈希", "125 项", "未运行 Gradle"],
    ["R120", "内容哈希", "CONTENT_CHANGED", "版本号", "125 项", "未运行 Gradle"],
    ["ROUND350", "R120", "内容哈希", "判定表", "未运行 Gradle", "125 项"],
)
print("PASS R120: 音源更新按内容哈希判定静态核对")
