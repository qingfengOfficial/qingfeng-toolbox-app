---
id: "decision-20261226-r109line"
type: "decision"
created: "2026-12-26T15:05:00"
updated: "2026-12-26T15:05:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["r109", "gh-proxy", "加速线路", "决策"]
weight: 0.85
---

# 云取源复用 ACCEL_MIRRORS 而非新写下载器

## Content

直接读 update/Updater.kt 的 6 条 gh-proxy 前缀生成候选（前缀+原址），最后补官方直连；jsDelivr 等非 GitHub 地址原样保留。理由：与应用「检查更新」共用一套线路表，避免两份线路维护；实测 geekertao 当日 429，证明单线路硬编码不可行。

## Context

R109 按用户要求把内置音源从随包 assets 改为云端实时获取，并把自家 GitHub 加速线路复用进来。

## Backlinks
