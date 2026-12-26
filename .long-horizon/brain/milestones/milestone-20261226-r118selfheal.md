---
id: "milestone-20261226-r118selfheal"
type: "milestone"
created: "2026-12-27T00:00:00"
updated: "2026-12-27T00:00:00"
status: "active"
edges:
  - target: "task-20261226-r118selfheal"
    relation: "caused_by"
  - target: "milestone-20261226-r117pick"
    relation: "related"
tags: ["R118","自愈","里程碑","未编译"]
weight: 0.88
---

# R118 完成：学到的偏好会自己失效

## Content

- 首选源不再是「学到就永久」：满 7 天自动过期、首选脚本连续 2 次失败自动撤销，两条路径都回到「按到达顺序」，且面板红字说明原因。
- 平台健康度与脚本偏好彻底解耦；撤销不影响候选集合；失败/成功信号只经 `recordProbeFailure/Success` 两行接线。
- 静态测试（含四例状态机复刻）+ R109–R117 九轮回归全 PASS；未编译、未真机。

## Context

R117 把测量结论接进热路径，R118 补上它的另一半：结论必须自带失效条件，否则「优化」会随上游变化退化成「固定先试坏源」。

## Backlinks
