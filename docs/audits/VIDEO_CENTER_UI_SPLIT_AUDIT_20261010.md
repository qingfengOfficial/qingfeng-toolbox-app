# 清风工具箱 v2.1 — 视频中心 UI 分区与视觉强化报告

日期：2026-10-10

## 本轮目标

沿用音乐模块的共享液态玻璃胶囊导航风格，精修视频中心的卡片、信息层级与页面排版，并将不同使用流程拆分为独立页面，避免本地文件、网络直链、目录搜索、接口配置共用一张长表单。

## 改动文件

- `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `docs/视频播放器使用与自定义接口配置.md`

## UI 变化

1. **最近播放**：作为视频中心首页，展示品牌主视觉、播放/接口统计和继续观看列表。
2. **本地片库**：独立页面，拥有自己的说明横幅、授权选片按钮、本地最近记录与空状态。仍通过 Android 系统文件选择器取得 URI 权限，不扫描未授权目录。
3. **直链播放**：独立输入页面，只处理标题与 HTTP/HTTPS 媒体直链，避免与搜索接口表单混排。
4. **目录搜索**：独立页面，选择已配置的 JSON 来源、输入关键词、显示请求状态和搜索结果；来源以整行选择卡片展示，选中状态清晰。
5. **接口管理**：独立配置页面，集中管理新增、编辑、测试和删除；移除重复的新增卡片，只保留页面主 CTA。
6. **共享导航**：复用 `MusicStyledNavBar` / `MusicStyledNavItem`，统一胶囊高度、选中滑块动画、玻璃背景与主题行为，五个入口分别为最近、本地、直链、搜索、接口。
7. **全屏体验**：播放器仍使用独立播放页面。外层 `MainScreen` 即使用户把视频中心加入全局底部 Tab，也会隐藏应用壳层导航，避免出现双层导航。
8. **精细化视觉**：加入独立页面标题与副标题、深色渐变功能横幅、统计小卡片、统一圆角/描边、来源选择态、紧凑顶部动作和更清楚的空状态。
9. **公告**：在 `AppVersion.ANNOUNCEMENTS` 置顶追加“清风影厅 UI 分区升级：五大独立工作区”，未变更应用版本号。

## 静态检查

- XML 资源解析：扫描 141 个 XML 文件，解析错误 0。
- 修改的 Kotlin 文件括号/花括号/字符串注释边界扫描：`VideoCenterScreen.kt`、`AppVersion.kt`、`MainScreen.kt`、`ToolsScreen.kt` 均通过。
- 视频导航枚举、五个导航项和五个页面分支逐一核对；公告 ID 已确认存在。
- 自定义接口字段、请求方式和媒体播放实现均基于既有二期代码，本轮主要调整页面组织和视觉层级。

## 构建限制

已尝试执行 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace`。为避免 Java 在当前容器的非 ASCII 项目路径下出错，先将项目复制到 ASCII 路径；Gradle Wrapper 随后正常启动，但在下载 `https://mirrors.cloud.tencent.com/gradle/gradle-8.11.1-all.zip` 时以 `UnknownHostException: mirrors.cloud.tencent.com` 中止，未进入 Kotlin 编译阶段。没有修改 Gradle 镜像，也没有生成 APK。

本报告中的静态扫描不等同于完整 Kotlin/Compose 类型检查或真机验收。需要在 Gradle 分发包与 Android SDK 可用的开发环境继续运行 `:app:compileDebugKotlin`、`assembleDebug` 并验证横竖屏、播放失败、接口鉴权和五个页面切换。
