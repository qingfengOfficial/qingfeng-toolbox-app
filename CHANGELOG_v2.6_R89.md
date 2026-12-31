# CHANGELOG · 清风工具箱 v2.6 R89（睡眠定时增强：渐弱 / 结束前提醒 / 延长与重新定时）

日期：2026-12-25
版本：保持 v2.6 / `versionCode 26`（不升版本号）
参考：Voyage 官方 1.1.5 解包中文资源 `music_sleep_*`（13 条，`res/values-b+zh+Hans/strings.xml` 第 7657–7669 行）

> 按用户长期约束：本轮**未运行 Gradle 编译 / 测试 / 打包（未编译、未打包）**，未使用平台浏览器，未复制 Voyage APK 内代码或资源，未调用任何 Voyage 在线接口；未新增工具（工具中心仍 125 项），未新增依赖 / 权限 / Service / 资产；**静态核对不能替代编译与真机验收**。

## 新增 / 修改

- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicSleep.kt`（132 行，纯 Kotlin，不引用 Android API）
  - `MusicSleepText`：逐条落地 `music_sleep_*` 13 条中文文案：`睡眠定时`、`时长`、`开始定时`、`取消定时`、`延长 %1$d 分钟`、`重新定时`、`渐弱停止`、`结束前逐渐降低音量`、`渐弱时长`、`%1$s 停止播放`、`结束前提醒`、`不提醒`、`关`（模板占位符保留并正确转义 `$`）。
  - `MusicSleepConfig(durationMinutes, fadeSeconds, warnMinutes)` + `sanitized()`：时长 1–240 分钟、渐弱 0–120 秒且不超过总时长、提醒 0–60 分钟且不超过总时长；提供 `DURATION_OPTIONS = 10/20/30/45/60/90`、`FADE_OPTIONS = 0/10/20/30/60`、`WARN_OPTIONS = 0/1/3/5`、`EXTEND_OPTIONS = 5/10/20/30`。
  - `MusicSleep` 纯函数：`endAtMs`、`remainingMs`、`extended`（总时长封顶 1440 分钟、非正分钟不延长）、`effectiveFadeMs`、`shouldWarn`、`fadeVolume`（按剩余时间/渐弱时长线性 0–1）、`tickDelayMs`（渐弱窗口 100ms、倒计时 1s 采样）、`formatClock` / `endAtLabel`、`durationLabel` / `fadeLabel` / `warnLabel` / `warnLabelShort`；补充自有提醒/设置文案（`睡眠定时将在 %1$d 分钟后结束播放`、`渐弱与提醒设置`）。
  - `MusicSleepStatus(active, config, endAtMs, totalMinutes, warned)` 运行状态快照。
- 重写 `app/src/main/java/com/toolbox/allinone/media/MusicSleepTimer.kt`（228 行）
  - 新增 `MusicSleepStore`（`qf_music_sleep_v1`）：本机 SharedPreferences 保存时长 / 渐弱 / 提醒配置，读取与保存均经 `MusicSleep.sanitize`，损坏或越界值回退安全范围。
  - `MusicSleepTimer` 保留进程级单例与 `activeMinutes` 兼容属性，新增 `status: StateFlow<MusicSleepStatus>`、`warningMinutes: StateFlow<Int?>`；保留旧 `start(media, minutes)` 重载（20 秒渐弱、不提醒、无通知上下文）与 `cancel(media)` 签名（`MediaPlaybackRepository` 无需改动）。
  - 新 `start(context, media, config)` / `restart(context, media, config)`：同步写入结束时间与状态后启动协程；`extend(media, minutes)` 仅在定时进行中生效，动态后移 `endAtMs`、同步总分钟数并重置已提醒标记；`cancel` 取消协程、恢复音量 1f、撤回提醒通知并保留上次配置。
  - 计时循环动态读取 `endAtMs`：延长时若原先处于渐弱窗口会恢复音量 1f 并后移渐弱起点；到点 `media.pause()` 并恢复音量 1f；渐弱时长 0 时不改变音量。
  - 结束前提醒：触发时写入 `warningMinutes` 供播放页即时提示，同时在已授予 `POST_NOTIFICATIONS` 时经既有 `MusicPlaybackService.ensureChannel`（`media_playback` 渠道）与 `R.drawable.ic_notify_music` 发一条普通通知（固定 ID `1002`，不新增权限/渠道/Service）；未授权时静默跳过通知，仅保留应用内提示；开始 / 取消 / 延长 / 到点会撤回或重置提醒。
  - 不新增 `AlarmManager`、`WorkManager`、`BroadcastReceiver`、Service 或权限；进程被回收后不保留计时（未做跨进程持久化定时）。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicSleepSheet.kt`（267 行，Compose `ModalBottomSheet`）
  - 未开启：显示「睡眠定时」、时长选择、`渐弱停止` 说明与「渐弱时长」、结束前提醒选择、「开始定时」按钮；选择值经 `sanitized()` 后交给页面保存并启动。
  - 进行中：摘要卡显示「`HH:mm 停止播放`」、时长、渐弱时长、结束前提醒（`不提醒` 或 `N 分钟`，短标签使用 `关`）；提供「延长 5/10/20/30 分钟」、「重新定时」与「取消定时」。
  - 复用 `QfPopupDefaults.sheetShape`、`MaterialTheme` 与既有 `TextButton`，未新增依赖或自定义绘制。
- 修改 `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
  - 接入 `MusicSleepTimer.status` / `warningMinutes` 与 `MusicSleepStore.load(context)`；监听提醒分钟数并在播放页顶部消息条显示「睡眠定时将在 N 分钟后结束播放」约 3.5 秒。
  - 删除旧 `TimerSheet` 与 `MusicSleepTimer.start(container.media, minutes)` 调用；新增 `startSleep(config)`（保存配置、启动、提示「HH:mm 停止播放」）、`extendSleep(minutes)`、`applySleep(minutes)`（0 取消，>0 沿用当前渐弱/提醒配置启动）；空档位提示改为「已取消睡眠定时」。
  - 底部「定时」入口打开 `MusicSleepSheet`；「更多」面板的睡眠定时区改用 `MusicSleepText.TITLE` 与 `MusicSleep.DURATION_OPTIONS` 快捷档位，并新增「渐弱与提醒设置」按钮切换到完整面板。
- 修改 `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R89` 与公告 `v2_6_music_sleep_r89_2026_12_25`，置顶于 R88 之前。
- 修改 `ui/screens/OpenSourceScreen.kt`：置顶「R89 Voyage 1.1.5 睡眠定时增强」分组，说明 `music_sleep_*`、`qf_music_sleep_v1`、不联网、不新增依赖/权限/Service。
- 修改 `README.md`：标题更新为 R89，新增 R89 条目（位于 R88 前）。
- 修改 `tools/test_round318_music_report.py`：README 版本标题断言由固定 R88 放宽为 `R(8[8-9]|9\d+)` 正则，保留 v2.6 / versionCode 26 约束。
- 新增 `tools/test_round319_music_sleep.py`。
- 工具中心仍 **125** 项；版本仍 2.6 / 26；未改路由、Room schema、Manifest、依赖或资产。

## 限制与未完成

- 未运行 Gradle 编译 / 测试 / 打包，未真机 / 模拟器验证；Kotlin / Compose 类型、协程取消、通知权限与厂商通知栏行为均为静态核对，不能替代编译与实际运行。
- 结束前提醒依赖已授予的通知权限：未授权时不会主动申请，也不会发系统通知，仅播放页前台显示消息；通知复用既有 `media_playback` 低重要性渠道，是否响铃/振动由系统渠道设置决定，不保证强提醒。
- 定时器是进程级协程实现：应用进程被系统回收或用户强行停止后计时不保留，也没有闹钟/WorkManager 兜底；播放期间由既有前台播放服务保活，但暂停后若进程被回收，定时同样失效。
- 本轮只在 `MediaPlayerScreen` 的睡眠定时入口生效；电台页 / 影厅 / 在线影厅的各自定时关闭保持原逻辑，未统一迁移。
- 「重新定时」使用上次启动时保存的配置（保存的时长为原始时长，不包含本次延长增加的分钟）；延长后的总分钟数只存在当前会话，回写配置仍保留初始时长/渐弱/提醒。
- 时长为 1–240 分钟，渐弱 0–120 秒且不超过总时长，提醒 0–60 分钟且不超过总时长；总时长经多次延长封顶 24 小时（1440 分钟），达到上限后「延长」无效果。
- 界面上的「HH:mm 停止播放」按设备本地时区格式化；跨时区或系统时间被手动修改时，倒计时以协程的单调等待为主，不保证结束时间标签同步刷新。
- 提醒通知使用固定 ID `1002` 与 `setOnlyAlertOnce(true)`；在系统通知栏中连续更新时可能不重复提示，未在真机验证各 Android 版本的实际提醒效果。
- 新增 Kotlin 文件未出现参考品牌名；旧 `MusicPlaybackRepository` 调用 `MusicSleepTimer.cancel(this)` 的兼容路径保持不变。

## 校验

- `python3 tools/test_round319_music_sleep.py`
- `python3 tools/test_round318_music_report.py`（README 标题断言已放宽为 R88+）
- `python3 tools/test_round317_lyrics_offset.py`
- `python3 tools/test_round316_music_daily_picks.py`
- `python3 tools/test_round315_radio_voyage.py`
- 详情报告：`reports/ROUND319_R89_VOYAGE_MUSIC_SLEEP_20261225.md`