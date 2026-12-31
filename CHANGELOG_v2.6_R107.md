# 清风工具箱 v2.6 · R107 变更记录（2026-12-26）

## 主题：参考 Voyage 1.1.5 `music_search_*`（11 条）落地「音乐搜索增强」

### 新增
- `media/MusicSearchText.kt`：11 条 `music_search_*` 中文文案常量（`ALL_SOURCES` / `CLEAR` / `CLOSE` / `FOR` / `HINT` / `LOCAL` / `NONE` / `OPEN` / `PLACEHOLDER` / `SUGGEST` / `TRY_ALL`）。
- `media/MusicSearch.kt`
  - `MusicSearchLocalHit`：本机曲库命中快照（uri / title / artist / album / durationMs）。
  - `MusicSearchRules`：`forQuery`、`localSectionTitle`、`normalize`（忽略大小写与空格/标点）、`matchesLocal`（标题/歌手/专辑分词全命中）、`filterLocal`（标题完全匹配 > 前缀 > 包含 > 其他字段命中，同档按标题排序，默认上限 6 首）、`relatedQueries`（只取与关键词互相包含的历史/热搜词，去重且排除完全相同项，上限 8 条）、`shouldOfferAllSources`（非聚合平台返回 true）。

### 接线（`media/MusicSearchScreen.kt`）
- 搜索框：占位「搜索歌曲或歌手」、空输入提示「输入歌曲名或歌手名」、返回按钮描述「收起搜索」、清空按钮描述「清除」、搜索图标描述「搜索」。
- 平台栏：新增「全部平台」快捷筛选；切到聚合平台时持久化搜索平台并清空旧结果；已搜索过则自动用当前关键词重搜。
- 搜索结果：顶部显示「搜索“关键词”」；歌曲类型搜索同时过滤本机 MediaStore 曲库（首次搜索时扫描一次并缓存），展示「资料库中（N）」分区，点按直接以本地 Uri 进入播放页。
- 空结果：显示「未找到相关歌曲」+ 原平台说明；非聚合平台额外显示「可以试试同时搜索全部平台」并提供「全部平台」按钮一键重搜。
- 相关搜索：结果末尾以流式词片展示 `relatedQueries`，点按复用现有 `doSearch`。
- 在线搜索链路、搜索历史、热搜、联想、目录分类与既有播放逻辑不变。

## 边界与未做
- 在线搜索仍复用既有 `MusicApiClient` 链路；「全部平台」等价于既有聚合搜索平台，不新增接口、不并发直连多个平台。
- 本机曲库只读 MediaStore（复用 `scanAudioLibrary`），不申请新权限；扫描失败或为空时静默不显示资料库分区；不做本机音频内容识别。
- 相关搜索仅来自本机搜索历史与当前热搜，不额外联网生成；无相关词时不展示该分区。
- 不新增工具（工具中心仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round337_music_search.py`）不能替代编译与真机验收。

## 静态验证
- `python3 tools/test_round337_music_search.py`
- 回归：`test_round329`–`test_round336`（R99–R106）。