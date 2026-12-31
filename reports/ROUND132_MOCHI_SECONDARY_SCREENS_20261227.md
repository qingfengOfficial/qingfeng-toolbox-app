# Round 132：第二批组件库页面落地（工具中心 / 工作台 / 收藏 / 记录）

- 日期：2026-12-27
- 任务卡：`.tasks/r132-mochi-secondary-screens/brief.md`
- 版本：v2.6 / versionCode 26（未改动）
- 结论：**完成（静态改码 + 静态审计通过，未编译未打包）**。四个高频页面接入组件库主题桥与列表/输入/芯片组件；6 项静态检查全部通过。

## 一、本轮范围

在 R130（设置页、首页）和 R131（全量类型路由迁移 + release）之后，继续把已接入的组件库推广到第二批高频页面：

1. 工具中心 `ToolsScreen.kt`
2. 个人工作台 `WorkbenchScreen.kt`
3. 我的收藏 `FavoritesScreen.kt`
4. 记录 `RecordsScreen.kt`

用户只说了「继续下一步开发」，未明确说「允许编译」，按约定本轮**只做静态改码与静态审计，不运行 Gradle 编译、不打包 APK**。

## 二、实现明细

### 1. 工具中心 `ToolsScreen.kt`

- 外层接入 `MochiMaterialTheme(useMochiControls = true)`，覆盖主列表与详情底部弹层。
- 顶部搜索 `OutlinedTextField` → `MochiTextField`（`placeholder`、`singleLine`、内置清除按钮 `clearButton = true`、前导搜索图标）。
- 分类筛选 `QfFilterChip` → `MochiChip(label, selected, onClick)`，保留横向滚动行与分类逻辑。
- 「布局与入口」卡片与「功能工作台」轮播卡 `NativeSurfaceCard` → `MochiListCard`；按钮回调、分页指示点与工具卡片不变。
- 现有 `ToolCard` 的圆角/能力标签/收藏入口/详情弹层逻辑未改，仅受主题桥统一配色与控件外观。

### 2. 个人工作台 `WorkbenchScreen.kt`

- 外层接入 `MochiMaterialTheme(useMochiControls = true)`。
- 原「常用入口」四宫格按钮（全局搜索 / 我的收藏 / 使用记录 / 备份恢复）改为 `MochiListSection` + 4 个 `MochiListRow`，整行可点，保留 `navigateTyped` 跳转与 `launchSingleTop`。
- 最近使用、工具收藏、最近操作三块：有数据时改用 `MochiListSection` + `MochiListRow`（整行点击打开，`chevron` 指示，最近操作附带时间）；空数据时保留原章节标题与 `QfEmptyState`。
- `openWorkbenchTool` 的音乐/阅读路由映射与最近操作刷新逻辑未改。

### 3. 我的收藏 `FavoritesScreen.kt`

- 外层接入 `MochiMaterialTheme(useMochiControls = true)`。
- 顶部「跨模块收藏」概览卡改为 `MochiListCard` + `MochiListRow`，整行进入全局搜索。
- 新增私有 `FavoriteListCard`：内部 `MochiListCard` + `MochiListRow`，`onClick` 非空时带 `chevron = true`，支持 `leading`/`trailing` 槽位。
- 工具收藏、生活工具收藏、音乐收藏、视频收藏、置顶书籍、置顶备忘全部改用 `FavoriteListCard`；覆盖：
  - 工具/生活工具：整行点击打开，保留原分类色图标块与路由映射；
  - 音乐/视频/书籍/备忘：整行点击进入对应中心，行尾保留取消收藏/取消置顶按钮；
  - 数据加载 `LaunchedEffect`、变更监听 `DisposableEffect`、`AnimatedItemVisibility` 与 `animateItem` 懒加载 key 全部保留。

### 4. 记录 `RecordsScreen.kt`

- 外层接入 `MochiMaterialTheme(useMochiControls = true)`，覆盖 `Scaffold`、顶部栏与清空确认框。
- `RecordItem` 由 `QfSurface` + 自绘 Row 改为 `MochiListCard` + `MochiListRow`：标题为工具名，副标题合并动作/详情/时间，前导为历史图标块，行尾保留「再次打开」与「删除」按钮。
- 数据刷新、清空确认、按日统计与删除回调未改。

## 三、静态审计更新

- `tools/audit_mochi_integration.py`：
  - 新增 R132 断言：四个页面存在、均包裹主题桥并包含对应组件调用、花括号平衡、无字符串字面量跳转；工具中心不得残留自绘 `NativeSurfaceCard`。
  - 要求 `THIRD_PARTY_NOTICES.md` 含「R132 第二批页面组件库落地」章节。
  - 汇总输出更新为 R127~R132。
- `THIRD_PARTY_NOTICES.md`：追加「四十六、R132 第二批页面组件库落地」章节，写明未新增依赖/未复制新上游源码，仅调用已接入的公开组件。
- 未新增依赖，未改动任何上游组件源码，未改路由与数据层。

## 四、验证

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| `audit_theme_language.py` | 通过 | 任务卡 `verify.log` |
| `audit_ios_controls.py` | 通过 | 任务卡 `verify.log` |
| `audit_home_ios.py` | 53 项通过 | 任务卡 `verify.log` |
| `audit_mochi_integration.py` | R127~R132 通过 | 任务卡 `verify.log` |
| `qf_quality_gate.py` | 906 个 Kotlin 文件，Errors 0 / warnings 0 | 任务卡 `verify.log` |
| `qf_security_regression_check.py` | 17/17 通过 | 任务卡 `verify.log` |

静态核对：四个页面花括号/圆括号配平（Tools 159/159、Workbench 72/72、Favorites 121/121、Records 53/53）；全仓 `.navigate("` 字面量仍为 0；`versionCode 26` / `versionName 2.6` 未改。

## 五、未做与边界

- **未运行 Gradle 编译**、未打包 APK、未真机/模拟器运行、未跑 screenshotTest（用户未明确说「允许编译」）。
- 视觉变化只经过源码级核对与静态审计，组件库 API 参数名沿用 R130 已编译通过的调用方式（`MochiListCard`/`MochiListRow`/`MochiListSection`/`MochiMaterialTheme`）及 R130 首页已验证的 `MochiTextField`/`MochiChip` 参数。
- 未迁移的页面：全局搜索、生活工具、文件工具、数据与诊断等其余业务页仍使用原控件；可作为下一轮 R133 候选。
- 未改版本号、未新增依赖、未动路由/数据层/持久化键。