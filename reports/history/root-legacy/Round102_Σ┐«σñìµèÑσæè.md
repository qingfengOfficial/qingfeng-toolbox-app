# 清风工具箱 v2.2 · Round102 修复报告

日期：2026-11-13  
基线：Round101 完整源码包  
专项：阅读书源兼容性、阅读分页边界、局域网断点续传恢复与并发安全。  
架构边界：音乐取链保持 QuickJS；阅读书源继续使用独立 Rhino；本轮未修改音乐模块源文件。

## 1. 阅读模块

### 1.1 JS 规则包装兼容

- 修复规则识别与前缀剥离大小写不一致的问题。
- `@js:`、`js:`、`<js>...</js>` 的前后缀均使用大小写不敏感匹配，兼容以 `@JS:` 或 `<JS>` 导出的规则。
- 增加 JVM 冒烟用例，验证大写 `@JS:` 规则不只是被识别，而且能够实际执行并返回结果。

### 1.2 `java.ajax` 响应字符集

- 之前阅读 Rhino 的 `java.ajax(url)` 固定按 UTF-8 解码，遇到声明 GBK/GB18030 的中文书源页面可能乱码。
- 现在按 UTF-8/UTF-16 BOM、HTTP `Content-Type` 的 charset、HTML meta charset 依次识别；缺失或不受支持时安全回退 UTF-8。
- 保留原有 GET-only、HTTP/HTTPS、重定向目标校验、5 秒连接/读取超时与 4 MiB 响应上限；没有放宽网络访问范围。

### 1.3 阅读分页边界

- 终页锚点的保护判断统一直接使用 `maxScrollPx`，确保在剩余锚点预算允许时把最终滚动位置补入页映射。
- Round68 的生命周期回归断言已更新为 Round99 起的真实架构：ReaderHub 和 ReaderScreen 共享 AppContainer 持有的应用级 `ReaderBookSourceEnginePool`，不能在离开单一页面时关闭共享池。

## 2. 局域网文件传输

### 2.1 取消与 prepare 并发竞态

- `QfResumableTransferStore.prepare()` 和 `findExistingPrepared()` 在等待每条 transfer entry 的锁之后，会重新确认该 entry 仍是注册表中的当前对象。
- 如果 entry 已在等待期间被 cancel/清理移除，就不会返回已失效的 resumeId/token。
- 服务端在返回已有续传凭据前，使用与取消/停止相同的 `activeResumeSocketLock` 进行授权复核；取消先完成时，不会向发送端回传已删除 checkpoint 的凭据。
- 如果请求携带旧 resumeToken，但服务端已没有对应 checkpoint，明确返回 HTTP 410，不在相同旧 transfer ID 下静默新建会话。

### 2.2 过期会话恢复

- 发送端收到 prepare HTTP 410 后，会删除本地该文件的旧续传身份，并自动以全新 transfer ID、无旧 token 的方式重新发起一次。
- 自动重启最多一次；再次收到 410 会按失败处理，防止无限递归或重复创建会话。
- 新会话仍受现有 mTLS 信任、接收端审批/收藏设备策略、文件规格校验、SHA-256 完整性与配额限制保护。

### 2.3 接收端 I/O 错误分类

- 分块写入时，接收端磁盘/存储 `IOException` 从原来的 HTTP 400 改为 HTTP 500。
- 发送端已将 5xx 视为可恢复状态，会重新 prepare 并从服务端持久化的 committed offset 恢复，而不会把接收端磁盘暂时故障误判为客户端请求格式错误。
- SHA-256 校验失败、token/证书/IP 授权失败、offset 冲突的既有专用状态不变。

### 2.4 协议边界

- 不改变 LocalSend v2.2 标准 API 路由。
- 清风断点续传仍是独立 HTTPS/mTLS 扩展，不增加明文降级。
- 云枢只读局域网共享、LocalSend 标准传输、清风 mTLS 断点续传三者继续保持不同职责。

## 3. 音乐与阅读隔离

| 项目 | 音乐 | 阅读 |
|---|---|---|
| JS 引擎 | `LxJsEngine` / QuickJS | `ReaderRhinoEngine` / Rhino |
| 规则体系 | 音乐音源规则 | Legado 书源规则 |
| 业务取链 | 音乐 URL 解析与播放 | 书籍搜索、详情、目录、章节 |
| 会话 | 音乐自身管理 | 书源/书目会话独立管理 |

本轮没有修改 `media/LxJsEngine` 或音乐播放解析文件；阅读端没有调用音乐 API 或音乐取链代码。

## 4. 验证结果

- `tools/test_*.py`：70/70 个 Python 回归脚本通过；其中 Round68 生命周期断言按应用级 ReaderRuntimeContainer 架构更新，Round69 终页锚点断言对应实际 maxScrollPx 保护。另运行 `tools/round95_cloud_lan_static_test.py`：29/29 通过。
- Round102 专项静态断言：15/15 通过。
- Round101 阅读/传输专项：27/27 通过；Round100 会话链路 11/11、请求选项 11/11 通过。
- 传输相关 Round87/88/89/90/92/93 回归分别为 27/27、14/14、16/16、32/32、23/23、56/56 通过。
- Reader Rhino 独立 Kotlin 编译 + 实际 `app/libs/rhino-1.7.13-1.jar` JVM 冒烟：18/18 通过，新增覆盖大写 `@JS:`、`<JS>`、GBK 解码与 UTF-8 BOM。
- Android XML：152/152 解析通过；主源码 Kotlin 文件：392 个。

## 5. 未完成验证与限制

- `./gradlew :app:compileDebugKotlin --no-daemon` 未能启动：Wrapper 下载 `gradle-8.11.1-all.zip` 时，`mirrors.cloud.tencent.com` DNS 返回 `UnknownHostException`。Wrapper 配置未修改，前后 SHA-256 相同：`387ff74b2414575ecf304912af4c94a8386a73d9fcbfd19e4f926c7704541efb`。
- 当前执行环境没有配置 `ANDROID_HOME` / `ANDROID_SDK_ROOT`，也没有本地 Gradle 8.11.1 Wrapper 分发包。
- 未生成 APK，未完成 Android 真机测试；局域网断点续传尚未在两台真实设备之间实测 Wi-Fi 漫游、断线恢复和落盘校验。
- Rhino JVM 冒烟不等于完整 Android 应用编译；JSoup 仅使用最小 stub 完成 Rhino 执行器隔离编译，真实 Html/JSON 解析路径仍需完整 Android 工程编译与书源站点实测。
- 本轮没有逐站访问或执行用户全部 220 条书源。阅读 JS 仍没有可证明的硬超时中断，第三方书源脚本仍应视为不可信。

## 6. 关键变更文件

- `app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderPageMap.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/QfResumableTransferStore.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/LanShareService.kt`
- `tools/Round98ReaderRhinoSmoke.kt`
- `tools/test_round68_subtitle_lyrics_widget_atomic.py`
- `tools/test_round101_reader_transfer_hardening.py`
- `tools/test_round102_reader_transfer_fixes.py`

## 7. 结论

Round102 已完成阅读 JS 大小写/字符集兼容、阅读终页锚点保护，以及清风 mTLS 断点续传的取消竞态、过期 token 恢复和接收端 I/O 错误分类修复。静态回归和独立 Rhino JVM 测试通过；由于 Wrapper DNS 阻断，不能将本轮认定为已通过完整 Android 编译或双设备真机验收。
