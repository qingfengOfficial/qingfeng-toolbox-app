---
id: "decision-20261226-r117schedulerlayer"
type: "decision"
created: "2026-12-26T23:00:00"
updated: "2026-12-26T23:00:00"
status: "active"
edges:
  - target: "task-20261226-r117pick"
    relation: "leads_to"
  - target: "task-20261226-r116matrix"
    relation: "related"
tags: ["R117","排序层位置","调度器","不改预算"]
weight: 0.9
---

# 决定：偏好加在 `MusicSourceScheduler.plan` 的排序链，而不是 `LxRuntime.resolveUrlAll`

## Content

- 候选最终都要过 `probeCandidates → MusicSourceScheduler.plan` 重排；在 `resolveUrlAll` 里排一次会被 plan 再排一次覆盖，属无效功且两层语义冲突。改在 plan 才是生效层。
- 排序键位置：`preferred → remembered → coolingDown → score → scriptRank → index`。
  - 放在 `score`（平台健康度）**之后**：跨平台时 score 已分胜负；同平台 score 相同，scriptRank 才起作用。放到 score 之前会让「QQ 的首选」压过「酷狗的 1 个健康源」，语义反转。
  - 放在 `coolingDown` **之后**：首选脚本正在熔断冷却，硬拉最前会白烧一轮 8s 探测预算。
- 只存首选一名（`pref_<平台>`），不存全序：矩阵只跑一首样例曲，「第一名」比「第三名」可信。
- 某平台跑出「无可用源」即删该平台旧键，避免用过期结论排序。

## Context

R116 已有测量结论但播放不生效。备选方案：①在 `resolveUrlAll` 排序（被覆盖）；②在 `probeCandidates` 前手工重排（等于重复实现 plan）；③改 plan 排序链（选定）。

## Backlinks
