# Round228 · 文件快传底层替换为 FastShare v1 直连协议

日期：2026-12-10  
基线：Round227（`2.3 / versionCode 93`，包名 `com.toolbox.allinone`）  
范围：只替换文件快传的局域网协议与实现，不改音乐、阅读、视频、云枢和 YunX 业务。

## 1. 为什么换、换成什么

用户要求不再使用 LocalSend，改从 GitHub 找另一套开源文件快传并移植。实际在 GitHub 仓库本体里比较了多套候选，未采用博客或搜索摘要里的二手推荐：

| 候选 | 许可/实现 | 结论 |
|---|---|---|
| `XNova65/XNova-FastShare` | MIT；Android Kotlin + Windows；独立协议文档 `FASTSHARE_V1.md`；TCP 39771 + TLS、UDP 39772 发现、1 MiB 控制帧/文件块、SHA-256、断点续传、接收审批 | **采用**。协议清楚、Kotlin 可移植、网络核心规模适中 |
| `Tans5/tFileTransporter` | Apache-2.0；Netty + Moshi + Okio；多连接分片 | 未采用，网络模块接入面更大 |
| `slowscript/warpinator-android` | GPLv3；gRPC/Netty/BouncyCastle/JmDNS | 未采用，协议重、许可组合复杂 |
| `leavesCZY/WifiP2P` | MIT；`ObjectOutputStream` 单文件示例 | 未采用，无 TLS/哈希/断点，属于示例级 |
| `nightmare-space/speed_share` | MIT；Flutter/Dart | 未采用，不是原生 Kotlin |
| `kyujin-cho/Bada` | Quick Share 协议实验 | 未采用，复杂度与互通目标不匹配 |

选定上游：<https://github.com/XNova65/XNova-FastShare>，MIT，协议文档 `docs/protocol/FASTSHARE_V1.md`。

## 2. 已落地的实现

新增 `app/src/main/java/com/toolbox/allinone/filetools/direct/`：

- `DirectProtocol.kt`：4 字节大端长度 + UTF-8 JSON 控制帧；4 字节大端长度 + 字节的文件块；1 MiB 上限；零长度结束符；SHA-256；文件名/相对目录清洗；文件与偏移 JSON 数组。
- `DirectModels.kt`：`DirectFileSpec`、`DirectOffer`、`DirectPeer`、`DirectSession`、`DirectSendResult`。
- `DirectDiscovery.kt`：UDP 39772；每 3 秒广播 `advertise`，响应 `query`；通告 deviceId、displayName、address、sessionId、port、证书指纹、platform；跳过自身；枚举 IPv4 广播地址。
- `DirectStore.kt`：`cacheDir/qf_direct/<session>/<fileId>.part` 私有 partial；按 resume 偏移追加；整文件 SHA-256 与长度校验；`MediaStore.Downloads` + `IS_PENDING` 发布到 `Download/清风快传`；同名文件加序号；失败删除 MediaStore 条目。
- `DirectServer.kt`：TLS 接收端；`hello/helloAck`、`offer`、接收审批、`decision`、`resume`、`fileStart`、文件块、`fileComplete`、`ack`、`complete`；单传输信号量；120 秒审批超时；取消清 partial。
- `DirectClient.kt`：按发现报文证书指纹固定 TLS 连接；`hello`、`offer`、等待 `decision`、读取 `resume` 偏移、跳过源文件前缀并计算整文件 SHA-256、逐文件发送、等待 `ack`、最后 `complete`。

`LanShareService.kt` 已重写为门面：保留界面依赖的 `Peer`、`HostInfo`、`TransferResult`、`IncomingRequest`、`SendFileSpec` 和 `startHost/stop/discover/sendFilesToPeers/decideIncoming` 等方法；新增 sessionId 字段，发送端使用接收端发现报文里的会话 ID，而不是设备 ID。每次启动接收端生成新的 128 位 sessionId。

`LanShareTlsIdentity.kt` 增加直连 TLS 方法：`createDirectServerSocketUnbound()`（TLS 1.2/1.3、请求客户端证书、复用地址）和 `createDirectClientSocket(host, port, expectedFingerprint)`（握手前固定证书 SHA-256）。继续复用现有 Android Keystore 设备身份，不新造证书体系。

## 3. 协议顺序

```text
UDP 39772 advertise/query
TCP 39771 TLS 1.2/1.3（固定接收端证书）
hello → helloAck
offer → 接收审批 → decision
resume（每文件 offsetBytes）
fileStart → 1 MiB chunks → 零长度结束 → fileComplete(sha256) → ack
complete
```

- 控制帧上限 1 MiB；文件块上限 1 MiB；文件大小/偏移为非负 64 位。
- `hello` 必须匹配接收端当前 sessionId，旧会话不能重放。
- 接收端逐文件校验长度和整文件 SHA-256 后，才发布到下载目录。
- 断点续传：接收端以 partial 文件当前长度作为 offset；发送端跳过源文件前缀，同时把前缀纳入 SHA-256。
- 空文件使用 0 字节 body、零长度结束符和空字节 SHA-256。

## 4. 界面调整

`FileShareScreen.kt`：

- 删除 PIN 输入弹窗、PIN 设置、严格兼容模式开关、`53317`/HTTP 兼容文案。
- 顶部安全入口改为「接收设置」，只保留自动接收开关；接收确认弹窗仍展示发送方、文件清单和 TLS 证书指纹。
- 发送页保留文件/文件夹选择、附近设备、多选发送、进度、取消和记录。
- 接收页展示直连端口、发现端口、本机 TLS 证书 SHA-256、接收进度、底层自检和接收确认策略。
- 设备详情改为展示直连 TLS 1.2/1.3 和证书 SHA-256，保留本机信任/撤销信任；不再出现“HTTP 兼容设备”“PIN 不能代替 TLS”等旧文案。
- 历史与收藏保留；收藏键优先使用设备指纹/设备 ID。

## 5. 移除 LocalSend

- `settings.gradle.kts` 删除 `:localsend-core`。
- `app/build.gradle.kts` 删除 `implementation(project(":localsend-core"))`。
- 删除目录：`localsend-core/`、`integrations/localsend/`、`third_party/LocalSend-reference/`。
- `LanShareSelfTest.kt` 不再 import `com.toolbox.localsend.core.*`，改为检查 TLS 身份、局域网地址、39771/39772 端口和协议版本；不再用本机回环占用接收端口。
- 旧 `LanShareService.kt` 的 2,938 行 LocalSend v2.2/HTTP/53317/PIN 实现整体替换，不保留兼容分支。
- 云枢局域网共享仍使用 `LanShareTlsIdentity` 的既有 mTLS 方法，未改云枢协议。

## 6. 开源许可

- 新增 `app/src/main/assets/licenses/FASTSHARE_MIT.txt`，内容为上游 MIT 全文，版权行 `Copyright (c) 2026 XNova65`。
- 新增的 6 个 `direct/*.kt` 文件头加入 FastShare 来源、版权和 MIT 指向。
- `OpenSourceScreen.kt` 的源码级集成条目由 LocalSend 改为 `FastShare（XNova-FastShare）`，说明只移植协议/网络层，未引入相机、配对和 Windows 端。
- `THIRD_PARTY_NOTICES.md` 增加 FastShare 行；旧 LocalSend 条目替换。
- 本项目仍为 AGPL-3.0；Legado GPL-3.0、YunX AGPL-3.0、MeloX GPL-3.0 等既有许可与 NOTICE 未删除。

## 7. 编译与产物

编译命令（JDK 17.0.21.1、离线依赖、单 worker、Kotlin 进程内编译，避免 4 GB 云主机 OOM）：

```bash
./gradlew :app:assembleDebug --offline --no-daemon --console=plain --max-workers=1 \
  -Dkotlin.compiler.execution.strategy=in-process \
  -Dorg.gradle.jvmargs="-Xmx1800m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -XX:+UseSerialGC"
```

结果：`:app:compileDebugKotlin` `BUILD SUCCESSFUL`；`:app:assembleDebug` `BUILD SUCCESSFUL in 6m 9s`，103 个任务（10 executed / 93 up-to-date）。最终复核 `:app:assembleDebug` 为 `BUILD SUCCESSFUL in 2m 52s`、103 个任务全部 up-to-date，说明 APK 已包含最新源码状态。

## 8. 边界与未完成项

- **未做双机真机互传验收**：发现、审批、发送、断点续传、SHA-256 落盘仍需两台 Android 设备实测。
- **未验证与 FastShare Windows 端互通**：协议字段按 `FASTSHARE_V1.md` 对齐，但 Windows 端的多连接 `dataJoin`、配对、Turbo/Wi-Fi Direct、预览图等未移植；当前是单 TCP 连接的基础互通实现。
- **仅 debug 构建**：没有 release keystore，未生成 release 签名包。
- **未跑 Lint/单元测试**：本轮没有新增 JVM 单测；Android MediaStore 落盘和 TLS 收发需要仪器/真机测试。
- 旧的历史文档（`ARCHITECTURE.md` 的 Round93/95/104/135/136/137 章节、`README.md` 的历史 Round 记录、`CHANGELOG_v2.3.md`）仍保留 LocalSend 演进记录，作为历史审计材料；当前实现以 `ARCHITECTURE.md` 顶部“Round228 直连快传”与本文为准。

## 构建结果

| 产物 | 大小 | SHA-256 |
|---|---|---|
| `清风工具箱_v2.3_R228_直连快传_20261210_arm64-v8a-debug.apk` | 185,829,372 B（约 177.2 MiB） | `bbaf982ad6629196e376709c38b894958d28b7ddd2127428f6aa0b2cf6ff6eb9` |
| `清风工具箱_v2.3_R228_直连快传_20261210_universal-debug.apk` | 226,558,210 B（约 216.1 MiB） | `8bb5a42e0087e11a1f803e941480a518ce3cfc2a5cfb2623ec373e189511aa4c` |
| `清风工具箱_v2.3_R228_直连快传_20261210_src.tar.gz` | 约 19.2 MiB | 见交付目录 `清风工具箱_v2.3_R228_SHA256.txt` |

APK 校验：

- 包名 `com.toolbox.allinone`，`versionCode 93`，`versionName 2.3`，应用名“清风工具箱”，targetSdk 35，minSdk 29。
- arm64-v8a 包 `native-code: arm64-v8a`；universal 包含 arm64-v8a / armeabi-v7a / x86 / x86_64。
- 签名：debug 签名；`apksigner verify -v` 返回 `Verifies`，仅 v2 scheme 生效（v1/v3/v3.1/v4=false）。本轮没有 release 签名包。
- `zipalign -c -v 4` 通过。
- APK 内 `assets/licenses/FASTSHARE_MIT.txt` 存在；对全部 `classes*.dex` 扫描未发现 `com/toolbox/localsend` 类。
- APK 的 `classes*.dex` 已包含 `DirectClient`、`DirectServer`、`DirectDiscovery` 及新的 `LanShareTlsIdentity.createDirectClientSocket` 方法。
