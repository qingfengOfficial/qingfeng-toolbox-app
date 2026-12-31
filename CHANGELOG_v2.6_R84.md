# 清风工具箱 v2.6 · R84 变更记录（Voyage 1.1.5 视频小窗）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R83，按官方最新 **Voyage 1.1.5** 新增的 `floating_window_*` 五条字符串，在清风影厅的播放页实现页面内可拖动「视频小窗」，复用影厅已有 ExoPlayer 与浏览页，不申请系统悬浮窗 / 额外画中画权限。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assemble / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。
>
> 口径说明：本轮的小窗是**清风影厅页面内小窗**（随 `VideoCenterScreen` 生命周期存在，离开影厅即停止并释放），不是 Android 系统级悬浮窗，也不是全局跨页面播放；它与在线影厅已有的系统画中画（`OnlineCinemaPlayerScreen` 的 `enterPictureInPictureMode`）是两个独立能力。

## 一、背景与依据

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 行 3776–3780 新增五条中文串（1.1.4 无 `floating_window_*`）：
  - 行 3776：`floating_window_enlarge` = 「放大小窗」（英文 `Enlarge mini player`）
  - 行 3777：`floating_window_hide_controls` = 「隐藏控制」（英文 `Hide controls`）
  - 行 3778：`floating_window_restore` = 「恢复默认大小」（英文 `Restore default size`）
  - 行 3779：`floating_window_show_controls` = 「显示控制」（英文 `Show controls`）
  - 行 3780：`floating_window_video` = 「视频小窗」（英文 `Video mini player`）
- 事实：Voyage 1.1.5 解包目录仅有 `classes*.dex` 与资源，没有可直接对照的 smali / 布局；五条文案表达的是应用内视频迷你播放器的小窗放大、恢复默认大小与控件显隐。
- 事实：清风既有 `OnlineCinemaPlayerScreen.kt` 仅支持系统画中画（`supportsPictureInPicture="true"`、`FEATURE_PICTURE_IN_PICTURE` 检测与 `enterPictureInPictureMode`），没有 `SYSTEM_ALERT_WINDOW`；`VideoCenterScreen.kt` 持有 `ExoPlayer`（约 425 行创建 / `DisposableEffect` 释放）并同时承载播放页 `VideoPlayerPage` 与浏览页 `Scaffold`，是落地页面内小窗的最小改动点。
- 本轮未处理：1.1.5 的 `radio_floating_ball_*`（项目无电台模块）、`music_daily_plugin_off`（项目无插件管理 UI）；不扩展为全局悬浮窗或跨路由小窗，不申请新权限。

## 二、实现内容

### 1. 新增 `media/VideoFloatingWindow.kt`（324 行）

| 能力 | 实现 |
|---|---|
| 文案常量 | `VIDEO_FLOATING_WINDOW_TITLE = "视频小窗"`、`ENLARGE = "放大小窗"`、`RESTORE = "恢复默认大小"`、`HIDE_CONTROLS = "隐藏控制"`、`SHOW_CONTROLS = "显示控制"`，逐字对应 1.1.5 行 3776–3780 |
| 尺寸 | 默认宽 `184dp`，放大宽 `288dp`；屏幕过窄时按 `screenWidthDp - 24dp` 收紧；高度 = 标题栏 `30dp` + 16:9 画面 +（控件可见时）`38dp` 控制行 |
| 拖动边界 | 纯函数 `videoFloatingWindowBounds(screenWidthDp, screenHeightDp, windowWidthDp, windowHeightDp)` 返回 `(maxLeftDp, maxUpDp)`：`maxLeft = max(0, screenW - windowW - 24)`，`maxUp = max(0, screenH - windowH - 140)`（底部固定避让影厅胶囊底栏 92dp，向上额外预留约 48dp 给系统栏） |
| 夹紧 | 纯函数 `clampVideoFloatingWindowOffset(currentX, currentY, deltaX, deltaY, maxLeft, maxUp)` 把偏移夹在 `[-maxLeft, 0] × [-maxUp, 0]`；`LaunchedEffect(maxLeftDp, maxUpDp)` 在放大 / 恢复 / 控件显隐导致尺寸变化后重新夹紧已有偏移 |
| 播放器复用 | 接收 `player: ExoPlayer`，不创建新播放器；`AndroidView` 内 `PlayerView(viewContext)` 绑定同一播放器，`useController = false`、`resizeMode = RESIZE_MODE_FIT`、`setShowBuffering(SHOW_BUFFERING_WHEN_PLAYING)`、`keepScreenOn = true` |
| 画面点击 | 视频区域覆盖透明点击层：控件显示时点击画面隐藏控制；隐藏时画面左下角显示「显示控制」胶囊，点击恢复控制；点击画面也可从隐藏切回显示 |
| 控制面板 | 控件可见时横向可滚动一行：播放 / 暂停（直接操作同一 `player`）、放大 / 恢复默认大小、隐藏控制、返回播放页（`onRestoreFull`）；`Player.Listener.onIsPlayingChanged` 同步播放图标 |
| 标题栏 | 左侧小窗图标 + 「视频小窗」，右侧关闭按钮（`onClose`）；标题栏 `pointerInput + detectDragGestures` 拖动，`change.consume()` 防止穿透滚动；语义描述含 `视频小窗 · 当前标题` 与「拖动视频小窗」 |
| 配色与形状 | 固定深色 `0xFF0D1017`、16dp 圆角、12dp 阴影、1dp 半透明描边，不依赖影厅明暗主题，保证浮在任意浏览内容上仍清晰 |

### 2. 修改 `media/VideoCenterScreen.kt`（5124 行）

- 状态：新增 `var videoFloatingWindow by rememberSaveable { mutableStateOf(false) }`（约 383 行）；`play()` 重置 `videoFloatingWindow = false`（约 535 行），保证从列表 / 搜索 / 详情点新视频时回到全屏播放页。
- 播放页条件：`if (currentEntry != null && !videoFloatingWindow)`（约 1404 行）——小窗模式隐藏 `VideoPlayerPage`，让下方浏览 `Scaffold` 显示；`currentEntry` 保留，因此 `LaunchedEffect(currentEntry?.url, currentEntry?.sourceId)` 不会重载媒体，父级每 5 秒进度轮询与 `saveCurrentProgress` 也继续有效。
- 进入入口：
  - 普通播放页传输控制行在「下一条」后新增 48dp `IconButton`（`PictureInPictureAlt`，`contentDescription = 视频小窗`，约 4013 行）；
  - 全屏底部控制行在「选集」后新增 27dp `IconButton`（同上，点击后 `onEnterFloatingWindow(); revealFullscreenControls()`，约 3835 行）；
  - `VideoPlayerPage` 参数新增 `onEnterFloatingWindow: () -> Unit = {}`（约 3183 行）；
  - `VideoCenterScreen` 回调 `onEnterFloatingWindow = { if (isFullscreen) isFullscreen = false; videoFloatingWindow = true }`（约 1425 行），从全屏进入小窗时同时退出全屏沉浸态。
- 浏览页叠加：原 `MaterialTheme { Scaffold(...) { ... } }` 外包 `Box(Modifier.fillMaxSize())`（约 1529 行）；在 `Scaffold` 之后叠加：
  - 仅当 `videoFloatingWindow && currentEntry != null` 时渲染 `VideoFloatingWindow(entry = floatingEntry, player = player, onRestoreFull = { videoFloatingWindow = false }, onClose = { saveCurrentProgress { player.pause(); currentEntry = null; isFullscreen = false; videoFloatingWindow = false } }, modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 12.dp, bottom = 92.dp))`（约 2445–2463 行）；
  - `onRestoreFull` 只切回播放页，不改变 `currentEntry`，不重载 / 不重新 prepare；
  - `onClose` 先保存进度再暂停并清空 `currentEntry`，返回 browse 并释放小窗（播放器仍归 `VideoCenterScreen` 所有，离开影厅时由原 `DisposableEffect` 释放）。
- 返回键：`BackHandler(enabled = currentEntry != null || isFullscreen)` 改为 `when`（约 1281 行）：`isFullscreen -> isFullscreen = false`；`videoFloatingWindow -> videoFloatingWindow = false`（小窗回到普通播放页）；否则保存进度、暂停、清空 `currentEntry` 并复位两个状态。播放页内 `onBack` 同步复位 `videoFloatingWindow = false`（约 1423 行）。
- 未改动：`AndroidManifest.xml` 无新增权限 / Service、`MainScreen` 路由、`OnlineCinemaPlayerScreen` 系统画中画与短剧页 `VideoShortDramaScreen` 播放器逻辑；工具中心仍 124 项。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/VideoFloatingWindow.kt` | 新增（324 行）：影厅页面内视频小窗、拖拽边界纯函数、PlayerView 复用、放大 / 恢复、控件显隐与播放控制 |
| `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt` | 修改：小窗状态、播放页 / 浏览页切换、两处入口、Box 叠层、返回键与关闭保存 |
| `tools/test_round314_video_floating_window.py` | 新增（148 行）：R84 静态契约 + 边界 / 夹紧纯函数 Python 镜像测试 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增 R84 公告并置顶（版本仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R84 Voyage 1.1.5 视频小窗字符串参考分组 |
| `README.md` | 当前版本标题改 R84，新增 R84 增强说明与变更索引 |
| `CHANGELOG_v2.6_R84.md`、`reports/ROUND314_R84_VOYAGE_VIDEO_FLOATING_WINDOW_20261224.md` | 本轮变更记录与报告 |

未新增 Gradle 依赖、资产、权限或工具（工具中心仍 124 项）；未打包 Voyage 代码 / 资源，`THIRD_PARTY_NOTICES.md` 无需变更。

## 四、验证结果（静态 / 逻辑镜像，未编译）

- 括号 / 词法配平：对 `VideoCenterScreen.kt`、`VideoFloatingWindow.kt`、`AppVersion.kt`、`OpenSourceScreen.kt` 去除字符串 / 字符 / 注释（支持 `"""`、`//`、`/* */`）后检查 `()[]{}`，全部 OK。
- `python3 tools/test_round314_video_floating_window.py` 全部通过，覆盖：
  - 五条中文文案与 Kotlin 常量逐字一致；
  - 组件复用传入 `ExoPlayer`（无 `ExoPlayer.Builder`）、`PlayerView` 关闭自带控制器、16:9 适配、缓冲提示、`onIsPlayingChanged` 监听与移除、拖拽 `consume()`、放大 / 恢复 / 隐藏 / 显示控制、返回 / 关闭回调；
  - `VideoCenterScreen` 状态、播放页条件、进入 / 关闭回调、浏览 `Box` 叠层位置、底栏避让、全屏与普通两处按钮、`play()` / 返回键复位；
  - 无 `SYSTEM_ALERT_WINDOW` / `FOREGROUND_SERVICE_MEDIA_PROJECTION` 权限；既有系统画中画声明不变；`versionName 2.6` / `versionCode 26` 未变；R84 公告在 R83 前；
  - Python 镜像纯函数：`screen 360×800` 默认宽最大左移 152dp、最大上移 488.5dp；放大宽最大左移 48dp、最大上移 430dp；`320×640` 默认宽 112 / 328.5；高度不足时 `maxUp = 0`；窄屏 `maxLeft = 0`；隐藏控制高度 133.5dp；四组越界拖拽夹紧断言全部通过。
- 未运行 Gradle 编译 / 打包，未新增依赖、未新增工具（工具中心仍 124 项）；未使用平台浏览器。

## 五、已知限制与风险

- **仅限清风影厅页面内**：小窗随 `VideoCenterScreen` 组合树存在；离开影厅路由（例如按 Home、跳转其他功能页面、切到在线影厅播放页路由）会退出小窗并释放播放器；不会悬浮在系统桌面 / 其他 App 上，也不支持跨页面后台音频续播。
- **不是系统画中画**：未使用或修改 `OnlineCinemaPlayerScreen` 的系统画中画；未给短剧竖屏页 `VideoShortDramaScreen`（独立 ExoPlayer）加小窗，因此短剧竖屏页没有此按钮。
- **PlayerView 宿主切换**：进入 / 退出小窗会销毁并重建 `PlayerView`（同一 ExoPlayer 实例保留），可能出现短暂画面黑闪 / 重新附着 Surface；未真机验证音频焦点、字幕样式（小窗使用 PlayerView 默认样式，不继承播放页字幕字号 / 背景偏好）或外挂字幕的完整呈现。
- **布局与手势**：标题栏拖动边界按 `LocalConfiguration.screenWidthDp/screenHeightDp` 与预留值 24 / 92 / 140dp 估算，未适配分屏 / 折叠屏 / 横竖屏切换后的精确安全区；普通模式控制行新增第六个 48dp 按钮，在极窄屏（< 340dp 可用宽度）可能挤压；小窗控制行使用 `horizontalScroll` 防止放大态溢出。
- **状态保存**：`videoFloatingWindow` 使用 `rememberSaveable`，进程重建后若恢复为 `true` 且 `currentEntry` 未被保存（`currentEntry` 是普通 `remember`，见源码）则小窗不显示；这不会崩溃，但不会自动恢复小窗现场。
- **未编译 / 未真机**：`PlayerView` 在 Compose `AndroidView` 复绑同一 ExoPlayer、`Surface(onClick = ...)`、`detectDragGestures`、`offset { }`、语义描述与 `Player.Listener` 均仅做静态核对；静态检查不能替代增量编译与真机点击 / 拖动 / 全屏切换验收，可能存在导入、Compose 签名或运行期 Surface 切换问题。