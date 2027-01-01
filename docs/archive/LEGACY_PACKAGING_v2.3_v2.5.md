# 历史源码包与发布说明归档（v2.3 / v2.5，已合并）

> 原根目录 `V2.3_PACKAGE_CLEANUP_REPORT.md`、`V2.3_PACKAGE_VALIDATION.txt`、`RELEASE_KIT_v2.5.md` 已合并归档。

<!-- ARCHIVE_START:V2.3_PACKAGE_CLEANUP_REPORT.md -->

## v2.3 源码包整理报告（V2.3_PACKAGE_CLEANUP_REPORT.md）

# 清风工具箱 v2.3 源码包整理报告

日期：2026-11-13  
基线：v2.2 Round102  
目标版本：v2.3（versionCode 5）

## 版本信息同步
- `app/build.gradle.kts`：versionName 更新为 `2.3`，versionCode 更新为 `5`。
- `AppVersion.NAME/CODE` 同步为 `2.3/5`。
- 更新应用内最新公告 ID、标题和正文，保留历史公告列表。
- 更新 Settings/自动更新界面的版本回退值。
- 更新 README、User-Agent 应用版本标识、离线质量门禁预期版本。

## 源码包整理
- ZIP 根目录直接为工程根目录，解压后可直接导入 Android Studio，不再多套一层 `src/`。
- 保留 Android 源码、Gradle Wrapper、LocalSend 上游集成源码、第三方许可、工具脚本和 Round 历史报告。
- 排除本地 `local.properties`、签名密钥、构建缓存目录、IDE 私有目录、Python 缓存和临时日志。
- 生成 `PACKAGE_FILE_INDEX.sha256`，覆盖包内所有其他文件。
- 保留 Gradle/AGP/Kotlin 版本与原仓库配置；未修改 Gradle 镜像源。

## 版本说明
v2.3 是源码版本升级，不表示 APK 已构建或已发布。当前基线仍未完成 Android 全工程编译、签名 APK 和双设备真机验收。

## Round126 源码包自动清理（2026-12-01）
- 新增 Round126 后，检测到 Round120–Round126 共 7 个 v2.3 源码归档包，超过用户设定的最多保留 5 份。
- 清理最旧的 Round120 与 Round121 归档，保留 Round122、Round123、Round124、Round125、Round126 五份最新源码包。
- 本轮源码归档排除本地 `local.properties`、签名密钥、构建缓存、`.git` 与 IDE 私有状态；`PACKAGE_FILE_INDEX.sha256` 覆盖归档内其余文件并已逐项校验。
- 新归档：`清风工具箱_v2.3_Round126_YunX清风原生UI嵌入_20261201_src.tar.gz`；归档 SHA-256 以交付时单独给出的校验值为准，避免在包内自我引用造成校验值变化。
- Round126 仍是源码候选包；Android 编译、APK 与设备验收未完成。


## Round133 源码文档和目录整理（2026-12-03）

- 新增 `docs/AI_DEVELOPMENT_MASTER_GUIDE.md`，覆盖工程配置基线、模块地图、业务与数据边界、主要完成状态、未完成项、静态/设备验收流程和下一位 AI 的工作约束。
- 新增 `docs/AI_HANDOFF_ROUND133.md`，说明本轮代码改动、文件清单、测试结果、禁止误报的项目状态及下一步执行顺序。
- 修正 `ARCHITECTURE.md` 中已过期的 LocalSend Flutter/AAR 和 YunX Activity 集成描述，保留旧方案作为历史记录，并以 Round133 当前源码校正为准。
- 根目录历史 Round99–102、Round83/92/94/95/98/118 文件移至 `reports/history/root-legacy/`；天气历史材料移至 `reports/history/weather/`；Round97/Round59 记录分主题归档；Round93 测试快照移至 `tools/legacy/round93_snapshot/`。
- 完整版 QF Resume V1 历史设计文档保留并移至 `docs/design/`；删除一份无项目引用的一次性脚本 `refine_cards.py` 和临时 `javac.*.args` 文件。旧资料未因过期而整体删除。
- 源码索引已重新生成并完成 1,806/1,806 项 SHA-256 校验；外层 tar.gz 已验证包含 1,807 个普通文件且关键交接文件齐全。本地旧源码归档已按用户要求清理：删除 Round126、Round127、Round128，保留 Round129–Round133 最新 5 份。
- 本轮不修改 Gradle 镜像、Wrapper、AGP、Kotlin 或版本号；不运行 Gradle/APK 构建，编译和真机验收由用户执行。

<!-- ARCHIVE_END:V2.3_PACKAGE_CLEANUP_REPORT.md -->

<!-- ARCHIVE_START:V2.3_PACKAGE_VALIDATION.txt -->

## v2.3 源码包校验记录（V2.3_PACKAGE_VALIDATION.txt）

清风工具箱 v2.3 Round133 当前源码包验证
日期：2026-12-03
当前源码状态：Round133 源码候选包；版本仍为 versionName=2.3 / versionCode=5。

本次静态验证：
- Round133 视频下载契约 16/16。
- 视频播放器布局 12/12；Round42 视频 IO 13/13；Round51 导航 6/6。
- Reader/Video 动效 12/12；Round66 UI 18/18；Reader/Video UI 回归 11/11。
- 离线质量门禁：XML 151/151；Kotlin 文件扫描 464；Compose 导航声明 80，重复路由 0；资源引用 159，未解析 0；错误 0，警告 0。

Round133 本次源码包整理：
- 根目录历史记录按主题迁入 reports/history；Round93 历史测试快照迁入 tools/legacy。
- 新增 docs/AI_DEVELOPMENT_MASTER_GUIDE.md 与 docs/AI_HANDOFF_ROUND133.md；ARCHITECTURE.md 已修正当前 LocalSend/YunX 路线事实。
- 保留历史源码/设计/许可资料；只删除临时 javac 参数文件和无项目引用的一次性 refine_cards.py。
- 当前包内共有 1,807 个普通文件；PACKAGE_FILE_INDEX.sha256 覆盖其余 1,806 个文件（索引自身不自引用），sha256sum -c 逐项校验结果为 1,806/1,806 PASS。

明确未执行：
- 未运行 Gradle Wrapper、:app:compileDebugKotlin 或 :app:assembleDebug。
- 未构建 APK、未安装、未做模拟器/真机测试。
- 未做真实 DownloadManager 网络任务、LocalSend 双设备互通、Reader 真实书源和 YunX 真实账号/平台验收。

历史 Round103/112 及更早检查数据保留在本文件后续段落，只代表各自历史源码基线，不代表 Round133 的当前检查数量或当前实现状态。

------------------------------------------------------------

清风工具箱 v2.3 源码包整理验证
日期：2026-11-13

版本元数据：Gradle versionName=2.3 / versionCode=5；AppVersion NAME=2.3 / CODE=5。
应用内最新公告：v2.3 阅读与局域网传输稳定性升级。
README、CHANGELOG、RELEASE_NOTES、发布检查清单已同步。
离线质量门禁：151/151 XML；398 个 Kotlin 文件扫描；79 个导航声明无重复路由；158 个资源引用无缺失；0 errors / 0 warnings。
源码包文件索引：2012 个文件条目全部 SHA-256 匹配。
ZIP：2013 个条目，ZipFile.testzip() 通过；工程根目录无额外 src/ 嵌套。
敏感/本地文件检查：未包含 local.properties、keystore/jks、build/.gradle/.idea/.git/Python cache。

未完成：Android Gradle 编译、APK 构建、release 签名和双设备真机验收。不得将静态质量门禁等同于编译或真机通过。


Round103 局域网传输中心统一（2026-11-20）
- `file_share` 与历史 `cloud_lan_share` 路由映射到同一 Compose 局域网传输中心；文件工具页/工具中心只显示一个局域网传输入口。
- 旧 CloudLanShareService 在进入中心时停止；清除旧分享偏好并释放 persisted SAF tree permission。
- LocalSend 系统分享接入使用 ACTION_SEND / ACTION_SEND_MULTIPLE、EXTRA_STREAM、ClipData、只读 URI 授权，并通过 MethodChannel 请求 Send/Receive tab。
- LocalSend 上游发送链接模式和接收页网页上传入口隐藏；当前应用 UI 只公开设备间传输。
- Round103 专项静态回归 21/21；Round95 静态断言更新后 30/30；Round96 集成就绪检查 9/9；Round88/90/91/92 既有专项分别 14/14、32/32、12/12、23/23；天气 Round4 13/13。
- 离线质量门禁：151/151 XML，399 Kotlin 文件扫描，79 路由无重复，158 资源引用无缺失，0 errors / 0 warnings。
- Flutter AAR 未构建：Flutter/Dart/Rust/Cargo 未安装；Gradle 宿主编译因 Tencent 镜像 DNS UnknownHostException 未启动。未生成 APK、未做真机/双设备验收。
- Round103 最终源码文件索引：2027 个文件条目（不含索引文件本身），已重新计算 SHA-256；不包含 local.properties、真实签名 keystore、build/.gradle/.idea/.git 或 Python cache。
- 当前源码包是候选源码，不是已构建 APK；LocalSend Flutter AAR/宿主编译/真机和双设备验收尚未通过。


Round112 阅读器 HTML/CSS 正文到分页链路（2026-11-21）
- 新增远程书源 @html 保留、相对资源 URL 解析、基础 CSS/HTML measured-page 映射和正文缓存 schema bump。
- Round112 HTML pagination 39/39；Round111/110/109/阅读音乐隔离分别 33/33、16/16、14/14、10/10；换行核心 JVM smoke 3/3。
- HTML 适配器仅以最小 Android/Jsoup/Legado 接口桩完成 Kotlin 语法编译；不等于真实 Jsoup DOM 或 Android 全工程类型检查。
- 离线质量门禁 151/151 XML、449 Kotlin 文件、0 错误/0 警告。
- Android Gradle 编译尝试仍在 Wrapper 下载原有 Gradle 9.0.0-all.zip 时因 mirrors.cloud.tencent.com DNS UnknownHostException 失败；未生成 APK、未做真机测试。未修改镜像源。
- 本地 HTML/EPUB、外部 CSS、完整 CSS 盒模型、可点击链接、跨页选择和批注编辑/导出尚未完成。


Round112 final delta (2026-11-21)
- HTML measured-page contract assertions rerun after ordered-list and nested paragraph fixes: 39/39.
- Round111/110/109/reader-music boundary suites rerun: 33/33, 16/16, 14/14, 10/10.
- Actual Kotlin line-break core JVM smoke: 3/3. Adapter/AppVersion local kotlinc shim checks passed; neither is an Android full build.
- Offline quality gate: XML 151/151; 449 Kotlin files; 80 destination declarations; 0 duplicate routes; 158 resource references; 0 unresolved; 0 errors / 0 warnings.
- Android Gradle compile remains blocked before Gradle startup by DNS failure while downloading the unchanged wrapper distribution; no APK or device test.
- Final validation details: reports/ROUND112_STATIC_CHECKS_20261121.txt and reports/ROUND112_GRADLE_COMPILE_20261121.log.

<!-- ARCHIVE_END:V2.3_PACKAGE_VALIDATION.txt -->

<!-- ARCHIVE_START:RELEASE_KIT_v2.5.md -->

## v2.5 发布套件说明（RELEASE_KIT_v2.5.md）

# 清风工具箱 v2.5 更新公告

**版本**：v2.5（versionCode 25）· 2026-12-14
**包名**：com.toolbox.allinone · Android 10+（minSdk 29 / targetSdk 35）
**安装包**：arm64-v8a 166 MB / universal 225 MB / x86_64 173 MB
**对比基线**：上一个公开版本 v2.2（versionCode 4，2026-11-08）

下面按模块列出相对 v2.2 的全部变化。

【图片查看】
· 新增全屏看图器：黑底、单击隐藏工具栏、双指缩放、双击放大、拖动平移、边界回弹。
· 同目录图片可翻页：底部缩略条点选、两侧箭头切换，切换自动重置缩放；单图入口自动退回单图模式。
· 新增旋转 90°、图片信息（像素尺寸、比例、百万像素、格式、大小、长图/全景判定）与「存到相册」，存相册写入 Pictures/清风工具箱，重名自动加 -1、-2。
· 解码失败不再空白：明确提示「无法解码」并给出系统打开入口；加载中显示进度；接入 Coil SVG 与系统 ImageDecoder，SVG、GIF/动态 WebP、HEIC/AVIF 按设备能力解码。
· 文件浏览的图片条目改为真实缩略图；透明底图片在看图页铺棋盘格。
【加密与哈希】
· 新增文本加解密：AES-256-GCM（默认）、AES-256-CBC、3DES、DES、Blowfish，PBKDF2-HMAC-SHA256 12 万次迭代 + 16 字节随机盐，口令用完即清。
· 密文为自描述信封 QFC1.算法.迭代.salt.iv.密文，解密只凭密文即可还原参数；口令错或密文被改统一提示「口令不正确或密文已损坏」。
· 新增摘要与编码：MD5 / SHA-1 / SHA-256 / SHA-512 / HMAC-SHA256、Base64（标准与 URL-safe）、Hex 互转，选文件做流式四路摘要，不整包读入内存。
· 新增哈希类型识别：按位长、Base64 解码字节数、bcrypt / Argon2 / $6$ / $1$ 前缀判断，只按格式猜，不联网反查。
· 新增文件加解密：QFF1 容器按 256 KB 分块 AES-256-GCM，每块独立随机 IV 与认证标签，流式读写并显示进度。
【阅读与漫画】
· 新增本地 CBZ 漫画阅读：条目 2000 / 页数 1200 / 单图 24 MB / 总解压 512 MB 四道上限，拦截压缩包路径穿越，按自然排序一图一页，复用阅读器的翻页、进度与书签。
· 阅读器继续补书源兼容、聚合搜索与正文加载稳定性，支持旧版扁平书源字段。
【视频】
· 新增在线影视：CMS 聚合搜索、剧集选集、线路切换与自动连播、短剧竖屏。
· 新增 DLNA 投屏与 IPTV 直播（含 EPG、线路巡检）。
· 新增视频工具箱：压缩（Voyage 链路）、音频提取、转码与字幕处理。
【网盘与文件】
· 新增网盘解析：10 大网盘直链解析（115 / 123 / 139 / 百度 / 夸克 / UC / 迅雷 / 光鸭等）。
· 新增云枢网盘模块（独立入口）：登录、工作区、分享、保存与下载状态卡片。
· 文件管理器补双窗口浏览、修改时间、文件类型与目录统计；快传底层换成直连协议。
【工具新增】
· 八字排盘（内置城市表与节气表）、白噪音与双耳节拍（5 段音频）、API 调试器、TOTP 两步验证器。
· 图片工具箱接入离线 OCR（Tesseract，不联网，中英模型共 6.4 MB）与 12 个 GPUImage 滤镜，新增长图拼图，水印与信息写入补强。
· PDF 工具箱扩容：合并、拆分、加水印、Excel 转 PDF；尺子与垃圾分类词典补强。
【界面】
· 四套主题（原生 / 液态玻璃 / iOS / 暖纸）与对应动效；iOS 主题改为分组卡与分段控件。
· 桌面小组件新增 4×4 大尺寸、玻璃质感与按实例强调色。
【体积与权限】
· 通用包从 156 MB 增到 226 MB：内嵌云枢模块、Tesseract / Leptonica 原生库、中英 OCR 模型、5 段双耳节拍音频与 9 份开源许可文本。
· 新增权限：前台数据同步、悬浮通知、忽略电池优化、振动；均用于云枢下载、通知与触感反馈。
【说明】
· 版本号定为 2.5 / versionCode 25（上一公开版 2.2 / 4）；2.3 及更早公告保留。
· 全部功能在本机完成，不联网、不上传；不做云同步、WebDAV 或任何需要服务器的能力。
## 下载

| 文件 | 适用 |
|---|---|
| `qingfeng-kit-v2.5-arm64-v8a.apk` | 绝大多数手机（ARM64） |
| `qingfeng-kit-v2.5-universal.apk` | 不确定架构时的兜底包 |
| `qingfeng-kit-v2.5-x86_64.apk` | 模拟器 / x86 设备 |

签名证书 SHA-256：`82:52:16:6E:66:3F:78:7F:09:AA:A6:1A:63:19:D1:9B:42:A5:33:F4:DD:84:1B:7E:96:D3:7D:C0:E1:A6:36:2D`

## 校验和

```
42e35ee11f6e046df87cd410301ad375b65e9e700d9e201b1f8cd3741497c97e  qingfeng-kit-v2.5-arm64-v8a.apk
4045f7ff87401b4cd1f7b8d8f7135035b08ce06c21ca6d5e1d032c3433045926  qingfeng-kit-v2.5-universal.apk
3bb01490939da65a3d6364746050a5818cd8749969e82794edfd5f2ec04526fa  qingfeng-kit-v2.5-x86_64.apk
```

## 已知边界

- 未做真机与双设备验收：构建环境没有 ADB 设备、没有模拟器、没有 KVM，验证只到编译级与 JVM 单测级。
- 看图页翻页用箭头与缩略条，不做左右滑屏；不做 HDR/广色域转换、图片编辑、网络图片、超大图 subsampling、动图逐帧。

<!-- ARCHIVE_END:RELEASE_KIT_v2.5.md -->

