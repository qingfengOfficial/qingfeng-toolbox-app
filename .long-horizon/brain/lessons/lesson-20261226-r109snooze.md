---
id: "lesson-20261226-r109snooze"
type: "lesson"
created: "2026-12-26T15:05:00"
updated: "2026-12-26T15:05:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["r109", "踩坑", "节流", "时间戳"]
weight: 0.8
---

# 提醒节流要存截止时间而不是起始时间

## Content

存 snooze_at=now 再用 elapsed 判区间时，muteForever 写 Long.MAX_VALUE/2 会让 now-at 变负、判成未静音。改成 snooze_until=now+3d 且判断 now<until，永久静音写 Long.MAX_VALUE 即自洽。

## Context

R109 按用户要求把内置音源从随包 assets 改为云端实时获取，并把自家 GitHub 加速线路复用进来。

## Backlinks
