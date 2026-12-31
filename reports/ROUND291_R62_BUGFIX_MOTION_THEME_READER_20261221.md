# ROUND291 R62 — Bug 检查、动效增强、首页功能区、主题套装、音乐与阅读增强（2026-12-21）

> 状态：**源码改动已落盘，单测 184/184 通过，v3.2 三 ABI Release 正式包已构建并校验，已交付；修复后的主题套装卡 layoutlib 预览图因 4GB 构建机 Debug 全量编译 OOM 未重渲（Release 编译已包含修复），真机未实测。**

## 做了什么

- 应用四份技能（`doubao-ui-design`、`find-animation-opportunities`、`jetpack-compose-performance`、`apple-design`）做 Bug/动效检查：
  - 音乐顶栏均衡器无限动画改为遵循 `LocalMotionEnabled`/`LocalMotionScale`；主屏迷你播放器入场/退场遵循动效开关；Material3 进度条补 `gapSize = (-1).dp, drawStopIndicator = {}` 去掉停靠圆点。
  - 主题方案应用/导入清除内置套装标记。
- 首页设置栏重设计：`ui/HomeScreen.kt` 新增 `HomeActionDock` + `HomeDockAction`，天气（含温度/城市）、公告、设置三枚带图标文字胶囊，统一 42dp 高度；液态玻璃/iOS/原生/暖纸分别适配。
- 主题增强：新增 `ui/theme/ThemePacks.kt` 8 套一键主题套装；`ThemeStudioScreen.kt` 增加横滑套装卡；`ThemePackCard` 按预览底色亮度 `luminance()` 切深/浅文字与色条（修复浅色卡白字不可读，新增 `import androidx.compose.ui.graphics.luminance`）。
- 音乐 UI：新增 `media/MusicMiniMotion.kt` 的 `MiniEqualizerBars` 律动条；`MusicTopBar.kt` 标题 `AnimatedContent`；`MediaMiniPlayer.kt` 律动条/标题淡入淡出/播放暂停缩放/平滑进度；`MusicVoyageComponents.kt` Voyage 迷你条同步律动条、标题过渡与进度末端圆点。
- 阅读器：`ReaderReadingStatsStore.kt` 新增 120 天按日历史、7 日序列、连续天数、累计时长；`ReaderHubScreen.kt` 新增 7 日柱图与快捷排版方案/自动翻页设置；`ReaderModels.kt`、默认偏好与仓库新增 `autoTurnSeconds`（0/5/10/15/30）；`ReaderScreen.kt` 新增自动翻页倒计时与右下角胶囊。
- GitHub clean-room 参考：legado（约 47,438★，无许可证声明）、readest（约 27,546★，AGPL-3.0）、RetroMusicPlayer（约 5,449★，GPL-3.0），仅借鉴思路，未复制源码/资源，已记入 `THIRD_PARTY_NOTICES.md` 第二十六节。
- 版本/文档已写入：`AppVersion` 3.2 / 32、R62 公告、`app/build.gradle.kts` versionCode 32 / versionName 3.2、`CHANGELOG_v3.2.md`、`README.md` 顶部与当前版本段。

## 怎么验证的（已完成部分）

- JVM 单测：新增 `ThemePacksTest.kt`（3 项）、`ReaderReadingStatsTest.kt`（7 项）；全量 `:app:testDebugUnitTest` 184/184 通过（`/home/user/qf_r62_test2.log`）。
- 截图测试：`R62ShowcaseScreenshotTest.kt` 4 张 layoutlib 预览首跑成功（`/home/user/qf_r62_shot1.log`，约 3m22s）；目视检查发现主题套装预览中“晨雾玻璃 / 暖纸书卷”浅底白字不可读，其余三张正常。
- 修复 `ThemePackCard` 后补 `luminance` 导入；修复后的截图重渲染**未完成**：编译错误修复后，因改动 `AppVersion` 常量与 `build.gradle.kts` 触发全量非增量 `compileDebugKotlin`，4GB 云主机上多次失败：
  - `-Xmx1800m`：`OutOfMemoryError: Java heap space`（代码生成 WeatherMapService.fetch，约 13–16 分钟）；
  - `-Xmx2600m` / `-Xmx3000m`：堆占满后长时间 GC 抖动，20 分钟未完成被停止；
  - 尝试 `-Xno-optimize` init 脚本（`/home/user/qf_noopt.gradle`）仍 OOM/抖动；`swapon` 权限被容器拒绝，无法加交换分区。
  - 临时回退版本号复用增量缓存也失败（此前编译失败已使 Kotlin 增量状态失效，仍走全量编译并 OOM）。
  - 最终已恢复 `AppVersion` 与 `app/build.gradle.kts` 为 v3.2 / 32。

## 后续已完成：Release 正式包构建与校验

- 改为使用 R61 保留的 `compileReleaseKotlin` 增量缓存（`app/build/kotlin/compileReleaseKotlin`，2300m 堆）构建，避免 Debug 变体全量编译 OOM：
  - `:app:compileReleaseKotlin`：BUILD SUCCESSFUL 5m29s（`/home/user/qf_r62_relcompile1.log`）。
  - `:app:mergeDexRelease`：BUILD SUCCESSFUL 5m14s（`/home/user/qf_r62_release1.log`）。
  - `:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`：BUILD SUCCESSFUL 3m39s（`/home/user/qf_r62_release2.log`），Gradle 内置签名校验 OK。
- 正式包目录：`/home/user/Doubao/chats/38458298403296514/清风工具箱-v3.2-R62-正式包/`，含 arm64-v8a / universal / x86_64 三包、`SHA256SUMS.txt`、发布说明、真机验收清单。
- 校验：三包 `aapt2 dump badging` 为 `com.toolbox.allinone` versionCode 32 / versionName 3.2 / minSdk 29 / targetSdk 35，ABI 分别为 arm64-v8a、四架构、x86_64；`apksigner verify --print-certs` 证书 SHA-256 均为 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d`；`sha256sum -c SHA256SUMS.txt` 全部 OK；arm64 包 DEX 字符串命中新公告 ID、`ThemePacks`、`MusicMiniMotion`、`ReaderReadingStatsStore`、`autoTurnSeconds`。
- 设计预览目录：`/home/user/Doubao/chats/38458298403296514/清风工具箱-v3.2-R62-设计预览/` 仅放 3 张已目视正常的 R62 图（液态玻璃首页功能区、iOS 首页功能区、Voyage 迷你播放器）；主题套装旧图因浅色卡白字缺陷不放入、不交付。
- 未完成：修复后的主题套装预览未重渲染；真机未实测；状态 70/71 在交付后收口。

## 历史记录：Debug 全量编译 OOM 排查（供后续参考）

- 修复后的主题套装预览图未重渲染：`R62ThemePacksScreenshot_R62 一键主题套装_b1fd35b8_0.png` 仍是旧版（晨雾玻璃/暖纸书卷白字），不能作为修复后证据交付；其余三张 R62 预览为首跑生成并在设计预览目录交付。
- 真机、自动翻页节奏、动效观感均未实测；未做任何 git commit / push。
- `experience/qingfeng-toolbox-inapp-ux-feedback.md` 已追加 R62 踩坑（luminance 导入、版本常量触发全量编译 OOM、进度条停靠圆点、无限动画开关）。

## 关键经验（后续复用）

- Release 变体保留上一次成功构建的 Kotlin 增量缓存时，只改源码与版本常量（2300m 堆）可增量编译完成；**不要先跑 Debug 全量编译或改编译器参数（如 `-Xno-optimize`）**，否则会令增量缓存失效并把 4GB 机拖入全量编译 OOM。需要重渲染 Debug 截图时应先确保 Debug 缓存健康，或去 ≥8GB 内存机器执行。
- 在 4GB 机上如需新版 Release，优先顺序：`compileReleaseKotlin`（2300m）→ `mergeDexRelease`（2300m）→ `assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`（1536m）；不要用 Debug 任务验证后再打包。