# 清风工具箱 v2.6 · R86 变更记录（Voyage 1.1.5 音乐每日推荐 · 本地口味画像）

日期：2026-12-25
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：参考官方最新 **Voyage 1.1.5** 的 `music_daily_*` 中文字符串语义，新增清风自有「音乐每日推荐（本地口味画像）」：用本机 `PlayHistory`（最近播放/累计次数）、`MusicFavorites`（在线收藏）与 `LibrarySong`（MediaStore 本地曲库）生成今日推荐；完全本地、不联网、不上传听歌数据。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与 Python 镜像不能替代编译和真机验收。
>
> 口径说明：R85 曾记录 `music_daily_plugin_off` 需要完整插件体系、暂不做；R86 不硬做 MusicFree 插件，而是在「推荐来源」中如实显示 Voyage 字符串「已停用的插件」，并注明本期仅使用本地曲库/收藏/最近播放。风格偏好为**标题/歌手/专辑关键词估算**，不做音频声学识别；完播率历史未记录，如实显示「暂未记录」。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 含整套 `music_daily_*` 中文文案（约 6517–6584 行），包括：`每日推荐 / 今日推荐 / 依据收听偏好挑选 / 在首页显示 / 每日数量 / 探索比例 / 学习轮次 / 口味画像 / 收听记录不足 / 常听歌手 / 偏好风格 / 收听次数 / 收听时长 / 收听时段 / 完播率 / 不推荐的歌手 / 暂无 / 清除听歌记录与学习结果 / 清除 / 清除后将重新学习收听偏好。/ 已清除听歌记录 / 不想听这首 / 不再推荐该歌手 / 已更新推荐偏好 / 换一批 / 播放每日推荐 / 暂无推荐 / 推荐设置 / 风格偏好 / 点按一次喜欢，再点按不推荐 / 喜欢 / 不推荐 / 推荐来源 / 已停用的插件 / 风格识别 / 立即识别 / 正在识别 / 识别完成 / 识别失败 / 没有可识别的新歌曲 / 上次识别 %1$s`，以及理由/标题模板（`常听歌手 %1$s`、`探索 %1$s`、`探索新歌手`、`新歌推荐`、`热门推荐`、`重温收藏`、`适合%1$s`、`与《%1$s》相似`、`偏好风格 %1$s`、`不再推荐%1$s`、`%1$s精选`、`%1$s与%2$s`、`%1$s 小时`）。
- 事实：清风已有可复用的本地数据：`media/PlayHistory.kt`（SharedPreferences `music_play_history`，最多 100 条，含 uri/title/artist/album/durationMs/playedAt/playCount）、`MusicFavorites`（`music_favorites` 内的 `OnlineSong` 列表）、`LibrarySong` / `scanAudioLibrary`（MediaStore 音频）、`MusicPlaybackController.startSong`（在线收藏单曲取链）与 `container.media.setQueue/play`（本地歌曲队列）。
- 事实：R85 之后清风 `music_daily_*` 对应功能为零；音乐发现页已有 `dailyRecommendation` 在线推荐货架，但依赖在线接口、不可解释、不能反馈偏好。
- 【决策】R86 做「本地口味画像 + 可解释推荐」而不是硬做 MusicFree 插件体系：
  - 只读本机历史/收藏/本地曲库，**不新增网络请求**、不传听歌数据；
  - 每日数量 10 / 20 / 30，探索比例 0 / 20 / 40；确定性排序，同日同偏好同结果，「换一批」优先避开上一批；
  - 推荐理由透明可见；单曲可反馈「不想听这首 / 不再推荐该歌手 / 不再推荐某风格」；风格可三态（喜欢 / 不推荐 / 中性）；可清除学习结果并二次确认；
  - 新增路由 `MUSIC_DAILY = "music_daily"`，入口放在发现页推荐频道（`MusicDailyHomeBanner`，受「在首页显示」控制）与「音乐 → 我的 → 你的音乐」；**不新增工具**（工具中心仍 125 项），不新增依赖/权限/Service/资产，版本号保持 2.6 / 26。

## 二、实现内容

### 1. 新增 `media/MusicDailyPicks.kt`（647 行）

| 能力 | 实现 |
|---|---|
| 文案常量 | `MusicDailyText` 集中定义与 Voyage 1.1.5 `music_daily_*` 逐字对应的中文串（含 `已停用的插件`）及理由/标题模板；`DAILY_STYLES = ["流行","摇滚","民谣","电子","说唱","轻音乐","古风","ACG","爵士","古典","R&B"]`、`DAILY_COUNTS = [10,20,30]`、`DAILY_EXPLORE_OPTIONS = [0,20,40]` |
| 偏好存储 | `DailyPreferences(enabled, count, explorePercent, likedStyles, blockedStyles, blockedArtists, blockedTracks, refreshSalt, lastDay, lastKeys, lastRecognizedAt, lastRecognizedCount)`；`MusicDailyStore` 使用 SharedPreferences `music_daily_picks_v1` / key `prefs_json`，`org.json` 编解码，损坏 JSON `runCatching` 回退默认；`reset(context, keepEnabled)` 保留首页显示开关，重置数量/探索/反馈/学习/识别记录 |
| 清洗规则 | `sanitized()`：数量非法回退 20；探索比例非法回退 20；风格仅保留 `DAILY_STYLES` 内值且不推荐优先于喜欢；歌手去空去重截 100；曲目 key 截 200；`lastKeys` 截 80；`refreshSalt` 非负；识别时间/数量非负 |
| 候选合并 | `DailyCandidate` + `buildDailyCandidates(library, favorites, history)`：本地 `local:<uri>`、收藏 `online:<id>`（携带 `onlineSong`、`isFavorite=true`）、历史 `history:<uri>`（仅 http/https/content/file）；按 `title|artist` 规范化合并；旧有可用 uri 优先；旧无 `onlineSong` 才接受新 uri，避免在线收藏被历史过期直链覆盖；合并 playCount / lastPlayedAt / dateAddedMs / isFavorite / style |
| 口味画像 | `DailyTaste` + `buildDailyTaste(...)`：常听歌手（历史 playCount 权重 + 收藏 +1，排除未知歌手与不推荐歌手）、偏好风格（历史/收藏关键词估算 + 喜欢风格权重 2）、收听时段（`dailyPeriodForHour`：5–10 清晨 / 11–16 午后 / 17–22 夜晚 / 其余深夜）、总播放次数、估算时长（`playCount × durationMs / 3600000` 小时，按完整播放估算）、学习天数（按 yyyyMMdd 去重）、最近歌曲；headline 按常听歌手 ≥2「A与B」/ 1 个「A精选」/ 风格「X精选」/ 今日推荐；subtitle「常听歌手 A」 |
| 风格估算 | `inferDailyStyle(title, artist, album)`：关键词表按 说唱→电子→摇滚→民谣→古风→ACG→爵士→古典→轻音乐→R&B→流行 顺序返回首个命中，未命中返回 null；**不是音频声学识别** |
| 推荐生成 | `generateDailyPicks(candidates, history, prefs, dayKey, avoidKeys, nowMs)`：过滤无源/空标题/不推荐歌手/不推荐曲目/不推荐风格；`explore = 未听过且歌手不在常听歌手集合`；常听歌手集合取历史播放次数 ≥2 的前 5 位；探索分 `100 + 喜欢风格 45 + 近 30 天新增 25 + 收藏 5`；主推荐分 `50 + 常听歌手(120+次数×12) + 收藏 80 + 喜欢风格 65 + 播放次数(25+次数×5) + 最近歌手 35 + 近 30 天新增 15 + 历史来源 5`；理由按「常听歌手 / 重温收藏 / 偏好风格 / 热门推荐 / 新歌推荐 / 与《X》相似 / 适合时段 / 探索 X / 探索新歌手」分支；**主推荐池先取（数量 - 探索目标），探索池补足探索目标**，不足时按总分回填；`avoidKeys` 在各自池中先未避开的、后上一批的；结果按 key 去重 |
| 稳定排序 | `stableDailyHash`：31 乘加 + `and 0x7FFFFFFF`；`dailyDayKey` 用 `yyyyMMdd`；同分按 `"$dayKey|$refreshSalt|$key"` 哈希、再按 key 排序 |
| 辅助格式 | `formatDailyHours` / `formatDailyHoursValue` / `formatDailyReasonArtist/Explore/Style/Scene/Similar` / `formatDailyDislikeStyle` / `formatDailyLastRecognized` / `normalizeDailyName` / `normDailyTrack` |

离线核对：`MusicDailyPicks.kt` 无 `java.net` / `HttpURLConnection` / `okhttp` 等网络导入或调用，仅使用 `android.content.Context`、`org.json` 与 `java.text/date/util`。

### 2. 新增 `media/MusicDailyScreen.kt`（951 行）

- `MusicDailyHomeBanner(onOpen)`：发现页入口卡片，读 `MusicDailyStore.load(context).enabled`，`DisposableEffect` + `LifecycleEventObserver` 在 ON_RESUME 刷新；关闭「在首页显示」后不渲染；卡片文案「每日推荐 / 依据收听偏好挑选 · 本地口味画像」。
- `MusicDailyScreen(navController, container)`：
  - 状态：prefs / history / favorites / library / libraryLoaded / permissionGranted / message / showClearConfirm / recognizing / recognizedSummary；`reloadLibrary()` 调 `scanAudioLibrary`；权限用 `rememberLauncherForActivityResult(RequestPermission)`，Android 13+ 请求 `READ_MEDIA_AUDIO`，旧系统请求 `READ_EXTERNAL_STORAGE`；ON_RESUME 重载历史/收藏/偏好/曲库。
  - 计算：`taste = buildDailyTaste(...)`、`candidates = buildDailyCandidates(...)`、`picks = generateDailyPicks(..., avoidKeys = prefs.lastKeys)`；所有偏好更新经 `updatePrefs` 清洗并落盘；`refreshPicks` 把当前 picks keys 存入 `lastKeys`、`refreshSalt + 1`；`toggleStyle` 三态循环；`dislikeTrack / dislikeArtist / dislikeStyle` 写入不推荐并提示「已更新推荐偏好」；`removeBlockedArtist` 移除不推荐歌手；`clearLearning` 依次 `PlayHistory.clear` + `MusicDailyStore.reset(keepEnabled)` 并提示「已清除听歌记录」；`runStyleRecognition` 扫描本地曲库统计关键词风格，更新 `lastRecognizedAt / lastRecognizedCount`，反馈识别完成 / 没有可识别的新歌曲 / 识别失败。
  - 播放：本地歌曲按 `picks.filter { uri.isNotBlank() }` 组成 `QueueSong` 队列，`container.media.setQueue(queue, index)` + `play()` 后进入播放页；无 uri 但有 `onlineSong` 的收藏按单曲走 `MusicPlaybackController.startSong(...)` 取链，失败提示「无法获取《…》的播放地址，请检查网络后重试」。
  - 界面：`QfTopAppBarBack(title = "每日推荐", subtitle = "本地口味画像 · 不联网")` + 刷新按钮；消息横幅；hero 卡（标题、headline、subtitle、首数/场景/估算时长标签、「播放每日推荐」「换一批」、无历史提示）；空态（未授权显示「授权读取本地音乐」，否则「暂无推荐」+ 换一批）；`DailyPickRow`（点击播放、理由 chip、风格、更多菜单：不想听这首 / 不再推荐该歌手 / 不再推荐某风格）；口味画像卡（常听歌手 / 偏好风格 / 收听次数 / 收听时长（按完整播放估算）/ 收听时段 / 学习轮次 / 完播率（暂未记录）/ 不推荐的歌手与移除 chips）；风格偏好卡（说明按关键词估算不做音频声学识别、11 个三态风格 chips、上次识别时间与数量、立即识别、识别摘要、未授权提示）；推荐设置卡（首页显示 Switch、每日数量、探索比例、推荐来源四行：本地曲库 / 收藏 / 最近播放 / 在线插件「已停用的插件（本期仅使用本地曲库、收藏与最近播放）」、清除入口）；清除 AlertDialog 二次确认（说明会清空最近播放与每日推荐偏好，保留收藏和本地音乐文件）。
- 复用现有共享组件与图标：`QfTopAppBarBack`、`QfFilterChip`、`QfTextButton`、`MusicVoyagePrimaryButton`、`MusicVoyageEmptyState`、`musicUiAccent/Ink/Muted/Card/Line/DisplayFamily`、`LocalThemeDark`、`Icons.Default.AutoAwesome/Refresh/MoreVert/PlayArrow`、`Icons.AutoMirrored.Filled.KeyboardArrowRight`；未新增依赖/图标库。
- 生命周期导入使用项目一致的 `androidx.lifecycle.compose.LocalLifecycleOwner`（静态核对时修正，见报告「静态核对发现与修正」）。

### 3. 接线与公告

- `ui/QfRoutes.kt`：新增 `const val MUSIC_DAILY = "music_daily"`。
- `ui/MainScreen.kt`：在 `MUSIC_HISTORY` 路由后注册 `composable(QfRoutes.MUSIC_DAILY) { MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) { MusicDailyScreen(navController, appContainer) } }`。
- `media/MusicMineScreen.kt`：导入 `Icons.Default.AutoAwesome`；「你的音乐」条目首位新增 `MusicVoyageEntry("每日推荐", "依据收听偏好挑选今日歌曲", ...) { navigate(QfRoutes.MUSIC_DAILY) }`。
- `media/MusicDiscoverScreen.kt`：推荐频道 `channel == 0` 在 `MusicRecognizeBanner` 之后、在线推荐货架之前插入 `MusicDailyHomeBanner(onOpen = { navController.navigate(QfRoutes.MUSIC_DAILY) })`。
- `core/AppVersion.kt`：新增并置顶 R86 公告（id `v2_6_music_daily_picks_r86_2026_12_25`，标题「2.6 增强：音乐每日推荐（本地口味画像）」），版本仍 2.6 / 26。
- `ui/screens/OpenSourceScreen.kt`：置顶 R86 分组「R86 Voyage 1.1.5 音乐每日推荐」，声明仅作功能参考、自有实现、不联网、不接 MusicFree、不做声学识别。
- `README.md`：标题改 R86，新增 R86 增强说明与详细变更索引。
- 工具中心：未新增工具（`ToolsScreen.kt` 未改，`ToolItem(` 计数仍 125）；`app/build.gradle.kts` 未改；`AndroidManifest.xml` 未改（复用既有 `READ_MEDIA_AUDIO` 与 `READ_EXTERNAL_STORAGE maxSdk 32`）。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/MusicDailyPicks.kt` | 新增（647 行）：文案、偏好存储、候选合并、口味画像、风格估算、每日推荐生成 |
| `app/src/main/java/com/toolbox/allinone/media/MusicDailyScreen.kt` | 新增（951 行）：每日推荐页、首页横幅、口味画像、风格三态、反馈菜单、清除确认、播放接线 |
| `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt` | 新增 `MUSIC_DAILY = "music_daily"` |
| `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt` | 注册 `MUSIC_DAILY -> MusicDailyScreen`（音乐配色） |
| `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt` | 「你的音乐」新增「每日推荐」入口 |
| `app/src/main/java/com/toolbox/allinone/media/MusicDiscoverScreen.kt` | 推荐频道新增受开关控制的 `MusicDailyHomeBanner` |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增并置顶 R86 公告 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R86 参考分组 |
| `README.md` | 标题改 R86，新增 R86 说明与索引 |
| `tools/test_round316_music_daily_picks.py` | 新增（609 行）：R86 静态契约 + 文案逐字对照 + Python 镜像测试 |
| `CHANGELOG_v2.6_R86.md`、`reports/ROUND316_R86_VOYAGE_MUSIC_DAILY_PICKS_20261225.md` | 本轮变更记录与报告 |

## 四、验证

- `python3 tools/test_round316_music_daily_picks.py`：检查 R86 文件/文案逐字对照 Voyage 中文串、离线约束、偏好清洗、候选合并/画像/推荐生成 Python 镜像不变量（确定性、不推荐过滤、探索比例、换一批避让、理由模板）、页面/路由/入口/公告/开源分组/README、工具数 125、版本 2.6/26、Kotlin 括号配平、长程节点存在。
- `python3 tools/test_round315_radio_voyage.py`：R85 回归通过，确认 R86 未破坏电台/悬浮球静态契约与工具数。
- 未运行 Gradle/compile/test/assemble/打包/构建；未真机安装；未使用平台浏览器。静态核对不能替代编译与真机验收。

## 五、明确限制与非目标

- **不联网**：每日推荐完全基于本机数据，不抓取 Voyage 在线接口、不接 MusicFree 插件；设置中「在线插件」如实显示「已停用的插件」。
- **不做音频声学识别**：风格由标题/歌手/专辑关键词估算；可在页面点击「立即识别」重新统计，首次识别需读取本地音乐权限。
- **完播率**：`PlayHistory` 未记录完播率，口味画像如实显示「暂未记录」，不伪造百分比。
- **在线收藏播放**：收藏曲目无稳定直链，按单曲经 `MusicPlaybackController.startSong` 取链；失败提示检查网络。本地歌曲按本地队列连播；混合队列不强行把在线收藏塞进本地队列。
- **未新增工具**（工具中心仍 125 项）、未新增依赖/权限/Service/资产；版本号保持 2.6 / 26；未编译/未打包/未真机。
- 【下一步建议】在获得编译授权后运行 `python3 tools/test_round316_music_daily_picks.py`、增量编译与真机验收；后续若引入完整插件体系，需单独评估权限、来源许可与播放链路。

## 六、经验与长程记录

- 经验：`/home/user/.doubao/agent_mode/workspace/experience/qingfeng-toolbox-r86-music-daily-picks.md`
- 报告：`reports/ROUND316_R86_VOYAGE_MUSIC_DAILY_PICKS_20261225.md`
- 长程：`.long-horizon/brain/` R86 任务/决策/模式/里程碑节点与 `graph-index.json`、`loop-state.json`。