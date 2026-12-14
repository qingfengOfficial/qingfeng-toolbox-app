# Round191 · 竖屏换线与发现榜单翻页缓存

- 版本：v2.9.9 / versionCode 62
- 日期：2026-12-07
- 基线：Round190 v2.9.8（发现榜单 + 短剧竖屏）

## 一、本轮目标

Round190 交付后 opencode 评审列出 5 条待办，其中"竖屏页无线路切换""入口不带当前集"已在本轮补齐；同时给发现榜单加翻页缓存、把 URL 校验改成可单测的纯 Kotlin 实现。

## 二、竖屏多线路

### 2.1 载荷升级 `VideoShortDramaScreen.kt`

- 新模型：`ShortDramaLine(name, episodes)`、`ShortDramaPlaylist(lines, activeLine)`。
- `encodeShortDramaPlaylist(lines, activeLine)`：`{"v":2,"a":线路序号,"l":[{"n":线路名,"e":[{"t","u"}…]}…]}` → URL-safe Base64（最多 6 条线路 × 500 集，单条 URL 截断 2048）。
- `decodeShortDramaPlaylist(payload)`：
  - `l` 数组逐条解析，空线路丢弃；
  - `a` 用 `coerceIn(0, lines.lastIndex)` 夹取；
  - 旧版数组载荷（Round190 的单线路 payload）自动降级为"线路 1"；
  - 只保留 http/https 直链。
- `parseShortDramaArray()` 抽成共用解析，`decodeShortDramaEpisodes()` 复用它。

### 2.2 播放逻辑

- `episodes` 从 `remember(payload)` 常量改为 `mutableStateOf`，`pagerState` 的 `pageCount` 读同一状态，换线后页数自动更新。
- `switchToLine(target)`：先把当前集进度落盘 → 记录 `currentIndex` → 换 `episodes` → `reloadToken += 1` → `pagerState.scrollToPage(同序号)`；换线按集数序号对齐，不回到第一集。
- `LaunchedEffect(pagerState.settledPage, resumeReady, episodes, reloadToken)` 统一驱动重载：翻页、换线、重试走同一通道，避免快滑时多次 settled 互相覆盖。
- 起播前校验 `isHttpUrl`，坏链直接显示"第 N 集直链无效"，不再交给 ExoPlayer 抛错。
- 选集面板顶部新增"线路"横排 chips，显示当前线路名；点击即换线并关闭面板。

### 2.3 入口

`VideoCmsDetailDialog` 的"竖屏连播"改由 `VideoCenterScreen` 用 `series.cmsLines`（无值时退回当前线路）编码全量线路；`activeLine` 按线路名匹配，`startIndex` 仍优先当前高亮集。

## 三、发现榜单翻页缓存 `VideoDiscovery.kt`

- `cmsPageCache`：`LinkedHashMap`（accessOrder=true，最多 12 页）+ 10 分钟 TTL，进程内有效，不落盘。
- `cmsBrowseCacheKey(source, filter, page)` = `id|endpoint|buildCmsBrowseQuery(...)`。
- `cacheCmsBrowsePage` 不缓存空结果（避免把一次失败固定 10 分钟）。
- `fetchCmsBrowsePage(..., useCache = true)`：命中直接返回，未命中请求后写缓存。
- UI：`loadPage(reset, force = false)`；右上角刷新 `force = true`，筛选/分类切换仍走缓存（同参数重复点击不重复请求）。

## 四、可测性改造

- `isHttpUrl` 由 `android.net.Uri` 改为纯字符串解析（`://` 定位 scheme → authority → host，拒绝含 `@` 的 authority 与空 host，HTTP 仍只允许本机/私网）。JVM 单测不再 `not mocked`。
- `VideoShortDramaScreen` 的 Base64 由 `android.util.Base64` 改为 `java.util.Base64`（API 26+，minSdk 29 满足），编码器 `withoutPadding()` 与旧载荷兼容。

## 五、测试

`app/src/test/java/.../media/VideoShortDramaPayloadTest.kt`（新增 6 例）：

1. `roundTripsMultiLinePlaylist`：两条线路往返、activeLine 保持、备份线路 URL 正确。
2. `dropsNonHttpLinksAndEmptyLines`：`ftp://` 与相对路径被剔除，坏线路整条丢弃。
3. `readsLegacyArrayPayload`：Round190 旧数组载荷 → 单线路"线路 1"。
4. `clampsActiveLineIntoRange`：activeLine=9 夹到 0。
5. `encodesAndDecodesSeriesTitle`：中文标题 Base64 往返。
6. `pageCacheHonoursTtlAndKeys`：命中、10 分钟过期、空结果不缓存、不同筛选不串页。

`--tests 'com.toolbox.allinone.media.*'`：**20 个测试全部通过**（含 Round190 的 5 个发现榜单用例、Round189 的 EPG 用例等）。

## 六、编译与门禁

- `:app:compileDebugKotlin` BUILD SUCCESSFUL（3m 44s，`round191_compile1.log`）。
- `:app:testDebugUnitTest --tests 'com.toolbox.allinone.media.*'` BUILD SUCCESSFUL（4m 08s，`round191_test2.log`）。
- 质量门禁仍为既有 1 ERROR（主题多限定符重复）+ 1 WARNING（版本期望 2.3），非本轮引入。

## 七、未做 / 风险

- 竖屏仍只有单 ExoPlayer，无邻页预加载；极快连续滑动可能有短暂黑帧。
- 缓存只在内存，进程重启后失效；不做 ETag / 条件请求。
- 多线路载荷随线路数线性变长，6 条线路 × 500 集会接近导航参数上限，已按 6/500 截断。
- 发现榜单仍未接 `ac=detail`、`by`、`lang`、`letter` 等扩展参数。
