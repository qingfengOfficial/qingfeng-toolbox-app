# Round84 — 音乐链路重构与全链路日志增强

日期：2026-11-07  
基线：用户上传的清风工具箱 v2.2 Round83 源码归档  
参考：用户此前上传的 `lx-music-mobile-master.zip`（1.9.2 / versionCode 79）

## 结论

Round84 已完成源码修改、专项回归、历史音乐回归、日志脱敏可执行冒烟测试和离线静态质量门禁。此次不是把 LX Music 的 JS/TS 工程复制进 Compose 应用，而是按其多来源取链行为（候选来源尝试、单源音质能力协商、失败继续回退、429 冷却、成功来源记忆）检查清风 Kotlin 链路，并增强可观测性、取消传播和失败诊断。

**未完成项：** Android Gradle 编译、APK 构建、真实 LX 脚本联网、真机切歌/弱网/断网验收。当前环境运行 Gradle Wrapper 时，需要访问项目原有腾讯镜像下载 Gradle 8.11.1，但 DNS 返回 `UnknownHostException`。本轮没有修改项目镜像源。

## 1. 链路架构与 Trace ID

每次在线取链在 `MusicApiClient.resolveUrlAnySource` 创建独立 Trace ID，形如 `m<elapsed>-<sequence>`。Trace 同时关联歌曲 ID、来源偏好、请求音质、各阶段耗时。

追踪链路覆盖：

1. `MusicApiClient`：请求入口、缓存命中/未命中、并发闸等待、歌曲元数据、总预算超时、取消和结束状态。
2. `MusicPlaybackResolver`：JS 多源、JS 主源、原生接口、跨平台同曲搜索、候选分批探测、URL 可用性和命中来源。
3. `LxRuntime`：每个已启用脚本的加载、平台 ID 匹配、音质选择、动作结果，以及引擎不可用、能力不支持、元数据缺失、超时和空结果等跳过原因。
4. `LxMusicResolver` / `LxJsEngine`：`musicUrl` 动作开始/结束、脚本 ID、动作 ID、音质、内部异步槽、排队等待时间、超时、取消和返回长度。
5. LX HTTP bridge：Trace 贯穿 `request`、OkHttp 请求、重定向、429 冷却、JS 回调和主动取消。
6. NetEase 最终回退：GET 直连、直连 API、代理分别记录开始、耗时、成功/空结果及最终结果。

`LxJsEngine` 用动作级 Mutex 隔离同一个 QuickJS 全局 trace 上下文，记录锁等待时长；异步 Promise 结果槽另有 `asyncActionTraceIds` 映射，并在正常完成、引擎不可用、等待阶段取消、超时/异常清理和引擎关闭时回收，避免异步结果无法归因或槽位泄漏。

## 2. 本轮修复

- **探测批次隔离：** 将 `CompletableDeferred` 胜出槽移入候选批次作用域。已取消批次的迟到探测不能完成下一批的结果槽。
- **结构化取消：** `MusicPlaybackResolver` 与 `MusicApiClient` 对挂起函数使用可取消的 Result 包装，明确重新抛出 `CancellationException`。顶层取链总闸也记录调用方取消后重新抛出，不将取消伪装为普通无结果。
- **LX 动作清理：** 如果 `invokeSourceAction` 在等待引擎锁/派发 JS 阶段被取消，也清除已登记异步结果槽和 trace 映射。
- **歌词/封面多源解析：** 修复 `resolveActionAll` 中不匹配的协程返回标签与不完整 `try` 结构；对 `lyric` / `pic` 动作采用有效的超时标签，保留取消信号，并记录来源缺少元数据/能力、超时、空结果和成功情况。
- **NetEase 回退：** 直连 GET、直连 API、代理依次回退，每条路径都有独立阶段日志；取消不会被 `runCatching` 吞掉。
- **HTTP 诊断：** 记录实际超时时间、请求主机、方法、HTTP 状态、响应字节数、重定向跳数、耗时和取消；失败按 timeout / DNS / TLS / IO / unexpected 分类；429 记录 Retry-After 和 host 冷却。

## 3. 日志隐私和性能

- 新增纯 Kotlin `MusicLogSanitizer`，Logcat、内存日志和文件日志统一使用。
- 对 Authorization Bearer/Basic、Cookie、Token、API Key、签名、密码等键值进行脱敏。
- 绝对 URL 只保留 scheme、host、路径段数量和查询参数名；不记录路径值、查询值、流媒体 URL、URL 十六进制或 JS 返回正文。
- 清除日志消息中的 CR/LF/TAB，防止音源名、标题等外部字符串伪造多行日志。
- 磁盘日志改为 append 写入，不再每条日志读取并重写整个文件；单文件按 512 KiB 轮转。
- 写入队列上限 1024；日志高峰时丢弃最旧的待写任务，避免无界队列占用内存。内存环形日志保留最近 400 条。
- JS 动作结果只记录是否有结果和字符长度，不记录原始结果内容。

## 4. LX Music 参考边界

本轮参考用户上传的 LX Music Mobile `src/core/music/utils.ts` 等路径中体现的行为结构：先核对来源动作和音质能力，按候选来源逐一/分层尝试，失败后继续找同曲候选，成功来源可记忆优先，并避免对 429 进行无意义盲目重试。清风仍使用现有 Kotlin / QuickJS / OkHttp / Media3 结构，不加入 React Native、Redux、上游 TS/JS runtime 或 UI 文件。

本轮没有复制 LX Music 上游代码。LX README 补充协议、版权数据清理条款，以及 MeloX GPL-3.0 与当前自有源码授权组合分发的既有风险仍然存在；不要将 Round84 描述为完成许可证兼容审查或满足上游所有补充条款。详见 `THIRD_PARTY_NOTICES.md`。

## 5. 验证结果

### 历史音乐回归（13 组）

| 回归组 | 通过数 |
|---|---:|
| Round71 音乐链路/列表 | 18/18 |
| Round72 LX HTTP transport | 13/13 |
| Round73 MeloX 歌词与续播 | 32/32 |
| Round74 音乐目录与 MeloX | 27/27 |
| Round75 LX 来源适配 | 9/9 |
| Round76 LX runtime 静态检查 | 15/15 |
| Round77 LX source chain | 26/26 |
| Round78 性能静态检查 | 15/15 |
| Round79 MeloX Android 音乐 | 36/36 |
| Round80 LX 取链防截断 | 25/25 |
| Round82 播放队列状态 | 29/29 |
| Round83 网络韧性 | 8/8 |
| Round84 trace / 隐私 / 取消 | 25/25 |
| **总计** | **278/278** |

补充验证：

- Round76 纯 Kotlin 音质与同曲匹配断言：14/14 通过。
- 新增 `MusicLogSanitizer` 直接以 `kotlinc` 编译并执行：6/6 脱敏样例通过（Bearer、Basic、API Key/Token、签名 URL、Cookie、多行输入）。
- `qf_quality_gate.py`：XML 151/151，Kotlin 源文件扫描 388 个，路由重复 0，资源引用未解析 0，Errors 0 / Warnings 0。
- `qf_security_regression_check.py`：17/17 通过。

以上均为源码/静态或独立纯 Kotlin 验证，不等价于 Android Gradle 编译、真机音源可用性、网络行为或播放器体验验收。

## 6. 修改文件

- `app/src/main/java/com/toolbox/allinone/media/MusicLog.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicLogSanitizer.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackResolver.kt`
- `app/src/main/java/com/toolbox/allinone/media/LxRuntime.kt`
- `app/src/main/java/com/toolbox/allinone/media/LxMusicResolver.kt`
- `app/src/main/java/com/toolbox/allinone/media/LxJsEngine.kt`
- `tools/test_round76_lx_runtime_hardening.py`（将旧的源码字符串断言更新为当前带显式日志的等价能力检查）
- `tools/test_round84_music_trace_pipeline.py`（新增）
- `tools/Round84MusicLogSanitizerSmoke.kt`（新增）

## 7. 后续优先级

1. 获得可用 Gradle 8.11.1 与 Android SDK 环境后执行 `:app:compileDebugKotlin` / `assembleDebug`。
2. 用真实 LX JS 音源分别测试 128k / 320k / FLAC、404 / 403 / 429 / 5xx、DNS 失败、TLS 错误、重定向、Token 过期和慢源超时。
3. 真机验证连播、手动切源、切换音质、应用后台/恢复、弱网/断网/恢复、歌词动作与脚本热更新时的 Trace 顺序。
4. 使用真实失败日志验证一条 trace 能否定位到“来源 → 动作 → HTTP → 探测 → 回退 → 播放器接管”的完整路径，并持续观察动作锁等待时长，判断串行化对源内并发的影响。
