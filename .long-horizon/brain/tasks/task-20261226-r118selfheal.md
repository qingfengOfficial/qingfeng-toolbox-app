---
id: "task-20261226-r118selfheal"
type: "task"
created: "2026-12-26T23:55:00"
updated: "2026-12-26T23:55:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
  - target: "task-20261226-r117pick"
    relation: "caused_by"
  - target: "decision-20261226-r118selfhealcond"
    relation: "implements"
  - target: "lesson-20261226-r118silentexpiry"
    relation: "learned_from"
  - target: "milestone-20261226-r118selfheal"
    relation: "leads_to"
tags: ["R118","首选源","自愈","过期","连续失败撤销","未编译"]
weight: 0.88
---

# R118 首选源自愈（过期 + 连续失败撤销）

## Content

- `MusicSourcePreference`：`MAX_AGE_MS=7d`；`best()` 超期返回 null（回到到达顺序），`rawBest()` 保留原值供 UI 区分「没学过 / 学过但过期」，`isStale()`；`FAILURE_THRESHOLD=2`；`noteFailure(sourceLabel, reason)`（只对「该平台首选」记账 `miss_<平台>_<脚本>`，未满阈只计数，满阈删 `pref_<平台>` 并写 `expired_<平台>`，返回是否刚撤销）、`noteSuccess`（一次成功清零）、`expiredNotes`（撤销原因）；`clear` 连带清 miss/expired。
- `MusicSourceScheduler`：`recordProbeSuccess → noteSuccess`；`recordProbeFailure → noteFailure`，撤销时写 `scheduler.preference/revoked` trace。平台健康度仍由 `MusicSourceHealthManager` 按平台记，两层解耦。
- 面板：常驻首选行下方红字「首选已失效 · QQ → 星澜聚合音源（连续 2 次失败 · 原因）· 跑一次平台矩阵可重新学习」。
- 测试 `tools/test_round348_preference_selfheal.py` PASS（含四例状态机复刻）；R109–R117 全 PASS。
- 边界：撤销只改次序不删候选；面板提示非实时；撤销后不自动重学；7 天为经验值；未编译未真机。

## Context

R117 的偏好是「一次性快照」：上游改脚本或线路劣化后不会自己失效，于是每首歌都先试坏源、白烧 8s 预算，用户只感到变慢而不知原因。

## Backlinks
