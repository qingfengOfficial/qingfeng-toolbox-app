# 清风工具箱 v2.2：音乐风格胶囊导航与模块主题隔离

## 本轮修改
- 新增 `ModuleCapsuleNavBar`，为阅读与视频模块提供与音乐相近的胶囊形态、滑动选中指示和轻量弹簧动画。
- 组件只负责导航几何与交互，颜色由调用模块显式传入；不读取 `MusicThemeState`，不共享音乐主题状态、主题色或深浅色配置。
- 阅读导航使用独立暖纸色方案；视频导航使用独立影院深色/暖红方案；音乐导航及其原主题逻辑保持原样。
- 阅读和视频各自保留独立 Tab 数据与选择回调；没有合并三个模块的内容页或业务状态。
- 未修改 Gradle 镜像源。

## 检查
- XML 静态解析：144 个文件，0 个解析错误。
- 已尝试 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace`，但 Gradle Wrapper 因网络 DNS 无法解析 `mirrors.cloud.tencent.com`，无法下载 Gradle 8.11.1，因此本轮未能完成 Kotlin 编译验证，也未生成 APK。
- 请在可访问项目原 Gradle 镜像的环境中运行 `./gradlew :app:compileDebugKotlin` 并在设备上检查导航遮挡、横竖屏与深浅色表现。
