# Round75 — LX Music Mobile 音乐链路行为适配

日期：2026-11-03  
基线：`清风工具箱 v2.2 Round74`  
上游快照：`lx-music-mobile` package `1.9.2` / versionCode `79`  
归档记录 commit：`0669d1b6d419967822ff52ec06e50b9613bfd136`  
上游仓库：https://github.com/lyswhut/lx-music-mobile

## 本轮结论

这次拿到的是 LX Music Mobile 真正的源码包。它是 React Native + Redux 项目，不是可直接放进 Compose 工程的 Android Library。本轮以其音乐链路实现为参照，完成 Kotlin 端的行为适配，而没有将整个 RN App、JS SDK、Redux 或播放器移入清风项目。

## 1. 音源链路改造

### 1.1 HTTP 状态语义修正

LX 的 request wrapper 会将非 2xx HTTP 响应保留为有状态的响应对象（statusCode、ok、headers、body），只有真正的网络层失败才 reject。清风旧 JS bridge 把所有非 2xx 都变成 Error，导致脚本无法识别 HTTP 429/403/404/5xx。

本轮修改 `LxJsEngine.kt`：

- HTTP 状态码大于 0 时均回调 JS Response。
- Response 新增/保留 `ok`，并传递 statusCode、headers、body。
- 仅 statusCode <= 0 的连接/协议/传输错误走 Error 回调。
- 429 会解析 Retry-After（秒值或 RFC 1123 日期），以 monotonic clock 建立 1–120 秒 host 冷却。
- 冷却表在进程内由所有 QuickJS 引擎共享，同一 host 触发 429 后，其它自定义脚本不会马上继续轰击该域名。
- 冷却期间返回合成 429 Response（含 retry-after 与 x-qf-rate-limit），使脚本可以按正常 HTTP 状态处理。

该机制是客户端限流保护，不会绕过服务端限制；不会通过隐藏请求或重放方式规避风控。

### 1.2 源质量协商

新增 `LxQualityPolicy.kt`：

- 读取每个脚本 `inited` 握手上报的 qualitys 列表。
- 根据目标档位选择该源实际声明支持的音质；不再把同一个质量字符串盲目传给所有源。
- 未声明能力时保留请求值，避免把旧脚本误判为不支持全部音质。
- 支持 flac24bit、flac、wav、ape、320k、192k、128k 等常见标签归一。

### 1.3 同曲跨平台匹配

新增 `LxMusicMatching.kt`：

- 组合歌名、艺人、专辑、时长与版本标签评分。
- 支持 NFKC、大小写、空白及标点归一化。
- 歌名相同但艺人明显不同时拒绝；时长差距很大或 Live/伴奏/翻唱/Remix 等版本类型不同时拒绝。
- 限制 LCS 标题比较长度，避免异常长元数据导致不必要的内存占用。
- 网易云 `OnlineSong` 与 LX 搜索结果通过明确的转换函数对齐字段，不混用实体类型。

### 1.4 取链和回退

修改 `LxRuntime.kt`、`MusicPlaybackResolver.kt`：

- 同源别名支持 kg/kugou、tx/qq、kw/kuwo、wy/netease、mg/migu。
- 多个已启用 JS 源并发解析，首个有效候选先返回；短暂收集窗口允许其它快速源加入候选，再取消慢源。
- 每个源使用自身质量能力协商结果，返回真实来源和质量标签。
- 跨平台候选搜索并行执行，减少各平台顺序等待。
- 酷狗匹配结果交给已启用的 LX JS 脚本解析；清风没有 `kugouPlayUrl` 原生方法，本轮删除了错误的不存在方法调用。
- 保留完整版校验策略：试听片段仍然被弃用，不会为了“有 URL”而静默播放短试听。

## 2. 下一首预取

清风已有 `MusicQueuePrefetcher` 与 Media3 真正播放队列联动：下一首优先解析，成功后追加到 Media3 队列，随后再处理后续批次；播放代际变化时中止旧任务，避免旧播放会话写入新队列。

LX 的 RN 端是在接近曲目结束前触发下一首 URL 预取，并在随机模式下缓存下一首候选。本轮没有复制 RN 定时器或 Redux 播放状态，因为 Android Media3 的队列预取路径已经存在。后续仍应真机验证切歌时序、蓝牙/耳机上一首下一首、随机/单曲循环和“稍后播放”优先级。

## 3. 与 Round73/74 关系

- Round73：MeloX 歌词解析、逐字同步和队列播放位置续播适配继续保留。
- Round74：MeloX 搜索目录实体、专辑/歌手详情和排行榜分组继续保留。
- Round75：本轮只聚焦 LX 音源协商、同曲匹配、HTTP 状态语义与候选回退。

## 4. 本轮修改文件

- `app/src/main/java/com/toolbox/allinone/media/LxQualityPolicy.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/media/LxMusicMatching.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/media/LxRuntime.kt`
- `app/src/main/java/com/toolbox/allinone/media/LxJsEngine.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicPlaybackResolver.kt`
- `tools/test_round75_lx_source_adaptation.py`（新增）
- `tools/test_round57_music_widget_completion.py`（修正一条过期的榜单缓存静态断言：旧断言检查 `officialCharts.ifEmpty`，实际代码已采用显式 `forceCatalogRefresh` 条件缓存）
- `tools/test_round74_music_catalog_melox.py`（更新一条过时的第三方来源台账断言：LX 源码包已在 Round75 实际上传并完成审阅）
- `THIRD_PARTY_NOTICES.md`

## 5. 验证结果

- Round75 专项静态检查：9/9 通过。
- Round75 领域逻辑 Kotlin 隔离编译（Kotlin/JVM 1.9.0 + `LxSearchItem` 最小 stub）：通过；质量协商、同曲精确匹配、版本排斥、异艺人拒绝用例通过。
- 全部 39 个 `tools/test_*.py` 回归脚本：39/39 均以退出码 0 结束，其中包括 34 个 `test_round*.py`。批量运行器在前 33 项后触发本次 shell 时限；剩余 6 项已逐个单独执行并通过，因此不把超时批次记为一次完整批量运行。
- 质量门禁 `tools/qf_quality_gate.py`：XML 151/151、Kotlin 源 383 个、Composable 路由 78 个无重复、资源引用 157 个无未解析；0 errors / 0 warnings。
- Android 全工程编译：未完成。执行 `./gradlew :app:compileDebugKotlin --offline --no-daemon` 时，Gradle Wrapper 仍尝试下载 Gradle 8.11.1，失败原因是 `mirrors.cloud.tencent.com` DNS 无法解析。环境同时未配置 ANDROID_HOME/ANDROID_SDK_ROOT。因此未声称 APK 构建或真机验收通过。

## 6. 许可证和上游边界

本轮上传的 LX README 声明：Apache-2.0 有补充协议且冲突时补充协议优先；补充协议第 8.1 条要求非商业性质，第 2.1 条要求使用过程中产生的版权数据由使用者在 24 小时内清除。用户已经声明项目为非商业用途，但清风仍保留短期 URL 缓存、持久化播放队列/历史等数据；本轮没有擅自宣称这些满足 24 小时条款，也没有加入可能误删用户音乐库/播放记录的自动清理代码。

本轮没有复制 LX 的 JS/TS 源文件，也没有把用户上传的整份 LX 仓库放入交付包；仅按其接口行为和算法思路重新实现 Kotlin 逻辑。仍建议在任何公开分发之前审查 LX 补充条款与 Round73 MeloX GPL-3.0 适配、清风原限制性 LICENSE 之间的兼容性。不得把“非商业开发”误写成 GPL 的额外限制。

## 7. 尚未完成/后续验证

1. Android Gradle 全工程编译与实际设备验证。
2. 多源环境下 source id 实际握手兼容性（特别是第三方脚本声明的 alias 和 qualitys 差异）。
3. 真实 429 / Retry-After 测试（需要可控测试服务器或脚本 mock，当前只做静态和领域逻辑验证）。
4. 全曲/试听片段判断在 chunked、CDN 重定向和未知 Content-Length 场景的真机回归。
5. 在获得明确许可意见后，再决定是否直接移植 LX 平台 SDK 代码；当前未复制其 SDK。
