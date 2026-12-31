# 清风工具箱 v2.6 · R85 变更记录（Voyage 1.1.5 电台 + 电台悬浮球）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R84，按官方最新 **Voyage 1.1.5** 新增的 `radio_floating_ball_collapse` / `radio_floating_ball_expand` 与既有 `radio_floating_ball_open` / `radio_floating_ball_close`，新增清风自有电台模块「在线电台」并落地页面内电台悬浮球；目录使用公开 Radio Browser API，不接 Voyage 在线接口，不复制 APK 内代码或资源。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。
>
> 口径说明：本轮的悬浮球是**电台页面内悬浮球**（随 `RadioScreen` 生命周期存在，离开电台页即停止并释放播放器），不是 Android 系统级悬浮窗，也不提供后台音频播放 / 通知栏控制。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 电台悬浮球四条中文串为：
  - 行 10005：`radio_floating_ball_close` = 「关闭悬浮球」（1.1.4 已有）
  - 行 10006：`radio_floating_ball_collapse` = 「收回悬浮球」（1.1.5 新增）
  - 行 10007：`radio_floating_ball_expand` = 「展开播放控制」（1.1.5 新增）
  - 行 10008：`radio_floating_ball_open` = 「打开播放器」（1.1.4 已有）
- 事实：1.1.5 对 1.1.4 的中文字符串全量 diff 新增 17 条；截至 R84 已处理 16 条（R81 歌词 4、R82 音乐悬浮球 2、R83 短剧预约 3 + 修改 1、R84 视频小窗 5），本次处理剩余与电台相关的 `radio_floating_ball_collapse` / `radio_floating_ball_expand`。另一条 `music_daily_plugin_off`（已停用的插件）需要完整插件体系，本轮不做。
- 事实：R84 时清风仓库没有电台页面或电台播放器（仅有零散英文 `radio` 命中歌词清洗 / 通知等）；R82 已建立音乐模块内 58dp 圆形悬浮球 + 268dp 紧凑面板与 `clampFloatingBallDrag` 夹紧实现，可作为电台悬浮球的结构参考。
- 事实：公开 Radio Browser API 经本机 Python urllib 实测可达（非 Voyage 接口）：
  - 国内热门：`https://de1.api.radio-browser.info/json/stations/search?limit=3&countrycode=CN&hidebroken=true&order=clickcount&reverse=true` 返回 CCTV-13 新闻、CNR-1 中国之声、CNR-3 音乐之声等；
  - 名称搜索：`name=中国` 返回 CNR-1 中国之声、中国之声等，`name=bbc` 返回 BBC World Service 等；
  - 字段含 `stationuuid / name / url_resolved / url / favicon / country / countrycode / language / tags / codec / bitrate / clickcount / homepage`。
- 【决策】R85 以最小可用电台模块落地 1.1.5 剩余电台悬浮球交互：新增 1 个工具「在线电台」（124 → 125），目录读取公开 Radio Browser 镜像，收藏 / 最近 / 自定义直播流仅存本机；页面内新建单一 ExoPlayer，迷你条与悬浮球共用它。不申请系统悬浮窗或新权限、不新增 Gradle 依赖、不新增资产或 Service。

## 二、实现内容

### 1. 新增 `media/RadioStations.kt`（244 行）

| 能力 | 实现 |
|---|---|
| 数据模型 | `RadioStation(id, name, streamUrl, faviconUrl, country, language, tags, codec, bitrate, homepage, isCustom)`；`metaLine`（国家/语言/标签）与 `qualityLine`（编码/码率）供卡片展示 |
| URL 校验 | `isValidRadioStreamUrl`：trim 后拒绝空串、任意空白与 `javascript:`/`ftp:` 等非流地址，只接受 `http://` / `https://` 且长度 > 8；`normalizeRadioStreamUrl` 仅做 trim |
| 目录客户端 | `RadioCatalog.search(scope, query, limit = 40)` 请求 `/json/stations/search?hidebroken=true&order=clickcount&reverse=true&limit=...`；`DOMESTIC` 追加 `countrycode=CN`，非空关键词用 `URLEncoder.encode(keyword, "UTF-8")` 追加 `name=`；`limit` 限制 1..60 |
| 镜像回退 | `apiHosts` 依次尝试 `de1.api.radio-browser.info` / `nl1.api.radio-browser.info` / `at1.api.radio-browser.info`；`HttpURLConnection` connectTimeout 8s、readTimeout 12s，非 2xx 抛错后切换下一个镜像，全部失败抛出最后异常；`finally` 断开连接；协程取消异常原样抛出 |
| 响应解析 | `parseStations` 取 `url_resolved`，为空回退 `url`；再次 URL 校验；`stationuuid` 为空回退流地址；名称空回退「未命名电台」；非对象条目跳过；按 `streamUrl` 去重并最多保留 60 条 |
| 本机存储 | `RadioStationStore` 使用 SharedPreferences `qf_radio_stations_v1` 分键保存 `favorites` / `recents` / `custom`（JSON 数组），上限 100 / 30 / 50；收藏按 `id` 或 `streamUrl` 去重切换；最近收听按同条件去重后置顶；自定义电台保存前校验名称与 URL；`deleteCustom` 只移除自定义列表；解码 `runCatching` 容错并跳过非法 URL |

### 2. 新增 `media/RadioFloatingBall.kt`（295 行）

- 常量（逐字对应 1.1.5 行 10005–10008）：
  - `RADIO_FLOATING_BALL_CLOSE = "关闭悬浮球"`
  - `RADIO_FLOATING_BALL_COLLAPSE = "收回悬浮球"`
  - `RADIO_FLOATING_BALL_EXPAND = "展开播放控制"`
  - `RADIO_FLOATING_BALL_OPEN = "打开播放器"`
- 组件签名：`RadioFloatingBall(station, isPlaying, isBuffering, expanded, onExpandedChange, onToggle, onOpen, onClose, modifier)`，不持有 / 不创建播放器，仅消费来自 `RadioScreen` 的同一 ExoPlayer 状态。
- 收起态：58dp 圆形球，`semantics contentDescription = 展开播放控制`，点击展开；`pointerInput(maxLeft, maxUp, maxDown)` + `detectDragGestures` 拖动并 `change.consume()` 防穿透，复用 R82 `clampFloatingBallDrag`（`MusicFloatingBall.kt` 中 `internal` 函数，同包可见）；边界 `maxLeft = max(0, screenWidthDp - 82dp)`、`maxUp = max(0, screenHeightDp - 230dp)`、`maxDown = 96dp`；右下角角标显示播放/暂停或缓冲进度。
- 展开态：268dp 圆角面板（22dp 圆角、10dp 阴影、描边），左侧电台图标 + 电台名 + 状态（正在缓冲 / 正在播放 / 已暂停）；右上 `KeyboardArrowDown`（`contentDescription = 收回悬浮球`）折叠回圆形球；下行播放/暂停（`onToggle`）、`KeyboardArrowUp`（`contentDescription = 打开播放器`，`onOpen`）、`Close`（`contentDescription = 关闭悬浮球`，`onClose`）。
- 拖动偏移 `dragX/dragY` 用 `rememberSaveable` 保存；展开态锚定在 BottomEnd，折叠后保留之前拖动位置；动效遵循 `LocalMotionEnabled` / `LocalMotionScale`，关闭动效时零时长切换。

### 3. 新增 `media/RadioScreen.kt`（983 行）

- 页面状态：`RadioTab` 五个分段（国内 / 国际 / 收藏 / 最近 / 自定义）；`rememberSaveable` 保存 tab、关键词、已提交关键词、定时关闭分钟、悬浮球显隐与展开状态；`favorites / recents / customStations` 从 `RadioStationStore` 读取并在收藏、播放、保存、删除后同步刷新。
- 播放器：`val player = remember(context) { ExoPlayer.Builder(context).build() }`，页面内仅此一个；`DisposableEffect(player)` 注册 `Player.Listener`（`onIsPlayingChanged` / `onPlaybackStateChanged` / `onPlayerError`）并在 `onDispose` 移除监听、`player.release()`。
- 播放控制：`playStation` 对新电台 `setMediaItem(MediaItem.fromUri(...))` + `prepare()` + `playWhenReady = true`，并写入最近收听；同一电台再点走 `togglePlayback` 暂停/继续；`playbackError != null` 或 `STATE_IDLE` 时重新 prepare 重试；`closePlayer` 停止播放并清空当前电台、错误、定时关闭与悬浮球状态。
- 目录加载：`LaunchedEffect(tab, submittedQuery, refreshToken)` 仅在「国内 / 国际」调 `RadioCatalog.search`；`loading / error / remoteStations` 驱动首屏加载、空结果、失败重试与带旧数据的行内错误卡；列表支持手动刷新按钮与「重试」按钮；本地 tab 不访问网络。
- 界面：
  - 顶栏 `QfTopAppBarBack(title = "电台", subtitle = "公开电台目录 · 直播流 · 本机收藏与自定义")`，右上「添加自定义电台」；
  - 国内 / 国际 tab 显示搜索框（`OutlinedTextField`）+「搜索」按钮，搜索提交后可一键切回国内列表；
  - 分段胶囊使用 `QfFilterChip`；`LazyColumn` 列出电台卡（`NativeSurfaceCard`，点击播放，收藏星标，自定义电台带删除按钮）；当前电台高亮并显示「正在缓冲… / 正在播放 / 已暂停」；
  - 空态按 tab 区分「还没有收藏的电台」「还没有收听记录」「还没有自定义电台，点击右上角 + 添加」；错误态显示具体错误与重试；
  - 自定义电台弹窗：名称必填、直播流必须通过 `isValidRadioStreamUrl`，标签可选，保存后写入本机并跳到「自定义」；删除走二次确认弹窗；
  - 底部迷你播放条 `RadioMiniPlayer`：电台名、状态 / 错误行、定时关闭按钮（0 → 15 → 30 → 60 → 0 分钟循环，显示剩余分钟，到点 `player.pause()`）、播放/暂停、`KeyboardArrowDown`（`contentDescription = 收回悬浮球`）与关闭电台；
  - 悬浮球叠层：`AnimatedVisibility` 在 BottomEnd 渲染 `RadioFloatingBall`（`station = miniStation`、`expanded = radioFloatingExpanded`）；`onOpen` 只恢复迷你播放条，不中断播放；`onClose` 走 `closePlayer()`；
  - 返回键 `BackHandler` 顺序：悬浮球展开 → 先收回面板；悬浮球收起 → 先恢复迷你条；否则 `navController.popBackStack()` 退出电台页并释放播放器。
- 权限 / 依赖：仅使用既有 `INTERNET` 权限与既有 media3 ExoPlayer（含 HLS / DASH 模块），未新增 Gradle 依赖、Manifest 权限、Service、资产；未申请 `SYSTEM_ALERT_WINDOW`。

### 4. 接线与公告

- `ui/QfRoutes.kt`：新增 `const val TOOL_RADIO = "tool_radio"`。
- `ui/screens/ToolsScreen.kt`：`toolItems` 在「白噪音」后新增「在线电台」，分类「媒体」，徽标「Voyage」，离线标记 `false`，能力标签「Radio Browser / 直播流 / 收藏·最近 / 自定义 / 悬浮球」；工具清单从 124 增至 125（`ToolItem` 调用计数 125）。
- `ui/MainScreen.kt`：导入 `RadioScreen`，注册 `composable(QfRoutes.TOOL_RADIO) { RadioScreen(navController) }`；`tool_radio` 以 `tool_` 前缀自动命中全屏特性路由，不显示底部导航胶囊。
- `core/AppVersion.kt`：新增 R85 公告并置顶（id `v2_6_radio_voyage_r85_2026_12_24`），版本仍 2.6 / 26。
- `ui/screens/OpenSourceScreen.kt`：置顶 R85 分组，列出 Radio Browser 公开社区接口与 Voyage 1.1.5 电台悬浮球字符串参考。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/RadioStations.kt` | 新增（244 行）：电台模型、URL 校验、Radio Browser 客户端、SharedPreferences 本机存储 |
| `app/src/main/java/com/toolbox/allinone/media/RadioFloatingBall.kt` | 新增（295 行）：电台页面内悬浮球、拖拽夹紧、展开控制面板、四条文案常量 |
| `app/src/main/java/com/toolbox/allinone/media/RadioScreen.kt` | 新增（983 行）：电台五分段页、搜索、播放/暂停、定时关闭、自定义电台、迷你条与悬浮球接线 |
| `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt` | 新增 `TOOL_RADIO = "tool_radio"` |
| `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt` | 新增「在线电台」工具条目（124 → 125） |
| `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt` | 导入并注册 `TOOL_RADIO -> RadioScreen` |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增并置顶 R85 公告 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R85 电台 / 悬浮球参考分组 |
| `README.md` | 标题改 R85，新增 R85 增强说明与变更索引 |
| `tools/test_round315_radio_voyage.py` | 新增（313 行）：R85 静态契约 + 纯函数 / JSON 解析镜像测试 |
| `CHANGELOG_v2.6_R85.md`、`reports/ROUND315_R85_VOYAGE_RADIO_FLOATING_BALL_20261224.md` | 本轮变更记录与报告 |

未新增 Gradle 依赖、资产、权限或 Service；未新增工具以外的页面；`AndroidManifest.xml` 无需修改；未打包 Voyage 代码或资源，`THIRD_PARTY_NOTICES.md` 无需变更（仅引用公开 Radio Browser 接口，不打包上游代码）。

## 四、验证结果（静态 / 逻辑镜像 / 接口可达性，未编译）

- `python3 tools/test_round315_radio_voyage.py` 全部通过，覆盖：
  - 四条电台悬浮球文案与 Kotlin 常量逐字一致，且与 `/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 行 10005–10008 对照一致；
  - Radio Browser 客户端：公开镜像、`/json/stations/search`、`countrycode=CN`、URL 编码名称搜索、镜像循环回退、`url_resolved` 回退 `url`、元数据映射、URL 校验、按流去重与 60 条上限；
  - 本机存储：收藏 / 最近 / 自定义分键与 100 / 30 / 50 上限、自定义保存校验、损坏 JSON 容错与非法 URL 跳过；
  - 悬浮球：无 ExoPlayer、四条语义 / 点击描述、`detectDragGestures` + `change.consume()` + `clampFloatingBallDrag`、82 / 230 / 96dp 边界、展开/收回/打开/关闭、`rememberSaveable` 与动效开关；
  - 电台页：单一 `ExoPlayer.Builder(context).build()` + `player.release()`、Player.Listener 三个回调、播放/重试/关闭、五分段、`LaunchedEffect(tab, submittedQuery, refreshToken)`、空态与错误重试、自定义新增/删除确认、收藏持久化、迷你条收回悬浮球、悬浮球叠层、`BackHandler` 三层顺序、15/30/60 定时关闭；
  - 接线与版本：`TOOL_RADIO` 路由、工具条目可见且工具清单 125 项、MainScreen 注册与 `tool_` 全屏前缀、版本 2.6 / 26、R85 公告在 R84 前、OpenSource R85 分组在 R84 前、无 `SYSTEM_ALERT_WINDOW` / 无 `FOREGROUND_SERVICE_MEDIA_PROJECTION` / 无 RadioService / 无 radio-browser 依赖；
  - Python 镜像：URL 校验（http/https 合法，javascript/ftp/空串/含空白/`https://` 非法）；JSON 解析（空名回退、负码率归零、非法 URL 过滤、重复流去重、空 stationuuid 回退 URL）；悬浮球边界（360×800 → 278/570；320×640 → 238/410；200×180 → 118/0）与 5 组拖拽夹紧断言。
- 词法括号配平：`RadioStations.kt`、`RadioFloatingBall.kt`、`RadioScreen.kt`、`QfRoutes.kt`、`ToolsScreen.kt`、`MainScreen.kt`、`AppVersion.kt`、`OpenSourceScreen.kt` 去除字符串 / 字符 / 注释后 `()[]{}` 全部配平。
- 回归：`python3 tools/test_round314_video_floating_window.py` 仍通过（R84 公告仍在 R83 前，未被 R85 置顶破坏）。
- 接口可达性（2026-12-24 本机 Python urllib 实测）：`de1.api.radio-browser.info` 国内热门与 `name=中国` / `name=bbc` 搜索均返回真实条目；未在 App 内运行（未编译）。
- 未运行 Gradle 编译 / 打包，未新增依赖、未新增权限；未使用平台浏览器。

## 五、已知限制与风险

- **仅限电台页面内**：悬浮球随 `RadioScreen` 组合树存在；离开电台路由（返回主界面、切到其他工具或桌面）会退出悬浮球并释放播放器；没有前台服务 / 通知栏控制 / 锁屏播放 / 后台续播。
- **在线目录依赖公开社区接口**：Radio Browser 为第三方公开社区接口，国内镜像可达性、限流、条目排序与可用率不受本应用控制；失败时显示错误与重试，不伪造电台。部分电台流可能下线、地区不可达或编码不支持，播放失败时提示「播放失败：流地址不可达或已下线」，需手动重试或换台。未内置目录；无网络时无法浏览国内/国际列表（本机收藏、最近与自定义仍可查看）。
- **未抓取 / 缓存电台图标与音频**：`faviconUrl` 仅存字段，未用 Coil 加载远程台标（避免额外网络与隐私暴露）；卡片统一用 `Radio` 图标。直播流直接由 ExoPlayer 播放，不录制、不缓存音频。
- **自定义电台安全边界**：仅校验 `http://` / `https://` 与非空白，不验证内容确为音频、不解析重定向、不防 SSRF（应用已有 `usesCleartextTraffic="true"`）；用户输入的地址由用户自行确认，风险自负。删除自定义电台不会自动取消其收藏或停止当前正在播放的流。
- **返回键与顶栏返回差异**：系统返回键按「悬浮球面板 → 悬浮球 → 退出页面」逐层处理；顶栏返回箭头直接退出页面并释放播放器（不会先恢复迷你条）。文本搜索按名称字段匹配，不支持按标签 / 国家 / 语言组合筛选；无分页加载（每次最多 40 条，解析上限 60 条）。
- **悬浮球边界估算**：复用 R82 的 `screenWidthDp - 82dp`、`screenHeightDp - 230dp` 与向下 96dp 余量，未适配分屏、折叠屏、横竖屏切换或手势导航精确安全区；展开面板宽度 268dp，在极窄屏（< 300dp）可能超出可用宽度。
- **定时关闭状态不跨进程保存**：`sleepMinutes` 用 `rememberSaveable`，但 `sleepEndAt` / 剩余分钟为普通 `remember`；进程重建后不会恢复已设定的定时关闭。音乐模块与电台模块的播放器、迷你条、悬浮球互不共享；同时播放需注意音频焦点（未额外申请音频焦点管理）。
- **未编译 / 未真机**：`RadioCatalog` 的 `HttpURLConnection` 与 `org.json` 解析、`RadioScreen` 的 Compose 本地函数 / 状态回调、`AlertDialog`、`AnimatedVisibility`、`RadioFloatingBall` 的 `AnimatedContent` 与拖拽手势均仅做静态核对；静态检查不能替代增量编译与真机点击 / 滚屏 / 播放 / 拖拽验收，可能存在导入、Compose 签名或运行期网络 / 播放器问题。`music_daily_plugin_off` 与完整插件系统仍未实现。