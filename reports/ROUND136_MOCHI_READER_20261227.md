# R136 全仓页面组件库化第三批：阅读中心与阅读器（仅静态）

日期：2026-12-27　版本：v2.6（versionCode 26，未改）

## 目标与边界

- 用户确认全仓所有页面分批推进、仅静态审计，本轮覆盖阅读模块 5 个 UI 文件。
- 不改主题定义、配色、iOS/液态玻璃主题、主题切换与偏好键；不改路由、数据层、业务逻辑与持久化键；不编译、不打包。

## 改动

| 文件 | 主题桥 | 组件替换 |
|---|---|---|
| `ReaderHubScreen.kt` | 公开入口包主题桥，原实现迁 `ReaderHubScreenContent` | 9 个 `OutlinedTextField` → `MochiTextField`（登录密码 `secure = true`，多行长文本 `singleLine = false`）；4 个 `FilterChip` → `MochiChip` |
| `ReaderSourceCenterScreen.kt` | 公开入口包主题桥，原实现迁 `ReaderSourceCenterScreenContent` | 「检查全部」`AssistChip` → `MochiChip` |
| `ReaderVisualRuleEditor.kt` | 由阅读中心主题桥覆盖 | 规则字段 `OutlinedTextField` → `MochiTextField`（多行 maxLines 4） |
| `ReaderScreen.kt` | 公开入口包主题桥，原实现迁 `ReaderScreenContent` | 正文搜索 `OutlinedTextField` → `MochiTextField` |
| `ReaderPaginatedSurface.kt` | 由阅读器主题桥覆盖 | 批注编辑、批注 JSON 导入 2 个 `OutlinedTextField` → `MochiTextField`（多行） |

## 验证

- 5 个文件旧控件残留为 0（`OutlinedTextField(` / `FilterChip(` / `AssistChip(`），括号平衡。
- 4 项静态审计 + 质量门禁 + 安全回归 17/17 全过。
- 未编译、未打包、未真机/模拟器运行；未改主题、路由、数据层；versionCode 26 / versionName 2.6 不变。

## 未做 / 后续

- 音乐、视频、在线影院、图像工具等媒体目录其余页面仍含旧控件，后续批次继续。

## 关于「一次性全部做完」

全仓尚有一百多个含旧控件文件，且本轮约束为仅静态审计、不编译。大规模机械替换 `OutlinedTextField`/`FilterChip` 到组件库需要逐处调整参数（如 label→placeholder、secure、多行 maxLines、芯片 label 从 lambda 改字符串），缺少编译校验时一次性全改风险高；按可审计的小批推进更稳妥。
