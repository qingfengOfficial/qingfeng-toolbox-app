# Round101 更新公告

**版本：清风工具箱 v2.2 / Round101**  
**日期：2026-11-13**

## 阅读功能

- 新增书目级 JS 会话隔离，同一书源下不同书籍的 `java.put/get` 状态互不串用。
- 搜索结果临时会话在解析出书籍 URL 后迁移到正式书目会话。
- 搜索、发现、详情、目录、章节阅读、切章、预加载和快速阅读统一传递父书籍 URL。
- 保留书源级 Cookie/Cache 隔离；新搜索不再误清空 CookieStore。
- 单条异常结果独立跳过，协程取消正确传递。

## 文件传输

- 优化局域网断点续传在 Wi-Fi 漫游/IP 变化后的恢复流程。
- 只有同一 mTLS 证书身份并提供上一轮有效续传 token 才允许迁移绑定 IP。
- 修复旧 IP 请求在并发锁等待后继续写入的授权竞态。
- 修复过期 transfer ID 携带旧 token 的问题；接收端增加 checkpoint 过期检查。
- 文件工具页补齐独立云枢网盘入口，与局域网共享、清风快传分开展示。

## 架构边界

- 阅读继续使用 Rhino 运行 Legado 书源规则。
- 音乐继续使用独立 QuickJS 音源链路。
- 本轮没有合并音乐与阅读取链，也没有修改音乐模块源文件。

## 验证说明

- 静态回归：19 组、334/334 断言通过。
- Reader Rhino JVM 实际冒烟：14/14 通过。
- 离线质量门禁：151/151 XML，398 个 Kotlin 文件扫描，0 错误、0 警告。
- 完整 Gradle 编译被 `mirrors.cloud.tencent.com` DNS 解析失败阻断；未生成 APK，未完成真机或双设备验收。

详见 `reports/history/root-legacy/Round101_Σ┐«σñìµèÑσæè.md`、`reports/history/root-legacy/Round101_Θ¬îΦ»üΦ«░σ╜ò.txt` 和 `Round101_Gradle编译状态.txt`。
