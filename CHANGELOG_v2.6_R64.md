# 清风工具箱 v2.6（R64 持续增强）更新公告记录

> 记录时间：2026-12-21（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：主题套装筛选 + 阅读热力图 90 天/点选详情 + 最近播放搜索与时间筛选

## 更正

- 纠正 R60–R63 误升的版本号：`AppVersion.NAME/CODE` 恢复 `2.6 / 26`，`app/build.gradle.kts` 恢复 `versionCode 26 / versionName "2.6"`；`AppVersion.kt` 中历史公告里可见的 2.7 / 2.8 / 2.9 / 3.0 / 3.1 / 3.2 / 3.3 版本字样统一改为「版本号仍为 2.6 / versionCode 26」，公告标题统一为「2.6 增强：…」（内部公告 id 不改，避免旧记录失效）。

## 一、主题工作室：套装筛选

- `ThemeStudioScreen.kt`：新增 `packFilter` 状态与 8 个筛选 chip（全部 / 浅色 / 深色 / 液态玻璃 / 圆角 / 原生 / 暖纸 / 清朗）。
- 筛选逻辑：浅色=`mode == "off"`、深色=`mode == "on"`，其余按 `style` 匹配；标题右侧显示「N 套」或「筛选 N / 12 套」。
- 保留原横滑 `LazyRow` 与 `ThemePackCard` 点卡立即应用行为，未改 `ThemePacks` 数据。

## 二、阅读热力图：30 / 90 天与点选详情

- `ReaderReadingStatsStore.dailySeries` 上限由 90 天放宽至 `MAX_HISTORY_DAYS`（120 天），仍保持 1..120 夹取。
- `ReaderHubScreen.kt`：
  - 入口文案从「30 天热力图」改为「阅读热力图」；今日目标快捷档位扩为 15 → 30 → 45 → 60 → 90 → 15 循环。
  - `ReadingHeatmapDialog` 增加 `rangeDays`（30/90）与 `selectedDate` 状态；90 天网格放在 `heightIn(max = 224.dp)` 的 `verticalScroll` 内滚动；底部统计标签随范围显示「30 天累计 / 90 天累计」。
  - 新增选中日期详情卡：月日与星期、今天标记、当天阅读分钟/秒数、完成当日目标百分比、距目标还差多少分钟或已达成提示；无记录显示「当天没有阅读记录」。
  - 所有日期格（含无记录的非空日期）可点选；选中格用 tertiary 2dp 描边，今天用 primary 1.5dp 描边并标「今」；图例右侧显示「点色块查看当天」。

## 三、音乐最近播放：搜索与时间筛选

- `MusicHistoryScreen.kt`：
  - 顶部新增搜索框（歌曲、歌手、专辑，忽略大小写，最多 40 字）与清除按钮。
  - 新增时间筛选 chip：全部 / 今天 / 近 7 天 / 近 30 天；显示「筛选 M 条 / 共 N 条」或总条数说明。
  - 筛选无结果时展示空态说明与「重置筛选」按钮；播放与清空逻辑保持不变（仍保留最近 100 条、去重规则不变）。

## 四、公告与文档

- `AppVersion.kt` 新增置顶公告 `v2_6_enhance_theme_heatmap_history_2026_12_21`（「2.6 增强：主题套装筛选、阅读热力图 90 天与播放历史筛选」），保留全部历史公告。
- `README.md` 顶部与当前版本段改为 v2.6 / 26（R64 持续增强），历史增强顺延列出。
- 新增 `reports/ROUND293_R64_THEME_FILTER_HEATMAP_HISTORY_20261221.md` 与发布包 `清风工具箱-v2.6-R64-正式包/`。

## 五、验证与边界

- Release 增量编译、DEX 合并、打包与三包校验结果见 ROUND293 报告。
- 仍无真机/模拟器：筛选 chip 点击、90 天滚动、热力图点选手感与搜索输入法交互未真机实测；未运行 Debug 编译/单测/截图（4GB 机构建限制）。