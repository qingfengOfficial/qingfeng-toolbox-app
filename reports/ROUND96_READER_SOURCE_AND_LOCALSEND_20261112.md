# 清风工具箱 v2.2 · Round96 修改报告

日期：2026-11-12  
基线：Round95  
主题：Legado 书源上下文贯通；LocalSend 上游集成准备加固

## 一、阅读书源适配

### 本轮发现的问题

搜索结果的 `bookList` 规则通过 `AnalyzeRule` 执行，但随后标题、作者、书籍 URL、封面、目录字段和正文规则会重复创建新的 `RuleData`。这会使 `java.put/get` 暂存变量、来源对象（例如来源级脚本库/来源属性）以及搜索 URL seed 无法在同一次搜索任务中稳定共享。表现可能是列表能提取，但后续字段/目录阶段的 JS 规则取不到前序状态。

### 本轮修改

- `extract()` 与 `value()` 支持接收任务级 `RuleData`。
- 搜索任务为每次查询创建独立上下文；`bookList`、名称、作者、URL、封面字段共享同一上下文，并继续传递原始来源 JSON 与 `searchUrl` seed。
- 每个发现分类使用独立上下文，分类内列表和字段解析共享状态，避免不同分类互相污染。
- 目录、单章阅读、整本书读取分别使用独立上下文，并在同一任务内贯穿目录、章节名、章节地址、正文和下一页规则。
- 来源能力标签不再把 JS 标记成“不执行”；实际执行仍由用户触发书源操作时的 Legado `AnalyzeRule` 运行时完成。
- 保留宽松导入策略：不强制要求完整字段，不规范化未知规则字段，保留原始 JSON。

### 上传的 220 条 JSON 结构审计

只统计结构字段和规则语法标记，不输出来源名称或规则正文，也没有将其批量导入应用：

| 字段 | 覆盖条数 |
|---|---:|
| `searchUrl` | 220 |
| `ruleSearch` | 220 |
| `ruleBookInfo` | 214 |
| `ruleToc` | 218 |
| `ruleContent` | 217 |
| `ruleExplore` | 129 |
| `exploreUrl` | 157 |

语法标记统计显示有模板表达式、`@js`、JSONPath、`@put`、`@json` 和少量 CSS 规则。分组标签或来源名称不能作为内容分类依据；本轮没有仅凭名称排除来源，也没有批量运行未知来源脚本。

## 二、文件传输 / LocalSend

- `prepare_flutter_module.sh` 新增上游版本锁定检查，要求 LocalSend `1.18.2+64`，并检查 `localsend_isolates` 与 `Cargo.lock` 是否存在；校验在移动/生成文件之前执行，降低错误工具链或错误源码版本造成破坏的风险。
- 保留 Flutter 3.41.9、Rust 1.97.1 的锁定检查。
- 保留 finalizer 从生成的 Maven POM 读取 AAR 坐标，不硬编码 group/version。
- 保留宿主动态启动上游 `LocalSendFlutterActivity` 的路径。
- 旧 Kotlin 兼容引擎仍是未构建 AAR 时的临时回退；UI 明确说明迁移状态，没有把旧引擎称为完整 LocalSend。
- 不修改 Gradle 镜像源，不把 LocalSend 的 AGP/Gradle/Kotlin 配置复制进宿主工程。

## 三、测试结果

| 检查 | 结果 |
|---|---:|
| Round96 阅读上下文回归 | 7/7 |
| Round96 LocalSend 接入准备回归 | 6/6 |
| 宽松书源导入回归 | 11/11 |
| 自定义书源阅读流程回归 | 11/11 |
| LocalSend finalizer fixture / 幂等性 | PASS |
| Round92 传输引擎回归 | 23/23 |
| Round95 云枢局域网静态回归 | 29/29 |
| 安全源码回归 | 17/17 |
| 离线质量门禁 | XML 151/151；Kotlin 文件 396；路由 79、重复 0；资源引用 158、未解析 0；错误 0、警告 0 |
| shell `bash -n` | 两个 LocalSend 脚本通过 |

## 四、未完成与限制

- 已尝试 `./gradlew :app:compileDebugKotlin`，但 Gradle Wrapper 下载阶段因现有 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 失败，未进入 Kotlin 编译阶段。
- 当前环境没有 Flutter、Dart、Rust 和 Android SDK，未构建 LocalSend AAR、未完成宿主 Android 编译、未生成 APK。
- 没有真机或双设备互传测试；因此不能宣称 LocalSend 已经完全替换旧引擎或达到正式可用验收。
- 本轮没有把 220 条来源批量导入，也没有测试未经确认的来源脚本。规则兼容性回归使用静态检查和安全的合成场景。

## 五、下一步验收顺序

1. 在配置好锁定版本工具链的环境运行 `integrations/localsend/prepare_flutter_module.sh`。
2. 在 `integrations/localsend/upstream/app` 执行 `flutter pub get` 与 `flutter build aar`。
3. 执行 `integrations/localsend/finalize_host_integration.sh`，再运行宿主 `:app:compileDebugKotlin` 与 `:app:assembleDebug`。
4. 用两台 Android 设备分别与官方 LocalSend 完成发送/接收互操作，验证目录、多文件、文本、PIN、接受/拒绝、取消、后台通知、网络切换和校验。
5. 书源侧使用自建合成测试站点覆盖搜索、发现、详情、目录、章节正文、跨页、`java.put/get`、脚本字段和 JSONPath；通过后再对用户明确选择的来源做逐条适配诊断。
