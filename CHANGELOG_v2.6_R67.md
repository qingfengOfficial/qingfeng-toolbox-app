# 清风工具箱 v2.6（R67 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：新增「图片隐写」工具，音频工具箱补倒放 / 淡入淡出 / 混音

## 一、新增工具：图片隐写

- 依据 `ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md` 中 CryptX（MIT）的「JPG/PNG 文件隐写」缺口；clean-room 自研，无上游源码/资源复制、无新增依赖。
- `security/ImageStegoEngine.kt`：
  - 数据格式：10 字节头（`QFLSB1` 魔数 + 4 字节大端 UTF-8 字节数）+ 文字负载，顺序写入像素 R/G/B 最低位，Alpha 不变。
  - 容量：`pixelCount * 3 / 8 - 10` 字节；单图限制 800 万像素；文字为空、容量不足、尺寸过小、魔数不符、长度异常均给出中文错误。
  - 纯像素函数 `embedPixels` / `extractPixels` 可 JVM 单测；Android 侧用 `ImageDecoder` 解码（软件位图），输出 PNG 通过 `ContentResolver` 写入。
- `security/ImageStegoScreen.kt`：
  - 页签「隐藏文字 / 提取文字」；相册选图（image/*）预览与容量提示、文字输入与字节数提示、写入并保存 PNG、提取结果可复制、状态/错误提示。
  - 明确提示：LSB 仅轻度隐藏不等同加密，重要内容先 AES-256-GCM；输出须为无损 PNG，JPEG/压缩/二次编辑会破坏数据。
- 入口：`QfRoutes.IMAGE_STEGO`（`image_stego`），`MainScreen` 注册；工具中心「安全」分类新增「图片隐写」（新，离线，显示在网格）。

## 二、音频工具箱增强

- `media/audio/AudioToolkitEngine.kt`：
  - 新增 `Operation.REVERSE`（`areverse` 倒放）、`Operation.FADE`（`afade` 入/出，时长 1/2/3/5 秒，超过总时长一半时自动缩短）、`Operation.MIX`（先统一 44.1kHz 立体声 FLTP，再 `amix=inputs=N:duration=longest:dropout_transition=2` 多轨叠加）。
  - `Operation` 增加 `multiInput` 标记（MERGE/MIX）；`Request` 增加 `fadeMs`、`totalDurationMs`；`expectedDurationMs` 对 MIX 取最长输入。
- `media/audio/AudioToolkitScreen.kt`：
  - 操作 chips 自动列出 8 种操作；合并/混音可多选（最多 12）、编号、移除、追加；其余操作只保留第 1 个文件并提示。
  - 淡入淡出卡片提供 1/2/3/5 秒档位与短音频自动缩短说明；开始按钮对 MERGE/MIX 要求至少 2 个文件。
- `AudioToolkitEngineTest` 新增倒放、淡入淡出（含短音频钳制）、混音（含多输入校验）参数测试。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_enhance_image_stego_audio_more_2026_12_22`。
- `README.md` 更新为 R67；`THIRD_PARTY_NOTICES.md` 新增第二十八节。
- 新增本文件、`reports/ROUND296_R67_STEGO_AUDIO_20261222.md` 与 `ImageStegoEngineTest`（5 项像素/容量/损坏校验断言）。
- 版本号保持 2.6 / versionCode 26 未变。

## 四、验证与边界

- 编译、打包、三包校验见 ROUND296 报告。
- 无真机/模拟器：图片选图解码/保存 PNG/真实相册图片隐写提取、音频倒放/淡入淡出/混音尚未实测；本轮未执行 JVM 单测（4GB 构建机限制）。
