# ROUND320 · R90 Voyage 1.1.5 播放列表（多播放队列管理）移植报告

日期：2026-12-25
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`（`music_queues_*`，第 7454–7474 行，**实读 21 条**）

> 合规声明：按用户长期约束，**本轮未运行 Gradle 编译 / 单测 / 打包**，未安装真机 / 模拟器，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源，未调用 Voyage 在线接口，未新增工具（工具中心仍 125 项）、依赖、权限、Service 或资产；静态核对不能替代编译与真机验收。

## 一、目标与选型

用户给出「继续下一步开发」后，R90 接续 R89 的 Voyage 1.1.5 功能移植路线。基于实读 `music_*` 分组与工程现状的候选比较：

| 候选组 | 中文条数 | 评估 |
|---|---:|---|
| `music_queues_*` | 21 | 现有播放页只有单队列（`media_queue`），多播放列表（新建空白/复制/在新列表播放/切换/重命名/删除/上限）语义集中、纯本机、无需新权限/Service/工具/依赖，**本轮选定** |
| `music_queue_*` | 18 | 现有队列面板已具备清空/拖动/过滤等多数能力，增量空间小 |
| `music_playlist_*` | 37 | 自建歌单体系，工程已有 `LocalPlaylistRepository`，与「多播放队列」语义重叠但改造面更大 |
| `music_reminder_*` | 18 | 需要定时提醒，现有约束不宜新增 AlarmManager / WorkManager / Service / 权限 |
| `music_sound_effect_*` / `music_mix_*` | 93 / 58 | 需要真实音频 DSP 或双播放器同步，未编译条件下风险高 |
| `music_plugin_*` / `music_download_*` / `music_cast_*` / `music_cache_*` | 38 / 34 / 19 / 13 | 涉及插件系统、下载队列、投屏或缓存，超出纯本地范围 |

### Voyage 1.1.5 `music_queues_*` 21 条逐项落地（第 7454–7474 行）

| Voyage key | 中文文案（实读） | 清风 R90 落地 |
|---|---|---|
| `music_queues_all` | 全部播放列表 | `MusicQueuesText.ALL`，面板列表区统计标题 |
| `music_queues_created` | 已新建「%1$s」 | `MusicQueuesText.CREATED` + `created(name)`，新建空白/复制成功的 notice 与消息条 |
| `music_queues_default` | 默认播放列表 | `MusicQueuesText.DEFAULT`，`defaultState` 默认列表名称与空名称回退 |
| `music_queues_delete` | 删除播放列表 | `MusicQueuesText.DELETE`，管理态删除按钮与删除确认主按钮 |
| `music_queues_delete_active` | 此列表正在使用，删除后将切换到下一个播放列表。 | `MusicQueuesText.DELETE_ACTIVE`，删除当前列表确认说明 |
| `music_queues_delete_title` | 删除「%1$s」？ | `MusicQueuesText.DELETE_TITLE` + `deleteTitle(name)`，删除确认标题 |
| `music_queues_deleted` | 播放列表已删除 | `MusicQueuesText.DELETED`，删除后的 notice/消息条 |
| `music_queues_full` | 最多 %1$d 个播放列表 | `MusicQueuesText.FULL` + `full(max)`，上限提示（统计行、新建区、底部、notice） |
| `music_queues_in_use` | 正在使用 | `MusicQueuesText.IN_USE`，当前列表行内徽标 |
| `music_queues_last` | 至少保留一个播放列表 | `MusicQueuesText.LAST`，仅剩一个时的提示与删除禁用说明 |
| `music_queues_manage` | 管理 | `MusicQueuesText.MANAGE`，进入管理态按钮 |
| `music_queues_name` | 播放列表名称 | `MusicQueuesText.NAME`，重命名输入框标签 |
| `music_queues_new` | 新建 | `MusicQueuesText.NEW`，展开新建区按钮 |
| `music_queues_new_blank` | 新建空白列表 | `MusicQueuesText.NEW_BLANK`，新建空白列表选项 |
| `music_queues_new_copy` | 复制当前列表 | `MusicQueuesText.NEW_COPY`，复制当前列表选项 |
| `music_queues_numbered` | 播放列表 %1$d | `MusicQueuesText.NUMBERED` + `numbered(number)`，自动编号列表名称 |
| `music_queues_play_new` | 在新播放列表中播放 | `MusicQueuesText.PLAY_NEW`，复制当前列表并激活播放选项 |
| `music_queues_rename` | 重命名 | `MusicQueuesText.RENAME`，管理态按钮与重命名弹窗标题 |
| `music_queues_switch` | 切换到此列表 | `MusicQueuesText.SWITCH`，非当前列表的行内切换按钮 |
| `music_queues_switched` | 已切换到「%1$s」 | `MusicQueuesText.SWITCHED` + `switched(name)`，切换/新列表播放后的 notice 与消息条 |
| `music_queues_title` | 播放列表 | `MusicQueuesText.TITLE`，面板标题与队列面板底部入口 |

- 说明：本轮实读为 **21 条**；英文同组 21 条语义一致。模板占位符 `$` 在 Kotlin 字符串中统一写为 `\$`，运行时与 Voyage 原文一致。
- 自有补充文案（非 Voyage 键）：`已重命名`、`完成`、`取消`、`保存`、`关闭`、`删除后不可恢复。`、`当前列表为空`，以及行内 `共 N 首` 歌曲数展示。
- 语义为自有设计：Voyage 具体交互细节（是否弹出独立管理页、复制后是否切换、删除顺延规则等）未在 APK 外文档化，本轮按字符串语义与现有单队列架构实现，并明确写入限制。

### 明确非目标

- 不运行 Gradle、不使用平台浏览器、不复制 Voyage APK 代码/资源、不调用 Voyage 在线接口。
- 不新增工具/路由/依赖/权限/Service/资产/Manifest 组件；不改版本 2.6 / 26。
- 不改 `MediaPlaybackRepository` 的单队列 `media_queue` 持久化格式与取链逻辑；不做跨设备同步/云歌单；不持久化播放进度。
- 不在音乐首页/发现页/迷你播放条增加新的独立入口（仅播放页队列面板底部进入）。

## 二、实现架构与关键决策

### 1. `media/MusicQueues.kt`（新增，207 行，纯 Kotlin）

- `MusicQueuesText`：21 条原文 + 自有补充；模板函数统一 `String.format(Locale.ROOT, ...)`。
- `MusicQueueProfile(id, name, songs, currentIndex, updatedAt)` 与 `MusicQueuesState(activeId, queues)`（`active`、`queue(id)`）。
- `MusicQueues`：
  - `DEFAULT_ID = "default"`、`MAX_QUEUES = 10`；
  - `defaultState(initialSongs, initialIndex, now)`：过滤空 URI、夹紧索引，生成默认列表「默认播放列表」；
  - `sanitize(state)`：去重 id、截断 10 个、过滤空 URI、夹紧索引、空名称回填（默认列表用「默认播放列表」，其余用「播放列表 N」）、空列表回退默认列表、activeId 不在列表时回退第一个；
  - `nextQueueNumber(queues)`：从 `queues.size + 1` 起找第一个未被占用的「播放列表 N」；
  - `addBlank(state, id, now, activate = true)`：上限/空 id/重复 id 防护，追加空列表；
  - `addCopy(state, sourceId, id, now, activate = false)`：从源列表复制歌曲浅拷贝与当前索引，追加并编号，默认不切换 active；
  - `rename(state, id, name, now)`：trim 后非空才生效，更新 `updatedAt`；
  - `switchTo(state, id)`：仅改 activeId，未知/相同返回原状态；
  - `delete(state, id)`：至少保留 1 个；删除当前列表时按原位置 `remaining[index % remaining.size]` 顺延（末尾删除回到第一个）；
  - `syncActive(state, songs, index)`：把当前播放器队列写入当前列表，过滤空 URI，**空队列直接返回不覆盖已保存列表**，未变化返回相同对象避免无效写盘。

### 2. `media/MusicQueueStore.kt`（新增，104 行）

- SharedPreferences `qf_music_queues_v1` / `state_json`；`newId()` 用 `"q_" + UUID.randomUUID().toString().take(12)`。
- `load(context, fallbackSongs, fallbackIndex, now)`：已有 JSON 可解码则 `sanitize` 后使用，否则用传入的当前播放器队列建默认列表（首次升级时把现有队列带入默认列表）。
- `save` 先 `sanitize` 再 `encode` 并 `apply()`。
- `encode`：`version = 1`、`activeId`、`queues[]`（id/name/currentIndex/updatedAt/songs[]，每首歌保存 uri/title/artist/album/durationMs/coverUrl/playbackSource/playbackQuality）。
- `decode`：`runCatching` 容错；逐项过滤缺失 id、空 URI 歌曲；损坏返回 null 由 `load` 回退默认列表。

### 3. `media/MusicQueuesSheet.kt`（新增，336 行，Compose）

- `ModalBottomSheet(shape = QfPopupDefaults.sheetShape)`，参数：`state`、`currentQueueCount`、`notice`、`onSwitch`、`onCreateBlank`、`onCreateCopy`、`onPlayNew`、`onRename`、`onDelete`、`onDismiss`。
- 内部状态：`manage`、`showNew`、`renameTarget`、`deleteTarget`；`atLimit`（>= 10）与 `onlyOne`（<= 1）。
- 布局与交互：
  - 顶栏：标题 + 管理/完成 + 新建（两者互斥展开）；
  - 统计行：`全部播放列表 · N/10`，达上限在右侧显示 `最多 10 个播放列表`；
  - notice 横幅显示最近操作结果；
  - 新建区：新建空白列表 / 复制当前列表 / 在新播放列表中播放（当前列表为空或达上限禁用）；
  - 列表逐项渲染（最多 10 项用普通 `Column` + `verticalScroll`，避免嵌套 `LazyColumn` 滚动约束风险）：当前列表高亮 + 「正在使用」徽标；非当前显示「切换到此列表」；管理态显示「重命名」「删除播放列表」（仅剩一个禁用）；空列表显示「当前列表为空」，非空显示 `共 N 首`（当前列表用播放器实际队列数）；
  - 底部：仅剩一个提示「至少保留一个播放列表」、关闭按钮；
  - 重命名 `AlertDialog` + `OutlinedTextField`（trim 后非空才可保存）；删除确认 `AlertDialog`（当前列表提示将切换到下一个，非当前提示删除后不可恢复，单列表禁用确认）。

### 4. `media/MediaPlayerScreen.kt`（修改，现 4332 行）

- 状态：`showQueues`、`queueNotice`、`queuesState = remember { mutableStateOf(MusicQueueStore.load(context, 当前队列, 当前索引)) }`。
- 同步：`LaunchedEffect(state.queue, state.queueIndex)` 在播放器队列/当前序号变化时调用 `MusicQueues.syncActive` 并 `MusicQueueStore.save`；空队列跳过；**不把 `queuesState.activeId` 放入 key**：切换列表时先保存 activeId 再 `setQueue`，`setQueue` 同步更新 `state.queue` 后该 effect 以最新 `queuesState`（目标列表）重启，避免旧队列写回新列表。
- helper：
  - `saveQueueProfiles(next)`：`sanitize` → 更新 state → 落盘；
  - `showQueueNotice(message)`：设置面板 notice + 顶部消息条，约 2.6 秒后清除消息条；
  - `syncedQueueProfiles()`：先把播放器当前队列同步进当前列表再返回最新状态，保证操作前数据一致；
  - `loadQueueProfile(target, autoPlay)`：空列表 `container.media.stop()`；非空按 `currentIndex` 取首曲的 `playbackSource`/`playbackQuality`（空白转 null）调用 `container.media.setQueue(queue, startIndex, playbackSource, playbackQuality)`，`autoPlay` 时 `play()`；
  - `switchQueueProfile(id)`：`switchTo` 保存 → 载入目标并播放 → 提示 `已切换到「名称」`；
  - `createBlankQueueProfile()`：上限检查 → `addBlank(activate = true)` → 保存 → `stop()` → 提示 `已新建「播放列表 N」`；
  - `copyCurrentQueueProfile()`：上限检查 → 从当前 active `addCopy(activate = false)` → 保存并提示，不打断当前播放；
  - `playInNewQueueProfile()`：上限/当前为空检查 → `addCopy(activate = true)` → 保存 → 载入并播放 → 提示切换；
  - `renameQueueProfile(id, name)`：`rename` 成功后保存并提示「已重命名」；
  - `deleteQueueProfile(id)`：至少一个检查 → `delete` → 保存 → 若删除的是当前列表则载入顺延后的目标（按原 `state.isPlaying` 决定是否续播）→ 提示「播放列表已删除」。
- UI 接线：现有 `QueueSheet` 底部改为「播放列表」与「关闭」两按钮；`QueueSheet` 新增 `onOpenQueues` 参数，点击后关闭队列面板并打开 `MusicQueuesSheet`；面板 `state = queuesState`、`currentQueueCount = state.queue.size`、回调逐一接线。
- 删除原 `pendingQueueLoadId` 方案：由于 `MediaPlaybackRepository.setQueue` 会经 `MusicMetadataOverrides.applyTo` 改写队列元数据，播放器 `state.queue` 可能与保存列表不完全逐字段相等，严格比较会导致 pending 永远不清；改为仅按 `state.queue` / `state.queueIndex` 触发后，`setQueue` 同步更新状态，effect 以最新列表重启，逻辑更简单。

### 5. 文档、公告、开源页与测试

- `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R90` 与公告 `v2_6_music_queues_r90_2026_12_25`（置顶 R89 前），正文无未转义 `%1$`。
- `ui/screens/OpenSourceScreen.kt`：置顶「R90 Voyage 1.1.5 播放列表（多播放队列）」分组，注明 `music_queues_*` 21 条、`qf_music_queues_v1` 与自有实现边界。
- `README.md`：标题更新为 `R90 持续增强`，新增 R90 条目（位于 R89 前），详细变更列表补 `CHANGELOG_v2.6_R90.md`。
- `tools/test_round319_music_sleep.py`：README 标题断言放宽为 `R(?:8[9]|9\d+|1\d{2,})`，loop-state `task_id` 放宽为 `task-20261225-r9\d`，使 R90 收尾后 R89 回归仍可运行；R89 节点存在与 loop 完成校验不变。
- 新增 `tools/test_round320_music_queues.py`（749 行）。

## 三、验证与限制

### 已执行（静态）

- `python3 tools/test_round320_music_queues.py`：Voyage 21 条逐字、纯函数镜像、Store/Sheet/Screen 契约、文档/公告/开源/README/版本/工具数/Manifest/Gradle/括号平衡、`.long-horizon` 节点与 loop-state。
- 回归：`test_round319_music_sleep.py`、`test_round318_music_report.py`、`test_round317_lyrics_offset.py`、`test_round316_music_daily_picks.py`、`test_round315_radio_voyage.py`。
- `lh validate`、`长任务门禁.py --can-stop --json`、`校验索引.py`、项目根 `.tmp` 清理检查（结果见交付说明）。

### 限制与未完成

- **未运行 Gradle 编译 / 测试 / 打包**，未真机 / 模拟器验证；静态核对不能替代编译与实际运行。
- **不持久化播放进度**：每个列表只存歌曲与当前序号，切换/重开从当前歌曲起点播放（刚 `setQueue` 时 `exoPlayer.duration` 未知，`seekTo` 会被夹到 0）。
- 新建空白列表会 `stop()` 停播并清空播放器队列；空队列不会覆盖已保存列表，之后播放新队列会同步写入当前列表。
- 入口仅在播放页「播放队列」底部；首页/发现页/迷你播放条未新增入口。
- 上限 10、至少 1 个；重命名未做重名校验；切换列表把首曲保存的音源/音质标签传给 `setQueue`，实际取链与回退仍由既有仓库层决定。
- `media_queue`（播放器仓库单队列续播）与 `qf_music_queues_v1`（多列表）两套持久化并存，本轮未改仓库层；冷启动时若播放器恢复队列与活动列表不一致，播放页打开后的同步会以播放器当前队列为准更新活动列表。
- 现有历史 R87/R88 个别旧公告/usage 中未转义的 `%1$s` / `%1$d` 不在本轮范围；R90 新源码与公告已全部转义或避开。
- 体验/边界均为合理自定语义，非 Voyage 逐像素/逐行为复刻；未复制 APK 内代码或资源。