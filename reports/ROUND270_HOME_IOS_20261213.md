# Round270 主界面实用功能收口与 iOS 系统配色

日期：2026-12-13
范围：只改主界面 `HomeScreen.kt` 与首页预览/截图；不扩散到设置、阅读器、播放器、文件工具或日期页。

## 目标

把首页的“最近使用 / 高质量工具 / 搜索 / 公告”四条使用路径补完整，并让 iOS 主题真正使用 Apple 系统色板与 iOS 控件语言，而不是只把品牌色换成蓝色。

## 实现

### 1. iOS 首页系统色

- 新增 `IosSystemPalette`，只在 iOS 主题下启用，浅色/深色成对：
  - 计算 `#007AFF / #0A84FF`
  - 文本 `#5856D6 / #5E5CE6`
  - 文件 `#FF9500 / #FF9F0A`
  - 阅读 `#34C759 / #30D158`
  - 媒体 `#FF2D55 / #FF375F`
  - 生活、效率 `#30B0C7 / #40C8E0`
  - 测量 `#32ADE6 / #64D2FF`
  - 设计 `#AF52DE / #BF5AF2`
  - 系统 `#8E8E93 / #8E8E93`
  - 数据 `#00C7BE / #63E6E2`
  - 安全 `#FF3B30 / #FF453A`
  - 开发 `#A2845E / #AC8E68`
  - 常用 `#007AFF / #0A84FF`
- 新增 `homeToolAccent(category)`：iOS 走系统色，其他主题回退全局 `ToolAccentColor`。全局 `ToolAccentColor` 未改，避免影响非首页页面。
- iOS 四处工具图标（`QualityToolCard`、`RecentCard`、`QuickEntryCell`、`ToolGridCard`）改成实色系统色底座 + 白色 glyph；非 iOS 仍是浅色底 + 彩色图标。
- “精选”角标、“进入 →”等小字号动作文字改用 `MaterialTheme.colorScheme.primary`（iOS 系统蓝），分类圆点保留分类系统色；小字不再用橙色/黄色导致对比度不足。
- iOS 顶栏在天气、设置之间补公告按钮，三个入口统一系统蓝；公告仍打开现有 `AnnouncementSheet`，不新建公告存储。

### 2. iOS 搜索栏

- 新增 `IosHomeSearchBar`：`BasicTextField`、40dp 高、10dp 圆角、`surfaceVariant` 82% 灰底、无 Material 指示线、左侧放大镜。
- 空态占位“搜索”；有输入时右侧圆形清除按钮。
- 聚焦时搜索栏右侧出现系统蓝“取消”，清空输入并收起键盘，符合 iOS `UISearchBar` 的交互。
- 键盘搜索键收起焦点并进入全局搜索；键盘搜索不再只是收键盘。
- 去掉了空态右侧的 Material `ManageSearch` 筛选图标，避免 iOS 搜索栏里混入 Material 控件语言。

### 3. 最近使用

- 无搜索词时“最近使用”区始终展示，不再因为 `recentItems` 为空整块消失。
- 有记录：横向 `RecentCard`。
- 无记录：`RecentEmptyCard`，文案“还没有最近使用 / 打开任意工具后，这里会自动记住”，点击进入全部工具。
- 顶部“最近”统计改为 `onRecent = { query = ""; selectedCategory = "全部"; scrollToRecent = true }`，由 `LaunchedEffect` 调 `animateScrollToItem(3)` 滚到“最近使用”标题；首页前三项固定为概览、今日状态、搜索，第 4 项是最近使用标题。
- 预览新增“最近空态”版本，统计同步显示“最近 0”，避免预览出现“最近 8 但空态”的矛盾。

### 4. 高质量工具

- 新增 `QUALITY_TOOL_ROUTES`，按 route 选取 7 项：
  - `QfRoutes.TOOL_HUB_READING`
  - `tool_music`
  - `QfRoutes.VIDEO_TOOLKIT`
  - `QfRoutes.VIDEO_CENTER`
  - `file_tools`
  - `QfRoutes.TOOL_HUB_TIME`
  - `QfRoutes.TOOL_HUB_DEVICE`
- 显示条件改为 `query.isBlank() && selectedCategory == "全部" && qualityTools.isNotEmpty()`，不再依赖“最近记录为空”。用户用过工具后精选区不会永久消失。
- 不再按中文名称匹配，工具改名不会静默丢卡；路由不存在的项会被过滤，不会崩溃。
- 预览同步为 7 项真实路由（阅读中心、音乐播放器、视频处理、视频播放器、文件与文档、时间与专注、设备与应用），标题显示“精选 7 项”。

### 5. iOS 其他首页细节

- iOS 分段控件选中文字从系统蓝改为 `onSurface`，靠白色滑块和字重表达选中，更接近 `UISegmentedControl`。
- iOS `HomeSectionLabel` 标题升至 `titleLarge`。
- iOS 完整/深色/空态预览高度统一 1000dp，能看到底部导航与空态卡。

## 验证

静态审计：

- `python3 tools/audit_home_ios.py`：53/53 通过。
- `python3 tools/audit_component_theme.py`：通过（Button 64 / OutlinedButton 57 / TextButton 76 / FilterChip 49 / FilledTonalButton 9 文件 alias 全覆盖）。
- `python3 tools/audit_theme_language.py`：通过。
- `python3 tools/audit_popup_shapes.py`：通过（AlertDialog 102、ModalBottomSheet 18、DatePickerDialog 1、TimePickerDialog 1、Dialog 4）。
- `python3 tools/audit_ios_controls.py`：通过（Round269 控件未回归）。

构建与截图：

- `:app:compileDebugKotlin`：BUILD SUCCESSFUL。
- `:app:updateDebugScreenshotTest`：BUILD SUCCESSFUL，更新：
  - `IosHomeFullScreenshot_iOS 完整首页_9ccc57ab_0.png`
  - `IosHomeDarkScreenshot_iOS 深色首页_79212b42_0.png`
  - `IosHomeEmptyScreenshot_iOS 最近空态_f2d550ab_0.png`
- 交付副本：
  - `预览截图/iOS主题-完整首页-2.0.png`
  - `预览截图/iOS深色首页-2.0.png`
  - `预览截图/iOS最近空态-2.0.png`

目视检查：

- 搜索栏已是干净 iOS 搜索框，无 Material 下划线/筛选图标；聚焦会出现“取消”。
- 首页工具图标为实色 iOS 系统色 + 白色 glyph，浅色/深色都成立。
- `高质量工具` 横向卡首屏是阅读中心（systemGreen）与音乐播放器（systemPink），标题“精选 7 项”。
- `最近使用` 空态卡与“最近 0”统计一致。
- iOS 分段控件是灰轨道 + 白色选中块，选中文字为标签色，不是蓝字。

## 边界与未做

- 未改 `LiquidCapsuleNav.kt`、`MainScreen.kt`、`QfIosControls.kt`、`Theme.kt` 或其他页面。
- 未改版本号（仍 `2.3 / 93`），未打包 APK。
- 当前无 ADB 设备与模拟器，`RecentEmptyCard` 点击、搜索聚焦“取消”、键盘搜索、最近滚动只有静态代码 + layoutlib 截图确认，未真机交互验证。
- 截图预览不是生产数据：预览固定 24 工具 / 6 收藏 / 8 最近；真实首页使用 `homeTools`、`favorites`、`recentItems`。预览中的 7 项高质量工具与生产路由一致，但被用户隐藏的工具不会显示。
- Round269 的全局 `Switch/Slider` 迁移仍在，用户只要求“只做主界面”，本轮未回退也未继续扩散；若需要严格收口，另起任务处理。
- 编译仍有 Material 图标弃用警告（`ManageSearch`、`DirectionsWalk`、`MenuBook`、`KeyboardArrowRight`、`Note`），不阻塞。
