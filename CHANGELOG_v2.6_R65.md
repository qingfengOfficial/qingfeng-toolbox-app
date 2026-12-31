# 清风工具箱 v2.6（R65 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：主题套装收藏 + 阅读最长连续天数/复制统计 + 最近播放次数与排序

## 一、主题工作室：套装收藏

- `ui/theme/ThemePacks.kt` 新增 `ThemePackFavorites`：SharedPreferences `theme_pack_favorites` 保存收藏的套装 id 集合，仅接受 `ThemePacks.all` 中存在的 id；不写入主题导出文件，不改变当前主题。
- `ui/screens/ThemeStudioScreen.kt`：
  - 套装卡片 `ThemePackCard` 新增可选参数 `favorite`、`onToggleFavorite`；卡片右上角显示星标按钮（收藏为金色实心星，未收藏为描边星），点击切换并弹出 Snackbar 提示。
  - 筛选栏新增「收藏」；筛选结果为空时显示空态说明与「查看全部套装」按钮；标题右侧显示「N / 12 套」。

## 二、阅读统计：最长连续天数与复制摘要

- `reader/ReaderReadingStatsStore.kt` 新增 `longestStreak(history)`：过滤非法日期与 0 秒记录，按自然日计算历史最长连续阅读天数。
- `reader/ReaderHubScreen.kt`：
  - 阅读中心统计卡右侧摘要改为「连续 X 天 · 最长 Y 天 · 累计 Z 分钟」。
  - 热力图弹窗标题副标题同步显示「连续 X 天 · 最长 Y 天」；底部指标扩为 4 列（区间累计 / 有记录日均 / 单日最高 / 最长连续）。
  - AlertDialog 新增 dismissButton「复制统计」，把今日、目标、区间统计与选中日期详情拼成纯文本摘要复制到剪贴板，并 Toast 提示「阅读统计摘要已复制」。

## 三、最近播放：播放次数、排序与汇总

- `media/PlayHistory.kt`：`HistoryItem` 新增 `playCount: Int = 1`；`record` 对同 uri 累加次数（旧记录缺省 1 次）；JSON 序列化/反序列化兼容旧数据。
- `media/MusicHistoryScreen.kt`：
  - 新增排序 chip：最近播放 / 最常播放 / 按歌名 / 按时长，可与关键词搜索、时间筛选叠加。
  - 顶部汇总改为「共 N 首 · 累计播放 M 次」并在可用时追加「总时长 X 分钟 · 最多保留 100 条」。
  - 单曲副标题在播放次数 > 1 时显示「播放 N 次」。

## 四、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_enhance_theme_fav_reading_summary_history_sort_2026_12_22`。
- `README.md` 更新为 R65 持续增强；新增本文件与 `reports/ROUND294_R65_THEME_FAV_READING_SUMMARY_HISTORY_SORT_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变。

## 五、验证与边界

- Release 增量编译、DEX 合并、打包与三包校验结果见 ROUND294 报告。
- 仍无真机/模拟器：星标点击与收藏筛选、复制统计剪贴板、排序切换与输入法交互未真机实测；未运行 Debug 编译/全量单测/截图。
