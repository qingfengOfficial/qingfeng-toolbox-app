# 清风工具箱 v3.2 更新公告记录

> 记录时间：2026-12-21（UTC+8）  
> 版本基线：versionName 3.2 / versionCode 32（R62）  
> 主题：Bug 检查与动效增强 + 首页功能栏重设计 + 一键主题套装 + 音乐迷你播放器动效 + 阅读器 7 日统计与自动翻页

## 一、Bug 检查与动效原则落地

- 读取并应用四份技能：`doubao-ui-design`（信息层级与视觉工艺）、`find-animation-opportunities`（动效四道门与克制筛选）、`jetpack-compose-performance`（`references/animation.md`：动画读数延迟到 Draw/Layout，无限动画必须受开关保护）、`apple-design`（按压反馈、可中断、减少动态效果降级）。
- 修复/改进清单：
  1. `media/MusicTopBar.kt`：`MusicTopBarEqualizer` 旧实现直接调用 `rememberInfiniteTransition`，无视「应用动效」开关；现关闭动效时固定静止相位，不再创建无限动画，并读取 `LocalMotionScale` 调整周期。
  2. `media/MusicHomeScreen.kt`：主屏迷你播放器 `AnimatedVisibility` 入场/退场动画此前无条件执行；现遵循 `LocalMotionEnabled`，关闭时使用 `EnterTransition.None/ExitTransition.None`。
  3. `media/MediaMiniPlayer.kt`：Material3 `LinearProgressIndicator` 补 `gapSize = (-1).dp` 与 `drawStopIndicator = {}`，去掉进度末端默认停靠圆点；进度改用缓动追赶播放位置。
  4. `ui/theme/ThemePacks.kt` / `ThemeStudioScreen.kt`：浅色套装卡最初使用白字压浅底，预览自检发现后改为按背景亮度选择深/浅文字。
  5. `ui/theme/ThemeProfileStore.kt` / `ThemeProfileCodec.kt`：应用自定义方案或导入 `.qftheme` 后清除内置套装标记，避免主题工作室高亮错误。
  6. `ReaderHubScreen.kt`：阅读进度条同样去掉 Material3 默认停靠圆点，并增加 7 日柱图入场单次动画。

## 二、首页功能区（设置栏）重设计

- `ui/HomeScreen.kt`：
  - 新增 `HomeActionDock` + `HomeDockAction`：天气（带温度/城市）、公告、设置三项合并为同一行带图标与文字的胶囊动作栏，统一 42dp 点击高度与 `qfClickable` 按压缩放。
  - 非 iOS 概览卡：移除右上角天气小胶囊与两个 48dp 无文字图标，动作栏放到日期下方；颜色继承各主题 `heroChipBackground / heroContent / heroChipContent`，液态玻璃补半透明亮描边，原生渐变卡使用白色 18% 半透明胶囊，暖纸使用陶土色强调。
  - iOS 概览：动作栏放在大标题与日期下方，白底 `surface` + 0.5dp 发丝描边，天气文字用系统蓝，公告/设置为系统前景色；统计白卡紧随其后。
- 三张入口回调与路由保持不变，未改动首页搜索、最近使用、快捷入口、分类 chips 与工具卡逻辑。

## 三、主题功能增强：8 套一键主题套装

- 新增 `ui/theme/ThemePacks.kt`：
  - `ThemePack` 数据类（id/name/subtitle/style/colorSource/accent/mode/navStyle/shape/glassStrength/motionScale/fontFamily/fontScale/amoled/highContrast/backgroundAlpha + 三个预览色）与 `ThemePacks.all` 8 套人工校对组合：
    `aurora_glass` 极夜玻璃、`mist_glass` 晨雾玻璃、`paper_day` 暖纸书卷、`paper_night` 夜读暖纸、`ios_sky` 晴空圆角、`clear_amoled` 纯黑清朗、`google_forest` 松林清朗、`native_ink` 墨黑原生。
  - `ThemePacks.apply(context, pack)` 只写 `ThemeKeys` 白名单键并记录 `theme_pack_id`；`ThemePacks.current(context)` 读取当前套装。
- `ui/screens/ThemeStudioScreen.kt`：
  - 主题风格区之后新增「一键主题套装」横滑卡片（176dp 宽，深/浅色卡自动选文字色，三色预览条 + 当前套装标记），点卡片立即应用整套配置并刷新桌面小组件。
  - 手动点「应用」清除套装标记，允许继续微调；原有配色板、自定义 HEX、显示模式、字体、导航、壁纸、玻璃强度、动效速度、我的主题方案与 `.qftheme` 导入导出全部保留。

## 四、音乐 UI 与动效增强

- 新增 `media/MusicMiniMotion.kt`：`MiniEqualizerBars` 4 柱律动条，相位只在 Canvas Draw 阶段读取；播放且开启动效时循环，暂停或关闭动效时画静态低条，不创建无限动画；周期随 `LocalMotionScale` 缩放。
- `media/MusicTopBar.kt`：标题/副标题改用 `AnimatedContent(targetState = tab)`，开启动效时淡入 + 上滑，关闭时零时长淡入淡出。
- `media/MediaMiniPlayer.kt`：
  - 标题行左侧加入 `MiniEqualizerBars`，标题使用 `AnimatedContent` 淡入淡出；播放/暂停图标加入缩放 + 淡入淡出过渡。
  - 进度条改为 `animateFloatAsState` 缓动追赶（开启动效 LinearEasing 约 480ms，关闭时 snap），2.5dp 高度并去掉停靠圆点。
- `media/MusicVoyageComponents.kt`：Voyage 迷你条以律动条替换静态播放圆点；标题与播放/暂停图标加过渡；进度 Canvas 使用平滑值并在进度末端画圆点（0.01–0.995 区间）。
- 播放页核心逻辑、逐字歌词直线时钟与四套音乐主题信息排版未改动。

## 五、阅读器统计与自动翻页

- `reader/ReaderReadingStatsStore.kt`：
  - 新增按日历史（SharedPreferences `reader_stats_history`，格式 `yyyy-MM-dd=seconds|...`，保留最近 120 天），旧版仅 `reader_stats_day/seconds` 数据会自动并入历史。
  - 新增纯函数 `encodeHistory/decodeHistory`、`dailySeries(history, today, days)`、`streakDays(history, today)`、`totalSeconds(history)`；连续天数在今天未读时从昨天起算。
- `reader/ReaderHubScreen.kt`：
  - `ReadingPulseStrip` 新增「7 日阅读」柱状图（柱高按目标或周最大值比例、今日高亮、单次入场生长动画）、连续阅读天数与累计阅读分钟；保留今日分钟、目标胶囊循环与藏书/进行中/已读完三列。
  - 阅读中心「设置」页新增「快捷排版方案」四档（紧凑/标准/舒适/宽松，复用 `ReaderLayoutPreset`）与「自动翻页（每页停留）」关闭/5/10/15/30 秒。
- `reader/ReaderModels.kt`：`ReaderPreferences` 新增 `autoTurnSeconds` 与 `normalizedAutoTurnSeconds`（仅接受 0/5/10/15/30）。
- `reader/ReaderDefaultPreferencesStore.kt`、`data/reader/ReaderPreferencesRepository.kt`：读写 `auto_turn_seconds` / `autoTurnSeconds`，读入时非法值回退 0，兼容旧数据。
- `reader/ReaderScreen.kt`：
  - 新增自动翻页 `LaunchedEffect`：每秒倒计时，到点调用既有 `turnReaderPage(true)`，复用点击/滑动/仿真卷页/覆盖/平移/滚动全部翻页逻辑；打开菜单/设置、划选文字、后台暂停、重排中自动暂停并清零；换页或换章后重新计时。
  - 阅读界面右下角新增倒计时胶囊（圆形进度 + 剩余秒数），点按可重置计时；设置面板「翻页与交互」新增自动翻页档位按钮与说明。

## 六、GitHub 高星参考与 clean-room 边界

- 通过 `gh-proxy.org` 查询 GitHub API（直连 api.github.com 仍为 403 限流）：
  - `gedoor/legado` 约 47,438★，仓库未声明许可证 → 仅参考阅读统计卡信息顺序与自动翻页设置思路。
  - `readest/readest` 约 27,546★，AGPL-3.0 → 仅参考周视图统计与主题预设卡思路。
  - `RetroMusicPlayer/RetroMusicPlayer` 约 5,449★，GPL-3.0 → 仅参考迷你播放器律动条/标题与图标过渡/平滑进度交互。
- 本轮所有实现均由项目原有 Compose 组件与纯 Kotlin 代码 clean-room 编写，未复制、翻译或改写上游源码、布局、图标、样式表或资源；已在 `THIRD_PARTY_NOTICES.md` 第二十六节登记仓库、星标、许可与借鉴边界。

## 七、测试与验证（详见报告）

- JVM 单测：新增 `ui/theme/ThemePacksTest.kt`（3 项）、`reader/ReaderReadingStatsTest.kt`（7 项）；全量 `:app:testDebugUnitTest` BUILD SUCCESSFUL，**184/184 通过**（0 失败 0 错误 0 跳过）。
- 截图测试：新增 `R62ShowcaseScreenshotTest.kt` 4 张（液态玻璃首页功能区、iOS 首页功能区、一键主题套装、Voyage 迷你播放器），`:app:updateDebugScreenshotTest` 首跑通过并目视检查；首跑发现浅色套装卡白字不可读，修复 `ThemePackCard`（按背景亮度选深/浅文字）后，Debug 全量编译在 4GB 云主机多次 OOM（`-Xmx1800m` OOM，`2600m/3000m` 长时间 GC 抖动，容器禁止 `swapon`），**修复后的主题套装预览图未重渲染**，该张旧图不作为修复后证据交付；其余 3 张预览正常。
- Release：`:app:compileReleaseKotlin`（使用 R61 保留的 Release 增量缓存，2300m 堆）BUILD SUCCESSFUL 5m29s；`:app:mergeDexRelease` 5m14s；`:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` 3m39s；三 ABI 包通过 aapt2/apksigner/dex/sha256 校验；详见 `reports/ROUND291_R62_BUGFIX_MOTION_THEME_READER_20261221.md`。

## 八、未验证边界

- 无 ADB / 真机 / 模拟器：首页动作栏按压手感、主题套装切换、迷你播放器律动、自动翻页节奏与倒计时胶囊、7 日柱图在真机上的实际观感均未实测；layoutlib 截图只能验证静态布局，不能替代真机验收。
- 修复后的主题套装卡预览图未重渲染（Debug 全量编译 4GB 内存不足），需在真机或内存 ≥8GB 构建机补拍确认晨雾玻璃/暖纸书卷文字清晰；Release 编译已包含该修复并通过。
- 自动翻页在超长章节重排、仿真卷页进行中或极低内存设备上的边界表现未做真机压力测试；当前策略是在重排/卷页占用时跳过本轮并将计时归零，下次换页重新计时。
- 7 日统计依赖设备本地日期（`LocalDate.now()`），跨时区/手动改系统日期会产生按字符串日期的历史分段；不做云同步。