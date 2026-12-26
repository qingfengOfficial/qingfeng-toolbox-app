---
id: "task-20261227-r121cloudlist"
type: "task"
created: "2026-12-27T02:30:00"
updated: "2026-12-27T02:30:00"
status: "active"
edges:
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R121", "云端音源", "日期排序", "用户自选"]
weight: 0.8
---

# R121 云端音源列表按日期列出、用户勾选

## Content
- `MusicCloudSource` 增 `added`（YYYY-MM-DD，排序用）/ `risk`（风险标注），`parseCatalog` 解析；`FALLBACK` 三条补 `added="2026-12-26"`。
- `sortedByDate()`：`sortedWith(compareByDescending { normalizeDate(added) })`；定长字符串字典序=时间序，稳定排序保证同日保持原顺序，空串沉底。
- `normalizeDate()` 只认 10 位 `YYYY-MM-DD`；`dateLabel()`/`latestDate()` 供 UI。
- `MusicSourcePrompt.kt` 重写：真读 `loadCatalog()` → 按日期列出 → 每行 `Checkbox`（默认勾 recommended）→ 串行装选中；列表 `heightIn(max=300.dp)+verticalScroll`；勾选状态按 id 存 Set。
- `MusicEcosystemSheet`：`applyCatalog` 统一排序；卡片 meta 加日期、新增 `risk` 红字渲染。
- `deploy/music-sources.json` 三条补 `added`（2436B→2698B），重签并发布。

## Context
用户原话「直接列出增加云端音乐列表，按照日期排序，用户自己选择」。

## Backlinks
- [context-20261224-qfroot] → related
