# R138 全仓页面组件库化第五批：音乐弹层与导入五页（仅静态）

日期：2026-12-27　版本：v2.6（versionCode 26，未改）

## 目标与边界

- 延续全仓分批判推进 + 仅静态审计，本轮覆盖音效增强、收听提醒、自定义音源、口味选择、歌单导入五个音乐面板。
- 不改主题定义、配色、切换与偏好键；不改路由、数据层与持久化键；不编译、不打包。

## 改动

| 文件 | 主题桥 | 组件替换 |
|---|---|---|
| `MusicSoundSheet.kt` | 入口包主题桥，原实现迁 `MusicSoundSheetContent` | 均衡预设、设备适配、动态模式 3 组 `FilterChip` → `MochiChip` |
| `MusicReminderSheet.kt` | 入口包主题桥，原实现迁 `MusicReminderSheetContent` | 重复规则、提前通知 2 组 `FilterChip` → `MochiChip` |
| `MusicLxSheet.kt` | 入口包主题桥，原实现迁 `MusicLxSheetContent` | 优选模式、日志级别 2 组 `FilterChip` → `MochiChip` |
| `MusicTasteSheet.kt` | 入口包主题桥，原实现迁 `MusicTasteSheetContent` | 语言与歌手标签 2 组 `FilterChip` → `MochiChip` |
| `MusicImportSheet.kt` | 入口包主题桥，原实现迁 `MusicImportSheetContent` | 平台筛选 2 个 `FilterChip` → `MochiChip`；导入输入 `OutlinedTextField` → `MochiTextField`（多行 `maxLines = 3`） |

## 验证

- 五页 `OutlinedTextField(` / `FilterChip(` 残留为 0，括号平衡，无字符串字面量跳转。
- 4 项静态审计 + 质量门禁 + 安全回归 17/17 全过。
- 未编译、未打包、未真机/模拟器运行；未改主题目录、路由、数据层；versionCode 26 / versionName 2.6 不变。

## 未做 / 后续

- 其余音乐弹层、播放器、发现页、每日推荐、下载页与视频/图像工具/在线影院等页面仍含旧控件，后续批次继续。
