# Round94 阅读器稳定性与云枢网盘接入报告（2026-11-11）

## 1. 本轮范围

基于 `清风工具箱_v2.2_Round93_全链路复审修复版_20261108_src.tar.gz` 继续修改，新增云枢 E32 原生客户端接入。局域网快传与云盘保持两条独立链路：前者仍由 Round93 LocalSend v2.2 / mTLS / QF Resume 服务处理，后者使用云枢个人空间 API。

本轮收到的 220 条书源 JSON 混有明确成人色情来源及涉及未成年人的性内容来源。为避免让未成年人访问不适宜内容，没有导入、执行、请求或验证其中任何来源规则，也没有把该来源集合设成默认源。阅读器更改针对现有通用文档/非色情书源阅读路径；如需来源适配，应使用单独确认的合规、非色情来源包。

## 2. 阅读器改动

- 新增 `ReaderPageTurnMode`：`TAP_ZONES`（左右点击区域翻页）、`HORIZONTAL_SWIPE`（左右滑动翻页）、`VERTICAL_SCROLL`（纯滚动）。纵向滚动仍可用于所有模式，避免手势模式切换造成正文无法滚动。
- 每本书可单独保存翻页偏好；没有单本设置时使用设备级默认值。旧偏好文件不含该字段时安全回退为点击翻页。
- 横向滑动阈值按 dp 转换为设备像素，避免不同屏幕密度下触发过于敏感。
- `ReaderPageMap` 为布局空值、视口无效、内容高度异常和计算异常增加边界保护；页锚点生成有 2–20,000 页上限、迭代次数上限、前进保护和末页锚点回退。
- 当前页查找从线性扫描改为二分查找，减少长章节滚动时的定位成本。
- 阅读进度恢复、字符锚点、书签跳转在文本布局不可用或偏移失效时回退到有界比例定位，避免布局变化或旧书签导致异常索引。
- 保留原本的章节缓存、上一章/下一章、自动保存进度和动效控制逻辑，没有修改不安全书源内容。

## 3. 云枢 E32 接入

新增：

- `app/src/main/java/com/toolbox/allinone/filetools/cloud/CloudDriveRepository.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/cloud/CloudDriveScreen.kt`

接入的 E32 API：

| 场景 | E32 接口 | 客户端行为 |
|---|---|---|
| 登录状态 | `GET /auth/session` | 使用云枢 `yunshu_sid` 会话 Cookie |
| 邮箱登录 | `POST /auth/login` | 只提交邮箱和密码，不保存密码 |
| 个人空间 | `GET /me` | 显示用户、角色、配额及已用容量 |
| 文件列表 | `GET /files` | 按 parent 构建目录树 |
| 新建/改名/移动/删除 | `POST /files`、`PATCH /files/:id`、`DELETE /files/:id` | 改名和移动带 ETag；删除有永久删除确认 |
| 分片上传 | `POST /files/:id/uploads`、`PUT /uploads/:id/parts/:n`、`POST /uploads/:id/complete` | 8 MiB 分片、服务端已收分片续传、SHA-256 秒传/完整性校验 |
| 下载任务 | `POST /downloads`、`GET /downloads/:id`、`GET /downloads/:id/content` | E30 持久化任务、Range 缺片下载 |
| 下载确认 | `PATCH /downloads/:id` | 本地分片写入并 `fsync` 后才 ACK，减少“服务端记完成但本地未落盘”的风险 |

安全与存储：

- 云枢客户端只接受根路径 HTTPS 地址，使用系统默认 TLS 证书链验证；不提供信任所有证书或降级 HTTP 的开关。
- 只保存 `yunshu_sid`，使用 Android Keystore 生成 AES-GCM 密钥后加密写入私有 SharedPreferences；邮箱密码不落盘。
- 对写请求发送与服务主机一致的 `Origin`，匹配 E32 Cookie 会话的 CSRF 防护要求；IPv6 Origin authority 使用方括号格式。
- 上传前计算源文件 SHA-256；服务器也在最终合并时校验全文件 fingerprint。
- 下载每一段先写入 app 私有暂存文件并同步到存储，再向 E32 提交 ACK；完成后检查服务端 SHA-256，再发布到系统 `Download/清风工具箱`。
- 文件夹可按 E32 ZIP 下载任务打包下载；上传支持多文件选择、在云端创建文件夹与移动文件，不包含整棵本地文件夹的递归导入功能。未完成上传的元数据会显示“上传未完成”，不会错误地提供下载入口；重新选择同一文件时会核验远端续传目标。
- 首次注册、邮箱验证码和密码找回沿用 E32 网页端已实现的 Turnstile/邮件流程。客户端提供网页入口，不绕过人机验证；原生客户端当前使用已注册邮箱+密码登录。

## 4. 关键接口核对结论

对照 E32 `server.js` 与原集成测试核对：

- `/files` 的 GET 返回数组，不是 `{items:[]}`；客户端按数组解析。
- `/files/:id/uploads` 返回的 `uploadId` 为文件 ID；客户端按服务器返回字段使用。
- E30 下载任务通过 `downloadPublic` 返回 `totalBytes/ranges/sha256/status`；客户端在 queued/preparing 状态轮询，遇到本地暂存缺失时重建下载任务。
- 下载内容 Range 请求返回 206、`Content-Range` 和 `X-Download-Ack-Token`。客户端在本地写入及 fsync 后调用 ACK。
- `DELETE /files/:id` 是永久且递归删除，UI 有显式二次确认并提示子文件夹也会删除。

## 5. 回归结果

### 清风工具箱静态/源码回归

| 检查 | 结果 |
|---|---:|
| Round94 阅读 + 云盘新增断言 | 31/31 |
| 自定义书源阅读调用链 | 11/11 |
| 阅读器/播放器动效 | 12/12 |
| Round66 阅读目录与播放器 UI | 18/18 |
| Round70 阅读锚点/天气/字幕 | 23/23 |
| Round87 局域网快传 | 27/27 |
| Round89 IPv6 / TLS 信任 | 16/16 |
| Round90 mTLS 传输 | 32/32 |
| Round93 断点续传 | 56/56 |

上述清风项目检查共 226 项断言通过。它们是源码静态回归，不等于 APK 编译或真机功能测试。

### 云枢 E32 服务端回归

在上传的 E32 源码目录实际执行 `node --check server.js`、全部测试脚本语法检查、`bash -n start.sh`、配置 JSON 解析，以及 E21/E22/E23/E24/E29/E30/E31/E32 八组集成测试：

- E21：50/50
- E22：66/66
- E23：44/44
- E24：49/49
- E29：19/19
- E30：35/35
- E31：16/16
- E32：6/6
- 合计：285/285

这是 E32 后端项目测试，不是清风 Android 客户端与真实公网实例端到端测试。

## 6. 未完成/验收边界

- 本轮容器没有设置 `ANDROID_HOME` / `ANDROID_SDK_ROOT`，找不到 Android SDK / `android.jar`。
- 执行 `./gradlew :app:compileDebugKotlin --offline` 时 Wrapper 尝试取得 Gradle 8.11.1，网络 DNS 对 `mirrors.cloud.tencent.com` 返回 `UnknownHostException`；因此未完成 Kotlin/Compose 编译、APK 构建或签名。
- 没有运行真实 Android 设备测试，也没有真实公网 E32 地址与账号来验证邮件登录、HTTPS 证书、跨设备上传/下载、断网恢复和大文件压力。
- 客户端目前支持邮箱+密码会话登录；注册验证码、人机验证、邮箱验证码登录及密码找回走 E32 网页端，需服务端配置邮件 API 与 Turnstile。客户端未实现 Turnstile WebView 原生控件。
- 文件传输在链路上使用 HTTPS，但当前客户端没有做端到端/客户端侧文件加密；云端静态文件保护依赖 E32 服务端数据目录权限、主机磁盘保护和备份策略。不要把 TLS 描述为服务端静态加密。
- 客户端要求 E32 服务部署在域名根路径并有系统信任的 HTTPS 证书；自签证书、反向代理子路径和无效证书不会被接受。
- 单文件上传大小、账号配额和权限最终以 E32 服务端配置为准；网络断开后重新选择同一文件可根据服务端 `received` 分片继续。服务器上传会话闲置清理时间按 E32 配置执行。

## 7. 交付说明

源码目录版本标记为 Round94。清风工具箱 LAN 快传、音乐、视频、工具及现有阅读源引擎均未被云盘代码替换。发布前必须在具备 Android SDK 的环境完成 `:app:compileDebugKotlin`、Debug APK、至少两个 Android 设备连接真实 HTTPS E32 服务的上传/下载回归。
