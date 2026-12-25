---
id: "task-20261225-r91playlists"
type: "task"
created: "2026-12-25T13:05:00"
updated: "2026-12-25T13:05:00"
status: "active"
edges:
  - target: "decision-20261225-e91a01"
    relation: "implements"
  - target: "milestone-20261225-h91d04"
    relation: "leads_to"
  - target: "context-20261224-qfroot"
    relation: "related"
tags: ["R91", "Voyage", "歌单", "Playlist", "Compose", "未编译"]
weight: 0.9
---

# R91 Voyage 1.1.5 歌单管理（编辑 / 整理 / 批量选歌）

## Content
- 依据 Voyage 1.1.5 中文资源 `music_playlist_*`（第 7313–7349 行，共 37 条）逐条落地：全部添加到歌单、添加到歌单失败请重试、所选歌曲信息不完整、歌单不存在或已被删除、所选歌曲已在歌单中、未选择歌曲、添加歌曲、添加到歌单、已添加 N 首到「名称」、已添加、另存为自建歌单、封面、跟随歌曲、新建歌单、以所选歌曲创建、已创建「名称」、自建歌单、暂无自建歌单、自定义顺序、歌单 N、简介（选填）、放弃、保存更改？、编辑歌单、整理歌曲、歌单名称、选择歌单、勾选要加入的歌曲、已在歌单、从歌单移除、已移除 N 首、保存、歌单已保存、倒序、此处暂无歌曲、本地歌曲、选中的歌曲。
- 新增 `media/MusicPlaylist.kt`（194 行，纯 Kotlin，仅 `java.util.Locale`，无 Android import / 无网络 / 无参考品牌）：`MusicPlaylistText`（33 个常量 + `added/created/defaultName/removed` 四个 `String.format(Locale.ROOT, ...)` 模板函数，`$` 写 `\$`）；`MusicPlaylistDraft`、`PlaylistAddStatus`、`PlaylistAddOutcome`；`MusicPlaylistRules`：`isUsableSongUri`（仅 content/file/http/https）、`sanitizeIncoming`（trim/过滤/去重保序）、`defaultName`（找未占用「歌单 N」）、`draftOf`、`normalizedName`、`isEditDirty`、`isCreateDirty(initialName, draft)`（对比初始默认名，避免预填默认名导致误报脏）、`addSongs`、`removeSongs`、`reorder`、`reverse`、`resolveAddOutcome`（未选择/缺失/无效/全部已存在/成功）、`failedOutcome`。
- 修改 `media/LocalPlaylistRepository.kt`（188 行，向后兼容旧记录）：`LocalPlaylist` 追加 `description: String = ""`、`coverUri: String = ""`、`updatedAt: Long = createdAt`；`create(name, description = "", coverUri = "", songs = emptyList())` 兼容旧调用；新增 `update`、`addSongs: Int?`、`removeSongs: Int?`、`replaceSongs`、`moveSong`、`reverseSongs`、`copy`；`encode` 增量写三字段，`decode` 用 `optString/optLong("updatedAt", created)` 回落；保持 `local_playlists` / `playlist_` 键。
- 新增 `media/MusicPlaylistEditorSheet.kt`（197 行，`ModalBottomSheet` + `QfPopupDefaults.sheetShape`）：名称/简介/封面编辑；封面 `ActivityResultContracts.OpenDocument()` 选本地图片并尝试 `takePersistableUriPermission`（不新增权限），「跟随歌曲」清空；预览统一 `SongCoverImage`（空 URI 回落封面艺术）；未保存关闭弹「保存更改？」保存/放弃。
- 新增 `media/MusicPlaylistSongPickerSheet.kt`（296 行）：`MusicPlaylistTargetPickerSheet` 选择目标歌单（空态「暂无自建歌单」）；`MusicPlaylistSongPickerSheet` 用 `scanAudioLibrary(context)` + `runCatching` 读取本地歌曲，`Checkbox` 多选，已在歌单显示「已在歌单」并禁用，空选提示「未选择歌曲」、无效提示「所选歌曲信息不完整，无法加入歌单」，支持「全部添加到歌单」/「以所选歌曲创建」。
- 修改 `media/PlaylistScreen.kt`（842 行）：新增 `internal fun addSongsToPlaylist` 统一缺失判定、`resolveAddOutcome` 预判、`repo.addSongs` 写入与异常兜底；列表页统一用编辑弹层新建/编辑、分区标题「自建歌单」、空态「暂无自建歌单」、操作行「全部添加到歌单」「以所选歌曲创建」；详情页头部封面+歌曲数+简介、操作行「添加歌曲」「整理歌曲 / 完成」「另存为自建歌单」、整理模式勾选/上移下移「自定义顺序」/「倒序」/批量「从歌单移除（N）」、单曲删除提示、编辑与删除确认；`AddToPlaylistSheet` 已包含行显示「已添加」。
- 修改 `media/MusicVoyageComponents.kt`：`MusicVoyagePlaylistCard` 末尾加可选 `description` / `coverUri`（默认空，兼容旧调用），自定义封面用 `SongCoverImage`，简介显示为副标题「N 首 · 简介」。
- 文档与验证：`tools/test_round321_music_playlists.py`（572 行）、`CHANGELOG_v2.6_R91.md`、`reports/ROUND321_R91_VOYAGE_MUSIC_PLAYLISTS_20261225.md`、README、`AppVersion` R91 公告（`v2_6_music_playlists_r91_2026_12_25`）、`OpenSourceScreen` R91 分组、经验 `qingfeng-toolbox-r91-music-playlists.md`；R90 测试 README 标题正则与 loop-state task_id 断言放宽为 R90+；工具中心仍 125 项、版本仍 2.6 / 26，未新增依赖 / 权限 / Service / 资产；未运行 Gradle / 未真机 / 未使用平台浏览器。

## Context
用户持续以「继续下一步开发」推进官方 Voyage 最新版功能移植；R91 在剩余音乐候选中选 `music_playlist_*`（本机歌单管理，纯本地，不新增工具/权限/Service/依赖）。

## Backlinks
- context-20261224-qfroot → related
- decision-20261225-e91a01 → implements
- milestone-20261225-h91d04 → leads_to