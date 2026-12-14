# Round119 — 阅读器核心书源链路补齐

日期：2026-11-29  
基线：用户本轮上传的 `清风工具箱_v2.3_Round118_公告补充网盘解析与阅读器_20261122_src.tar.gz`（Round118 源码快照）

## 本轮范围

仅处理阅读器核心在线书源链路：书源搜索结果 → 书籍详情 → 目录 → 章节正文。没有新增书架体系、批注、阅读主题、阅读器设置或其他外围功能；不改音乐和视频模块。

## 实际修改

1. 在 `ReaderBookSourceRepository.kt` 增加 `ReaderSourceBookInfo`、`ReaderLoadedBook`，并为书源引擎池增加 `getBookInfo()` 与统一 `loadBook()` 接口。
2. 使用现有 Legado `AnalyzeRule` 和阅读器独立 Rhino 运行时解析 `ruleBookInfo`：详情初始化、书名、作者、简介、分类、字数、最新章节、更新时间、封面地址、目录地址。
3. 详情字段分别容错并写入阅读器日志；单个可选字段规则出错，不会阻断详情页和目录流程。
4. `loadBook()` 把详情和目录串成一次调用。详情页与目录地址相同时复用已取得的页面响应；目录地址不同时才单独请求目录页。
5. 详情解析和目录提取复用同一个 `ReaderSourceRuleData`，保留书源规则在 `java.put` 等方式设置的同次链路变量。
6. 原有 `listChapters()` 保留并委托给新链路，兼容书架重新打开等既有入口。
7. `ReaderHubScreen.kt` 打开搜索结果时改用统一链路，在书籍信息区展示详情字段，并将获取到的书名、作者和封面同步到本地书架条目。
8. 保留阅读器 Rhino 与音乐 QuickJS 的运行时隔离；保留宽松书源导入，不增加强制书源校验门槛。

## 验证结果

本轮针对性回归均通过：

- Round119 详情/目录链路契约：16/16
- 自定义书源阅读流程：11/11
- Reader/音乐运行时隔离：10/10
- Reader Rhino 生命周期：10/10
- 书源导入兼容：11/11
- 书源上下文传递：7/7
- Reader 引擎池生命周期：13/13
- 既有 Round100、Round109–Round117 的相关阅读器回归脚本通过（包括跨阶段会话、搜索请求选项、Legado 适配、HTML 分页、EPUB、SAF、跨章节选择、批注同步、在线诊断和登录会话等）。

全项目静态质量门通过：151/151 XML、458 个 Kotlin 源文件扫描、80 个导航目标无重复路由、159 个资源引用无缺失，0 错误、0 警告。

## 未完成的验证边界

已执行 `./gradlew :app:compileDebugKotlin --stacktrace`。构建未进入 Gradle/Kotlin 编译阶段：Wrapper 下载原工程配置的 `https://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip` 时，运行环境 DNS 返回 `UnknownHostException: mirrors.cloud.tencent.com`。

本轮没有修改 Gradle 镜像配置。由于 Wrapper 无法下载，不能声称 Kotlin 编译通过；本轮也没有生成 APK、进行真实网站书源连通性测试或真机验证。静态回归通过不等于已经完成发布验证。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt`
- `tools/test_round96_reader_context.py`（将旧的调用次数断言改为验证新链路上下文契约，并修正 JS 规则能力断言的文件归属）
- `tools/test_round119_reader_core_book_info.py`（新增）
