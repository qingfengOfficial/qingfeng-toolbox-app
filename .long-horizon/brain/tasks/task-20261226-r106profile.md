---
id: "task-20261226-r106profile"
type: "task"
created: "2026-12-26T00:15:00"
updated: "2026-12-26T00:15:00"
status: "active"
edges:
  - target: "decision-20261226-e106a01"
    relation: "implements"
  - target: "milestone-20261226-h106d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R106", "Voyage", "未编译", "未编译"]
weight: 0.9
---

# 听歌画像（music_profile_* 25 条）

## Content
- 按 Voyage 1.1.5 music_profile_*（25）新增 MusicProfileText.kt、MusicProfile.kt（MusicProfileRules 聚合）、MusicProfileScreen.kt；PreviewUsageDao/Repository/Gateway 新增 clearMediaSessions；QfRoutes.MUSIC_PROFILE/MainScreen 路由与 MusicMineScreen 入口接线；无登录本机模式，不伪造在线画像；清除仅本机 media 会话并重置推荐与品味；工具 125、版本 2.6/26，未运行 Gradle。
- 静态测试：`tools/test_round336_music_profile.py`；文档：CHANGELOG_v2.6_R106.md、ROUND336_R106_VOYAGE_MUSIC_PROFILE_20261225.md、README、AppVersion 公告、OpenSourceScreen R106 分组、经验文件；未新增工具（仍 125 项）/依赖/权限/Service/资产。

## Context
用户持续「继续下一步开发」推进 Voyage 1.1.5 音乐规格移植；R103–R106 为本轮四组。

## Backlinks
- decision-20261226-e106a01 → implements
- milestone-20261226-h106d04 → leads_to
- context-20261224-qfroot → related
