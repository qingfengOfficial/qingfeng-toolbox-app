---
id: "task-20261225-r97background"
type: "task"
created: "2026-12-25T23:40:00"
updated: "2026-12-25T23:40:00"
status: "active"
edges:
  - target: "decision-20261225-e97a01"
    relation: "implements"
  - target: "milestone-20261225-h97d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R97", "Voyage", "未编译"]
weight: 0.9
---

# R97 Voyage 1.1.5 后台播放（播放通知 / 忽略电池优化 / 省电策略 / 自启动检查）
## Content
- 依据 Voyage 1.1.5 `music_background_*`（20 条）落地纯模型 `media/MusicBackground.kt`：20 条文案逐字（含 `CHANNEL_TEXT` 的 `%1\$s` 模板、`BLOCKED_TEXT`、`STEPS=所需设置`）；`MusicBackgroundState` 四字段；`MusicBackgroundRules.isHealthy` = 通知开 && 通道开 && 忽略电池优化 && 非系统限制后台；`statusLabel/statusText/notificationLabel/batteryOptLabel/channelText/pendingSteps/overviewText`。
- 新增 `media/MusicBackgroundController.kt`：`NotificationManager.areNotificationsEnabled()`、`getNotificationChannel(MusicPlaybackService.CHANNEL_ID)?.importance != IMPORTANCE_NONE`、`PowerManager.isIgnoringBatteryOptimizations(packageName)`、`ActivityManager.isBackgroundRestricted` 全部 runCatching 回退；跳转应用详情、应用通知设置、通道设置、忽略电池优化设置页，自启动回退应用详情；不使用 `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`。
- 新增 `media/MusicBackgroundSheet.kt`：状态卡、五个可点行（播放通知/忽略电池优化/省电策略/自启动/应用详情）、通道关闭提示、所需设置摘要、受限说明、刷新与关闭；`MusicPlaybackService.CHANNEL_ID` 由 private 改公开 const（值不变、通知 ID 仍 1001）；`MusicMineScreen` 新增「后台播放」入口。
- 文档与验证：`tools/test_round327_music_background.py`、`CHANGELOG_v2.6_R97.md`、`reports/ROUND327_R97_VOYAGE_MUSIC_BACKGROUND_20261225.md`、README、`AppVersion` 公告（`v2_6_music_background_r97_2026_12_25`）、`OpenSourceScreen` R97 分组、经验 `qingfeng-toolbox-r97-music-background.md`；无新增依赖/权限/Service/资产，工具 125、版本 2.6/26，未运行 Gradle。

## Context
用户持续「继续下一步开发」推进 Voyage 1.1.5 移植；本轮按用户已确认的音乐四组全部推进。

## Backlinks
- context-20261224-qfroot → related
- decision-20261225-e97a01 → implements
- milestone-20261225-h97d04 → leads_to
