# 清风工具箱 v2.6 · R97 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_background_*`（20 条）落地「后台播放」

### 新增
- `app/src/main/java/com/toolbox/allinone/media/MusicBackground.kt`
  - `MusicBackgroundText`：20 条 `music_background_*` 中文文案逐字（自启动 / 为本应用开启自启动 / 忽略电池优化 / 点按允许，减少后台播放被系统中断 / 已允许 / 系统未允许播放服务在前台运行… / 「「%1$s」通知已关闭… / 应用详情 / 允许本应用在后台运行 / 播放通知 / 点按开启… / 已开启 / 后台播放正常 / 播放时通知栏与锁屏显示播放控制… / 省电策略 / 在应用详情中选择「无限制」 / 后台播放受限 / 后台播放可能被系统中断… / 所需设置 / 后台播放），另加自有「刷新状态 / 关闭 / 音乐播放」。
  - `MusicBackgroundState` + `MusicBackgroundRules`：通知总开关、播放通道、忽略电池优化、系统后台限制四项健康判定；状态标签/说明、通知与电池优化标签、通道关闭提示、`pendingSteps` 所需设置摘要。
- `app/src/main/java/com/toolbox/allinone/media/MusicBackgroundController.kt`
  - 读取真实状态：`NotificationManager.areNotificationsEnabled()`、`getNotificationChannel("media_playback")` 重要性、`PowerManager.isIgnoringBatteryOptimizations(packageName)`、`ActivityManager.isBackgroundRestricted`；全部 `runCatching` 回退。
  - 跳系统设置：应用详情、应用通知设置、通知通道设置、忽略电池优化设置页；自启动无统一入口，回退应用详情。
- `app/src/main/java/com/toolbox/allinone/media/MusicBackgroundSheet.kt`：状态卡、「所需设置」摘要、播放通知/忽略电池优化/省电策略/自启动/应用详情五个可点行、通道关闭错误提示、前台服务受限说明、刷新状态与关闭。

### 改动 / 接线
- `media/MusicPlaybackService.kt`：`CHANNEL_ID` 由 `private` 改为公开 `const val`（值仍为 `media_playback`），供状态查询复用；通知与播放逻辑不变。
- `media/MusicMineScreen.kt`：「你的音乐」新增「后台播放」入口并挂载面板。

### 公告 / 文档
- `core/AppVersion.kt`：`ANNOUNCEMENT_BODY_2026_12_25_R97` + 公告 `v2_6_music_background_r97_2026_12_25`（位于 R96 之上）。
- `ui/screens/OpenSourceScreen.kt`：新增 R97 分组并置顶。
- `README.md`：标题更新 R97，新增 R97 条目与文档链接。

### 边界与未做
- 不新增工具（工具中心仍 125 项）、不新增依赖 / 权限 / Service / 资产；版本仍为 2.6 / versionCode 26。
- 不申请 `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、不直接拉起系统豁免弹窗，仅跳系统设置页由用户手动允许。
- 自启动无统一系统入口，当前跳应用详情页，需用户在厂商自启动/权限管理中手动开启；未接入任何厂商私有接口。
- 系统未允许前台服务时仅展示 `music_background_blocked_text` 说明，不改变现有前台服务与通知逻辑。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round327_music_background.py`）不能替代编译与真机验收。
