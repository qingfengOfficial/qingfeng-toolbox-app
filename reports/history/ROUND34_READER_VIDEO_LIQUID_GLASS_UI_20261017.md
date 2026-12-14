# 清风工具箱 v2.2 — 阅读 / 视频液态玻璃导航与排版精修

日期：2026-10-17

## 本轮完成

### 独立主题 + 统一胶囊结构

- 新增 `FeatureLiquidGlassCapsuleNav.kt`，为阅读中心和视频中心提供悬浮液态玻璃胶囊导航：圆角裁切、渐变玻璃底、高光描边、柔和投影、Haze 模糊接入、弹性选中指示器与选中语义。
- 导航胶囊按屏幕宽度自适应，宽度限制在 260–420dp；自身拥有圆角玻璃表面，不绘制全宽底色或矩形分隔条，避免出现胶囊外的白块/灰框。
- 阅读与视频共享的是导航几何和动效，不共享主题状态：阅读继续使用暖纸色 / 墨色的 `readerColorScheme`，视频继续使用影院蓝紫色 `videoColorScheme`。导航组件直接读取各自页面内的 `MaterialTheme.colorScheme`，不读取 `MusicThemeState`，也不修改全局主题偏好。
- 阅读中心导航保留「书架 / 在线 / 导入 / 书源 / 设置」五个入口；视频中心保留「首页 / 媒体库 / 搜索 / 我的」四个入口。视频的底部栏不再绘制全宽不透明底板和横向分割线。

### 阅读排版与页面切换

- 书架排序工具区改为水平可滚动的操作行，保留作品数量、四种排序和网格/列表切换，避免小屏幕上按钮挤压、溢出或互相覆盖。
- 阅读中心的书架、在线书库、本地导入、书源管理和阅读设置切换增加轻量淡入淡出过渡，减轻内容瞬间替换带来的跳变。
- 保留各阅读列表底部的安全留白，确保浮动胶囊不遮挡最后一张书卡或设置项。

### 视频布局与导航

- 视频底部导航改为居中悬浮胶囊，外围容器透明，仅预留导航栏安全区与间距；原来的全宽背景色和顶部分隔线已移除。
- 视频导航选中状态采用视频当前影院主题色，因此不会继承阅读的棕金色，也不会跟随音乐模块的独立主题设置。
- 保留视频播放器沉浸式页面不显示中心底部导航的既有逻辑；本次只调整视频中心导航，不改变媒体播放与来源请求逻辑。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/ui/FeatureLiquidGlassCapsuleNav.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`

## 检查情况

- `python3 tools/qf_quality_gate.py`：通过。143/143 XML 可解析，266 个 Kotlin 源文件扫描，重复路由 0、未解析资源引用 0，静态错误/警告均为 0。
- `python3 tools/qf_security_regression_check.py`：16/16 源码级回归断言通过。
- 对三个修改后的 Kotlin 文件运行本地 `kotlinc` 语法探测，未发现 `expecting`、缺少右括号/花括号等语法诊断；由于没有 Android/Compose 依赖 classpath，该探测不等于 Kotlin 类型编译。
- `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace`：被阻断在 Gradle Wrapper 下载阶段，既有地址 `mirrors.cloud.tencent.com` 返回 `UnknownHostException`，未进入 Kotlin 编译。本轮没有改动 Gradle 镜像源；当前容器也没有配置 Android SDK，未能生成 APK 或进行真机截图验收。

## 需要设备回归

1. 在浅色 / 深色主题、Android 10 与 Android 12+ 上检查玻璃透明度与背景模糊效果；Android 10 以半透明渐变和高光作为降级表现。
2. 在 320dp 左右的小屏测试阅读书架排序区横向滚动、五标签胶囊间距和系统手势导航安全区。
3. 验证视频首页、媒体库、搜索、我的之间的选中胶囊动画，并确认播放器沉浸模式没有重新出现底部导航。
