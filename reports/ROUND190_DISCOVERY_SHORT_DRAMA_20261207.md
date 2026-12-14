# Round190 · 发现榜单（苹果CMS 分类浏览）+ 短剧竖屏连播

- 版本：v2.9.8 / versionCode 61
- 日期：2026-12-07
- 基线：Round189 v2.9.7（IPTV EPG、健康巡检、多线路）

## 一、本轮目标

按 P1 顺序继续把 Voyage 的在线影视能力移植进「清风影厅」：

1. **发现榜单**：不再只能用关键词搜索，能按分类 / 地区 / 年份 / 最新·热门浏览苹果CMS V10 片库。
2. **短剧竖屏**：把剧集播放从"横屏详情页选集"扩展为抖音式上下滑竖屏连播。

边界与历轮一致：不内置任何第三方片源、接口域名、站点规则；全部由用户自备并确认授权，只请求 http/https、限制响应大小、禁止跟随 3xx、不执行 JS、不绕过 DRM/登录/付费墙。

## 二、发现榜单

### 2.1 数据层 `media/VideoDiscovery.kt`（新增）

| 能力 | 实现 |
| --- | --- |
| 筛选模型 | `CmsBrowseFilter(typeId, area, year, sort)` |
| 查询拼装 | `buildCmsBrowseQuery(filter, page)` → `ac=list&t=&area=&year=&order=time\|hit&pg=`，无筛选时退化为 `ac=list&order=time&pg=1` |
| 统一请求 | `requestAppleCmsText(source, query)`：HTTPS 或私有 HTTP 校验、4 MiB 上限、禁 3xx、`parseHeaderMap` |
| 分类解析 | `parseAppleCmsCategories(json)`：读 `class[]` 的 `type_id/type_name/type_pid`，去重、空 id 丢弃、名称截断 40 |
| 分页解析 | `parseAppleCmsBrowsePage(json, source)`：`page/pagecount/total/list`，单页最多 100 条 |
| 抓取入口 | `fetchCmsBrowsePage(source, filter, page)`、`fetchCmsCategories(source)` |
| 条目映射 | `appleCmsEntry(json, source, index)` 由 `VideoCenterScreen` 内的原 inline 逻辑抽出，搜索与浏览共用同一套字段映射 |

### 2.2 界面层 `media/VideoDiscoveryScreen.kt`（新增）

- 模式 chips：`目录源 / 发现榜单 / 公开资料 / 公版片库`，挂在视频搜索页，`discoveryMode == "发现榜单"` 时整页切换。
- CMS 源 chips → 分类 chips → 地区（全部/大陆/美国/日本/韩国/香港/台湾/泰国/其他）→ 年份（全部/2026…2019）→ 排序（最新/热门）→ 刷新。
- **分类树**：按 `type_pid` 拆成两层。父级一行（`parentId` 为空、为 `0` 或父不在列表内视为顶级），选中父级后再出现"子类"行；父级超过 16 个折叠为"更多 / 收起"。
- 3 列海报网格复用 `VideoPosterRow`（该函数由 private 改 internal），底部"加载第 N 页"，带错误/空态与重试。

### 2.3 搜索页改造 `media/VideoCenterScreen.kt`

- `fetchAppleCmsEntries` 改为调用 `requestAppleCmsText` + `appleCmsEntry`，去掉重复的 HTTP/JSON 逻辑。
- `parseHeaderMap`、`firstAppleCmsPlayUrl`、`resolveCmsAsset`、`VideoPosterRow` 由 private 改 internal 供新页复用。
- `VideoTab.SEARCH` 分支改为 `if (discoveryMode == "发现榜单") VideoDiscoveryScreen(...) else LazyColumn{...}`。

## 三、短剧竖屏

### 3.1 编码与解码 `media/VideoShortDramaScreen.kt`（新增）

- `encodeShortDramaPayload(episodes)`：`[{"t","u"},…]` → URL-safe Base64，避免路由里塞长 URL。
- `encodeShortDramaTitle(title)`、`decodeShortDramaEpisodes(payload)`、`formatDramaClock(ms)`。
- 路由：`QfRoutes.SHORT_DRAMA_PLAY = "video_short_drama_play"`，`MainScreen` 注册 `...?payload={payload}&title={title}&index={index}`。

### 3.2 播放器结构

- **单 ExoPlayer 复用 + `VerticalPager`**：只有当前页承载视频，其余页为透明占位，只叠标题、底部渐变与进度条，避免多实例抢解码器。
- `beyondViewportPageCount = 1`（Compose foundation 1.11.4 的参数名，不是 `beyondBoundsPageCount`）。
- 交互：点击暂停/继续、底部 `Slider` 拖动 seek、`ScreenRotation` 切换 ZOOM/FIT、`ModalBottomSheet` 选集网格、`STATE_ENDED` 自动下一集。

### 3.3 采纳 opencode 评审后的加固

opencode（`--agent plan` 只读）第二轮评审指出 5 类问题，本轮全部落地：

1. **进度写错集**：`DisposableEffect(player)` 只以 player 为 key，闭包捕获初始 `currentIndex/episodes`。改为 `rememberUpdatedState` 保存最新索引与剧集列表，dispose 时取最新值。
2. **只有退出才保存**：新增 5 秒周期写入，播放中持续 `VideoCenterStore.updateProgress`（后台 IO），异常只 `runCatching` 吞掉，不打断播放。
3. **resume 竞态**：原来 `LaunchedEffect(Unit)` 读历史与 `LaunchedEffect(settledPage)` 起播并发，慢速 HLS 握手会吞掉 `seekTo`。改为 `resumeReady` 门闩，历史读完才起播；并用 `player.setMediaItem(item, resume)` 在 prepare 阶段定位，不再依赖 READY 后的裸 `seekTo`。
4. **同会话不更新 resume**：每次写进度同时更新内存 `resumeByUrl`，翻回上一集能接着播。
5. **入口未带当前集**：`VideoCmsDetailDialog` 的"竖屏连播"改为优先用详情页当前高亮剧集（`episodes.firstOrNull { it.url == entry.url }`），没有匹配再回落到第一集。

## 四、测试

`app/src/test/java/.../media/VideoDiscoveryTest.kt`（新增 5 例，全部通过）：

1. `buildsCmsBrowseQueryWithFilters`：`ac=list / t=2 / order=hit / pg=3 / area` URL 编码。
2. `defaultsToLatestSortWithoutFilters`：`ac=list&order=time&pg=1`。
3. `parsesAppleCmsClassTree`：父子 `type_pid`、空 id 坏数据丢弃。
4. `parsesBrowsePagePagination`：`page/pagecount/total/list`。
5. `keepsCategoryIdsBounded`：分类名截断 40。

**踩坑**：JVM 单测里 `org.json.JSONObject.optJSONArray` 抛 `not mocked`，前两次运行 3 例失败。修法是在 `app/build.gradle.kts` 补 `testImplementation("org.json:json:20180813")`（离线缓存内已有），让真实实现覆盖 android.jar 桩。

## 五、编译与门禁

- `:app:compileDebugKotlin`：BUILD SUCCESSFUL（3m 09s，`round190_compile3.log`）。
- `:app:testDebugUnitTest --tests ...VideoDiscoveryTest`：BUILD SUCCESSFUL（2m 38s，`round190_test3.log`）。
- `:app:assembleDebug`：见 `round190_assemble.log`。
- 质量门禁 `python3 tools/qf_quality_gate.py`：仍为既有 1 ERROR（`style/Theme.ToolboxApp` 多限定符重复）+ 1 WARNING（版本期望 2.3），非本轮引入。

## 六、未做 / 风险

- 竖屏页**没有线路切换**：仍以详情页选中的线路为准，跨线路要在详情页先换线。
- 快滑时只有 `settledPage` 触发换源，邻页无预加载；极快连续滑动可能出现短暂黑帧。
- 发现榜单只接苹果CMS V10 `ac=list`，未接 `ac=detail`、`by`、`lang`、`letter` 等扩展参数；分类只做两层，深层树会拍平。
- 未内置任何真实接口/剧集，真实性、限速、防盗链、竖屏手势适配均未真机逐项验收。
