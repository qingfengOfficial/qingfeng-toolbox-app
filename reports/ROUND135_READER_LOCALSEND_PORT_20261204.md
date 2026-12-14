# Round135：阅读器与文件传输底层上游移植

日期：2026-12-04　基线：Round134（versionCode 5 / versionName 2.3，APK 221 MB）　本轮产出：versionCode 6 / versionName 2.3.1

## 1. 结论

本轮把“自研/半移植”的两条底层链路换成了**有上游出处、可单测**的移植模块：

| 链路 | 新增模块 | 上游 | 许可 | 验证 |
|---|---|---|---|---|
| 本地书解析（TXT 分章 / EPUB 目录） | `:reader-core` | `dlgt7/legado`（Legado 社区 fork） | GPL-3.0 | JVM 单测 6/6 |
| LocalSend v2.2 协议 | `:localsend-core` | `mouse233/localsend-kotlin` | Apache-2.0 | JVM 单测 5/5（真实 socket） |

`:app:assembleDebug` 通过，`:app:testDebugUnitTest` 19/19，两个新模块单测 11/11，合计 30/30。
APK 220,424,601 字节（约 210 MiB），包名 `com.toolbox.allinone`，versionCode 6 / versionName 2.3.1。
（首次构建 228 MB 是因为 gson 同时以本地 jar 与 Maven 依赖各打进一份 dex，修正后回落到 220 MB。）

## 2. 为什么不直接搬官方仓库

- 官方 `gedoor/legado` 仓库已被清空，只剩版权公告；只能从社区 fork 取源码，本轮用 `dlgt7/legado`。
- 官方 LocalSend 是 Flutter + Rust（`packages/core`），本机 `cargo`/NDK 均不可用，无法编出 Android JNI 库；且工程既有约定不引入 Flutter AAR。
- 因此阅读器走 Legado 的 Kotlin 源码，传输走第三方**原生 Kotlin** 的 LocalSend 客户端源码 `mouse233/localsend-kotlin`（非官方仓库，协议主流程对齐 v2.2）。

## 3. `:reader-core` 移植内容

目录：`reader-core/src/main/java/com/toolbox/reader/core/`

- `TxtChapterDetector`：复刻 `io.legado.app.model.localBook.TextFile`：
  - `chooseRule` 按“有效标题数”给每条规则打分（相邻标题间距 > 1000 字符才计数），与上游一致；
  - `analyze` 生成 `start`（含标题行）/`end`（下一章起点）字符区间，首段非空时补“前言”；
  - 超过 `maxChapterChars` 时按换行拆分并加 `(n)` 后缀；无规则命中时按 10 KB 固定块兜底。
- `TocRule` + `LegadoTocRules` + `reader/txt_toc_rules.json`：直接使用上游 `assets/defaultData/txtTocRule.json` 的 26 条规则，
  用资源文件而不是硬编码，避免 `$`/反斜杠转义抄错；只使用 `enable=true` 的规则（与 Legado 的 Dao 查询一致）。
- `EpubBook`：Zip + `META-INF/container.xml` + OPF 解析，取 `dc:title/creator/description`、manifest、spine、`spine@toc`；
  目录优先 NCX，其次 EPUB3 nav，最后按 spine 兜底；正文按 `#fragment` 截取（`pruneBefore`/`pruneFrom`）。
  限制单条 8 MB，避免 zip 炸弹。
- `EpubTocParser`：NCX / nav 的纯字符串解析，供**已在内存持有条目**的宿主复用（`ReaderLocalBookLoader` 用它拿标题，不解包到临时文件）。
- `BookCharsetProbe`：BOM → UTF-16 零字节特征 → 严格 UTF-8 → GB18030，替代上游对 icu4j 的依赖。

与上游的有意差异：去掉 Room（`appDb`）、`AppConfig`、`BookHelp`、epublib、`AppLog`；不复制 UI 与缓存清理逻辑。

## 4. `:localsend-core` 移植内容

目录：`localsend-core/src/main/java/com/toolbox/localsend/core/`

- `protocol/LocalSendProtocol`：v2.2 端口 53317、组播 `224.0.0.167`、`/info`、`/register`、`/prepare-upload`、`/upload`、`/cancel` 与查询参数名。
- `model/*`：`DeviceInfo`、`DeviceInfoPayload`（全字段可空 + `toDeviceInfo()` 一次性校验，规避 Gson 绕过 Kotlin 非空）、
  `InfoResponse`、`RegisterResponse`、`RemoteDevice`、`SendFile/FileDto`、`PrepareUploadRequest/Response`、`PrepareResult`。
- `json/LocalSendJson`：统一 Gson 实例；`parseDevice` 校验端口范围、alias/fingerprint 非空。
- `security/PinAuthenticator`：`MAX_FAILED_ATTEMPTS=3`，`NOT_REQUIRED/ACCEPTED/INVALID/TOO_MANY_ATTEMPTS` 与上游一致；附 SHA-256 指纹规整工具。
- `client/LocalSendClient`：`info/register/prepare/upload/cancel/send` 完整状态机：
  - `prepare` 处理 200/204（纯文本消息）/401（要 PIN）/429（锁死）四态；
  - `send` 在 401 时回调 `onPinRequired`，最多 3 次；只上传对方接受的文件，逐个带 `token`；
  - `ProgressRequestBody` 按 16 KB 分块上报进度，`SendFile.openStream()` 每次开新流，便于重试。
- 未移植：NanoHTTPD 接收端、Activity/RecyclerView UI、设置项、接收历史——接收侧仍由 `LanShareService` 承担。

## 5. 宿主接入（实际改动的文件）

1. `settings.gradle.kts`：`include(":reader-core", ":localsend-core")`。
2. `app/build.gradle.kts`：依赖两个模块；`libs` 中排除 `gson-*.jar` 并改用 Maven `gson:2.10.1`
   （否则 `mergeExtDexDebug` 报 `com.google.gson.ExclusionStrategy is defined multiple times`）。
3. `ReaderScreen.kt`：目录面板的章节来源从单条正则（`第 X 章|序章|楔子|…`，上限 300）换成：
   - EPUB：`LocalBookContent.chapterTitles`（NCX/nav）按顺序在正文中定位锚点，定位失败回退规则识别；
   - 本地 TXT：`TxtChapterDetector.detect(textContent, ReaderCore.tocRules(context))`，上限 2000。
4. `ReaderLocalBookLoader.kt`：EPUB 解包时保留 `.ncx`；用 `EpubTocParser` 解析 NCX/nav 得到真实章节标题；
   `LocalBookContent` 新增 `chapterTitles: List<String>`。
5. `LanShareService.kt`：端口、组播地址、`/register`、`/info`、`/prepare-upload`、`/upload`、`/cancel` 路径改用 `LocalSendProtocol`；
   `handleAnnouncement` 在原有过滤后追加 `LocalSendJson.parseDevice(text) == null → return`，非法载荷不再进入建连流程。

## 6. 验证记录

```
:reader-core:testDebugUnitTest     6 tests, 0 failures
:localsend-core:testDebugUnitTest  5 tests, 0 failures
:app:testDebugUnitTest            19 tests, 0 failures
:app:assembleDebug                BUILD SUCCESSFUL
aapt2 badging: com.toolbox.allinone versionCode=6 versionName=2.3.1 minSdk=29 targetSdk=35
APK 内容: assets/reader/txt_toc_rules.json 已打包
```

测试覆盖点：

- TXT：中文常规章节标题识别、章节区间连续且覆盖全文、无标题时固定块兜底、UTF-8/GBK/BOM 编码探测。
- EPUB：OPF 元数据、NCX 目录、`#fragment` 起始截取（不含锚点前内容）、EPUB3 nav 解析。
- LocalSend：PIN 判定边界、JSON 字段名与非法载荷拒绝、`prepare → upload` 真实 socket 往返（32 KB 载荷逐字节比对、token/sessionId 查询参数）、
  401 后带 PIN 重试、403 拒绝时错误信息包含状态码。

## 7. 未做 / 风险

- **未上真机**：本轮没有安装 APK，也没有做“打开 TXT/EPUB 看目录、跳章”与“两台设备互传”的实机验收。
- **接收端未换**：`LanShareService` 仍是自有 Socket 服务端，`localsend-core` 只移植了客户端与协议常量；服务端换 NanoHTTPD 需要单独一轮。
- **UI 发送未切**：`FileShareScreen` 仍走 `LanShareService.sendFiles*`（含 QF 断点续传）；`LocalSendClient` 目前作为经过测试的底层能力就绪，未替换入口。
- **EPUB 未换解析器**：`ReaderLocalBookLoader.loadEpub` 仍自行解包并拼 pagination HTML（图片/CSS 改写依赖该流程），
  只把“目录标题”换成移植实现；`EpubBook.chapterText` 尚未接入阅读主链路。
- **GPL 组合分发**：`reader-core` 为 GPL-3.0，工程根为 AGPL-3.0；源码随包保留许可文本，对外分发前需法务复核。
- 未跑 `:app:lintDebug`、未出 release 包、未处理 APK 体积（218 MiB）。

## 8. 下一轮建议（按收益排序）

1. 真机验收：TXT（大文件/GBK）、EPUB（NCX 与 nav 各一本）、目录跳章、阅读进度恢复。
2. 把 EPUB 正文改为 `EpubBook` 逐章读取（先按章缓存到 `cacheDir`），去掉“整本拼 HTML”的内存峰值。
3. 用 `LocalSendClient` 替换 `uploadOne` 的标准直传分支（保留 QF Resume 仅作加速），双设备对传回归后再删旧实现。
4. 接收端抽 `LocalSendServer`（NanoHTTPD 或现有 Socket）到 `localsend-core`，让协议与传输彻底同源。
