---
id: "task-20261226-r113selfcheckall"
type: "task"
created: "2026-12-26T19:25:00"
updated: "2026-12-26T19:25:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R113","全部自检","汇总","串行","未编译"]
weight: 0.9
---

# R113 全部自检（批量 + 汇总）

## Content

- `MusicSourceSelfCheck.summarize(outcomes)`：N 个源 / X 通过（源名 平台 耗时）/ Y 未通过（源名：原因前 40 字），空列表给引导。
- `MusicEcosystemSheet`：已安装源非空才出现「全部自检」；串行 `run` → `record`（qf_self_check + LX 日志）→ 汇总写结果行与「全部自检：…」日志；`checkingAll` 控按钮禁用与「自检中…」。
- 取舍：串行（可比、不被判刷接口）、只跑已安装源（不触发下载）、逐源即时落盘（中途退出不丢）。
- 回归：test_round343 PASS；342/341/340/339 与 325–337 PASS；lh validate 146 节点；门禁 can_stop=YES。

## Context

R112 解决「单源能不能播」，R113 解决「多个源谁行 + 结论可转述」。按平台汇总需要 5 平台 × N 源真实取链，暂不做。

## Backlinks
