---
id: "task-20261227-r122hashmemo"
type: "task"
created: "2026-12-27T03:20:00"
updated: "2026-12-27T03:20:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R122", "内容哈希", "记忆化", "LruCache"]
weight: 0.8
---

# R122 内容哈希记忆化

## Content
- `MusicCloudSources.kt`：`import android.util.LruCache`；`CONTENT_SHA_MEMO_ENTRIES = 16`；`contentShaMemo = LruCache<String,String>(16)`。
- `contentSha(installed)`：空内容 → null；`contentShaMemo.get(content)?.let { return it }`；未命中 `sha256Hex(content)` → `put` → 返回。
- 键用脚本文本本身，不用 `(id, length)`（等长改字会命中旧哈希，吃掉 R120 要发现的变更）。
- 调用方零改动（stateOf / contentVerified / 面板 take(8) / install 短路）。
- 测试 `tools/test_round352_content_hash_memo.py` 含行为复刻（命中不重算 / 等长不同内容必不同哈希 / 空内容不进缓存 / 容量 16 淘汰）。
- 顺带清掉 8 个历史噪声测试（test_round317–324）的过时正则。

## Context
R120 遗留的掉帧隐患：每次重组对每条已获取脚本最多算 3 次 SHA-256（74–127KB/条）。

## Backlinks
- [context-20261224-qfroot] → related
