# 清风工具箱 v2.2 · Round100 更新公告

## 阅读书源取链

- 阅读侧继续独立使用 Rhino + Legado `AnalyzeRule` / `AnalyzeUrl`，音乐侧仍使用原有 QuickJS 音源链路；本轮没有修改音乐取链或播放代码。
- 修正 Round99 会话连续性遗漏：普通 Legado `AnalyzeRule.java.put/get` 与 `AnalyzeUrl.java.put/get` 原先主要写入当次 `RuleData`，新建目录/章节上下文后无法保证读取到先前变量。现在经可选 `RuleScriptEvaluator` 钩子同步到阅读专属 Rhino 会话。
- 阅读书源的 Cookie/Cache 命名空间按书源 ID 隔离；同一书源由引擎池串行执行，避免并发写入同一个 Rhino scope。
- Rhino 会话存储增加上限：变量名长度限制、单值 64 KiB、Cookie 16 KiB、章节内容 4 MiB、会话最多 256 项，防止无限写入。
- 搜索请求选项支持 `method`、`body`、`charset`、嵌套 `headers` 及常见直接请求头；合并时检查非法字符并拒绝 Host、Content-Length 等 hop-by-hop/危险头。
- 对声明 `webView=true` 的书源记录能力提示：当前 HTTP 通道不是完整 WebView，不会假装支持浏览器脚本环境。

## 220 条书源离线结构审计

- 220/220 项均可解析为 JSON 对象；五个主要规则组在结构上均存在。
- 98 条搜索地址带有请求选项对象；131 条包含脚本标记（仅扫描标记，不执行脚本）。
- 本轮只输出字段统计，不访问书源站点，不执行导入 JS，也不打印来源名称、URL、Cookie 或规则正文。
- 结构完整不等于站点当前可用。由于书源数据含有不适合未成年用户访问的来源，本轮不访问或启用此类来源；也没有宣称 220 条已完成真实联网四阶段测试。

## 验证与限制

- Round100 定向静态回归 100/100（包含音乐/阅读边界 10/10、自定义书源阅读流程 11/11）；Rhino JVM 会话冒烟 8/8。
- 全项目离线静态质量门禁：151/151 XML、398 个 Kotlin 文件扫描、0 错误、0 警告。
- `:app:compileDebugKotlin` 仍未启动：Gradle Wrapper 下载 Gradle 8.11.1 时，既定镜像 `mirrors.cloud.tencent.com` DNS 解析失败。本轮没有更改镜像，没有生成 APK，也没有真机验收。
- 会话目前按书源范围存储，不是每本书独立的隔离会话；新搜索、LRU 淘汰或引擎关闭会清理会话。后续需要结合单本书 ID/URL 设计细粒度会话，避免同一书源下不同书目之间的自定义变量串用。
- Rhino 对任意恶意/死循环脚本仍缺少可验证的硬中断能力；静态检查和 JVM 冒烟不能代替真实 Android 运行测试。
