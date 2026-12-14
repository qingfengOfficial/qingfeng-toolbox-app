# R219 iOS 小组件强调色（v2.9.37 / versionCode 90）

日期：2026-12-08
承接 R217/R218 的 iOS 化与 4×4 large。按用户要求只改源码、未编译。

## 一、功能
- 小组件配置页新增“强调色”一行：自动、蓝、绿、紫、橙、粉、红、青、石墨，共 9 个选项。
- 自动：天气蓝、健康绿、时钟紫、备忘橙、文件橙、音乐粉、运动红、红外青、工具靛。
- 固定色：覆盖标题尾标、页脚、环形进度与图标强调色；正文黑白灰层级不变。
- 色值采用 iOS 系统色（浅/深色分别取 systemBlue/systemGreen 等），不是旧版自定义蓝。
- 按 AppWidget 实例保存到 `WidgetConfigStore`，不影响同类其他实例。
- 配置页预览通过 `NativeWidgetPreview(accent=...)` 实时生效；桌面实例通过 `WidgetRenderEngine.theme(..., appWidgetId)` 读取。

## 二、渲染链
`WidgetConfigActivity` → `WidgetConfigStore.accent/saveConfiguration` → `WidgetRenderEngine.accentForRoute(override)` → `accentPalette` → `applyAccent`。
`ExtraWidgets` 的 16 个实际渲染入口与 `MusicWidgetReceiver` 已传入 `appWidgetId`，避免预览和桌面读到不同实例。
`WidgetPreviewRenderer` / `NativeWidgetPreview` 增加可选 `accent` 参数，默认 `auto`，旧调用不需要改。

## 三、验证
- Kotlin 改动括号配平通过；XML 未改；质量门禁仍为原有 1 ERROR（主题重复）+ 1 WARNING（版本期望）。
- 未编译，需真机验收：配置页 9 个 chip 在窄屏滚动、固定色在深色模式对比度、旧实例 accent 缺省为 auto。

## 四、下一步
- 配置页显示色板圆点与当前色实时缩略图。
- large 的第二信息区接入天气/步数/备忘扩展字段。
- 继续收口小组件内裸点击与剩余空态。
