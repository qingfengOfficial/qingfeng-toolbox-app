# 清风工具箱 v2.1 阅读中心升级记录（2026-10-10）

## 本轮变更

- 新增独立“阅读中心”，从首页与工具页的“小说阅读”入口进入；书架、在线书库、本地导入、阅读设置使用与音乐模块接近的悬浮液态玻璃胶囊导航和配色体系。
- 本地导入通过 Android 系统文件选择器和 SAF 授权，不扫描未经授权的目录。支持 TXT、EPUB、HTML、Markdown，以及可由现有文本解析器提取的文本类文件。
- EPUB 解析读取 `container.xml`、OPF manifest/spine 顺序及 XHTML/HTML 章节；对 ZIP 展开总量、单文件大小、条目数和章节数设限，且不会把大型图片/字体内容整体加载到内存。
- 新增线上书目适配：Gutendex / Project Gutenberg 公共领域目录、中文维基文库 MediaWiki API。提供书名/作者检索、作品信息入口、书架收藏和在线正文私有缓存；在线结果请求使用请求序号避免旧搜索结果覆盖新筛选结果。
- 新增自定义小说书源：支持 Legado/阅读书源 JSON 单对象或数组，通过文件、粘贴文本或 HTTP/HTTPS JSON 地址导入；导入前可预览并查看校验错误，书源可启用/停用、设为优先、编辑 JSON 规则、改名和删除。
- 自定义书源引擎支持常见 JSONPath、CSS 与 XPath 规则子集，支持基本 GET/POST 搜索、请求头、书籍信息/目录/正文提取及本地缓存。`js` / `webJs` 字段只保存不执行；依赖脚本、登录态或复杂反爬的网站不保证兼容。
- 阅读体验支持纸张/夜间/纯黑/系统主题、字号、行距、保持屏幕常亮、书签、章节标题识别、正文搜索、阅读位置保存与恢复，以及长文本达到安全上限时提示用户。
- 更新 `AppVersion.ANNOUNCEMENTS`，新增日期为 2026-10-10 的阅读中心升级公告；未更改版本号。

## GitHub / 在线来源选择

- Gutendex 项目说明：<https://github.com/garethbjohnson/gutendex>；运行中的目录 API：<https://gutendex.com/>。本项目通过该 API 查询 Project Gutenberg 的作品元数据和可读取的纯文本格式。
- 开源阅读器 LocalReader（MIT）：<https://github.com/ChengqianHuang/Reader>。其书架、进度、书签和 EPUB 阅读能力用于功能清单/设计评估；本次没有把该仓库的应用代码直接复制进清风工具箱。
- 中文维基文库 API：<https://zh.wikisource.org/w/api.php>。每个作品的版权期限和再利用许可可能因地区和作品而异，界面提醒用户查看来源页与许可信息。

当前接入的是上述公开目录，不是任意 GitHub 仓库抓取器，也不包含盗版/付费站点的自动采集。公共领域判断须按用户所在地区自行确认。

## 当前功能边界

- 本轮是“可用核心阅读链路”，并不等于市场上所有小说软件功能都已齐备。自定义源兼容的是常见非脚本规则子集，不等于完整支持所有 Legado 书源；不执行 JS 书源规则。账号/云同步、阅读统计看板、MOBI/AZW 正文解析、PDF 文本层抽取，以及 EPUB 的完整 CSS/图片排版仍未实现。EPUB 本轮抽取章节文本以提升兼容和稳态，复杂排版会被简化。
- 本地长文本最多读取 4 MiB 输入、最多展示 600,000 个字符；EPUB 另设总解压大小和条目数上限。限制用于防止异常文件耗尽内存，触发时会在阅读正文提示内容已截断。
- 在线正文第一次打开需要网络；成功读取后缓存到应用私有目录，可在之后无网络时打开已缓存内容。书架、书签、偏好与阅读进度本地保存。

## 检查与验证状态

- Android XML 文件：141 个，XML 解析错误 0。
- 路由、公告、网络权限、EPUB 读取器、在线缓存、保持屏幕常亮入口与自定义书源管理链路已做静态检查。XML 检查仍以当前源码资源目录为准。
- 对本轮相关 Kotlin 文件运行了独立 `kotlinc` 解析检查，未发现 `expecting`、`unexpected tokens`、`unclosed` 等语法解析诊断。但当前命令没有 Android SDK、AndroidX/Compose 依赖 classpath，编译器会报告大量外部符号未解析，因此这不是 Kotlin 类型检查或项目编译通过证明。
- 实际执行 `./gradlew :app:compileDebugKotlin --offline` 时，Gradle Wrapper 仍尝试从项目保留的腾讯镜像下载 Gradle 8.11.1，并在下载前因 DNS 解析失败（`UnknownHostException: mirrors.cloud.tencent.com`）退出；环境没有可用 Android SDK，因此本轮无法生成 APK，也未完成真机测试。
- 项目中的 `local.properties` 含有构建机的 SDK 路径 `/opt/android-sdk`。在其它电脑构建时请把 `sdk.dir` 改为该电脑的 Android SDK 路径；未修改原有 Gradle 镜像设置。
