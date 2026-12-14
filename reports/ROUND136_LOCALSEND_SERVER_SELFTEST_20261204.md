# Round136：LocalSend 接收端移植 + 底层回环自检 + EPUB 回退

日期：2026-12-04　基线：Round135（versionCode 6 / versionName 2.3.1）　本轮产出：versionCode 7 / versionName 2.3.2

## 结论

| 项目 | 结果 |
| --- | --- |
| 接收端移植 | 新增 `IncomingTransferManager` + `LocalSendServer`，端口/PIN/会话/token/大小与 SHA-256 校验全部按上游语义实现 |
| 真实 socket 验收 | `:localsend-core` 13/13 通过（新增 8 个服务端用例，含 chunked、截断、取消、PIN 401→200） |
| 全量测试 | 38/38 通过（app 19、reader-core 6、localsend-core 13） |
| APK | 220,506,521 字节，`com.toolbox.allinone` 7 / 2.3.2，minSdk 29 / targetSdk 35 / compileSdk 36 |
| 阅读器 | EPUB 完整渲染失败时回退到移植的 `EpubBook`，极端/加密 EPUB 也能读正文 |

## 一、接收端移植

上游 `mouse233/localsend-kotlin` 的 `server/LocalSendServer.kt` 基于 NanoHTTPD。本工程不引入额外 HTTP 框架，保留其路由与状态码语义，用自带的 HTTP/1.1 解析器承载：

- `GET /api/localsend/v2/info`：返回 `InfoResponse`（不含 port/protocol，符合 v2.2 §6.1）
- `POST /register`：`DeviceInfoPayload` 严格校验后回调，返回本机 info
- `POST /prepare-upload`：PIN 四态（NOT_REQUIRED / ACCEPTED / INVALID→401 / TOO_MANY→429），审批回调返回接受的文件 id，全部拒绝返回 204
- `POST /upload`：`sessionId` + `fileId` + 一次性 `token`，支持 `Content-Length` 与 `Transfer-Encoding: chunked`
- `POST /cancel`：注销会话并中断未完成写入

`IncomingTransferManager` 保留上游的会话白名单与完整性语义：

- 单文件 8 GiB / 单会话 32 GiB 上限，声明大小与实际字节不一致直接拒绝
- 请求体带 `sha256` 时校验摘要，不带则只校验大小
- token 只能用一次（`started` CAS），重复上传返回 403
- 会话 10 分钟无活动自动清理；`cancel` 后写入线程抛错并回 400（不能回 2xx，否则发送端会误判成功）

## 二、底层的本机回环自检

新增 `LanShareSelfTest`：在 App 内启动移植服务端（绑定 127.0.0.1，随机端口），用移植的 `LocalSendClient` 发 256 KB 随机数据，比对落盘文件的 SHA-256；再开 PIN=2468 重跑一遍，验证 401 后带 PIN 重试成功。

入口：文件快传 → 接收页 → “底层协议自检 · 运行”。结果直接显示链路状态、PIN 重试次数、耗时与吞吐。这样单机即可确认移植的客户端/服务端在真机（Android 运行时、OkHttp、文件系统）上确实跑通，不必等第二台设备。

## 三、阅读器回退

`ReaderLocalBookLoader.loadEpub` 先走原完整路径（保留图片、CSS、脚注锚点）；抛错时把 URI 落到缓存文件，交给移植的 `EpubBook.open` 解析 spine 与目录，输出纯文本 + 章节标题。仅失败时触发，正常书籍不会重复解包。

## 四、改动文件

- 新增 `localsend-core/src/main/java/com/toolbox/localsend/core/server/IncomingTransferManager.kt`
- 新增 `localsend-core/src/main/java/com/toolbox/localsend/core/server/LocalSendServer.kt`
- 新增 `localsend-core/src/test/java/com/toolbox/localsend/core/LocalSendServerTest.kt`（8 用例）
- 新增 `app/src/main/java/com/toolbox/allinone/filetools/LanShareSelfTest.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt`（接收页自检入口）
- 修改 `app/src/main/java/com/toolbox/allinone/reader/ReaderLocalBookLoader.kt`（EPUB 回退）
- 版本号提升到 7 / 2.3.2

## 五、风险与未做

- `LocalSendServer` 目前只绑定回环做自检，未替换 `LanShareService` 的 53317 服务端；两者同时监听会端口冲突，替换需要先决定是否放弃 TLS/断点续传
- 自检覆盖明文与 PIN 两条链路，未覆盖 chunked（chunked 由单测覆盖）与 8 GiB 边界
- 仍未双设备实测官方 LocalSend App 互通
