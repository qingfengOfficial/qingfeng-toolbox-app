#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R122 静态核对：内容哈希记忆化（LruCache 按脚本文本为键，不用 (id, length)）。"""
import hashlib
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from qf_static_common import (  # noqa: E402
    MEDIA, JAVA, read, check, check_common,
)

cloud = read(MEDIA / "MusicCloudSources.kt")
sheet = read(MEDIA / "MusicEcosystemSheet.kt")

# ---- 1. 记忆化结构 ----
check("import android.util.LruCache" in cloud, "缺 android.util.LruCache 导入")
check("private const val CONTENT_SHA_MEMO_ENTRIES = 16" in cloud, "缺记忆化容量常量（16 条）")
check("private val contentShaMemo = LruCache<String, String>(CONTENT_SHA_MEMO_ENTRIES)" in cloud,
      "缺 contentShaMemo（LruCache 实例）")

sha_at = cloud.index("fun contentSha(installed: LxJsSource): String?")
body = cloud[sha_at:sha_at + 900]
check("val content = installed.content" in body, "contentSha 未取 installed.content")
check("if (content.isBlank()) return null" in body, "空内容未直接返回 null（fileUri 模式）")
check("contentShaMemo.get(content)?.let { return it }" in body, "未在命中时直接返回缓存值")
check("contentShaMemo.put(content, sha)" in body, "未把算出的哈希写入缓存")
check(body.index("contentShaMemo.get(content)") < body.index("sha256Hex(content)"), "先查缓存后才能算")
check(body.index("sha256Hex(content)") < body.index("contentShaMemo.put(content, sha)"), "写完缓存后才能 return")

# ---- 2. 键必须是「内容」而不是 (id, length) ----
# 作者原地改一两个字而长度不变时，(id, length) 键会命中旧哈希，正好吃掉 R120 要发现的那类变更
check("contentShaMemo.get(content)" in body and "contentShaMemo.put(content, sha)" in body,
      "缓存键不是脚本文本本身")
for bad in ["contentShaMemo.get(installed.id", "contentShaMemo.get(\"", ".length)"]:
    check(bad not in body, f"缓存键疑似用了 id/length 等弱键: {bad}")
check("contentShaMemo.remove" not in cloud and "contentShaMemo.evictAll" not in cloud,
      "记忆化不应暴露手工失效入口（键是内容，内容变则键变）")

# ---- 3. 其它调用点没被改坏 ----
check("val localSha = contentSha(installed)" in cloud, "stateOf 未走 contentSha（应一并受益于缓存）")
check("contentSha(installed) != null" in cloud, "contentVerified 未走 contentSha")
check("MusicCloudSources.contentSha(it)?.take(8)" in sheet, "面板摘要调用点被改动")
# sha256Hex 本身不做缓存：清单/下载文本只算一次，缓存它们只会白占内存、还可能记错
sha_fn = cloud[cloud.index("fun sha256Hex(text: String): String"):]
sha_fn = sha_fn[:sha_fn.index("}") + 1]
check("Memo" not in sha_fn and "cache" not in sha_fn.lower(), "sha256Hex 不应做缓存（缓存只在 contentSha 层）")

# ---- 4. 行为复刻：按内容键的记忆化（真跑） ----
CAP = 16


def content_sha_memoized(content, memo, stats):
    """与 Kotlin contentSha 等价：空内容返回 None；命中返回；否则算 sha256 并写入（LRU 淘汰最旧）。"""
    if not content.strip():
        return None
    if content in memo:
        # LRU：命中后移到最新（Python dict 保序，pop 再插）
        stats["hits"] += 1
        memo[content] = memo.pop(content)
        return memo[content]
    stats["miss"] += 1
    sha = hashlib.sha256(content.encode("utf-8")).hexdigest()
    memo[content] = sha
    if len(memo) > CAP:
        memo.pop(next(iter(memo)))
    return sha


stats = {"hits": 0, "miss": 0}
memo = {}
a = "console.log('a')" * 100
b = "console.log('b')" * 100          # 与 a 等长、内容不同
check(len(a) == len(b) and a != b, "构造的等长不同内容样本无效")

s1 = content_sha_memoized(a, memo, stats)
s2 = content_sha_memoized(a, memo, stats)
check(s1 == s2 and stats == {"hits": 1, "miss": 1}, f"同内容第二次应命中缓存: {stats}")
s3 = content_sha_memoized(b, memo, stats)
check(s3 != s1, "等长不同内容必须得到不同哈希（(id,length) 键会在这里出错）")
check(stats == {"hits": 1, "miss": 2}, f"不同内容应重新计算: {stats}")
check(content_sha_memoized("   ", memo, stats) is None, "空内容应返回 None")
check(stats == {"hits": 1, "miss": 2}, "空内容不应进缓存/不应计数")

# 容量淘汰：塞满 16 条（还不淘汰），再插第 17 条才把最旧那条挤掉（与 LruCache 的 size > maxSize 时机一致）
memo.clear()
stats = {"hits": 0, "miss": 0}
for i in range(CAP):
    content_sha_memoized(f"content-{i}", memo, stats)
check(len(memo) == CAP and stats["miss"] == CAP, f"塞满 {CAP} 条时不应淘汰: {stats} {len(memo)}")
content_sha_memoized(f"content-{CAP}", memo, stats)      # 第 17 条 → content-0 被挤掉
check(len(memo) == CAP and stats["miss"] == CAP + 1, f"插入第 {CAP + 1} 条应淘汰最旧: {stats}")
content_sha_memoized("content-1", memo, stats)          # 仍在 → 命中
check(stats["hits"] == 1, f"未被淘汰的条目应命中: {stats}")
content_sha_memoized("content-0", memo, stats)          # 已被挤掉 → 重新算
check(stats["miss"] == CAP + 2, f"被挤掉的最旧条目应重算: {stats}")
check(len(memo) == CAP, f"缓存条数应不超过 {CAP}: {len(memo)}")

# ---- 5. 通用口径 ----
ann = read(JAVA / "core" / "AppVersion.kt")
check(ann.index("v2_6_music_content_hash_memo_r122_2026_12_27") <
      ann.index("v2_6_music_cloud_list_pick_r121_2026_12_27"), "R122 公告未排在 R121 之上")
oss = read(JAVA / "ui" / "screens" / "OpenSourceScreen.kt")
check(oss.index("R122 内容哈希记忆化") < oss.index("R121 云端音源列表按日期列出、由用户勾选"),
      "R122 分组未在 R121 之上")

check_common(
    "R122",
    "v2_6_music_content_hash_memo_r122_2026_12_27",
    "v2_6_music_cloud_list_pick_r121_2026_12_27",
    "ANNOUNCEMENT_BODY_2026_12_27_R122",
    "ANNOUNCEMENT_BODY_2026_12_27_R121",
    "R122 内容哈希记忆化（LruCache 按脚本文本为键）",
    "R121 云端音源列表按日期列出、由用户勾选",
    "R122 增强（内容哈希记忆化",
    "R121 增强（云端音源列表按日期列出",
    "CHANGELOG_v2.6_R122.md",
    "reports/ROUND352_R122_CONTENT_HASH_MEMO_20261227.md",
    "qingfeng-toolbox-r122-content-hash-memo.md",
    ["LruCache", "记忆化", "16 条", "125 项", "2.6 / versionCode 26", "未运行 Gradle"],
    ["contentShaMemo", "CONTENT_SHA_MEMO_ENTRIES", "脚本文本", "contentSha"],
    ["CHANGELOG_v2.6_R122.md", "ROUND352_R122_CONTENT_HASH_MEMO_20261227.md",
     "LruCache", "记忆化", "125 项", "未运行 Gradle"],
    ["R122", "LruCache", "记忆化", "等长", "125 项", "未运行 Gradle"],
    ["ROUND352", "R122", "LruCache", "记忆化", "未运行 Gradle", "125 项"],
)
print("PASS R122: 内容哈希记忆化静态核对")