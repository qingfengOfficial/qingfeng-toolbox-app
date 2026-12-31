# ROUND316 · R86 Voyage 1.1.5 音乐每日推荐（本地口味画像）移植报告

日期：2026-12-25
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`（`music_daily_*`，约 6517–6584 行）

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**，未安装真机，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源，未调用 Voyage 在线接口，未新增网络请求。

## 一、目标与依据

用户给出「继续下一步开发」后，R86 接续 R85 的 Voyage 最新版功能移植路线。R85 曾记录 `music_daily_plugin_off`（已停用的插件）需要完整插件体系、暂不做；R86 重新核对 Voyage 1.1.5 后确认其还有整套 `music_daily_*` 本地每日推荐文案，因此选择以清风自有实现落地「音乐每日推荐（本地口味画像）」：

| Voyage 1.1.5 字符串 key | 中文字符串（实读） | 行号 | 清风 R86 落地 |
|---|---|---|---|
| `music_daily_title` | 每日推荐 | 6582 | 页面标题、发现页横幅、我的入口 |
| `music_daily_default_headline` / `default_subtitle` | 今日推荐 / 依据收听偏好挑选 | 6535 / 6536 | 画像无数据时的 headline / subtitle |
| `music_daily_enabled_desc` | 在首页显示 | 6543 | 推荐设置首页显示 Switch 说明；关闭后隐藏发现页横幅 |
| `music_daily_count` / `explore` / `learning` | 每日数量 / 探索比例 / 学习轮次 | 6533 / 6544 / 6550 | 设置项与口味画像指标行 |
| `music_daily_taste` / `taste_empty` | 口味画像 / 收听记录不足 | 6572 / 6574 | 口味画像卡标题、空态提示 |
| `music_daily_taste_artists` / `styles` / `listens` / `time` / `hours` / `finish` | 常听歌手 / 偏好风格 / 收听次数 / 收听时长 / 收听时段 / 完播率 | 6573 / 6580 / 6578 / 6581 / 6576 / 6575 | 口味画像 8 项指标；完播率显示「暂未记录」 |
| `music_daily_blocked_artists` / `blocked_none` | 不推荐的歌手 / 暂无 | 6527 / 6528 | 画像卡显示不推荐歌手与移除 chips |
| `music_daily_clear` / `clear_action` / `clear_confirm` / `cleared` | 清除听歌记录与学习结果 / 清除 / 清除后将重新学习收听偏好。/ 已清除听歌记录 | 6529–6532 | 设置卡清除入口、二次确认弹窗、完成提示 |
| `music_daily_dislike_track` / `dislike_artist` / `disliked` | 不想听这首 / 不再推荐该歌手 / 已更新推荐偏好 | 6539 / 6537 / 6540 | 单曲更多菜单反馈与提示 |
| `music_daily_refresh` / `play` / `empty` | 换一批 / 播放每日推荐 / 暂无推荐 | 6565 / 6554 / 6541 | hero 操作、空态标题 |
| `music_daily_settings` / `styles` / `styles_desc` / `style_liked` / `style_blocked` | 推荐设置 / 风格偏好 / 点按一次喜欢，再点按不推荐 / 喜欢 / 不推荐 | 6567 / 6570 / 6571 / 6569 / 6568 | 设置卡、11 个三态风格 chips |
| `music_daily_platforms` / `plugin_off` | 推荐来源 / 已停用的插件 | 6553 / 6555 | 来源四行；在线插件如实显示「已停用的插件」 |
| `music_daily_audio` / `audio_run` / `audio_running` / `audio_done` / `audio_failed` / `audio_none` / `audio_last` | 风格识别 / 立即识别 / 正在识别 / 识别完成 / 识别失败 / 没有可识别的新歌曲 / 上次识别 %1$s | 6517 / 6524 / 6525 / 6519 / 6521 / 6523 / 6522 | 风格识别按钮、状态与上次识别摘要 |
| `music_daily_reason_*` / `dislike_style` / `scenes` / `data` | 常听歌手 %1$s / 探索 %1$s / 探索新歌手 / 新歌推荐 / 热门推荐 / 重温收藏 / 适合%1$s / 与《%1$s》相似 / 偏好风格 %1$s / 不再推荐%1$s / 场景 / 数据 | 6556–6566 | 推荐理由模板、减少风格理由、场景标签 |
| `music_daily_title_one` / `title_two` / `hours_value` | %1$s精选 / %1$s与%2$s / %1$s 小时 | 6583 / 6584 / 6545 | 画像 headline 模板与时长格式 |

- 事实：`music_daily_*` 在中文资源中逐条实读；`music_daily_plugin_off` 位于 6555 行（英文 `Disabled plugin`）。
- 事实：清风现有 `PlayHistory`、`MusicFavorites`、`LibrarySong`/`scanAudioLibrary`、`MusicPlaybackController`、`container.media.setQueue/play` 可直接复用，无需新依赖。
- 【决策】不硬做 MusicFree 插件体系：采用「本地口味画像 + 可解释推荐」；完全本地、不联网；风格为关键词估算（非声学识别）；完播率如实显示「暂未记录」；在线插件来源标注「已停用的插件」；新增路由与入口但不新增工具（工具中心仍 125 项），不新增权限/依赖/Service/资产，版本号 2.6 / 26。
- 【明确非目标】不抓取 Voyage 在线接口；不实现 MusicFree 插件下载/执行；不做音频声学模型；不新增推荐服务端；不改版本号；不运行 Gradle；不使用平台浏览器。

## 二、实现的架构与交互

### 1. `media/MusicDailyPicks.kt`（新增，647 行）

- `MusicDailyText`：集中定义上表全部中文串与模板（逐字对照 Voyage 1.1.5）。
- 常量：`DAILY_STYLES = ["流行","摇滚","民谣","电子","说唱","轻音乐","古风","ACG","爵士","古典","R&B"]`；`DAILY_COUNTS = [10,20,30]`；`DAILY_EXPLORE_OPTIONS = [0,20,40]`。
- `DailyPreferences` + `sanitized()`：count / explorePercent 非法值回退 20；风格仅保留合法值且 blocked 优先；blockedArtists 去空去重截 100；blockedTracks 截 200；`refreshSalt ≥ 0`；`lastKeys` 截 80；`lastRecognizedAt / lastRecognizedCount` 非负。
- `MusicDailyStore`：SharedPreferences `music_daily_picks_v1` / `prefs_json`；`org.json` 编解码；损坏 JSON 用 `runCatching` 回退 `DailyPreferences()`；`reset(context, keepEnabled)` 保留首页显示开关并重置其余偏好。
- 候选：`DailySource` 枚举（LOCAL / FAVORITE / HISTORY）、`DailyCandidate`、`DailyPick`、`DailyTaste`；`buildDailyCandidates(library, favorites, history)` 将本地 `LibrarySong` → `local:<uri>`、收藏 `OnlineSong` → `online:<id>`（携带 `onlineSong`、`isFavorite=true`）、历史项仅接受 `http/https/content/file` URI → `history:<uri>`；按 `title|artist` 规范化合并，旧有可用 uri 优先，旧无 `onlineSong` 才接受新 uri（避免在线收藏被历史过期直链覆盖），合并 playCount / lastPlayedAt / dateAddedMs / isFavorite / style。
- 画像：`buildDailyTaste(...)`：常听歌手（历史 playCount + 收藏 +1，排除未知歌手与 blockedArtists）、偏好风格（历史/收藏关键词 + likedStyles 权重 2）、收听时段（`dailyPeriodForHour`：5–10 清晨 / 11–16 午后 / 17–22 夜晚 / 其余深夜）、总播放次数、估算时长（`playCount × durationMs / 3600000f` 小时）、学习天数（`yyyyMMdd` 去重）、最近歌曲；headline：≥2 常听歌手「A与B」、1 个「A精选」、风格「X精选」、否则「今日推荐」；subtitle 为「常听歌手 A」或默认副标题。
- 风格估算：`inferDailyStyle(title, artist, album)` 按关键词表顺序 说唱→电子→摇滚→民谣→古风→ACG→爵士→古典→轻音乐→R&B→流行 返回首个命中，否则 null。
- 推荐：`generateDailyPicks(candidates, history, prefs, dayKey, avoidKeys, nowMs)`：
  - 过滤无可用源 / 空标题 / blockedArtists / blockedTracks / blockedStyles；
  - `explore = 未听过且歌手不在常听歌手集合`；常听歌手集合取历史播放次数 ≥2 的前 5 位；
  - 探索分：`100 + likedStyle 45 + 近 30 天新增 25 + isFavorite 5`；
  - 主推荐分：`50 + 常听歌手(120 + 播放次数×12) + isFavorite 80 + likedStyle 65 + 播放次数(25 + 次数×5) + 最近歌手 35 + 近 30 天新增 15 + 历史来源 5`；
  - 主推荐池先取 `target - exploreTarget` 首，探索池取 `exploreTarget` 首；不足时按总分从两池剩余回填；各池内 `avoidKeys` 先未避开、后上一批；同分按 `stableDailyHash("$dayKey|$refreshSalt|$key")` 再 key 排序；结果按 key 去重；
  - 理由优先级与分支见源码（常听歌手 / 重温收藏 / 偏好风格 / 热门推荐 / 新歌推荐 / 与《X》相似 / 适合时段 / 探索 X / 探索新歌手）。
- 离线核对：`MusicDailyPicks.kt` 无 `java.net` / `HttpURLConnection` / `openConnection` / `okhttp` / `URL(`；仅依赖 `android.content.Context`、`org.json`、`java.text/date/util`。

### 2. `media/MusicDailyScreen.kt`（新增，951 行）

- `MusicDailyHomeBanner(onOpen)`：读 `MusicDailyStore.load(context).enabled`，`DisposableEffect` + `LifecycleEventObserver` ON_RESUME 刷新；禁用不渲染；点击进入 `MUSIC_DAILY`。
- `MusicDailyScreen(navController, container)`：
  - 权限：Android 13+ `READ_MEDIA_AUDIO`，旧系统 `READ_EXTERNAL_STORAGE`；`rememberLauncherForActivityResult(RequestPermission)`；未授权时提供「授权读取本地音乐」按钮并区分空态。
  - 数据：`PlayHistory.load`、`MusicFavorites.load`、`MusicDailyStore.load`、`scanAudioLibrary`；ON_RESUME 重载；`LaunchedEffect(message)` 2.6 秒后清除提示。
  - 偏好操作：`updatePrefs` 统一清洗落盘；`refreshPicks` 存 lastKeys + refreshSalt+1；`toggleStyle` 中性→喜欢→不推荐→中性；`dislikeTrack / dislikeArtist / dislikeStyle`；`removeBlockedArtist`；`clearLearning` = `PlayHistory.clear` + `MusicDailyStore.reset(keepEnabled)` + 二次确认；`runStyleRecognition` 异步扫描本地并统计关键词风格，写 `lastRecognizedAt / lastRecognizedCount`，更新识别摘要。
  - 播放：本地歌曲按 `picks.filter { uri.isNotBlank() }` 组成 `QueueSong` 队列并 `container.media.setQueue(queue, index)` + `play()` + 导航 `MediaPlayerRoute.create(Uri.parse(pick.uri))`；无 uri 的在线收藏按单曲调用 `MusicPlaybackController.startSong(song = online, list = favorites, preferredSource = MusicPlaybackPreferences.sourceName(context))`，失败提示检查网络。
  - UI：Scaffold + `QfTopAppBarBack`（标题「每日推荐」、副标题「本地口味画像 · 不联网」、刷新 action）；消息横幅；hero 卡（headline、subtitle、首数/场景/估算时长 tags、播放每日推荐、换一批、无历史提示）；`DailyPickRow`（更多菜单三项：不想听这首 / 不再推荐该歌手 / 不再推荐某风格）；口味画像卡（8 项指标 + 不推荐歌手移除 chips）；风格偏好卡（关键词估算说明、11 个三态 chips、上次识别、立即识别、识别摘要、未授权提示）；推荐设置卡（首页显示、数量、探索比例、来源四行、清除）；清除 AlertDialog。
- 复用组件：`QfTopAppBarBack`、`QfFilterChip`、`QfTextButton`、`MusicVoyagePrimaryButton`、`MusicVoyageEmptyState`、`musicUiAccent/Ink/Muted/Card/Line/DisplayFamily`、`LocalThemeDark`、`Icons.Default.AutoAwesome/Refresh/MoreVert/PlayArrow`、`Icons.AutoMirrored.Filled.KeyboardArrowRight`；无新增图标库/依赖。

### 3. 接线、公告与开源说明

- `ui/QfRoutes.kt`：`MUSIC_HISTORY` 后新增 `const val MUSIC_DAILY = "music_daily"`。
- `ui/MainScreen.kt`：`MUSIC_HISTORY` 后新增 `composable(QfRoutes.MUSIC_DAILY) { MaterialTheme(colorScheme = musicColorScheme(LocalThemeDark.current)) { com.toolbox.allinone.media.MusicDailyScreen(navController, appContainer) } }`。
- `media/MusicMineScreen.kt`：新增 `import androidx.compose.material.icons.filled.AutoAwesome`；「你的音乐」entries 首位新增 `MusicVoyageEntry("每日推荐", "依据收听偏好挑选今日歌曲", Icons.Default.AutoAwesome) { navController.navigate(QfRoutes.MUSIC_DAILY) { launchSingleTop = true } }`。
- `media/MusicDiscoverScreen.kt`：`channel == 0` 在 `MusicRecognizeBanner` 后、在线 `dailyRecommendation` 货架前插入 `MusicDailyHomeBanner`。
- `core/AppVersion.kt`：新增 `ANNOUNCEMENT_BODY_2026_12_25_R86` 并置顶 `id = "v2_6_music_daily_picks_r86_2026_12_25"`，版本仍 2.6 / 26。
- `ui/screens/OpenSourceScreen.kt`：置顶「R86 Voyage 1.1.5 音乐每日推荐」分组，声明仅参考字符串语义、自有实现、不联网、不接 MusicFree、不做声学识别。
- `README.md`：标题改 R86，插入 R86 说明与索引。
- 未修改 `ToolsScreen.kt`（工具数仍 125）、`app/build.gradle.kts`（2.6 / 26）、`AndroidManifest.xml`（既有权限足够，未新增 `SYSTEM_ALERT_WINDOW` 等）。

## 三、静态核对发现与修正

1. **生命周期导入不一致（已修）**：`MusicDailyScreen.kt` 初稿使用 `androidx.compose.ui.platform.LocalLifecycleOwner`；对照 `MusicDiscoverScreen.kt` 实读为 `androidx.lifecycle.compose.LocalLifecycleOwner`，已改为后者并补充 `FontWeight` 导入；测试增加导入契约断言，避免编译时找不到已废弃导入。
2. **Voyage 键名与中文串映射（已核对）**：`music_daily_taste_hours` 实为「收听时段」，`music_daily_taste_time` 实为「收听时长」；测试按 Voyage 资源键名逐字校验，避免凭字面猜测键名。UI 展示仍为「收听时长」「收听时段」。
3. **选择顺序与探索回填（已修）**：初稿先取探索池再取主推荐池，导致主推荐头部歌手不一定排在列表最前；改为**主推荐池先取 `target - exploreTarget`，探索池再取 `exploreTarget`**，不足时按总分回填，并保留 explore 标记。同步更新 Python 镜像测试。
4. **常听歌手阈值（已修）**：初稿所有有历史播放的歌手都进 top5，一首歌的偶听歌手也能拿到 120 分常听加权；改为**只把历史播放次数 ≥2 的歌手计入常听歌手集合（前 5）**；画像卡仍可展示偶听歌手。同步更新 Python 镜像。
5. **风格/探索分支空安全（已整理）**：探索理由分支统一用 `style.orEmpty()`，并保留 `isNullOrBlank` 分支；测试镜像覆盖「新歌推荐」「探索 流行」两种理由。
6. **测试夹具校准**：Python 镜像夹具改用 10 首以上候选（含 8 首同歌手、1 首收藏、2 首探索），验证探索比例 2/10 上限、收藏重温理由、换一批避让后出现未选候选、不推荐曲目被过滤；另加小夹具验证非 top 歌手收藏曲理由为「重温收藏」。

## 四、文件变更清单

| 文件 | 类型 | 内容 |
|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/MusicDailyPicks.kt` | 新增 | 647 行：文案、偏好存储、候选合并、口味画像、风格估算、每日推荐生成 |
| `app/src/main/java/com/toolbox/allinone/media/MusicDailyScreen.kt` | 新增 | 951 行：每日推荐页、发现页横幅、偏好/识别/清除/播放交互 |
| `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt` | 修改 | 新增 `MUSIC_DAILY = "music_daily"` |
| `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt` | 修改 | 注册 `MUSIC_DAILY -> MusicDailyScreen`（音乐配色） |
| `app/src/main/java/com/toolbox/allinone/media/MusicMineScreen.kt` | 修改 | 「你的音乐」新增「每日推荐」入口与 AutoAwesome 导入 |
| `app/src/main/java/com/toolbox/allinone/media/MusicDiscoverScreen.kt` | 修改 | 推荐频道插入 `MusicDailyHomeBanner` |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 修改 | 新增并置顶 R86 公告 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 修改 | 置顶 R86 参考分组 |
| `README.md` | 修改 | 当前版本改 R86，新增 R86 说明与索引 |
| `tools/test_round316_music_daily_picks.py` | 新增 | 609 行：R86 静态契约 + Voyage 文案逐字对照 + Python 镜像测试 |
| `CHANGELOG_v2.6_R86.md` | 新增 | 本轮变更记录 |
| `reports/ROUND316_R86_VOYAGE_MUSIC_DAILY_PICKS_20261225.md` | 新增 | 本报告 |

## 五、验证命令与结果

- `python3 tools/test_round316_music_daily_picks.py`
  - 覆盖：R86 文件存在；`MusicDailyPicks.kt` 离线无网络调用；文案逐字对照 Voyage 1.1.5 `music_daily_*`（固定串 + 模板串）；偏好清洗；候选合并/画像/推荐生成 Python 镜像（确定性、不推荐过滤、探索比例上限、换一批避让、理由模板、收藏重温理由、不推荐曲目消失）；页面契约（权限、生命周期释放、播放器调用、清除确认、识别说明、来源四行、横幅开关）；路由/我的/发现页接线；工具数 125；版本 2.6/26；公告与开源分组顺序；README；文档/报告/经验关键声明；Kotlin 词法括号配平；长程节点存在。
  - 结果：通过（全部检查项通过，0 失败）。
- `python3 tools/test_round315_radio_voyage.py`
  - 结果：通过（R85 静态契约 + 镜像纯函数回归，所有检查通过）；确认工具中心仍 125、R85 文档/节点仍完整。
- 未运行 Gradle 编译/单测/打包，未真机安装，未使用平台浏览器；上述结果仅代表源码/文案/纯函数镜像与静态契约核对。

## 六、限制与风险

- **未编译**：新增约 1,600 行 Kotlin/Compose，尚未经过 Kotlin 编译器与 Compose 编译器验证；可能出现 API 签名、导入、Compose 状态捕获等编译问题，静态括号配平不能替代编译。风险点：`MusicDailyScreen.kt` 本地函数捕获 Compose 状态、`AlertDialog` 与 `QfFilterChip` 别名参数、`LifecycleEventObserver` SAM 写法。
- **未真机**：布局、滚动、对话框、权限弹窗、播放跳转均未实机验证；`LazyColumn` 中 hero 与列表项混排的视觉密度未截图确认。
- **风格估算不准确**：仅按标题/歌手/专辑关键词估算，存在误判；页面已明确说明「不做音频声学识别」，用户可手动三态修正。
- **完播率缺口**：`PlayHistory` 未记录完播率，口味画像固定显示「暂未记录」；若后续需要真实完播率，应在播放器写入完成事件与总时长，再扩展画像。
- **在线收藏播放**：收藏仅存 `OnlineSong`（无直链），依赖网络与现有 `MusicPlaybackController` 取链；离线时只可播放本地歌曲。混合队列中在线收藏不进入本地 `QueueSong` 队列，避免本地播放器拿到无效 uri。
- **MusicFree 插件体系**：未实现；「推荐来源」中的在线插件行如实显示 Voyage 字符串「已停用的插件」。若后续立项完整插件体系，需单独评估权限、脚本安全、来源许可与合规。
- **数据范围**：本地曲库仅在授权后扫描；未授权时画像只依据历史与收藏；历史最多 100 条（既有 `PlayHistory` 上限），偏好截断见 `sanitized()`。

## 七、下一步建议

1. 获得编译授权后，先跑 `python3 tools/test_round316_music_daily_picks.py` 与增量 Kotlin 编译，优先修复编译期 API/导入问题。
2. 真机验收：权限首次请求与拒绝分支、发现页横幅开关、我的入口、口味画像、风格三态、单曲反馈、换一批、清除二次确认、本地队列连播、在线收藏单曲取链失败提示。
3. 若需补齐完播率，可在播放页退出/切歌时记录完成比例到 `PlayHistory`（保持向后兼容），再在画像中展示真实完播率。
4. 后续若继续消化 Voyage 1.1.5 其余功能，先清点 `music_daily_*` 中未做项（如插件体系、语种/情绪画像）与剩余非音乐模块，由用户选择方向后再动手。