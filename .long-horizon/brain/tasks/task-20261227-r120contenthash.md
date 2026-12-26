---
id: "task-20261227-r120contenthash"
type: "task"
created: "2026-12-27T01:25:00"
updated: "2026-12-27T01:25:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
  - target: "task-20261226-r114cloudmanage"
    relation: "caused_by"
  - target: "decision-20261227-r120hashfirst"
    relation: "implements"
  - target: "lesson-20261227-r120keepdowngrade"
    relation: "learned_from"
  - target: "milestone-20261227-r120contenthash"
    relation: "leads_to"
tags: ["R120","云端音源","内容哈希","版本号","未编译"]
weight: 0.9
---

# R120 音源更新按内容哈希判定（不再只看版本号）

## Content

- `MusicCloudState` 新增 `CONTENT_CHANGED`（同版本号内容被换）；顶层 `needsUpdate(state)` = OUTDATED 或 CONTENT_CHANGED。
- `stateOf` **哈希优先**：清单带 `sha256` 且本机能算出 `content` 哈希 → 先比哈希，相同即 INSTALLED；不同再三分支（清单更高 OUTDATED / 本机更高 LOCAL_NEWER 防降级优先 / 同版本 CONTENT_CHANGED）。清单无哈希或 fileUri 无文本缓存 → 退回版本号比较。
- 新增 `contentSha(installed)`、`contentVerified(installed, cloud)`；`statusLabel` 增可选 `localSha8`，CONTENT_CHANGED 文案「版本号没变，但内容已不同（本机 3f2a1b9c）」。
- `install()` 下载前比对哈希，一致直接返回（「重新获取」不再白下一次）。
- 面板：「更新全部」改走 `needsUpdate`；主按钮加「按内容更新」；状态色 CONTENT_CHANGED 用 tertiary；meta 注明「未声明校验值（只能比版本号）」；顶部一行说明判定口径。
- 测试 `tools/test_round350_content_hash.py` PASS（含六种组合判定表复刻）；R109–R119 全 PASS（R109/R114 三条历史断言按新语义重写：多行枚举、statusLabel 新参、调用点多传摘要）。
- 边界：每卡片重组都算哈希（3 条可接受，十几条可能掉帧）；fileUri 源与无哈希清单只能比版本号；未编译未真机。

## Context

版本号是作者手写的字符串：原地改脚本不升版本号、脚本头与清单不一致、多渠道分发同版本不同内容——按版本号比较会让用户永远停在旧内容。

## Backlinks
