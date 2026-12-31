# R137 全仓页面组件库化第四批：音乐五页（仅静态）

日期：2026-12-27　版本：v2.6（versionCode 26，未改）

## 目标与边界

- 延续用户选择的全仓分批判推进 + 仅静态审计；本轮覆盖音乐个人、在线搜索、最近播放、音乐主题面板、本地曲库五页。
- 不改全局主题/阅读主题定义、配色、切换与偏好键；音乐独立 `music_theme` 存储逻辑保持不变；不改路由、数据层与持久化键；不编译、不打包。

## 改动

| 文件 | 主题桥 | 组件替换 |
|---|---|---|
| `MusicMineScreen.kt` | 公开入口包主题桥，原实现迁 `MusicMineScreenContent` | 编辑昵称/签名、诊断日志搜索 3 个 `OutlinedTextField` → `MochiTextField` |
| `MusicSearchScreen.kt` | 公开入口包主题桥，原实现迁 `MusicSearchScreenContent` | 搜索框 → `MochiTextField`（`clearButton = false` 保留原状态复位清除按钮，IME 搜索动作保留）；聚合平台与搜索类型 2 个 `FilterChip` → `MochiChip` |
| `MusicHistoryScreen.kt` | 公开入口包主题桥，原实现迁 `MusicHistoryScreenContent` | 搜索框 → `MochiTextField`；时间范围/排序 2 组 `FilterChip` → `MochiChip` |
| `MusicThemeSheet.kt` | 公开入口包主题桥，原实现迁 `MusicThemeSheetContent` | 自定义 HEX 输入 → `MochiTextField`（非法格式 error 提示）；动态取色与风格 2 个 `FilterChip` → `MochiChip` |
| `MusicLibraryScreen.kt` | 公开入口包主题桥，原实现迁 `MusicLibraryScreenContent` | 搜索框 → `MochiTextField`；分组模式 `FilterChip` → `MochiChip` |

## 验证

- 五页 `OutlinedTextField(` / `FilterChip(` 残留均为 0；括号平衡；无字符串字面量跳转。
- 4 项静态审计 + 质量门禁 + 安全回归 17/17 全过。
- 未编译、未打包、未真机/模拟器运行；未改主题目录、路由、数据层；versionCode 26 / versionName 2.6 不变。

## 未做 / 后续

- 其余音乐弹层、播放器、发现/每日推荐/下载等页面以及视频、图像工具、在线影院仍含旧控件，后续批次继续。
