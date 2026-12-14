# 清风工具箱 v2.3 发布说明

**版本：** 2.3  
**versionCode：** 93  
**日期：** 2026-12-09（源码进展记录）  
**源码进展基线：** Round134（Round102 发布基线）

v2.3 聚焦阅读书源执行稳定性和局域网断点续传可靠性。阅读和音乐继续采用独立 JS 引擎：阅读 Rhino、音乐 QuickJS；不会混用两套取链业务逻辑。

**Round223 本地音乐信息编辑（2026-12-09）：** 播放页歌曲信息面板新增“编辑歌曲信息”：本地 content/file 曲目可编辑标题、歌手、专辑、专辑艺术家、年份、曲风、曲目编号、作曲，并可选择自定义封面。编辑结果保存在本机 `music_metadata_overrides_v1` 覆盖层，不写入音频文件本身；播放页、队列、本地音乐库扫描和重启恢复都会应用该覆盖。修复两个来源标签错误：歌词匹配不再覆盖实际音频音源；本地歌曲联网补封面不再把在线平台写成音源/音质。筛选本地音乐库、重启恢复和封面选择均走 IO/缓存，避免在主线程读写偏好设置。本轮已补做 `:app:compileDebugKotlin` 编译验证（BUILD SUCCESSFUL，0 错误 / 365 警告），顺带修复 `WidgetBackdropRenderer.kt` 中 3 处 `Color.transparent` 误用，并用 `:app:assembleDebug` 产出 debug 签名 APK（`com.toolbox.allinone` 2.3 / versionCode 93；arm64-v8a 约 181 MB、universal 约 222 MB）。

**Round222 音乐歌曲信息（2026-12-09）：** 播放页歌曲信息面板改为“概览 / 音质 / 来源 / 歌词”四分区。本地音频通过 `MediaExtractor` + `MediaMetadataRetriever` + ID3v2/FLAC Vorbis Comment 读取实测码率、采样率、声道、位深、编码、文件大小，以及专辑艺术家、年份、曲风、曲目编号、作曲；在线流明确标注“在线流未返回”。音质区显示实际/请求音质、网络策略后的有效请求、回退原因；来源区显示取链方式、链接有效期、接口模式、来源主机与音源健康；歌词区显示本地/内嵌/在线 ID/精确/相似/LrcLib 来源、匹配方式和时间偏移。歌词页新增 ±10 秒、0.2 秒步进的偏移校准，迷你播放器补充专辑/音源/音质行。本轮只改源码，未编译、未打包 APK。

**Round134 工程基建（2026-12-03）：** 移除 `gradle.properties` 中硬编码的 AAPT2 路径；新增 19 个 JVM 单元测试（版本比较、书源响应解码、日志脱敏）、GitHub Actions 构建工作流、`BUILD.md` 与 `.gitignore`；YunX `AppDatabase` 开启 `exportSchema`。首次真实编译暴露并修复 Kotlin 2.4 DSL、Manifest maxSdkVersion 冲突、Room 2.6.1 KSP 的 `unexpected jvm signature V`（Room 2.8.5 + App KSP），以及 11 个源码错误。`:app:assembleDebug` 通过，产出 约 220 MB debug APK；`:app:testDebugUnitTest` 19/19 通过。本轮无用户可见功能变化，不提升版本号；真机、双设备、真实账号与 Lint 已执行但未通过（80 errors/950 warnings）。详见 `reports/ROUND134_BUILD_BASELINE_20261203.md`。

阅读侧增强书目会话隔离、JS 规则前缀兼容和网页字符集识别。传输侧修复续传取消/准备竞态、过期凭据恢复与服务端 I/O 错误分类。

**阅读技术演进记录：** Round112 已把远程书源 `@html` 内容接入 Legado measured-page 分页，但当时仅覆盖常见 HTML/CSS 子集，不是完整浏览器排版；Round113 随后接入本地 HTML/EPUB 2/3，Round114 补充 SAF 授权图片、EPUB 内部锚点和纵向图文页面。各轮的 CSS 覆盖范围、测试与设备验收边界以对应源码报告为准。

**最新源码进展：** Round133 为视频播放器增加系统 DownloadManager 渐进式单文件下载（仅 MP4/MKV/MOV/WebM/AVI/TS 等直链，不含 HLS/DASH manifest）；Round132 完成天气 Provider 连通性测试、实际来源/备用源与分项请求诊断、缓存时间和来源标识；Round131 加固文件管理器 SAF 目录统计与 ZIP 创建的递归预算；Round130 将 YunX 八个平台的转存目录选择流程统一为清风内嵌样式并显示实时目标路径；Round129 完成 YunX 内嵌解析结果平台/文件类型标识与取链弹窗信息展示；Round128 优化下载卡片状态徽标、进度百分比和文件夹子任务视觉层；Round127 完成解析、账号、下载工作区的清风品牌适配；Round126 将 YunX 工作台直接嵌入清风工具箱 Compose 导航，使用清风全局主题与返回入口，不再额外启动第二个 Activity；Round125 云枢已知长度文件断点续传与 LocalSend 原生核心状态保持不变。Round117 在 Round116 基础上加入跨章节 UTF-16 双端点选择和跨章批注锚点，选区可在相邻远程章节间延伸；Android 原生选择通过系统 TextView 选择面板提供，分页 Canvas 上的拖拽端点仍由阅读器绘制。批注支持跨章保存和 JSON 手动导入合并，不是云端实时同步。书源端新增逐源 AES-GCM 加密持久化 CookieStore、Legado loginUi 表单、loginUrl/loginJs/loginCheckJs、用户主动选择的 Keystore 凭据保存与自动刷新。阅读 Rhino 的动态 GET/POST 请求共用 Cookie 会话。书源编辑加入常用字段可视化编辑和高级 JSON 模式；在线诊断按用户点击执行搜索、目录、首章正文三阶段真实请求。复杂验证码/多步签名仍需站点脚本适配，当前没有任意真实书源登录验收，也没有设备手势验收。

**发布状态：源码候选包。** 当前尚未完成 Android 全工程编译、APK 构建、签名验证及双设备真机互传验收。完成这些项目之前，不应把此源码包标记为已通过设备验收的正式商店发行版。

## Round133 — 视频渐进式直链下载与 AI 交接（2026-12-03）

- 视频播放设置新增“下载到本机”，使用 Android 系统 DownloadManager，将支持的单文件直链保存到 Movies/清风影厅。
- URL 继续通过现有安全策略；本地媒体、HLS/DASH manifest 和不在白名单的文件扩展名会被拒绝；请求头做数量/长度/格式限制，并按来源同源规则附加凭据。
- 系统下载通知负责进度和完成状态；本轮没有新增应用内下载任务管理界面，也没有实现流媒体分片和合并。
- 新增全项目 AI 开发总文档与 Round133 交接文档，明确当前模块边界、不可变用户要求、源代码地图和未验收事项。
- Round133 静态视频下载契约 16/16，既有视频布局/IO/导航/动效与 UI 回归通过；未运行 Gradle、APK 或设备下载测试，后续由用户本地验收。

## Round132 — 天气数据源诊断与缓存状态优化（2026-12-02）

- 天气设置支持对当前编辑的 Provider 配置执行只读实时天气连通性测试，反馈来源、耗时、HTTP 状态、备用源使用情况；不保存未确认的设置，不覆盖凭据，诊断文本隐藏密钥和完整 URL。
- 天气主页按实际响应路径展示数据来源。主源失败后由 Open-Meteo 成功回退时会显示回退；小时/逐日/AQI/预警/生活指数按分项区分接口请求失败与 Provider 不支持。成功返回空预警与预警请求失败不再混为一类。
- 缓存诊断元数据并提示上次成功数据时间，旧缓存继续兼容。未新增 MET Norway，不改变现有 Provider 凭据槽位与许可策略。
- 专项天气诊断 20/20，天气定位 13/13，播放/天气/闹钟 31/31，Round58 首页天气/小组件/文件 16/16，Round131 文件安全 13/13；静态门禁通过。服务层三个 Kotlin 文件已用 Kotlin 1.9 和轻量 Android/JSON stub 单独编译验证，此结果不等于 Android/Compose 工程构建。按用户分工，本轮未执行 Gradle 或 APK 构建。

## Round130 — YunX 八平台转存目录选择清风化（2026-12-02）

- 夸克、迅雷、百度、139、UC、123、115、光鸭八个平台的转存选择步骤现在显示实时目标路径（根目录及当前层级）和当前目录可进入的子文件夹数量。
- 内嵌目录行复用清风的文件类型标记与细描边；目标摘要及数量标签补齐简体中文、繁体中文、英语、法语和日语资源。
- 新样式只在 `embeddedInToolbox=true` 启用。原目录导航、平台目录标识、重试、确认转存和 `saveToCloud` ViewModel 调用不变；没有修改解析或转存请求、分享文件模型、账号凭证、下载 URL、旧下载记录、Room schema 或迁移。
- Round130 专项源码契约 45/45；历史 YunX 回归 15/15、13/13、10/10、15/15、42/42、17/17 通过。Android 全工程编译、APK、真机 UI 与真实平台转存验收未完成。

## Round129 — YunX 解析结果与取链界面清风化（2026-12-02）

- 内嵌结果页展示实际识别的平台与当前目录，并为文件夹、图片、视频、音频、文本、文档、压缩包和安装包增加轻量类型标签。
- 取链弹窗显示平台、直链/HLS 类型和已知大小；原始下载地址仍按原值显示、复制，启动下载仍调用原有 ViewModel。
- 仅修改内嵌模式的展示层，独立 YunX 样式与解析/下载行为保持不变；没有更改下载 URL、数据模型、旧记录、Room schema 或迁移，也没有新增 URL 加密。
- 专项契约 14/14，历史回归与静态门禁通过。Gradle Wrapper 因 `mirrors.cloud.tencent.com` DNS 失败未能下载，故未完成 Android 编译、APK、真机及真实网盘验收。

## Round128 — YunX 下载任务状态与进度卡片优化（2026-12-02）

- 清风内嵌下载任务卡片用状态徽标区分等待、下载、暂停、失败、完成和合并中；存在可计算进度时显示百分比。原错误原因、速度、剩余时间、主操作与长按菜单保持不变。
- 文件夹任务组与子任务行在内嵌模式下统一圆角和细描边；独立 YunX Activity 模式保留原卡片样式。
- 只改展示层，不改 DownloadTaskEntity、任务状态机、下载 URL、旧任务记录、Room schema 或迁移。Android 全工程编译、APK、真机页面和真实网盘下载验收尚未完成。

## Round127 — YunX 三个核心工作区清风化（2026-12-01）

- 解析、账号、下载三个工作区在清风内嵌模式增加清风主题说明卡；独立 YunX 模式不变。原业务内核、URL 字段、旧下载记录和数据库结构不变。
- 专项契约 10/10；Android 编译、APK 和真机验收未完成。

## Round126 — YunX 工作台接入清风原生 Compose 页面（2026-12-01）

- 网盘解析页面直接在清风工具箱 Compose Navigation 中承载 YunX `MainScreen`；不再通过中间入口启动第二个 YunX `MainActivity`。继承清风工具箱全局主题，显示“清风网盘解析”品牌标题与当前功能页，提供返回工具箱入口。
- 内嵌时跳过 YunX 独立应用首次启动介绍引导；仍保留原 Activity 和 deep-link alias 供外部分享链接、系统链接与下载通知使用。
- YunX 解析/账号/下载/预览业务核心未改写；没有改动 URL 字段、旧下载任务、Room version 24 或迁移；没有新增 URL 字段加密。音乐、视频、LocalSend 和云枢未修改。
- 入口检查 17/17、YunX 集成检查 42/42、Round107 分享识别 JVM smoke 通过，231 个 XML 解析通过。Android Gradle 编译在原有 Wrapper DNS 下载阶段失败，未生成 APK，也未完成真机界面/在线网盘验收。

## Round125 — 云枢下载断点续传与 LocalSend 核心复核（2026-12-01）

- 云枢已知长度文件采用应用私有暂存文件，保存已验证远端摘要和接收偏移；网络中断后重新下载同一设备的同一文件时使用 HTTP Range 继续接收。对 HTTP 206 / Content-Range / 总长度和 SHA-256 进行验证；若远端忽略 Range，会从零开始完整下载，不会将完整响应错误追加到旧片段。
- 校验完成前不把暂存文件写入用户选择的目标文件。目标写入失败时保留已校验检查点；最多保留 5 份，7 天清理。未知大小的文件仍使用一次性下载。服务端每次请求均会预读文件计算 SHA-256，重试会产生额外 I/O 和启动等待。
- LocalSend 核心复核确认：原生 Kotlin/Compose 实现覆盖发现注册、文件与文件夹发送、接收审批、取消、进度、SHA-256、信任和历史；另有仅供受信任清风 mTLS 节点的自有续传扩展。扩展不是 LocalSend v2.2 标准，官方客户端续传能力不能据此推定。AAR 与 Boom 均不接入。
- Round125 JVM smoke 13/13、源码契约 18/18；历史云枢长度/摘要和 LocalSend 核心契约继续通过。Android 全工程编译、双设备真机互传和官方客户端跨版本互通未完成。

## Round122 — 云枢下载完整性校验（2026-11-30）

- 云枢下载按目录列出的文件大小与 HTTP Content-Length、实际写入字节数进行一致性校验，只接受完整 HTTP 200 响应。
- 下载异常后尝试删除当前选择的 SAF 目标文件；若 Provider 不支持删除或清理失败，会明确提示可能留下不完整文件。
- Round122 源码契约 11/11、独立 Kotlin/JVM 长度逻辑 smoke 8/8；Round104 云枢 26/26、Round95 云枢 31/31、Round103 LocalSend 22/22。
- 未完成内容级 SHA-256 校验、客户端断点续传、IPv6 和双设备真机验收。此项改进不代表云枢已通过端到端设备验收。Android Gradle 编译仍受既有 Wrapper 镜像 DNS 阻断，无 APK 或真机结果。

## Round121 — 阅读器核心书源链路收尾（2026-11-30）

- 在线诊断与实际打开书籍共用 `loadBook()`，分别报告书籍详情（书名、作者、封面状态）、目录和首章正文。
- 已停用书源在章节请求前即被拦截，不再先做登录/Cookie 检查。
- 多书源聚合搜索的 15 秒超时反馈改为准确区分部分结果、超时无结果和已完成但部分来源失败。
- Round121 专项契约 8/8；Round120 报告中的 19 个阅读器相关回归入口重新执行均通过。
- 当前阅读器核心源码具备搜索 → 详情 → 目录 → 单章正文链路；仍未完成真实第三方来源端到端验收、Android 全工程编译、APK 构建、安装和真机验收。

## Round120 — 书源 HTTP 响应兼容（2026-11-29）

- 主书源 HTTP 与 Rhino `java.ajax` 共用有界响应解码器；优先识别 BOM、HTTP charset、书源显式响应编码和 HTML meta/XML 声明，支持 gzip、zlib deflate 和 raw deflate。
- Round120 独立 Kotlin/JVM 解码 smoke 8/8；真实在线网站响应尚未逐源验证。
- Gradle Wrapper 下载原工程配置的 Gradle 9.0.0 分发包时因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 中止，未进入 Android 编译；没有 APK 或真机结果。未修改 Gradle 镜像。

## Round119 — 书籍详情与目录链路（2026-11-29）

- 搜索结果打开后统一请求书籍详情和目录，详情字段涵盖名称、作者、简介、分类、字数、最新章节、更新时间、封面和目录地址；详情页与目录页相同则复用响应。
- 详情与目录复用 Legado AnalyzeRule 和 Reader Rhino 上下文；保留原有 `listChapters()` 兼容入口。
- Round119 核心详情契约 16/16；未完成任意第三方站点在线验收。

## Round118 — 关于页面、公告中心与启动更新检查（2026-11-22）

- “关于”页面分成工具箱与作者两个信息区。工具箱区使用应用启动图标，介绍产品定位、主要能力、版本、包名、Android 最低版本、技术架构和项目仓库；作者区使用作者头像并提供作者个人主页；项目仓库入口留在工具箱产品信息栏。
- 公告界面突出最新公告，历史公告默认折叠，点击查看详情；底部统一标记已读，首页和设置页的公告状态一致。
- 每次应用 Activity 回到前台都会重新检查 GitHub latest Release；版本号使用 SemVer 风格数字段和预发布版本优先级比较。同一个 Release 在当前进程内仅弹出一次，避免用户从下载页面返回时反复打扰；重新启动应用后重新检查。新版本弹窗包含版本对比、公告正文和发布页/APK 入口；启动检查遇到无更新和网络异常时不打断使用。设置页手动检查会分辨网络失败、远端未发布当前源码版本和确实没有更新。
- 当前 GitHub 仓库的公开 latest Release 为 v2.2，低于本地 v2.3，因此不会提示将 v2.2 安装到 v2.3 上。要触发新版本弹窗，需要先在该仓库发布版本号高于本地的 Release。
- 当前版本号不变：v2.3 / versionCode 5。本轮源码修改不等于远端 GitHub Release 已发布，也不等于 APK 已构建或通过设备验收。

## Round117 — 跨章节选区、书源登录、Cookie 与可视化规则（2026-11-22）

- 阅读器新增章节索引 + UTF-16 偏移双端点选区；相邻远程章节之间可通过视口边缘延伸，批注保存起止章节位置并可在范围内的章节加载/绘制。
- 系统文本选择面板使用 Android 原生 TextView 选择机制；Canvas 页中的选择端点仍为 Compose/Canvas 绘制手柄。跨设备批注通过 JSON 手动合并，不是实时网络同步。
- 每个书源有独立的 Keystore AES-GCM CookieStore，书源请求和 Rhino `java.ajax` 共用 CookieStore；Expires-only 日期会被转换为剩余 Max-Age，Max-Age 优先。Legado `loginUi` 字段表单支持登录 URL/脚本、状态检测和用户自选的本地加密凭据保存；保存凭据后，在 `loginCheckJs` 检测会话失效时可尝试自动重新登录。
- 书源规则编辑支持常用字段可视化编辑和高级 JSON；在线诊断按需实际执行搜索、目录和正文请求并标注失败阶段。
- 复杂验证码、短信/邮件校验、多阶段签名仍需站点脚本适配；原生选择尚未内嵌 Canvas glyph，批注不是云端自动同步；未做任意真实站点兼容性保证。

验证：Round117 源码契约 38/38、跨章节 UTF-16 模型 JVM smoke 14/14、Cookie Expires 解析 JVM smoke 6/6，Round116 至 Round109 阅读/书源/EPUB/Curl/隔离回归见 `reports/ROUND117_REGRESSION_TESTS_20261122.txt` 与 `reports/ROUND117_READER_CROSSCHAPTER_LOGIN_COOKIE_RULES_DIAGNOSTICS_20261122.md`。Android Gradle Wrapper 下载原有 Gradle 9.0.0 时因 `mirrors.cloud.tencent.com` DNS 失败，未进入 Gradle 启动，无 APK、无设备验收；Gradle 镜像保持不变。应用仍为 v2.3 / versionCode 5。

## Round115 — 跨页连续选择与边缘自动滚动（2026-11-21）

长按选择的手势识别从单页绘制宿主提升到整个阅读视口，避免切页时触点流被单页 Compose 生命周期中断。纵向阅读在视口上下边缘持续自动滚动并按当前可见 measured page 更新 UTF-16 选区；固定分页和 Curl 模式在左右边缘停留时自动翻页，等页索引提交后继续扩展范围。Curl 手势层按长按时间取消未识别的翻页样本。

验证：Round115 source-contract 20/20、纯 Kotlin/JVM 选区几何 smoke 19/19；`AppVersion.kt` 通过最小 SharedPreferences 接口桩 Kotlin 编译；Round114/113/112/111/110/109 和阅读/音乐隔离历史回归通过。静态检查和接口桩编译不等于 Android 全工程编译或 Compose 设备触控测试。Android Gradle Wrapper 下载既有 Gradle 9.0.0 时仍受 `mirrors.cloud.tencent.com` DNS 失败影响，未启动 Gradle，无 APK、无真机验收。


## Round116 · 2026-11-22

- 分页选区起止拖拽手柄与字符偏移映射。
- 批注 JSON 导入合并、更新时间冲突解决和删除墓碑。
- 阅读 Rhino 动态 GET/POST 请求、请求头/正文/charset、重定向 Set-Cookie 和主机级 Cookie 隔离。
- 尚未交付：跨章节连续拖拽选区、完整 loginUi/loginJs 登录界面、持久化 Cookie 自动刷新、可视化规则编辑器和实际网络诊断请求链。
- Round116 定向契约测试 21/21；历史阅读回归通过项及未执行项见 `reports/ROUND116_FINAL_VALIDATION_20261122.txt`。Android Gradle 编译受既有镜像 DNS 阻断，未产出 APK。


## Round131 — 文件管理器目录统计与 ZIP 创建安全增强（2026-12-02）
- SAF 目录属性递归统计增加条目数、目录深度、累计字节预算和协程取消检查，并检测重复目录引用。
- ZIP 创建增加条目、深度和实际读取字节上限，Provider 声明大小与流式读取量双重核对；失败时清理私有临时归档。
- 属性统计失败会向用户展示原因，并确保 busy 状态恢复。Round131 专项 13/13，历史文件管理、转换、权限与传输相关静态回归通过。
- Android 编译与 APK 构建由用户本地执行；本轮没有运行 Gradle、APK 或真机测试。
