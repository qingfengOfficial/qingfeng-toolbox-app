# R135 全仓页面组件库化第二批：文件与文档工具五页（仅静态）

日期：2026-12-27　版本：v2.6（versionCode 26，未改）

## 目标与边界

- 用户确认「全仓所有页面分批做」「仅静态审计」，本轮继续把已接入组件库推广到文件工具五页。
- **不改主题**：不改主题定义、配色、iOS/液态玻璃主题、主题切换与偏好键；只统一页面控件写法。
- 不改路由契约、数据层、业务逻辑与持久化键；不新增依赖；不运行 Gradle 编译/打包。

## 改动

| 页面 | 主题桥 | 组件替换 |
|---|---|---|
| `FilePreviewScreen.kt` | 公开入口包主题桥，原实现迁 `FilePreviewScreenContent` | 9 处 `NativeSurfaceCard`→`MochiListCard`；播放速度、阅读主题 2 组 `FilterChip`→`MochiChip` |
| `ExcelPdfScreen.kt` | 公开入口包主题桥，原实现迁 `ExcelPdfScreenContent` | 6 处 `NativeSurfaceCard`→`MochiListCard`；工作表/纸张/横向 3 个 `FilterChip`→`MochiChip` |
| `DocScanScreen.kt` | 公开入口包主题桥，原实现迁 `DocScanScreenContent` | 4 处 `NativeSurfaceCard`→`MochiListCard`；增强滤镜/纸张尺寸 2 个 `FilterChip`→`MochiChip` |
| `BatchTaskScreen.kt` | 公开入口包主题桥，原实现迁 `BatchTaskScreenContent` | 3 处 `NativeSurfaceCard`→`MochiListCard`；任务名称输入→`MochiTextField` |
| `FileInsightsScreen.kt` | 公开入口包主题桥，原实现迁 `FileInsightsScreenContent` | 3 处 `NativeSurfaceCard`→`MochiListCard` |

## 验证

- 5 个文件均无 `NativeSurfaceCard`/`FilterChip`/`OutlinedTextField` 残留（对应本页原本用到的类型），括号平衡。
- 4 项静态审计 + 质量门禁 + 安全回归 17/17 全过。
- 未编译、未打包、未真机/模拟器运行。
- 未改动主题目录、路由、数据层；versionCode 26 / versionName 2.6 不变。

## 未做 / 后续

- `PdfToolboxScreen.kt`、`ImageToolboxScreen.kt` 等较大文件工具页留待后续小批。
- 其余全仓旧控件页面继续分批推进（媒体/阅读、生活工作台、安全/文本/网络/开发等）。
