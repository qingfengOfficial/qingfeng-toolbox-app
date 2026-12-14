# R242 · 书架阅读仪表盘

日期：2026-12-12
版本：2.3（versionCode 93，debug）

## 设计目标

把 R241 新增的“今日阅读时长”从正文页扩展成书架层的阅读仪表盘，让用户进入阅读模块就能看到今天的阅读状态、藏书规模和目标完成度，而不是只有“继续阅读”一个入口。

## 改动

- 在书架 Hero 下方新增 `ReadingPulseStrip` 卡片：
  - 今日阅读分钟数，使用强调色大号数字；
  - 30 分钟阅读目标、完成百分比，目标完成时显示“今日目标已完成”；
  - 带 `animateFloatAsState` 的目标进度条；
  - 藏书、进行中、已读完三项统计，用细分隔线组织。
- 卡片在 `ON_RESUME` 时重新读取今日阅读数据；从正文页返回书架即可看到更新。
- 视觉上继续沿用暖纸/墨色与圆角 24dp 的 ReaderHub 体系，不额外引入高饱和底色。

## 验证

- `:app:compileDebugKotlin`：BUILD SUCCESSFUL（`build_r242_compile1.log`）
- `:app:testDebugUnitTest`：56 tests / 0 failures / 0 errors
- `:app:assembleDebug`：BUILD SUCCESSFUL，4m 49s
- arm64-v8a 与 universal APK 均通过 `zipalign -c -v 4` 与 `apksigner verify`（仅 v2，debug 证书）

## 产物

| 文件 | 大小 | SHA256 |
|---|---:|---|
| 清风工具箱_v2.3_R242_阅读仪表盘_20261212_arm64-v8a-debug.apk | 189,734,335 B | 03c86c5feceec734ea20b0e06930ada2e8b5221ef60d7f138705e2b1e6969153 |
| 清风工具箱_v2.3_R242_阅读仪表盘_20261212_universal-debug.apk | 230,463,173 B | b232d7d0a9e5463f272375bcab3f66560933006c6def9c5410ba7169f45c42a5 |

## 边界

- 仅 debug 构建，无 release 签名。
- 未安装真机；卡片在窄屏下的换行与进度条手感需要上机确认。
- 30 分钟目标目前是固定展示值，尚未做成可配置项。
