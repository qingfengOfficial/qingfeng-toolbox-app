---
id: "decision-20261227-r122key"
type: "decision"
created: "2026-12-27T03:20:00"
updated: "2026-12-27T03:20:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R122", "缓存键", "LruCache", "正确性"]
weight: 0.75
---

# 缓存键：脚本文本 vs (id, length)

## Content
- 原设想 `(id,length) → sha`：作者原地改一两个字而长度不变时命中旧哈希 → 判「已一致」→ 正好吃掉 R120 要发现的变更 → 否掉。
- 采用以 content 为键：内容变键变；String 不可变、equals 同实例先比引用、hashCode 缓存在 String 对象里 → O(1)；键是原字符串引用不复制内容。
- `sha256Hex` 本身不缓存（通用函数，清单/下载文本只算一两次）；缓存放最窄的一层。

## Context
缓存是纯函数加速，但键若不精确就会把「应该发现的变化」吃掉。

## Backlinks
- [context-20261224-qfroot] → related
