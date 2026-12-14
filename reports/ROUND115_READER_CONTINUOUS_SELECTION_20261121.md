# Round115 — 阅读器跨页连续选择与边缘自动滚动

日期：2026-11-21  
基线：`清风工具箱_v2.3_Round114_SAF图片授权_EPUB内部导航_纵向图文_20261121_src.tar.gz`  
范围：阅读页选区手势、Curl 互斥、选择几何、公告与测试；不修改书源执行、音乐/视频、YunX、LocalSend 或云枢传输。

## A. 视口级选择手势

此前长按拖动识别挂在单个 `ReaderPaginatedSurface` 的页项内部。固定分页换页或 `LazyColumn` item 被替换时，输入协程可能跟随子页面销毁，导致连续选择中断。本轮把 `detectDragGesturesAfterLongPress` 提升至 `ReaderScreen` 阅读视口层，并避免将 pointerInput key 绑定到当前页索引。

新增 `ReaderSelectionMath` 纯 Kotlin 工具，提供：

- 指针 Y 坐标越过当前 measured page 时，映射到相邻页并限制在整本当前章节的页面边界内。
- 统一使用章节 UTF-16 字符偏移合并选区，保留多 UTF-16 单元字形簇的完整范围。
- 根据视口边缘计算方向，以及按帧时长和屏幕密度限幅的纵向自动滚动步长。

## B. 纵向阅读连续扩选

在 `VERTICAL_SCROLL` 模式下，长按开始选区后，将指针拖至视口上下边缘，会启动一个 16ms 节奏的受限滚动循环。每次滚动后，重新读取 `LazyListState.layoutInfo.visibleItemsInfo`，由当前指针在视口中的位置解析实际可见页及页内坐标，再更新字符端点。抬起、取消、换书或选区失效时结束该循环。

修正页项工具栏呈现：同一时刻只在当前选区端点命中的页面显示复制/批注/扩展工具栏和批注列表，避免 LazyColumn 同时组合多个页面时重复叠加。

## C. 固定分页与 iOS Curl 连续扩选

固定分页、横向滑动及 iOS Curl 模式下，将选区拖至左右边缘并停留后，调用既有 `turnReaderPage` 路径翻页，等待目标页索引实际变化，再从目标页边缘延长选区。首尾页无可用目标时停止。

Curl 输入监听增加长按时间门控。即使 Compose 事件消费先后顺序不同，在普通 Curl Move 开始前识别长按选择意图，并取消尚未开始的 Curl 样本，避免选择手势被当作卷页。原有点击翻页、横向滑动和手动前/后一页扩展按钮保留。

## D. 公告与代码语法检查

更新应用公告、`CHANGELOG_v2.3.md` 和发布说明，标记 Round115 为最新源码进度，不改变应用版本号 `2.3 / versionCode 5`。

最终复核时发现 Round115 新公告正文曾包含物理换行打断普通 Kotlin 字符串字面量的风险。已改为 `\\n\\n` 转义形式，并使用 Kotlin 编译器配合最小 `android.content.SharedPreferences` 接口桩编译完整 `AppVersion.kt`，结果通过。该接口桩只验证该文件语法与局部类型，不代表 Android 工程编译。

## E. 验证结果

- Round115 阅读连续选择源码契约：20/20。
- `ReaderSelectionMath` Kotlin/JVM 编译与 smoke：19/19。
- `AppVersion.kt` + 最小 SharedPreferences 接口桩 Kotlin 编译：通过。
- Round114 SAF/纵向：24/24。
- Round113 HTML/EPUB：29/29；EPUB 2/3 ZIP 夹具：12/12。
- Round112 HTML 分页：39/39。
- Round111 阅读绘制：33/33。
- Round110 Curl 手势：16/16。
- Round109 书源：14/14。
- 阅读 Rhino / 音乐 QuickJS 隔离：10/10。
- 离线质量门禁：XML 151/151；Kotlin 源文件 453 个；80 个导航声明、重复路由 0；158 个资源引用、未解析 0；错误 0、警告 0。

Android `:app:compileDebugKotlin` 已再次执行，但 Gradle Wrapper 下载既有 `gradle-9.0.0-all.zip` 时遭遇 `mirrors.cloud.tencent.com` DNS `UnknownHostException`，在 Gradle 启动之前失败。没有 APK，也没有 Android 真机手势/视觉/性能验收。没有修改 Gradle 镜像。

## F. 明确未完成

- 尚无 Android 系统级文本选择手柄与跨章节连续选择。
- 本轮的边缘滚动/翻页在源码与数学核心层已接入，仍需真机验证 Compose pointer dispatch、设备密度、OEM 长按行为、Curl 动画连续性及手感。
- 本轮没有推进书源重构第二轮；登录型书源、Cookie 刷新、动态请求和可视化规则编辑器仍待后续单独开发。
- 阅读仍使用 Rhino；音乐取链继续使用 QuickJS；两者保持隔离。
- 未新增下载 URL 直链加密、未迁移旧下载任务、未修改下载 URL 字段结构；未更改 Gradle 镜像。
