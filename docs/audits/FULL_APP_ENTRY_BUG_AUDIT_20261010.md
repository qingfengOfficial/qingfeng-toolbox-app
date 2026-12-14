# 清风工具箱 v2.1 全软件入口与静态 Bug 审查记录

日期：2026-10-10
审查基底：资料库最新包 `清风工具箱_v2.1_视频中心UI分区视觉强化版_20261010.tar.gz`

## 本轮恢复与构建状态

- 已从资料库重新取回最新源码并展开到工作目录，确认工程包含音乐、阅读器、小组件、视频中心及既有审计文档。
- 发现原压缩包内 `gradle-wrapper.jar` 的 ZIP 结构可被 Python 解包，但 JVM 直接从原 JAR 加载 `org.gradle.wrapper.GradleWrapperMain` 失败。已在工作副本中将 JAR 条目重新打包为标准 ZIP/JAR，并验证 Wrapper 主类可启动。
- 将工程复制到 ASCII 路径后执行 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace`，Wrapper 成功启动；随后因 `UnknownHostException: mirrors.cloud.tencent.com` 无法下载 Gradle 8.11.1，未进入 Kotlin 编译阶段。**没有更改镜像源，也没有生成 APK。**

## 静态检查结果

- XML 资源：共 `140` 个，Python XML 解析错误 `0` 个。
- 主导航：`MainScreen.kt` 中发现 `70` 个 `composable(...)` 声明表达式；重复的完全相同声明 `0` 组。
- `QfRoutes.kt` 原有 `MUSIC_CLOUD` 常量没有实际调用，而主导航注释表明独立路由已删除；本轮已移除该陈旧常量，避免后续误用。其余导航常量保持不变。
- `MUSIC_SEARCH` 常量为 `music_search`，主导航注册为 `music_search?kw={kw}` 且 `kw` 有默认值。当前调用不带关键词应由默认值处理；带关键词的入口仍需确认是否统一编码参数。
- 代码中存在 1 个 TODO 注释，位于 `SongCoverImage.kt` 的无障碍文案抽取说明；不是未实现功能异常。

## 重点风险 / 需要设备验证

1. **构建链阻断（P0）**：网络无法解析腾讯 Gradle 镜像，完整 Kotlin/Compose 类型检查、资源链接、APK 打包均未完成。不能宣称编译通过。
2. **导航一致性（P1）**：需实测从发现页进入音乐搜索、播放页返回、阅读器/视频中心五个子页切换及 Android 返回键，重点检查 query 路由、重复点击与状态恢复。
3. **全屏/系统栏（P1）**：视频中心隐藏外层导航，但横屏、IME 弹出、手势导航/三键导航以及 Android 10–16 系统栏行为尚未真机验证。
4. **接口与播放链（P1）**：自定义 GET/POST、请求头继承到播放请求、空结果/错误 JSON/超时/HTTP 错误、m3u8/mpd 与不支持编码需要用真实服务测试。
5. **数据持久化（P1）**：本地 URI 长期授权、最近播放损坏/过期 URI、书源导入异常 JSON、音乐音源 JS 导入异常包均需运行时测试。
6. **布局（P1）**：小屏、字体缩放、横屏、键盘显示、深浅色切换与液态玻璃背景效果需要截图级验收。

## 结论

本轮确认 XML 资源结构正常，并修正工作副本的 Gradle Wrapper JAR 封装问题；但工程仍未通过完整构建。没有足够证据宣布“全软件无 Bug”。优先级应是恢复 Gradle 分发包可下载/可缓存的构建环境，再执行 `:app:compileDebugKotlin`、`assembleDebug`，然后按音乐、阅读器、视频、文件、小组件、天气、设置与日志逐项回归。
