# Round268 音乐排行榜真分页与推荐续流

日期：2026-12-13
任务卡：`.tasks/round268-music-pagination/`
验收：静态契约 28/28 + `:app:compileDebugKotlin` 通过 + `:app:updateDebugScreenshotTest` 通过

## 做了什么

### 1. 数据层：offset 真正传到各平台

- `MusicApiClient.kt`
  - `toplistAny(idx, limit, offset)`：直连先按 offset 取，失败再走 weapi/代理。
  - `rankingForCurrentPlatform(category, limit, offset)`：网易云、QQ、酷我、酷狗、咪咕都接收 offset；聚合热歌/新歌接口没有统一 offset，先多取再 `drop(offset)`。
  - 代理 `toplist(idx, limit, offset)` 同步支持截取，避免非直连模式仍返回第一页。
- `NcmDirectClient.kt`
  - `toplistGet(idx, limit, offset)` 在完整榜单 tracks 上按 offset 截取。
  - `toplist(idx, limit, offset)` 在 weapi 返回的 `list` 上按 offset 截取；网易云完整榜仍约 100 首上限。
- `LxMusicResolver.kt`
  - `discoverRanking(platform, category, limit, offset)` 统一入口。
  - QQ `song_begin=$safeOffset`。
  - 酷我按 `pn=页码&rn=每页` 取，再按页内偏移截取。
  - 酷狗按 `page=页码&pagesize=每页` 取，再按页内偏移截取。
  - 咪咕按 20 条/页循环收集，最后 `drop(offset).take(limit)`。
  - 榜单接口为空时回退平台搜索，搜索也按 `limit + offset` 多取后截取，不借用其它平台。

### 2. UI：首屏 20 首，滚到底请求下一页

`MusicCatalogScreens.kt`：

- 删除 `RANKING_FETCH_LIMIT = 100` 的一次性预取，改为 `RANKING_PAGE_SIZE = 20`。
- 首屏只请求 offset 0 的 20 首；`nextOffset` 记录已请求的原始页偏移。
- `snapshotFlow` 监听最后可见项，距底部 5 项内触发 `loadMore()`。
- `loadMore()` 用 `nextOffset` 请求下一页，追加前按 `rankingKey()` 去重：
  - `id > 0` 用 `id`；
  - 无 id 时用 `title|artist|album`，避免伪 id 全部为 0 时误合并。
- `hasMore` 由返回页大小和实际新增数判断；整页重复或空页立即停止翻页，转推荐，不制造重复排名。
- 加载失败保留已加载内容，页尾显示“加载失败 · 点此重试”；自动监听在错误状态下不重复请求。
- 切平台、切分类、下拉刷新都会重置 `nextOffset`、`hasMore`、推荐区、错误状态。
- 榜单行、推荐行、官方榜目录、歌手榜补稳定 key 与 `contentType`，减少滚动复用开销。

### 3. 推荐续流

- 榜单页取空后只调用一次 `loadRecommendations()`：
  - 优先 `dailyRecommendationsAny(40)`；
  - 为空时按分类用 `discoverHotAny(40)` / `discoverNewAny(40)`。
- 推荐结果排除榜单已出现歌曲，单独渲染“继续为你推荐”区，行首标“推荐”，不显示排名序号。
- 推荐区播放队列独立；榜单“播放全部/随机”仍只作用于 `allSongs` 榜单段。
- 推荐也取完/为空时，页尾明确显示“已到榜尾 · 暂无更多推荐”，不再循环请求。

### 4. UI 组件与预览

`MusicRankingUi.kt`：

- 新增 `RankingRecommendationRow`：推荐标签、封面、歌名、歌手·专辑、播放按钮、0.5dp 分隔线。
- `RankingListFooter` 改为 `loadedCount/hasMore/loadingMore/recommendationLoading/recommendationCount/recommendationLoaded/error` 七态，分别显示：
  - 加载下一页；
  - 继续上拉；
  - 正在加载推荐；
  - 已接推荐；
  - 榜单已完且无推荐；
  - 加载失败重试。
- `RankingHero` 的“共 N 首”改为“已加载 N 首”，因为分页后总数未知，不能把已加载数说成总榜数。

预览：

- `MusicCatalogScreens.kt` 的 `MusicRankingPreview` 增加推荐区和新的页尾状态。
- `GoogleThemeScreenshotTest.kt` 的排行榜截图高度 844dp→1100dp，给推荐区留空间。

## 怎么验的

1. 静态契约：

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_ranking_pagination.py
```

结果：28/28 通过，覆盖 offset 签名、QQ/酷我/酷狗/咪咕参数、UI `nextOffset/hasMore/推荐/去重/contentType`。

2. 编译：

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
```

结果：`BUILD SUCCESSFUL in 2m 11s`，退出码 0。

3. 截图：

```bash
./gradlew :app:updateDebugScreenshotTest --offline --no-daemon --console=plain
```

结果：`BUILD SUCCESSFUL in 4m 18s`；`reference` 下生成新版 `MusicRankingScreenshot_音乐排行榜_bc13a5ae_0.png`（288 KB）。截图主要验证榜头、分段条、领奖台、歌曲行；推荐区在 1100dp 视口下方，未完整入镜。

4. 真实接口旁证（不是 App 内验收）：

- QQ 榜单 `song_begin=20&song_num=20` 实际返回 20 首，首条“春娇与志明”，说明 QQ offset 生效。
- 酷我 `pn=2` 在当前网络返回 `{"success":false,"message":"The request is illegal!"}`。
- 酷狗 `page=2` 在当前网络返回 HTTP 503。
- 因此酷我/酷狗的“翻页可用”仍要以真机或可用网络复核；App 内失败会落到平台搜索兜底/榜尾状态，不会假装翻页成功。

## 没做什么

- 未打包 APK，未真机安装，未在 App 内连续上拉三页。
- 未验证 QQ/酷我/酷狗/咪咕全部平台的真实分页上限与鉴权差异；酷我/酷狗当前网络不可用。
- 网易云完整榜仍约 100 首；超过 100 接推荐流，不伪造 101 名以后排名。
- 推荐流一次 40 首，不是无限推荐；取完显示榜尾。
- 未改播放取链、下载、账号、公告、路由和 Gradle 依赖。
- 截图只覆盖首屏，推荐区未完整入镜；没有新增独立推荐区截图。

## 风险与后续

- 各平台榜单接口可能要求 Cookie/Referer 或反爬，offset 参数存在但服务端不一定稳定；当前遇到空页会停止，不会无限循环。
- 推荐区依赖 `dailyRecommendationsAny` / `discoverHotAny` / `discoverNewAny` 的网络结果；无登录时可能为空，页尾会显示“暂无更多推荐”。
- 如果后续把榜单嵌进别的滚动容器，`snapshotFlow` 的底部阈值需要重新校准。
- 建议下一轮真机验证 QQ 与网易云各连续上拉至少 3 页，并检查推荐区播放队列是否只包含推荐歌曲。
