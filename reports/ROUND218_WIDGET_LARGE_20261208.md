# R218 iOS 小组件 4×4 大型家族（v2.9.36 / versionCode 89）

日期：2026-12-08
承接 R217 的 iOS 化。按用户要求只改源码、未编译。

## 一、新增内容
### 4×4 large 布局
- 新增 `res/layout/widget_unified_large.xml`：20dp 内边距、40dp 图标、13sp 标题、44sp 主数值、76dp 环形进度、3 行辅助文本、底部弹性留白和文字页脚。
- 所有 view id 与 compact/wide 保持一致：`widget_title / widget_primary / widget_secondary / widget_meta / widget_progress_* / widget_ring / widget_footer`，沿用同一套 RemoteViews 渲染入口，不新增渲染分支。
- 无左侧彩条、无图标底板、无页脚胶囊，继续使用 R217 的 iOS 纯色底与系统色。

### 尺寸映射
- `WidgetRenderEngine.unifiedLayoutForDimensions` 新增阈值：宽 ≥220dp 且高 ≥220dp → `widget_unified_large`；宽 ≥220dp 且高 ≥120dp 仍用 `widget_unified_wide`；窄/矮仍用 small/compact。
- 13 个使用 unified 的 AppWidget provider 把 `maxResizeHeight` 从 240dp 提到 320dp，允许桌面拖到约 4×4；`targetCellHeight` 和默认尺寸不变。
- 小组件中心“大型”预览从 300×190 改为 300×300，`WidgetPreviewRenderer.effectiveDimensions` 同步，预览会真实走 large 布局。

## 二、涉及 provider
battery、calculator、clock、convert、document、exercise、file、file_transfer、health、infrared、memo、step、tools 共 13 个。

## 三、验证
- `widget_unified_large.xml` 通过 ElementTree 解析；全部 27 个 widget XML 解析 0 错误。
- Kotlin 改动括号配平通过；质量门禁仍为原有 1 ERROR（主题重复）+ 1 WARNING（版本期望）。
- 未编译，以下需真机验收：4×4 下 44sp 主数值与 76dp 环是否挤压、不同 Launcher 的 maxResizeHeight 是否生效、large 页脚是否被系统裁切。

## 四、下一步
- 给 large 增加真正的第二信息区（需要把天气/步数/备忘录的附加字段接入统一渲染）。
- 配置页 iOS 色板与实时缩略图。
- 继续收口小组件内裸点击和剩余空态。
