# ROUND327 · R97 后台播放（music_background_*）实现报告

- 日期：2026-12-25
- 工程：`/home/user/Doubao/chats/38458298403296514/src`
- 参考：Voyage 1.1.5 `music_background_*` 共 20 条中文文案（仅语义参考，未复制 APK 代码/资源）

## 1. 目标与拆解
1. 逐字落地 20 条状态/说明/操作文案。
2. 用系统 API 真实读取播放通知、通知通道、电池优化白名单、系统后台限制。
3. 提供可点按的设置入口与刷新；不新增权限、不拉起豁免弹窗。
4. 保持 2.6/26、工具 125、不新增依赖/Service/资产，不运行 Gradle。

## 2. 实现

### 模型 `media/MusicBackground.kt`
- `MusicBackgroundText`：19 条静态文案 + `CHANNEL_TEXT` 模板（`%1$s` 转义为 `%1\$s`）+ 3 条自有操作文案。
- `MusicBackgroundState` 四字段；`MusicBackgroundRules.isHealthy` = 通知开 && 通道开 && 允许忽略电池优化 && 非系统限制后台；`statusLabel/statusText`、`notificationLabel/batteryOptLabel`、`channelText`、`pendingSteps`、`overviewText`。
- 纯 Kotlin/JVM，无 Android import。

### 系统查询与跳转 `media/MusicBackgroundController.kt`
- `readState`：`NotificationManager.areNotificationsEnabled()`；`getNotificationChannel(MusicPlaybackService.CHANNEL_ID)` 判断 `importance != IMPORTANCE_NONE`；`PowerManager.isIgnoringBatteryOptimizations(packageName)`；`ActivityManager.isBackgroundRestricted`。每项 `runCatching` 回退默认值。
- 跳转：`ACTION_APPLICATION_DETAILS_SETTINGS`（应用详情与自启动回退）、`ACTION_APPLICATION_NOTIFICATION_SETTINGS`、`ACTION_NOTIFICATION_CHANNEL_SETTINGS`（带 `EXTRA_APP_PACKAGE` / `EXTRA_CHANNEL_ID`）、`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`；统一 `FLAG_ACTIVITY_NEW_TASK` 与失败布尔返回。
- 不使用 `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`，不新增权限。

### 面板与接线
- `MusicBackgroundSheet.kt`：顶部状态卡（正常绿 / 受限橙）；五个 `Surface` 可点行（播放通知、忽略电池优化、省电策略、自启动、应用详情），每行标题 + 状态/说明；通道被关闭时显示 `channelText`；底部「所需设置」摘要、系统后台受限时显示 `blocked_text`；「刷新状态」重新读取、「关闭」退出。无 Compose 组合 lambda 提前返回。
- `MusicPlaybackService.kt`：公开 `CHANNEL_ID` 常量（保持 `"media_playback"`），通知 ID 仍 1001。
- `MusicMineScreen.kt`：「你的音乐」新增「后台播放」入口。

## 3. 验证
- `python3 tools/test_round327_music_background.py`：20 条文案逐字、规则镜像、系统 API 字符串、无新增权限、面板与接线标记、公告/开源/README、工具 125、版本 2.6/26、括号配平；与 R96/R95/R94 回归一并通过。
- 未运行 Gradle 编译/单测/打包与真机验证（用户约束）；系统设置页实际跳转与厂商自启动入口需真机确认。

## 4. 边界与未做
- 自启动没有 Android 统一入口，当前跳应用详情，需用户按厂商系统手动开启；不接入厂商私有 SDK。
- 不申请电池优化豁免权限、不拉起系统授权弹窗；仅跳系统设置列表。
- `isBackgroundRestricted` 不等同于前台服务启动被拒的每一次系统判定，`blocked_text` 作为受限时的说明展示，未改变 `MusicPlaybackService` 启动与前台通知逻辑。
- 不新增依赖 / 权限 / Service / 资产；工具中心仍 125 项。
