# ROUND321 · R91 Voyage 1.1.5 歌单管理（编辑 / 整理 / 批量选歌）移植报告

日期：2026-12-25
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`（`music_playlist_*`，第 7313–7349 行，**实读 37 条**）

> 合规声明：按用户长期约束，**本轮未运行 Gradle 编译 / 单测 / 打包**，未安装真机 / 模拟器，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源，未调用 Voyage 在线接口，未新增工具（工具中心仍 125 项）、依赖、权限、Service 或资产；静态核对不能替代编译与真机验收。

## 一、目标与选型

用户给出「继续下一步开发」后，R91 接续 R90 的 Voyage 1.1.5 功能移植路线。对剩余候选的评估：

| 候选组 | 中文条数 | 评估 |
|---|---:|---|
| `music_playlist_*` | 37 | 工程已有 `LocalPlaylistRepository` 与 `PlaylistScreen` 基础，可升级为本机歌单管理（编辑简介/封面、整理歌曲、批量选歌、另存为），纯本地、无需新权限/Service/工具/依赖，**本轮选定** |
| `music_queue_*` | 18 | 队列面板部分能力已有，增量与 `music_queues_*` 语义容易混淆 |
| `music_cache_*` | 13 | 现有 `MediaPlaybackRepository` 的 `SimpleCache` 上限与缓存开关在初始化时固定，动态生效需要重建缓存实例，未编译条件下播放中风险高 |
| `music_reminder_*` | 18 | 需要定时提醒，现有约束不宜新增 AlarmManager / WorkManager / Service / 权限 |
| `music_import_*` | 16 | 依赖在线歌单链接解析与外部平台接口，超出纯本地范围且需真实联网验证 |
| `music_background_*` / `music_focus_*` / `music_status_*` | 20 / 27 / 25 | 涉及系统后台设置页、音频焦点策略或第三方状态栏歌词服务，未编译无法验证真实行为 |

### Voyage 1.1.5 `music_playlist_*` 37 条逐项落地（第 7313–7349 行）

| Voyage key | 中文文案（实读） | 清风 R91 落地 |
|---|---|---|
| `music_playlist_add_all_to` | 全部添加到歌单 | 歌单列表与详情批量选歌弹层主按钮；列表页先经「选择歌单」再选歌 |
| `music_playlist_add_failed` | 添加到歌单失败，请重试 | `resolveAddOutcome(FAILED)` / `failedOutcome`，`runCatching` 异常与移出失败提示 |
| `music_playlist_add_invalid` | 所选歌曲信息不完整，无法加入歌单 | `isUsableSongUri` + `sanitizeIncoming`；选歌弹层无有效 URI 时提示 |
| `music_playlist_add_missing` | 歌单不存在或已被删除 | `resolveAddOutcome(MISSING)`，目标歌单在写入前缺失时提示 |
| `music_playlist_add_none` | 所选歌曲已在歌单中 | `resolveAddOutcome(ALL_PRESENT)`，实际新增 0 首时提示 |
| `music_playlist_add_nothing` | 未选择歌曲 | 选歌弹层空选提示 + 详情整理模式空选移除提示 |
| `music_playlist_add_songs` | 添加歌曲 | 详情操作行按钮，打开本地歌曲多选弹层 |
| `music_playlist_add_to` | 添加到歌单 | 选歌弹层标题；单曲加入弹层标题 |
| `music_playlist_added` | 已添加 %1$d 首到「%2$s」 | `MusicPlaylistText.added(count, name)`，成功添加后的提示条 |
| `music_playlist_contains_all` | 已添加 | `AddToPlaylistSheet` 中已包含该曲的歌单行尾标记 |
| `music_playlist_copy` | 另存为自建歌单 | 详情操作行按钮，调用 `LocalPlaylistRepository.copy` 并跳转副本 |
| `music_playlist_cover` | 封面 | 编辑歌单弹层封面区标题与选择图片按钮 |
| `music_playlist_cover_auto` | 跟随歌曲 | 编辑歌单弹层清空自定义封面按钮；空封面时显示状态 |
| `music_playlist_create` | 新建歌单 | 列表页新建按钮、编辑弹层新建标题、单曲加入弹层新建按钮 |
| `music_playlist_create_with_selection` | 以所选歌曲创建 | 列表页批量选歌以所选歌曲创建新歌单（按钮与选歌弹层主按钮） |
| `music_playlist_created` | 已创建「%1$s」 | `MusicPlaylistText.created(name)`，新建/以所选歌曲创建/另存为后提示 |
| `music_playlist_custom` | 自建歌单 | 列表分区标题、选择歌单弹层副标题、详情头部标签 |
| `music_playlist_custom_none` | 暂无自建歌单 | 列表空态标题、目标歌单弹层空态 |
| `music_playlist_custom_order` | 自定义顺序 | 详情整理模式标签，配合上移/下移按钮调整顺序 |
| `music_playlist_default_name` | 歌单 %1$d | `MusicPlaylistText.defaultName(n)` + `MusicPlaylistRules.defaultName`，新建/复制默认名 |
| `music_playlist_description` | 简介（选填） | 编辑歌单弹层简介输入框占位 |
| `music_playlist_discard` | 放弃 | 「保存更改？」弹窗放弃按钮，关闭弹层不保存 |
| `music_playlist_discard_title` | 保存更改？ | 编辑歌单弹层有未保存更改时关闭确认标题 |
| `music_playlist_edit` | 编辑歌单 | 列表卡片编辑按钮、详情顶栏编辑按钮、编辑弹层标题 |
| `music_playlist_manage` | 整理歌曲 | 详情操作行进入/退出整理模式按钮 |
| `music_playlist_name` | 歌单名称 | 编辑歌单弹层名称占位、单曲加入新建占位 |
| `music_playlist_pick` | 选择歌单 | 列表页「全部添加到歌单」第一步目标歌单弹层标题 |
| `music_playlist_pick_songs` | 勾选要加入的歌曲 | 本地歌曲多选弹层提示 |
| `music_playlist_present` | 已在歌单 | 选歌弹层中已存在于目标歌单的行尾标记（同时禁用勾选） |
| `music_playlist_remove` | 从歌单移除 | 详情整理模式批量移除按钮、单曲删除图标 contentDescription |
| `music_playlist_removed` | 已移除 %1$d 首 | `MusicPlaylistText.removed(count)`，批量/单曲移除后提示 |
| `music_playlist_save` | 保存 | 编辑歌单弹层主按钮与放弃确认弹窗保存按钮 |
| `music_playlist_saved` | 歌单已保存 | 编辑保存后的提示条 |
| `music_playlist_sort_reverse` | 倒序 | 详情整理模式按钮，调用 `reverseSongs` |
| `music_playlist_source_empty` | 此处暂无歌曲 | 选歌弹层本地歌曲为空（含无权限/读取失败容错后）空态 |
| `music_playlist_source_local` | 本地歌曲 | 选歌弹层来源标题（未选择时显示本地歌曲数） |
| `music_playlist_source_pending` | 选中的歌曲 | 选歌弹层已选计数标题（选中的歌曲 · N） |

- 模板占位符：`%1$d` / `%1$s` / `%2$s` 在 Kotlin 字符串统一写 `\$`，`String.format(Locale.ROOT, ...)` 输出与原文一致。

- 自有补充文案（非 Voyage 键）：`已有同名歌单，请修改名称`、`完成`、`关闭`、`加载中…`、`上移` / `下移`、`歌单还是空的`、`点上方「添加歌曲」从本地歌库挑选歌曲`、`播放全部（N 首）`、`删除歌单` / `删除` / `取消` / `确定`、`已加入「名称」` / `已在「名称」中`、`新建歌单` / `重命名歌单` 等运行提示。
- 语义为自有设计：Voyage 具体交互细节未在外部文档化，本轮按字符串语义与工程既有本地歌单架构实现，并写入限制。

### 明确非目标

- 不运行 Gradle、不使用平台浏览器、不复制 Voyage APK 代码/资源、不调用 Voyage 在线接口。
- 不新增工具/路由/依赖/权限/Service/资产/Manifest 组件；不改版本 2.6 / 26。
- 不做在线歌单导入、不做云同步/账号、不做拖拽排序、不改写 R90 多播放队列存储。

## 二、实现架构与关键决策

### 1. `media/MusicPlaylist.kt`（新增，纯 Kotlin）

- `MusicPlaylistText`：37 条中文原文（33 个常量 + `added` / `created` / `defaultName` / `removed` 四个格式化函数），仅依赖 `java.util.Locale`。
- `MusicPlaylistDraft(playlistId, name, description, coverUri, songUris)`：编辑草稿。
- `PlaylistAddStatus` / `PlaylistAddOutcome`：统一添加结果状态与提示文案。
- `MusicPlaylistRules`：
  - URI 合法性只接受 `content://` / `file://` / `http://` / `https://`；`sanitizeIncoming` trim、过滤、去重保序。
  - `defaultName(existingNames)` 从 1 起寻找未占用「歌单 N」；`normalizedName` 空名 fallback。
  - `isEditDirty` 忽略名称/简介/封面首尾空白；`isCreateDirty(initialName, draft)` 只有名称改成非初始默认名或填写简介/封面才算脏，避免打开新建弹层未操作就弹确认。
  - `addSongs` / `removeSongs` / `reorder` / `reverse` 均为纯函数，便于镜像核对。
  - `resolveAddOutcome` 顺序判断：未选择 → 目标缺失 → 无效 URI → 全部已存在 → 成功；与 `AddToPlaylistSheet` / 详情 / 列表三条添加路径共用。

### 2. `media/LocalPlaylistRepository.kt`（修改，向后兼容）

- `LocalPlaylist` 新增 `description` / `coverUri` / `updatedAt`，全部提供默认值放在原字段之后，既有 `LocalPlaylist(id, name, songUris, createdAt)` 构造不变。
- `encode` 增量写三字段；`decode` 的 `optString` / `optLong(..., created)` 兼容旧版只含 name / createdAt / songs 的记录。
- 批量写入统一走 `MusicPlaylistRules`，`addSongs` / `removeSongs` 目标不存在返回 `null`、否则返回实际变更数量；`moveSong` / `reverseSongs` / `replaceSongs` 更新 `updatedAt`；`copy` 复用 `create` 并带简介/封面/歌曲。

### 3. 界面与交互

- `MusicPlaylistEditorSheet`：`ModalBottomSheet` + 名称/简介/封面/保存；`OpenDocument` 选图并尝试持久读授权（不新增权限）；封面预览复用 `SongCoverImage`（空 URI 自动回落封面艺术）；未保存关闭弹「保存更改？」。
- `MusicPlaylistSongPickerSheet`：`TargetPicker` 选择目标歌单；`SongPicker` 用 `scanAudioLibrary` 读取本地歌曲（`runCatching`），列 `Checkbox` 多选，已存在歌曲标记「已在歌单」并禁用；本地校验空选/无效后回调。
- `PlaylistScreen`：
  - `addSongsToPlaylist` 统一处理目标缺失、结果判定、写入与异常兜底；
  - 列表页：分区标题「自建歌单」、空态「暂无自建歌单」、批量操作行（全部添加到歌单 / 以所选歌曲创建）、编辑/新建统一弹层、通知条；
  - 详情页：封面+歌曲数+简介头部、操作行（播放全部 / 添加歌曲 / 整理歌曲 / 另存为自建歌单）、整理模式（勾选、上移下移、倒序、批量从歌单移除）、单曲删除提示、编辑与删除确认。
- `MusicVoyagePlaylistCard`：新增可选 `description` / `coverUri`，旧调用无需改动。

### 4. 静态测试 `tools/test_round321_music_playlists.py`

- 实读 Voyage 37 条逐字比对（Kotlin 源码 `\$` 与 XML `$` 对应）。
- Python 镜像：URI 校验、清洗、默认名补缺、编辑/新建脏检查、增删去重计数、重排边界、倒序、添加结果六种状态与模板文案。
- 仓库/弹层/列表/卡片契约：新增字段与方法、旧偏好键兼容、弹层与界面接线、33 个常量均被引用、新文件无参考品牌词。
- 公告/开源/README/Manifest/Gradle/工具数 125/版本 2.6/26、Kotlin 括号配平、R90 测试兼容、`.long-horizon` 节点与 loop-state。

## 三、验证与限制

- 已执行：
  - `python3 tools/test_round321_music_playlists.py`
  - `python3 tools/test_round320_music_queues.py`
  - `python3 tools/test_round319_music_sleep.py`
  - `python3 tools/test_round318_music_report.py`
- 未运行 Gradle 编译 / 测试 / 打包、未真机 / 模拟器验证；未使用平台浏览器。
- 限制：排序仅上移/下移与倒序（无拖拽）；新建默认名「歌单 N」后编辑；列表新建拦截重名、编辑改名未拦截；选歌来源仅本地 MediaStore；封面依赖系统文件选择器授权；旧版备份缺新字段时回落默认空简介/默认封面；自定义封面 URI 为设备本地授权，跨设备恢复不保证可读；本地歌单与 R90 多播放队列是两套独立功能；`PlaylistScreen.kt` 沿用既有组件名。
- 静态核对不能替代编译与真机验收。

## 四、相关文件

- 新增：`app/src/main/java/com/toolbox/allinone/media/MusicPlaylist.kt`、`MusicPlaylistEditorSheet.kt`、`MusicPlaylistSongPickerSheet.kt`、`tools/test_round321_music_playlists.py`、`CHANGELOG_v2.6_R91.md`
- 修改：`LocalPlaylistRepository.kt`、`PlaylistScreen.kt`、`MusicVoyageComponents.kt`、`core/AppVersion.kt`、`ui/screens/OpenSourceScreen.kt`、`README.md`、`tools/test_round320_music_queues.py`
- 经验：`/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r91-music-playlists.md`
- 长程节点：`.long-horizon/brain/tasks/task-20261225-r91playlists.md` 等四节点