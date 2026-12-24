---
id: "task-20261224-r80netlife"
type: "task"
created: "2026-12-24T22:45:00"
updated: "2026-12-24T22:50:00"
status: "active"
edges:
  - target: "decision-20261224-e80a01"
    relation: "implements"
  - target: "milestone-20261224-h80d04"
    relation: "leads_to"
tags: ["R80","Voyage","生活工具","60s API","12306","未编译"]
weight: 0.9
---

# R80 Voyage 1.1.5 剩余生活在线功能

## Content
- 从官方下载页经 Link3/AList 公开 HTTP 接口取得最新 Voyage 1.1.5（versionName 1.1.5 / versionCode 1010599，223,353,247 B，SHA-256 `7ab71033...104c10`），未使用平台浏览器。
- 对比 1.1.5 与 1.1.4 资源中文串（+17/-0）与资产目录（无新增），推断 LIFE 工具集合未变。
- 新增 `life/` 6 个 Kotlin 文件（1,861 行）：LifeWeb 网络/缓存层，DailyBrief/HistoryToday/HotBoard/Market(Gold+Oil)/Railway 页面；真实数据来自 60s API（MIT）与 12306 官方公开接口。
- 新增 `assets/life/railway_stations.json`（3,423 站，294,355 B，SHA-256 `78aa0e51...652cbf`）与 60s MIT 许可双份副本。
- 接线：QfRoutes 6 常量、LIFE_VOYAGE_TOOL_IDS 13→19、MainScreen 6 composable、LifeVoyageScreen 6 分支、ToolsScreen 6 ToolItem（118→124）并修复 R79 漏逗号；MainActivity 现有白名单自动放行。
- 文档：CHANGELOG_v2.6_R80、ROUND310 报告、README、AppVersion R80 公告置顶、OpenSourceScreen、THIRD_PARTY_NOTICES 第四十一节、经验文件与长程图谱；未运行 Gradle 编译/打包/真机。

## Context
R78 离线生活工具与 R79 开源清单生活技能之后的 Voyage 主线续作；用户明确“不要使用平台浏览器”。

## Backlinks
- context-20261224-qfroot → related
- lesson-20261224-f80b02 → learned_from
