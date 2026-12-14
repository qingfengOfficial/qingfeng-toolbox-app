# Round98：音乐 QuickJS / 阅读 Rhino 取链彻底分离

## 本轮目标

用户明确要求音乐取链和阅读书源取链独立设计。本轮复核 Round97 的真实调用关系后，确认阅读业务仍通过 `com.script.javascript.RhinoScriptEngine` 执行 Legado JS，而音乐 `LxJsEngine` 使用 `com.whl.quickjs`；Round98 将阅读书源脚本执行显式注入到每书源独立的 Rhino 实例，避免调用音乐 QuickJS wrapper、原生上下文、桥接或业务 API。

## 变更内容

- 新增 `ReaderRhinoEngine.kt`，替代原阅读侧 JS 包装器文件名；阅读自己的 Rhino 引擎、执行锁、`java.put/get` 暂存会话和受限 AJAX 桥均在阅读模块内。
- `ReaderBookSourceEngine` 每个实例创建一个 `ReaderRhinoEngine`；`ReaderBookSourceEnginePool` 按书源 ID 管理实例，同一个书源操作串行，不同书源使用独立实例和会话。
- 搜索 URL 的 `@js` / `js:` 规则、旧式 JS selector，以及 Legado `AnalyzeRule` / `AnalyzeUrl` 的普通 JS 与嵌套 URL 规则统一注入同一个当前书源的 `RuleScriptEvaluator`；直接 eval 保留纯表达式返回值，并支持 `result` / `url` 赋值脚本。
- 新增 `RuleScriptEvaluator.kt` 注入接口；`AnalyzeRule` 与 `AnalyzeUrl` 保留可选默认执行路径，以兼容不属于自定义书源池的既有 Legado 调用；自定义阅读书源引擎显式注入 Rhino 实例。
- 阅读 `ajax` 使用阅读自己的受限网络桥，限制 HTTP(S)、目标地址、重定向次数、超时与最大响应体；不调用音乐网络层。
- 音乐 `media/LxJsEngine.kt`、`MusicApiClient`、音乐播放取链业务代码本轮未修改；音乐继续使用自己的 QuickJS。
- 更新架构文档、README、阅读书源 UI 帮助、依赖说明和静态回归断言。

## 架构边界结论

| 层面 | 音乐 | 阅读 |
|---|---|---|
| 业务取链 | 音乐 API / 音源解析 / 播放 URL | Legado 书源搜索 / 书籍信息 / 目录 / 章节 | 
| JS 执行 | `LxJsEngine` + QuickJS wrapper | `ReaderRhinoEngine` + `RhinoScriptEngine` |
| 状态 | 音乐脚本上下文、音乐请求状态 | 每书源 Rhino 实例、RuleData 与阅读暂存会话 |
| 网络桥 | 音乐自身请求链 | 阅读自身受限 AJAX |
| 相互依赖 | 不引用 Reader | 不引用 Music |

底层 Android/Kotlin 平台与普通网络基础设施可以共存，但两套取链不共享解析器、规则模型、JS runtime/context、桥接、会话缓存或业务接口。

## 验证结果

- 12 组针对性 Python 回归脚本：全部通过，累计 202 项断言（详见 `reports/history/root-legacy/ROUND98_VALIDATION_LOG_20261112.txt`）。
- 使用项目随包 Rhino JAR，对实际 `ReaderRhinoEngine.kt` 与 `RuleScriptEvaluator.kt` 做独立 Kotlin 编译，并以 JVM 冒烟测试验证脚本求值、Java 字符串桥、对象 JSON 返回、来源会话隔离、桥接和 loopback 地址拦截：6/6 通过。此项使用最小 Jsoup/日志桩隔离 Android 依赖，不等同于 Android 全工程编译。
- `:app:compileDebugKotlin` 未能执行到编译阶段：Gradle Wrapper 下载 Gradle 8.11.1 时，原配置镜像 `mirrors.cloud.tencent.com` DNS 解析失败（`UnknownHostException`）。没有修改用户的镜像源。
- 未生成 APK，未进行真机安装/运行；没有 Logcat 证明本轮已解决所有具体书源崩溃。此轮确认并修复的是架构耦合与执行状态隔离，仍需用出现闪退的具体书源和 FATAL EXCEPTION 日志完成设备级定位。
- Rhino 同步脚本执行目前没有可证明的硬超时中断；不应承诺任意死循环脚本可被强制终止。对用户导入的未知书源应保持谨慎。
- 曾执行更宽泛的旧测试扫描，但其中 `ReaderPageMap` 的 Round69 翻页锚点断言失败，扫描也未能跑完全部测试；该文件未被本轮修改，不计入本轮通过项。

## 主要修改文件

- `app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt`（新增；旧 `ReaderJsEngine.kt` 移除）
- `app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt`
- `app/src/main/java/io/legado/app/model/analyzeRule/RuleScriptEvaluator.kt`（新增）
- `app/src/main/java/io/legado/app/model/analyzeRule/AnalyzeRule.kt`
- `app/src/main/java/io/legado/app/model/analyzeRule/AnalyzeUrl.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt`
- `app/build.gradle.kts`
- `ARCHITECTURE.md`、`README.md`、`THIRD_PARTY_NOTICES.md`
- `tools/test_reader_music_boundary.py`、`tools/test_reader_js_lifecycle.py`、Round61/62/68 对应回归脚本，以及 `tools/Round98ReaderRhinoSmoke.kt`

