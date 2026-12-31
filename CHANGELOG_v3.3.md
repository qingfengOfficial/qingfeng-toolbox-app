# 清风工具箱 v3.3 更新公告记录

> 记录时间：2026-12-21（UTC+8）  
> 版本基线：versionName 3.3 / versionCode 33（R63）  
> 主题：12 套一键主题套装 + 阅读中心 30 天热力图 + 首页快捷入口顺序调整

## 一、主题：一键主题套装扩充到 12 套

- `ui/theme/ThemePacks.kt` 在原有 8 套基础上新增 4 套，全部沿用 `ThemeProfileCodec` 白名单字段，无新持久化键：
  1. `sakura_glass` 樱雾玻璃：液态玻璃 · 浅色 · 樱粉（`glass` / `pink` / 浅色 / 玻璃胶囊 / 圆角）。
  2. `ocean_ios` 海盐圆角：圆角卡片 · 浅色 · 海盐青（`ios` / `teal` / 浅色 / 玻璃胶囊 / sans）。
  3. `amber_google` 琥珀晴日：清朗 · 浅色 · 琥珀黄（`google` / `amber` / 浅色 / 胶囊导航 / sans）。
  4. `violet_native` 紫夜原生：原生 · 深色 · 星紫（`native` / `purple` / 深色 / 玻璃胶囊 / 标准圆角）。
- 主题套装卡沿用 R62 的亮度判断：预览底色亮度 > 0.5 用深色文字/色条，深色卡用白字，4 套新卡中樱雾玻璃、海盐圆角、琥珀晴日为深字，紫夜原生为白字。
- `ThemePacksTest` 更新为 12 套唯一性与白名单校验，并断言 4 个新 id 存在。

## 二、阅读中心：30 天阅读热力图

- `reader/ReaderHubScreen.kt` 的 `ReadingPulseStrip` 新增「30 天热力图」文字按钮与「本地按日统计 · 最多保留 120 天」提示。
- 新增 `ReadingHeatmapDialog`：
  - 读取 `ReaderReadingStatsStore.dailySeries(history, today, 30)`，按周一至周日对齐（前置空白格补齐），今天格子加主色描边并标「今」，空格使用 surfaceVariant。
  - 颜色按当天秒数 / max(目标秒数, 区间单日最大, 60) 分 4 档透明度（28% / 48% / 70% / 100%），附「少 → 多」图例与「有阅读 N 天」。
  - 底部汇总近 30 天累计分钟、有记录日均分钟、单日最高分钟；标题显示今天日期与连续阅读天数。
- 数据全部来自本地已有 `reader_stats_history`，不新增存储、不联网；旧版仅今日数据继续兼容。

## 三、首页：快捷入口顺序调整

- `ui/screens/ToolLayoutStore.kt` 新增 `moveQuick(context, route, delta)`：在 `quickRoutes` 当前顺序内把入口前移/后移 delta 位并夹到首尾；未保存过时基于默认 8 项排列；顺序变化写入同一 `quick_tool_routes` 键。
- `ui/screens/QuickToolPickerScreen.kt`：
  - 顶部已选卡新增「调整顺序 / 完成排序」按钮（仅已选 ≥2 时可点），提示文案随模式切换。
  - 排序模式用纵向编号列表替换四列网格：每行显示序号、分类色图标、名称与 44dp 上移/下移按钮（首项禁用上移、末项禁用下移），无图标时通过既有无障碍描述说明操作；首页格子实时跟随，SharedPreferences 监听触发刷新。
  - 普通模式保持原四列网格、右上角 × 移除与全部工具搜索/添加行为；恢复默认与 8 项上限不变。
  - 排序模式复用 `NativeSurfaceCard` 与主题色，不新增图片或外部依赖。

## 四、版本与公告

- `AppVersion` 3.3 / 33；新增公告 `v3_3_theme_reader_heatmap_quick_sort_2026_12_21` 位于公告列表首位，保留 R62 及更早历史公告。
- `app/build.gradle.kts` versionCode 33 / versionName "3.3"。
- `README.md` 顶部标题与「当前版本」段更新为 v3.3，v3.2 顺延为「上一个版本」。

## 五、验证

- `:app:compileReleaseKotlin`（Release 增量缓存，`-Xmx2300m`）BUILD SUCCESSFUL 5m17s（日志 `/home/user/qf_r63_compile1.log`）。
- `:app:mergeDexRelease` 与 `:app:assembleRelease` 结果、三包 aapt2/apksigner/sha256/dex 校验见 `reports/ROUND292_R63_THEME_READER_HEATMAP_QUICK_SORT_20261221.md`。
- 本轮不运行 Debug 全量编译与 Debug 截图（4GB 机 Debug 缓存已于 R62 失效，全量编译 OOM）；未生成 R63 截图。

## 六、未验证边界

- 无 ADB / 真机 / 模拟器：30 天热力图在窄屏/大字体下弹窗高度、4 套新主题实际配色、快捷排序列表的点击手感均未真机实测。
- 新增纯 Kotlin 逻辑（`moveQuick` 与热力图网格计算）没有新增独立 JVM 单测；仅通过 Release 编译与静态核对验证。
- 主题套装 R62 修复后的预览图仍未重渲染；本轮延续该已知边界。
- 热力图按自然日字符串与本地日期分组，跨时区或手动改系统日期会产生分段，不做云同步。