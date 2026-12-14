# Round133 视频渐进式直链下载与交接资料（2026-12-03）

## 1. 基线与范围

- 源码基线：`清风工具箱_v2.3_Round132_天气数据源诊断与缓存状态优化_20261202_src.tar.gz`
- 应用版本：v2.3 / versionCode 5（本轮未提升版本号）
- 本轮范围：为现有视频播放器增加受限的单文件渐进式直链下载；同步整理全项目 AI 开发总文档、Round133 交接文档与源码归档结构。
- 不在本轮范围：HLS/DASH 离线分片下载和封装、DRM、转码、应用内下载中心、投屏、云端同步、其他媒体模块重构。

## 2. 代码改动

### 新增 `app/src/main/java/com/toolbox/allinone/media/VideoDownload.kt`

- 使用 Android `DownloadManager.Request`，交由系统下载服务执行。
- 保存目录为公共 `Movies/清风影厅/`，通知采用 `VISIBILITY_VISIBLE_NOTIFY_COMPLETED`。
- 允许计量网络、禁止漫游。
- 本地媒体、非法 URL、含 userinfo 的 URL 被拒绝；URL 继续经过项目既有 `isHttpUrl()` 安全策略。
- 只接受 MP4/M4V/MKV/MOV/WebM/AVI/TS/3GP/MPEG/MPG 扩展名；拒绝 HLS/DASH manifest 和未知扩展名。
- 文件名删除路径分隔符、控制字符和常见文件系统保留字符，追加时间戳避免一般性重名。
- 请求头 JSON 限 8 KiB、最多 32 项；头名称限定 ASCII token 格式，单值最多 4 KiB；拒绝 CR/LF/NUL 和 Host/Content-Length/Connection/Transfer-Encoding/Range。

### 修改 `VideoCenterScreen.kt`

- 播放设置增加“下载到本机”按钮，仅在线视频条目展示。
- 点击后在 `Dispatchers.IO` 获取与当前条目对应的请求头并排入 DownloadManager。
- 成功后展示系统任务 ID 和相对保存路径；失败时展示经过截断的错误摘要。
- 原有播放队列上一条/下一条、自动播放下一条、字幕、音轨、画质、画面比例、全屏和进度保存未改。

### 请求凭据边界

下载复用既有 `headersForVideo()`：只有当媒体 URL 与配置源/服务器的 scheme、host 和 effective port 同源时才附加配置请求头。跨域 CDN 直链不会携带原源站凭据。该规则是基于当前代码的 origin 比较，不代表对 CDN 签名 URL 或所有重定向行为做了真机验证。

## 3. 文档与维护文件

- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`：应用内最新公告更新到 Round133；版本仍 2.3/5。
- `README.md`、`CHANGELOG_v2.3.md`、`docs/release/RELEASE_NOTES_v2.3.md`：补充 Round133 记录。
- `ARCHITECTURE.md`：增加 Round123 之后 LocalSend 当前原生 Kotlin 路线和其他当前状态校正，明确旧 Flutter/AAR 描述是历史方案。
- `docs/AI_DEVELOPMENT_MASTER_GUIDE.md`：覆盖全项目模块地图、构建配置、架构、数据、安全约束、开发规范、当前缺口与验证流程。
- `docs/AI_HANDOFF_ROUND133.md`：供下一位 AI 直接接手的变更说明、边界、测试、真实设备验收清单和后续顺序。
- `docs/release/PACKAGE_LAYOUT_v2.3.md`：更新源码包目录和维护规则。
- `docs/audits/VIDEO_CLIENT_FEATURE_COMPLETION_20261011.md`：追加 Round133 当前复核，避免旧审计将已完成的队列能力误记为缺失。
- `tools/test_round133_video_offline_download.py`：新增源码契约测试。
- 历史 Round 日志和校验记录归档至 `reports/history/`；将 Round93 历史测试快照放入 `tools/legacy/`；移除过期一次性 patch 脚本、重复的断点续传设计文件副本和 javac 临时参数文件。

## 4. 验证结果

| 验证项 | 结果 |
|---|---:|
| Round133 视频下载源码契约 | 16/16 |
| 视频播放器布局 | 12/12 |
| Round42 视频 IO | 13/13 |
| Round51 视频/导航 | 6/6 |
| 阅读/视频动效 | 12/12 |
| Round66 阅读/视频/小组件 UI | 18/18 |
| Reader/Video UI regression | 11/11 |
| 离线质量门禁 XML | 151/151 |
| Kotlin 源文件扫描 | 464 |
| Compose 导航目标 | 80；重复路由 0 |
| 资源引用 | 159；未解析 0 |
| 静态错误/警告 | 0 / 0 |

命令、逐项结果和边界写入 `reports/ROUND133_VALIDATION_20261203.txt`。

## 5. 尚未验证

- 未运行 Gradle Wrapper、`compileDebugKotlin` 或 `assembleDebug`。
- 未生成 APK、未安装、未运行模拟器或真机。
- 未进行真实 DownloadManager 网络任务测试；也未验证系统通知、下载恢复、存储空间不足和不同 Android OEM 的行为。
- 未验证带真实 Cookie/Authorization 的用户源视频地址，也未进行跨域重定向行为验证。
- 未对 HLS/DASH 做离线支持；当前代码主动拒绝清单扩展名。

## 6. 结论

Round133 的源码改动和静态回归已完成，视频新增能力应准确称为“受限渐进式单文件直链下载”，不是完整流媒体离线下载。当前交付物仍是 v2.3 Round133 源码候选包；用户需要在本机编译并完成设备测试后，才能判断是否可发布。
