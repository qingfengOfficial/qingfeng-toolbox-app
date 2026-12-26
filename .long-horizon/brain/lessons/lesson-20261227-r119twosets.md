---
id: "lesson-20261227-r119twosets"
type: "lesson"
created: "2026-12-27T00:35:00"
updated: "2026-12-27T00:35:00"
status: "active"
edges:
  - target: "task-20261227-r119relearn"
    relation: "learned_from"
tags: ["R119","旧断言过时","口径统一"]
weight: 0.75
---

# 教训：改语义要同步改旧断言；重学必须复用同一套探测

## Content

- 把 `for (platformLabel in PLATFORM_LABELS)` 改成遍历 `platforms` 后，R116 的历史断言「矩阵必须逐平台遍历」直接失败。这不是回归，而是「实现语义变了、断言没跟上」——应当**按新语义重写断言并保留原意**（遍历 platforms + 默认值等于全平台 + 分母随平台数），而不是删掉断言。
- 重学若另写一套探测，会出现「矩阵说失败、重学说成功」的两套口径；必须复用 `probePlatform`（同关键词、同失败分类、同别名归一）。

## Context

R119 引入了平台过滤参数，触发历史断言过时；同时重学是第二次调用同一探测，口径漂移风险最高。

## Backlinks
