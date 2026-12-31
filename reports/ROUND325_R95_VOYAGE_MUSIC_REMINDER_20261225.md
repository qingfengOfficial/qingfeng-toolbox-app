# ROUND325 · R95 · Voyage 1.1.5 收听提醒（music_reminder_*）

- 日期：2026-12-25
- 版本：v2.6 / versionCode 26（未升版本号）
- 工具中心：125 项（未新增工具）
- 状态：源码、静态测试与文档已交付；**未运行 Gradle**（未编译 / 未打包）、未真机验收。

## 1. 范围与依据

- 文案来源：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 中 `music_reminder_*` 共 **18 条**。
- 只参考文案语义与交互方向，不复制 APK 内代码或资源；全部为自有 Kotlin/Compose 实现。
- 既有约束：不新增依赖 / 权限 / Service / 资产；不运行 Gradle；工具数保持 125；版本保持 2.6 / 26。

## 2. 实现清单

| 文件 | 内容 |
| --- | --- |
| `media/MusicReminder.kt` | 18 条文案逐字 + 自有文案；`MusicReminderRepeat` / `MusicReminder`；清洗、重复标签、提前分钟标签、`nextTriggerMillis`（仅一次按日期，重复最多向后 8 天，触发时间 = 事件时间 − 提前分钟）、过期判定、预览/下次/重复/通知文案 |
| `media/MusicReminderStore.kt` | `qf_music_reminders` JSON 持久化；保存/取消/推进；`MusicReminderScheduler` 用 `AlarmManager` 精确或 idle 回退调度；`MusicReminderReceiver`（`exported=false`）经 `StatusNotifier` 发提醒并推进下一次 |
| `media/MusicReminderSheet.kt` | 歌单详情「收听提醒」面板（日期/时间/重复/提前通知/实时预览/保存/取消）与「我的」页总览（打开歌单/取消） |
| `media/PlaylistScreen.kt` | 歌单详情操作栏「收听提醒」入口、下次提醒文案、面板挂载与刷新 |
| `media/MusicMineScreen.kt` | 「你的音乐 → 收听提醒」入口、提醒数量、总览面板与打开歌单 |
| `clock/BootReceiver.kt` | 开机 / 应用更新 / 精确闹钟权限变化后调用 `MusicReminderStore.rescheduleAfterBoot` |
| `AndroidManifest.xml` | 注册 `.media.MusicReminderReceiver`（`exported=false`），无新增权限 |
| `core/AppVersion.kt` / `ui/screens/OpenSourceScreen.kt` / `README.md` | R95 公告、开源参考分组与文档 |

## 3. 关键规则

- 重复方式：仅一次（`ONCE`）、每天（`DAILY`）、工作日（`WEEKDAYS`）、周末（`WEEKENDS`）。
- 提前通知：0（准时）/ 5 / 15 / 30 分钟，范围 0–60。
- 触发时间：`eventAt - leadMinutes * 60_000`；仅一次若触发时间已过返回 `null`，界面显示「所选时间已过」并禁用保存。
- 持久化：`qf_music_reminders`（键 `reminders`，JSON 数组），保存时重新计算 `triggerAt`；仅一次触发后移除，重复提醒按当前时间重新找下一次并重排。
- 调度：Android 12+ 且 `canScheduleExactAlarms()` 为真时 `setExactAndAllowWhileIdle(RTC_WAKEUP, triggerAt, pendingIntent)`，否则 `setAndAllowWhileIdle`；`PendingIntent.FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE`。
- 通知：复用 `StatusNotifier.show`（`Feature.MUSIC`、`route="music_library"`），通知 ID 由提醒 ID 哈希稳定生成。

## 4. 明确限制

- 仅支持歌单维度提醒，同一歌单只保留一个提醒。
- 仅提醒，不自动播放；通知跳转音乐库，不直接打开歌单详情（`MainActivity.sanitizeRoute` 白名单未放开 `playlist_detail/{id}`）。
- 无精确闹钟权限时回退 idle 调度，实际触发时间可能被系统延后；通知权限未授予时 `StatusNotifier` 会跳过展示（与既有通知行为一致）。
- 时区/系统时间被手动修改时不会立刻重排，需等待下一次重排时机或重新保存。
- 未运行 Gradle 编译与打包；静态核对不能替代编译与真机验收。

## 5. 静态验证

- `python3 tools/test_round325_music_reminder.py`：18 条文案逐字、纯模型、存储/调度/接收器/界面/接线、Manifest、公告/README、文档与括号配平全部通过。
- 后续回归 R94–R88 测试由收尾阶段统一执行。
