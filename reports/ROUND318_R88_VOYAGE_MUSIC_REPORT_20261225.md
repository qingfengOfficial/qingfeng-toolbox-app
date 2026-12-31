# ROUND318 · R88 Voyage 1.1.5 听歌报告（周 / 月 / 年 + 本地分享图）移植报告

日期：2026-12-25
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`（`music_report_*`，第 7562–7594 行，共 33 条）

> 合规声明：按用户长期约束，**本轮未运行 Gradle（sync / compile / test / assemble / package / build 均未执行，未运行 Gradle 编译/打包）**，未安装真机，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源，未调用 Voyage 在线接口，未新增网络请求、依赖、权限、Service、资产；静态核对不能替代编译与真机验收。

## 一、目标与依据

用户给出「继续下一步开发」后，R88 接续 R87 的 Voyage 1.1.5 功能移植路线。基于上一轮调查，剩余候选中：

- `music_mix_*` / `music_sound_effect_*`：需要真实音频 DSP 或双播放器同步，未编译条件下风险高；
- `music_floating_lyrics_*` / `music_reminder_*`：涉及系统悬浮窗 / 通知调度，不符合不新增权限的约束；
- `xiangqi_*`：需新增工具并改动工具中心 125 项硬断言，风险大；
- `music_report_*`（第 7562–7594 行，共 33 条）：纯本地统计与本地图片分享，可复用既有 Room `preview_usage` 播放会话，无需新增工具/权限/依赖，本轮选定。

### Voyage 1.1.5 字符串逐条落地（33 条）

| Voyage key | 中文字符串（实读） | 清风 R88 落地 |
|---|---|---|
| `music_report_active_days` | 活跃天数 | `MusicReportText.ACTIVE_DAYS`，指标卡与分享图 |
| `music_report_artists` | 歌手 | `MusicReportText.ARTISTS`，指标卡与分享图 |
| `music_report_change_down` | 比上期少 %1$s | `MusicReportText.CHANGE_DOWN`，保留 `%1$s` |
| `music_report_change_flat` | 与上期持平 | `MusicReportText.CHANGE_FLAT` |
| `music_report_change_up` | 比上期多 %1$s | `MusicReportText.CHANGE_UP`，保留 `%1$s` |
| `music_report_discoveries` | 新认识的歌手 | `MusicReportText.DISCOVERIES`，发现卡标题 |
| `music_report_empty` | 这段时间没有听歌记录 | `MusicReportText.EMPTY`，空态 |
| `music_report_first_track` | 第一首 | 亮点卡 + 分享图 |
| `music_report_hours` | 时段分布 | 6 段（0-4 / 4-8 / … / 20-24 时）柱图 |
| `music_report_latest_night` | 最晚的一次 | 亮点卡 + 分享图（最大播放开始时钟时刻） |
| `music_report_minutes` | 听歌时长 | 指标卡与分享图 |
| `music_report_minutes_unit` | 分钟 | 时长单位 |
| `music_report_month` | 月 | 周期选择「月」 |
| `music_report_months` | 月份分布 | 年报告 12 个月柱图 |
| `music_report_most_repeated` | 单曲循环 | 亮点卡 + 分享图 |
| `music_report_new_artists` | 新歌手 | 发现卡「新歌手 N 位」 |
| `music_report_new_tracks` | 新歌 | 指标卡 / 发现卡「新歌 N 首」 |
| `music_report_newer` | 下一期 | 周期导航（本期时禁用） |
| `music_report_older` | 上一期 | 周期导航（`MIN_OFFSET` 禁用） |
| `music_report_peak_day` | 听得最多的一天 | 亮点卡 + 分享图 |
| `music_report_plays` | 播放次数 | 指标卡与分享图 |
| `music_report_repeat_value` | %1$s %2$s 次 | `MusicReportText.REPEAT_VALUE`，格式化 `《歌名》 N 次` |
| `music_report_share` | 分享报告 | 分享按钮 + 系统分享面板标题 |
| `music_report_share_failed` | 生成图片失败 | 生成 / 分享异常 Toast |
| `music_report_share_footer` | Voyage 音乐 | **按项目规则改为自有署名** `清风工具箱 · 听歌报告`（不显示参考品牌） |
| `music_report_signed_out` | 登录后查看听歌报告 | **不适用**：清风为本地应用，无登录体系，不设登录门槛；顶栏显示「本机播放会话 · 无需登录」 |
| `music_report_title` | 听歌报告 | 顶栏标题、入口名、分享图标题 |
| `music_report_top_artists` | 最常听的歌手 | Top 5 歌手卡 |
| `music_report_top_tracks` | 最常听的歌曲 | Top 5 歌曲卡 |
| `music_report_tracks` | 歌曲 | 指标卡与分享图 |
| `music_report_week` | 周 | 周期选择「周」 |
| `music_report_weekdays` | 星期分布 | 月报 / 年报 7 天柱图 |
| `music_report_year` | 年 | 周期选择「年」 |

- 事实：Room 已有 `preview_usage` 表（`PreviewUsageEntity(uri, fileName, usageType, durationMs, startedAt, endedAt, completed)`），`MediaPlaybackRepository.commitSession()` 在每段播放会话结束时调用 `usage.recordPlayback(uri, title, durationMs, completed)`（仅 `durationMs > 1000` 入库）；`PreviewUsageRepository` 原先只有写入，没有查询接口。
- 事实：`PlayHistory`（SharedPreferences `music_play_history`，最多 100 条）保存 `HistoryItem(uri, title, artist, album, durationMs, playedAt, playCount)`，可用来补齐歌手元数据。
- 事实：工程已有 `FileProvider` 声明在 `feature-yunx/src/main/AndroidManifest.xml`（authority `${applicationId}.fileprovider`），`file_paths.xml` 已声明 `<cache-path name="cache_logs" path="logs/" />`；`UpdateDownloader` 已在用同一 authority。
- 【决策】R88 做「听歌报告」：复用 `preview_usage` 的 media 会话作为唯一事实源，不新造埋点/事件日志、不改 Room schema；通过 `PreviewUsageGateway.mediaSessions()` 只读投影给 UI；分享图用纯 Android Canvas 本地绘制并复用既有 FileProvider 路径；不新增工具（工具中心仍 125 项）、不新增依赖/权限/Service/资产，版本号保持 2.6 / 26。
- 【明确非目标】不运行 Gradle、不使用平台浏览器、不复制 Voyage APK 代码/资源、不抓取 Voyage 在线接口、不做登录体系、不做跨设备同步、不清除既有 `preview_usage` 记录。

## 二、实现的架构与交互

### 1. `media/MusicReport.kt`（新增，447 行，纯 Kotlin）

- `MusicReportText`：上述 33 条中除 `share_footer`（按规则改写）与 `signed_out`（不适用）外的 31 条逐字保留；另加清风自有文案（`UNKNOWN_ARTIST = 未知歌手`、`UNKNOWN_TRACK = 未知歌曲`、`SHARE_READY = 已生成分享图片`、`SHARE_HINT`、`PRIVACY_NOTE`、`REFRESH`）。
- `MusicReportPeriod`：`WEEK("周", "周度")` / `MONTH("月", "月度")` / `YEAR("年", "年度")`。
- `MusicReportRanges`：
  - `MIN_OFFSET = -600`、`MAX_OFFSET = 0`、`clampOffset()`；
  - `rangeFor(period, anchorMs, offset, zone)`：周起点 `TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)`，统一按本地时区零点换算 `[startMs, endMs)`；周标签同一年为 `2026年12月21日 - 12月27日`，跨年为双年份；月标签 `2026年12月`；年标签 `2026年`。
- `MusicReportBuilder.build()`：
  - 输入 `MusicReportSession(uri, title, artist, durationMs, startedAt, endedAt, completed)`；
  - 当前周期 `[startMs, endMs)` 与上一期同规则过滤；播放次数 = 当前周期会话数；听歌时长 = `durationMs` 之和，分钟数向上取整（`(ms + 59_999) / 60_000`）；
  - 歌曲键：URI 非空用 `uri:<uri>`，否则 `song:<小写歌名>|<小写歌手>`；歌手键为小写去空格；空歌手不进入歌手榜 / 新歌手；
  - Top 歌曲 / 歌手最多 5 条，排序：播放次数降序 → 时长降序 → 名称升序；
  - 活跃天数 = 当前周期不同本地日期数；听得最多的一天 = 周期内时长最大的本地日期（并列取播放次数多、日期早）；
  - 最晚的一次 = 周期内播放开始时钟时刻（`hour*60+minute`）最大值，格式 `HH:mm`；
  - 单曲循环 = 播放次数最多的歌曲，`String.format(Locale.ROOT, REPEAT_VALUE, "《歌名》", N)`；
  - 新歌 / 新歌手 / 新认识的歌手：扫描 `startedAt < endMs` 的全部会话，按首次出现时间是否落在当前周期判定；发现列表按首次出现时间升序最多 12 位；
  - 时段分布 6 段（`0-4时` … `20-24时`）、星期分布周一至周日 7 段（`一`…`日`）、月份分布 `1月`…`12月`；每段含 `plays / durationMs / ratio`（ratio 分母为周期总时长）；
  - 上期对比按播放次数：`比上期多 N 次` / `比上期少 N 次` / `与上期持平`。
- 离线核对：无 `java.net` / `HttpURLConnection` / `okhttp` / `URL(` / `http://` / `https://` / Retrofit。

### 2. `media/MusicReportImage.kt`（新增，323 行）

- `WIDTH = 1080`、`HEIGHT = 1440`；`renderToFile(context, report)` 用 `Bitmap.createBitmap(..., ARGB_8888)` + `Canvas` 绘制深色报告卡：
  - 顶部 `QINGFENG MUSIC · 听歌报告`、周期标签、较上期变化、分钟大数字；
  - 汇总四列（播放次数 / 活跃天数 / 歌曲 / 歌手）；
  - Top 歌曲 3 条、Top 歌手 3 条；
  - 底部 2×2 亮点（第一首 / 听得最多的一天 / 最晚的一次 / 单曲循环）；
  - 脚注 `清风工具箱 · 听歌报告`；
  - `drawFitted()` 按 `Paint.measureText` 截断加省略号。
- 输出：PNG 写入 `File(File(context.cacheDir, "logs"), "music_report")` 下 `music_report_<period>_<endMs>.png`，写入前清理同目录旧图；不写外部存储。
- `shareIntent()`：`FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)` + `Intent.ACTION_SEND` + `type = "image/png"` + `FLAG_GRANT_READ_URI_PERMISSION`。复用既有 `cache_logs` 路径与 provider 声明，不改 Manifest / `file_paths.xml`，不新增权限。

### 3. `media/MusicReportScreen.kt`（新增，929 行）

- 顶栏：`QfTopAppBarBack`（返回 + 刷新，副标题「本机播放会话 · 无需登录」）。
- 周期区：周 / 月 / 年分段按钮（切周期重置偏移为 0）；上一期 / 下一期（`offset > MIN_OFFSET` / `offset < MAX_OFFSET` 时可用）。
- 加载：`LaunchedEffect(period, offset, reloadTick)` → `container.previewUsage.mediaSessions(0L, range.endMs - 1L)`，在 `Dispatchers.IO` 读取；`PlayHistory.load(context)` 建立 URI→历史索引与唯一歌名→歌手索引；无法关联歌手则保持空字符串（模型显示未知歌手 / 不进歌手榜）。
- UI 状态：加载中（`CircularProgressIndicator`）、读取失败（重试按钮）、无数据（「这段时间没有听歌记录」）、有数据：
  - Hero 卡：周期、`较 上期标签`、下期对比文案（上期播放次数）、三个标签（次数 / 分钟 / 活跃天数）、隐私说明；
  - 亮点 2×2：第一首、听得最多的一天、最晚的一次、单曲循环；
  - 指标 3×2：播放次数、听歌时长（分钟）、活跃天数、歌曲、歌手、新歌；
  - 发现卡：新认识的歌手（`新歌手 N 位` / `新歌 N 首` + 横向滚动标签）；
  - Top 歌曲 / Top 歌手卡（名次、名称、副标题、次数、时长）；
  - 分布卡：时段分布；`period != WEEK` 时增加星期分布；`period == YEAR` 时再增加月份分布；柱图高度按最大 bucket 比例归一；
  - 分享按钮：`MusicReportImage.renderToFile()` + `Intent.createChooser(shareIntent)`；失败 Toast「生成图片失败」。
- 入口：`QfRoutes.MUSIC_REPORT = "music_report"`；`MainScreen` 注册并包 `musicColorScheme(LocalThemeDark.current)`；`MusicMineScreen`「你的音乐」新增「听歌报告」入口（位于「听歌识曲」后）。

### 4. Room 只读查询接线（无 schema 变更）

- `domain/MediaRepository.kt`：新增 `data class MediaPlaybackSession(uri, fileName, durationMs, startedAt, endedAt, completed)`；`PreviewUsageGateway` 新增 `suspend fun mediaSessions(start: Long, end: Long): List<MediaPlaybackSession> = emptyList()`（默认实现保持接口兼容）。
- `data/db/PreviewUsageDao.kt`：新增
  `@Query("SELECT * FROM preview_usage WHERE usageType = 'media' AND startedAt BETWEEN :start AND :end ORDER BY startedAt ASC") suspend fun mediaSessionsBetween(start: Long, end: Long): List<PreviewUsageEntity>`。
- `data/repository/PreviewUsageRepository.kt`：实现 `mediaSessions()`：`end < start` 返回空列表，否则查询并映射为 `MediaPlaybackSession`。
- 未修改 `PreviewUsageEntity`、`AppDatabase` schema/version、写入调用点；`MediaPlaybackRepository.commitSession()` 仍按原逻辑记录会话。

## 三、与参考实现的差异与限制

- 参考 APK 有登录态与 `music_report_signed_out`；清风无登录体系，不设登录门槛，数据全部来自本机 Room。
- 分享图脚注按项目规则使用「清风工具箱 · 听歌报告」，不出现参考品牌；报告页 UI 文案与注释未新增参考品牌名（复用既有 `MusicVoyage*` 组件标识属于工程既有 API 名，不是用户可见文案）。
- 数据源限制：
  - `preview_usage.fileName` 只存歌曲标题，不含歌手；歌手只能从 `PlayHistory`（最多 100 条）按 URI 或唯一歌名回填，缺失时显示「未知歌手」并从歌手榜 / 新歌手统计中排除；若同一歌名对应多个不同歌手则不猜测。
  - 报告从该表已有会话开始统计，不回溯生成历史事件；每次会话需播放 > 1 秒才入库。
  - 清除最近播放不会删除 `preview_usage` 的 media 会话；本轮未加清除报告入口（已用报告内说明告知）。
  - 「新歌 / 新歌手」按本机有记录以来首次出现周期判定；首次查看时本机已有歌曲可能全部计为新歌。
  - 时长按分钟向上取整（不足 1 分钟显示 1 分钟）；上期对比按播放次数而非时长。
  - 「最晚的一次」是最大播放开始时钟时刻，不是最后一次播放的日期时间。
- 分享图限制：
  - 纯 Canvas 绘制，字体依赖系统 sans-serif；文字超长截断加省略号；未在真机核对不同系统 / 厂商的字体宽度与分享面板授权。
  - 复用 `file_paths.xml` 的 `cache_logs`（`cache/logs/`）路径，因此文件放在 `cache/logs/music_report/`；旧图在每次生成前清理，仅保留最新一张。
  - 未新增测试截图；本轮无 Gradle 编译、无真机运行，**静态核对不能替代编译与真机验收**。

## 四、校验记录

- 静态测试：`tools/test_round318_music_report.py`
  - Voyage 33 条 `music_report_*` 中文串实读逐条对照；
  - `MusicReport.kt` 离线约束、常量、周期边界与 Python 镜像聚合（周 / 月 / 年、跨年周、偏移夹紧、示例会话、空态、上期 up / down / flat、trackKey、分钟取整与时长格式化）；
  - Room 查询与 `PreviewUsageGateway`/`PreviewUsageRepository` 接线（无 schema 变更）；
  - `MusicReportScreen.kt` 页面 / 周期切换 / 分布条件 / 分享 / 空态 / 路由 / 入口静态契约；
  - `MusicReportImage.kt` 本地 Canvas、`cache/logs/music_report`、既有 `FileProvider` 与无网络 / 无权限；
  - 公告 / 开源页 / README / 版本 2.6/26 / 工具中心 125 / 文档 / 经验 / `.long-horizon` 节点 / 词法括号配平。
- 回归：`tools/test_round317_lyrics_offset.py`（README 标题断言放宽到至少 R87）、`tools/test_round316_music_daily_picks.py`、`tools/test_round315_radio_voyage.py`。
- 长程：`lh validate`、`长任务门禁.py --project ... --can-stop --json`、`校验索引.py`。
- 未做：Gradle 编译 / 单元测试 / 打包、真机 / 模拟器、平台浏览器、真实分享面板验收。