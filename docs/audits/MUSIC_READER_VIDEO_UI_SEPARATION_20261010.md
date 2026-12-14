# 清风工具箱：音乐 / 阅读 / 视频 UI 分区整改报告

日期：2026-10-10

## 本轮目标

把音乐、阅读、视频播放器从“复用同一套音乐玻璃胶囊组件”的状态，调整为三个有明确识别度的视觉体系；不合并三个模块的业务逻辑，也不改 Gradle 镜像源。

## 已修改

### 音乐

- 保留音乐模块已有的封面主导、音乐专属主题与导航样式，本轮没有把阅读或视频的新配色和控件反向套给音乐。

### 阅读中心

- 移除 `ReaderHubScreen.kt` 对 `MusicThemeState`、`MobiGlass`、`MusicStyledNavBar`、`LocalMusicBackdrop`、`musicColorScheme` 等音乐 UI 组件/主题的依赖。
- 新增阅读专属暖纸色/墨色 ColorScheme，按应用深色状态切换；主背景改为纸张感的暖米色渐变，深色模式使用墨棕色。
- 顶栏重做为编辑式书房标题区：返回控件、`QINGFENG · READ` 标识、标题/说明、书本图形，以及轻量分隔线；不再使用音乐模块的玻璃胶囊顶部栏。
- 底部导航改为纸本标签式横向分段栏，独立设置选中态、描边、间距和阴影；小屏可横向滚动。
- 书架、在线书库、本地导入、书源管理、阅读设置的业务入口和数据流程保持不变。

### 视频中心与播放器

- 移除视频中心对 `MusicStyledNavBar` / `MusicStyledNavItem` 的复用，新增 `VideoCenterTabBar`，使用独立的方圆角分段控件和影视模块的选中态。
- 新增视频专属 ColorScheme：深色模式采用影院黑灰、暖红与金色提示；浅色模式采用雾灰底、深红主色，整体与暖纸色阅读中心、音乐玻璃风区分。
- “你的媒体空间”主卡片与视频封面占位色转向影院黑红色系；播放页标题强化“LOCAL CINEMA / ONLINE CINEMA”场景提示。
- 视频接口编辑/删除弹窗、独立播放页和中心页面采用同一套视频专属主题。
- 本地选择、HTTP(S) 直链、自定义 JSON 接口、最近播放记录、播放器全屏切换与下一条操作逻辑未主动改动。

## 静态检查结果

- `ReaderHubScreen.kt` 与 `VideoCenterScreen.kt` 的音乐样式耦合检查：未发现 `MusicStyledNavBar`、`MusicStyledNavItem`、`MobiGlass`、`musicBackdropSource`、`musicColorScheme`、`MusicThemeState` 引用。
- 两个修改过的 Kotlin 源文件通过括号/分隔符平衡检查，没有发现明显的语法括号不匹配。
- `app/src/main/res` 下 140 个 XML 文件解析通过，0 个 XML 解析错误。
- 这轮未更改版本号或 Gradle 镜像源。

## 编译与设备验证限制

执行过 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace`，但构建尚未进入 Kotlin 编译：Wrapper 下载 Gradle 8.11.1 时，原有镜像域名 `mirrors.cloud.tencent.com` 返回 `UnknownHostException`。因此本轮不能声称编译成功，也没有 APK 或真机视觉回归结果。建议在能够访问原 Gradle 镜像且配置了 Android SDK 的环境中重新执行该任务，然后在浅色/深色、小屏横屏播放器、阅读底部导航滚动状态下做设备验证。
