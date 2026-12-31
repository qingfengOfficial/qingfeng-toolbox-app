# CHANGELOG · 清风工具箱 v2.6 R91（歌单管理 / 编辑整理与批量选歌）

日期：2026-12-25
版本：保持 v2.6 / `versionCode 26`（不升版本号）
参考：Voyage 官方 1.1.5 解包中文资源 `music_playlist_*`（37 条，`res/values-b+zh+Hans/strings.xml` 第 7313–7349 行）

> 按用户长期约束：本轮**未运行 Gradle 编译 / 测试 / 打包（未编译、未打包）**，未使用平台浏览器，未复制 Voyage APK 内代码或资源，未调用任何 Voyage 在线接口；纯本地功能、不联网；未新增工具（工具中心仍 125 项），未新增依赖 / 权限 / Service / 资产；**静态核对不能替代编译与真机验收**。

## 新增 / 修改

- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicPlaylist.kt`（纯 Kotlin，仅 `java.util.Locale`）
  - `MusicPlaylistText`：逐条落地 `music_playlist_*` 37 条中文文案（全部添加到歌单 / 添加到歌单失败，请重试 / 所选歌曲信息不完整，无法加入歌单 / 歌单不存在或已被删除 / 所选歌曲已在歌单中 / 未选择歌曲 / 添加歌曲 / 添加到歌单 / 已添加 %1$d 首到「%2$s」/ 已添加 / 另存为自建歌单 / 封面 / 跟随歌曲 / 新建歌单 / 以所选歌曲创建 / 已创建「%1$s」/ 自建歌单 / 暂无自建歌单 / 自定义顺序 / 歌单 %1$d / 简介（选填）/ 放弃 / 保存更改？/ 编辑歌单 / 整理歌曲 / 歌单名称 / 选择歌单 / 勾选要加入的歌曲 / 已在歌单 / 从歌单移除 / 已移除 %1$d 首 / 保存 / 歌单已保存 / 倒序 / 此处暂无歌曲 / 本地歌曲 / 选中的歌曲），模板占位符 `$` 在 Kotlin 字符串中统一用 `\$` 转义，提供 `added` / `created` / `defaultName` / `removed` 格式化函数。
  - 模型：`MusicPlaylistDraft(playlistId, name, description, coverUri, songUris)`；`PlaylistAddStatus`（ADDED / NONE_SELECTED / ALL_PRESENT / INVALID / MISSING / FAILED）与 `PlaylistAddOutcome(status, addedCount, message)`。
  - `MusicPlaylistRules` 纯规则：`isUsableSongUri`（仅 content:// / file:// / http:// / https://）、`sanitizeIncoming`（trim + 过滤无效 + 去重保序）、`defaultName`（从 1 找首个未占用「歌单 N」，扫描上限 9999）、`draftOf`、`normalizedName`、`isEditDirty`（名称/简介/封面 trim 比较，忽略首尾空白）、`isCreateDirty`（对比初始默认名，输入简介或封面也算更改）、`addSongs` / `removeSongs`、`reorder`（越界/同位 no-op）、`reverse`、`resolveAddOutcome`（未选择 → 未选择歌曲；歌单缺失 → 歌单不存在或已被删除；无效 URI → 所选歌曲信息不完整；全部已存在 → 所选歌曲已在歌单中；成功 → 已添加 N 首到「名称」）、`failedOutcome`（添加到歌单失败，请重试）。
- 修改 `app/src/main/java/com/toolbox/allinone/media/LocalPlaylistRepository.kt`（向后兼容旧记录）
  - `LocalPlaylist` 新增 `description: String = ""`、`coverUri: String = ""`、`updatedAt: Long = createdAt`，旧记录缺字段自动回落默认值，原 `name / createdAt / songs` 保持不变。
  - `create(name, description = "", coverUri = "", songs = emptyList())` 仍兼容旧 `create(name)`；`update(id, name, description, coverUri)` 名称为空保留原名；`rename` 更新 `updatedAt`。
  - 新增 `addSongs(id, uris): Int?`（歌单不存在返回 null，否则返回实际新增数，内部走 `MusicPlaylistRules.addSongs`）、`removeSongs(id, uris): Int?`、`replaceSongs`、`moveSong`、`reverseSongs`、`copy(id, newName = "")`（名称留空自动用「歌单 N」）。
  - `encode` 增量写入 `description` / `coverUri` / `updatedAt`；`decode` 用 `optString` / `optLong` 读取并回落；SharedPreferences 仍为 `local_playlists` / 前缀 `playlist_`。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicPlaylistEditorSheet.kt`（Compose `ModalBottomSheet`，复用 `QfPopupDefaults.sheetShape`）
  - 新建/编辑歌单弹层：标题、歌单名称 `OutlinedTextField`、简介（选填）多行输入、封面预览与选择（`ActivityResultContracts.OpenDocument` 选本地图片，尝试 `takePersistableUriPermission` 保留读取授权；「跟随歌曲」清空自定义封面）。
  - 未保存更改关闭确认：`isEditDirty` / `isCreateDirty` 检测更改，弹出「保存更改？」提供「保存 / 放弃」，避免误丢草稿；保存按钮在名称全空（新建或编辑回退原名后仍空）时禁用。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicPlaylistSongPickerSheet.kt`（Compose 两个弹层）
  - `MusicPlaylistTargetPickerSheet`：「选择歌单」弹层列出本机自建歌单（封面、名称、歌曲数、简介），空列表显示「暂无自建歌单」，选中返回目标歌单。
  - `MusicPlaylistSongPickerSheet`：「勾选要加入的歌曲」弹层通过 `scanAudioLibrary(context)` 读取本地歌曲（`runCatching` 容错），显示「本地歌曲」/「选中的歌曲」计数、复选框多选；已在目标歌单的歌曲显示「已在歌单」并禁用勾选；未选择提示「未选择歌曲」，无效选择提示「所选歌曲信息不完整，无法加入歌单」；主按钮文案由调用方传入「全部添加到歌单」或「以所选歌曲创建」。
- 修改 `app/src/main/java/com/toolbox/allinone/media/PlaylistScreen.kt`
  - 新增 `internal fun addSongsToPlaylist`：统一执行歌单存在性检查、`resolveAddOutcome` 预判与 `repo.addSongs` 写入，结果映射为已添加 / 已在歌单 / 歌单缺失 / 未选择 / 无效 / 失败提示。
  - 歌单列表 `PlaylistListScreen`：统一改用 `MusicPlaylistEditorSheet` 新建/编辑（新建默认名「歌单 N」，重名拦截）；分区标题改为「自建歌单」、空态「暂无自建歌单」；新增「全部添加到歌单」（先选目标歌单再勾选本地歌曲批量添加）与「以所选歌曲创建」（直接勾选本地歌曲创建新歌单并提示「已创建」）；卡片显示简介与自定义封面。
  - 歌单详情 `PlaylistDetailScreen`：头部显示封面、歌曲数、「自建歌单」与简介；操作行提供「添加歌曲」「整理歌曲 / 完成」「另存为自建歌单」；整理模式支持勾选歌曲、上移 / 下移调整「自定义顺序」、「倒序」、底部「从歌单移除（N）」批量移除并提示已移除数量；单曲删除、编辑歌单（名称/简介/封面）、未保存确认与删除歌单确认保留。
  - `AddToPlaylistSheet` 单曲加入弹层：已在目标歌单的行显示「已添加」标记；其余兼容旧流程。
  - 提示条统一使用 `MaterialTheme.colorScheme.primary`。
- 修改 `app/src/main/java/com/toolbox/allinone/media/MusicVoyageComponents.kt`：`MusicVoyagePlaylistCard` 新增可选 `description` / `coverUri` 参数（默认空，兼容旧调用）；有自定义封面时用 `SongCoverImage` 展示，有简介时副标题显示「N 首 · 简介」。
- 修改 `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R91` 与公告 `v2_6_music_playlists_r91_2026_12_25`，置顶于 R90 之前。
- 修改 `ui/screens/OpenSourceScreen.kt`：置顶「R91 Voyage 1.1.5 歌单管理（编辑 / 整理 / 批量选歌）」分组，说明 `music_playlist_*` 37 条、新增/升级文件、不联网、不新增权限/Service/依赖。
- 修改 `README.md`：标题更新为 R91，新增 R91 条目（位于 R90 前），详细变更列表补 `CHANGELOG_v2.6_R91.md`。
- 修改 `tools/test_round320_music_queues.py`：README 版本标题断言放宽为 `R(?:9\d|1\d{2,})`，loop-state `task_id` 断言放宽为 R90 或后续 R9x（不改变 R90 节点与完成检查）。
- 新增 `tools/test_round321_music_playlists.py`：Voyage `music_playlist_*` 37 条逐字比对、Python 镜像纯函数（URI 校验/清洗/默认名/脏检查/增删/重排/倒序/添加结果状态与文案）、仓库与界面契约、公告/开源/README/Manifest/Gradle/工具数 125/版本 2.6/26/Kotlin 括号配平、R90 测试兼容与 `.long-horizon` 节点。

## 限制与未完成

- 未运行 Gradle 编译 / 测试 / 打包，未真机 / 模拟器验证；Kotlin / Compose 类型、`OpenDocument` 持久读授权、`ModalBottomSheet` 与长列表滚动、`SongCoverImage` 对 `content://` 自定义封面的加载均为静态核对，不能替代编译与真机验收。
- 歌单排序采用「上移 / 下移」按钮与「倒序」，未实现触摸拖拽排序；新建歌单由默认「歌单 N」起名再进入编辑修改；列表新建时拦截重名，编辑改名未做重名校验。
- 「添加歌曲」与「以所选歌曲创建」的候选来源仅为本机 MediaStore 扫描到的本地歌曲，不做在线歌单导入、不联网、不抓取平台链接；「全部添加到歌单」需先在「选择歌单」弹层指定目标。
- 自定义封面通过系统文件选择器获取本地图片 URI 并在本机保存；旧版本地歌单 JSON 无损读取，但旧版备份若未携带新增字段将回落空简介/默认封面。自定义封面 URI 属于设备本地授权，不保证跨设备恢复后仍可读取。
- 歌单列表 / 详情只更新本机 `local_playlists` 数据，与播放页 R90「播放列表（多播放队列）」为两套独立功能（前者是本地歌单库，后者是当前播放队列的多套列表）。
- 文案全部为自有 Kotlin/Compose 实现与自有中文常量，未复制 APK 代码或资源；新增 Kotlin 文件未出现参考品牌名（`PlaylistScreen.kt` 沿用工程既有组件名）。
- 静态核对不能替代编译与真机验收。

## 校验

- `python3 tools/test_round321_music_playlists.py`
- `python3 tools/test_round320_music_queues.py`（README 标题与 loop-state task_id 断言已放宽为 R91+）
- `python3 tools/test_round319_music_sleep.py`
- `python3 tools/test_round318_music_report.py`
- 详情报告：`reports/ROUND321_R91_VOYAGE_MUSIC_PLAYLISTS_20261225.md`