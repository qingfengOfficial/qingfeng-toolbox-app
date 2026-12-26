---
id: "lesson-20261226-r118silentexpiry"
type: "lesson"
created: "2026-12-26T23:55:00"
updated: "2026-12-26T23:55:00"
status: "active"
edges:
  - target: "task-20261226-r118selfheal"
    relation: "learned_from"
tags: ["R118","静默失效","可解释","Kotlin拼接"]
weight: 0.8
---

# 教训：静默失效比不失效更糟；Kotlin `+` 与 if 表达式会吃掉括号

## Content

- 只删偏好键不记来由，面板会从「首选源：QQ 星澜」变成空白，用户以为「从没学过」而不是「学过的结论失效了」。必须存 `expired_<平台>`（脚本名 + 时间 + 原因）并在 UI 明确写「为何失效 / 怎么重学」。
- Kotlin 拼接坑：`a + if (c) x else y + "）"` 里 `"）"` 只进 else 分支，true 分支缺右括号 → 必须 `+ (if (c) x else "") + "）"`。
- 复刻验证时也踩了一次：Python 复刻若写成「先 pop 再比较」，计数永远涨不到阈值（每次读都是 0/1），会误判「Kotlin 有 bug」。复刻必须与 Kotlin 分支一一对应（未满阈 put，满阈 remove）。

## Context

R118 的目标是「让结论自己失效」，但失效必须是**可解释**的失效，否则用户只会更困惑。

## Backlinks
