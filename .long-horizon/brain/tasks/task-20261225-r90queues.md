---
id: "task-20261225-r90queues"
type: "task"
created: "2026-12-25T12:27:13"
updated: "2026-12-25T12:27:13"
status: "active"
edges:
  - target: "decision-20261225-e90a01"
    relation: "implements"
  - target: "milestone-20261225-h90d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R90", "Voyage", "播放列表", "多播放队列", "Compose", "未编译"]
weight: 0.9
---

# R90 Voyage 1.1.5 播放列表（多播放队列管理）

## Content
- 依据 Voyage 1.1.5 中文资源 `music_queues_*`（第 7454–7474 行，共 21 条，英文同组 21 条）逐条落地：全部播放列表、已新建、默认播放列表、删除播放列表、正在使用、删除确认、已删除、最多 N 个播放列表、至少保留一个播放列表、管理、播放列表名称、新建、新建空白列表、复制当前列表、自动编号、在新播放列表中播放、重命名、切换到此列表、已切换、播放列表标题。
- 新增 `media/MusicQueues.kt`（207 行，纯 Kotlin，仅 `java.util.Locale`，无 Android import / 无网络 / 无参考品牌）：`MusicQueuesText`（21 条原文 + 自有补充文案；`created/deleteTitle/full/numbered/switched` 用 `String.format(Locale.ROOT, ...)`，模板 `$` 写 `\$`）；`MusicQueueProfile(id,name,songs,currentIndex,updatedAt)`、`MusicQueuesState(activeId,queues)`；`MusicQueues`：`DEFAULT_ID="default"`、`MAX_QUEUES=10`、`defaultState`、`sanitize`、`nextQueueNumber`、`addBlank`、`addCopy`、`rename`、`switchTo`、`delete`（当前列表按原位置顺延，末尾回第一；至少保留一个）、`syncActive`（空队列直接返回不覆盖已保存列表）。
- 新增 `media/MusicQueueStore.kt`（104 行）：SharedPreferences `qf_music_queues_v1` / `state_json`，`newId()` = `"q_" + UUID 前 12 位`；`load` 优先解码 JSON 并 sanitize，否则用当前播放器队列建默认列表；`save` 先 sanitize；`encode` 写 version=1、activeId、queues[] 与每首歌全字段（uri/title/artist/album/durationMs/coverUrl/playbackSource/playbackQuality）；`decode` 用 `runCatching` 容错。
- 新增 `media/MusicQueuesSheet.kt`（336 行，`ModalBottomSheet` + `QfPopupDefaults.sheetShape`）：管理/新建切换；统计 `全部播放列表 · N/10`；新建空白 / 复制当前 / 在新播放列表中播放；列表行当前高亮 + 正在使用徽标、歌曲数或空列表、切换按钮、管理态重命名/删除；重命名 `AlertDialog` + `OutlinedTextField`；删除确认按是否当前列表显示提示；notice 横幅与关闭；仅剩一个提示且禁用删除；列表用普通 Column + 外层 verticalScroll（最多 10 项）。
- 接线 `media/MediaPlayerScreen.kt`（4332 行）：`showQueues` / `queueNotice` / `queuesState = MusicQueueStore.load(context, 当前队列, 当前索引)`；`LaunchedEffect(state.queue, state.queueIndex)` 实时 `syncActive` + 保存（空队列跳过；不把 activeId 放 key 避免旧队列写回新列表）；helper `saveQueueProfiles/showQueueNotice/syncedQueueProfiles/loadQueueProfile/switchQueueProfile/createBlankQueueProfile/copyCurrentQueueProfile/playInNewQueueProfile/renameQueueProfile/deleteQueueProfile`；`loadQueueProfile` 空列表 `stop()`、非空用首曲 `playbackSource/playbackQuality`（`takeIf { isNotBlank() }`）调 `setQueue` 并可 `play()`；现有 `QueueSheet` 底部新增「播放列表」入口（`onOpenQueues` 参数）打开面板；不持久化播放进度。
- 文档与验证：`tools/test_round320_music_queues.py`（749 行）、`CHANGELOG_v2.6_R90.md`、`reports/ROUND320_R90_VOYAGE_MUSIC_QUEUES_20261225.md`、README、`AppVersion` R90 公告（`v2_6_music_queues_r90_2026_12_25`）、`OpenSourceScreen` R90 分组、经验 `qingfeng-toolbox-r90-music-queues.md`；R89 测试 README 标题正则与 loop-state task_id 断言放宽为 R89+；工具中心仍 125 项、版本仍 2.6 / 26，未新增依赖 / 权限 / Service / 资产；未运行 Gradle / 未真机 / 未使用平台浏览器。

## Context
用户持续以「继续下一步开发」推进官方 Voyage 最新版功能移植；R90 在剩余音乐候选中选 `music_queues_*`（多播放列表，纯本机播放页队列增强，不新增工具/权限/Service/依赖）。

## Backlinks
- context-20261224-qfroot → related
- decision-20261225-e90a01 → implements
- milestone-20261225-h90d04 → leads_to