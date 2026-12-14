# R217 桌面小组件 iOS 化重做（v2.9.35 / versionCode 88）

日期：2026-12-08
与 opencode（`opencode/big-pickle`，`--agent plan` 只读）共同规划；按用户要求只改源码、未编译。opencode 给的最小风险顺序：先动 token → 背景 drawable → 布局 → 渲染入口，保留全部 view id 兼容旧实例。

## 一、设计目标（iOS 组件语言）
| 维度 | 旧版 | 新版 |
|---|---|---|
| 圆角 | 28dp | 22dp 连续圆角 |
| 背景 | 玻璃渐变+1dp 边框+内高光 | 纯色浅灰 `#F7F7FA` / 深色 `#1C1C1E`，0.5dp 极细描边 |
| 左侧 | 3dp 彩色竖条 | 删除（宽度 0 + GONE） |
| 图标 | 彩色圆角底板 | 透明底板，只留符号 |
| 页脚 | 胶囊按钮 | 透明底 + iOS 系统色文字 |
| 字号 | 标题 11-14sp 混排 | 标题 13sp、辅助 11-12sp，数值保持 26-38sp |
| 强调色 | 自定义蓝/青/橙 | iOS 系统色：蓝 #007AFF、绿 #34C759、紫 #AF52DE、橙 #FF9500、粉 #FF2D55、红 #FF3B30、青 #30B0C7、靛 #5856D6 |

## 二、落地改动
### 令牌与颜色
- `WidgetDesign`：圆角 28→22；内边距 small/compact/wide = 14/16/18；主数值 28/34/38；次级 12sp、三级 11sp。
- 浅色 `#1C1C1E / #6E6E73 / #007AFF / #F7F7FA`；深色 `#FFFFFF / #EBEBF5 / #0A84FF / #1C1C1E`；绿/蓝/红改为 iOS systemGreen/systemBlue/systemRed。

### 背景与组件皮肤
- 新增 `widget_bg_ios_light.xml` / `widget_bg_ios_dark.xml`：22dp 纯色 + 0.5dp 极细描边，无渐变高光。
- `widget_bg_qf_surface(.dark)` 同步改为 iOS 纯色，保证旧入口/预览不出现旧玻璃。
- `widget_icon_surface(.dark)`、`widget_action_surface(.dark)` 改为全透明，去掉图标底板和页脚胶囊。
- `WidgetComponents.applyTheme`：隐藏 `widget_accent_strip`、图标透明、页脚透明，并把标题/尾标/辅助/页脚字号统一到 13/11/12/12sp。
- `WidgetRenderEngine.theme` 的 overview 分支补同样的字号与透明图标；`weatherSurface` 默认改 ios。

### 主题系统
- `WidgetConfigStore` 新增 `ios` 主题并设为默认；`glass`/`white` 旧值在 `normalizeTheme` 中自动映射到 `ios`，已放置实例升级不需要用户重配。
- 配置页第一项由“液态玻璃”改为“iOS 纯色”，预览页默认选中 `ios`；`WidgetProviderBase` 兜底渲染改 `ios`。

### 布局
- 24 个含 `widget_accent_strip` 的布局统一把竖条宽度改 0、加 `visibility=gone`，`widget_content` 左边距改 0（含 3 个 `ns0:` 预览布局）。
- 实际桌面布局根内边距：unified 16、compact 16、small 14、wide 18、weather 16/14、music 16/14、overview 16。
- 全部 XML 通过 `ElementTree` 解析，0 个坏文件。

## 三、opencode 参与
- 规划阶段 opencode 给出“token → drawable → layout → renderer”的改造顺序，并明确必须同步 `WidgetComponents`、`BaseWidget`、`WidgetRenderEngine`、24 个布局。
- 最小风险建议：保留所有 view id，彩条先设 GONE，避免旧 RemoteViews 实例/预览找不到 id。
- 本轮按该建议执行，未删除任何 id。

## 四、风险与待验收
- 未编译，以下需真机确认：22dp 圆角在各大 Launcher 的裁剪；0.5dp 描边在低密度屏是否发灰；small 14dp 内边距下 28sp 数值是否截断；旧 `glass` 实例升级后配置页选中态。
- iOS 风格的“真正壁纸模糊”RemoteViews 做不到，本轮用纯色近似，未引入 Glance/Compose 运行时。
- 3 个 `ns0:` 预览布局只改了宽度/边距，未加 visibility，因它们在 Compose 预览中不参与 RemoteViews 应用。

## 五、下一轮
- 增加 4×4 large 家族（iOS large widget）与 2×2 small 的独立信息层级。
- 让小组件配置页提供 iOS 色板预览（蓝/绿/紫/橙/粉）与实时缩略图。
- 继续把剩余 21 处小触控与 42 处裸 clickable 收口。
