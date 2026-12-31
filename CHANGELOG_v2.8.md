# 清风工具箱 v2.8 更新公告记录

> 记录时间：2026-12-20（UTC+8）  
> 版本基线：versionName 2.8 / versionCode 28（R58）

## 一、天气地图内置化

- 移除 R57 的「在地图中打开 ↗」外跳逻辑（`Intent(Uri.parse("geo:..."))` 与 OpenStreetMap 网页回退），全屏天气地图不再离开应用。
- 全屏地图新增「定位当前城市」按钮：选中当前城市所在省份，并用当前城市投影坐标放大 2.4x 居中显示；地图卡入口文案改为「全屏地图」，整卡点击进入内置全屏地图。
- 随包底图仍由 `ChinaMapLoader.load` 读取 assets 资源，离线显示省界与南海诸岛；天气点位仍与首页地图卡共用缓存。

## 二、音乐平台切换更醒目

- 新增共享组件 `media/MusicPlatformSwitch.kt`：`MusicPlatformSwitchButton` 为主题色 14% 浅底胶囊 + 45% 主题色描边 + `SwapHoriz` 切换图标 +「平台」小字 + 平台名称 + `ArrowDropDown` 箭头。
- 替换发现页搜索条 `DiscoverSearchBar` 与搜索结果页 `MusicSearchScreen` 原来的透明底纯文字下拉，点击后仍弹出原平台菜单，逻辑不变。

## 三、清风影厅对齐 Voyage 底层设计（取链 / 信息显示 / 排版）

参考反编译的 Voyage 1.1.4 `CmsSource`、`CmsPlayList`、`PlayResolver` 与 `VodDetailPageKt`：

- **CMS 元数据**：`VideoEntry` 新增 `category/actor/director/score/updatedAt/cmsVodId`；`appleCmsEntry` 按 Voyage 解析 `type_name/vod_actor/vod_director/vod_douban_score|vod_score/vod_time/vod_content|vod_blurb`，并清理 HTML 标签与实体。
- **线路解析**：`parseAppleCmsPlayLines` 按 Voyage `CmsPlayList` 重写——`#`/换行分集、`$` 片段优先取首个 `http(s)://` 或 `//`（`//` 自动补 `https:`）、无 URL 且 ≥2 段时取第二段、单集无名标「正片」、多集无名标「第N集」、重复线路名追加序号、最多 12 条线路 / 每线路 500 集，保留画质降序。
- **详情懒补全**：新增 `fetchAppleCmsDetail(source, vodId)`，以 `ac=videolist&ids=<vod_id>` 请求单条详情，优先匹配 `vod_id`；影厅打开 CMS 详情时在 IO 线程懒补全线路与简介/导演/主演/评分/类型/更新时间，并回写列表与观看快照；失败提示「详情接口未返回更多信息」。
- **收藏持久化**：`CinemaFilm` 增加地区/类型/导演/主演/评分/更新状态/更新时间/`cmsSourceId`/`cmsVodId` 字段，`CinemaFavoriteStore` 同步读写；CMS 线路与直链持久化上限由 6 提升到 12。
- **分阶段取链**：新增 `media/onlinecinema/CinemaStreamResolver.kt`，对应 Voyage `ResolveStage`（解析播放页 → 嗅探网页资源 → 校验播放地址）与 `StreamVia`（直链 / 页面解析 / 网页嗅探）。直链直接进播放器；非直链播放前抓取播放页，按 Voyage 正则提取 `m3u8/mp4/flv/mpd`（同时支持相对路径、转义斜杠、过滤广告域名），页面无结果时尝试 iframe；候选地址用 Range 探针校验后再进入播放器，并携带 UA/Referer。解析失败在页面状态栏提示且不跳转。
- **详情页排版**：元信息卡展示评分（星标）、类型、地区、导演、主演、更新（状态+时间）；线路胶囊标注「直链/需解析」，选集支持正序/倒序切换与展开全部；新增「当前线路」信息条与「复制地址」按钮；补全中显示 loading 行。

## 四、验证

- `:app:compileDebugKotlin` BUILD SUCCESSFUL，8m43s（`/home/user/qf_r58_compile4.log`；首轮编译错误为 `CinemaPlayerSource?` 可空调用，已修正）。
- `:app:testDebugUnitTest` 全量 148 项全部通过（0 失败 0 错误，`/home/user/qf_r58_test6.log`）。新增 `CinemaVoyageAdapterTest` 4 项覆盖 Voyage 线路解析、重复线路名/正片默认、页面候选提取与广告过滤、直链判定。
- `:app:updateDebugScreenshotTest --tests CinemaShowcaseScreenshotTestKt` BUILD SUCCESSFUL，3m41s（`/home/user/qf_r58_shot1.log`）；`CinemaApiDetailShowcaseScreenshot` 重新渲染，确认元信息卡、直链/需解析线路标识、正序切换与复制地址条正常显示（`/home/user/qf_r58_cinema_detail.png`）。
- `:app:assembleRelease -x lintVital*`：首轮 `-Xmx2432m` 在 `optimizeReleaseResources` 因内存耗尽 aapt2 阻塞（`/home/user/qf_r58_release1.log`）；终止后以 `-Xmx1536m --max-workers=1` 增量重跑 BUILD SUCCESSFUL 3m29s（`/home/user/qf_r58_release2.log`）。
- 三架构 APK 经 `aapt2 dump badging` 确认 `versionCode='28' versionName='2.8'`、minSdk 29 / targetSdk 35、native-code 匹配；`apksigner verify --print-certs` 三包签名 SHA-256 均为 `8252166e...a6362d`，与 R57 一致；dex 标记命中 22 处。
- 未真机/模拟器安装点按；真实片源取链与详情接口返回需真机复核。
