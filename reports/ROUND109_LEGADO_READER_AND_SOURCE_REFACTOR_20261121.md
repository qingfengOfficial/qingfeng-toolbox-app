# Round109 — Legado 阅读器与书源重构第二阶段

日期：2026-11-21  
基线：Round108 `清风工具箱_v2.3_Legado阅读重构_Round108_20261121_src.tar.gz`  
参考源码：用户上传的 `legado-with-MD3-main.zip`

## 本轮目标

继续以 Legado MD3 上游成熟实现为基础完善阅读器，同时重构旧版/新版 Legado 书源的统一运行适配。保留清风原有书架、书源库、阅读进度和 Rhino 会话；不重写音乐取链，也不修改 YunX 下载数据。

## A. 书源运行时重构

新增 `ReaderLegadoBookSourceAdapter`，运行时优先调用上游 `BookSource.fromJson`（其兼容路径使用上游 `SourceAnalyzer` 的旧格式映射），再生成独立的规范化运行 JSON：

- 兼容传统 `ruleSearchUrl`、`ruleSearchList`、`ruleFindUrl`、`ruleChapterList`、`ruleBookContent` 等旧字段。
- 规范化搜索、发现、书籍信息、目录和正文五组规则。
- 搜索、发现、目录、章节正文和整本书加载统一读取这份运行配置。
- 发现页兼容 JSON 数组、JSON 对象、传统多行 `分类::URL` 和 Rhino 脚本动态生成结果。
- 书源动态 `header` 规则走 Reader 专属 Rhino 引擎；未接入音乐 QuickJS。
- 原始书源 JSON 不被规范化结果覆盖，保留未知字段；导入依旧宽容，不因解析不完整直接拒绝保存。

验证：Round109 source refactor 14/14；书源导入兼容 11/11；自定义源阅读流程 11/11；Reader Rhino 生命周期 10/10；搜索请求选项 11/11；跨阶段 JS 会话 11/11；阅读/音乐隔离 10/10。

## B. iOS Curl 页面翻页接入

从用户上传的 Legado MD3 源码复用：

- `core/transition/ioscurl` 下 21 个 Kotlin 几何、手势、控制、布局、网格和 draw packet 文件。
- `IosCurlTurn` 翻页控制器。
- `IosCurlPageStack` 页面快照与动画栈。
- `IosCurlRenderer` GLES 渲染器和 `IosCurlCanvasRenderer` Android 14+ Canvas Mesh 快速路径。

清风适配层：

- `ReaderIosCurlPaginatedSurface` 将清风 measured `ReaderPage` 列表组织为上游 `ReaderPageWindow`。
- `ReaderIosCurlSnapshots` 提供三页上限的 LRU 位图快照池和 Compose GraphicsLayer 记录层。
- `ReaderScreen` 新增 `IOS_CURL` 阅读偏好，设置页显示“仿真翻页”。左右点击区域触发上游自动 Curl 动画，动画完成后才提交新页索引。
- 内容、章节、字体、排版或视口变化时取消过期翻页事务。
- 渲染器失败或页面快照不可用时，按上游实现退回记录层/位图快照，不把页面留白。
- 页面栈日志桥接到 Toolbox `ReaderLog`，不增加 Timber 依赖。

验证：iOS Curl 集成静态检查 17/17；独立 Kotlin/JVM 几何与网格 smoke 8 组方向/绑定组合通过。

### 当前边界

- 目前接入的是点击触发的自动仿真折页，不是手指拖角实时卷页；上游手势控制方法尚未全部连到清风触摸输入。
- 阅读正文使用 Round108 已接入的 measured-page 文字绘制宿主。没有整体移植 Legado 完整 `ReaderCanvasSurface` 的图片、富文本、选区手柄、批注、页眉页脚和装饰。
- 本轮没有进行 Android 真机动画验收，因此不同 GPU/API level 的帧率、纹理兼容性和长时间内存表现尚待设备验证。

## C. 许可证

- Legado 应用层代码保留 GPL-3.0 许可说明和上游来源记录。
- `core/transition/ioscurl` 几何包保留其独立 MIT 许可证文件 `licenses/Legado/iOSCurl/LICENSE.txt`。
- 不包含用户上传压缩包内的签名 JKS 或 Google Services 配置。

## D. 明确保持不变

- 不新增下载直链字段加密。
- 不增加旧下载任务加密迁移。
- 不改 YunX 下载任务数据库结构。
- 不改音乐 QuickJS，也不把阅读书源 Rhino 并入音乐执行环境。
- 不改 Gradle 镜像地址。

## E. 编译状态

执行 `./gradlew :app:compileDebugKotlin --no-daemon`。Gradle Wrapper 尝试下载既有配置的 `gradle-9.0.0-all.zip` 时遇到 `java.net.UnknownHostException: mirrors.cloud.tencent.com`，未进入 Gradle 启动与 Android Kotlin/Compose 编译阶段。因此本轮没有 Android APK，也没有宣称全工程编译或真机测试通过。

详细测试：
- `ROUND109_READER_SOURCE_AND_CURL_TESTS_20261121.txt`
- `ROUND109_IOS_CURL_GEOMETRY_SMOKE_20261121.txt`
- `ROUND109_GRADLE_COMPILE_20261121.log`
- `ROUND109_STATIC_CHECKS_20261121.txt`
