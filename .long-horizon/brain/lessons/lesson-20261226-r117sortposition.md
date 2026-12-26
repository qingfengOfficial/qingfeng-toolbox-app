---
id: "lesson-20261226-r117sortposition"
type: "lesson"
created: "2026-12-26T23:05:00"
updated: "2026-12-26T23:05:00"
status: "active"
edges:
  - target: "task-20261226-r117pick"
    relation: "learned_from"
  - target: "decision-20261226-r117schedulerlayer"
    relation: "related"
tags: ["R117","排序键位置","静态断言","scriptNameOf"]
weight: 0.85
---

# 教训：只断言「存在 thenBy」挡不住顺序错

## Content

- 现象：`scriptRank` 若插在 `score` 之前，语义从「同平台内择优」变成「平台内偏好压过跨平台健康度」；插在 `coolingDown` 之前会给冷却源白烧探测。
- 做法：测试断言四个 `thenBy` 的**字符位置**满足 `coolingDown < score < scriptRank < index`，而不是只 `in` 检查。
- 另一个坑：`scriptNameOf("QQ · 原生")` 会切出 `"原生"`，`("QQ · 星澜 · JS")` 的第二段是脚本名、第三段才是 `JS`；必须显式排除 `JS`/`原生`，否则把引擎类型当脚本名比较。

## Context

R117 改的是播放热路径排序，静态核对是唯一防线（未编译）；顺序错不会报错，只会「莫名先试坏源」。

## Backlinks
