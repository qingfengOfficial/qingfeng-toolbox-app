# R243 · 首页今日状态与可调整阅读目标

日期：2026-12-12
版本：2.3（versionCode 93，debug）

## 本轮目标

把健康、阅读数据从各自模块抬到首页，形成跨功能的“今日状态”入口；同时补上 R242 中固定 30 分钟阅读目标的配置缺口。

## 改动

### 首页今日状态卡

- 首页 Hero 下新增 `HomeDailyPulse`：
  - 今日步数，超过一万时显示“万”单位；
  - 饮水杯数 / 每日目标；
  - 今日阅读分钟数。
- 三个单元分别可点击进入健康模块或阅读中心。
- 在 `ON_RESUME` 时重新读取步数、饮水、阅读数据；从子页面返回即可刷新。
- 视觉采用 22dp 圆角、细分隔线和低饱和图标底色，与首页 Hero 保持层级区分。

### 可调整阅读目标

- `ReaderReadingStatsStore` 新增 `goalMinutes` / `setGoalMinutes`，默认 30 分钟，范围 5–240。
- 书架阅读仪表盘的目标徽章可点按循环 15 / 30 / 45 / 60 分钟，并显示下拉图标提示可交互。
- 进度条和目标完成状态随目标实时重算。
- 阅读正文底栏同步显示“今日 X / 目标分钟”。

## 验证

- `:app:compileDebugKotlin`：BUILD SUCCESSFUL（`build_r243_compile2.log`）
- `:app:testDebugUnitTest`：56 tests / 0 failures / 0 errors
- `:app:assembleDebug`：BUILD SUCCESSFUL，4m 10s
- arm64-v8a 与 universal APK 均通过 `zipalign -c -v 4`、`apksigner verify`（仅 v2，debug 证书）

## 产物

| 文件 | 大小 | SHA256 |
|---|---:|---|
| 清风工具箱_v2.3_R243_今日状态_20261212_arm64-v8a-debug.apk | 189,734,335 B | 8a7070d924fe1b1afeec5d2f435cc1d7eb0a93acda90592a1197e4b5cad77fe3 |
| 清风工具箱_v2.3_R243_今日状态_20261212_universal-debug.apk | 230,463,173 B | 09782939297638a6457def81dc68cfdd227261459f4d328f791d931970e0b566 |

## 边界

- 仅 debug 构建，无 release 签名。
- 未安装真机；首页三列在窄屏下的换行、目标徽章点按手感需要上机确认。
- 阅读目标目前只有 15/30/45/60 四档循环，尚未提供任意数值输入。
