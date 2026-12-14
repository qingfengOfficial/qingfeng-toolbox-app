# 清风工具箱 v2.2 · Round62 整改报告

**日期：** 2026-10-31  
**基线：** `清风工具箱_v2.2_Round61_审议整改源码_20261031.tar.gz`  
**范围：** 媒体转换取消链路、PDF 文本提取资源预算、书源 JS 生命周期收尾、局域网传输安全提示。  
**源码改动：** 5 个既有 Kotlin 文件 + 1 个新增静态回归脚本；未改动 Gradle 依赖、SDK、镜像源或 Manifest。

## 1. 本轮已完成

### 1.1 FFmpeg 媒体转换可取消

文件：
- `app/src/main/java/com/toolbox/allinone/filetools/FileConverter.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ConversionQueue.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ConversionTaskScreen.kt`

改动：
- 将媒体转换从同步 `FFmpegKit.execute()` 改为 `FFmpegKit.executeAsync()`。
- 使用每个 FFmpeg session 的 sessionId 精确取消任务，并处理“取消先于 session handle 返回”的竞态。
- 媒体输入暂存和输出回写采用分块复制；循环中检查协程取消状态。
- WorkManager Worker 单独捕获 `CancellationException`，将任务写入 `CANCELLED`，避免误记为普通失败。
- 取消/失败时尝试删除目标 URI 的不完整输出。
- 转换任务页增加单任务取消入口；清空记录前先取消队列中和运行中的任务。
- 状态标签区分排队、处理中、成功、失败、已取消。

边界：当前任务进度仍主要是阶段性 5%/20%/100%，不是 FFmpeg 实时转码百分比；本轮没有新增时长探测和统计回调。

### 1.2 PDF 转文本增加早期资源预算

文件：`app/src/main/java/com/toolbox/allinone/filetools/FileConverter.kt`

改动：
- 已知文件大小超过 64 MiB 时，在读取前拒绝处理。
- 对未知大小的 SAF 输入也按 64 MiB 流式硬限制，避免无限读取。
- PDF 暂存使用临时文件，避免将整份原始 PDF 长期保存在内存中。
- PDFBox 使用临时文件型内存设置，临时存储预算为 128 MiB。
- 只接受 1–500 页的文本提取任务。
- 文本提取上限为 300,000 字符；通过 `PDFTextStripper.processTextPosition()` 和 `writeString()` 在解析/输出阶段累计限制，不再等全部文字提取完成后才检查。
- 输入复制和 PDF 文本解析过程中响应协程取消，并在 finally 中清理 PDF 暂存文件。

边界：PDFBox 仍需先装载 PDF 结构后才能读取页数；64 MiB 输入上限和 128 MiB scratch 限制降低了资源风险，但不能视作对任意恶意 PDF 的完整沙箱。

### 1.3 QuickJS 上下文销毁遵守线程归属

文件：`app/src/main/java/com/toolbox/allinone/reader/ReaderJsEngine.kt`

改动：
- `QuickJSContext.destroy()` 改为投递到创建和执行 JS 的 HandlerThread 上运行，避免在 UI/调用线程跨线程销毁上下文。
- 关闭线程使用 `quitSafely()`，让已排队的清理操作在当前调用结束后有机会执行。
- 若清理操作无法投递，明确记录日志，不再静默假装已经销毁。
- 保留执行占用门闩：超时的同步 JS 尚未真正返回时，继续拒绝新的执行任务，避免 Handler 队列无限堆积。

**仍未解决：** 当前 QuickJS JNI wrapper 没有发现可验证的 interrupt/budget API。无限循环脚本仍可能占住原生执行线程；超时只会让调用方停止等待，不等于已终止脚本。要彻底解决需替换/扩展并验证原生 QuickJS 中断机制，或将执行隔离到可回收的独立进程。本轮没有跨线程强制销毁，避免引入 native 崩溃。

### 1.4 局域网快传显示真实安全边界

文件：`app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt`

改动：
- 接收页面显式提示当前兼容模式仍使用明文 HTTP。
- 明确 PIN 用于限制未授权请求/身份验证，不会加密传输内容。
- 提醒用户仅在可信家庭局域网使用，避免将公共 Wi-Fi 当作安全环境。

**仍未解决：** 本轮没有实现 TLS 或会话级加密。当前协议是 LocalSend v2 风格的 HTTP 兼容实现；贸然替换为 TLS 会使未实现证书指纹确认/协商的现有客户端无法互通。需要另设安全传输协议版本，完成双方配对、密钥协商、证书/公钥指纹校验和降级防护后再启用，不能把 UI 警告当成加密修复。

## 2. 本轮未改动/仍需下一轮处理

1. QuickJS 原生执行中断：需具备可验证的 JS interrupt handler 或进程隔离；当前只做忙碌门闩和线程安全收尾。
2. 局域网快传加密：仍为明文 HTTP/TCP，PIN 不等于加密；当前仅增加明确风险提示。
3. 文件管理超大目录：仍保留 DocumentFile 兼容路径及 UI 分批渲染；尚未实现 Provider 原生分页/流式索引。不能把“每次显示 200 项”称作真正目录分页。
4. 二维码扫描逐帧数组复用、灰度直读和低端机帧率测试仍待处理。
5. FFmpeg 实时进度、磁盘空间预检、后台长任务前台通知策略仍待补全。
6. 第三方 QuickJS wrapper/native `.so`、Legado 移植源和本地 JAR 的完整来源/再分发授权链仍需核验。未凭空补造授权证明。

## 3. 静态回归结果

运行方式：在项目根目录执行 `python3 tools/test_*.py`，随后执行 `python3 tools/qf_quality_gate.py`。

- 测试脚本：26 个。
- PASS 输出：379 条。
- FAIL 输出：0 条。
- Android XML：150/150 解析通过。
- Kotlin 源码扫描：377 个文件。
- Compose 导航目标：76 个，重复路由 0。
- Android 资源引用：155 个，未解析引用 0。
- 静态质量门禁：0 errors / 0 warnings。
- 新增 `tools/test_round62_converter_security.py`：17/17 断言通过。

完整输出见 `ROUND62_STATIC_REGRESSION_RESULT_20261031.txt`。

## 4. 验证限制

本轮没有运行 `compileDebugKotlin`、`assembleDebug`、APK 安装或 Android 真机测试。静态测试只验证源代码结构和约定，不证明 Kotlin 编译、FFmpeg 在各 ABI 的运行、WorkManager 实际取消时序、PDFBox 内存行为或不同 SAF Provider 的真机兼容性。

用户此前约定由用户自行编译；本轮尊重该约定。交付前未更改 Gradle 镜像源与依赖版本。

## 5. 本轮改动文件

- `app/src/main/java/com/toolbox/allinone/filetools/FileConverter.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ConversionQueue.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ConversionTaskScreen.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileShareScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderJsEngine.kt`
- `tools/test_round62_converter_security.py`

