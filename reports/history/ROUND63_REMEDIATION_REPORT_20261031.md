# 清风工具箱 v2.2 · Round63 整改报告

**日期：** 2026-10-31  
**基线：** `清风工具箱_v2.2_Round62_审议整改源码_20261031.tar.gz`  
**本轮范围：** 二维码扫描性能、媒体转换进度反馈、既有回归断言维护。  
**源码策略：** 不改 Gradle 镜像源、依赖版本、SDK、Manifest 或模块主题结构；音乐、阅读、视频继续保持独立 UI。

## 1. 本轮完成的源码修改

### 1.1 二维码扫描改为灰度直读与有界分析

文件：`app/src/main/java/com/toolbox/allinone/ui/screens/QRCodeScreen.kt`

- CameraX `ImageAnalysis` 设置目标分析分辨率 1280×720，并保留 `STRATEGY_KEEP_ONLY_LATEST`。
- 增加 120ms 最小分析间隔，约每秒最多分析 8 帧，避免相机帧率较高时持续进行无效解码。
- 直接读取 Y 平面亮度值，按 `rowStride`、`pixelStride` 和 `cropRect` 读取；扫描路径不再把灰度像素扩展成 RGB `IntArray`。
- 新增可复用的灰度帧缓冲区，并设置 1280×720 像素硬上限。
- 使用 ZXing `LuminanceSource` 坐标映射处理 0°/90°/180°/270° 旋转，不再为旋转创建两份 RGB 整帧数组。
- 保留扫描成功锁定、点击“再次扫描”解除锁定、离开页面释放分析器和线程池的原有行为。
- 二维码生成/回读校验原有 `RGBLuminanceSource` 仍保留；优化只针对相机扫描链路。

### 1.2 FFmpeg 转码接入原生统计回调

文件：
- `app/src/main/java/com/toolbox/allinone/filetools/FileConverter.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ConversionQueue.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ConversionTaskScreen.kt`

- 为 `FFmpegKit.executeAsync` 注册 Statistics callback，将统计回调中的处理媒体时间传回任务队列。
- 通过 `Channel.CONFLATED` 缓冲最新时间点，并限制数据库状态写入频率，避免每一帧都触发 Room 更新。
- 转码任务显示“媒体转码中 · 已处理 mm:ss / hh:mm:ss”，任务完成前会保留运行状态。
- 运行中的进度条改为不确定进度动画；没有可靠的源媒体总时长时，不再把固定的 20% 伪装成实际转码百分比。
- 保留原有协程取消、WorkManager 取消、FFmpeg session 精确取消和输出失败清理链路。

**进度准确性说明：** `Statistics.getTime()` 是 FFmpeg 报告的媒体处理时间。本轮将其用作时间反馈，不推算转码百分比；不同容器/编码器可能对时间统计产生差异，最终百分比仍需结合可靠的媒体总时长与真机样本验证。

### 1.3 更新过时的回归测试断言

文件：
- `tools/test_round59_feature_strengthening.py`
- `tools/test_round62_converter_security.py`
- 新增 `tools/test_round63_qr_progress.py`

旧的 Round59 测试仍要求调用已替换的 `rotateQrPixels()`；Round62 测试仍要求精确匹配旧版单参数 `executeAsync(command)` 调用。这两条断言已经改为检查新实现的旋转映射和包含统计回调的异步 API，避免继续锁定旧实现细节。

新增 Round63 专项测试覆盖分辨率上限、分析节流、灰度直读、stride/crop 处理、缓冲复用、旋转映射、帧像素上限、FFmpeg statistics 回调、合并式进度通道、数据库更新节流和运行中不显示伪百分比。

## 2. 本轮验证

- 测试脚本：27 个全部通过。
- PASS 输出：393 条。
- FAIL 输出：0 条。
- Round63 新增专项断言：14/14 通过。
- Round59 相关回归：通过；包括二维码生成回读和扫描旋转覆盖。
- Round62 转换器专项回归：17/17 通过。
- 离线静态质量门禁：0 errors / 0 warnings。
- 质量门禁扫描：Android XML 150/150；Kotlin 文件 377 个；Compose 导航目标 76 个、重复 0；Android 资源引用 155 个、未解析 0。

完整输出见 `ROUND63_STATIC_REGRESSION_RESULT_20261031.txt`。

## 3. 本轮没有完成、不能宣称已修复的事项

1. **QuickJS 脚本强制中断/进程隔离：** 现有 JNI wrapper 没有可验证的 interrupt/budget API。本轮未跨线程销毁正在运行的 context，也没有把脚本执行迁移到可独立回收的进程。
2. **局域网快传加密：** 仍是兼容模式 HTTP/TCP；PIN 不提供传输加密。本轮未实现 TLS、会话密钥协商、设备指纹验证或降级保护。
3. **SAF 大目录真分页：** 仍有 provider 需要一次枚举的情况；本轮没有把 UI 的分批渲染称为 provider 层分页。
4. **FFmpeg 百分比进度：** 当前提供处理媒体时间和不确定进度条，没有显示未经验证的完成百分比。
5. **第三方授权闭环：** QuickJS wrapper/native `.so`、Legado 移植源及本地 JAR 的完整来源和再分发许可仍需证据核验。
6. **设备验证：** 未进行二维码连续扫描温升/帧耗时测试、旋转真机测试、FFmpeg 各编码器实机测试或不同 SAF Provider 回归。

## 4. 验证边界

本轮尊重此前“由用户自行编译”的工作方式，没有运行 `compileDebugKotlin`、`assembleDebug`、APK 安装或真机测试。静态测试通过不等于 Kotlin 编译通过，也不代表设备端帧率、温升和统计精度已被实测。

## 5. Round64 建议顺序

1. 先确定 JS 安全执行策略：优先研究可审计的 QuickJS interrupt handler；若 wrapper/native 无法可靠支持，则把每个执行环境放进独立进程并验证可终止性。
2. 单独设计 LAN v3 安全协议，和当前兼容协议并存；实现双方认证、密钥协商、加密、重放保护与明确的协议降级策略后再开放。
3. 基于 `DocumentsContract` 与 provider 能力实现分批读取，并保持左右窗格目录状态独立；不支持分页的 provider 明确显示扫描进度和取消。
4. 在真机上验证二维码灰度链路与 FFmpeg 统计时间，再考虑可信的百分比计算。
5. 完成 QuickJS、Legado、JAR、native 库授权台账和可再分发证明。

---

## 修改文件清单

- `app/src/main/java/com/toolbox/allinone/ui/screens/QRCodeScreen.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileConverter.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ConversionQueue.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/ConversionTaskScreen.kt`
- `tools/test_round59_feature_strengthening.py`
- `tools/test_round62_converter_security.py`
- `tools/test_round63_qr_progress.py`
