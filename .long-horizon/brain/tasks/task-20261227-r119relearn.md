---
id: "task-20261227-r119relearn"
type: "task"
created: "2026-12-27T00:35:00"
updated: "2026-12-27T00:35:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
  - target: "task-20261226-r118selfheal"
    relation: "caused_by"
  - target: "decision-20261227-r119nohotpath"
    relation: "implements"
  - target: "lesson-20261227-r119twosets"
    relation: "learned_from"
  - target: "milestone-20261227-r119relearn"
    relation: "leads_to"
tags: ["R119","首选源","重学","平台过滤","请求量","未编译"]
weight: 0.86
---

# R119 首选失效后一键重学（单平台、面板触发）

## Content

- `MusicSourceSelfCheck.runMatrix` 增 `platforms: List<String> = PLATFORM_LABELS`（默认全平台，原调用点零改动），进度分母改 `sources.size * platforms.size`，循环改 `platforms` → 单平台重学代价 = 源数 × 1。
- `MusicSourcePreference`：撤销时写 `relearn_<平台>`；`pendingRelearn()` 列待重学、`clearRelearn()` 清；`record()` 写新结论时清 `relearn_`+`expired_`；`clear()` 连带清。
- 面板：`relearnTargets`/`relearning` 状态；「待重学：QQ · 酷狗（只测该平台，不动其它结论）」+「重学 QQ」按钮（与矩阵/全部自检互斥）；跑完刷新摘要、标记、日志。
- 播放侧**零请求**：`MusicSourceScheduler`/`MusicPlaybackResolver` 不出现 `runMatrix`（测试锁定）。
- 测试 `tools/test_round349_pick_relearn.py` PASS；R116 旧断言「逐平台遍历」按新语义更新为 `platforms` + 默认值 + 分母三条；R109–R118 全 PASS。
- 边界：一次只重学一个平台；不自动、不在后台发请求；仍是单曲快照；未编译未真机。

## Context

R118 撤销后回到到达顺序，用户从「知道谁快」变成「什么都不知道」。补回结论只能重测，而重测不能放在播放失败热路径上。

## Backlinks
