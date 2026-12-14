# Round111 — Legado 阅读绘制体系第一轮

日期：2026-11-21  
基线：`清风工具箱_v2.3_Round110_公告更新_20261121_src.tar.gz`  
参考：用户此前上传的 `legado-with-MD3-main.zip`（Legado GPL-3.0）

## 本轮目标

按用户确认的顺序，进入第一阶段“完成 Legado 阅读器绘制体系”。本轮实际推进的是清风 measured-page 绘制宿主的第一轮适配，不声称已经完整移植上游 `ReaderCanvasSurface`，也没有把跨页选区或全部 HTML 转换链路标为完成。

## A. 分页绘制宿主

主要文件：

- `app/src/main/java/com/toolbox/allinone/reader/ReaderPaginatedSurface.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderIosCurlPaginatedSurface.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`

### 已接入的模型绘制能力

- `ReaderElement.Image` 使用 Coil 异步加载；支持网络、`content://`、`file://` 和本地路径输入，按测量框、行内图比例或原图比例布局。
- 正文样式绘制加入字体路径/字体族、字重、斜体、线性文本、阴影、删除线、原生下划线、自定义下划线、背景色、圆角边框和 HTML mark 背景。
- 文字背景图片以 Coil 解码成软件 Bitmap，按上游 `ReaderNineSliceLayout` 绘制九宫格；另外接入居中缩放、裁剪和 `BitmapShader` 平铺策略，绘制时按 measured content/frame 矩形裁切。
- 自定义下划线模式 1–7 均有绘制分支；模式 5 当前是直线回退，不是完整 SVG path 渲染。
- Ruby 注音、强调线/强调样式、搜索命中高亮与页面元素已有 selected 状态得到绘制。
- `Review`、`Action`、`RoleCast`、`BgmScene`、`Spacer`、`ParagraphMarker`、`Rule` 等页面元素增加显示路径。
- 页面内容 Canvas 按 measured viewport 裁剪；页眉、页脚、提示文字、电量外框/经典电池、分隔线与书签徽章在内容区之外绘制。
- Curl 页面栈继续复用同一个 `ReaderPaginatedSurface`，所以当前绘制层会进入 Curl 页面快照；本机批注增加或删除后，Curl 快照 revision 会变化，避免旧缓存继续显示旧批注。

## B. 当前页文字选择与复制

- 接入 Compose 长按拖动识别；将命中 glyph 的 `chapterPosition` 映射为 Legado 章节 UTF-16 字符偏移。
- 选区会合并当前 measured page 内多个 glyph 的文本，显示浮动操作条，支持复制和转为批注。
- 选区高亮背景在 glyph 绘制之前绘制，修正旧实现中选区背景绘制于文字之上、可能遮住字形的问题。Curl 外层识别到内层选区消费事件后会放弃本次翻页与热区点击，并重置尚未开始的 CurlPan，避免一次长按拖选同时触发折页。
- 当前选择范围限定在正在显示的单页，没有跨页保持锚点，也没有上游完整左右选择手柄/逐字拖动控制点；不是完整的全章节选择系统。

## C. 本机批注

新增：

- `app/src/main/java/com/toolbox/allinone/reader/ReaderAnnotationStore.kt`

功能：

- 以书籍 URI 的 SHA-256 摘要派生 SharedPreferences 命名空间，数据按书籍、章节隔离。
- 保存批注 ID、章节、UTF-16 起止偏移、引用原文、备注和创建时间；每本书最多保留 2,000 条，备注最多 2,000 字符。
- 选中文字后可以输入备注保存；正文对应 glyph 会显示浅色标记/下划线；批注列表支持查看引用和备注并删除。
- 存储使用应用私有 `SharedPreferences` JSON，文本本身是普通明文，不做加密、不联网、不云同步。

尚不支持已保存批注的原地编辑、批注导出/导入、跨章节批注全局管理或与书源服务器同步。

## D. 当前未完整接入的部分

这些项目本轮明确没有标记为完成：

1. **HTML 到分页元素的端到端链路**：绘制层可以绘制其 `ReaderPage` 模型已表达的图片、文字样式和装饰；当前清风 `ReaderLegadoPagination` 仍以章节纯文本适配为主，并未把 Legado 完整 HTML/富文本解析、图片请求、CSS 样式、链接、Ruby 与页面绘制完整串接起来。因此不能声称所有在线书源富文本会自动呈现。
2. **图片细节和点击行为**：图片元素可显示，但链接/点击 action 尚未完整接入阅读交互；页面背景图片与部分装饰图片暂时没有统一缓存策略和像素级性能验收。
3. **完整选择系统**：暂限当前页，没有跨页选区、系统级拖动手柄、跨章节复制和全部触摸冲突检查。
4. **完整批注系统**：已有本机保存、展示、高亮和删除；编辑、导出、搜索、分类和云同步未实现。
5. **装饰细节一致性**：页眉页脚与书签徽章已绘制基础模型；全部上游 tip visual、书签自定义图占位时序和像素级布局仍需逐项对照。NinePatch 与平铺虽已接入对应绘制分支，尚无 Android 设备视觉验收。
6. **性能验证**：尚未在真机测量大量图片、长章节、高亮密集页面及 Curl 多页快照下的帧率、内存峰值和图片加载抖动。

## E. 验证结果

| 检查项 | 结果 | 说明 |
|---|---:|---|
| Round111 绘制/选区/批注契约 | 33/33 | 图片、样式、装饰、选区、存储、删除及 Curl 快照失效静态断言 |
| Round110 Curl 手势接线 | 16/16 | 原实时手势输入与边界保护回归 |
| Round109 书源重构 | 14/14 | 规则映射、发现页、运行配置与动态请求边界 |
| 阅读/音乐运行时隔离 | 10/10 | 阅读 Rhino 与音乐 QuickJS 边界 |
| 离线质量门禁 | 通过 | XML 151/151；Kotlin 448 文件扫描；重复导航路由 0；未解析资源 0；errors 0 / warnings 0 |
| ReaderPage / NineSlice 模型 JVM 编译 | 通过 | Kotlin/JVM；使用最小 Compose `@Stable` 标注桩，仅验证平台无关模型和九宫格几何，不代表 Android 构建 |
| Annotation Store JVM 编译 | 通过 | Kotlin/JVM；使用最小 Android Context/SharedPreferences 与 JSON API 桩，验证存储类签名/类型，不是设备存储测试 |
| Kotlin parser-only 检查 | 未见语法诊断 | 单独调用 kotlinc 时缺 Android/Compose/Coil 及项目 classpath，产生大量 unresolved reference；仅说明未检测到 parser syntax error，不是类型检查或编译通过 |
| Android `:app:compileDebugKotlin` | 未完成 | Wrapper 下载 Gradle 分发包时 DNS 失败，未进入 Gradle 启动 |
| APK / 真机测试 | 未执行 | 当前没有 Android 编译产物和可用设备运行结果 |

Android 编译实际命令：

```text
./gradlew :app:compileDebugKotlin --offline --no-daemon
```

实际失败位置为 Wrapper 下载既有分发包：

```text
https://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip
java.net.UnknownHostException: mirrors.cloud.tencent.com
```

这不是 Kotlin 编译通过或失败的结果；Gradle 本身尚未启动。没有 APK，也没有设备侧图像、选择、批注、Curl 和性能验收。

## F. 保持不变

- 阅读书源仍由 Rhino 运行；音乐取链仍由 QuickJS 运行，两者不混用。
- 本轮没有修改 YunX、清风快传、云枢局域网共享和相关数据库。
- 不新增下载 URL 直链字段加密，不迁移旧下载任务，不改变下载 URL 字段结构。
- Gradle Wrapper distribution URL 保持项目原值，未更换镜像源。
- 应用版本仍为 v2.3 / versionCode 5；本轮源码公告与 changelog 更新不代表商店发布。

## G. 本轮交付与下一步

本轮交付为阅读绘制/选择/批注的第一轮适配。下一轮优先完成：

1. 把 Legado HTML/富文本解析产物转为 `ReaderMeasuredBlock/InlineItem`，使图片、链接、CSS 样式、Ruby 和段落装饰真正进入分页器，而不只停留在可绘制模型层。
2. 增加跨页选择锚点与批注编辑/导出，再做长章节和图片页性能回归。
3. 对背景图四种 fit、`.9.png` 切线、图片异步加载与 Curl 三页快照进行 Android 真机视觉/性能验证。

Round111 是阶段性增量，不是最终完整阅读器发布版。
