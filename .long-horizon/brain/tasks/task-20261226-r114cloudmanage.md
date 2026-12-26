---
id: "task-20261226-r114cloudmanage"
type: "task"
created: "2026-12-26T20:05:00"
updated: "2026-12-26T20:05:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R114","云端音源","强制刷新","jsDelivr purge","防降级","未编译"]
weight: 0.92
---

# R114 音源管理闭环（强制刷新 / 防降级 / 回滚 / 删除 / 批量更新）

## Content

- 强制刷新：`refreshCatalog` → `readCatalog(force=true)`：`GithubAccel.invalidate(primary)`、`purgeJsdelivr()`（实测 200/finished/1.6s）、jsDelivr 提前、raw 加 `nocache`。
- 可观测：`MusicCloudCatalog.origin/updated/fetchedAt/forced` + `catalogLine`；变化判定按清单全文 SHA-256（同日改两次 `updated` 不变会误报）。
- 管理闭环：`LOCAL_NEWER` 拒绝降级（install 前置）、`rollbackToFallback` 走内置兜底并仍校验 sha256、`removeInstalled` 只删本机、`更新全部 N` 串行。
- 否决：GitHub Contents API —— Accept 头 415 + 未认证 60 次/小时按 IP（本机 remaining=0 整日 403）；测试含 `api.github.com` 守卫。
- 回归：test_round344 PASS，325–343 全 PASS；146 节点/240 边。

## Context

R109–R113 打通「云端取源 + 校验 + 自检」后，管理面缺失导致该设计立身之本（改清单不用发版）在改完十几分钟内失效。Compose 卡片动作竖排改底部横排是为放得下 4–5 个动作。

## Backlinks
