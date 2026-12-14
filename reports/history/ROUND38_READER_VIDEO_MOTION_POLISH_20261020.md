# Round 38 — 阅读 / 影厅视觉动效成熟化

日期：2026-10-20

## 本轮实现

### 页面切换
- 阅读中心的书架、在线书库、本地导入、书源管理、阅读设置之间改为短时的横向位移 + 淡入淡出 + 极轻微缩放。
- 影厅首页、媒体库、搜索、我的等主区域采用独立的同类过渡，不共用音乐模块视觉主题。
- 两处转场读取应用的 `LocalMotionEnabled` / `LocalMotionScale`。用户关闭动效时使用无过渡切换；用户调节动效速度时，本模块跟随缩放时长。

### 阅读体验
- 阅读正文保持静止，避免大段文字随着动画位移，减少阅读干扰。
- 顶部工具栏、章节进度条和底部阅读工具条分别加入轻量的进入 / 退出过渡；点击正文进入沉浸阅读模式时，工具栏不再突然闪现或消失。
- 打开书籍时增加进度指示、主提示和辅助状态文案。关闭动效时不显示持续旋转的加载圈。
- 书架列表 / 网格的阅读进度填充从跳变改为短时平滑过渡。

### 视频影厅与播放器
- 海报增加轻量按压缩放反馈，保留原有点击和水波反馈；关闭动效后不再缩放。
- 播放进度在播放器的 500ms 状态更新之间进行短时插值，降低进度条视觉跳动。
- 定时器提示与错误 / 重试信息面板采用轻量进入 / 退出动效；状态内容和重试按钮作为一组展开，避免拆分闪动。
- 上述动效均读取全局动效开关和速度设置。没有新增常驻无限动画，尽量避免空闲时的无意义 GPU / CPU 消耗。

## 修改文件
- `app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- `tools/test_reader_video_motion.py`

## 回归结果
- `qf_quality_gate.py`：143/143 XML 通过；266 个 Kotlin 源文件静态扫描；71 个目的地声明；重复路由 0；未解析 Android 资源 0；错误 0、警告 0。
- 阅读 / 视频 UI：11/11。
- 自定义书源章节阅读流程：11/11。
- 安全回归：16/16。
- 视频播放器排版：12/12。
- 本轮动效回归：12/12。
- 综合回归记录见 `ROUND38_REGRESSION_SUMMARY_20261020.txt`。

这些属于离线静态 / 源码断言回归，不代表 Android 构建成功或已完成真机帧率测试。

## 编译状态与限制

执行了 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace`，但 Gradle Wrapper 在启动构建前需要下载 `gradle-8.11.1-all.zip`，当前环境无法解析 `mirrors.cloud.tencent.com`（`UnknownHostException`），因此 Kotlin 编译尚未运行。按项目既有约定，本轮没有更改 Gradle 镜像源，也没有声称通过了编译或真机测试。

本轮没有加入 AGSL / 持续流光等高频特效；Android 10 兼容性保持原有路径。120Hz 的实际表现仍须在可用构建环境和实体设备上验证，不能仅由源码断言保证。
