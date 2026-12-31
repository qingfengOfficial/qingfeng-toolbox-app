# ROUND337 · R107 参考 Voyage 1.1.5 music_search_*（11 条）音乐搜索增强

## 目标
- 对齐 1.1.5 `music_search_*` 11 条中文文案，在不新增接口、权限、依赖的前提下补齐音乐搜索的「资料库中」本机命中、全部平台快捷切换与空态重搜、相关搜索词片和提示/收起/清除文案。

## 文案逐条对照
| 资源键 | 中文 | 行号 | 本实现 |
|---|---|---|---|
| `music_search_all_sources` | 全部平台 | 7599 | 平台栏快捷筛选 + 空态重搜按钮 |
| `music_search_clear` | 清除 | 7600 | 搜索框清空按钮描述 |
| `music_search_close` | 收起搜索 | 7601 | 返回按钮描述 |
| `music_search_for` | 搜索“%1$s” | 7602 | 结果页顶部关键词标题（`MusicSearchRules.forQuery`） |
| `music_search_hint` | 输入歌曲名或歌手名 | 7603 | 搜索框为空时提示行 |
| `music_search_local` | 资料库中 | 7604 | 本机曲库命中分区标题（含数量） |
| `music_search_none` | 未找到相关歌曲 | 7605 | 在线无结果空态标题 |
| `music_search_open` | 搜索 | 7606 | 搜索图标描述 |
| `music_search_placeholder` | 搜索歌曲或歌手 | 7607 | 搜索框占位 |
| `music_search_suggest` | 相关搜索 | 7608 | 相关搜索词片分组标题 |
| `music_search_try_all` | 可以试试同时搜索全部平台 | 7609 | 非聚合平台空态提示 |

（行号以 `/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 为准，测试逐条比对文本常量。）

## 落地
- 新增 `MusicSearchText.kt`（11 条）、`MusicSearch.kt`（`MusicSearchLocalHit`、`MusicSearchRules`）。
- 升级 `MusicSearchScreen.kt`：
  - 搜索结果顶部显示 `forQuery` 标题；
  - 歌曲搜索时过滤本机 MediaStore 曲库并展示「资料库中（N）」，标题完全匹配/前缀/包含/其他字段分档排序，最多 6 首，点按进入播放页；
  - 平台栏新增「全部平台」筛选；空态展示「未找到相关歌曲」与平台说明，非聚合平台提供「可以试试同时搜索全部平台」+「全部平台」按钮一键切聚合重搜；
  - 结果末尾展示由历史/热搜与当前词互相包含得到的「相关搜索」词片，点按调用现有 `doSearch`；
  - 占位、输入提示、收起搜索、清除、搜索图标等使用 `MusicSearchText` 常量。
- 文档与公告：`CHANGELOG_v2.6_R107.md`、本报告、`AppVersion` 公告 `v2_6_music_search_r107_2026_12_26`、`OpenSourceScreen` R107 分组、`README.md` R107 条目、经验 `qingfeng-toolbox-r107-music-search.md`。

## 边界 / 未做
- 在线搜索仍走既有 `MusicApiClient.searchAny` / `searchCatalogAny`；「全部平台」就是既有聚合平台，不新增并行接口。
- 本机曲库只读 MediaStore（复用 `scanAudioLibrary`），首次搜索时扫描一次并缓存；不申请权限、不识别音频内容。
- 相关搜索只取本地历史与当前热搜中的互相包含词，不联网补词；无相关词不显示。
- 不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源；未接参考在线接口；版本 2.6 / 26。
- **未运行 Gradle 编译/测试/打包**；静态测试 `tools/test_round337_music_search.py` 通过，不能替代编译与真机验收。

## 静态验证
`python3 tools/test_round337_music_search.py`：文案 11 条逐字比对、规则函数/接线/边界文案、公告/文档/开源说明、括号配平与工具/版本/权限约束通过。