# ROUND326 · R96 导入歌单（music_import_*）实现报告

- 日期：2026-12-25
- 工程：`/home/user/Doubao/chats/38458298403296514/src`
- 参考：Voyage 1.1.5 中文资源 `music_import_*` 共 16 条（仅作文案与交互语义参考，未复制 APK 代码/资源）

## 1. 目标与拆解
1. 逐字落地 16 条 `music_import_*` 文案与 6 平台（网易云 / QQ / 酷我 / 酷狗 / 哔哩哔哩 / 汽水）识别。
2. 实现分享文本取链接、自动/手动平台、链接与纯编号解析、酷狗专用链接错误提示。
3. 实现跨平台取数（网易云公开接口 + 其他平台账号桥接）、本机持久化、面板与入口接线。
4. 按约束保持 2.6/26、工具 125、不新增依赖/权限/Service/资产，不运行 Gradle 编译。

## 2. 实现

### 模型 `media/MusicImport.kt`
- `MusicImportText`：16 条文案逐字（含 `ERROR_KUGOU = 暂不支持此类溪语歌单链接，请使用歌单编号`、`PROGRESS = 已获取 %1$d / %2$d 首`）+ 11 条自有文案。
- `MusicImportRules`：`extractUrl`（截断尾部中文/英文标点）、`hostOf`、`detectPlatform`、`extractPlaylistId`（各平台路径/查询参数，支持 `#` 后参数）、`parse`（自动识别、纯编号、空输入、未知域名、酷狗链接错误）。
- 纯 Kotlin/JVM，无 Android import，便于静态镜像测试。

### 取数与存储 `media/MusicImportRepository.kt`
- `MusicImportStore`：`SharedPreferences("qf_music_imports")` 的 `playlists` JSON 数组；上限 30 个歌单 × 500 首；同 `platformId:playlistId` 覆盖并置顶。
- `MusicImportRepository.fetch`：网易云用 `playlistDetailPageAny(id, limit=500)`；QQ/酷我/酷狗/哔哩哔哩/汽水复用 `MusicAccountRepository.session/playlists/tracks`；任何失败统一 `ERROR_PLAYLIST`；进度回调 `已获取 got / total 首`。
- `resolvePlayable`：先 `rememberAccountTrack`，再 `searchAny(title artist, 8)` 做归一化标题+歌手匹配；无结果提示「未找到可播放音源」。

### 面板与接线
- `MusicImportSheet.kt`：`ModalBottomSheet`；平台 `FilterChip`（自动 + 6 平台）、`OutlinedTextField` + `LocalClipboardManager` 粘贴、识别中禁用、进度、错误文案、结果卡（导入/更新/打开）、已导入列表（打开/删除）、详情 `LazyColumn` 点曲播放（`MusicPlaybackController.startSong` + `MediaPlayerRoute.create`）、导入其他歌单、关闭。已把组合 lambda 内提前返回改为 `if/else`。
- `PlaylistScreen.kt`：我的歌单操作栏新增「导入歌单」并挂载面板。
- `MusicMineScreen.kt`：你的音乐入口新增「导入歌单」并挂载面板。

### 公告 / 开源 / 文档
- `AppVersion.kt`：`ANNOUNCEMENT_BODY_2026_12_25_R96` + `v2_6_music_import_r96_2026_12_25`。
- `OpenSourceScreen.kt`：置顶 R96 分组。
- `README.md`：标题与条目更新；新增 `CHANGELOG_v2.6_R96.md`、本报告、`tools/test_round326_music_import.py`。

## 3. 验证
- 运行 `python3 tools/test_round326_music_import.py`：16 条文案逐字、解析镜像 12 用例、源码契约、接线、公告/开源/README、工具 125、版本 2.6/26、括号配平；与 R95/R94/R93 回归测试一并通过。
- 未运行 Gradle 编译/单测/打包与真机验证（用户约束），静态测试不能替代编译结果。

## 4. 边界与未做
- 网易云公开歌单免登录；其他平台必须先在平台账号页登录并配置账号桥接，未登录/未公开统一提示「歌单不存在或未公开」。
- 短链跳转、网页 HTML 抓取、扫码/口令文本不做网络解析；酷狗分享链接不识别时提示专用文案并改用歌单编号。
- 网易云单次取前 200 首（`playlistDetailPageAny(id, 200)`），其它平台读取桥接返回曲目，存储统一上限 500 首。
- 导入歌单独立存储，不进本地歌单 URI 列表；打开歌单按单曲点击播放，不做整单队列预取。
- 不新增依赖 / 权限 / Service / 资产；工具中心仍 125 项。
