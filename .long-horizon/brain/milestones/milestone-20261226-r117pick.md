---
id: "milestone-20261226-r117pick"
type: "milestone"
created: "2026-12-26T23:10:00"
updated: "2026-12-26T23:10:00"
status: "active"
edges:
  - target: "task-20261226-r117pick"
    relation: "caused_by"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R117","首选源","里程碑","未编译"]
weight: 0.9
---

# R117 完成：矩阵结论进入播放调度

## Content

- 「平台矩阵」从一份只能看的报告，变成播放时真正生效的同平台次序：矩阵跑完自动落偏好，`plan` 在同平台内优先用首选脚本，trace 标 `(pref)` 可核对。
- 过期清理（无可用源即删键）、冷却优先（不白烧探测）、清空入口（回到到达顺序）三项边界齐备。
- 静态测试 + R109–R116 回归全 PASS；未编译、未真机（真机待看 trace `(pref)` 与首选源不可用时的回退）。

## Context

R116 的测量结论此前只停留在面板；R117 把它接进热路径，是「云端音源整条线」从「能装、能自检、能管」走向「按实测自我优化」的一步。

## Backlinks
