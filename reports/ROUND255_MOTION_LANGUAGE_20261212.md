# Round255 四主题动效语言与关键界面动画增强（未打包）

日期：2026-12-12

## 目标与决策回顾

用户要求为清风工具箱做动画增强，并先确认视觉方向。已确认：

- 覆盖四区：导航与页面转场、音乐播放与歌单、工具卡片与列表、阅读器与文件管理器。
- 四套现有主题分别适配：原生、液态玻璃、iOS、暖纸，不新增统一风格。
- 动效强度：强表现，允许电影感转场、视差、粒子/光效，但必须保留关闭动效与低端机降级路径。

本轮按“每屏一个主题签名动效 + 反馈层 + 过渡层”的原则落地第一版，不是所有页面全部重做。

## 新增动效令牌

新增 `ui/theme/QfMotionLanguage.kt`：

- `QfMotionFlavor.PAPER / GLASS / IOS / NATIVE`
- `QfMotionSignature.INK_SETTLE / PRISM_SWEEP / FOCUS_PULL / MATERIAL_LIFT`
- 每套主题独立配置：
  - 导航/列表入场时长、退场比例
  - 入场位移、缩放、旋转
  - 按压缩放、按压抬升
  - 弹簧阻尼与刚度
  - 播放器封面呼吸幅度、周期、光晕强度
- `qfMotionLanguage()` 通过 `LocalThemeStyle` 取当前主题令牌。

四套人格：

| 主题 | 动效人格 | 关键参数 |
| --- | --- | --- |
| 暖纸 | 慢、柔、纸张落定 | 导航入场 430ms，位移 24dp，缩放 0.968，轻微反向旋转，低刚度弹簧 |
| 液态玻璃 | 快、硬、折射扫光 | 导航入场 340ms，缩放 0.935，高刚度弹簧，封面斜向扫光 |
| iOS | 精准、短促、少位移 | 导航入场 300ms，位移 14dp，无旋转，稳定弹簧 |
| 原生 | 克制、Material 基线 | 导航入场 260ms，位移 12dp，按压缩放 0.975，无额外光效 |

## 已接入位置

### 全局导航与页面转场

`ui/MainScreen.kt`：

- `NavHost` 的 enter/exit/pop 时长、位移、缩放改为读取 `QfMotionLanguage`。
- 根 Tab 保留淡入+轻微缩放，不制造压栈感；功能页保留横向 slide + scale，但由主题控制幅度。
- 暖纸功能页入场不再被旧的 `260ms` 上限截断，保留 430ms 的纸感节奏。
- 新增 `QfRouteSignatureOverlay`：
  - 暖纸：一次很轻的墨晕展开；
  - 玻璃：一条斜向高光扫过；
  - iOS / 原生：不额外叠加，保持系统式克制。
  - 只绘制、不拦截输入，动画结束即透明。

### 工具卡片与列表

- `ui/animation/AnimUtils.kt`：`AnimatedItemVisibility` 改为读取主题令牌，使用主题位移/缩放/弹簧；只编排首屏前 9 项，后续项直接显示，避免长列表滚动反复入场。
- `ui/screens/ToolsScreen.kt`：工具行使用 `itemsIndexed + AnimatedItemVisibility`。
- `ui/HomeScreen.kt`：首页工具网格使用 `itemsIndexed + AnimatedItemVisibility`，保留原有 `animateItem` 排序动画。
- `ui/theme/QfDesignSystem.kt`、`ui/theme/ThemeComponents.kt`：
  - `QfSurface` 与 `qfClickable` 的按压缩放改为主题参数；
  - 按压时增加主题化抬升（暖纸 3dp、玻璃 2dp、iOS 1dp、原生 0dp）；
  - 关闭动效或系统动画缩放为 0 时使用 `snap()` 直接落位。

### 音乐播放与歌单

- `media/MediaPlayerScreen.kt`：播放中的唱片封面接入 `qfAlbumPresence`：
  - 暖纸：缓慢呼吸 + 墨色柔光；
  - 玻璃：呼吸 + 斜向扫光；
  - iOS / 原生：极轻呼吸；
  - 暂停时直接返回原 Modifier，不创建无限动画，不额外耗电。
- `media/MusicVoyageUi.kt`：Voyage 歌单货架首屏卡片增加主题化错峰入场。
- 原有封面 450ms `Crossfade`、唱片旋转与暂停冻结逻辑保留。

### 阅读器与文件管理器

- `reader/ReaderHubScreen.kt`：阅读中心 Tab 切换改为主题化时长、位移、缩放与缓动；暖纸更慢更柔，玻璃更快更短。
- `filetools/FileBrowserScreen.kt`：文件网格与列表项接入 `animateItem`，排序/刷新/加载更多时有稳定的淡入与位移动画；不改文件操作与正文布局。
- `reader/ReaderHubScreen.kt`：书架网格/列表行也接入 `animateItem`，新书导入、排序与分组切换时不再硬切。
- 阅读器正文分页、`ReaderPageTurnSurface` 的翻页手势与绘制逻辑未改。

## 改动文件

- 新增：`app/src/main/java/com/toolbox/allinone/ui/theme/QfMotionLanguage.kt`
- 修改：
  - `app/src/main/java/com/toolbox/allinone/ui/animation/AnimUtils.kt`
  - `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt`
  - `app/src/main/java/com/toolbox/allinone/ui/theme/QfDesignSystem.kt`
  - `app/src/main/java/com/toolbox/allinone/ui/theme/ThemeComponents.kt`
  - `app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt`
  - `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt`
  - `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
  - `app/src/main/java/com/toolbox/allinone/media/MusicVoyageUi.kt`
  - `app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt`（Tab 转场 + 书架行 `animateItem`）
  - `app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt`

## 验收结果

- 编译命令：
  ```bash
  cd /home/user/Doubao/chats/38458298403296514/src
  export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
  export PATH=$JAVA_HOME/bin:$PATH
  ./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
    -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
  ```
- 结果：`BUILD SUCCESSFUL in 3m 17s`（最后覆盖书架行 `animateItem` 的编译）。
- 只新增 Kotlin 文件与现有 Compose API 调用，没有新增第三方依赖，没有改 Gradle 配置、业务数据模型或网络接口。
- 未执行 `assembleDebug`，未生成 APK，未真机验收。

## 边界与风险

- 四套参数是首版设计值，暖纸 430ms 导航入场在低端机上可能显得偏慢；后续应在真机上按 `LocalMotionScale` 和实际帧率微调。
- `QfRouteSignatureOverlay` 在每次路由变化时播放一次，首屏启动也会触发；若真机上发现启动时墨晕/扫光过抢，可只在非首帧或非根 Tab 触发。
- `AnimatedItemVisibility` 只对首屏前 9 项做错峰，长列表滚动不会反复入场，但首屏之后的项没有入场动画。
- 播放器封面的呼吸/光晕仅播放中启用；暂停后冻结。当前未做“低电量/低端机自动关闭无限动效”的独立开关，仍依赖全局动效开关。
- 本轮没有改阅读器正文排版与文件管理操作逻辑，只接路由/列表级动效。

## 下一步建议

1. 真机看四套主题的导航、工具网格、播放器封面和阅读中心 Tab，重点看暖纸是否过慢、玻璃扫光是否过亮。
2. 把音乐搜索结果/榜单/歌单详情也接入同一列表入场语言，保持音乐模块一致。
3. 给设置页增加“动效预览/强度”调试入口，显示当前主题、签名类型、实际时长与降级状态。
4. 再评估是否为低电量/低端机增加“自动降为原生动效”的独立策略。

## 许可说明

本轮没有复制任何第三方动效库或代码；只使用现有 Compose 动画 API 和项目内设计原则。既有开源协议、NOTICE、第三方许可页与版权头均未改动。
