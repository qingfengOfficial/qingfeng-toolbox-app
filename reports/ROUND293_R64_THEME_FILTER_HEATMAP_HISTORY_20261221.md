# ROUND293 R64 — 恢复 2.6 版本号、主题套装筛选、阅读热力图 90 天/点选详情、最近播放筛选（2026-12-21）

> 状态：**已完成代码、Release 编译打包与三包校验；未做真机/单测/Debug 截图。**

## 0. 版本号纠正

用户指出版本号应保持 2.6 不动。已恢复：

- `core/AppVersion.kt`：`NAME = "2.6"`、`CODE = 26`；历史公告可见的 2.7 / 2.8 / 2.9 / 3.0 / 3.1 / 3.2 / 3.3 版本字样统一为「版本号仍为 2.6 / versionCode 26」，标题统一为「2.6 增强：…」；公告内部 id 不改。
- `app/build.gradle.kts`：`versionCode = 26`、`versionName = "2.6"`。
- `README.md` 顶部与当前版本段改为 v2.6 / 26（R64 持续增强）；上一轮交付的 3.3/33 包作废，以本轮 v2.6 R64 包为准。

## 1. 做了什么

1. **主题工作室套装筛选**（`ui/screens/ThemeStudioScreen.kt`）
   - 新增 `packFilter` 与 8 个筛选 chip（全部 / 浅色 / 深色 / 液态玻璃 / 圆角 / 原生 / 暖纸 / 清朗）；浅色/深色按 `mode off/on`，其余按 `style` 过滤。
   - 标题右侧显示总数或「筛选 N / 12 套」；原横滑卡片与点击应用逻辑不变。
2. **阅读热力图 30 / 90 天与点选详情**（`reader/ReaderReadingStatsStore.kt`、`reader/ReaderHubScreen.kt`）
   - `dailySeries` 上限由 90 放宽到 `MAX_HISTORY_DAYS`（120）。
   - 入口文案改「阅读热力图」；今日目标档位扩为 15→30→45→60→90→15。
   - `ReadingHeatmapDialog`：新增 30/90 天 chip、`selectedDate` 状态、90 天网格 `heightIn(max=224dp)` + `verticalScroll`；点选任意日期格显示当天详情卡（月日、星期、今天标记、阅读分钟/秒、目标完成百分比、差值/已达成提示）；选中格 tertiary 2dp 描边，今日 primary 1.5dp 描边并标「今」；底部累计/日均/单日最高随范围变化。
3. **音乐最近播放搜索与时间筛选**（`media/MusicHistoryScreen.kt`）
   - 顶部新增 `OutlinedTextField` 搜索（歌名/歌手/专辑，忽略大小写）与清除按钮；新增全部/今天/近 7 天/近 30 天 chip；显示筛选条数/总条数；无结果空态与「重置筛选」；播放与清空逻辑不变。
4. **公告与文档**：`AppVersion.kt` 新增置顶公告 `v2_6_enhance_theme_heatmap_history_2026_12_21`；新增 `CHANGELOG_v2.6_R64.md`、本报告、`清风工具箱-v2.6-R64-正式包/` 三包 + SHA256SUMS + 发布说明 + 真机验收清单；README 顶部更新。

## 2. 怎么验证的

- `:app:compileReleaseKotlin`（`-Xmx1900m -XX:MaxMetaspaceSize=384m -XX:ReservedCodeCacheSize=128m`）：BUILD SUCCESSFUL 5m54s（`/home/user/qf_r64_compile4.log`）。
  - 首次编译因 `MusicHistoryScreen` 漏导入 `androidx.compose.material3.TopAppBar` 失败（3m43s，`qf_r64_compile1.log`），补导入后继续；中途两次 2300m 编译进程在 3–5 分钟时无日志消失（`qf_r64_compile2/3.log`，疑似 4GB 机内存压力），降到 1900m 后成功。
- `:app:mergeDexRelease`（`-Xmx2000m -XX:MaxMetaspaceSize=384m -XX:ReservedCodeCacheSize=128m`）：BUILD SUCCESSFUL 4m49s（`/home/user/qf_r64_release2.log`）；2300m 版本在 `compileReleaseJavaWithJavac` 后进程消失（`qf_r64_release1.log`），降为 2000m 成功。
- `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`（`-Xmx1536m -XX:MaxMetaspaceSize=448m -XX:ReservedCodeCacheSize=128m`）：BUILD SUCCESSFUL 3m21s（`/home/user/qf_r64_release3.log`），内置 apksigner 校验 OK。
- 三包校验（`清风工具箱-v2.6-R64-正式包/`）：
  - `aapt2 dump badging`：`com.toolbox.allinone` **versionCode 26 / versionName 2.6**，minSdk 29 / targetSdk 35；ABI 分别 arm64-v8a、四架构、x86_64。
  - `apksigner verify --print-certs`：证书 SHA-256 均为 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`。
  - `sha256sum -c SHA256SUMS.txt`：全部 OK。
  - arm64 DEX 字节检索命中 `v2_6_enhance_theme_heatmap_history_2026_12_21`、`阅读热力图`、`点色块查看当天`、`没有匹配的播放记录`、`近 30 天`、`2.6 增强`。

### 包信息

| 文件 | 大小 | SHA-256 |
|---|---:|---|
| qingfeng-kit-2.6-r64-arm64-v8a.apk | 182865924 | bb08387d842a87220a83386390e34e453fc6160e0961388ed2b4ee92966ff89c |
| qingfeng-kit-2.6-r64-universal.apk | 245029580 | ebb9b151710190015ca62d8277548dff51270218630d961a1feb0c12827f3c60 |
| qingfeng-kit-2.6-r64-x86_64.apk | 190075102 | 2c555dc74da5e26a4a5cf7303bf15fcf5e0987c2a339f440580f606c689a3672 |

## 3. 没做什么 / 边界

- 未运行 `:app:testDebugUnitTest` / Debug 编译 / layoutlib 截图：4GB 机内存紧张，本轮仅走 Release 增量链；未新增单测。
- 未真机验收：主题筛选 chip 点击与计数、90 天热力图滚动/点选手感、最近播放搜索输入法与时间筛选需按 `真机验收清单-v2.6-R64.md` 确认。
- 未做 git commit/push；此前交付的 v3.3/v3.2/v3.1 包版本号有误，请以本轮 v2.6 R64 包为准。