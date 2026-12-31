# ROUND324 · R94 播放方式（与其他应用一起播放 / 打断与恢复）开发报告

- 日期：2026-12-25
- 项目：清风工具箱 v2.6 / versionCode 26（不变）
- 参考：Voyage 1.1.5 中文资源 `music_focus_*` 共 27 条
- 交付类型：自有 Kotlin / Compose 源码 + 静态核对 + 文档；**未运行 Gradle / 未编译 / 未打包 / 未真机 / 未使用平台浏览器**

## 1. 背景与选型

R93 之后，Voyage 1.1.5 剩余音乐文案分组为：

| 分组 | 条数 | 本轮取舍 |
| --- | --- | --- |
| `music_cache_*` | 13 | R93 已完成（音乐缓存设置） |
| `music_focus_*` | 27 | **R94 选中**：纯本机音频焦点策略，可在现有 `MediaPlaybackRepository` 中真实落地，不新增权限/Service/在线接口，可用静态测试核对文案与规则 |
| `music_reminder_*` | 18 | 未选：需要定时调度/通知权限/广播组件，受「不新增权限/Service/资产」约束，且难做静态真实验证 |
| `music_import_*` | 16 | 未选：涉及第三方歌单链接/在线解析接口，不接入参考应用在线接口，也不能伪造在线结果 |
| `music_background_*` | 20 | 未选：涉及前台服务/通知渠道/电池优化/厂商自启设置页，平台差异大，且部分检查项依赖真机 |
| `music_status_*` | 25 | 未选：状态栏歌词依赖第三方服务绑定，其余为通用播放错误文案，缺少可离线独立验证的边界 |

R94 选择 `music_focus_*`：把 R94 之前由 Media3 内置 AudioFocusManager 隐式处理的行为改为由自有 `MusicFocusController` 统一管理，并完整移植 27 条文案对应的设置面板。

## 2. 实现清单

### 2.1 新增 `media/MusicFocus.kt`（纯 Kotlin）

- 27 条 `music_focus_*` 中文文案逐字：含 `RESUME_OTHERS_DESC` 的 `%1$d` 模板（Kotlin 写作 `%1\$d`，由 `resumeOthersText(minutes)` 替换为规范化分钟数）。
- 自有面板文案 3 条：`CALLS_LOCKED`（始终开启）、`RESUME_WINDOW`（等待恢复时限）、`DONE`（确定）。
- `MusicFocusReaction { PAUSE, DUCK, IGNORE }`；`MusicFocusMode { MIX, MIX_DUCK, DUCK_OTHERS, PAUSE_OTHERS }`。
- `MusicFocusConfig` 默认值：`mixWithOthers=false`、`duckOthers=false`、`onLoss=PAUSE`、`onDuck=DUCK`、`onTransient=PAUSE`、`duckLevelPercent=20`、`resumeAfterInterruption=true`、`resumeAfterOthers=false`、`resumeOthersWindowMinutes=5`、`pauseOnNoisy=true`（与 R94 前焦点行为对齐）。
- `MusicFocusRules`：
  - `sanitize`：降低音量 5%–80%，等待时限 1–30 分钟；
  - `mode` / `summary` 四态映射；
  - `duckScale`、`duckPercentLabel`、`resumeWindowLabel`、`resumeOthersText`、`reactionLabel`、`reactionOptions`；
  - `shouldPauseOnNoisy`、`shouldResumeAfterInterruption`、`shouldAutoResumeOthers`（要求 `resumeAfterOthers=true`、`pausedAt > 0`、经过时间在 `[0, window*60_000]`）；
  - 预设：`DUCK_PRESETS = [10, 20, 30, 50]`、`RESUME_WINDOW_PRESETS = [1, 3, 5, 10]`、`RESUME_POLL_INTERVAL_MS = 1_000L`。
- `MusicFocusRuntime`：`@Volatile config` 快照与 `update` / `snapshot`。
- 无 Android import、无网络、无参考品牌名。

### 2.2 新增 `media/MusicFocusController.kt`（Android 平台层）

- `MusicFocusCallbacks`：`onFocusPause()`、`onFocusResume()`、`onFocusDuck(scale)`。
- 焦点请求（`AudioFocusRequest`，minSdk 29）：
  - `PAUSE_OTHERS` → `AUDIOFOCUS_GAIN`；
  - `DUCK_OTHERS` / `MIX_DUCK` → `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`（`MIX_DUCK` 申请失败仍允许混音播放）；
  - `MIX` → 不申请焦点并释放旧请求；
  - `setWillPauseWhenDucked(false)`：提示音由本控制器按 `onDuck` 设置处理，不交给系统直接改发 `LOSS_TRANSIENT`；
  - `setOnAudioFocusChangeListener(listener, mainHandler)` 确保回调在主线程。
- 事件状态机：
  - `AUDIOFOCUS_GAIN`：按之前暂停来源判断——通话/短暂打断看 `resumeAfterInterruption`；永久丢失看 `shouldAutoResumeOthers`；用户刚点播放但焦点未授予看 `pendingPlayAfterFocus`；恢复前先恢复 1f 音量。
  - `AUDIOFOCUS_LOSS`：通话 mode 强制暂停；否则按 `onLoss` 执行 PAUSE（放弃焦点，必要时每秒轮询恢复）/ DUCK / IGNORE。
  - `AUDIOFOCUS_LOSS_TRANSIENT`：通话 mode 强制暂停；否则按 `onTransient` 执行。
  - `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`：通话 mode 强制暂停；否则按 `onDuck` 执行。
  - 通话保护：`audioManager.mode` 为 `MODE_IN_CALL` / `MODE_IN_COMMUNICATION` / `MODE_RINGTONE` 时始终暂停。
  - `resumeAfterOthers`：永久丢失且 `onLoss=PAUSE` 时，在 `resumeOthersWindowMinutes` 内每 1 秒检查 `mode == MODE_NORMAL && !isMusicActive`，满足后重新申请焦点并恢复；超时停止轮询并清除播放意图。
  - `onUserPause` / `onUserStop` / `onPlaybackEnded` 清理轮询、duck 与焦点请求；`refresh` 仅在正在出声时按新配置重算，且不会自动恢复已被打断暂停的播放。
  - `onUserPlay` 返回 `allowed && !pausedByLoss && !pausedByInterruption && !pausedByCall`；未获焦点时由仓库保持暂停。

### 2.3 新增 `media/MusicFocusSheet.kt`

- `MusicFocusStore`：`qf_music_focus` 保存 10 个键，容错读取后 `sanitize`；保存后写入 `MusicFocusRuntime`。
- `saveAndApplyMusicFocusConfig`：保存后调用 `AppContainer.from(context).media.refreshMusicFocusPolicy()`。
- `MusicFocusSheet`（`ModalBottomSheet`）：
  - 播放方式：`mixWithOthers` 开关、`duckOthers` 开关、摘要 Surface；
  - 降低后的音量：四档 10/20/30/50%（标题显示当前百分比）；
  - 打断与恢复：三项场景 `onLoss` / `onDuck` / `onTransient`，每项「暂停 / 降低音量 / 照常播放」三选一；
  - 通话时暂停：禁用 `QfSwitch(checked = true, enabled = false)` + 「始终开启」；
  - 打断结束后继续、其他应用停止后继续（描述随等待时限变化）、等待时限四档 1/3/5/10 分钟（仅开启恢复时显示）；
  - 耳机断开时暂停；底部「确定」关闭。
- 每次改动立即保存并应用，不新增依赖。

### 2.4 接线修改

- `data/media/MediaPlaybackRepository.kt`：
  - `init` 加载 `MusicFocusStore` 到 `MusicFocusRuntime`；
  - `exoPlayer` 改 `setAudioAttributes(attrs, false)`，停用 Media3 内置焦点处理；
  - 新增 `focusCallbacks` 与 `focusController`；
  - `onIsPlayingChanged` → `focusController.setPlaying`；`onPlaybackStateChanged(STATE_ENDED)` → `onPlaybackEnded()`；
  - `play()` 先 `focusController.onUserPlay()`，返回 false 时不调用 `exoPlayer.play()`；
  - `pause()` → `onUserPause()`；`stop()` / `release()` → `onUserStop()`；
  - 在线恢复取链成功后先 `focusController.onUserPlay()` 再 `exoPlayer.play()`；
  - 新增 `refreshMusicFocusPolicy()`、`onAudioBecomingNoisy()`、`pauseForFocus()`、`resumeForFocus()`、`applyFocusDuck(scale)`；
  - `applyFocusDuck` 在 `MusicSleepTimer.status.value.active` 时跳过音量写入。
- `domain/MediaRepository.kt`：新增 `refreshMusicFocusPolicy() {}` 与 `onAudioBecomingNoisy() { pause() }` 默认方法。
- `media/MusicPlaybackService.kt`：`ACTION_AUDIO_BECOMING_NOISY` 接收器改调 `media().onAudioBecomingNoisy()`。
- `media/MusicMineScreen.kt`：「偏好与维护」新增「播放方式」入口，底部挂载 `MusicFocusSheet`。
- `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R94` 与公告 `v2_6_music_focus_r94_2026_12_25`，置于 R93 上方。
- `ui/screens/OpenSourceScreen.kt`：置顶 R94 开源参考分组。
- `README.md`：标题改为 `R94 持续增强`，新增 R94 条目与文档链接。
- `tools/test_round323_music_cache.py`：仅把 README 标题正则与 graph-index 统计断言放宽为兼容 R94+（与 R92 测试兼容 R93+ 的既有做法一致）。

## 3. 关键行为与边界

1. **默认兼容**：默认配置等价于旧 Media3 内置焦点行为（独占、短暂打断暂停并自动恢复、提示音降低到 20%、耳机断开暂停、其他应用停止不自动恢复）。
2. **四态摘要**：`(mixWithOthers, duckOthers)` 组合分别映射 `SUMMARY_PAUSE / SUMMARY_DUCK / SUMMARY_MIX / SUMMARY_MIX_DUCK`。
3. **通话始终暂停**：`AudioManager.mode` 命中来电/通话/响铃时即使 `onTransient=IGNORE` 或 `onDuck=IGNORE` 也暂停；但设备若未设置 mode，则按对应场景设置处理（已在变更日志与 README 注明）。
4. **其他应用停止恢复**：只在 `onLoss=PAUSE` 且 `resumeAfterOthers=true` 时启用；每 1 秒轮询，最长 `resumeOthersWindowMinutes`；轮询只在 `mode == MODE_NORMAL` 且 `isMusicActive == false` 时重新申请焦点。
5. **duck 音量**：降到 `duckLevelPercent%`，焦点恢复或重新播放时恢复 1f；睡眠渐弱进行中不写 `player.volume`，避免与 `MusicSleepTimer` 互相覆盖。
6. **设置刷新**：保存后只对正在出声的播放重算焦点请求；缓冲中/暂停时在下次播放或恢复应用；修改设置本身不会自动恢复已暂停的播放。
7. **不新增**：未新增工具（125 项）、依赖、权限、Service、资产、路由、Room schema；未修改 Manifest / Gradle；版本保持 2.6 / 26；未复制 APK 内代码或资源。

## 4. 静态验证

- 新增 `tools/test_round324_music_focus.py`：
  - 27 条文案逐字（含 `%1$d` 模板、转义与替换结果）；
  - Python 镜像：默认配置、sanitize 边界、4 种 mode/summary、duckScale、标签、`shouldAutoResumeOthers` 边界（未开启/时刻为 0/刚好到时限/超时 1ms/跨负值）；
  - `MusicFocus.kt` 必须含有的类型、函数、常量；禁止 Android import 与参考品牌名；
  - `MusicFocusController.kt`：`AudioFocusRequest`、三种 gain、`setWillPauseWhenDucked(false)`、`requestAudioFocus`、`abandonAudioFocusRequest`、三类 `AUDIOFOCUS_LOSS*`、三种通话 mode、`isMusicActive`、`postDelayed`、各类回调；
  - `MusicFocusSheet.kt`：`qf_music_focus` 全部键、`MusicFocusStore`、`saveAndApplyMusicFocusConfig`、`refreshMusicFocusPolicy`、面板全部文案引用与禁用开关；
  - 仓库/接口/服务/我的页接线：`setAudioAttributes(attrs, false)` 且不存在 `setAudioAttributes(attrs, true)`、`onUserPlay/onUserPause/onUserStop/onPlaybackEnded/setPlaying/refresh`、`onAudioBecomingNoisy`、睡眠渐弱保护、网络恢复焦点门控、`MusicFocusSheet(onDismiss` 入口；
  - 文档/公告/开源/README/版本/工具数/Manifest/Gradle/括号配平/长程节点。
- 回归：R93–R88 音乐静态测试全部通过（R93 测试已做 R94+ 兼容更新）。
- 未运行 Gradle、未编译、未真机、未使用平台浏览器；`AudioFocusRequest` 等 API 按 Android 官方公开签名静态核对，仍需授权编译与真机验证。

## 5. 限制与待真机验证

- **未编译**：`AudioFocusRequest.Builder.setOnAudioFocusChangeListener(listener, handler)`、`requestAudioFocus(AudioFocusRequest)`、`abandonAudioFocusRequest`、`AudioManager.mode` / `isMusicActive` 属性访问与 Media3 `setAudioAttributes(attrs, false)` 均未运行 Gradle 验证。
- **厂商差异**：部分 OEM 对 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`、`isMusicActive` 和通话 `mode` 的实现可能不同；`isMusicActive` 只能判断音乐用途，无法识别所有非音乐打断。
- **轮询延迟**：其他应用停止后最多约 1 秒检测到并恢复；等待时限从暂停时刻起算，超时后不恢复。
- **睡眠渐弱**：渐弱期间不叠加 duck；暂停/照常播放仍生效。
- **设置刷新**：修改设置不会自动恢复已被打断暂停的播放；缓冲中/暂停时在下次播放/恢复应用。
- **通话保护**：依赖系统设置 `AudioManager.mode`；若设备不设置，来电/通话将按「短暂打断」设置处理。

## 6. 交付与复现

- 复现：`cd /home/user/Doubao/chats/38458298403296514/src && python3 tools/test_round324_music_focus.py`
- 回归：`test_round323_music_cache.py` → `test_round318_music_report.py`
- 长程：`/home/user/.local/bin/lh validate`；`长任务门禁.py --project .../.long-horizon --can-stop --json`
- 文档：`CHANGELOG_v2.6_R94.md`、本报告、`README.md`、`AppVersion.kt`、`OpenSourceScreen.kt`、经验 `qingfeng-toolbox-r94-music-focus.md`