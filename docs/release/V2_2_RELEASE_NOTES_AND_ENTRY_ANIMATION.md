# 清风工具箱 v2.2 汇总更新与类原生启动动画

日期：2026-10-10

## 版本归档
- `versionName = 2.2`
- `versionCode = 4`
- 首条公告将音乐、阅读、视频、书源、组件、文件工具和既有体验改进归并为 v2.2 汇总更新；旧公告保留为历史记录，避免丢失变更背景。

## 本轮改动
- `AppVersion.kt`：更新首条 v2.2 总公告，汇总此前的音乐播放链/省流/歌词缓存、阅读本地与在线书库/书源导入、视频本地与在线视频/自定义 API、三模块独立 UI、小组件和文件工具等更新。
- `res/values/dimens.xml`：集中配置启动页 Logo、指标器和文字间距尺寸。
- `res/values/integers.xml`：集中配置启动页显示时长、淡入淡出与缩放动画时长。
- `MainActivity.kt`：启动页改为类原生简洁品牌入口：应用图标圆角容器、应用名称、简短副标题、轻量加载指示器；使用 Material 主题颜色，随浅色/深色主题适配。启动动画时序由资源值集中控制，后续调整不必改 Kotlin。

## 验证
- 142 个 Android XML 资源通过 XML 解析检查，0 解析错误。
- 执行 `./gradlew :app:compileDebugKotlin --no-daemon`，Gradle Wrapper 尝试访问项目原有 `https://mirrors.cloud.tencent.com/gradle/gradle-8.11.1-all.zip` 时因 `UnknownHostException` 失败，未进入 Kotlin 编译阶段。
- 未修改 Gradle 镜像源；未宣称编译成功；APK 和真机启动动画验收仍待可用网络/Android SDK 环境验证。
