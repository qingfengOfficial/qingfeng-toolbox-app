# Round253 — 音乐 API 平台内容隔离与列表扩容（2026-12-12）

## 目标

针对两条反馈落地：

1. 音乐列表太短，划一下就到底；
2. 选择哪个 API 平台，就必须展示该平台自己的内容，不能用网易云结果冒充 QQ / 酷狗 / 酷我 / 阿哔 / 汽水。

本轮只改源码并做 Kotlin 编译检查，未打包 APK、未真机验收。

## 平台内容隔离

### 发现页

`MusicApiClient` 的发现页入口改为严格按 `MusicSourceStore.searchPlatform` 分派：

- 网易云：官方热歌榜 / 新歌榜；每日推荐、推荐歌单、歌单广场、官方榜目录可用。
- QQ / 酷狗 / 酷我：各平台自己的分类榜单 `discoverRanking`；空结果只回退到**本平台**搜索“热歌榜 / 新歌榜”，不再回退网易云。
- 聚合：只有明确选择“聚合搜索”时才做多平台竞速/合并。
- 阿哔 / 汽水：没有稳定公开搜索/榜单通道，发现页热歌、新歌直接返回空，不再借用网易云内容。

`MusicDiscoverScreen`：

- 内存缓存增加 `platformKey`，缓存按平台隔离。
- 新增 `loadSeq` 竞态令牌，旧平台慢响应不能覆盖新平台。
- 新增 `switchContentPlatform()`：切换平台时清空热歌、新歌、歌单、榜单、热搜、每日推荐，并重载当前频道/搜索。
- 从搜索页/设置页切换平台后返回发现页，通过 `Lifecycle.Event.ON_RESUME` 检测平台变化并整体重载，避免页面停在旧平台内容。
- `MusicVoyageMasthead` 右侧显示当前平台标题 + 日期，例如“QQ 音乐 · 12月12日”。

### 搜索页

- 单曲搜索仍按当前平台分派。
- 专辑、歌手、歌单目录仅网易云/聚合可用；QQ/酷狗/酷我只支持单曲搜索，阿哔/汽水仅支持账号歌单。非支持平台直接返回空并显示能力说明，不再拿网易云目录冒充。
- 搜索页热搜词跟随平台切换重新加载；酷狗新增 `hotKeywordsKugou()`，不再回退网易云热搜。

### 排行榜页

- 切换平台或分类时先清空 `songs`、`officialCharts`、`topArtists`，再强制重载，避免旧平台榜单挂在新平台标题下。
- 官方榜目录、歌手榜仅网易云/聚合显示；其它平台返回空并由页面显示能力说明。

## 列表扩容

- 发现页热歌：40 → 60，展示不再截断到 20 条。
- 发现页新歌：30 → 50，展示不再截断到 20 条。
- 推荐歌单：24 → 30（首页横滑仍取 12，歌单频道取 24）。
- 每日推荐：40 → 50。
- 独立搜索页单曲：100 条；专辑/歌手/歌单目录：80 条。
- 热歌/新歌/飙升/原创频道：每榜 60 条。

说明：这是“单次请求更多”，不是 offset 无限翻页；平台接口本身返回不足时列表仍会短。真正加载更多需要同时改酷狗 `page`、酷我 `pn/rn`、QQ `page_num`、网易云 `offset/limit` 四套参数。

## 生活工具入口

- 工具网格、首页“高质量工具”、工具索引中的生活工具聚合入口已移除。
- `LifeToolsScreen` 标题为“生活工具”；五个二级工具仍以 `hiddenInGrid=true` 保留，可由搜索、收藏、自动化或旧快捷方式进入。

## 验证

- `./gradlew :app:compileDebugKotlin --offline --no-daemon`：`BUILD SUCCESSFUL in 3m 11s`（最后一轮）。
- 未执行 `assembleDebug`、Lint、单元测试、模拟器/真机安装。
- 未验证真实网络下 QQ/酷狗/酷我榜单接口的可用性；这些接口可能因平台风控/改版返回空。
- 阿哔/汽水目前仍无公开搜索/榜单，只有账号歌单能力，发现页与搜索页会显示明确空态。

## 相关文件

- `app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicDiscoverScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicSearchScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicCatalogScreens.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicVoyageUi.kt`
- `app/src/main/java/com/toolbox/allinone/media/LxMusicResolver.kt`
