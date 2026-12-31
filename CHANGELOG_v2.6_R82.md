# 清风工具箱 v2.6 · R82 变更记录（Voyage 1.1.5 音乐悬浮球：收回 / 展开播放控制）

日期：2026-12-24
版本：`versionName = "2.6"`、`versionCode = 26`（保持不变）
范围：接着 R81，按官方最新 **Voyage 1.1.5** 新增的音乐悬浮球字符串（`music_floating_ball_collapse`、`music_floating_ball_expand`），为清风音乐模块补齐「迷你播放条 ↔ 圆形悬浮球 ↔ 紧凑播放控制面板」的收起 / 展开交互。

> 重要：按用户长期约束，**本轮未运行 Gradle / compile / test / assembleRelease / 打包 / 构建**，未进行真机安装，也未使用平台浏览器。以下为源码、交互接线与文档交付；静态核对与逻辑镜像不能替代编译和真机验收。

## 一、背景与范围

- 事实：`/home/user/voyage-1.1.5-apktool/res/values-b+zh+Hans/strings.xml` 中存在新增串：
  - 行 6691：`music_floating_ball_collapse` = 「收回悬浮球」
  - 行 6693：`music_floating_ball_expand` = 「展开播放控制」
- 事实：清风没有电台模块（工程内无电台页面 / 业务），因此不处理 `radio_floating_ball_collapse` / `radio_floating_ball_expand`；也没有 `SYSTEM_ALERT_WINDOW` 自绘全局悬浮窗实现，本轮只做**音乐模块内**的悬浮球（随 `MusicHomeScreen` 生命周期存在），不申请系统悬浮窗权限。
- 事实：清风现有迷你播放器 `MediaMiniPlayer` 只在 `MusicHomeScreen` 底部展示；Voyage 主题的迷你条由 `MusicVoyageMiniPlayer` 渲染，其他主题（原生 / 液态玻璃 / iOS）走标准分支。
- 本轮目标：不新增工具、依赖、权限与资产，复用现有 `MediaPlaybackState` / `SongCoverImage` / 播放控制回调，为两种迷你播放器增加「收回悬浮球」入口，并新增可拖动圆形悬浮球与展开控制面板。

## 二、实现内容

### 1. 新增 `media/MusicFloatingBall.kt`（309 行）

| 能力 | 实现 |
|---|---|
| 圆形悬浮球 | 58dp 圆形表面 + 50dp 封面（`SongCoverImage`，25dp 圆角）+ 右下角播放/暂停小徽标；语义 / 点击标签为「展开播放控制」 |
| 展开控制面板 | 268dp 宽圆角卡片：封面、歌名、歌手 · 音质、播放/暂停、下一首、打开播放器、关闭播放条、细进度条；右上角下箭头按钮「收回悬浮球」 |
| 拖动与边界 | 折叠态用 `pointerInput + detectDragGestures` 拖动；`clampFloatingBallDrag` 负责边界：右边界固定在初始锚点，可向左、向上拖动，向下最多 96dp，小屏时边界退化为 0 |
| 位置记忆 | 折叠球拖动偏移用 `rememberSaveable` 保存，展开/收回与页面内重组不丢；展开态回到默认右下锚点，避免卡片被拖出屏幕 |
| 动效 | 折叠 / 展开用 `AnimatedContent` 淡入淡出 + 缩放，遵循 `LocalMotionEnabled` 与 `LocalMotionScale`；关闭动效时直接切换 |
| 数据来源 | 直接接收 `MediaPlaybackState` 与 `onToggle/onNext/onOpen/onClose/onExpandedChange` 回调，不新增播放器逻辑 |

### 2. 迷你播放器入口

- `media/MediaMiniPlayer.kt`：新增可选参数 `onCollapseToBall: (() -> Unit)? = null`（默认 null，不破坏既有调用）。
  - Voyage 主题：把 `onCollapse` 传给 `MusicVoyageMiniPlayer`，在下一首与关闭之间新增 26dp 图标按钮（`PictureInPictureAlt`），内容描述「收回悬浮球」。
  - 标准 / 液态玻璃 / iOS 主题：原操作行已接近满宽，不往操作行塞按钮；改为在封面右上角叠加 26dp 圆形角标（主题色底 + `PictureInPictureAlt`），语义「收回悬浮球」，不挤压歌名宽度。
- `media/MusicVoyageComponents.kt`：`MusicVoyageMiniPlayer` 新增可选参数 `onCollapse: (() -> Unit)? = null`，有回调时渲染上述按钮。

### 3. 音乐首页接线（`media/MusicHomeScreen.kt`）

- 新增 `musicFloatingBall`、`musicFloatingExpanded` 两个 `rememberSaveable` 状态；当 `hasMiniPlayer` 变为 false（关闭 / 播放清空）时自动复位。
- 抽出 `requestNext` 复用原逻辑：优先 `MusicOnlineQueueCoordinator.requestNext`，否则 `container.media.skipToNext()`；底部迷你条与悬浮球共用。
- 迷你条 `AnimatedVisibility` 改为 `hasMiniPlayer && !musicFloatingBall`；底部迷你条新增 `onCollapseToBall` 回调，点击后折叠为悬浮球。
- 新增悬浮球 `AnimatedVisibility`：位于 `Alignment.BottomEnd`，避让导航栏与底部胶囊导航（`bottom = 100dp`、`end = 16dp`），进场 / 退场使用淡入淡出 + 缩放并遵循减少动态效果。
- 悬浮球控制：`onExpandedChange` 切换展开面板；`onToggle` 调用 `container.media.toggle()`；`onNext` 复用 `requestNext`；`onOpen` 导航到 `MediaPlayerRoute.create(uri)`（`launchSingleTop`）；`onClose` 停止播放并退出悬浮球状态。
- 返回键：悬浮球展开时先收回面板；仍在悬浮球模式时先恢复迷你条；其他情况按原逻辑退出音乐模块。

## 三、修改与新增文件

| 文件 | 变更 |
|---|---|
| `app/src/main/java/com/toolbox/allinone/media/MusicFloatingBall.kt` | 新增（309 行） |
| `app/src/main/java/com/toolbox/allinone/media/MediaMiniPlayer.kt` | 新增 `onCollapseToBall` 参数；Voyage 分支传 `onCollapse`；标准分支封面角标入口 |
| `app/src/main/java/com/toolbox/allinone/media/MusicVoyageComponents.kt` | `MusicVoyageMiniPlayer` 新增 `onCollapse` 与「收回悬浮球」按钮 |
| `app/src/main/java/com/toolbox/allinone/media/MusicHomeScreen.kt` | 悬浮球状态、隐藏迷你条 / 显示悬浮球、共享 `requestNext`、返回键分层、状态复位 |
| `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` | 新增 R82 公告并置顶（版本仍 2.6 / 26） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 置顶 R82 Voyage 1.1.5 音乐悬浮球字符串参考说明 |
| `README.md` | 当前版本标题与 R82 增强说明、详细变更索引 |
| `CHANGELOG_v2.6_R82.md`、`reports/ROUND312_R82_VOYAGE_MUSIC_FLOATING_BALL_20261224.md` | 本轮变更记录与报告 |

## 四、验证结果（静态 / 逻辑镜像，未编译）

- 括号 / 词法配平：`MusicFloatingBall.kt`、`MediaMiniPlayer.kt`、`MusicVoyageComponents.kt`、`MusicHomeScreen.kt` 去除字符串 / 字符 / 注释后检查 `()[]{}` 全部通过。
- 调用链核对：`MusicFloatingBall` 在 `MusicHomeScreen.kt` 有 1 处调用；`clampFloatingBallDrag` 在悬浮球拖动回调中被调用；`onCollapseToBall` 在 `MusicMiniPlayer` 签名、Voyage 传参、标准分支角标与 `MusicHomeScreen` 均接线；`onCollapse` 在 `MusicVoyageMiniPlayer` 签名与按钮处接线；「收回悬浮球」「展开播放控制」与 1.1.5 串逐字一致。
- Python 镜像核对 `clampFloatingBallDrag`：右边不出界、左 / 上边界夹紧、下拖上限 96dp、常规拖动累加、零尺寸边界退化 5 组用例全部通过。
- 未运行 Gradle 编译 / 打包，未新增依赖、未新增工具（工具中心仍 124 项）；未使用平台浏览器。

## 五、已知限制与风险

- **仅音乐模块内悬浮**：不是系统级悬浮窗，离开 `MusicHomeScreen`（进入播放器 / 其他模块）时悬浮球随组合离开，返回时依赖 `rememberSaveable` 恢复折叠状态；未实现后台跨应用悬浮。
- **未做电台**：清风没有电台模块，`radio_floating_ball_*` 两条串不适用；未声称与 Voyage 逐像素或交互细节一致。
- **标准主题角标触控面积 26dp**：为不挤压迷你条歌名宽度做成封面角标，小于 48dp 推荐触控目标，真机手感与无障碍需验收。
- **位置与尺寸未真机验证**：拖动边界基于 `LocalConfiguration.screenWidthDp/screenHeightDp` 估算，未考虑分屏、横屏、折叠屏与不同导航栏高度；展开卡片 268dp 宽在窄屏上可能需要微调。`rememberSaveable` 不覆盖进程被杀后的位置恢复。
- **未编译 / 未真机**：新增 Compose API 组合（`AnimatedContent`、`LinearProgressIndicator` lambda 重载、`semantics`、`detectDragGestures`）仅做静态核对，静态检查不能替代编译与真机验收。