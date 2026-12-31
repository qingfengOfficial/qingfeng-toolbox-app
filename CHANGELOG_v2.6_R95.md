# 清风工具箱 v2.6 · R95 更新日志（Voyage 1.1.5 收听提醒）

- 版本号保持 **v2.6 / versionCode 26**；工具中心仍为 **125 项**（未新增工具）。
- 主题：参考 Voyage 1.1.5 `music_reminder_*` 共 **18 条**中文文案语义，落地歌单「收听提醒」；为自有 Kotlin/Compose 实现，未复制 APK 内代码或资源。
- 本轮未新增依赖 / 权限 / Service / 资产；按约束 **未编译 / 未打包（未运行 Gradle）**，静态核对不能替代编译与真机验收。

## 新增

- `app/src/main/java/com/toolbox/allinone/media/MusicReminder.kt`
  - `MusicReminderText`：18 条参考文案逐字落地，另有提前分钟、通知正文、总览空态等清风自有文案。
  - `MusicReminderRepeat`：仅一次 / 每天 / 工作日 / 周末（1=周一…7=周日）。
  - `MusicReminder`：歌单 ID、标题、时/分、重复方式、仅一次日期（`dateEpochDay`）、提前分钟（0–60，预设 0/5/15/30）、启用、创建时间与 `triggerAt`。
  - `MusicReminderRules`：清洗、重复/提前标签、下一次触发时间（仅一次按指定日期，重复最多向后找 8 天，触发时间 = 事件时间 − 提前分钟）、过期判定、`previewText`（将于 … 提醒）、`nextText`（下次提醒 …）、`repeatingText`、通知正文与状态文本。
- `app/src/main/java/com/toolbox/allinone/media/MusicReminderStore.kt`
  - `MusicReminderStore`：本机 `qf_music_reminders` SharedPreferences JSON 持久化（`reminders` 数组），支持读取、按 ID 查询、有效列表、保存、移除、触发后推进（仅一次移除，重复重算下一次）与开机重排。
  - `MusicReminderScheduler`：`AlarmManager` 调度；Android 12+ 且有精确闹钟权限时 `setExactAndAllowWhileIdle`，否则回退 `setAndAllowWhileIdle`；取消时移除对应 PendingIntent。
  - `MusicReminderReceiver`：`exported=false`，仅处理本应用 `com.toolbox.allinone.action.MUSIC_REMINDER` 显式广播；校验提醒仍存在且启用，经既有 `StatusNotifier` 发出「收听提醒」通知（`Feature.MUSIC`，跳转 `music_library`），随后推进下一次提醒或移除仅一次提醒。
- `app/src/main/java/com/toolbox/allinone/media/MusicReminderSheet.kt`
  - 歌单详情面板：日期（仅一次）、时间、重复、提前通知、实时预览与过期提示；保存写入存储并调度，可取消已有提醒；保存成功/失败/取消均有就地提示。
  - `MusicRemindersSheet`：音乐「我的」页总览，列出有效提醒、下次提醒、重复标注，支持打开对应歌单或取消提醒。

## 修改

- `media/PlaylistScreen.kt`：歌单详情操作栏新增「收听提醒」按钮；显示当前歌单的下次提醒；挂载 `MusicReminderSheet` 并在变更后刷新。
- `media/MusicMineScreen.kt`：「你的音乐」新增「收听提醒」入口（显示提醒数量），挂载 `MusicRemindersSheet`，点「打开歌单」进入对应歌单详情。
- `clock/BootReceiver.kt`：开机 / 应用更新 / 精确闹钟权限变化后，除闹钟外调用 `MusicReminderStore.rescheduleAfterBoot(context)` 重排收听提醒。
- `AndroidManifest.xml`：注册 `.media.MusicReminderReceiver`（`android:exported="false"`），**未新增任何权限**。
- `core/AppVersion.kt`：新增 `v2_6_music_reminder_r95_2026_12_25` 公告与正文。
- `ui/screens/OpenSourceScreen.kt`：置顶 R95 参考说明分组。
- `README.md`：版本头更新为 R95，新增 R95 条目与文档链接。

## 配置与数据

- 新增本机偏好文件：`qf_music_reminders`（键 `reminders`，JSON 数组）。
- 复用既有权限：`POST_NOTIFICATIONS`、`SCHEDULE_EXACT_ALARM`、`RECEIVE_BOOT_COMPLETED`；无精确闹钟权限时系统可能延后触发。
- 复用既有「工具状态」通知渠道（`qingfeng_status`），不新建通知渠道。

## 明确限制

- 纯本机提醒与调度，不联网；只提醒，不自动播放歌单。
- 仅支持歌单维度提醒；每个歌单保留一个提醒（再次保存即更新）。
- 提醒触发后仅一次直接移除，重复提醒自动重排下一次；若进程/开机期间系统时区或时间被修改，需等下一次重排（开机/更新/精确闹钟权限变化）或重新保存提醒。
- 不需要新增依赖 / 权限 / Service / 资产；`MusicReminderReceiver` 为应用内广播接收器（`exported=false`），不导出、不受外部应用触发。
- 按约束未运行 Gradle 编译与打包；静态核对不能替代编译与真机验收。
