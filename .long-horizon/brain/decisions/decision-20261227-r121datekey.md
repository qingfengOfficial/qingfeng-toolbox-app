---
id: "decision-20261227-r121datekey"
type: "decision"
created: "2026-12-27T02:30:00"
updated: "2026-12-27T02:30:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R121", "日期排序", "稳定排序"]
weight: 0.75
---

# 日期排序：定长字符串直接比，不做日期解析

## Content
`YYYY-MM-DD` 定长 ⇒ 字典序等于时间序。用 `sortedWith(compareByDescending { normalizeDate(added) })`：
- 稳定排序保证同日期保持清单原序（作者的次序不被日期打乱）；
- 未标日期归一为 `""`，降序自然沉底，不需要 `nullsLast`；
- `normalizeDate` 只认 10 位 + 第 5/8 位 `-` + 其余数字，非法写法一律判「未标」。

## Context
反面做法 `SimpleDateFormat` + `nullsLast` + 失败兜底 `Date()`：解析失败会变成「今天」，把老源顶到最前且看不出错。

## Backlinks
- [context-20261224-qfroot] → related
