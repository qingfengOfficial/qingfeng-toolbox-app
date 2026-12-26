---
id: "decision-20261226-r118selfhealcond"
type: "decision"
created: "2026-12-26T23:50:00"
updated: "2026-12-26T23:50:00"
status: "active"
edges:
  - target: "task-20261226-r118selfheal"
    relation: "leads_to"
  - target: "decision-20261226-r117schedulerlayer"
    relation: "related"
tags: ["R118","失效条件","阈值","只记首选","解耦"]
weight: 0.88
---

# 决定：失效条件用「7 天时效 + 首选脚本连续 2 次失败」，且只对首选记账

## Content

- 两类失效信号，缺一不可：**时效**（7 天，覆盖「上游慢慢变」）+ **运行时失败**（覆盖「突然坏了」）。
- 阈值取 2：1 次会把 DNS/瞬时 429 误判成坏源；3 次要连坏三首才修，用户体感已明显。
- **只给该平台首选记账**（`if (current != script) return false`）：脚本数量随安装增长，给每个都记账会让存储与排查失控，而只有「首选坏了」才真正让每首歌变慢。
- **只算连续**：一次成功即清零，避免偶发抽风误杀。
- **撤销 ≠ 剔除**：只删排序键，候选一个不删——调度层不管过滤，坏源留作兜底。
- **与平台健康度解耦**：熔断冷却仍按平台（`MusicSourceHealthManager`），脚本级只影响同平台次序。
- 失败信号接在 `recordProbeFailure`（探测热路径已有调用点），`LxRuntime` 传纯 sourceId 时 `scriptNameOf` 返回 null → 安全跳过。

## Context

备选：①只在跑矩阵时刷新（依赖用户操作，等于没修）；②按失败率撤销（需两套计数，且首播样本太少）；③撤销即删除候选（越权，会砍掉兜底）。选定「时效 + 连续失败 + 只记首选」。

## Backlinks
