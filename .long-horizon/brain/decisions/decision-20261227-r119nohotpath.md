---
id: "decision-20261227-r119nohotpath"
type: "decision"
created: "2026-12-27T00:30:00"
updated: "2026-12-27T00:30:00"
status: "active"
edges:
  - target: "task-20261227-r119relearn"
    relation: "leads_to"
  - target: "decision-20261226-r118selfhealcond"
    relation: "related"
tags: ["R119","热路径","请求量","标记解耦"]
weight: 0.88
---

# 决定：撤销只写标记，重学由面板显式触发，且只测被撤销的那个平台

## Content

- 撤销发生在 `recordProbeFailure`（播放失败热路径）。在那里跑「搜索 + 取链」有三个坏处：
  ① 挤占当前回退的 8s 探测预算；② 失败时刻网络最差，结论必然失真；③ 违背「请求量要有代价意识」（R116 已把矩阵做成单独入口）。
- 因此：播放侧只写 `relearn_<平台>` 标记，**零请求**；重学按钮在音源面板，一次测一个平台（源数 × 1）。
- `runMatrix` 用默认参数保持兼容（`platforms = PLATFORM_LABELS`），但进度分母必须同步改，否则单平台会显示假进度（1/10）。
- 新结论必须清理旧说明（`relearn_`/`expired_`），否则面板同时挂「首选已失效」与「首选源：QQ 墨澜」。

## Context

备选：①撤销点直接重学（热路径发请求，否决）；②后台 WorkManager 延迟重学（需新增依赖，暂不做）；③手动全量矩阵（代价源数 × 5，为一行平台不值）。选定「标记 + 面板单平台重学」。

## Backlinks
