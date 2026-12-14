# Round120 — 阅读器书源 HTTP 响应兼容性补齐

日期：2026-11-29  
基线：Round119 完整源码（基于用户上传的 Round118 工程快照）

## 本轮范围

仅处理阅读器在线书源请求的响应读取与解码，覆盖普通书源 HTTP 主链路和 Rhino `java.ajax`。不扩展阅读器外围功能，不修改音乐、视频、YunX、文件传输或 Gradle 镜像配置。

## 本轮修改

1. 新增 `ReaderSourceResponseDecoder`，把响应读取和解码统一为独立 JVM 可测的工具。
2. 字符集优先级为 BOM → HTTP `Content-Type charset` → 书源显式响应编码 → HTML meta / XML declaration → UTF-8，兼容 GBK、GB2312 等老站常见声明。
3. 主书源 HTTP 请求与 `java.ajax` 默认协商 `gzip, deflate`，支持 gzip、zlib-wrapped deflate 及历史站点使用的 raw deflate。
4. 压缩响应读取与每一层解压后均执行字节上限，避免压缩炸弹或异常大响应造成内存无界增长。主链路仍使用原有 2 MiB 响应上限；`java.ajax` 保留 4 MiB 上限。
5. `ReaderRhinoEngine.decodeReaderResponse()` 保留兼容入口，内部委托统一解码器；书源 JS 显式声明的非 UTF-8 编码仍优先于页面 meta 声明。
6. 更新 Round101 / Round102 旧断言，使其检查 Round119 新书籍会话链路和 Round120 统一解码器契约，而不是依赖旧实现的调用次数或旧代码位置。
7. 新增独立 Kotlin/JVM smoke 测试和 Python 启动器，覆盖 GBK、显式响应编码、HTTP charset、UTF-8 BOM、gzip、zlib deflate、raw deflate 和解压后大小上限。

## 验证结果

- Round120 独立 Kotlin/JVM 解码 smoke：8/8 通过。
- 阅读器及相关回归入口：19/19 通过，具体见 `ROUND120_TEST_RESULTS.txt`；其中静态契约脚本检查源码结构，Round120 解码 smoke 实际编译并运行纯 JVM Kotlin 工具。
- 本轮新增解码器独立使用 `kotlinc` 编译成功。
- 主工程 XML 资源解析：152/152 通过。

## 未完成与验证边界

- 已执行 `./gradlew :app:compileDebugKotlin --stacktrace`，但 Wrapper 下载 `https://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip` 时 DNS 返回 `UnknownHostException: mirrors.cloud.tencent.com`，没有进入 Gradle/Kotlin Android 工程编译阶段。
- 未更改 Gradle 镜像源，未生成 APK，未运行 Android 真机测试。
- 本轮没有执行真实在线网站的书源搜索、详情、目录、正文端到端连通测试；因此不能据此宣称任意第三方书源都已兼容。
- 本轮主要修复传输层响应编码与压缩兼容，JS 动态请求的业务规则行为仍取决于具体书源脚本和站点现状。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/reader/ReaderSourceResponseDecoder.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/reader/ReaderBookSourceRepository.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderRhinoEngine.kt`
- `tools/Round120ReaderResponseDecoderSmoke.kt`（新增）
- `tools/test_round120_http_response_decoder.py`（新增）
- `tools/test_round101_reader_transfer_hardening.py`
- `tools/test_round102_reader_transfer_fixes.py`
- `reports/ROUND120_TEST_RESULTS.txt`
