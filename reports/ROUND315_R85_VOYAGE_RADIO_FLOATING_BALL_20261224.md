# ROUND315 · R85 Voyage 1.1.5 电台 + 电台悬浮球移植报告

日期：2026-12-24
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**，未安装真机，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源，未调用 Voyage 在线接口。

## 一、目标与依据

R84 已交付 1.1.5 视频小窗并处理完 `floating_window_*` 五条新增串；截至 R84，1.1.5 相对 1.1.4 的 17 条新增串已处理 16 条，仅剩 `music_daily_plugin_off`（已停用的插件）与两条电台悬浮球新增串。用户给出「继续下一步」后，R85 选取与电台相关的剩余新增串，新增清风自有「在线电台」模块并落地页面内电台悬浮球：

| 1.1.5 字符串 key | 中文字符串（实读） | 行号 | 英文（实读） | 清风 R84 现状 | R85 处理 |
|---|---|---|---|---|---|
| `radio_floating_ball_close` | 关闭悬浮球 | 10005 | Close floating ball | 无电台模块 | 悬浮球面板关闭按钮（`onClose` → `closePlayer()`）与迷你条关闭电台 |
| `radio_floating_ball_collapse` | 收回悬浮球 | 10006 | Shrink to floating ball | 无 | 迷你条 `KeyboardArrowDown` 入口 + 面板右上折叠按钮 |
| `radio_floating_ball_expand` | 展开播放控制 | 10007 | Show playback controls | 无 | 58dp 圆形悬浮球 contentDescription / onClickLabel，点击展开 268dp 控制面板 |
| `radio_floating_ball_open` | 打开播放器 | 10008 | Open player | 无 | 展开面板 `KeyboardArrowUp` 按钮（`onOpen` 恢复迷你播放条） |

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 实读上述四条；`radio_floating_ball_collapse` / `radio_floating_ball_expand` 为 1.1.5 新增，`close` / `open` 在 1.1.4 已有。`music_daily_plugin_off` 位于行 6555（英文 `Disabled plugin`）。
- 事实：R84 调研确认清风仓库无电台页面 / 播放器（仅有零散英文 `radio` 命中歌词清洗、通知等）；Voyage 有完整电台模块（`radio_*` 约 301 条）与 MusicFree 插件系统（约 40 条 `music_plugin_*` + `assets/musicfree/`）。
- 事实：公开 Radio Browser API 在本机 Python urllib 实测可达（非 Voyage 接口）：
  - `https://de1.api.radio-browser.info/json/stations/search?hidebroken=true&order=clickcount&reverse=true&limit=3&countrycode=CN` 返回 `CCTV-13 新闻（伴音）`、`CNR-1 中国之声`、`CNR-3 音乐之声`；
  - `name=中国` 返回 CNR-1 中国之声 / 中国之声，`name=bbc` 返回 BBC World Service / BBC Radio 6 Music / BBC Radio 4；
  - 响应字段包含 `stationuuid / name / url_resolved / url / favicon / country / language / tags / codec / bitrate / clickcount / homepage`。
- 【决策】做「在线电台」最小可用闭环，而不是只做静态悬浮球：
  - 新增 1 个工具（124 → 125），使用公开 Radio Browser 镜像；收藏、最近、自定义电台存本机 SharedPreferences；自定义流只接受 `http/https`；
  - 页面内复用单一 ExoPlayer（既有 media3 1.5.1 + HLS/DASH 模块），不新增依赖 / 权限 / 资产 / Service；
  - 迷你播放条 + 58dp 可拖动圆形悬浮球 + 268dp 紧凑面板，复用 R82 `clampFloatingBallDrag` 与动效开关；
  - 不申请 `SYSTEM_ALERT_WINDOW`，不做后台播放 / 通知栏控制 / 系统悬浮窗；不实现 MusicFree 插件系统。
- 【明确非目标】不做 Voyage 电台全套（频道分类、地区、睡眠铃声、均衡器、CarPlay 等）；不抓取 / 缓存远程台标；不改版本号；不运行 Gradle；不使用平台浏览器。

## 二、实现的架构与交互

### 1. `media/RadioStations.kt`（新增，244 行）

- 模型：`RadioStation(id, name, streamUrl, faviconUrl, country, language, tags, codec, bitrate, homepage, isCustom)`，派生 `metaLine` / `qualityLine`。
- URL 校验：`isValidRadioStreamUrl`（trim、拒绝空白、只接受 `http://` / `https://` 且长度 > 8）、`normalizeRadioStreamUrl`。
- 目录客户端 `RadioCatalog`：
  - `search(scope, query, limit = 40)`：`/json/stations/search?hidebroken=true&order=clickcount&reverse=true&limit=...`；`DOMESTIC` 追加 `countrycode=CN`；关键词用 `URLEncoder.encode(keyword, "UTF-8")` 追加 `name=`；`limit` 限制 1..60。
  - `fetchJson`：`withContext(Dispatchers.IO)`，依次尝试 `de1 / nl1 / at1.api.radio-browser.info`；`HttpURLConnection` connectTimeout 8s、readTimeout 12s、`Accept: application/json`、`User-Agent: QingFengToolbox/2.6 (Android)`；非 2xx 抛错后切换镜像；`finally` 断开；`CancellationException` 原样抛出。
  - `parseStations`：`url_resolved` 为空回退 `url`；再次校验 URL；空 `name` 回退「未命名电台」；空 `stationuuid` 回退流地址；映射 `favicon / country / language / tags / codec / bitrate / homepage`；按 `streamUrl` 去重，最多 60 条。
- 本机存储 `RadioStationStore`：SharedPreferences `qf_radio_stations_v1`，键 `favorites` / `recents` / `custom`；上限 100 / 30 / 50；收藏与最近按 `id` 或 `streamUrl` 匹配去重；`saveCustom` 校验名称与流地址；`deleteCustom` 只删自定义列表；`decode` 用 `runCatching` 容错并跳过非法 URL。

### 2. `media/RadioFloatingBall.kt`（新增，295 行）

- 常量（逐字对应 1.1.5 行 10005–10008）：`RADIO_FLOATING_BALL_CLOSE = "关闭悬浮球"`、`RADIO_FLOATING_BALL_COLLAPSE = "收回悬浮球"`、`RADIO_FLOATING_BALL_EXPAND = "展开播放控制"`、`RADIO_FLOATING_BALL_OPEN = "打开播放器"`。
- 签名接收 `station / isPlaying / isBuffering / expanded / onExpandedChange / onToggle / onOpen / onClose / modifier`；不包含 ExoPlayer，不新建播放器。
- 收起态：58dp 圆形球，`semantics contentDescription = 展开播放控制`，`clickable(onClickLabel = 展开播放控制)` 展开；`pointerInput(maxLeft, maxUp, maxDown)` + `detectDragGestures`，`change.consume()`，复用 `MusicFloatingBall.kt` 的 `internal fun clampFloatingBallDrag`；`maxLeft = max(0, screenWidthDp.dp - 82.dp)`、`maxUp = max(0, screenHeightDp.dp - 230.dp)`、`maxDown = 96.dp`；右下角 20dp 角标显示播放/暂停或缓冲进度。
- 展开态：268dp 面板（22dp 圆角、10dp 阴影、描边、`tonalElevation = 3.dp`）；左侧 40dp 电台图标（缓冲时转圈）；电台名 + 状态；右上 `KeyboardArrowDown`（`收回悬浮球`）折叠；下行播放/暂停、`KeyboardArrowUp`（`打开播放器`，`onOpen`）、`Close`（`关闭悬浮球`，`onClose`）。
- 拖拽偏移 `dragX/dragY` 用 `rememberSaveable`；展开时锚定 BottomEnd，折叠后保留拖动位置；`AnimatedContent` 遵循 `LocalMotionEnabled` / `LocalMotionScale`。

### 3. `media/RadioScreen.kt`（新增，983 行）

- 状态：`RadioTab`（国内 / 国际 / 收藏 / 最近 / 自定义）；`rememberSaveable` 保存 tab、query、submittedQuery、sleepMinutes、radioFloatingBall、radioFloatingExpanded；`favorites / recents / customStations` 由 `RadioStationStore` 读取并在写操作后刷新。
- 播放器：`val player = remember(context) { ExoPlayer.Builder(context).build() }`（页面仅一个）；`DisposableEffect(player)` 注册 `Player.Listener`（`onIsPlayingChanged` / `onPlaybackStateChanged` / `onPlayerError`），`onDispose` 移除监听并 `player.release()`。
- 播放：`playStation` 设置 `MediaItem.fromUri(station.streamUrl)` → `prepare()` → `playWhenReady = true`，写入最近收听；同台再点走 `togglePlayback` 暂停/继续；`playbackError != null` 或 `STATE_IDLE` 时重新 prepare 重试；`closePlayer` 停止并清空当前电台、错误、定时关闭与悬浮球状态。
- 目录：`LaunchedEffect(tab, submittedQuery, refreshToken)` 仅在国内/国际调用 `RadioCatalog.search`；管理 `loading / error / remoteStations`；首屏加载态、空结果态、错误重试与保留旧数据的行内错误卡；手动刷新按钮和重试按钮共用 `refreshToken`。
- UI：
  - `QfTopAppBarBack(title = "电台", subtitle = "公开电台目录 · 直播流 · 本机收藏与自定义")`，右上「添加自定义电台」；
  - 国内/国际显示 `OutlinedTextField` 搜索框 +「搜索」按钮；`QfFilterChip` 五分段；`LazyColumn` 展示 `NativeSurfaceCard` 电台卡（点击播放、收藏星标、自定义删除按钮；当前台高亮并显示状态）；
  - 空态：收藏「还没有收藏的电台」、最近「还没有收听记录」、自定义「还没有自定义电台，点击右上角 + 添加」；
  - 自定义弹窗：名称必填 + `isValidRadioStreamUrl` 校验 + 可选标签；保存后写本机并跳「自定义」；删除二次确认；
  - 迷你条 `RadioMiniPlayer`：电台名、状态 / 错误、定时关闭（0 → 15 → 30 → 60 → 0 循环，显示剩余分钟，到点 `player.pause()`）、播放/暂停、`KeyboardArrowDown`（`收回悬浮球`）与关闭电台；
  - 悬浮球叠层：BottomEnd 的 `AnimatedVisibility` 渲染 `RadioFloatingBall`；`onOpen` 仅恢复迷你条，不中断播放；`onClose` 调 `closePlayer()`；
  - `BackHandler` 顺序：悬浮球展开 → 收回面板；悬浮球收起 → 恢复迷你条；否则 `popBackStack()` 退出并释放播放器。

### 4. 接线与公告

- `ui/QfRoutes.kt`：`const val TOOL_RADIO = "tool_radio"`。
- `ui/screens/ToolsScreen.kt`：`toolItems` 在白噪音后新增 `ToolItem("在线电台", Icons.Default.Radio, QfRoutes.TOOL_RADIO, "...", "媒体", "Voyage", false, listOf("Radio Browser", "直播流", "收藏/最近", "自定义", "悬浮球"))`；工具清单 124 → 125（`ToolItem(` 调用计数 125）。
- `ui/MainScreen.kt`：导入 `RadioScreen`，注册 `composable(QfRoutes.TOOL_RADIO) { RadioScreen(navController) }`；`tool_` 前缀自动命中全屏路由（不显示底部导航）。
- `core/AppVersion.kt`：R85 公告置顶 `v2_6_radio_voyage_r85_2026_12_24`，版本仍 2.6 / 26。
- `ui/screens/OpenSourceScreen.kt`：置顶 R85 分组（Radio Browser 公开接口 + Voyage 电台悬浮球字符串参考）。

## 三、文件变更清单

| 文件 | 类型 | 内容 |
|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/RadioStations.kt` | 新增 244 行 | 电台模型、URL 校验、Radio Browser 客户端、SharedPreferences 本机存储 |
| `app/src/main/java/com/toolbox/allinone/media/RadioFloatingBall.kt` | 新增 295 行 | 电台页面内悬浮球、拖拽夹紧、268dp 面板、四条文案常量 |
| `app/src/main/java/com/toolbox/allinone/media/RadioScreen.kt` | 新增 983 行 | 电台页、搜索、播放控制、定时关闭、自定义电台、迷你条与悬浮球接线 |
| `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt` | 修改 | 新增 `TOOL_RADIO` |
| `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt` | 修改 | 新增「在线电台」条目（124 → 125） |
| `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt` | 修改 | 导入并注册 `TOOL_RADIO` 路由 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 修改 | 新增 R85 公告并置顶 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 修改 | 置顶 R85 电台参考分组 |
| `README.md` | 修改 | 标题改 R85、新增 R85 增强说明、索引加 `CHANGELOG_v2.6_R85.md` |
| `tools/test_round315_radio_voyage.py` | 新增 313 行 | R85 静态契约 + JSON 解析 / URL 校验 / 悬浮球边界镜像测试 |
| `CHANGELOG_v2.6_R85.md` | 新增 | 变更记录 |
| `reports/ROUND315_R85_VOYAGE_RADIO_FLOATING_BALL_20261224.md` | 新增 | 本报告 |

未新增 Gradle 依赖、资产、权限、Service；`AndroidManifest.xml` 无需修改；`THIRD_PARTY_NOTICES.md` 无需变更（未打包 Voyage 或 Radio Browser 代码 / 资源）。

## 四、验证记录（静态与镜像，未编译）

1. **词法括号配平**：对 8 个新增/修改 Kotlin 文件去除字符串 / 字符 / 注释后检查 `()[]{}`：`RadioStations.kt`、`RadioFloatingBall.kt`、`RadioScreen.kt`、`QfRoutes.kt`、`ToolsScreen.kt`、`MainScreen.kt`、`AppVersion.kt`、`OpenSourceScreen.kt` 全部 OK。
2. **R85 静态测试**：`python3 tools/test_round315_radio_voyage.py` 通过：
   - 四条悬浮球常量逐字一致，并与 `/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 行 10005–10008 对照通过；
   - Radio Browser 客户端 / 解析 / URL 校验 / 存储上限 / 损坏 JSON 容错 / 非法 URL 跳过断言全过；
   - 悬浮球无 ExoPlayer、拖拽 `consume()`、`clampFloatingBallDrag`、82/230/96dp 边界、展开/收回/打开/关闭、`rememberSaveable` 与动效开关断言全过；
   - 电台页单一 ExoPlayer 与释放、Listener 三回调、`MediaItem.fromUri` / `prepare` / `playWhenReady`、五分段、目录 Effect、空态与错误重试、自定义新增/删除确认、收藏持久化、迷你条收回、悬浮球叠层、`BackHandler` 三层顺序、15/30/60 定时关闭断言全过；
   - 路由 / 工具 125 项 / MainScreen 注册 / 版本 2.6·26 / R85 公告在 R84 前 / OpenSource 分组 / 无系统悬浮窗与媒体投影权限 / 无 RadioService / 无 radio-browser 依赖断言全过；
   - Python 镜像：URL 校验（含 `https://`、空白、`javascript:`、`ftp:` 反例）、JSON 解析（空名回退、负码率归零、非法 URL 过滤、重复流去重、空 stationuuid 回退 URL）、边界（360×800 → 278/570；320×640 → 238/410；200×180 → 118/0）与 5 组夹紧断言全部通过。
3. **R84 回归**：`python3 tools/test_round314_video_floating_window.py` 仍通过。
4. **接口实测**（仅 Python urllib，非 App）：`de1.api.radio-browser.info` 国内热门与 `name=中国` / `name=bbc` 搜索均返回真实条目；不保证所有镜像 / 所有直播流长期可用。
5. **未编译 / 未真机**：未运行任何 Gradle 任务；未生成 APK 或源码包；未使用平台浏览器；未安装真机。

## 五、限制、风险与后续候选

- **仅限电台页面内**：悬浮球随 `RadioScreen` 组合树存在；离开电台路由即退出并释放播放器。不是系统悬浮窗，不支持后台播放 / 通知栏 / 锁屏控制。
- **公开社区接口依赖**：Radio Browser 的镜像可达性、限流、条目质量与排序不受控制；电台流可能下线、地区不可达或编码不支持。失败时只提示错误与重试，不伪造结果；无网络时国内/国际列表不可用，本机收藏 / 最近 / 自定义仍可查看。
- **未加载远程台标 / 未缓存音频**：`faviconUrl` 仅存字段未展示；直播流由 ExoPlayer 直连播放，不录制、不缓存。
- **自定义地址安全边界**：只校验 `http/https` 与非空白，不验证内容类型、不拦截重定向、不防 SSRF；应用既有 `usesCleartextTraffic="true"`。删除自定义电台不会停止正在播放的流，也不会自动移除其收藏。
- **返回键与顶栏返回**：系统返回键按「面板 → 悬浮球 → 退出」逐层处理；顶栏返回箭头直接退出页面并释放播放器。搜索只按 `name` 匹配，不支持标签/国家/语言筛选；无分页（请求最多 40 条，解析上限 60 条）。
- **悬浮球边界估算**：沿用 R82 的 82 / 230 / 96dp 预留，未适配分屏、折叠屏、横竖屏切换的精确安全区；268dp 面板在极窄屏可能超出宽度。定时关闭 `sleepEndAt` 未跨进程保存；音乐与电台各自持有播放器，未额外管理音频焦点。
- **未编译 / 未真机**：`HttpURLConnection` + `org.json`、Compose 本地函数 / 状态回调、`AlertDialog`、`AnimatedVisibility`、`AnimatedContent` 与拖拽手势仅做静态核对；静态检查不能替代增量编译与真机点击 / 拖动 / 播放验收，可能存在导入、Compose 签名或运行期网络 / 播放器问题。`music_daily_plugin_off` 与完整 MusicFree 插件体系未实现。

后续候选（待用户拍板）：① 获得授权后对 R80–R85 做增量编译与真机验收（含电台流播放、悬浮球拖动、定时关闭）；② 若需完整 Voyage 电台（频道/地区/类型筛选、睡眠定时、均衡器、通知栏/后台播放），需评估前台服务、音频焦点与新依赖；③ MusicFree 插件系统涉及 JS 运行时与插件来源安全，需单独立项；④ 可给其他媒体工具复用页面内悬浮球模式，但当前未扩展到音乐 / 视频之外。