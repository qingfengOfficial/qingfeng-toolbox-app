# 清风工具箱 v2.6 — R94 播放方式（与其他应用一起播放 / 打断与恢复）

- 日期：2026-12-25
- 版本：2.6 / versionCode 26（不变）
- 工具中心：125 项（不变）
- 类型：参考 Voyage 1.1.5 `music_focus_*` 27 条中文文案语义，自有 Kotlin/Compose 实现；未复制 APK 代码或资源
- 验证状态：未编译 / 未打包（未运行 Gradle 编译 / 单测），未真机安装，未使用平台浏览器；仅静态测试与回归

## 新增文件

- `app/src/main/java/com/toolbox/allinone/media/MusicFocus.kt`（纯 Kotlin，无 Android import）：
  - `MusicFocusText`：`music_focus_*` 27 条中文文案逐字落地（24 条静态 + `RESUME_OTHERS_DESC` 1 条 `%1$d` 模板）；另补充「始终开启」「等待恢复时限」「确定」3 条自有面板文案。
  - `MusicFocusReaction`：`PAUSE` / `DUCK` / `IGNORE`（暂停 / 降低音量 / 照常播放）。
  - `MusicFocusMode`：`MIX` / `MIX_DUCK` / `DUCK_OTHERS` / `PAUSE_OTHERS`，由 `mixWithOthers` 与 `duckOthers` 组合得出。
  - `MusicFocusConfig`：默认 `mixWithOthers=false`、`duckOthers=false`、`onLoss=PAUSE`、`onDuck=DUCK`、`onTransient=PAUSE`、`duckLevelPercent=20`、`resumeAfterInterruption=true`、`resumeAfterOthers=false`、`resumeOthersWindowMinutes=5`、`pauseOnNoisy=true`；保持 R94 之前的焦点行为。
  - `MusicFocusRules`：`sanitize`（降低音量 5%–80%、等待时限 1–30 分钟）、`mode`、`summary`（4 种摘要）、`duckScale`、`duckPercentLabel`、`resumeWindowLabel`、`resumeOthersText`、`reactionLabel`、`reactionOptions`、`shouldPauseOnNoisy`、`shouldResumeAfterInterruption`、`shouldAutoResumeOthers`；预设 `DUCK_PRESETS = 10/20/30/50`、`RESUME_WINDOW_PRESETS = 1/3/5/10`，轮询间隔 `1_000 ms`。
  - `MusicFocusRuntime`：`@Volatile config` 进程内快照，`update` 自动 sanitize。
- `app/src/main/java/com/toolbox/allinone/media/MusicFocusController.kt`（Android 平台层）：
  - `MusicFocusCallbacks`（`onFocusPause` / `onFocusResume` / `onFocusDuck(scale)`）与 `MusicFocusController`。
  - 关闭 Media3 内置焦点处理（`setAudioAttributes(attrs, false)`）后统一使用 `AudioManager.requestAudioFocus(AudioFocusRequest)`：`PAUSE_OTHERS → AUDIOFOCUS_GAIN`，`DUCK_OTHERS / MIX_DUCK → AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`，`MIX → 不申请焦点`；`setWillPauseWhenDucked(false)` 让系统把提示音事件交给本控制器按 `onDuck` 设置处理。
  - 处理 `AUDIOFOCUS_LOSS`（其他应用开始播放）、`AUDIOFOCUS_LOSS_TRANSIENT`（短暂打断）、`AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`（提示音）三类事件，分别执行暂停 / 降低音量 / 照常播放。
  - 通话保护：`AudioManager.mode` 为 `MODE_IN_CALL` / `MODE_IN_COMMUNICATION` / `MODE_RINGTONE` 时始终暂停，不受「照常播放」影响。
  - `AUDIOFOCUS_GAIN` 后按 `resumeAfterInterruption` 恢复短暂打断/通话暂停；永久丢失焦点且 `resumeAfterOthers=true` 时，在等待时限内每 1 秒轮询 `AudioManager.mode` 与 `isMusicActive`，其他应用停止后重新申请焦点并恢复。
  - `onUserPlay` / `onUserPause` / `onUserStop` / `onPlaybackEnded` / `refresh` / `setPlaying`；`onUserPlay` 返回 false 时调用方不得启动播放，焦点恢复后再由回调继续。
- `app/src/main/java/com/toolbox/allinone/media/MusicFocusSheet.kt`：
  - `MusicFocusStore`：本机 `qf_music_focus` 保存 10 个配置键（`mix_with_others`、`duck_others`、`on_loss`、`on_duck`、`on_transient`、`duck_level_percent`、`resume_after_interruption`、`resume_after_others`、`resume_others_window_minutes`、`pause_on_noisy`），读取时容错并 `sanitize`。
  - `saveAndApplyMusicFocusConfig`：保存后调用 `media.refreshMusicFocusPolicy()` 立即生效并返回新配置。
  - `MusicFocusSheet`：`ModalBottomSheet` 面板，包含播放方式两个开关与摘要卡、降低后的音量四档、三项打断响应（暂停 / 降低音量 / 照常播放）、通话时暂停（禁用开关 + 「始终开启」）、打断结束后继续、其他应用停止后继续与等待时限、耳机断开时暂停；每次改动立即保存并应用，底部「确定」关闭。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`：
  - `init` 读取 `MusicFocusStore.load` 写入 `MusicFocusRuntime`。
  - `exoPlayer` 改为 `setAudioAttributes(attrs, false)`，由 `MusicFocusController` 管理焦点；新增 `focusCallbacks` 与私有 `pauseForFocus()` / `resumeForFocus()` / `applyFocusDuck(scale)`。
  - `play()` 先 `focusController.onUserPlay()`，未获焦点时保持暂停并返回；`pause()` 调 `onUserPause()`；`stop()` / `release()` 调 `onUserStop()`；`onPlaybackStateChanged(STATE_ENDED)` 调 `onPlaybackEnded()`；`onIsPlayingChanged` 同步 `setPlaying`；网络恢复取链成功后同样先申请焦点再 `exoPlayer.play()`。
  - 新增 `refreshMusicFocusPolicy()` 与 `onAudioBecomingNoisy()`（按 `pauseOnNoisy` 决定暂停或继续）。
  - `applyFocusDuck` 在 `MusicSleepTimer.status.value.active` 时跳过音量写入，避免睡眠渐弱与焦点降低互相覆盖。
- `app/src/main/java/com/toolbox/allinone/domain/MediaRepository.kt`：新增 `refreshMusicFocusPolicy() {}` 与 `onAudioBecomingNoisy() { pause() }` 默认方法。
- `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackService.kt`：耳机拔出/蓝牙断开接收器改调 `media().onAudioBecomingNoisy()`，由播放仓库按设置决定是否暂停。
- `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt`：「我的 → 偏好与维护」新增「播放方式」入口（与其他应用一起播放、打断与恢复），打开 `MusicFocusSheet`。
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`、`ui/screens/OpenSourceScreen.kt`、`README.md`：新增 R94 公告（`v2_6_music_focus_r94_2026_12_25`）、开源参考分组与当前版本条目。

## 文案映射（Voyage 1.1.5 `music_focus_*`，27 条）

| 键 | 中文 | 使用位置 |
| --- | --- | --- |
| `music_focus_title` | 与其他应用一起播放 | 面板标题 |
| `music_focus_mode` | 播放方式 | 播放方式区标题 |
| `music_focus_mix` | 与其他应用一起播放 | 开关标题 |
| `music_focus_mix_desc` | 不打断其他应用的声音，两边同时播放 | 开关描述 |
| `music_focus_duck_others` | 降低其他应用的音量 | 开关标题 |
| `music_focus_duck_others_desc` | 播放时请系统调低其他应用的声音 | 开关描述 |
| `music_focus_summary_mix` | 与其他应用同时播放 | 播放方式摘要（混音） |
| `music_focus_summary_duck` | 其他应用播放时降低音量 | 播放方式摘要（降低其他应用） |
| `music_focus_summary_pause` | 其他应用播放时暂停 | 播放方式摘要（独占） |
| `music_focus_summary_mix_duck` | 同时播放，并降低其他应用的音量 | 播放方式摘要（混音 + 降低其他应用） |
| `music_focus_interruptions` | 打断与恢复 | 打断区标题 |
| `music_focus_others` | 其他应用发声时 | 打断区副标题 |
| `music_focus_on_loss` | 其他应用开始播放 | 第一项打断场景 |
| `music_focus_on_duck` | 提示音（通知、消息） | 第二项打断场景 |
| `music_focus_on_transient` | 短暂打断（导航播报、语音消息） | 第三项打断场景 |
| `music_focus_action_pause` | 暂停 | 打断响应选项 |
| `music_focus_action_duck` | 降低音量 | 打断响应选项 |
| `music_focus_action_ignore` | 照常播放 | 打断响应选项 |
| `music_focus_duck_level` | 降低后的音量 | 音量区标题（附当前百分比） |
| `music_focus_calls` | 通话时暂停 | 通话保护行标题 |
| `music_focus_calls_desc` | 来电响铃、电话与网络语音通话期间始终暂停 | 通话保护行描述 |
| `music_focus_resume` | 打断结束后继续 | 开关标题 |
| `music_focus_resume_desc` | 短暂打断或通话结束后自动继续播放 | 开关描述 |
| `music_focus_resume_others` | 其他应用停止后继续 | 开关标题 |
| `music_focus_resume_others_desc` | 因其他应用播放而暂停后，它在 %1$d 分钟内停止时继续播放 | 开关描述（按当前等待时限替换） |
| `music_focus_noisy` | 耳机断开时暂停 | 开关标题 |
| `music_focus_noisy_desc` | 拔出有线耳机或蓝牙断开时暂停，避免外放 | 开关描述 |

模板在 Kotlin 中写 `%1\$d`；`MusicFocusRules.resumeOthersText(minutes)` 把它替换为规范化后的分钟数。

## 行为与边界

- 默认配置保持旧行为：请求独占焦点（`AUDIOFOCUS_GAIN`）、短暂打断/提示音时按旧逻辑暂停/降低音量（20%）、打断后恢复、其他应用停止不自动恢复、耳机断开暂停；配置存本机 `qf_music_focus`，不新增权限/Service/依赖/资产/路由。
- 播放方式对应关系：
  - `mixWithOthers=false, duckOthers=false` → 摘要「其他应用播放时暂停」，申请 `AUDIOFOCUS_GAIN`；
  - `mixWithOthers=false, duckOthers=true` → 摘要「其他应用播放时降低音量」，申请 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`；
  - `mixWithOthers=true, duckOthers=false` → 摘要「与其他应用同时播放」，不申请焦点；
  - `mixWithOthers=true, duckOthers=true` → 摘要「同时播放，并降低其他应用的音量」，申请 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`（申请失败仍允许混音播放）。
- 打断响应：`PAUSE` 暂停并等待/轮询恢复；`DUCK` 将播放器音量降到 `duckLevelPercent%`，焦点恢复或重新播放时恢复 1f；`IGNORE` 保持当前音量继续播放。通话/响铃期间始终暂停，`onDuck/onTransient` 的「照常播放」不覆盖通话保护。
- 「打断结束后继续」作用于 `LOSS_TRANSIENT` 与通话暂停；关闭后收到 `AUDIOFOCUS_GAIN` 仍保持暂停，需用户手动继续。「其他应用停止后继续」作用于 `AUDIOFOCUS_LOSS` 且 `onLoss=PAUSE`：在等待时限内每秒检查 `AudioManager.mode == MODE_NORMAL` 且 `isMusicActive == false`，满足后重新申请焦点并恢复；超时不再恢复，需用户手动继续。
- 通话判定依赖系统 `AudioManager.mode` 的 `MODE_IN_CALL / MODE_IN_COMMUNICATION / MODE_RINGTONE`；若设备/OEM 不设置该 mode，则回落到「短暂打断」设置（默认暂停）。
- 睡眠渐弱期间（`MusicSleepTimer.status.value.active`）不叠加焦点降低音量，暂停/照常播放仍生效，避免两个流程同时写 `player.volume` 互相覆盖。
- 设置保存后对正在出声的播放立即重算焦点请求；缓冲中或已暂停时在下次开始/恢复时应用；修改设置本身不会自动恢复已被打断暂停的播放。
- 焦点暂停不清空队列、不重置播放进度，网络恢复取链成功后也先申请焦点再开始播放；队列自然播完释放焦点。
- `AudioManager.isMusicActive` 只能判断“是否有音乐播放中”，对非音乐用途（通话/提示音）依赖 `mode` 与系统焦点事件；不同厂商焦点策略可能存在差异。
- 未新增工具（125 项）、未新增依赖/权限/Service/资产，未修改 Manifest / Gradle / 路由 / Room schema；版本保持 2.6 / 26；未复制 APK 内代码或资源。

## 验证与风险

- `tools/test_round324_music_focus.py`：27 条文案逐字、Python 镜像规则（默认值、sanitize、4 种 mode/summary、降低音量比例、等待时限与恢复判定、摘要与标签）、模型/控制器/面板/仓库/服务/我的页契约、文档/公告/开源/README/版本/工具数/Manifest/Gradle、括号配平与长程节点检查。
- 回归：`test_round323_music_cache.py`、`test_round322_music_queue_panel.py`、`test_round321_music_playlists.py`、`test_round320_music_queues.py`、`test_round319_music_sleep.py`、`test_round318_music_report.py`。
- 编译风险：`AudioFocusRequest.Builder.setOnAudioFocusChangeListener(listener, handler)`、`requestAudioFocus(AudioFocusRequest)`、`abandonAudioFocusRequest`、`AudioManager.mode` / `isMusicActive` 与 `setAudioAttributes(attrs, false)` 为 Android API 26+/Media3 公开 API，按文档静态核对，尚未经 Gradle 编译验证，需授权后实测。
- 真机风险：系统是否把来电/通话/响铃映射到 `AudioManager.mode`、各 OEM 对 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` 与 `isMusicActive` 的实现差异、轮询恢复的延迟（最多约 1 秒）均需真机验证。
- 长程：`lh validate`、`长任务门禁.py --can-stop --json`、`校验索引.py`；详见 `reports/ROUND324_R94_VOYAGE_MUSIC_FOCUS_20261225.md`。

## 文档

- 本文件：`CHANGELOG_v2.6_R94.md`；开发报告：`reports/ROUND324_R94_VOYAGE_MUSIC_FOCUS_20261225.md`；经验：`qingfeng-toolbox-r94-music-focus.md`。