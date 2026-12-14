# Round281 GitHub 开源补缺清单（2026-12-13）

## 前提修正

- **Voyage 1.0.17 不在 GitHub。** `sunkm/Voyage` 是 2022 年 `com.manchuan.tools` 3.2.0 的早期开源版，不是 Voyage 1.0.17 的源码，不能作为逐项对照依据。
- 本轮只回答一件事：**清风缺的功能，GitHub 上有没有现成实现可以直接接、或者移植配方**。
- 原则：**能依赖不移植，能移植不手写**；先看许可证，再看是否与现有 `ffmpeg-kit-full`、Media3、Compose 冲突。

## 结论先行

| 缺口 | 现成项目 | 许可证 | 用法 | 结论 |
|---|---|---|---|---|
| 视频滤镜、倒放、贴纸、字幕、BGM、混音 | `microshow/RxFFmpeg` | 仓库未见 LICENSE | 只读命令配方，不复制代码 | **不直接接** |
| 视频/音频剪辑、裁剪、旋转、镜像、合并、分离、变速、LOGO、滤镜、倒放 | `yangjie10930/EpMedia` | MIT | 把 FFmpeg 参数配方移植到现有 `ffmpeg-kit` | **首选配方** |
| Compose + Media3 视频编辑 | `devhyper/open-video-editor` | GPL-3.0 | 参考 Media3 Transformer 的裁剪/灰度/分辨率/缩放/旋转 | **可兼容，参考** |
| 图片滤镜 | `cats-oss/android-gpuimage` | Apache-2.0 | 直接依赖，`AndroidView` 或渲染到 Bitmap | **首选** |
| 图片综合工具、抠图、放大、拼图、EXIF | `T8RIN/ImageToolbox` | Apache-2.0 | 参考/抽取流程，不整包合并 | **参考** |
| 离线 OCR | `adaptech-cz/Tesseract4Android` + `tessdata_fast` | Apache-2.0 | 直接依赖，按需打包 `chi_sim`/`eng` | **首选** |
| 人像分割/抠图 | `google-ai-edge/mediapipe` | Apache-2.0 | Selfie Segmentation，本地跑 | **首选** |
| AES/DES/3DES/Blowfish/ChaCha20、MD5/SHA、哈希识别、图片隐写 | `PersonX-46/CryptX` | MIT | 移植算法与交互；生产加密仍优先 AndroidX/Tink | **首选参考** |
| 本地 CBZ/漫画阅读 | `roxycon-dev/Ciallo-Reader` | MIT | 参考 CBZ 解析、翻页、书架；不打包在线书源 | **首选** |
| 本地 CBZ 备选 | `KotatsuApp/Kotatsu` | GPL-3.0 | 只取本地解析；不带 1100+ 在线源 | **备选** |
| WebDAV 云备份 | `thegrizzlylabs/sardine-android` | Apache-2.0 | 直接依赖，接坚果云/Nextcloud/InfiniCLOUD | **首选** |
| 全量云同步参考 | `nextcloud/android` | GPL-3.0 | 只看冲突处理、重试、同步状态 | **参考** |
| EXIF 写入 | `androidx.exifinterface` | Apache-2.0 | 直接依赖，补写入日期/GPS/方向 | **官方库** |
| 多协议下载 | `GopeedLab/gopeed` | GPL-3.0 | 不建议，BitTorrent/ed2k 扩大合规面 | **不做** |

## 分模块说明

### 1. 视频/音频：不要再引第二个 FFmpeg

当前项目已经有 `dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7`，这是最大的现成轮子。缺的是**配方和 UI**，不是再塞一个 `.so`。

- **`yangjie10930/EpMedia`（MIT）**：功能覆盖剪辑、裁剪、旋转、镜像、合并、分离、LOGO、滤镜、BGM、加速减速、倒放音视频。它的价值是 MIT 许可证和一套可读的 FFmpeg 参数组织方式；不要引它的 FFmpeg 4.2.2 二进制，直接把命令配方迁到现有 `ffmpeg-kit`。
- **`devhyper/open-video-editor`（GPL-3.0）**：Kotlin + Compose + Media3，功能是 Trim、Grayscale、Resolution、Scale、Rotate。它证明简单视频操作可以用 Media3 Transformer 做，不必全部走 FFmpeg；GPL-3.0 与本项目 AGPL-3.0 兼容。适合参考它的 Media3 管线和 Compose 交互，不适合拿它当完整滤镜库。
- **`microshow/RxFFmpeg`**：功能最全，视频拼接、转码、压缩、裁剪、片头片尾、分离、变速、静态/GIF 贴纸、字幕、滤镜、BGM、倒放、音频裁剪、混音、图片合成视频都有；但仓库里没有找到 LICENSE 文件。**只看功能清单和命令思路，不复制代码、不直接依赖**。
- **音频**：裁剪、转码、提取、变速、倒放、混音都可以用现有 `ffmpeg-kit`；不需要再找音频专用库。真正缺的是“音频格式/码率/采样率”这组参数 UI，以及把 `EpMedia` 的配方翻译成当前引擎的 `Operation`。

### 2. 图片：滤镜借 GPUImage，综合能力借 ImageToolbox

- **`cats-oss/android-gpuimage`（Apache-2.0）**：OpenGL ES 滤镜库，黑白、怀旧、素描、卡通、像素化、色调等一批滤镜是现成的。它是 View 体系，不是 Compose 原生；接入时用 `AndroidView` 包一层，或离屏渲染到 Bitmap。适合先补 8–10 个滤镜，避免手写 shader。
- **`T8RIN/ImageToolbox`（Apache-2.0）**：Kotlin + Compose 的完整图片工具箱，覆盖裁剪、滤镜、OCR、背景移除、放大、PDF、拼图、PSD、JXL、QR。它是**应用**不是库，正确用法是参考它的功能分层和参数面板，抽取需要的算法/流程；不要整包合并，否则包体和维护面会失控。
- **EXIF 写入**：当前用的是平台 `android.media.ExifInterface`，只能读、写入能力弱。换成 `androidx.exifinterface`，补日期、GPS、方向、厂商型号的写入。这是官方库，不算重复造轮子。

### 3. OCR/抠图：Tesseract4Android + MediaPipe

- **`adaptech-cz/Tesseract4Android`（Apache-2.0）**：Tesseract 的 Android 重写封装，JitPack 依赖，支持 100+ 语言，模型放 `tessdata`。中文用 `chi_sim`，英文用 `eng`；`tessdata_fast` 体积小、速度快，`best` 更准但更大。先做“图片取字/复制/导出”，不要一上来做实时相机 OCR。
- **`google-ai-edge/mediapipe`（Apache-2.0）**：Selfie Segmentation 可以在本地做人像分割，适合证件照换底、抠图、贴纸。模型会增加包体，建议按需下载或只打包 arm64-v8a。
- **PDF OCR**：不需要新项目，现有 PDF 渲染 + Tesseract 识别即可；先做单页/选中页，避免整本大批量卡死。

### 4. 加密/哈希/隐写：CryptX 是现成参照

- **`PersonX-46/CryptX`（MIT）**：Kotlin + Compose，支持 AES、DES、3DES、Blowfish、ChaCha20，MD5/SHA-1/SHA-256 等哈希，哈希类型识别，JPG/PNG 文件隐写，操作历史，无网络权限。它几乎就是清风缺的“安全编码”模块。
- 正确用法：**移植算法组合和交互，不直接依赖整个 App**。生产加密优先用 AndroidX Security / Tink 的成熟实现；DES/3DES/Blowfish 只作为“兼容/教学”选项，并在 UI 标注“旧算法，不建议用于新数据”。
- 哈希/HMAC/进制转换：JDK 标准库足够，不需要引第三方；真正值得借的是 CryptX 的“算法选择 + 输入输出 + 历史”交互。

### 5. 阅读/CBZ：Ciallo 轻，Kotatsu 全

- **`roxycon-dev/Ciallo-Reader`（MIT）**：Android 小说/漫画/电子书阅读器，支持 TXT、EPUB、CBZ，本地书架、翻页、TTS、备份互传。MIT 许可证最干净，适合参考本地 CBZ 解析、页面预加载、翻页手势。
- **`KotatsuApp/Kotatsu`（GPL-3.0）**：功能更全，CBZ 支持明确，但带 1100+ 在线漫画源。只取本地 CBZ 解析和阅读器结构，**不要把在线源打进 APK**；GPL-3.0 与 AGPL-3.0 兼容，但复制范围要控制。
- **Readium `kotlin-toolkit`（BSD-3-Clause）**：EPUB/PDF/有声书/CBZ 的完整阅读引擎，适合替换自研阅读内核；但接入成本高，当前阶段不如 Ciallo 轻。

### 6. 云备份：Sardine 直接接

- **`thegrizzlylabs/sardine-android`（Apache-2.0）**：Android 的 WebDAV 客户端，OkHttp 实现，支持列目录、上传、下载、删除、移动。直接接它，做“备份到 WebDAV”：用户填服务器、账号、密码，选择备份范围，上传加密 zip。
- **`nextcloud/android`（GPL-3.0）**：完整 Nextcloud 客户端，代码量大；只看它的同步冲突、重试、进度状态设计，不整包引入。
- 先做 WebDAV，不要一上来做“多设备实时同步”；备份文件用现有 `BackupRestoreManager` 的 JSON/zip，加一层远端上传即可。

## 不建议引入

- **`microshow/RxFFmpeg`**：功能最全，但仓库未见 LICENSE；不能确认授权，不能直接复制/依赖。
- **`GopeedLab/gopeed`（GPL-3.0）**：HTTP/FTP/HLS/BitTorrent/magnet/ed2k 都能下，但 BitTorrent/ed2k 会扩大合规面和审核风险；当前 DownloadManager/Media3 已覆盖 HTTP/HLS/DASH。
- **`abhriyaroy/RxLowpoly`**：未声明许可证，不能引入。
- **`Kotatsu` 的在线源、APK 里的第三方书源/漫画源**：属于第三方聚合内容，不能直接分发；只做本地 CBZ。
- **电影大全、短视频解析、资源嗅探、音乐解密、图床、临时邮箱/手机号、广告 SDK、原神/怀旧游戏**：不属于“工具补缺”，继续不做。

## 推荐落地顺序

### A 组：低风险直接依赖（建议先做）

1. `adaptech-cz/Tesseract4Android` + `tessdata_fast` → 图片 OCR。
2. `cats-oss/android-gpuimage` → 图片滤镜 8–10 个。
3. `thegrizzlylabs/sardine-android` → WebDAV 云备份。
4. `androidx.exifinterface` → EXIF 写入。

这四项都是“加依赖 + 包一层 UI”，不需要改现有引擎，返工风险最低。

### B 组：移植配方（第二批）

5. `PersonX-46/CryptX` → 加密/哈希/隐写页面。
6. `yangjie10930/EpMedia` → 视频倒放、LOGO、BGM、滤镜、音频裁剪的 FFmpeg 配方。
7. `roxycon-dev/Ciallo-Reader` → 本地 CBZ 阅读。

### C 组：参考不合并（第三批）

8. `T8RIN/ImageToolbox` → 抠图/放大/拼图/参数面板的交互参考。
9. `devhyper/open-video-editor` → Media3 Transformer 的 Compose 管线参考。
10. `nextcloud/android` → 云同步状态/冲突处理参考。

## 验收边界

- 本轮是**项目选型**，没有改代码、没有新增依赖、没有编译。
- 许可证结论来自仓库 LICENSE / README；`android-gpuimage` 的 Apache-2.0 来自 README 声明，仓库根目录未找到 LICENSE 文件，正式接入前需再确认。
- `RxFFmpeg` 的“无 LICENSE”是当前仓库根目录检索结果，不排除许可证放在其他分支/文件；正式使用前必须让上游明确。
- 所有项目只验证了 README/功能描述，没有做 Android 编译或真机运行；接入时按项目现有 `ffmpeg-kit`/Compose 版本重新适配。
