# Round 130：组件库全量落地（设置页、首页、类型路由、标签图标按钮）

- 日期：2026-12-27
- 任务卡：`.tasks/r130-mochi-full-rollout/brief.md`
- 版本：v2.6 / versionCode 26（未改动）
- 结论：**完成（四个方向均有落地）**。离线 `:app:compileDebugKotlin` 第 2 轮 **BUILD SUCCESSFUL in 4m 21s（0 error）**；4 项静态审计全部通过。

## 一、本轮范围

用户在前一轮询问下一步方向时选择「全部」，并选择「仅静态审计 + 离线编译」。因此本轮同时落地：

1. 补齐 R129 跳过的 `MochiLabeledIconButton`；
2. 设置页组件化改造；
3. 首页组件与主题适配；
4. 导航迁移为类型安全路由。

## 二、实现明细

### 1. 补齐 MochiLabeledIconButton

- 新增 `app/src/main/java/ui/feice/mochi/basic/MochiLabeledIconButton.kt`（Apache-2.0 衍生，保留上游许可头与适配说明）。
- 上游 main 实现依赖核心库 internal 的 `ButtonCore`、`bodyGlassSpec`、`IconLabel`；官方 0.7.0 AAR 中这些符号仍为 internal。
- 本轮不替换整套按钮内核，按上游公开 API 与外观语义做等价实现：圆形图标按钮复用 0.7.0 公开 `MochiIconButton`（保留 `style`/`colors`/`size`/`enabled` 与按压缩放弹簧），下方标签用 `MochiTheme.textStyles.footnote`，整格 `clickable` 提供点击与 `Role.Button` 无障碍语义，图标节点 `clearAndSetSemantics {}` 避免重复朗读。
- 未纳入同文件的 `MochiLabeledIconDropdown`（依赖内部菜单内核）。
- 图册 `GalleryMainAdditions` 新增「带标签图标按钮」分区：分享 / 下载 / 更多三个并排按钮（`Modifier.weight(1f)`），点击弹提示。

### 2. 设置页组件化改造

文件：`app/src/main/java/com/toolbox/allinone/ui/screens/SettingsScreen.kt`

- 主列表外层包裹 `MochiMaterialTheme(useMochiControls = true)`，把当前 Material 3 配色/字阶/圆角桥接给组件库，不改主题系统。
- `SettingsSection`：标题改 `MochiTheme.textStyles.navTitle`，副标题改 `footnote`。
- `SettingsCard`：由自绘 `Surface` 改为 `MochiListCard`（连续圆角、分组卡片底色、内建行分隔容器）。
- `SettingsItem`：由自绘 `Row` 改为 `MochiListRow`（标题/副标题字阶、行尾箭头、按压缩放由组件库提供），左侧保留 36dp 图标块与 `QfShapes26.small` 连续圆角。
- `SettingsSwitch`：改为 `MochiListRow` + `MochiSwitch`（弹簧滑块、触感与主题配色统一）。
- 所有设置项、回调签名、持久化读写逻辑保持不变。

### 3. 首页组件与主题适配

文件：`app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt`

- 首页主列表包裹 `MochiMaterialTheme(useMochiControls = true)`。
- 非 iOS 搜索框由 Material `TextField` 改为 `MochiTextField`（内置清除按钮、前导搜索图标、尾部全局搜索按钮）。
- 分类筛选芯片 `CategoryChip` 由自绘 `Surface` 改为 `MochiChip`（选中缩放、按压反馈统一）。
- 概览卡操作栏 `HomeDockAction` 改为 `MochiLabeledIconButton`（38dp 圆形按钮 + 标签，按传入的容器色/前景色构造 `MochiButtonColors`，并通过 `LocalContentColor` 传递标签颜色）。
- 首页设置、全局搜索、工具页入口改用类型路由。

### 4. 类型安全路由层

文件：`app/src/main/java/com/toolbox/allinone/ui/QfTypedRoutes.kt`、`Navigation.kt`、`MainScreen.kt`、`HomeScreen.kt`

- 新增 `sealed class QfTypedRoute(val route: String)`：26 个 `data object`（Home/Tools/Records/Settings/Weather/Clock/Calendar/Calculator/Memo/Health/Device/Compass/Favorites/Workbench/GlobalSearch/BackupRestore/Statistics/FileTools/ThemeStudio/Notifications/Permissions/SecretVault/Automation/Infrared/DesignPreview/MochiGallery）+ 3 个参数化数据类（`LifeTool`、`ToolHub`、`PlaylistDetail`）。
- 兼容桥：`QfTypedRoute.fromLegacy(route)` 把旧字符串路由解析为类型路由，未知路由返回 null；`fromScreen(screen)` 供底栏使用。
- 扩展函数：`NavController.navigateTyped(route, builder)` 与 `NavController.navigateRootTabTyped(route)`（保存/恢复返回栈，行为与旧 `navigateToRootTab` 一致）。
- `Navigation.kt` 的 `navigateToRootTab` 优先走类型路由，未迁移的仍走原字符串分支。
- `MainScreen.kt`：`NavHost` 起始页、根 Tab、天气/时钟/日历/指南针、设置页 8 个入口、设计预览与图册改用 `QfTypedRoute`；`initialRoute` 先经 `fromLegacy` 解析再跳转。
- 未迁移的 160+ 业务路由保留字符串注册与兼容桥，避免一次性重写全站导航。

## 三、静态审计更新

- `tools/audit_mochi_integration.py`：新增 R130 断言（`MochiLabeledIconButton.kt` 存在 + SPDX + 关键符号；`SecondaryClick.kt` 不得存在；`QfTypedRoutes.kt` 密封类/兼容桥/扩展函数/≥20 个类型对象；MainScreen 起始页与根 Tab/设置/图册改为类型路由且无旧字符串注册残留；Navigation 与 Home 的类型路由调用；设置页/首页组件化调用；第三方声明 R130 章节）。
- `tools/audit_ios_controls.py`：原本检查 `SettingsCard/SettingsItem` 的旧自绘实现，改为检查组件库主题桥 + `MochiListCard`/`MochiListRow`/`MochiSwitch` + 图标块 `QfShapes26.small`。
- `tools/audit_home_ios.py`：搜索栏改为检查 `MochiTextField(`；最近使用空态入口检查 `QfTypedRoute.Tools`；iOS 分段选中文字检查改为 `MochiChip(`（芯片样式由主题桥控制）。
- `THIRD_PARTY_NOTICES.md`：追加「四十五、R130 组件库全量落地」章节。

## 四、验证

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| 4 项静态审计（theme_language / ios_controls / home_ios / mochi_integration） | 全部通过 | `.tasks/r130-mochi-full-rollout/verify.log` |
| 离线 `:app:compileDebugKotlin` 第 1 轮 | 失败：仅 3 个错误，`HomeScreen` 的 `navController` 为 `NavController` 而类型路由扩展定义在 `NavHostController` 上（3m53s） | `build_r130_try1.log` |
| 第 2 轮 | **BUILD SUCCESSFUL in 4m 21s，0 error**（仅既有 `ArrowBack` 弃用告警） | `build_r130_try2.log` |

修复方式：将 `navigateTyped` / `navigateRootTabTyped` 接收者从 `NavHostController` 放宽为 `NavController`（`NavHostController` 是其子类，底栏调用同样可用），同步更新审计断言。

## 五、未做与边界

- 未打包 APK（用户选择仅静态审计 + 离线编译）、未真机/模拟器运行、未跑 screenshotTest。
- 类型安全路由只覆盖导航壳层、根 Tab、设置页主要入口、设计预览与图册；其余 160+ 业务路由继续经字符串路由兼容桥运行，未逐条迁移。
- 因官方 0.7.0 未公开按钮内核，`MochiLabeledIconButton` 为使用公开 API 的等价实现（非上游文件逐字复制），`MochiLabeledIconDropdown` 未纳入。
- 首页/设置页的视觉变化只经过编译与静态检查，尚未通过真机截图确认。
- versionCode 26 / versionName 2.6 未改；未引入新依赖；未改数据层与业务逻辑。