# Round267：iOS 分组式主题、解析页去公告、音乐排行榜重做

日期：2026-12-13
任务卡：`.tasks/round267-ios-music-resolver/`
验收方式：真实 Compose/layoutlib 截图（`:app:updateDebugScreenshotTest`）+ Kotlin 静态编译

## 做了什么

### 1. iOS 主题从“换色”改成“换结构”

- `ui/theme/Theme.kt`
  - `buildIosLightScheme`：背景 `#F2F2F7`、surface 纯白、`surfaceContainerLowest/Low/Container/High/Highest` 五级分层、系统蓝 `#007AFF`、系统绿 `#34C759`、系统橙 `#FF9500`、`outlineVariant #D1D1D6`、`surfaceTint` 透明。
  - `buildIosDarkScheme`：背景纯黑、surface `#1C1C1E`、浮层 `#2C2C2E/#3A3A3C/#48484A`、系统蓝 `#0A84FF`。
  - iOS 形状阶收紧为 8/10/14/18/22dp。
- `ui/theme/QfDesignSystem.kt`
  - iOS 卡片 12dp 圆角、0dp 阴影、0.5dp hairline；弹窗 14dp、底部 sheet 顶部 16dp；样式预览改成“分组白卡 · 12dp 小圆角”。
- `ui/theme/QfButtons.kt`
  - iOS filled button 14dp 圆角矩形，TextButton 8dp，不再用 Android 式胶囊。
- `ui/HomeScreen.kt`
  - iOS 首页改为 `IosHomeOverview`：34sp 大标题、日期/城市/温度副标题、右侧天气胶囊 + 设置；工具/收藏/最近三列统计白卡，0.5dp 分隔线。
  - iOS 工具卡去掉 116dp 巨型水印、蓝色渐变和重阴影，改纯白 + hairline。
  - iOS 分类 chip 改成灰色轨道 + 白色选中滑块的 segmented control（`PreviewCategoryRow` 与首页实际容器两处）。
  - 新增 `IosHomeFullPreview`，与 Google 完整首页共用 `HomeFullPreviewContent`。
- `ui/LiquidCapsuleNav.kt`
  - iOS 导航去掉 Material 选中色块，选中态改为系统蓝图标/文字，未选中灰色；背景 96% 白 + 0.5dp 描边，阴影 0。

### 2. 网盘解析页去公告

- `feature-yunx/.../QfPanResolverChrome.kt`：删除 `BadgedBox`、`Badge`、`Icons.Outlined.Campaign`、`unreadAnnouncementCount`、`onAnnouncements`。
- `feature-yunx/.../MainScreen.kt`：`QfPanTopBar` 调用同步去掉两个参数。
- 全局公告页、启动公告弹窗、首页公告入口未动（`unreadAnnouncementCount` 在 MainScreen 其它位置仍有使用）。

### 3. 音乐排行榜：可连续上拉 + 重做信息层级

- `media/MusicCatalogScreens.kt`
  - 拉取上限 50 → 100；新增 `PAGE_SIZE = 20`、`visibleCount`、`loadingMore`、`rememberLazyListState`。
  - `snapshotFlow` 监听列表最后可见项，距底部 5 项内自动追加 20 首；榜尾显示“已到榜尾 · 共 N 首”，也可点“继续上拉加载更多”。
  - 平台/分类切换、下拉刷新都会重置到 20 首，避免旧列表串台。
  - 官方榜目录从歌曲列表前面移到歌曲列表之后，主榜先出现；歌手榜也改为底部横滑。
  - 新增 `MusicRankingPreview`。
- `media/MusicRankingUi.kt`（新文件）
  - `RankingHero`：渐变榜头、平台/更新胶囊、总数、头名封面、播放全部/随机。
  - `RankingFilterBar`：平台胶囊 + 四段分类条（中性灰轨道、白色选中滑块，深色模式自适应）。
  - `RankingPodium`：2/1/3 视觉顺序、金/银/铜名次徽章、第一名更大封面。
  - `RankingSongRow`：序号、48dp 封面、歌名、歌手·专辑、音质标、播放按钮、0.5dp 分隔线。
  - `RankingListFooter`、`RankingSectionHeader`、`OfficialChartCard`、`ArtistRankCard`。

### 4. 截图入口

- `app/src/screenshotTest/.../GoogleThemeScreenshotTest.kt` 新增：
  - `IosHomeFullScreenshot`（iOS 完整首页）
  - `MusicRankingScreenshot`（音乐排行榜）
- 截图任务从 4 张增加到 6 张。

## 怎么验的

1. `:app:compileDebugKotlin`：`BUILD SUCCESSFUL in 3m15s`（首次失败于 `"$categoryTitle榜"` 被解析成标识符，已改 `${categoryTitle}榜`）。
2. `:app:updateDebugScreenshotTest`：`BUILD SUCCESSFUL in 4m17s`，随后修正 iOS 水印、榜单分段条、榜头高度、官方榜位置，再次 `BUILD SUCCESSFUL in 4m8s`。
3. `reference` 下 6 张 PNG：
   - `IosHomeFullScreenshot_iOS 完整首页_67296b71_0.png`
   - `MusicRankingScreenshot_音乐排行榜_a2c1f897_0.png`
   - 原 4 张 Google 截图仍在。
4. 人工看图：
   - iOS 首页：`#F2F2F7` 分组底、白色 12dp 卡片、0.5dp 边、大标题、三列统计卡、分段控件、导航无选中色块。
   - 音乐排行榜：渐变榜头、平台胶囊、四段分类条、2/1/3 领奖台、榜单歌曲行、音质标；首屏能看到第 4–7 名，列表继续上拉加载。
5. 静态检查：`QfPanResolverChrome.kt` 已无 `Campaign/BadgedBox/unreadAnnouncementCount/onAnnouncements`；全局公告仍保留。

## 没做什么

- 未打包 APK，未真机安装，未验证真实网络下的 QQ/酷狗/酷我/咪咕榜单返回上限。
- 未做 iOS 深色首页截图；深色色板已按 iOS 分组层级补齐，但未单独出图。
- 未给 iOS 单独做 Switch、Slider、日期选择器等系统控件的原生外观替换；本轮覆盖的是首页、卡片、按钮、导航、弹窗圆角。
- 未把音乐排行榜的官方榜目录做成独立二级页；它现在位于歌曲列表之后，横滑查看。
- 未实现真正“无限”榜单：各源榜单有上限，网易云完整榜约 100 首；UI 做到 100 首内分批上拉，超出需换推荐流，不能伪造排名。
- 未改播放/下载/解析业务逻辑，未动路由、Gradle/AGP/Kotlin 版本。

## 风险与后续

- 排行榜自动追加依赖 `LazyColumn` 的 `visibleItemsInfo`；如果以后把榜单嵌进别的滚动容器，需要重新验证阈值。
- iOS 14dp 弹窗圆角只覆盖 `QfPopupDefaults` 的调用方；仍有个别直接 `AlertDialog` 的旧页面，需要后续审计是否全部走 Qf 弹窗。
- 音乐模块自己的 `musicColorScheme` 可能与全局主题不同；排行榜截图用的是 `ThemeStyle.NATIVE`，真实音乐页颜色以音乐主题为准。
