# ROUND319 · R89 Voyage 1.1.5 睡眠定时增强（渐弱 / 结束前提醒 / 延长与重新定时）移植报告

日期：2026-12-25
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`（`music_sleep_*`，第 7657–7669 行，**实读 13 条**）

> 合规声明：按用户长期约束，**本轮未运行 Gradle 编译 / 单测 / 打包**，未安装真机 / 模拟器，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源，未调用 Voyage 在线接口，未新增工具（工具中心仍 125 项）、依赖、权限、Service 或资产；静态核对不能替代编译与真机验收。

## 一、目标与依据

用户给出「继续下一步开发」后，R89 接续 R88 的 Voyage 1.1.5 功能移植路线。基于本轮实读 `music_*` 分组与原代码现状，候选比较：

| 候选组 | 中文条数 | 评估 |
|---|---:|---|
| `music_sleep_*` | 13 | 现有 `MusicSleepTimer` 仅固定 20 秒渐弱、选项式「定时关闭」，无渐弱时长/结束前提醒/延长/重新定时/结束时刻显示；升级范围集中在计时器与播放页定时面板，纯本地、无新权限/Service/依赖、不改工具数，**本轮选定** |
| `music_queues_*` | 21 | 多播放列表（新建/复制/切换/重命名/删除）需深改播放队列持久化与多处入口，未编译条件下接线范围与回归风险更大 |
| `music_dislike_*` / `music_feedback_*` / `music_taste_*` | 27 | R86 已有部分同类不感兴趣反馈，需与每日推荐模型统一整合，范围较分散 |
| `music_reminder_*` | 18 | 需要定时提醒能力，现有约束不宜新增 AlarmManager / WorkManager / Service / 权限 |
| `music_sound_effect_*` / `music_mix_*` | 较多 | 需要真实音频 DSP 或双播放器同步，未编译条件下风险高 |

### Voyage 1.1.5 `music_sleep_*` 13 条逐项落地（第 7657–7669 行）

| Voyage key | 中文文案（实读） | 清风 R89 落地 |
|---|---|---|
| `music_sleep_cancel` | 取消定时 | `MusicSleepText.CANCEL`，进行中面板取消按钮；`applySleep(0)` 取消计时并撤回提醒 |
| `music_sleep_duration` | 时长 | `MusicSleepText.DURATION`，未开启时选择器标题 / 进行中摘要与延长区标题 |
| `music_sleep_ends_at` | `%1$s 停止播放` | `MusicSleepText.ENDS_AT`，`MusicSleep.endAtLabel()` 生成「HH:mm 停止播放」，用于进行中摘要与开始/延长提示 |
| `music_sleep_extend` | `延长 %1$d 分钟` | `MusicSleepText.EXTEND`，`MusicSleepText.extend()` 生成 5 / 10 / 20 / 30 分钟按钮文案 |
| `music_sleep_fade` | 渐弱停止 | `MusicSleepText.FADE`，未开启时渐弱设置标题 |
| `music_sleep_fade_desc` | 结束前逐渐降低音量 | `MusicSleepText.FADE_DESC`，面板说明 |
| `music_sleep_fade_length` | 渐弱时长 | `MusicSleepText.FADE_LENGTH`，渐弱选项标签与进行中摘要 |
| `music_sleep_restart` | 重新定时 | `MusicSleepText.RESTART`，`MusicSleepTimer.restart(context, media, config)` 以完整时长重新开始 |
| `music_sleep_start` | 开始定时 | `MusicSleepText.START`，未开启面板主按钮 |
| `music_sleep_title` | 睡眠定时 | `MusicSleepText.TITLE`，面板标题与「更多」面板快捷区标题；提醒通知标题 |
| `music_sleep_warn` | 结束前提醒 | `MusicSleepText.WARN`，提醒设置标题与进行中摘要 |
| `music_sleep_warn_off` | 不提醒 | `MusicSleepText.WARN_OFF`，提醒选项 0 分钟标签 |
| `music_sleep_warn_off_short` | 关 | `MusicSleepText.WARN_OFF_SHORT`，渐弱 0 秒短标签与「更多」快捷区「关」档位、进行中提醒摘要短标签 |

- 说明：本轮实读为 **13 条**；英文资源同组 13 条（8026–8038 行）语义一致。文案模板的 `$` 在 Kotlin 字符串中已用 `\$` 转义，运行时字符串与 Voyage 原文一致。
- 补充自有文案（非 Voyage 键）：`睡眠定时将在 %1$d 分钟后结束播放`（播放页提示/通知正文）、`渐弱与提醒设置`（更多面板入口）、单位 `分钟` / `秒`、通知标题 `睡眠定时`、通知渠道 `media_playback`（复用既有）。

### 明确非目标

- 不运行 Gradle、不使用平台浏览器、不复制 Voyage APK 代码/资源、不调用 Voyage 在线接口。
- 不新增工具/路由/依赖/权限/Service/资产/Manifest 组件；不改版本 2.6 / 26。
- 不改电台页、清风影厅、在线影厅各自的定时关闭逻辑；不改 `MediaPlaybackRepository` 对 `MusicSleepTimer.cancel(this)` 的现有调用。
- 不做系统闹钟/WorkManager 级跨进程持久定时，不做音频渐弱曲线自定义，不做独立提醒设置页。

## 二、实现的架构与交互

### 1. `media/MusicSleep.kt`（新增，132 行，纯 Kotlin）

- `MusicSleepText`：13 条 `music_sleep_*` 文案 + 自有补充文案；`endsAt` / `extend` / `warning` 用 `String.format(Locale.ROOT, template, ...)` 保留原始占位符。
- `MusicSleepConfig(durationMinutes = 30, fadeSeconds = 20, warnMinutes = 1)` + `sanitized()`：
  - 时长 clamp `1..240` 分钟；渐弱 clamp `0..120` 秒且不超过 `durationMinutes * 60`；提醒 clamp `0..60` 分钟且不超过 `durationMinutes`。
- `MusicSleepStatus(active, config, endAtMs, totalMinutes, warned)`。
- `MusicSleep` 常量与选项：`DURATION_OPTIONS = [10,20,30,45,60,90]`、`FADE_OPTIONS = [0,10,20,30,60]`、`WARN_OPTIONS = [0,1,3,5]`、`EXTEND_OPTIONS = [5,10,20,30]`；`MAX_TOTAL_MINUTES = 1440`。
- 纯函数：
  - `endAtMs(startAtMs, durationMinutes)`；
  - `remainingMs(endAtMs, nowMs) = (endAt - now).coerceAtLeast(0)`；
  - `extended(endAtMs, totalMinutes, minutes)`：非正分钟不变；否则新增 `min(minutes, 240, 1440 - oldTotal)` 分钟，返回新 `(endAtMs, totalMinutes)`；达到 24 小时上限后不再增加；
  - `effectiveFadeMs(fadeSeconds, durationMinutes) = min(fadeClamp * 1000, totalMs)`；
  - `shouldWarn(remainingMs, warnMinutes, alreadyWarned)`：仅未提醒、`warnMinutes > 0`、`remaining > 0` 且 `remaining <= warnMinutes * 60_000`；
  - `fadeVolume(remainingMs, fadeMs)`：`fadeMs <= 0` 返回 1f，否则 `remaining / fadeMs` 夹紧 0–1（线性渐弱）；
  - `tickDelayMs(remainingMs, fadeMs)`：渐弱窗口内最多 100ms、之外最多 1000ms，最少 1ms；
  - `formatClock(endAtMs, zone)` `HH:mm`、`endAtLabel`、`durationLabel`、`fadeLabel`、`warnLabel`、`warnLabelShort`。
- 无 Android import、无网络、无参考品牌名。

### 2. `media/MusicSleepTimer.kt`（重写，228 行）

- `MusicSleepStore`：SharedPreferences `qf_music_sleep_v1`，键 `duration_minutes` / `fade_seconds` / `warn_minutes`；`load` 缺省值 30 / 20 / 1 并经 `sanitize`，`save` 经 `sanitized()` 后写入并返回安全配置。
- 单例状态：
  - 保留 `activeMinutes: StateFlow<Int>`（活动时为含延长的总分钟数，未开启 0）；
  - 新增 `status: StateFlow<MusicSleepStatus>`；
  - 新增 `warningMinutes: StateFlow<Int?>`；
  - `@Volatile endAtMs` 供协程循环动态读取延长后的结束时间；`@Volatile appContext` 仅保存 `applicationContext`，用于无 context 的 `cancel(media)` 撤回提醒通知。
- API：
  - 保留旧 `start(media, minutes)`（折合 20 秒渐弱、不提醒、无通知上下文）；
  - 新 `start(context, media, config)`：`sanitized()` → `stopInternal` → 计算并同步 `endAtMs`/`status`/`activeMinutes` → 音量 1f → Main 协程启动 `runTimer`；
  - `restart(context, media, config)`：等价于以完整配置从现在重新开始；
  - `extend(media, minutes): Boolean`：未开启 / 达到上限返回 false；成功时后移 `endAtMs`、更新 `totalMinutes`、重置 `warned=false`、清空 `warningMinutes` 并撤回旧提醒通知；
  - `cancel(media: MediaRepository?)`：取消协程、音量 1f、撤回提醒通知、`activeMinutes=0`、`warningMinutes=null`、保留上次 `config` 的未激活状态。
- `runTimer` 协程：
  - 每轮 `now = System.currentTimeMillis()`，动态读 `endAtMs`；`remaining <= 0` 结束；
  - 触发提醒：`shouldWarn` 为真 → `status.warned=true`、`warningMinutes=config.warnMinutes`、`postWarning`；
  - 渐弱：`fadeMs <= 0` 保持音量 1f；否则当 `now < endAtMs - fadeMs` 音量 1f（延长后从渐弱窗口回到等待期会恢复音量），进入窗口后 `fadeVolume(remaining, fadeMs)`；
  - `delay(tickDelayMs(remaining, fadeMs))`；
  - 到点 `media.pause()`、音量恢复 1f、撤回提醒、重置状态/结束时间/context/job。
- 结束前提醒：
  - 先写 `warningMinutes`，`MediaPlayerScreen` 通过 `LaunchedEffect` 展示消息；
  - 仅当 Android 13+ 已授予 `POST_NOTIFICATIONS`（`ContextCompat.checkSelfPermission` 判断；未授权静默返回，不申请新权限）时，调用既有 `MusicPlaybackService.ensureChannel(ctx)` 后向 `media_playback` 渠道发普通通知（固定 ID `1002`、`R.drawable.ic_notify_music`、`PendingIntent` 打开应用、`setAutoCancel(true)` / `setOnlyAlertOnce(true)`）；`cancelWarning` 在开始/取消/延长/完成时移除该通知；
  - 未新增 `AlarmManager` / `WorkManager` / `BroadcastReceiver` / Service / 权限。

### 3. `media/MusicSleepSheet.kt`（新增，267 行）

- `ModalBottomSheet`（`QfPopupDefaults.sheetShape`），`MusicSleepSheet(status, initialConfig, onStart, onExtend, onRestart, onCancel, onDismiss)`。
- 未激活态：
  - 说明行 `MusicSleepText.FADE_DESC`；
  - 「时长」3 列网格（`MusicSleep.DURATION_OPTIONS`，`10/20/30/45/60/90 分钟`）；
  - 「渐弱停止」+ 说明 + 「渐弱时长 · 当前值」；3 列网格 `关 / 10 秒 / 20 秒 / 30 秒 / 60 秒`；
  - 「结束前提醒」2 列网格 `不提醒 / 1 分钟 / 3 分钟 / 5 分钟`；
  - 主按钮「开始定时」：`onStart(MusicSleepConfig(duration, fade, warn).sanitized())`。
- 进行中态：
  - 摘要卡：`MusicSleep.endAtLabel(status.endAtMs)`（「HH:mm 停止播放」）+ 时长（含延长后的总分钟）+ 渐弱时长 + 结束前提醒（短标签 `关`）；
  - 「时长」下方的延长网格 `延长 5 / 10 / 20 / 30 分钟`；
  - 「重新定时」「取消定时」两个按钮。
- `SleepChoiceGrid` 用 `Column + Row + TextButton + Spacer(weight)` 实现等宽网格，不依赖 `FlowRow` 等实验 API。

### 4. `media/MediaPlayerScreen.kt`（修改）

- 状态：保留 `sleepActiveMinutes`；新增 `sleepStatus`、`sleepWarningMinutes`、`sleepConfig`（`MusicSleepStore.load(context)`）；`LaunchedEffect(sleepWarningMinutes)` 展示 `MusicSleepText.warning(minutes)` 约 3.5 秒。
- 函数：
  - `startSleep(config)`：`MusicSleepStore.save(context, config)` → 更新 `sleepConfig` → `MusicSleepTimer.start(context, container.media, safe)` → 顶部消息条显示 `MusicSleep.endAtLabel(status.endAtMs)`；
  - `applySleep(minutes)`：0 → `cancel(container.media)` + 「已取消睡眠定时」；>0 → 用当前 `sleepConfig` 的渐弱/提醒配置启动所选分钟；
  - `extendSleep(minutes)`：调用 `MusicSleepTimer.extend`，成功后显示新的「HH:mm 停止播放」。
- 底部「定时」入口：打开 `MusicSleepSheet`（替换旧 `TimerSheet` 并删除旧函数）；`onStart` / `onExtend` / `onRestart` / `onCancel` 分别接线；旧 `TimerSheet` 与 `MusicSleepTimer.start(container.media, minutes)` 在播放页不再存在。
- 「更多」`AdjustSheet`：新增 `onOpenSleepSettings` 回调（关闭更多面板并打开睡眠定时面板）；「睡眠定时」标题、快捷 `0 + 10/20/30/45/60` 档位、新增「渐弱与提醒设置」按钮；顶部说明改为「倍速播放与睡眠定时」。

### 5. 文档与公告

- `core/AppVersion.kt`：`ANNOUNCEMENT_BODY_2026_12_25_R89` 与公告 `v2_6_music_sleep_r89_2026_12_25` 置顶于 R88 前；公告内模板占位符已转义。
- `ui/screens/OpenSourceScreen.kt`：置顶 R89 分组，列 `music_sleep_*` 13 条与不联网、无新增权限/Service/依赖说明。
- `README.md`：标题改 R89，新增 R89 条目（位于 R88 前）；保留 R88/R87 文档链接。
- `CHANGELOG_v2.6_R89.md` 与本报告；经验文件；`.long-horizon` 四节点。
- `tools/test_round318_music_report.py`：README 标题断言改为 `R(8[8-9]|9\d+)` 正则，允许后续 R89 标题且仍锁 v2.6 / versionCode 26。

## 三、限制与风险

- 未运行 Gradle 编译 / 单测 / 打包、未真机 / 模拟器、未使用平台浏览器；Kotlin/Compose 类型与生命周期、协程取消竞态、通知权限和厂商通知栏表现均为静态核对，静态测试无法替代编译与真机验收。
- 提醒通知依赖已授予的 `POST_NOTIFICATIONS`：无权限时不弹系统授权、不发通知，只在播放页前台显示消息；通知复用 `media_playback` 渠道（既有渠道重要性为 LOW），是否响铃/振动取决于系统与用户对该渠道的设置，不保证强提醒。
- 定时器为进程内协程：进程被系统回收或强行停止后计时丢失，没有 AlarmManager / WorkManager 兜底；播放期间由既有前台播放服务保活，暂停后若进程被杀同样失效。
- 仅升级 `MediaPlayerScreen` 的音乐睡眠定时；电台、影厅、在线影厅各自定时逻辑保持不变；「更多」面板快捷档位会沿用上次保存的渐弱/提醒配置。
- 「重新定时」使用 `sleepConfig` 中保存的原始时长/渐弱/提醒；「延长」后的总分钟只存在当前定时状态中，不写回配置作为下次默认时长。
- 边界：时长 1–240 分钟；渐弱 0–120 秒且 ≤ 总时长；提醒 0–60 分钟且 ≤ 总时长；多次延长封顶 1440 分钟（24 小时），封顶后延长无效。界面选项只在常用范围（时长 10–90、渐弱 0–60 秒、提醒 0–5 分钟、延长 5–30 分钟），极端值仅 API/存储层可设。
- 「结束前提醒」只触发一次；延长会重置已提醒标记，若距新结束时间仍 ≤ 提醒阈值，会再次提醒。状态栏通知使用固定 ID `1002` 与 `setOnlyAlertOnce(true)`，连续更新时可能不重复提示。
- `HH:mm 停止播放` 用设备本地时区格式化；系统时间被手动修改时显示可能变化，计时等待由 `delay` 驱动，不保证与墙钟完全同步。
- 旧重载 `start(media, minutes)` 保留 20 秒渐弱、不提醒、无通知上下文的行为，仅用于兼容，播放页 UI 走新重载。
- 新增 Kotlin 文件中未出现参考品牌名；`MusicSleepText` 的模板占位符用 `\$` 转义后运行时与原文一致，但字符串源码字面量包含反斜杠，静态检索需按转义后形式核对。

## 四、校验记录

- `tools/test_round319_music_sleep.py`：
  - 实读 Voyage 1.1.5 `music_sleep_*` 13 条中文串（7657–7669 行）逐条对照 `MusicSleepText`；
  - 纯函数 Python 镜像：配置清洗、结束时间、剩余时间、延长与 24 小时封顶、渐弱边界、提醒条件、线性音量、采样间隔、时段/文案格式化、延长前后渐弱恢复、单次提醒状态机；
  - 静态契约：`MusicSleep.kt` 无 Android/网络；`MusicSleepTimer.kt` 本机存储键、状态流、逐轮动态结束时间、提醒通知 `POST_NOTIFICATIONS` 守卫且无 AlarmManager/WorkManager/Receiver；`MusicSleepSheet.kt` 全部面板元素；`MediaPlayerScreen.kt` 新入口、旧 `TimerSheet` 删除、快捷区与设置切换；
  - 文档 / 公告顺序 / 开源分组 / README / 版本 2.6/26 / 工具数 125 / Manifest 无新增组件 / Kotlin 词法括号配平。
- 回归：`tools/test_round318_music_report.py`（README 标题放宽 R88+）、`tools/test_round317_lyrics_offset.py`、`tools/test_round316_music_daily_picks.py`、`tools/test_round315_radio_voyage.py`。
- 长程：`lh validate`、`长任务门禁.py --project ... --can-stop --json`、`校验索引.py`、项目根 `.tmp` 检查；仅提交 `.long-horizon/`。
- 未做：Gradle 编译 / 单元测试 / 打包、真机或模拟器、平台浏览器、真实通知权限与通知栏验收、系统时间跳变验证。