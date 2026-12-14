# Round86 — 音乐统一音源调度器与链路稳定性整改

日期：2026-11-07  
基线：清风工具箱 v2.2 Round85  
目标：将健康度排序、歌曲级成功来源记忆、临时熔断、候选探测、请求去重和播放器手动切源保护收敛为同一套策略。

## 1. 本轮完成

### 1.1 新增 `MusicSourceScheduler`

新增 `MusicSourceScheduler.kt`，作为在线音源候选的统一排序和反馈入口：

- 接收歌曲 ID、候选来源、用户来源偏好和 Trace ID，生成排序计划。
- 先读取一次多来源健康快照，再进行稳定排序，避免 comparator 内反复读取 SharedPreferences/JSON。
- 显式来源偏好排在前面，但候选列表仍保留后续备用源；自动模式优先歌曲级上次成功来源，再按熔断状态、健康分和原始顺序排序。
- 正处于冷却期的来源延后尝试，不永久拉黑；其他来源全部不可用时仍可作为最后候选尝试。
- 并发探测数统一读取 `MusicNetworkPolicy.maxRaceCandidates`，省流/移动网络保持低并发，Wi-Fi 可适当提高并发。
- 每个候选的调度顺序、是否熔断及剩余冷却时间写入 Trace 日志。

### 1.2 健康统计与临时熔断

- 延迟由简单历史平均改为 EWMA（最近样本权重更高），网络变化能更快影响排序。
- 成功/失败计数和连续失败次数增加上限，避免长期运行后的计数溢出。
- 没有历史样本的来源使用中性分，而不是旧实现的 `score=0` 永远排在已验证健康来源之前。
- 熔断仍是临时降级：连续失败达到阈值后按 30 秒、2 分钟、5 分钟冷却，来源后续成功会关闭熔断。
- 保存最近失败原因，失败原因经过日志脱敏器清洗。
- Resolver 不再在“整条链成功/失败”时重复给平台记账，健康统计改由具体候选探测结果驱动；LX `musicUrl` 返回空结果/调用异常也反馈到来源健康状态。

### 1.3 URL 探测升级为可诊断结果

`MusicUrlProbe` 新增 `probeWithLengthDetailed`，旧 `probeWithLength` 保留兼容：

- 输出 HTTP 状态、Content-Type、样本字节数、完整 Content-Length（优先解析 Content-Range 总长度）、耗时、主机名和失败原因。
- 对 401/403、404/410、429、5xx、DNS、TLS、连接失败、超时、空响应和非媒体响应分类。
- 连接在 `finally` 中释放；协程取消原样向上传播。
- Resolver 逐个候选记录探测结果，成功/失败/试听片段都会更新对应来源健康状态。
- 日志只记录 host 与响应元数据，不记录完整签名播放 URL。

### 1.4 请求去重与缓存刷新隔离

- `MusicRequestCoordinator` 的 in-flight key 增加 `requestMode` 维度。
- 普通请求与 `bypassCache=true` 的强制刷新/切源请求不再共享同一个 Deferred，避免强刷被旧普通请求结果“吞掉”。
- 保留 Lazy 启动、实例级原子移除、共享任务 TTL 与取消传播。

### 1.5 手动切源/切音质的过期结果保护

播放器的音源/音质切换共用递增序列，并在取链结果提交前核对：

- 请求序列仍为最新；
- 当前 URI 与发起请求时的 URI 一致；
- 播放代次未改变。

这样用户在切源请求进行中切歌，旧歌慢结果不会覆盖新歌。提交时采用最新 `positionMs` 与 `isPlaying`，保留请求期间用户拖动进度或暂停的操作。提示消息只清除自身仍在显示的文本，避免旧提示覆盖/清除新提示。

## 2. 测试结果

### 21 组历史及新增脚本

| 回归组 | 结果 |
|---|---:|
| Round44 账号与歌单 | 21/21 |
| Round45 批量下载 | 22/22 |
| Round56 音乐组件 | 23/23 |
| Round57 组件完成度 | 17/17 |
| Round68 歌词/小组件 | 28/28 |
| Round71 音乐链路 | 18/18 |
| Round72 LX HTTP | 13/13 |
| Round73 MeloX 歌词 | 32/32 |
| Round74 音乐目录 | 27/27 |
| Round75 LX 来源适配 | 9/9 |
| Round76 LX Runtime | 15/15 |
| Round77 LX Source Chain | 26/26 |
| Round78 性能静态检查 | 15/15 |
| Round79 MeloX Android | 36/36 |
| Round80 LX 取链防截断 | 25/25 |
| Round82 队列状态 | 29/29 |
| Round83 网络韧性 | 8/8 |
| Round84 Trace/隐私/取消 | 25/25 |
| Round85 网络恢复/LX 能力矩阵 | 18/18 |
| Round85 诊断中心 | 9/9 |
| Round86 调度/健康度/刷新保护 | 24/24 |
| **总计** | **440/440** |

### 额外验证

- `MusicUrlProbe` 本地 HTTP smoke：**6/6**（200 audio、403、404、429、503、HTML 登录页）。
- 独立 Kotlin 编译检查：**3/3**（`MusicUrlProbe` + coroutine 库与 Android `SystemClock` stub；`MusicSourceScheduler` + 类型依赖 stub；`MusicRequestCoordinator` + coroutine 库与类型依赖 stub）。这些是单文件/依赖桩验证，不等价于 Android app module 编译。
- 离线质量门禁：XML 151/151，Kotlin 源文件 389 个，导航目的地 78（重复 0），资源引用 157（未解析 0），错误 0、警告 0。
- 安全源代码回归：17/17。

## 3. 尚未完成的验证

- Android Gradle 编译未完成：执行 `:app:compileDebugKotlin` 时，Wrapper 下载项目原有 Gradle 8.11.1 腾讯镜像返回 `UnknownHostException: mirrors.cloud.tencent.com`。未更改原镜像源。
- 当前容器没有 Android SDK，不能据独立 Kotlin stub 编译宣称完整 Android app 编译成功。
- 没有接入真实第三方 LX 音源执行 128k/320k/FLAC、签名失效、登录态、403/404/429/5xx、CDN 切换与长时间连续播放测试。
- 没有真机测试后台/锁屏/蓝牙状态下的手动切源与自动恢复。

## 4. 变更文件

- `app/src/main/java/com/toolbox/allinone/media/MusicSourceScheduler.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/media/MusicSourceHealthManager.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicRequestCoordinator.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicUrlProbe.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackResolver.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/LxRuntime.kt`
- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
- `tools/test_round80_lx_chain_truncation.py`（更新为检查统一调度器的歌曲级成功来源排序）
- `tools/test_round85_network_recovery_and_lx_matrix.py`（更新 URL 连接释放断言，适配统一 detailed probe）
- `tools/test_round86_music_source_scheduler.py`（新增）
- `README.md`、`reports/MASTER_VALIDATION_INDEX.md`

## 5. 后续顺序

Round87 应集中升级播放器 UI/队列/歌词，不再重复动 Round86 的取链调度；Round90 前必须先在可用 Android SDK 环境完成编译，再做真机长播、切源与弱网验收。
