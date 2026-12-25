---
id: "lesson-20261226-r110norace"
type: "lesson"
created: "2026-12-26T16:20:00"
updated: "2026-12-26T16:20:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R110", "踩坑", "断点续传"]
weight: 0.8
---

# 下载中途不换线

## Content

断点续传的 .part 长度、Content-Range 起点、服务器总大小都与当前线路绑定，中途换线会 Range 不匹配导致重下或坏包；因此只在开始前选一次最快，失败仍走原有「下一条线路」循环。

## Context

R110 把 GitHub 加速下载抽成公共层并改为探活最快优先，同时新增本地更新包、把网站更新降为附属渠道。

## Backlinks
