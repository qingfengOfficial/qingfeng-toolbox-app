# CHANGELOG · 清风工具箱 v2.6 R90（播放列表 / 多播放队列管理）

日期：2026-12-25
版本：保持 v2.6 / `versionCode 26`（不升版本号）
参考：Voyage 官方 1.1.5 解包中文资源 `music_queues_*`（21 条，`res/values-b+zh+Hans/strings.xml` 第 7454–7474 行）

> 按用户长期约束：本轮**未运行 Gradle 编译 / 测试 / 打包（未编译、未打包）**，未使用平台浏览器，未复制 Voyage APK 内代码或资源，未调用任何 Voyage 在线接口；未新增工具（工具中心仍 125 项），未新增依赖 / 权限 / Service / 资产；**静态核对不能替代编译与真机验收**。

## 新增 / 修改

- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicQueues.kt`（207 行，纯 Kotlin，仅 `java.util.Locale`）
  - `MusicQueuesText`：逐条落地 `music_queues_*` 21 条中文文案（全部播放列表 / 已新建 / 默认播放列表 / 删除播放列表 / 正在使用 / 删除确认 / 已删除 / 最多 N 个播放列表 / 至少保留一个播放列表 / 管理 / 播放列表名称 / 新建 / 新建空白列表 / 复制当前列表 / 自动编号 / 在新播放列表中播放 / 重命名 / 切换到此列表 / 已切换 / 播放列表），模板占位符 `$` 在 Kotlin 字符串中统一用 `\$` 转义，提供 `created` / `deleteTitle` / `full` / `numbered` / `switched` 格式化函数；另有自有补充文案（已重命名 / 完成 / 取消 / 保存 / 关闭 / 删除后不可恢复。 / 当前列表为空）。
  - 模型：`MusicQueueProfile(id, name, songs, currentIndex, updatedAt)`；`MusicQueuesState(activeId, queues)` 含 `active` 与 `queue(id)`。
  - `MusicQueues` 纯逻辑：`DEFAULT_ID = "default"`、`MAX_QUEUES = 10`；`defaultState`（从当前播放器队列建默认列表）、`sanitize`（去重 id / 截断 10 / 去掉空 URI / 夹紧索引 / 空名称回填 / 至少保留一个默认列表 / activeId 回退）、`nextQueueNumber`（从列表数 + 1 找未占用「播放列表 N」）、`addBlank`、`addCopy`、`rename`（去空白、空名称无效）、`switchTo`、`delete`（删除当前列表按原位置顺延，末尾删除回到第一个；只剩一个时拒绝）、`syncActive`（同步当前列表歌曲与当前索引，**空队列直接返回不覆盖已保存列表**）。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicQueueStore.kt`（104 行）
  - 本机 SharedPreferences `qf_music_queues_v1` / 键 `state_json`；`newId()` 生成 `q_` + UUID 前 12 位。
  - `load(context, fallbackSongs, fallbackIndex, now)`：优先解码已有 JSON 并 `sanitize`，否则用当前播放器队列建默认列表；`save` 先 `sanitize` 再写；`encode` 写 `version = 1`、`activeId`、`queues[]` 与每首歌完整字段（uri/title/artist/album/durationMs/coverUrl/playbackSource/playbackQuality）；`decode` 用 `runCatching` 容错，损坏返回 null。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicQueuesSheet.kt`（336 行，Compose `ModalBottomSheet`，复用 `QfPopupDefaults.sheetShape`）
  - 顶部「播放列表」标题 +「管理 / 完成」+「新建」切换；统计行「全部播放列表 · N/10」，达到上限显示「最多 10 个播放列表」。
  - 新建区：「新建空白列表」「复制当前列表」「在新播放列表中播放」（当前列表为空时禁用）；达到上限全部禁用并提示。
  - 列表区：每项显示名称、正在使用标记 / 当前歌曲数（当前列表用播放器实际队列数）、「切换到此列表」；管理态显示「重命名」「删除播放列表」（仅剩一个禁用并显示「至少保留一个播放列表」）。
  - 重命名 `AlertDialog` + `OutlinedTextField`（空白名称禁用保存）；删除确认 `AlertDialog` 显示「删除「名称」？」，删除当前列表额外提示将切换到下一个列表，非当前列表提示删除后不可恢复；顶部 notice 横幅反馈已新建 / 已切换 / 已重命名 / 已删除 / 空列表等结果；底部关闭。
- 修改 `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`（现 4332 行）
  - 播放页新增队列状态：`showQueues`、`queueNotice`、`queuesState = MusicQueueStore.load(context, 当前队列, 当前索引)`；`LaunchedEffect(state.queue, state.queueIndex)` 把播放器当前队列实时 `syncActive` 进当前列表并落盘（空队列不覆盖；只在播放器队列变化时触发，切换列表先改 activeId 再 `setQueue`，避免旧队列写回新列表）。
  - 本地 helper：`saveQueueProfiles` / `showQueueNotice` / `syncedQueueProfiles` / `loadQueueProfile(target, autoPlay)`（空列表 `stop()`，非空按 `currentIndex` 取首曲的音源/音质 `setQueue` 并可 `play()`）；`switchQueueProfile`（切换并 `play()`）、`createBlankQueueProfile`（新建空白并激活 + `stop()`）、`copyCurrentQueueProfile`（追加复制不打断）、`playInNewQueueProfile`（复制并激活播放）、`renameQueueProfile`、`deleteQueueProfile`（删除当前列表载入下一个列表，按原播放状态决定是否续播）。
  - 现有播放队列 `QueueSheet` 底部新增「播放列表」入口（与「关闭」并列），打开 `MusicQueuesSheet` 并传入全部回调；`QueueSheet` 参数新增 `onOpenQueues`。
  - 删除中途的 `pendingQueueLoadId` 守卫（`setQueue` 会应用本机元数据覆盖层，队列对象可能被改写，严格比较队列会导致守卫永远不解除；改为仅按 `state.queue` / `state.queueIndex` 触发）。
- 修改 `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R90` 与公告 `v2_6_music_queues_r90_2026_12_25`，置顶于 R89 之前。
- 修改 `ui/screens/OpenSourceScreen.kt`：置顶「R90 Voyage 1.1.5 播放列表（多播放队列）」分组，说明 `music_queues_*` 21 条、`qf_music_queues_v1`、不联网、不新增依赖/权限/Service。
- 修改 `README.md`：标题更新为 R90，新增 R90 条目（位于 R89 前），详细变更列表补 `CHANGELOG_v2.6_R90.md`。
- 修改 `tools/test_round319_music_sleep.py`：README 版本标题断言放宽为兼容 R89+，loop-state `task_id` 断言放宽为兼容 R89 / 后续 R9x（不改变 R89 节点与 loop 完成状态检查）。
- 新增 `tools/test_round320_music_queues.py`（749 行）：Voyage `music_queues_*` 21 条逐字比对（源码 `\$` 还原）、Python 镜像纯函数（默认/清洗/编号/新建/复制/重命名/切换/删除/同步 + 状态机流程）、Store/Sheet/Screen 契约、公告/开源/README/Manifest/Gradle/工具数 125/版本 2.6/26/Kotlin 括号平衡、R89/R88 测试兼容与 `.long-horizon` 节点。
- 工具中心仍 **125** 项；版本仍 2.6 / 26；未改路由、Room schema、Manifest、依赖或资产。

## 限制与未完成

- 未运行 Gradle 编译 / 测试 / 打包，未真机 / 模拟器验证；Kotlin / Compose 类型、`setQueue` 同步状态、`ModalBottomSheet` 嵌套滚动与焦点行为均为静态核对，不能替代编译与实际运行。
- **不持久化播放进度**：每个列表只保存歌曲列表与当前序号；切换/重开列表后从该列表当前歌曲起点播放（刚 `setQueue` 时播放器时长未知，调用 `seekTo` 会被夹到 0，故本轮不恢复进度）。
- 新建空白列表会调用 `stop()` 停止当前播放并清空当前播放器队列（不删除已保存列表）；空播放器队列不会覆盖当前列表已保存内容，再次播放新队列时会同步写入当前列表。
- 仅在播放页「播放队列」面板底部增加「播放列表」入口；音乐首页/发现页/迷你播放条未新增独立入口。
- 列表上限 10 个、至少保留 1 个；自动编号「播放列表 N」只避开已有同名，重命名允许同名（未做重名校验）；删除当前列表按原位置顺延到下一个，末尾删除回到第一个。
- 切换列表时把首曲保存的 `playbackSource` / `playbackQuality` 作为 `setQueue` 参数；实际播放仍由既有仓库层决定取链与音质回退，不保证与保存标签逐字一致。
- 列表与既有单队列持久化 `media_queue` 是两套存储：`media_queue` 仍由播放器仓库维护；R90 在播放页打开时按当前播放器队列同步当前列表，未改动仓库层持久化格式。
- 现有历史轮次 R87/R88 个别旧文案中未转义的 `%1$s` / `%1$d` 仍在，不属本轮范围；R90 新文件与公告均已避开或转义。
- 新增 Kotlin 文件未出现参考品牌名；静态核对不能替代编译与真机验收。

## 校验

- `python3 tools/test_round320_music_queues.py`
- `python3 tools/test_round319_music_sleep.py`（README 标题与 loop-state task_id 断言已放宽为 R89+）
- `python3 tools/test_round318_music_report.py`
- `python3 tools/test_round317_lyrics_offset.py`
- `python3 tools/test_round316_music_daily_picks.py`
- 详情报告：`reports/ROUND320_R90_VOYAGE_MUSIC_QUEUES_20261225.md`