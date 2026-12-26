---
id: "task-20261226-r112selfcheck"
type: "task"
created: "2026-12-26T18:40:00"
updated: "2026-12-26T18:40:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R112", "音源自检", "取链", "未编译"]
weight: 0.9
---

# R112 音源自检实现

## Content

新增 media/MusicSourceSelfCheck.kt：engineFor 握手 → LxMusicResolver.search（样例「晴天」，取真实歌曲 id）→ resolveUrl（128k，平台顺序 tx→kw→kg→wy→mg）；失败读 engine.lastActionOutcome 翻成 加密/超时/空/非法/后端失效；结果写 qf_self_check 与 LX 诊断日志；MusicEcosystemSheet 加「自检」按钮与「上次自检」摘要。

## Context

R112 承接 R109–R111 的云端音源线：清单能取、内容能校验之后，再回答「装上去到底能不能播」。

## Backlinks
