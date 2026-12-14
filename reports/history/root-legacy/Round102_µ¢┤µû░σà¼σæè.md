# 清风工具箱 v2.2 · Round102 更新公告

**本轮重点：阅读书源兼容性与局域网断点续传稳定性。**

### 阅读功能
- 修复 `@JS:`、`<JS>` 等大小写变体的书源 JS 包装识别。
- 阅读 `java.ajax` 根据 BOM、HTTP charset、HTML meta charset 解码，改善 GBK/GB18030 中文页面乱码。
- 补强阅读器终页滚动锚点，避免页码映射遗漏最终位置。
- 阅读继续使用独立 Rhino；音乐继续使用独立 QuickJS，互不调用、互不共享会话。

### 文件传输
- 修复取消与续传 prepare 并发时可能返回过期 resumeId/token 的问题。
- 旧 checkpoint 过期或被取消后，发送端清理旧 token 并自动使用新 transfer ID 重启一次。
- 服务端返回现存续传凭据前再次检查授权，取消与服务停止有统一锁保护。
- 接收端磁盘 I/O 异常改为可重试的 5xx，发送端可从服务端持久化偏移继续恢复。
- LocalSend v2.2 标准端点与 mTLS 安全边界保持不变。

### 验证与已知限制
- Python 静态回归 70/70；Cloud LAN 专项 29/29；Round102 定向检查 15/15。
- Reader Rhino 独立 JVM 冒烟 18/18；XML 152/152。
- Android Gradle 编译仍被 Wrapper 镜像 DNS 解析失败阻断，未生成 APK；本轮未完成真机或双设备互传验收。
