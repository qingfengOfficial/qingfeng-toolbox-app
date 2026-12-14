# Round160 阅读器性能与章节导航修复（2.6.6 / vc34）

日期：2026-12-06
状态：源码修改完成，**未编译、未实机验证**
设计对照：`reports/reference/reader_round160_mock.png`

## 一、问题定位

### 1. 阅读文章界面下面为什么一直显示“下一章”

不是错觉，源码里确实有一条常驻底栏。

`ReaderHubScreen.kt` 的 `CustomSourceReaderOverlay` 在阅读状态下，`Column` 的最后一个子节点是一条 `Surface`，里面固定放：

- `上一章`
- `当前章 / 总章数`
- `下一章`

它不随滚动隐藏，也不只在章末出现，所以每一页正文下面都压着一条“下一章”。同时本地阅读器 `ReaderScreen` 的 `readerChromeVisible` 初始值是 `true`，一进文章就把底部章节面板展开，进一步放大了“下面怎么老有下一章”的感受。

### 2. 阅读器为什么卡、加载慢

按影响从大到小：

1. **每次进入同一章都重新全量分页**
   `OnlineChapterPager` 在 `content`、宽高、字号、行距、主题等任一变化时，都会在 `Dispatchers.Default` 重新跑 `ReaderLegadoPagination.paginateContent`。这一步包含 Jsoup/HTML 解析、全章字符测量、分页组装，没有任何缓存。退出再进同一章，等于全部重做。

2. **重排版时先清空页面，整屏转圈**
   原逻辑一分页就把 `pages` 清空，界面只剩 spinner；改字号、切主题、甚至某些重组都会触发。用户感知就是“一动就白屏、等很久”。

3. **点正文中间被映射成“返回目录”**
   原代码 `OnlineChapterPager(onToggleChrome = onShowContents)`：点一下正文中间不是呼出工具栏，而是直接退出章节回到目录。再点章节又触发整章加载和分页，形成“点一下就卡、退出又重进”的循环。

4. **常驻底栏压缩正文高度**
   底栏一直在 `Column` 里占高度，正文可视区变小；分页按较小高度算，页面数变多，排版和翻页都更重。

5. **章节切换没有预取**
   点“下一章”才开始请求下一章正文，网络等待叠加在分页等待上。

## 二、本轮修改

### `ReaderHubScreen.kt`

- 删除阅读状态下的常驻底部 `Surface`（上一章 / 页码 / 下一章）。
- 阅读浮层 `Column` 增加 `navigationBarsPadding()`，删掉底栏后正文不会压到系统导航条。
- `OnlineChapterPager(onToggleChrome = { })`：点正文中间不再退出目录，避免“点一下重新加载整章”。
- 打开章节成功后，在 IO 线程预取下一章正文，写入正文仓库自带的章节缓存；点“下一章”少等一次网络。
- 顶栏保持常驻，不参与显示/隐藏切换，避免 viewport 高度变化再次触发整章分页。

### `OnlineChapterPager.kt`

- 新增 `pagesContent`，记录当前 `pages` 对应的正文。
- 只有正文真正变化才把 `pageIndex` 归零；同章改字号/主题时保留当前页附近。
- 分页期间不再清空旧页：`pages.isEmpty() || pagesContent != content` 才整屏 loading；否则保留旧页，顶部显示一条细 `LinearProgressIndicator`。
- 分页完成后同时更新 `pages` 与 `pagesContent`，并对 `pageIndex` 做 `coerceIn`，页数减少时不会越界。
- 分页式阅读只在最后一页、且还有下一章时显示 `本章完 · 下一章`；页码从 bottom 40dp 下移到 8dp。
- 连续滚动模式仍在列表末尾提示“本章读完”，这是章末提示，不是常驻栏。

### `ReaderLegadoPagination.kt`

- 新增 `android.util.LruCache`，容量 4 章。
- `pageCacheKey` 组合：内容长度与 hash、章节 index/title、viewport、margin、字号、行距、前景色、字体 hash、首行缩进、对齐、baseUri/assetRoot、段间距、字间距。
- `paginateContent` 先查缓存，命中直接返回；非空结果写回缓存。文本路径和 HTML 路径都覆盖。
- 效果：同一章、同一排版参数再次进入，不再重复 Jsoup 解析和全章分页。

### `ReaderScreen.kt`

- `readerChromeVisible` 初始值从 `true` 改为 `false`：刚进本地文章是沉浸阅读，不再一打开就看到底部“上一章 / 下一章”；点中间才呼出工具栏。

## 三、预期效果与边界

预期：

- 阅读页底部不再常驻“下一章”，只有翻到本章最后一页才出现“本章完 · 下一章”。
- 点正文中间不再被踢回目录，不会因此重新加载整章。
- 二次进入同一章、同排版参数：直接复用分页缓存，明显减少等待。
- 改字号/行距/主题：旧页面保留，顶部细进度替代整屏 spinner，不再“一动就白”。
- 下一章正文提前预取，点“下一章”的网络等待减少。

边界（必须说明）：

- **没有编译、没有实机跑过**，以上是源码级修复，不宣称实测帧率或耗时。
- 首次打开一个从未读过的长章节，仍要做一次完整解析和分页；缓存只解决“重复进入/重复排版”。
- 在线章节本身受书源网络速度影响，预取只能减少下一次点击的等待，不能加速第一次请求。
- 顶栏当前常驻，没有做“全屏沉浸 + 点中间呼出顶栏”的 overlay 重构；之前尝试该重构时写坏过 `ReaderHubScreen.kt`，本轮选择稳定方案。若后续要做，需要单独一轮，并且保证顶栏不参与 `Column` 高度计算。

## 四、改动文件

- `app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/OnlineChapterPager.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderLegadoPagination.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`
- `app/build.gradle.kts`（2.6.6 / vc34）
- `CHANGELOG_v2.3.md`

## 五、建议的下一步

1. 在 ≥8 GB 内存的机器上编一次 debug 包，先验证阅读器能正常打开、翻页、章末切章。
2. 用一本 3000+ 章、单章 8k–20k 字的书测三个指标：首次打开耗时、二次进入耗时、改字号后首屏耗时。
3. 如果首次打开仍慢，下一轮做“首屏优先分页”：先排前 2–3 页立即显示，剩余页面后台补齐；这比继续加缓存更直接。
4. 若要全屏沉浸，单独重构 `CustomSourceReaderOverlay` 顶栏为 overlay，禁止改变 `OnlineChapterPager` 的可用高度。
