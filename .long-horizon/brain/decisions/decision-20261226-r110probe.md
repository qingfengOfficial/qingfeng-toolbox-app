---
id: "decision-20261226-r110probe"
type: "decision"
created: "2026-12-26T16:20:00"
updated: "2026-12-26T16:20:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R110", "决策", "探活", "限额"]
weight: 0.85
---

# 下载前探活、API 不探活

## Content

APK 下载前并发探活 6 条前缀 + 官方直连并选最快；GitHub API 只复用缓存顺序不主动探活——未认证限额 60 次/小时，探活一轮就是 7 个请求，会让「检查更新」频繁失败。

## Context

R110 把 GitHub 加速下载抽成公共层并改为探活最快优先，同时新增本地更新包、把网站更新降为附属渠道。

## Backlinks
