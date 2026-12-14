# Round100 阅读书源请求参数与跨阶段会话修复报告

## 1. 本轮目标

继续 Round99 阅读取链加固，校正跨阶段 `java.put/get` 会话行为，补足搜索 URL 请求选项解析，并审计用户提供的 220 条书源 JSON 的结构分布。本轮严格保持音乐与阅读取链独立，音乐取链不做修改。

## 2. 关键问题与修复

### 2.1 修正 Round99 跨阶段会话承诺不完整的问题

Round99 的 Reader 引擎池确实跨页面复用 Rhino 实例，但普通 Legado `AnalyzeRule.java.put/get` 和 `AnalyzeUrl.java.put/get` 仍主要依赖每次操作新建的 `RuleData`。因此仅复用 Rhino 实例，不足以保证这些规则变量跨搜索、详情、目录和章节阶段保持。

修复内容：
- `RuleScriptEvaluator` 增加默认空实现的可选 `putSessionValue/getSessionValue` 钩子，不破坏其他 Legado 调用方的既有脚本执行器。
- `AnalyzeRule.put/get` 和 `AnalyzeUrl.put/get` 在原有 Book/Chapter/RuleData 优先级基础上，同步写入或回退到注入的 evaluator 会话。
- Reader 仓库为每个操作创建 `ReaderSourceRuleData`，使用稳定的 `qf-reader-source:<sourceId>` 命名空间，让 Legado CookieStore/CacheManager 继续按书源隔离。
- Reader Rhino 会话值限制为 64 KiB；最多 256 项；Cookie 值上限 16 KiB；章节内容键允许 4 MiB；键名最多 256 字符。
- 同一书源操作继续由 `ReaderBookSourceEnginePool` 的 Mutex 串行执行。不同书源拥有不同 Reader Rhino 实例。

注意：当前持久会话是**书源级**，还不是每本书独立的会话。新搜索会清空该书源的临时 Rhino 状态，空闲实例被 LRU 淘汰或引擎关闭时也会清理。针对同一书源多个书目同时阅读时的变量隔离，需要下一阶段进一步按书目 ID/URL 细分会话上下文。

### 2.2 补齐搜索 URL 请求选项

`ReaderBookSourceRepository` 新增结构化请求选项解析：
- `method` 仅接受 GET/POST；
- 支持 `body`、`charset` 和 `{{key}}` / `{{page}}` 占位替换；
- 支持嵌套 `headers` 对象，以及 `User-Agent`、`Cookie`、`Referer`、`Origin`、`Accept`、`Accept-Language`、`Content-Type`、`Authorization` 和 `x-*` 头；
- 全局 header 和请求级 header 不区分大小写合并；
- 拒绝 CR/LF 注入、非法头名、Host、Content-Length、Connection、Transfer-Encoding、Upgrade、Proxy-Authorization 等头；
- POST 不覆盖书源明确提供的 Content-Type；
- 未知选项只保留原始书源 JSON，不会作为 JS 执行；
- `webView=true` 只记录能力提示，当前实现不伪装成完整 WebView。

### 2.3 220 条 JSON 离线结构审计

输入：`220个书源(1).json`。
- 220 项均为 JSON 对象；
- `bookSourceType`：0=201、1=2、2=10、3=7；
- 五个主要规则组在 220 项中均为对象；
- 98 项搜索地址包含尾随请求选项对象；
- 131 项含 JS 标记（只统计，不执行）；
- 主要字段存在性与选项键名频次见 `reports/history/root-legacy/Round100_220Σ╣ªµ║Éτª╗τ║┐τ╗ôµ₧äσ«íΦ«í.md`。

本审计完全离线，不请求任何来源 URL、不执行书源 JS、不打印来源名称、URL、Cookie 或规则正文。结构存在不代表站点当前可用。由于数据集包含不适合未成年用户访问的来源，本轮不访问、启用或测试此类来源；也没有把 220 条报告成已完成真实联网测试。

## 3. 验证结果

| 检查 | 结果 |
|---|---:|
| 搜索请求选项静态回归 | 11/11 |
| 220 书源离线审计脚本 | 7/7 |
| 跨阶段会话桥接静态回归 | 8/8 |
| 书源宽松导入回归 | 11/11 |
| Reader Rhino 生命周期回归 | 10/10 |
| Reader 上下文回归 | 7/7 |
| Reader 引擎池生命周期回归 | 13/13 |
| Reader 历史兼容回归 | 12/12 |
| 音乐/阅读架构边界 | 10/10 |
| 自定义书源阅读流程 | 11/11 |
| Rhino JVM 会话冒烟 | 8/8 |
| **定向回归合计** | **100/100 + JVM 8/8** |
| 全项目离线静态质量门禁 | XML 151/151；Kotlin 398 个文件扫描；0 错误、0 警告 |

Rhino JVM 冒烟实际编译了 `ReaderRhinoEngine.kt` 与 `RuleScriptEvaluator.kt`，使用项目捆绑的 Rhino 1.7.13 JAR 和最小依赖桩验证表达式求值、会话读写、不同引擎隔离、清理、Loopback AJAX 拒绝、单值和总条目限制。它不是 Android 完整工程编译。

## 4. Android 编译状态

执行 `./gradlew :app:compileDebugKotlin --no-daemon` 时，Wrapper 需要下载项目指定的 Gradle 8.11.1，但当前环境解析 `mirrors.cloud.tencent.com` 失败（`UnknownHostException`），任务在 Gradle 启动前终止。本轮未更改镜像配置。未生成 APK，未做真机/模拟器验收。

## 5. 未解决风险与下一步

1. 书源级会话仍可能让同一来源下不同书目的自定义变量互相影响；应设计书目级会话 key，并贯穿搜索结果、详情、目录和章节状态。
2. `webView=true` 的 4 个来源仍需完整浏览器环境才可能兼容；当前 HTTP 通道会明确提示限制。
3. 第三方脚本没有可验证的硬超时中断；必须进一步设计隔离进程或可中断执行策略。
4. 真实网络站点可能有反爬、登录、地理限制、动态页面或站点改版问题；本轮没有测试 220 条外部站点。
5. Android 编译和真机崩溃复测仍未完成。

## 6. 音乐/阅读边界确认

- 阅读：Legado `AnalyzeRule` / `AnalyzeUrl` + Reader 专属 Rhino + Reader 书源 HTTP/状态桥。
- 音乐：原有 QuickJS / 音源解析 / 播放 URL 获取链路保持不变。
- 不共享 JS Runtime、上下文、会话、请求桥接或业务取链接口。
