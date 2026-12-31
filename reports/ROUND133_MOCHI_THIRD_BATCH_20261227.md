# Round 133：第三批组件库页面落地（全局搜索 / 文件工具 / 数据中心 / 诊断中心 / 生活工具入口）

- 日期：2026-12-27
- 任务卡：`.tasks/r133-mochi-third-batch/brief.md`
- 版本：v2.6 / versionCode 26（未改动）
- 结论：**完成（静态改码 + 静态审计通过，未编译未打包）**。五个页面接入组件库主题桥及输入/芯片/列表组件；6 项静态检查全部通过。

## 一、本轮范围

R132 交付后用户说「继续下一步开发，先问我」，在互斥选项中明确选择**「直接继续 R133 第三批页面（仅静态）」**。按该选择本轮只改代码与静态审计，**不运行 Gradle 编译、不打包 APK**。

1. 全局搜索 `GlobalSearchScreen.kt`
2. 文件工具 `FileToolsScreen.kt`
3. 数据中心 `DataCenterScreen.kt`
4. 诊断中心 `DiagnosticScreen.kt`
5. 生活工具入口 `LifeToolsScreen.kt`（仅顶层 `LifeToolsScreen` 函数）

## 二、实现明细

### 1. 全局搜索 `GlobalSearchScreen.kt`

- 外层包 `MochiMaterialTheme(useMochiControls = true)`，覆盖 Scaffold 与起始面板。
- 搜索框 `OutlinedTextField` → `MochiTextField`：`placeholder`、`singleLine`、内置清除按钮 `clearButton = true`、前导搜索图标、`KeyboardOptions(imeAction = Search)` + `KeyboardActions(onSearch)` 保留「搜索即记历史」。
- 分类筛选、最近搜索、常用入口 `FilterChip`/`AssistChip` → `MochiChip(label, selected, onClick, leadingIcon)`。
- 搜索结果 `NativeSurfaceCard + ListItem` → `MochiListCard` + `MochiListRow`：保留按分组取图标、副标题最多两行、点击记搜索历史并 `navigate`。
- 空关键词起始面板三张 `NativeSurfaceCard` → `MochiListCard`；历史/快捷入口回调与清空历史逻辑不变。

### 2. 文件工具 `FileToolsScreen.kt`

- 外层包 `MochiMaterialTheme(useMochiControls = true)`。
- 「万能文件打开」「设备存储」两张卡 → `MochiListCard`，内部按钮、波浪进度与 SAF 多类型选择逻辑保留。
- 「文件能力」列表 `NativeSurfaceCard(onClick)` → `MochiListCard { MochiListRow(title, subtitle, leading, chevron, onClick) }`，保留 `file_preview_open` 走系统文件选择器、其余走 `navController.navigate(action.route)`。
- 「最近打开」列表 → `MochiListCard` + `MochiListRow`，保留清空最近文件与 `FileViewerRoute.create(uri)` 跳转；顶部概览 `QfMetricGrid`/`QfQuickActionRail`/`QfWavyProgress`/`FeatureHero`/`QfCapabilityPanel` 不变。

### 3. 数据中心 `DataCenterScreen.kt`

- 外层包 `MochiMaterialTheme(useMochiControls = true)`。
- 统计周期 `FilterChip` → `MochiChip`，周期卡与「下一步」卡 `NativeSurfaceCard` → `MochiListCard`。
- 「本周期概览」「数据模块」改为 `MochiListSection(header = ...)` + `MochiListRow`：
  - `DataRow` 改 `MochiListRow(title, leading = 圆角图标块, trailing = 主色数值)`；
  - `DataModuleLine` 改 `MochiListRow(title, subtitle, leading = 勾选/未勾选图标, value = 有数据/暂无)`；
  - 空概览文案加 `padding(16.dp)`。
- 「下一步」四个 `AssistChip` → `MochiChip`（保留前导图标与 `navigateTyped`）。
- `QfMetricHero`、`QfStatePanel`、`QfSkeletonList`、`ChartPeriod` 数据加载与刷新逻辑不变。

### 4. 诊断中心 `DiagnosticScreen.kt`

- 外层包 `MochiMaterialTheme(useMochiControls = true)`。
- 「系统状态」`NativeSurfaceCard` → `MochiListSection(header = "系统状态", footer = "Android … · API …")`：检查项经 `DiagnosticRow`（改 `MochiListRow` + 状态图标）输出，「页面转场动画」改 `MochiListRow(title, value)`。
- 「最近异常」「继续诊断」卡 → `MochiListCard`；错误日志文件名行改 `MochiListRow(leading = BugReport, chevron, onClick = SystemLogs)`；「查看全部错误日志」「网络诊断」「API 调试」「设备信息」「数据中心」`AssistChip` → `MochiChip`。
- 顶栏「复制诊断摘要」报告拼装与剪贴板/Toast 逻辑、`QfMetricHero`/`QfStatePanel` 与重新检测逻辑不变。

### 5. 生活工具入口 `LifeToolsScreen.kt`

- 仅改顶层 `LifeToolsScreen`：外层包 `MochiMaterialTheme(useMochiControls = true)`，分类 `FilterChip` → `MochiChip`，工具行 `NativeSurfaceCard + qfClickable` → `MochiListCard` + `MochiListRow(title, subtitle, leading = 主色图标块, trailing = 已开放 LockOpen, chevron, onClick)`，保留 `mvpRoute` 兼容解析与 `QfTypedRoute.LifeTool(tool.id)` 跳转。
- 同文件的 `WishCapsuleScreen` 等其他生活工作台屏幕本轮按 brief 边界不动，其 `NativeSurfaceCard` 留待后续批次。

## 三、静态审计更新

- `tools/audit_mochi_integration.py`：
  - 新增 R133 断言：五个页面文件存在；每页含 `MochiMaterialTheme(useMochiControls = true)` 与对应组件调用；花括号配平；无 `.navigate("` 字符串字面量跳转。
  - `GlobalSearchScreen.kt`、`FileToolsScreen.kt`、`DataCenterScreen.kt`、`DiagnosticScreen.kt` 整文件不得残留 `NativeSurfaceCard`；`LifeToolsScreen.kt` 只核对顶层 `LifeToolsScreen` 函数区间（同文件其他工作台屏幕本轮未改）。
  - 要求 `THIRD_PARTY_NOTICES.md` 含「R133 第三批页面组件库落地」；汇总输出更新为 R127~R133。
- `THIRD_PARTY_NOTICES.md` 追加「四十七、R133」章节；`CHANGELOG_v2.6.md` 追加第六十一节；未新增依赖、未复制上游源码、未改版本号。

## 四、验证

| 项目 | 结果 | 证据 |
| --- | --- | --- |
| `audit_theme_language.py` | 通过 | 任务卡 `verify.log` |
| `audit_ios_controls.py` | 通过 | 任务卡 `verify.log` |
| `audit_home_ios.py` | 53 项通过 | 任务卡 `verify.log` |
| `audit_mochi_integration.py` | R127~R133 通过 | 任务卡 `verify.log` |
| `qf_quality_gate.py` | 906 个 Kotlin 文件，Errors 0 / warnings 0 | 任务卡 `verify.log` |
| `qf_security_regression_check.py` | 17/17 通过 | 任务卡 `verify.log` |

静态核对：五页改动区间花括号/圆括号配平（GlobalSearch 110/110、FileTools 88/88、DataCenter 77/77、Diagnostic 84/84、LifeTools 顶层 21/21）；全仓 `.navigate("` 字面量 0；`versionCode 26` / `versionName 2.6` 未改；组件调用参数名与本地镜像 `7f70c868` 的 `MochiTextField`、`MochiChip`、`MochiListRow`、`MochiListSection`、`MochiListCard` 签名逐一核对。

## 五、未做与边界

- **未运行 Gradle 编译**、未打包 APK、未真机/模拟器运行、未跑 screenshotTest（用户明确选择仅静态）。
- 视觉与交互变化仅经源码级核对与静态审计；未编译验证，故不宣称「已可运行」。
- 生活工具文件内其他子工作台屏幕的 `NativeSurfaceCard` 未迁移；其他业务页面亦未在本轮范围内。
- 未改版本号、未新增依赖、未改路由契约/数据层/持久化键，未动用户附件与上游组件源码。