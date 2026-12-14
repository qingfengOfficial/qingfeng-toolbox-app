# 发布前检查清单

## 授权与供应链
- [ ] QuickJS wrapper/native 二进制取得来源、版本、源码、许可证、NOTICE 和再分发证明；否则替换/移除。
- [ ] Legado 移植源码逐目录记录上游 commit、许可证、版权头和修改内容。
- [ ] `app/libs/*.jar` 与所有 Maven/JitPack/AAR/native 依赖完成版本、许可证、NOTICE、APK 包含情况核对。
- [ ] 对自有源码和第三方代码分别声明许可，不以根目录 LICENSE 覆盖第三方许可。
- [ ] 为每个发布二进制生成 SHA-256 与构建来源记录。

## 功能与安全
- [ ] 书源 JS 网络边界、执行超时、超大响应与恶意规则用例通过。
- [ ] 计步服务状态、重置基线、无传感器、后台与重启用例通过。
- [ ] 精确闹钟授权前后重排、全屏通知回退用例通过。
- [ ] SAF 持久授权、撤销授权、只读目录和 provider 失败用例通过。
- [ ] 转换取消、临时文件清理、磁盘空间不足和输出损坏用例通过。
- [ ] PDF 大文件/多页预算、二维码生成与扫描性能用例通过。
- [ ] LAN 快传安全提示、配对、完整性、网络切换与断连用例通过。
- [ ] Round93 续传：同一 mTLS 设备的暂停/断网/重连/应用进程重启后以服务端 checkpoint 恢复。
- [ ] Round93 安全：错误 token、证书、来源 IP、偏移、重复块、文件名碰撞、磁盘写失败和超时取消用例通过。
- [ ] LocalSend v2.2：HTTP 兼容与 mTLS 标准上传分别完成双向字节级互通验证；扩展能力缺失时确认回退到标准协议。
- [ ] Round93 大文件：小于 4 MiB、恰好 4 MiB、跨多个 chunk、0 字节和接近 8 GiB 边界的文件大小/哈希一致。

## 工程验证
- [ ] 静态脚本、XML、资源引用、导航路由检查通过。
- [ ] `compileDebugKotlin` 与 `assembleDebug` 通过。
- [ ] release 签名与包体检查通过；不提交签名密钥。
- [ ] Android 10–16 设备矩阵与 60/90/120Hz 性能测量完成。
- [ ] README、PRIVACY、SECURITY、THIRD_PARTY_NOTICES 与更新公告同步。

## Round101 新增验收
- [ ] 同一书源同时管理两本书：`java.put/get` 变量互不串用，Cookie 按书源共享。
- [ ] 从搜索结果进入详情、目录、章节阅读、切章、预加载和书库快速阅读，始终携带同一个 bookUrl。
- [ ] 断点续传 Wi-Fi 漫游：同证书 + 正确旧 token 才可迁移；旧 IP 迟到 chunk/commit 必须被拒绝。
- [ ] 发送端租约过期后生成新 transferId 且不复用旧 token。
- [ ] 两台 Android 设备完成 mTLS、IP 变化、进程重启和文件哈希一致性实测。


## v2.3 发布门禁
- [ ] 确认 `app/build.gradle.kts` 的 `versionCode=5`、`versionName=2.3` 与 `AppVersion.NAME/CODE` 一致。
- [ ] 确认应用内最新公告、README、CHANGELOG 与发布说明均为 v2.3。
- [ ] 在可用构建环境完成 `:app:compileDebugKotlin`、`assembleDebug` 与 release 签名验证。
- [ ] 两台 Android 设备完成 mTLS 配对、断网恢复、IP 漫游、过期续传和 SHA-256 对比。
- [ ] 对代表性书源完成搜索、详情、目录、正文与字符集回归；记录站点、规则版本和错误。
- [ ] 完成第三方二进制来源/许可证复核后再制作公开发行包。

- [ ] Round103：Flutter AAR 已按固定版本构建并嵌入，宿主 LocalSendFlutterActivity 可启动；无 AAR 时不得发布为已完成。
- [ ] Round104：file_share 与 cloud_lan_share 旧入口均打开同一个原生双模式传输中心；停止云枢时撤销 session token，但保留用户选择的 SAF 目录授权。
- [ ] Round104：云枢目录浏览/下载在两台清风工具箱中原生完成，无浏览器中转；LocalSend 上游浏览器链接分享/网页上传入口在嵌入 UI 中不可见。
- [ ] Round104：云枢 mTLS 配对、目录层级浏览、大文件下载、断线恢复、停止后凭证失效与重新启动目录共享验收通过；LocalSend 另完成双向单文件、多文件、文件夹、大文件、取消/重试、拒绝接收、屏幕关闭与 Wi-Fi 变化验收。
