---
id: "task-20261225-r95remind"
type: "task"
created: "2026-12-25T23:40:00"
updated: "2026-12-25T23:40:00"
status: "active"
edges:
  - target: "decision-20261225-e95a01"
    relation: "implements"
  - target: "milestone-20261225-h95d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R95", "Voyage", "未编译"]
weight: 0.9
---

# R95 Voyage 1.1.5 收听提醒（歌单定时 / 重复 / 提前通知）
## Content
- 依据 Voyage 1.1.5 `music_reminder_*`（18 条）落地纯模型 `media/MusicReminder.kt`：文案逐字（含 `PAST=所选时间已过`、`PREVIEW=将于 %1$s %2$s 提醒`、`NEXT=下次提醒 %1$s %2$s`、`REPEATING=%1$s，重复`、`LEAD_EARLY=提前 %1$d 分钟`、`NOTIFY_TEXT=现在收听「%1$s」`）；`MusicReminderRepeat` ONCE/DAILY/WEEKDAYS/WEEKENDS；`nextTriggerMillis` 仅一次按日期 epochDay、重复向后最多 8 天、触发时间=事件时间−提前分钟；`previewText`/`nextText`/`repeatingText`/`notificationText`/`triggerAtText`/`isPast`。
- 新增 `media/MusicReminderStore.kt`：`qf_music_reminders` 的 `reminders` JSON 数组；`MusicReminderScheduler` 用 AlarmManager（S+ `canScheduleExactAlarms()` 时 `setExactAndAllowWhileIdle`，否则 `setAndAllowWhileIdle`）；`MusicReminderReceiver`（Manifest exported=false）经 `StatusNotifier.show` 发 `Feature.MUSIC`、路由 `music_library` 通知，仅一次触发后移除、重复重算下一次；`rescheduleAfterBoot` 在 `BootReceiver` 开机/更新/精确闹钟权限变化后调用。
- 新增 `media/MusicReminderSheet.kt`：歌单详情面板（日期/时间/重复/提前通知/预览/保存/取消）与 `MusicRemindersSheet` 总览（打开歌单/取消）；接线 `media/PlaylistScreen.kt` 歌单详情操作栏「收听提醒」入口与下次提醒展示、`media/MusicMineScreen.kt`「你的音乐」入口与总览。
- 文档与验证：`tools/test_round325_music_reminder.py`、`CHANGELOG_v2.6_R95.md`、`reports/ROUND325_R95_VOYAGE_MUSIC_REMINDER_20261225.md`、README、`AppVersion` R95 公告（`v2_6_music_reminder_r95_2026_12_25`）、`OpenSourceScreen` R95 分组、经验 `qingfeng-toolbox-r95-music-reminder.md`；无新增权限/依赖/Service/资产，工具 125、版本 2.6/26，未运行 Gradle。

## Context
用户持续「继续下一步开发」推进 Voyage 1.1.5 移植；本轮按用户已确认的音乐四组全部推进。

## Backlinks
- context-20261224-qfroot → related
- decision-20261225-e95a01 → implements
- milestone-20261225-h95d04 → leads_to
