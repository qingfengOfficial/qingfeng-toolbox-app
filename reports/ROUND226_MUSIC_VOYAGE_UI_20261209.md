# Round226：音乐模块 Voyage 样式重做

日期：2026-12-09  
版本：`2.3 / versionCode 93`（未升版本）  
状态：**源码已改，未运行 Gradle、未生成 APK**（按你“先不编译”的要求）。

## 1. 这轮做了什么

这轮不是再加功能入口，而是把音乐模块的视觉和信息层级整体拉到 Voyage 1.0.17 的方向：米纸底、陶土红、衬线标题、纸卡列表，同时保留清风原有的播放、歌单、收藏、下载和 LX 音源链路。

### 1.1 Voyage 设计令牌
新增 `MusicVoyage.kt`：

- 浅色：米纸 `#F4EDE1`、纸卡 `#FFFAF2`、深墨 `#2B211A`、陶土红 `#C0543A`；
- 深色：深咖啡 `#14100D`、焦糖卡 `#241D17`、米白 `#F5EADB`、亮陶土 `#E27A5D`；
- 提供 `panelBrush`、`heroBrush`、`pageBrush`、`playerBrush`，以及衬线标题字体 `DisplayFamily`（系统 `FontFamily.Serif`，中文落到 Noto Serif CJK）。

### 1.2 音乐主题新增 `voyage`
`MusicGlass.kt`：

- `MusicThemePrefs.STYLE_VOYAGE = "voyage"`，`MusicThemeState.isVoyage()` 和 `voyageColorScheme()` 落地；
- 全新安装默认 Voyage；老用户如果还是默认的 `glass`，首次启动自动迁移到 Voyage，已主动选过 `native/ios` 的保持原样；
- Voyage 固定陶土红配色，不受自定义 HEX/预设色影响，避免米纸底被青紫染脏；
- `musicCardColor` 在 Voyage 下返回纸卡底色，其它三套仍是透明；
- 主题面板新增 Voyage 选项，并改成 Voyage / 原生 / 液态玻璃 / iOS 四个 chip。

`MusicThemeSheet.kt`、`MusicMineScreen.kt` 同步了入口文案。

### 1.3 悬浮件与背景
- `MusicAmbientBackdrop` 增加 Voyage 分支：米纸/深咖啡纵向渐层 + 两团低透明度陶土红/焦糖光斑，不再用高饱和玻璃光斑；
- `MusicTopBar` 在 Voyage 下改为通栏纸面顶栏，1dp 暖色描边、陶土红方形图标、`VOYAGE · 今日音乐推荐` 副标题；
- `MusicStyledNavBar` 在 Voyage 下改为纸面胶囊，选中项是整块陶土红、米白图标/文字，未选中是暖棕；
- `MediaMiniPlayer` 同步为纸面卡 + 暖色描边 + 深墨文字。

### 1.4 发现页：刊头、每日推荐主卡、歌单架
新增 `MusicVoyageUi.kt`：

- `MusicVoyageMasthead`：日期、`晚上好，听点好的` 衬线大标题、诗句副标题、热歌/收藏/歌单三个统计；
- `MusicVoyageHero`：陶土红渐变主卡，大封面、`DAILY MIX · 今日推荐`、立即播放/换一批；
- `MusicVoyagePlaylistShelf`：横向歌单架，132dp 纸卡，名称两行、曲目数和播放量；
- `MusicVoyageLibraryStats`：本地库的“你的唱片架”统计带（曲目/歌手/专辑/总时长）。

`MusicDiscoverScreen.kt` 只在 `MusicThemeState.isVoyage()` 时插入这三块；发现页搜索框、频道胶囊、榜单大卡、歌曲/榜单行同步纸卡化：

- 搜索框改纸卡底、暖色描边；
- 榜单大卡改陶土红渐变、米白衬线标题；
- 热歌/榜单行加 16dp 纸卡、48dp 封面、序号陶土红衬线字；
- 歌单行保留原有行为，颜色/字体跟随 Voyage scheme。

### 1.5 本地库
`MusicLibraryScreen.kt`：

- 顶部增加 Voyage 统计带，数据来自当前扫描/筛选结果，不额外扫盘；
- 本地歌曲行改纸卡 + 46dp 封面 + 衬线歌名，保留“加入歌单/时长/大小”；
- 分组视图、排序、播放队列、权限申请和联网补封面逻辑不动。

### 1.6 收藏页
`MusicCloudScreen.kt`：收藏标题改衬线字、收藏歌曲行加 Voyage 纸卡和暖色描边，收藏/取消收藏逻辑不动。

### 1.7 播放页
`MediaPlayerScreen.kt`：

- 播放页用 `MaterialTheme(musicColorScheme(...))` 包住，播放按钮/滑杆/喜欢等主色在 Voyage 下自动变陶土红；
- 背景改为 `MusicVoyage.playerBrush`：封面主色 + 深咖啡 + 近黑，保留黑胶、唱针、旋转和封面取色；
- 顶栏“正在聆听”、衬线歌名、米白辅助信息、歌词页底色同步暖化；
- 不改播放/取链/音源切换/队列/定时/倍速逻辑。

## 2. 设计对照

`reports/reference/music_round226_voyage_mock.png`  
三联 390×844：发现、本地、播放。HTML 源文件同目录 `music_round226_voyage_mock.html`，Chromium 截图，无脚本/控制台/裂图错误。

## 3. 改动文件

新增：

- `app/src/main/java/com/toolbox/allinone/media/MusicVoyage.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicVoyageUi.kt`

修改：

- `MusicGlass.kt`
- `MusicThemeSheet.kt`
- `MusicHomeScreen.kt`
- `MusicVisuals.kt`
- `MusicTopBar.kt`
- `MusicStyledNavBar.kt`
- `MediaMiniPlayer.kt`
- `MusicDiscoverScreen.kt`
- `MusicLibraryScreen.kt`
- `MusicCloudScreen.kt`
- `MusicMineScreen.kt`
- `MediaPlayerScreen.kt`

## 4. 验证与边界

已完成：

- 14 个改动 Kotlin 文件用 Kotlin 2.4.21 parser 做语法级检查：**没有 `expecting/unexpected/unclosed` 等语法错误**；因未带完整 Compose/Android 依赖，报出的都是 unresolved reference，属于检查方式限制，不代表编译通过。
- 设计对照 HTML 用 `shot.py` 渲染：`STATUS: OK`、`scriptSyntax: PASS`、`markupIntegrity: PASS`、`consoleErrors: 0`、`brokenImages: 0`。

未执行：

- 未运行 `:app:compileDebugKotlin` / `assembleDebug`；
- 未生成新 APK；
- 未真机验证主题迁移、发现页主卡点击、播放页配色、浅色/深色切换。

已知边界：

- Voyage 只覆盖音乐模块，不影响全局主题、阅读器、视频中心；
- `FontFamily.Serif` 依赖系统衬线字体，极简 ROM 可能回退到默认无衬线；
- 老用户从 glass 自动迁移到 Voyage 是一次性行为；想回液态玻璃可在“我的 → 音乐主题”切回。
