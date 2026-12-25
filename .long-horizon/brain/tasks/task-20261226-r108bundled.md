---
id: "task-20261226-r108bundled"
type: "task"
created: "2026-12-26T13:20:00"
updated: "2026-12-26T13:20:00"
status: "active"
edges:
  - target: "decision-20261226-e108a01"
    relation: "implements"
  - target: "milestone-20261226-h108d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R108", "内置音源", "未编译"]
weight: 0.9
---

# R108 内置音源清单（星澜 4.0.2 / 墨澜 2.4.0 / 墨澜 2.3.0）

## Content
- 新增 `media/MusicBundledSource.kt`：`MusicBundledSource`（id/assetPath/版本/作者/许可/平台/特点/NOTICE/体积）、`MusicBundledState`（NOT_INSTALLED/INSTALLED/OUTDATED）、`MusicBundledSources`（all/byId/isBundled/installedOf/stateOf/statusLabel/summary/install/compareVersion）。
- 新增资产 `assets/lx_sources/stellarwave_4.0.2.js`（74,386 B，SHA-256 d186346c…eaf2，与用户上传副本、上游 xzh767/lxmusic-source-all 的 stellarwave-v4.0.2.js 逐字节一致）与 `assets/lx_sources/molan_2.4.0.js`（126,684 B，0caf26e8…cc2e）；许可/来源 `STELLARWAVE_MIT.txt`、`STELLARWAVE_NOTICE.txt`、`MOLAN_2.4.0_NOTICE.txt`。
- `MusicSourceStore.installBundledScript(...)` 通用化（固定 id upsert → setActiveLxSource → `LxRuntime.closeEngine` 使旧脚本缓存失效），`installBundledMolan()` 变薄封装；`MusicEcosystemSheet` 单卡改 `BundledSourceCard` 列表（状态、单条安装中 `installingBundledId`、设为主源）；`OpenSourceScreen` 2 条新条目；AppVersion 公告 `v2_6_music_bundled_sources_r108_2026_12_26`；README/CHANGELOG_v2.6_R108.md/reports/ROUND338。
- 静态测试 `tools/test_round338_builtin_sources.py`（资产哈希、脚本头部、清单↔磁盘一致、安装入口、UI 接线、公告/文档/125 项/2.6+26/权限）。未新增依赖/权限/Service/工具（125 项），未运行 Gradle。

## Context
R108：用户要求「内置音源添加」并追问「要检查是否可以用」，在 Node 22 沙箱 + 真实网络实测三条候选脚本后落地。

## Backlinks
- decision-20261226-e108a01 → implements
- milestone-20261226-h108d04 → leads_to
- context-20261224-qfroot → related
