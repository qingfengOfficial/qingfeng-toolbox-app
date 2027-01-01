#!/usr/bin/env python3
"""R111 静态核对：音源清单独立仓库 + 脚本 sha256 校验 + 加密源识别。"""
from __future__ import annotations

import hashlib
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    doc_exists,
    JAVA, MEDIA, ROOT, check, check_brand_free, check_common, brackets_balanced, read,
)

cloud_src = read(MEDIA / "MusicCloudSources.kt")
engine_src = read(MEDIA / "LxJsEngine.kt")
sheet_src = read(MEDIA / "MusicEcosystemSheet.kt")

check_brand_free([MEDIA / "MusicCloudSources.kt", MEDIA / "LxJsEngine.kt", MEDIA / "MusicEcosystemSheet.kt"])
for path in [
    MEDIA / "MusicCloudSources.kt",
    MEDIA / "LxJsEngine.kt",
    MEDIA / "MusicEcosystemSheet.kt",
    JAVA / "core/AppVersion.kt",
]:
    check(brackets_balanced(read(path)), f"{path.name} brackets unbalanced")

# ---- 1. 清单仓库 ----
for token in [
    "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-music-sources/main/music-sources.json",
    "https://cdn.jsdelivr.net/gh/qingfengOfficial/qingfeng-music-sources@main/music-sources.json",
    "https://raw.githubusercontent.com/qingfengOfficial/qingfeng-kit/main/music-sources.json",
    "GithubAccel.orderedUrls(primary, force)",
]:
    check(token in cloud_src, f"MusicCloudSources missing: {token}")

# ---- 2. sha256 校验链 ----
for token in [
    "val sha256: String? = null",
    'sha256 = item.optString("sha256").trim().lowercase().ifBlank { null },',
    "fun sha256Hex(text: String): String",
    'MessageDigest.getInstance("SHA-256")',
    "内容校验失败（上游可能已改动）",
]:
    check(token in cloud_src, f"sha256 chain missing: {token}")
check(cloud_src.index("内容校验失败") < cloud_src.index("parseLxJs(text, url) == null"),
      "sha256 校验必须发生在格式解析之前")
check("校验 " in sheet_src and "未声明校验值" in sheet_src, "cloud card must show checksum state")

# ---- 3. 加密源识别 ----
for token in [
    "typeof value === 'object'",
    "value.qmc2_ekey",
    "encrypted: enc",
    "private fun normalizeUrlResult(raw: String?): String?",
    "private fun isEncryptedUrlResult(raw: String?): Boolean",
    '"encrypted_unsupported"',
    '"musicUrl", "pic" -> normalizeUrlResult(resultValue)',
]:
    check(token in engine_src, f"LxJsEngine missing: {token}")
check("obj.optBoolean(\"encrypted\", false)) return null" in engine_src,
      "encrypted result must be rejected, not returned as playable url")

# ---- 4. 清单内容与哈希 ----
catalog_path = ROOT / "deploy/music-sources.json"
catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
check(len(catalog["sources"]) == 3, "catalog should carry 3 sources")
for item in catalog["sources"]:
    digest = item.get("sha256", "")
    check(len(digest) == 64 and digest == digest.lower() and all(c in "0123456789abcdef" for c in digest),
          f"{item['id']} sha256 must be 64-char lowercase hex")
    check(digest in cloud_src, f"FALLBACK missing sha256 for {item['id']}")

# 缓存脚本（若本地留了样本）与实际清单哈希对齐
sample_dir = Path("/home/user/.cache/qf-r111")
if sample_dir.exists():
    pairs = {
        "stellarwave.js": "lx_cloud_stellarwave",
        "molan240.js": "lx_cloud_molan",
        "molan230.js": "lx_cloud_molan_old",
    }
    by_id = {s["id"]: s for s in catalog["sources"]}
    for name, sid in pairs.items():
        f = sample_dir / name
        if f.exists():
            actual = hashlib.sha256(f.read_bytes()).hexdigest()
            check(actual == by_id[sid]["sha256"], f"{sid} sha256 mismatch with sample bytes")
            text_hash = hashlib.sha256(f.read_text(encoding="utf-8").encode("utf-8")).hexdigest()
            check(text_hash == actual, f"{sid} utf-8 round trip hash must match bytes")

# ---- 5. 文档与门禁 ----
check(doc_exists("CHANGELOG_v2.6_R111.md"), "missing CHANGELOG_v2.6_R111.md")
check((ROOT / "reports/ROUND341_R111_SOURCE_INTEGRITY_20261226.md").exists(), "missing ROUND341 report")

check_common(
    "R111", "v2_6_music_source_integrity_r111_2026_12_26", "v2_6_github_accel_local_update_r110_2026_12_26",
    "ANNOUNCEMENT_BODY_2026_12_26_R111", "ANNOUNCEMENT_BODY_2026_12_26_R110",
    "R111 音源清单独立仓库（qingfeng-music-sources / 脚本 sha256 / 加密源识别）",
    "R110 GitHub 加速下载独立功能（探活最快线路 / 本地更新包优先）",
    "R111 增强（音源清单独立仓库 / 脚本 sha256 校验 / 加密源识别）",
    "R110 增强（GitHub 加速下载独立成功能 / 探活最快线路 / 本地更新包优先）",
    "CHANGELOG_v2.6_R111.md", "reports/ROUND341_R111_SOURCE_INTEGRITY_20261226.md",
    "qingfeng-toolbox-r111-source-integrity.md",
    ["sha256", "qingfeng-music-sources", "encrypted_unsupported", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["sha256", "qingfeng-music-sources", "normalizeUrlResult", "encrypted_unsupported", "自有实现"],
    ["CHANGELOG_v2.6_R111.md", "ROUND341_R111_SOURCE_INTEGRITY_20261226.md", "sha256",
     "qingfeng-music-sources", "encrypted_unsupported", "125 项", "未运行 Gradle"],
    ["R111", "sha256", "qingfeng-music-sources", "encrypted_unsupported", "未运行 Gradle", "125 项"],
    ["ROUND341", "R111", "sha256", "encrypted_unsupported", "未运行 Gradle", "125 项"],
)
print("PASS R111: 清单仓库 + sha256 校验 + 加密源识别静态核对")
