---
id: "decision-20261227-r120hashfirst"
type: "decision"
created: "2026-12-27T01:20:00"
updated: "2026-12-27T01:20:00"
status: "active"
edges:
  - target: "task-20261227-r120contenthash"
    relation: "leads_to"
  - target: "task-20261226-r114cloudmanage"
    relation: "related"
tags: ["R120","哈希优先","防降级","单一出口"]
weight: 0.9
---

# 决定：内容哈希优先判定，版本号降级为「区分语义」，防降级仍最高优先

## Content

- 顺序：没装 → 算哈希 → 相同即已一致 → 不同则按版本三分支（清单更高 OUTDATED / 本机更高 LOCAL_NEWER / 同版本 CONTENT_CHANGED）→ 无哈希才退回版本号。
- **LOCAL_NEWER 必须压过 CONTENT_CHANGED**：否则「哈希不同 + 清单版本更低」会变成一条绕过 R114 防降级、把可用脚本静默换成旧内容的通道。
- 判定只有一个出口 `needsUpdate(state)`：批量计数、卡片按钮文案、状态色统一走它，避免两处口径漂移。
- 算不出哈希时不假装核对：`fileUri` 源与无 `sha256` 清单退回版本号，UI 明确写「只能比版本号」。
- `install()` 先比哈希一致即返回，省一次完整下载（「重新获取」是高频误点）。

## Context

备选：①继续只比版本号（永远发现不了原地改，否决）；②只比哈希、不看版本号（无法区分「有新版」与「被换内容」，且会让防降级失效）；③哈希 + 版本语义 + 防降级最高优先（选定）。

## Backlinks
