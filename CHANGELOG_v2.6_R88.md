# CHANGELOG · 清风工具箱 v2.6 R88（听歌报告：周 / 月 / 年 + 本地分享图）

日期：2026-12-25
版本：保持 v2.6 / `versionCode 26`（不升版本号）
参考：Voyage 官方 1.1.5 解包中文资源 `music_report_*`（33 条，`res/values-b+zh+Hans/strings.xml` 第 7562–7594 行）

> 按用户长期约束：本轮**未运行 Gradle 编译 / 测试 / 打包（未编译、未打包）**，未使用平台浏览器，未复制 Voyage APK 内代码或资源，未调用任何 Voyage 在线接口；未新增工具（工具中心仍 125 项），未新增依赖 / 权限 / Service / 资产；**静态核对不能替代编译与真机验收**。

## 新增 / 修改

- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicReport.kt`
  - `MusicReportText`：逐字对齐 `music_report_*` 标签与模板（`比上期少 %1$s`、`比上期多 %1$s`、`%1$s %2$s 次` 保留原始占位符）；分享图脚注按本项目规则改为「清风工具箱 · 听歌报告」；不设登录门槛，副标题为「本机播放会话 · 无需登录」。
  - `MusicReportPeriod`（周 / 月 / 年）与 `MusicReportRanges.rangeFor()`：周一为一周起点；支持上一期 / 下一期偏移（范围 `-600..0`），生成周期标签（周标签跨年时显示双年份）。
  - `MusicReportBuilder.build()`：纯 Kotlin 聚合 Room 播放会话 → 播放次数、听歌时长（分钟向上取整）、活跃天数、歌曲数、歌手数、新歌 / 新歌手、新认识的歌手（最多 12 位）、最常听歌曲 / 歌手 Top 5（按播放次数→时长→名称排序）、第一首、听得最多的一天、最晚的一次（周期内播放开始时间的最大时钟时刻）、单曲循环（`《歌名》 N 次`）、6 段时段分布 / 7 天星期分布 / 12 个月月份分布、较上期播放次数变化。
  - 新歌 / 新歌手按**本机全部媒体播放会话中首次出现的周期**判定；无歌手元数据不进入歌手榜 / 新歌手，也不伪造名称。
  - 无网络访问：只使用 `java.time`、`java.util.Locale` 与 Kotlin 标准库。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicReportImage.kt`
  - 纯 Android `Canvas` 在本地绘制 1080×1440 深色报告分享图（标题、听歌时长、汇总、Top 歌曲 / 歌手、第一首 / 听得最多的一天 / 最晚的一次 / 单曲循环、清风脚注）。
  - PNG 保存到 `cache/logs/music_report/music_report_<period>_<endMs>.png`（写入前清理旧图），复用工程既有 `FileProvider` 的 `cache_logs` 路径（`feature-yunx/src/main/res/xml/file_paths.xml`，authority `${context.packageName}.fileprovider`），不新增 Manifest provider，不申请存储权限。
  - `shareIntent()` 生成 `ACTION_SEND` + `image/png` + `FLAG_GRANT_READ_URI_PERMISSION`。
- 新增 `app/src/main/java/com/toolbox/allinone/media/MusicReportScreen.kt`
  - 顶栏返回 + 刷新；周 / 月 / 年切换（切周期重置到本期）；上一期 / 下一期（到达 `MIN_OFFSET` / `MAX_OFFSET` 时禁用）。
  - 加载态、空态（「这段时间没有听歌记录」）、异常重试态；Hero 卡（周期、较上期变化、播放次数 / 分钟 / 活跃天数、隐私说明）；2×2 亮点卡；3×2 指标卡；「新认识的歌手」卡；最常听歌曲 / 歌手卡；分布柱图卡（周报仅时段分布，月报增加星期分布，年报再增加月份分布）；「分享报告」按钮（生成中禁用，失败提示「生成图片失败」）。
  - 数据读取：`container.previewUsage.mediaSessions(0L, range.endMs - 1L)`；歌手/标题按 `PlayHistory` 的 URI 优先、唯一歌名回退补齐；关联不到显示「未知歌手」。
- 修改 `domain/MediaRepository.kt`：新增只读投影 `MediaPlaybackSession` 与 `PreviewUsageGateway.mediaSessions(start, end)`（默认 `emptyList()`，不暴露 Room 实体）。
- 修改 `data/db/PreviewUsageDao.kt`：新增 `mediaSessionsBetween(start, end)` 只读查询（`usageType = 'media'`，按 `startedAt ASC`），不改表结构、不改数据库版本。
- 修改 `data/repository/PreviewUsageRepository.kt`：实现 `mediaSessions()`，`end < start` 返回空列表，映射为 `MediaPlaybackSession`。
- 修改 `ui/QfRoutes.kt`：新增 `MUSIC_REPORT = "music_report"`。
- 修改 `ui/MainScreen.kt`：注册 `MUSIC_REPORT` 路由并包音乐主题 `musicColorScheme`。
- 修改 `media/MusicMineScreen.kt`：「你的音乐」新增「听歌报告」入口（位于「听歌识曲」之后）。
- 注意：R87 的 `LyricsOffsetStore` / 播放器歌词偏移逻辑未改动；工具中心仍 **125** 项。

## 限制与未完成

- 未运行 Gradle 编译 / 测试 / 打包，未真机 / 模拟器验证；Kotlin/Compose 类型、Room 查询注解、Canvas 绘制与 FileProvider 分享路径均为静态核对，不能替代编译与实际运行。
- 报告只统计 `preview_usage` 中 `usageType = "media"` 的播放会话（每次会话需播放超过 1 秒才入库）；历史数据从该表已有记录开始，不回溯补造过去事件。
- `preview_usage.fileName` 只存标题；歌手来自最近播放（最多 100 条）按 URI / 唯一歌名关联，清空最近播放或超出 100 条后可能显示「未知歌手」，Top 歌手 / 新歌手会相应减少。
- 清除最近播放（`PlayHistory.clear`）不会删除 `preview_usage` 报告会话；本轮未新增清除报告入口，报告中已用说明文字告知。
- 「新歌 / 新歌手」以本机有记录以来的首次出现周期为准；首次使用报告时所有本机记录都可能计为新歌 / 新歌手。
- 「最晚的一次」取周期内播放开始时间最晚的时钟时刻（例如 23:40 晚于 00:10），不是最后一次播放的时间戳。
- 听歌时长分钟数按毫秒向上取整；上期对比按播放次数（不是分钟）。
- 分享图：画布文字为系统 sans-serif，超长文本按宽度截断加省略号；仅支持图片分享；缓存目录复用既有 `cache_logs` 路径；未在真机确认 FileProvider 授权与各厂商分享面板兼容性。
- 不迁移 / 不改动 Voyage 的登录态（`music_report_signed_out` 不适用）；分享脚注不使用参考品牌。

## 校验

- `python3 tools/test_round318_music_report.py`
- `python3 tools/test_round317_lyrics_offset.py`（已把 README 标题断言放宽到至少 R87）
- `python3 tools/test_round316_music_daily_picks.py`
- `python3 tools/test_round315_radio_voyage.py`
- 详情报告：`reports/ROUND318_R88_VOYAGE_MUSIC_REPORT_20261225.md`