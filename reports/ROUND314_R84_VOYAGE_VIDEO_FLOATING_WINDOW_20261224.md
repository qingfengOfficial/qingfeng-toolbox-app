# ROUND314 · R84 Voyage 1.1.5 视频小窗移植报告

日期：2026-12-24
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**，未安装真机，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源。

## 一、目标与依据

R83 已交付 1.1.5 短剧预约 / 上线提醒；用户要求继续开发。R84 从 1.1.5 剩余新增串中选取 `floating_window_*` 一组五条：

| 1.1.5 字符串 key | 中文字符串（实读） | 行号 | 英文（实读） | 清风现状 | R84 处理 |
|---|---|---|---|---|---|
| `floating_window_enlarge` | 放大小窗 | 3776 | Enlarge mini player | 影厅播放页没有页面内小窗 | 小窗控制行「放大小窗」按钮（放大到 288dp） |
| `floating_window_hide_controls` | 隐藏控制 | 3777 | Hide controls | 无 | 控制行「隐藏控制」按钮；隐藏后画面左下角显示「显示控制」 |
| `floating_window_restore` | 恢复默认大小 | 3778 | Restore default size | 无 | 放大态下切换为「恢复默认大小」（回到 184dp） |
| `floating_window_show_controls` | 显示控制 | 3779 | Show controls | 无 | 隐藏控制后画面左下角胶囊与点击画面恢复控制 |
| `floating_window_video` | 视频小窗 | 3780 | Video mini player | 只有 `OnlineCinemaPlayerScreen` 系统画中画 | 小窗标题栏、入口按钮语义与公告名称 |

- 事实：`grep floating_window_` 在 `/home/user/voyage-1.1.4-apktool/res/values-b+zh+Hans/strings.xml` 无结果；1.1.5 解包目录只有 `classes*.dex`，没有可直接对照的 smali / 布局文件。
- 【推测】从文案「放大小窗 / 恢复默认大小 / 隐藏控制 / 显示控制 / 视频小窗」判断，Voyage 的 `floating_window_*` 是应用内视频迷你播放器；不是 Android 系统画中画的系统控件（系统 PiP 没有这些自定义按钮）。
- 【决策】清风采用**清风影厅页面内小窗**：`VideoCenterScreen` 已持有单一 `ExoPlayer` 并同时承载播放页与浏览页，最自然的做法是隐藏播放页、保留 `currentEntry` 与浏览 `Scaffold`，在页面根部叠加一个绑定同一 `player` 的 `VideoFloatingWindow`。相比把播放器提升到 `MainScreen` / 单例或新建 Service 悬浮窗，改动局部、无新权限 / 依赖、不碰在线影厅系统画中画；代价是仅限影厅页面内，离开影厅即释放。
- 【明确非目标】不做系统级悬浮窗（不申请 `SYSTEM_ALERT_WINDOW`）、不做跨路由 / 后台播放、不给短剧竖屏页独立播放器加小窗、不做全局调整大小持久化、不改版本号、不运行 Gradle。

## 二、实现的架构与交互

### 1. `media/VideoFloatingWindow.kt`（新增，324 行）

- 常量（逐字对应 1.1.5 行 3776–3780）：
  - `VIDEO_FLOATING_WINDOW_ENLARGE = "放大小窗"`
  - `VIDEO_FLOATING_WINDOW_HIDE_CONTROLS = "隐藏控制"`
  - `VIDEO_FLOATING_WINDOW_RESTORE = "恢复默认大小"`
  - `VIDEO_FLOATING_WINDOW_SHOW_CONTROLS = "显示控制"`
  - `VIDEO_FLOATING_WINDOW_TITLE = "视频小窗"`
- 尺寸常量：默认宽 `184f dp`、放大宽 `288f dp`；标题栏 `30dp`、控制行 `38dp`、视频区 `aspectRatio(16f / 9f)`；实际宽度取 `min(目标宽, screenWidthDp - 24)`，下限 120dp。
- 纯函数：
  - `videoFloatingWindowBounds(screenWidthDp, screenHeightDp, windowWidthDp, windowHeightDp): Pair<Float, Float>` → `maxLeft = (screenW - windowW - 24).coerceAtLeast(0)`，`maxUp = (screenH - windowH - 140).coerceAtLeast(0)`；底部固定避让影厅胶囊底栏 92dp，向上额外预留约 48dp 给系统栏。
  - `clampVideoFloatingWindowOffset(currentX, currentY, deltaX, deltaY, maxLeft, maxUp): Pair<Float, Float>` → `x ∈ [-maxLeft, 0]`、`y ∈ [-maxUp, 0]`；以右下为锚点，只允许向左 / 向上拖动。
- 状态：
  - `enlarged`、`controlsVisible`、`dragX`、`dragY` 均为 `rememberSaveable(entry.url)`（切换视频重置位置 / 尺寸偏好）；`isPlaying` 用 `remember(entry.url)`。
  - `LaunchedEffect(maxLeftDp, maxUpDp)` 在放大 / 恢复 / 控件显隐造成高度变化后，用 `clampVideoFloatingWindowOffset(..., 0, 0, ...)` 重新夹紧已有偏移。
  - `DisposableEffect(player, entry.url)` 注册 `Player.Listener.onIsPlayingChanged`，销毁时 `removeListener`。
- UI：
  - 外层 `Surface`：固定深色 `0xFF0D1017`、16dp 圆角、12dp 阴影、1dp 白色 18% 描边；`width(widthDp.dp)` + `offset { IntOffset(dragX.dp.roundToPx(), dragY.dp.roundToPx()) }`；语义 `contentDescription = "视频小窗 · ${entry.title}"`。
  - 标题栏 `Row(height 30dp)`：`PictureInPictureAlt` 图标 + 「视频小窗」+ 关闭 `IconButton(26dp)`；标题栏 `pointerInput(maxLeftDp, maxUpDp) { detectDragGestures { change, dragAmount -> change.consume(); ... } }` 拖动并实时夹紧；语义「拖动视频小窗」。
  - 视频区 `Box(16:9, 黑底)`：`AndroidView` 创建 `PlayerView(viewContext)`，`this.player = player`、`useController = false`、`resizeMode = RESIZE_MODE_FIT`、`keepScreenOn = true`、`setShowBuffering(SHOW_BUFFERING_WHEN_PLAYING)`；`update` 保证 `view.player` 仍指向传入 `player`。其上层透明 `clickable(indication = null)` 切换 `controlsVisible`；当 `!controlsVisible` 时左下角叠加 `Surface(onClick = { controlsVisible = true })` 显示「显示控制」。
  - 控件行 `Row(height 38dp, horizontalScroll)`：播放 / 暂停 `IconButton(30dp)`（`player.isPlaying` 驱动图标，直接 `player.pause()/play()`）；`Surface` 胶囊「放大小窗」/「恢复默认大小」；`Surface` 胶囊「隐藏控制」；`Surface` 胶囊 `Fullscreen` 图标（`contentDescription = "返回播放页"`，调用 `onRestoreFull`）。
  - `VideoFloatingWindow.kt` 文件级 `@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)`；无新增依赖（`PlayerView` / `AspectRatioFrameLayout` 来自既有 media3-ui 1.5.1）。

### 2. `media/VideoCenterScreen.kt`（5124 行）

- 状态与重置：
  - 新增 `var videoFloatingWindow by rememberSaveable { mutableStateOf(false) }`（约 383 行）。
  - `play(entry, queueOverride)`（约 491 行起）在设置播放条目 / 队列后执行 `isFullscreen = false; videoFloatingWindow = false`（约 535 行）；Yingtan 延迟解析分支递归调用 `play(updated, ...)` 时同样会复位。
- 播放页与浏览页切换：
  - `if (currentEntry != null && !videoFloatingWindow)`（约 1404 行）才渲染 `MaterialTheme { VideoPlayerPage(...) }`；小窗模式保留 `currentEntry`，所以父级 `LaunchedEffect(currentEntry?.url, currentEntry?.sourceId)`（约 427 行）不重启、不执行 `setMediaItem` / `prepare`，父级每 5 秒进度轮询（约 459 行）和 `saveCurrentProgress`（约 923 行）继续工作。
  - `VideoPlayerPage` 新增参数 `onEnterFloatingWindow: () -> Unit = {}`（约 3183 行），调用点传入 `{ if (isFullscreen) isFullscreen = false; videoFloatingWindow = true }`（约 1425 行），从全屏进入时同步退出全屏。
  - 普通模式传输控制行（`Arrangement.SpaceEvenly`，约 3976 行）在「下一条」后新增 48dp `IconButton(onClick = onEnterFloatingWindow)` + `Icons.Default.PictureInPictureAlt`（`contentDescription = VIDEO_FLOATING_WINDOW_TITLE`，约 4013 行）。
  - 全屏底部控制行（约 3804 行起）在可选「选集」按钮后新增 `IconButton(onClick = { onEnterFloatingWindow(); revealFullscreenControls() })` + 同图标（约 3835 行）。
- 浏览页叠层：
  - 原 `MaterialTheme(colorScheme = videoColorScheme(cinemaDark)) { Scaffold(...) { ... } }` 在外层包 `Box(Modifier.fillMaxSize())`（约 1528–1530 行，闭合在 2465–2467 行）；`Scaffold` 仍在 `Box` 内保持原有顶栏 / 内容 / 胶囊底栏。
  - 在 `Scaffold` 之后、`Box` 结束前：`val floatingEntry = currentEntry; if (videoFloatingWindow && floatingEntry != null) { VideoFloatingWindow(entry = floatingEntry, player = player, onRestoreFull = { videoFloatingWindow = false }, onClose = { saveCurrentProgress { player.pause(); currentEntry = null; isFullscreen = false; videoFloatingWindow = false } }, modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 12.dp, bottom = 92.dp)) }`（约 2445–2464 行）。
  - 关闭小窗回调走 `saveCurrentProgress`（异步写进度后清空 `currentEntry`），随后 `currentEntry == null` 使小窗卸载；`player` 仍归 `VideoCenterScreen`，页面销毁时由既有 `DisposableEffect(player) { onDispose { player.release() } }` 释放。
- 返回键：
  - 父级 `BackHandler(enabled = currentEntry != null || isFullscreen)`（约 1281 行）改为 `when`：`isFullscreen -> false`；`videoFloatingWindow -> false`（回到普通播放页）；`else -> saveCurrentProgress { player.pause(); currentEntry = null; isFullscreen = false; videoFloatingWindow = false }`。
  - `VideoPlayerPage` 的 `onBack`（约 1423 行）同步添加 `videoFloatingWindow = false`。
- 未改动范围：`AndroidManifest.xml`、`MainScreen.kt` 路由、`OnlineCinemaPlayerScreen.kt` 系统画中画、`VideoShortDramaScreen.kt` 独立播放器。

## 三、文件变更清单

| 文件 | 类型 | 内容 |
|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/VideoFloatingWindow.kt` | 新增 324 行 | 影厅页面内视频小窗、拖拽边界纯函数、同一 ExoPlayer 的 PlayerView 复用、放大 / 恢复、控制显隐、播放控制、返回 / 关闭 |
| `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt` | 修改（5124 行） | 小窗状态、播放页条件、两处入口、Box 叠层、返回键与关闭保存 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 修改 | 新增 R84 公告并置顶（仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 修改 | 置顶 R84 Voyage 1.1.5 视频小窗字符串参考分组 |
| `README.md` | 修改 | 标题改 R84、新增 R84 增强说明、变更索引加 `CHANGELOG_v2.6_R84.md` |
| `tools/test_round314_video_floating_window.py` | 新增 148 行 | R84 静态契约 + 边界 / 夹紧纯函数 Python 镜像测试 |
| `CHANGELOG_v2.6_R84.md` | 新增 | 变更记录 |
| `reports/ROUND314_R84_VOYAGE_VIDEO_FLOATING_WINDOW_20261224.md` | 新增 | 本报告 |

未新增 Gradle 依赖、资产、权限、Service 或工具（工具中心仍 124 项）；`AndroidManifest.xml` 无需修改；`THIRD_PARTY_NOTICES.md` 无需变更（未打包 Voyage 代码 / 资源）。

## 四、验证记录（静态与镜像，未编译）

1. **括号 / 词法配平**：对 4 个改动 Kotlin 文件去除字符串 / 字符 / 注释（支持 `"""`、`//`、`/* */`）后检查 `()[]{}`：
   - `VideoCenterScreen.kt`（5124 行）OK
   - `VideoFloatingWindow.kt`（324 行）OK
   - `AppVersion.kt` OK
   - `OpenSourceScreen.kt` OK
2. **运行新增静态测试**：`python3 tools/test_round314_video_floating_window.py` 通过（断言全过）：
   - 五条中文文案与 Kotlin 常量逐字一致；
   - 组件契约：传入 `player: ExoPlayer` 且无 `ExoPlayer.Builder`、`PlayerView(viewContext)` + `useController = false` + `RESIZE_MODE_FIT` + `SHOW_BUFFERING_WHEN_PLAYING`、`onIsPlayingChanged` 监听与移除、`detectDragGestures` + `change.consume()`、`clampVideoFloatingWindowOffset` / `videoFloatingWindowBounds` 调用、默认 184 / 放大 288、播放 / 暂停、放大 / 恢复、隐藏 / 显示、`onRestoreFull` / `onClose`、语义标题；
   - `VideoCenterScreen` 接线：状态、`play()` 复位、播放页 `!videoFloatingWindow` 条件、`onEnterFloatingWindow` 回调、关闭保存进度并清空、`Box(Modifier.fillMaxSize())`、`BottomEnd + navigationBarsPadding + padding(12, 92)` 叠层、全屏与普通两处按钮（`PictureInPictureAlt` 2 处、`VIDEO_FLOATING_WINDOW_TITLE` 2 处）；
   - 权限 / 版本：无 `SYSTEM_ALERT_WINDOW`、无 `FOREGROUND_SERVICE_MEDIA_PROJECTION`、既有 `supportsPictureInPicture="true"` 不变、`versionName 2.6` / `versionCode 26` 不变、R84 公告在 R83 前；
   - Python 镜像纯函数：`screen 360×800` 默认宽 → `(152, 488.5)`、放大宽 → `(48, 430)`；`320×640` 默认宽 → `(112, 328.5)`；高 300 时 `maxUp = 0`；宽 200 时 `maxLeft = 0`；隐藏控制高度 133.5dp / `maxUp 526.5`；6 组夹紧断言全部通过。
3. **未编译 / 未真机**：未运行任何 Gradle 任务；未生成 APK 或源码包；未使用平台浏览器；未安装真机。

## 五、限制、风险与后续候选

- **页面内限制**：小窗只在 `VideoCenterScreen` 组合树内显示；离开影厅（返回主界面、切到在线影厅播放页路由、桌面 / 其他 App）即退出并释放播放器。不是 Android 系统悬浮窗，不能悬浮在其他 App 上；未申请 `SYSTEM_ALERT_WINDOW` 或额外画中画权限。
- **与系统画中画并存但独立**：在线影厅 `OnlineCinemaPlayerScreen` 原有系统画中画未改动；本小窗不作用于 `VideoShortDramaScreen`（独立 ExoPlayer），也不提供跨页面后台音频播放。
- **同一 ExoPlayer 切换 PlayerView**：进入 / 退出小窗会销毁并重建 `PlayerView`（播放器实例不重建、`currentEntry` 不变、不重载媒体）；可能短暂黑闪或 Surface 重附着，未真机验证音频焦点、字幕渲染（小窗未应用播放页的 `applySubtitleAppearance` 字幕字号 / 背景偏好）与外挂字幕 / 选集抽屉状态。
- **拖拽与布局边界**：边界基于 `LocalConfiguration.screenWidthDp/screenHeightDp` 与预留值 24 / 92 / 140dp 估算，未专项适配分屏、折叠屏、横竖屏切换时的精确安全区或手势导航高度；普通播放页控制行新增第 6 个 48dp 按钮，极窄屏（可用宽度 < 约 310dp）可能偏挤；放大宽度上限为 `screenWidthDp - 24`。
- **状态保存**：`videoFloatingWindow` 为 `rememberSaveable`，但 `currentEntry` 为普通 `remember`；进程重建后小窗状态不会自动恢复现场（不会崩溃，只是回到浏览页）。
- **未编译 / 未真机**：`AndroidView` 复绑同一 `ExoPlayer`、`Surface(onClick = ...)`、`detectDragGestures`、`offset { }`、`Player.Listener` 与 `AppVersion` 长字符串拼接仅做静态核对，可能仍有导入、Compose 签名、主题或 Surface 切换等编译期 / 运行期问题，需获得授权后增量编译与真机点击 / 拖动 / 全屏切换验收。

后续候选（待用户拍板）：① 获得授权后对 R80–R84 做增量编译与真机验收；② 如需把影厅小窗扩展到短剧竖屏页或在线影厅，需单独评估独立播放器 / 路由 / 权限与后台播放方案；③ 1.1.5 剩余 `radio_floating_ball_*` 无电台模块、`music_daily_plugin_off` 无插件管理 UI，暂不冒称移植。