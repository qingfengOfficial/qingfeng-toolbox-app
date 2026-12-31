# ROUND312 · R82 Voyage 1.1.5 音乐悬浮球移植报告

日期：2026-12-24
工程：`/home/user/Doubao/chats/38458298403296514/src`
版本：清风工具箱 v2.6（`versionCode 26`，未变更）
参考：官方最新 `voyage-release-1.1.5-arm64-v8a.apk` 解包资源 `res/values-b+zh+Hans/strings.xml`

> 合规声明：按用户长期约束，**本轮未运行任何 Gradle 任务（sync / compile / test / assemble / package / build）**，未安装真机，**未使用平台浏览器**，未复制 Voyage APK 内代码或资源。

## 一、目标与依据

R81 已交付 1.1.5 新增的歌词导出 / 导入校验；用户要求继续开发。R82 在 1.1.5 相对 1.1.4 的剩余新增串中选取与清风音乐模块直接对应、且不需要新权限 / 新依赖的一组：

| 1.1.5 新增 key | 中文字符串（实读） | 行号 | 清风现状 | R82 处理 |
|---|---|---|---|---|
| `music_floating_ball_collapse` | 收回悬浮球 | 6691 | 只有底部迷你条，无折叠为悬浮球能力 | 迷你条增加入口；展开面板右上角按钮收回圆形球 |
| `music_floating_ball_expand` | 展开播放控制 | 6693 | 无悬浮球与展开控制面板 | 点击圆形球展开紧凑控制面板 |

- 事实：`radio_floating_ball_collapse`（行 10006）与 `radio_floating_ball_expand`（行 10007）也存在于字符串表，但清风没有电台模块，故本轮不处理。
- 事实：清风没有 `SYSTEM_ALERT_WINDOW` 或自绘系统悬浮窗实现；现有画中画仅用于在线影厅（`OnlineCinemaPlayerScreen`），不适用于音乐音频。因此 R82 选择 **音乐模块内悬浮球**，不申请系统权限。
- 【推测】Voyage 1.1.5 的悬浮球可能支持跨页面 / 跨应用或更多手势（如双击、贴边隐藏），但 R82 只依据两条文案落地可静态核验的折叠 / 拖拽 / 展开控制，不声称完全复刻。

## 二、实现的架构与交互

### 1. `media/MusicFloatingBall.kt`（新增，309 行）

- `MusicFloatingBall(state, expanded, onExpandedChange, onToggle, onNext, onOpen, onClose, modifier)`：
  - **折叠态**：58dp 圆形球（阴影、主题色描边、50dp 封面、右下角播放/暂停徽标），语义与 `onClickLabel` 为「展开播放控制」；点击 `onExpandedChange(true)`；通过 `pointerInput + detectDragGestures` 更新位移。
  - **展开态**：268dp 宽圆角 `Surface` 面板，显示封面、歌名、歌手 · 音质、播放/暂停、下一首、打开播放器、关闭播放条与细进度条；右上角 `KeyboardArrowDown` 按钮语义「收回悬浮球」，点击 `onExpandedChange(false)` 返回圆形球。
  - **位置约束**：`LocalConfiguration.screenWidthDp / screenHeightDp` 换算边界，右边界固定为锚点，向左 `maxLeft = screenWidth - 82dp`，向上 `maxUp = screenHeight - 230dp`，向下 `maxDown = 96dp`；展开时回到 `Alignment.BottomEnd` 默认锚点。`dragX/dragY` 用 `rememberSaveable` 保存。
  - **动效**：`AnimatedContent` + `fadeIn/scaleIn` / `fadeOut/scaleOut`，按 `LocalMotionEnabled` / `LocalMotionScale` 控制；关闭动效时 0ms 直接切换。
- `clampFloatingBallDrag(...)`：纯函数，夹紧拖动后的 `(x, y)`，对负 / 零边界做 `coerceAtLeast(0f)` 保护。用于拖动回调并供镜像测试。

### 2. 迷你播放条入口

- `MediaMiniPlayer.kt`
  - 参数表新增 `onCollapseToBall: (() -> Unit)? = null`（默认 null，向后兼容）。
  - Voyage 分支：`MusicVoyageMiniPlayer(..., onCollapse = onCollapseToBall)`。
  - 其他主题分支：在封面外新增 `Box(contentAlignment = Alignment.TopEnd)`，封面上叠 26dp 主题色圆形角标（`PictureInPictureAlt`，`semantics { contentDescription = "收回悬浮球" }`）。原因：标准分支操作行固定宽度已接近屏幕宽度，再塞一个 48dp `IconButton` 会把歌名栏压到几乎为 0，因此用角标避免破坏现有布局。
- `MusicVoyageComponents.kt`
  - `MusicVoyageMiniPlayer` 新增 `onCollapse: (() -> Unit)? = null`；在下一首与关闭之间以 `onCollapse?.let` 渲染 26dp 按钮，内容描述「收回悬浮球」，Voyage 分支宽度余量足够，不压缩标题到不可读。

### 3. `MusicHomeScreen.kt` 接线

- 状态：`musicFloatingBall`、`musicFloatingExpanded`（`rememberSaveable`）；`LaunchedEffect(hasMiniPlayer)` 在无播放时复位两者。
- 共享下一首逻辑：`val requestNext: () -> Unit = { MusicOnlineQueueCoordinator.requestNext(...) ?: skipToNext() }`，同时传给 `MediaMiniPlayer` 与 `MusicFloatingBall`。
- 底部迷你条 `AnimatedVisibility(visible = hasMiniPlayer && !musicFloatingBall)`；新增 `onCollapseToBall = { musicFloatingExpanded = false; musicFloatingBall = true }`。
- 悬浮球 `AnimatedVisibility(visible = hasMiniPlayer && musicFloatingBall)`：`Alignment.BottomEnd` + `navigationBarsPadding()` + `padding(end = 16dp, bottom = 100dp)`，淡入 / 缩放进退场。
- 回调：`onToggle` → `container.media.toggle()`；`onNext` → `requestNext`；`onOpen` → `navController.navigate(MediaPlayerRoute.create(uri)) { launchSingleTop = true }`；`onClose` → `container.media.stop()` 并复位悬浮球状态。
- `BackHandler`：`musicFloatingExpanded` 为 true 时先收起面板；`musicFloatingBall` 为 true 时先恢复迷你条；否则按原逻辑 `popBackStack()`，即「悬浮球模式多一层返回」而不是一次退出音乐模块。

## 三、文件变更清单

| 文件 | 类型 | 内容 |
|---|---|---|
| `app/src/main/java/com/toolbox/allinone/media/MusicFloatingBall.kt` | 新增 309 行 | 圆形悬浮球、展开控制面板、拖动边界、动效与 `clampFloatingBallDrag` |
| `app/src/main/java/com/toolbox/allinone/media/MediaMiniPlayer.kt` | 修改 | 新增 `onCollapseToBall`；Voyage 传 `onCollapse`；标准分支封面右上角标入口 |
| `app/src/main/java/com/toolbox/allinone/media/MusicVoyageComponents.kt` | 修改 | `MusicVoyageMiniPlayer` 新增 `onCollapse` 与 26dp 按钮 |
| `app/src/main/java/com/toolbox/allinone/media/MusicHomeScreen.kt` | 修改（323 行） | 悬浮球状态、显示切换、共享 `requestNext`、返回键分层、复位 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 修改 | 新增 R82 公告并置顶（仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 修改 | R82 Voyage 1.1.5 音乐悬浮球字符串参考分组置顶 |
| `README.md` | 修改 | 标题 R82、R82 增强说明、变更索引加 `CHANGELOG_v2.6_R82.md` |
| `CHANGELOG_v2.6_R82.md` | 新增 | 变更记录 |
| `reports/ROUND312_R82_VOYAGE_MUSIC_FLOATING_BALL_20261224.md` | 新增 | 本报告 |

未新增 Gradle 依赖、资产、权限、工具或第三方许可；`THIRD_PARTY_NOTICES.md` 无需变更（未打包 Voyage 代码 / 资源）。

## 四、验证记录（静态与镜像，未编译）

1. **括号 / 词法配平**：对 4 个改动 Kotlin 文件去除字符串 / 字符 / 注释（支持 `"""`、`//`、`/* */`）后检查 `()[]{}`，全部 OK：
   - `MusicFloatingBall.kt`（309 行）OK
   - `MediaMiniPlayer.kt` OK
   - `MusicVoyageComponents.kt` OK
   - `MusicHomeScreen.kt`（323 行）OK
2. **接线与文案核对**：`grep` 确认：
   - `MusicFloatingBall(` 定义 1 处、`MusicHomeScreen.kt` 调用 1 处；
   - `clampFloatingBallDrag(` 定义 1 处、拖动回调调用 1 处；
   - `onCollapseToBall`：`MediaMiniPlayer.kt` 签名 / Voyage 传参 / 标准分支角标 / `MusicHomeScreen.kt` 传参均存在；
   - `onCollapse`：`MusicVoyageMiniPlayer` 签名、`onCollapse?.let` 按钮、`MediaMiniPlayer` 传参均存在；
   - 文案「收回悬浮球」「展开播放控制」与 1.1.5 `strings.xml` 逐字一致。
3. **Python 镜像逻辑测试**：按 `clampFloatingBallDrag` 同规则重写并测试 5 组用例全部通过：
   - `(0,0) + (50,50)` → `(0,50)`（右边界不动，下拖到上限）；
   - `(0,0) + (-400,-900)` → `(-300,-500)`（左 / 上边界夹紧）；
   - `(-100,-100) + (200,200)` → `(0,90)`（右 / 下拖回锚点与上限）；
   - `(-100,50) + (-20,-30)` → `(-120,20)`（常规累加）；
   - 零边界 `(0,0) + (10,10)` → `(0,0)`（极小屏退化）。
4. **未编译 / 未真机**：没有运行任何 Gradle 任务；未生成 APK 或源码包；未使用平台浏览器。

## 五、限制、风险与后续候选

- 仅音乐模块内悬浮球：离开 `MusicHomeScreen` 后不跨页面显示，没有系统级悬浮窗；蓝牙 / 后台 / 锁屏场景不显示该悬浮球。
- 未实现电台悬浮球：清风无电台模块。
- 标准 / 玻璃 / iOS 主题的角标为 26dp，触控面积偏小；Voyage 主题按钮 26dp 也小于 48dp 推荐值，需要真机确认触控与视觉平衡。
- 拖动位置按整屏尺寸估算，未适配分屏 / 横屏 / 折叠屏；进程被杀后 `rememberSaveable` 不恢复。
- 未授权编译前，所有接线仅做词法与调用点静态核对，可能仍存在 Compose 签名 / 导入 / 状态栏等编译期问题，需增量编译与真机点击验证。

后续候选（待用户拍板）：① 1.1.5 短剧预约 / 上线提醒（3 条新增串）；② `floating_window_*` 五串对应的视频小窗增强（现有在线影厅画中画）；③ 授权 R80–R82 增量编译验证。