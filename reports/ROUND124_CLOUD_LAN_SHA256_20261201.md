# Round124：云枢下载 SHA-256 内容完整性校验

日期：2026-12-01  
基线：清风工具箱 v2.3 Round123

## 本轮目标

在 Round122 已有的目录文件大小、HTTP Content-Length 和实际接收字节数校验之上，增加内容级 SHA-256 校验。该修改仅针对云枢目录共享，不改变清风快传 LocalSend 核心，也不引入 AAR、Flutter 或 Boom。

## 实际修改

1. `CloudLanShareService.kt`
   - 在下载响应头发送前，通过 SAF `ContentResolver.openInputStream()` 顺序读取目标文件并计算 SHA-256。
   - 通过 `X-Content-SHA256` 响应头发送 64 位十六进制摘要。
   - 对已知长度和未知长度文件均提供摘要；未知长度仍使用原有 chunked 传输。
2. `CloudLanShareClient.kt`
   - 拒绝缺失或格式不合法的 SHA-256 响应头。
   - 下载时同步计算实际接收数据流的 SHA-256。
   - 先执行长度校验，再执行摘要比较；全部通过后才 flush 输出流并返回成功。
3. 新增 `CloudLanDownloadSha256Guard.kt`
   - 提供纯 Kotlin SHA-256 校验与输入流摘要计算能力。
   - 摘要比较使用常量时间字符比较，避免普通字符串比较提前退出。
4. `CloudLanShareScreen.kt` 沿用 Round122 的失败文件 SAF 清理机制；内容校验失败同样进入失败清理分支。
5. 更新 `AppVersion.kt` 最新公告、README、CHANGELOG 和本报告。

## 性能与正确性边界

服务端需要在发送 HTTP 响应头之前先完整读取文件，才能提供摘要。因此每次下载会额外产生一次顺序文件读取，并增加下载开始前的等待；大文件尤其明显。之后服务端再次打开文件执行正式传输。若文件在预读和正式传输之间发生变化，客户端会因摘要不匹配而拒绝报告成功。

本轮没有实现客户端断点续传、IPv6，也没有真实双设备验收。该 SHA-256 机制不应被描述为断点续传能力。Android 全工程编译、APK 与真机验证仍未完成。

## 验证结果

- Round124 源码契约：7/7。
- SHA-256 纯 Kotlin/JVM smoke：5/5，包含标准 `abc` 摘要向量、正确摘要、错误摘要、非法摘要格式和非法本地摘要。
- Round122 长度完整性源码契约：11/11。
- Round122 长度纯 Kotlin/JVM smoke：8/8。
- Round104 云枢/统一传输中心契约：26/26。
- Round95 云枢静态契约：28/28。
- Round123 LocalSend 原生核心契约：21/21。
- 全项目离线质量门禁：XML 151/151；Kotlin 461 个文件扫描；重复路由 0；资源引用错误 0；错误 0；警告 0。

以上是源码契约、纯 Kotlin/JVM 和离线静态测试，不等于 Android 工程编译或真实设备传输测试。
