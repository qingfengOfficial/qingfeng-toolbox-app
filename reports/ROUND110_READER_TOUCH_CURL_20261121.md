# Round110 — Legado iOS Curl 实时手势接入与阅读回归

日期：2026-11-21  
基线：`清风工具箱_v2.3_Legado阅读与书源重构_Round109_20261121_src.tar.gz`  
参考：用户上传 `legado-with-MD3-main.zip`

## 本轮目标

继续实现 Round109 已列出的下一项：把 Legado iOS Curl 的手势识别从点击自动动画扩展为手指拖动，并保护现有书源运行链路不回归。本轮不把未完成的 `ReaderCanvasSurface` 全量迁移、富文本图片/批注或 Android 真机验收宣称为完成。

## A. 实时拖动翻页接入

### 改动文件

- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderCurlTouchGate.kt`（新增）
- `app/src/main/java/io/legado/app/feature/reader/components/ioscurl/IosCurlTurn.kt`

### 行为

- `ReaderScreen` 在 `IOS_CURL` 模式下通过 Compose `awaitEachGesture`、`awaitFirstDown` 和 `awaitPointerEvent` 取得手指触点、位置与事件时间。
- Down、Move、Up、Cancel 都带同一个实际 Compose pointer ID；修复此前 Down 固定传 pointer `0`，后续 Move/Up 却传实际 pointer ID 的不匹配。
- 将事件喂给 Legado 原版 `CurlPan`，只有 recognizer 给出方向后才调用 `IosCurlTurn.begin(automatic=false)`。
- 拖动阶段调用原版 `CurlControl.update`，松手后由原版 `CurlNavigation.end` 的方向与速度建议决定提交还是回弹。
- `settle()` 完成后且目标页仍存在，才提交 `currentPaginatedPageIndex`；目标页在触摸过程中失效时不提交。
- 新增水平主轴门控：识别前只有水平位移大于垂直位移时才把移动样本交给横向 Curl，避免纵向主导斜划被错误识别成横向翻页；识别后持续交付样本，确保可以自然回弹/完成。
- 当前页没有上一页/下一页时，recognizer 入口分别关闭对应方向；仍保留点击热区在章节边界触发清风既有章节导航。
- 第二根手指介入时取消本次拖动并回弹。
- Compose pointer coroutine 被取消时，在 `finally` 内触发取消回弹事务，防止视图 detach/recompose 后停留在半卷状态。
- iOS Curl 提示改为“拖动页面边缘或点击翻页”。原有左右点击热区和中心区域显示/隐藏工具栏继续保留。

### 生命周期修复

`IosCurlTurn.begin()` 需要在重建动画状态前暂存当前触点锚点和 recognizer；否则 reset 清理旧手势时会把刚识别到的手指位置一起清掉。本轮先保存锚点与活动 pan，再 reset 并恢复本次 pan。

`IosCurlTurn.reset()` 现在清理过期 `pan`、`sample`、自动模式和 renderer-ready 标记，避免旧事件在新手势/章节切换后继续参与识别。

## B. 书源回归保护

本轮没有再改书源运行行为，避免手势专项混入源规则变化。重新运行 Round109 已完成的书源回归：

- 旧版、新版 Legado BookSource/SourceAnalyzer 规范化。
- 原始 JSON 和未知字段保留。
- 宽容导入、重复源处理。
- 自定义搜索、发现、目录、章节、整本书读取链路。
- 搜索请求 GET/POST、headers、body 选项。
- Reader 专属 Rhino source/book session、Cookie namespace 与跨阶段 `java.put/get`。
- Reader Rhino 与音乐 QuickJS 分离。

共 78 项书源与边界断言通过。本轮未做真实第三方站点的网络在线全量验证，因此不声称所有外部书源都可用。

## C. 测试结果

| 检查 | 结果 | 说明 |
|---|---:|---|
| 书源与运行时回归 | 78/78 | 7 组既有回归脚本 |
| Curl 接线静态检查 | 16/16 | 真实 pointer ID、手动 begin/release、回弹、边界、双指、取消 |
| CurlPan 手势 smoke | 10/10 | NEXT/PREVIOUS、释放方向、不可用页、pointer ID、斜向门控、取消 |
| `IosCurlTurn` + Legado Curl 核心编译 | 通过 | Kotlin/JVM；使用最小 Compose Runtime 与 coroutine shims，不等于 Android 工程编译 |
| ReaderScreen Kotlin parser phase | 未见语法错误 | 未提供 Android/Compose classpath，因此不是完整类型检查 |
| Android `:app:compileDebugKotlin` | 未完成 | Gradle Wrapper 下载 Gradle 9.0.0-all.zip 时 DNS 失败，未进入 Gradle 启动 |

### Android 构建阻断

实际执行：

```text
./gradlew :app:compileDebugKotlin --no-daemon
```

Wrapper 在下载既有 `https://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip` 时抛出：

```text
java.net.UnknownHostException: mirrors.cloud.tencent.com
```

没有 Android APK，也没有模拟器/真机触摸、GPU、帧率、内存测试结果。

## D. 保持不变

- 不新增网盘下载直链字段加密，不增加旧下载任务加密迁移。
- 不修改 YunX、LocalSend 清风快传、云枢局域网共享代码与数据库。
- 不改变书源原始 JSON 存储；Reader 继续使用 Rhino，音乐继续 QuickJS。
- 不修改 Gradle Wrapper 镜像 URL。
- 保留 Legado iOS Curl 原版 GLES 与 Canvas renderer；两个文件仍与用户上传源码 SHA-256 一致。

## E. 尚未完成

- 完整移植 Legado `ReaderCanvasSurface` 的富文本、图片、背景图、页眉页脚、书签徽章、选区和批注。
- 对实际 Android 设备验证手指拖角的手感、取消时序、快速连续翻页、不同 GPU/API level 与内存峰值。
- 继续逐项验证旧版书源中的更多动态脚本、登录/验证码页面、Cookie 刷新、请求编码与不同站点的真实响应。

Round110 完成的是实时 Curl 手势输入与事务回收，不是最终阅读器发布版。

## F. 公告更新补充（2026-11-21）

- 更新 `AppVersion.ANNOUNCEMENTS`，新增 Round110 最新应用内公告；首页版本公告与设置页公告历史会读取同一列表。
- 同步更新 `AppVersion.ANNOUNCEMENT_ID`、标题和摘要，使启动时的未读公告候选与最新公告保持一致。
- 更新 `CHANGELOG_v2.3.md`、`docs/release/RELEASE_NOTES_v2.3.md`，新增 `reports/ROUND110_UPDATE_NOTICE_20261121.md`。
- 公告明确说明本轮不新增下载直链加密、不执行旧下载任务加密迁移、不改变下载 URL 字段结构；应用版本仍为 v2.3 / versionCode 5。
- 公告验证状态如实列出：独立核心和静态测试通过，但 Android 全工程编译、APK 和真机验收仍未完成。
- 公告更新后回归：Round110 Curl 16/16、Round109 书源 14/14、阅读/音乐边界 10/10；离线质量门禁 XML 151/151、Kotlin 447 个文件扫描、路由重复 0、资源引用错误 0。
