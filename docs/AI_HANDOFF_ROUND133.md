# 清风工具箱 Round133 开发交接文档（交给下一位 AI）

- 交接日期：2026-12-03
- 当前源码包：`清风工具箱_v2.3_Round133_视频直链离线下载与全项目AI交接_20261203_src.tar.gz`
- 源码版本：v2.3 / versionCode 5（未提升版本号）
- 上一轮源包基线：Round132 天气 Provider 诊断与缓存优化
- 当前工作范围：Round133 视频渐进式直链下载 + 文档体系/源码包整理
- 关键分工：**用户负责 Android Gradle 编译、APK 打包、安装和真机测试；AI 负责源码、静态测试、文档和源包维护。**

## 1. 先读这些文件

1. `README.md`
2. `docs/AI_DEVELOPMENT_MASTER_GUIDE.md`（全项目架构和长期约束）
3. 本交接文档
4. `ARCHITECTURE.md`
5. `SECURITY.md`、`PRIVACY.md`、`THIRD_PARTY_NOTICES.md`
6. `reports/ROUND133_VIDEO_OFFLINE_DOWNLOAD_20261203.md`
7. `reports/ROUND133_VALIDATION_20261203.txt`
8. `docs/audits/VIDEO_CLIENT_FEATURE_COMPLETION_20261011.md` 的 Round133 补充段

本交接以当前包里的源码为准，不要依赖之前聊天里未成功写入文件系统的临时工作状态。

## 2. Round133 完成内容

### 2.1 视频播放器直链下载

修改/新增：

- 新增 `app/src/main/java/com/toolbox/allinone/media/VideoDownload.kt`。
- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`：播放器设置区添加“下载到本机”，异步交给 Android `DownloadManager`，返回任务 ID 和保存位置提示。
- 更新 `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`：应用内最新公告更新到 Round133；版本号仍 2.3 / 5。
- 更新 `README.md`、`CHANGELOG_v2.3.md`、`docs/release/RELEASE_NOTES_v2.3.md`。
- 更新 `docs/audits/VIDEO_CLIENT_FEATURE_COMPLETION_20261011.md`，明确旧审计结论哪些已被后续实现替代。
- 新增 `tools/test_round133_video_offline_download.py` 与本轮报告。

实现行为：

1. 本地媒体条目不显示下载入口，helper 也会拒绝 local entry。
2. URL 必须满足当前 `isHttpUrl()` 的 HTTPS/私有局域网 HTTP 安全策略，禁止用户信息凭据。
3. 只允许文件扩展名 MP4/M4V/MKV/MOV/WebM/AVI/TS/3GP/MPEG/MPG；明确拒绝 `.m3u8/.m3u/.mpd/.ism/.isml` 清单，以及其他未知扩展名。
4. 下载请求交给 Android `DownloadManager`，目标为公共 Movies/清风影厅目录；文件名剔除路径分隔符、控制字符等，并追加时间戳。
5. 允许计量网络，禁止漫游，系统通知显示完成状态。
6. 请求头 JSON 限制 8 KiB、32 项；头名称 ASCII 格式、值最大 4 KiB，拒绝 CR/LF/NUL 与 Host/Content-Length/Connection/Transfer-Encoding/Range 等保留头。
7. 下载请求头来自既有 `headersForVideo()`，该函数按 scheme/host/effective port 同源检查，防止把配置源的凭据发往跨域 CDN。
8. 页面在 IO dispatcher 创建 DownloadManager 任务；当前只显示任务 ID/保存路径和失败原因，进度/暂停/失败通知由 Android 系统管理。

### 2.2 明确未做的内容

- 不支持 HLS/DASH manifest 下载、分片、合并和离线封装。
- 不支持 DRM 绕过或 DRM 离线授权。
- 不新增应用内下载任务中心、暂停/继续/删除/队列排序。
- 不做视频转码、投屏、WebDAV/iCloud、Trakt、插件运行时或电视/遥控器专项适配。
- 未执行 Android Gradle 编译、APK、安装、真实下载和设备测试。

## 3. 本轮验证

| 检查 | 结果 |
|---|---:|
| `tools/test_round133_video_offline_download.py` | 16/16 |
| `tools/test_video_player_layout.py` | 12/12 |
| `tools/test_round42_video_io.py` | 13/13 |
| `tools/test_round51_video_navigation.py` | 6/6 |
| `tools/test_reader_video_motion.py` | 12/12 |
| `tools/test_round66_reader_video_widget_ui.py` | 18/18 |
| `tools/qf_reader_video_ui_regression_check.py` | 11/11 |

这些是 Python 源码契约/回归脚本结果，不代表 Kotlin/Android 编译，也不代表 Android 系统 DownloadManager 在真实设备下载成功。本轮由用户负责编译与设备验收。

## 4. 交给下一位 AI 的下一步顺序

### 第一步：等待/接收用户编译结果后处理真实编译问题

用户自行执行：

```bash
./gradlew :app:compileDebugKotlin
./gradlew :app:assembleDebug
```

若用户提供错误日志，先定位当前 Round133 源码的真实错误；不要先清缓存、升级 Gradle、换镜像或整体重构。

### 第二步：视频下载设备验收

至少检查：

- Android 10、Android 13+ 的系统 DownloadManager 行为；
- HTTPS MP4/MKV 真实直链成功保存至 `Movies/清风影厅/`；
- 需要 Authorization/Cookie 的同源视频能否下载，跨源地址不会携带源站凭据；
- HLS `.m3u8`、DASH `.mpd`、未知扩展名、本地媒体必须被拒绝；
- 计量网络开关、漫游禁止、通知授权关闭/开启；
- 用户中途离开播放器/应用进程重建时，系统下载是否继续；
- 目标文件重名、磁盘空间不足、服务器拒绝/过期签名 URL、请求头异常；
- 系统下载失败通知是否易于用户理解。

### 第三步：按项目真实待办推进，不要把旧审计当当前事实

优先重新检查的待办：

- 视频模块：HLS/DASH 离线方案是否有真实必要、投屏、电视 DPAD、手势、跨设备元数据/进度和 OVP 签名验证；每项先单独做技术可行性与依赖审计。
- Reader：只维护核心书源链路和实际异常，继续验证搜索、详情、目录、正文；不扩展用户未要求的完整阅读器功能。
- LocalSend：原生 Kotlin 实现已经接管，下一步需要真机/官方客户端协议兼容测试；不要恢复 AAR/Flutter。
- 云枢：单独验证共享目录浏览/下载、SAF 授权、mTLS 与断点恢复；不要合并 LocalSend 任务状态。
- YunX：保持其平台业务、账号、旧下载任务和 URL 数据结构不变；Gopeed 缺失内核状态要清楚标识。
- Weather/File：只按本轮错误或用户指定的功能继续，不为追求“全量完成”随意扩展 API。

## 5. 其他 AI 必须遵守的硬约束

- 清风工具箱是独立工程，不与旧 ADB 工具箱合并。
- 不删除音乐、视频、Reader、YunX、文件工具、天气、小组件等既有模块来缩短工程。
- 不接入 Boom；不引入 LocalSend AAR、Flutter 或 Rust/Flutter App 运行时。
- 不更改 YunX 原始 downloadUrl 字段，不加密该直链字段，不迁移旧下载记录。
- 音乐继续 QuickJS，阅读继续 Rhino，两个 JS 引擎不可合并。
- Reader 只按用户要求保持核心：书源搜索、书籍详情、目录、章节正文及必要诊断。
- 不改 Gradle 镜像和 Wrapper；不要执行 Gradle 编译或 APK 构建。用户会自行编译。
- 不提高版本号；只有用户要求发布版本时才协调 Gradle 元数据、`AppVersion`、公告和发布文档。
- 不将静态检查结果写成编译、真实 API、双设备或设备验收结果。
- 源码包只包含源码/必要依赖/许可/报告/工具；排除 `local.properties`、签名密钥、`.gradle/`、`.idea/`、`build/`、`.git/`、缓存和临时日志。
- 本地源码归档最多保留最新 5 份；不要宣称已删除项目附件/资料库记录。

## 6. 当前版本状态定义

当前只可标注为：**v2.3 Round133 源码候选包，具备本轮静态验证记录，等待用户本机 Android 编译及设备验收。**

不可标注为：正式发行 APK、编译通过、真机通过、全部功能完成、LocalSend 官方客户端互通通过、YunX 全平台真实下载通过或视频 HLS/DASH 离线已完成。

## 7. 推荐继续开发时的交付格式

每一轮交付时应包含：

1. 真实修改了哪些文件、每项为什么改；
2. 变更范围和明确未触及的模块；
3. 专项测试命令、通过/失败数量和失败详情；
4. 未执行的 Android/设备验收项目；
5. README、CHANGELOG、AppVersion、专项报告同步情况；
6. `PACKAGE_FILE_INDEX.sha256` 更新与源码包验证结果；
7. 新源码包路径、大小与 SHA-256；
8. 本地旧源码归档保留/清理结果。

不要只给“计划”，要基于最新源码做实际修改、测试和交付；如果受限于当前环境，只报告明确可完成的部分和剩余阻塞。
