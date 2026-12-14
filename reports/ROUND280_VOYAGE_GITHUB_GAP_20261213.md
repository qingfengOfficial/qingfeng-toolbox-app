# Round280 · GitHub Voyage 与清风工具箱功能差距审计

> **2026-12-13 前提修正：Voyage 1.0.17 不在 GitHub。本报告不再作为 Voyage 源码对照或移植依据，只保留为历史调研。开源补缺清单见 `ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md`。**

日期：2026-12-13
审计对象：GitHub `sunkm/Voyage`、本地 Voyage 1.0.17 逆向报告、清风工具箱 v2.3（versionCode 93）
结论：**公开 GitHub 上没有 Voyage 1.0.17 的完整源码；`sunkm/Voyage` 只是 2022 年的早期开源版，能提供功能名和算法思路，但不是当前 APK 的源码。真正还值得补的功能，集中在视频/音频配方、图片滤镜、加密编码、阅读替换规则与本地漫画、版本化云备份五块。**

---

## 一、先纠正一个关键前提

| 项目 | 实际身份 | 与 Voyage 1.0.17 的关系 |
| --- | --- | --- |
| `sunkm/Voyage` | 包名 `com.manchuan.tools`，版本 3.2.0（3020），README 只有 `YuanHangTools / 一个具有众多功能的工具箱`，GPL-3.0，默认分支 master，初始提交 2022-10-03 | **不是同一份源码**。它是早期“远航工具箱”开源版；当前 APK 是 `com.cityray.aihrplus.vgjx` 的 Voyage 1.0.17，功能体量和工程结构都更新 |
| `dluvian/voyage` | 包名 `com.dluvian.voyage`，Nostr 客户端 | 与工具箱无关，已排除 |
| 本地 Voyage 1.0.17 | `com.cityray.aihrplus.vgjx`，应用名 Voyage 工具箱 / 川意工具箱 | 目前只有逆向报告和 APK，没有公开 GitHub 源码 |

所以这份报告做的是**功能级对比**，不是源码级 diff。`sunkm/Voyage` 里可以直接借鉴的是“功能清单、FFmpeg 配方思路、图片算法名”，不能直接 merge 它的 Activity、DialogX、AgentWeb、广告/统计 SDK 和旧工程结构。

当前清风基线：

- 102 个 `*Screen.kt`
- 63 个 `ToolItem`（含隐藏/合并入口）
- PDF 19 种操作；图片 8 种模式；视频 8 种操作；文字 5 组；网络诊断 3 种
- API 调试器已支持 cURL / Postman / OpenAPI / HAR 导入、cURL/HAR 导出、请求集合、单环境 `{{key}}` 变量

---

## 二、结论先行

### 已经追平或超过 GitHub 版的模块

这些不要再从 GitHub 搬，搬了反而是降级：

- **PDF**：合并、拆分、提取/删除、页序、旋转、裁剪、图片互转、提取文字/图片、页码、水印、整页重绘、批注、自签名、文档信息、加解密，共 19 种。GitHub 版的 PDF 能力远薄于清风。
- **API 调试器**：cURL/Postman/OpenAPI/HAR 导入、请求集合、环境变量，GitHub 版没有同等级实现。
- **阅读器**：TXT/EPUB、书源导入/编辑/诊断、换源、目录更新提醒、TTS、阅读排版。GitHub 版没有同等级实现。
- **音乐**：播放器、发现、排行榜、下载、本地库、歌词、音质、均衡器。GitHub 版是早期 StarrySky 播放器。
- **视频离线**：HLS/DASH 清单缓存、队列、排序、清理、缓存占用。GitHub 版只有 M3U8 下载 Activity。
- **快传**：FastShare 协议、设备发现、二维码配对、文件夹传输、接收审批。GitHub 版是旧的 SendFile/TransferFile。
- **主题/工具管理**：iOS/Google/AMOLED/液态玻璃、工具显示隐藏与排序、快捷工具。GitHub 版只有基础设置。
- **TOTP、二维码、文档扫描、Excel→PDF、通知历史、应用搜索/权限/存储分析**：清风已有完整实现。

### 还值得补的六个方向

1. **视频/音频 FFmpeg 配方**：GitHub 有亮度、对比度、降噪、倒放、CRT、宽高比、H.264、音频格式/压缩；清风视频只有 8 项，音频只有“从视频提取”。
2. **图片滤镜与 EXIF 编辑**：GitHub 有黑白、像素化、素描、低多边形、图片加文字、EXIF 编辑；清风有裁剪/证件照/旋转/缩放/拼图/长图/水印/EXIF 只读，缺少滤镜和 EXIF 写入。
3. **加密、哈希、进制、隐写**：GitHub 有 AES、DES、3DES、RC4、MD5、SHA、HMAC-MD5、HMAC-SHA、进制转换；清风文字工具只有 Base64/URL/Unicode/Hex/HTML 转义。
4. **阅读替换规则 + 本地 CBZ 漫画**：APK 有替换规则、订阅、289 条漫画源；清风有换源/更新，但没有替换规则 UI，也没有漫画阅读。漫画源有版权风险，**只建议做本地 CBZ，不建议分发在线漫画源**。
5. **版本化云备份**：APK 只同步“功能收藏/排序/主题”，保留最近 N 个版本，支持本机覆盖云端、云端覆盖本机、恢复指定版本、冲突提示。清风目前只有本机 JSON 导入导出。
6. **少量系统小工具**：Wake-on-LAN、媒体扫描、色觉模式、金属探测、听力/色觉/斯特鲁普测试。价值低于前五项，适合作为“手机实验室”补丁，不适合单独开一轮。

### 不建议优先

- 电影大全、短剧解析、资源嗅探、音乐解密、视频解析、网盘搜索、磁力搜索：版权与合规风险高。
- 图床、临时邮箱/手机号、IP 纯净度、备案/QQ/归属地/快递查询：依赖第三方 API，隐私和稳定性都不可控。
- 广告/统计 SDK、会员/积分、登录注册、Genshin 工具箱、怀旧游戏：与工具主线无关，且会扩大包体和审核面。
- 949 条书源 / 289 条漫画源的直接分发：自用可以，商业化不能直接打包分发。

---

## 三、GitHub 版有、清风没有或较浅

| 方向 | GitHub 具体功能 | 清风现状 | 判断 |
| --- | --- | --- | --- |
| 视频画面 | 亮度 `Bright`、对比度 `Contrast`、降噪 `Denoise`、倒放 `Reverse`、CRT `Crt`、宽高比 `Aspect`、YUV `YUVideo`、H.264 `H264` | 压缩、裁剪、变速、抽帧、提取音频、静音、旋转、GIF | **P0**，全部可复用现有 FFmpeg 引擎 |
| 视频格式/音频 | `FormatVideo`、`Hls`、`AudioFormat`、`FormatAudio`、`CompressAudio` | 视频容器/编码选项只在压缩里；音频只能从视频提取 | **P0/P1**，建议独立“音频工具箱” |
| 图片滤镜 | 黑白 `BlackGreyPhoto`、像素化 `PicturePixel`、素描 `PhotoMiao`、低多边形 `LowPoly` | 8 种模式里没有滤镜 | **P1**；低多边形依赖的 `RxLowpoly` 未声明许可证，不建议引入，可自写或跳过 |
| 图片文字/EXIF | `PhotoText`、`ExifEdit` | 文字水印已有，但限 40 字、无多行海报排版；EXIF 只读 | **P1**，EXIF 写入是明确缺口 |
| 加密/编码 | AES、DES、3DES、RC4、MD5、SHA、HMAC-MD5、HMAC-SHA、BaseConvert | Base64、URL、Unicode、Hex、HTML 转义 | **P0/P1**，纯本地、无新依赖，适合放“安全”分类 |
| 网络 | `WakeOnLan`、`PortsScan`、`ServerInfo`、`WebSiteSourceCode` | Ping、DNS、TCP 单端口 | **P1/P2**；WOL 最简单，端口段扫描要限制范围与频率 |
| 系统 | `MetalDetection`、`MediaScanner`、`AppLocal` | 手机检测有尺子/分贝/屏幕/触摸；DeviceScreen 已有 HDR/广色域；无金属探测、媒体扫描、应用语言切换 | **P2**，价值低，别为凑数加 |
| 备份/云 | 只有 `Sardine` WebDAV 演示，没有完整云备份 | 本机 JSON 导入导出 | **P1**，需要自研，不能算“移植” |
| 阅读 | GitHub 源码没有漫画/替换规则 | 小说书源、换源、更新、TTS 已有 | **P1**，从 APK 侧补替换规则 + 本地 CBZ |
| 内容/第三方 | `ShortVideo` 短视频解析、`Genshin` 原神工具箱、`Games` 怀旧游戏、`Movies` 电影大全、`Lanzou`、`Kuaidi`、`QQNumQuery` | 已有在线影视/IPTV/短剧，不做版权解析；无原神/游戏/第三方查询 | **不做**，版权/隐私/相关性都不合适 |

> 旧代码不能照抄：`CompressAudioActivity` 用 `-b:v` 给音频设码率，参数是错的；`AspectActivity` 只用 `-aspect` 改显示比例，并不会真正裁剪/补边；大量 `GlobalScope.launch` 没有生命周期取消；文件路径还在用 `Environment.getExternalStorageDirectory()`。这些只能当“功能名”，实现要按清风现有 SAF/MediaStore/协程/FFmpegKit 重写。

---

## 四、APK 1.0.17 有、GitHub 源码没有、清风也没有

| 功能 | 说明 | 优先级 |
| --- | --- | --- |
| 版本化云备份 | 只同步收藏、排序、主题；保留最近 N 版；本机覆盖云端/云端覆盖本机/恢复指定版本；冲突提示 | **P0** |
| 加密/隐写/进制 | AES/DES/3DES/RC4/MD5/SHA/HMAC + 进制转换 + PNG LSB 隐写 | **P0/P1** |
| 阅读替换规则 | 正则替换、净化规则、按书/全局启用；当前只有 Legado 数据模型，没有 UI | **P1** |
| 本地漫画/CBZ | 本地 ZIP/CBZ 阅读、翻页、进度；不做在线 289 源 | **P1** |
| 图片进阶 | 去摩尔纹、色调曲线、模糊、抠图、ASCII 艺术、九宫格切图、图片转段落 | **P1/P2**；抠图可用 MediaPipe，摩尔纹/色调曲线成本高 |
| OCR/文档识别 | 扫描件文字识别、PDF OCR；APK 用 ML Kit，清风无 OCR | **P1/P2**；Tesseract 离线但中文准确率/包体要实测 |
| 音频工具 | 音频混合、音效、人声分离、有声书；当前只有提取音频 | **P2/P3**；人声分离模型重，不建议先做 |
| 感官测试 | 听力、色觉、斯特鲁普、金属探测、频闪 | **P2**；加免责声明，别做成医疗诊断 |
| WebDAV/FTP/图床 | WebDAV 客户端、FTP 服务器、图床 | **P2/P3**；WebDAV 可服务于云备份，FTP/图床不优先 |
| 生活小工具 | 全球电台、节拍器、白噪音、钢琴、历史上的今天、黄历 | **P3**；与工具主线弱相关 |
| CTF/GitHub 下载 | CTF 赛事、GitHub 文件下载 | **P3**；niche，且 GitHub API 有速率限制 |

---

## 五、推荐路线：一次只深化一个模块

### 方案 A（推荐）：视频/音频处理 8 → 18

新增 8 个视频操作：亮度、对比度、降噪、倒放、CRT、宽高比、H.264/HEVC 转码、视频水印；新增 2 个音频操作：音频格式转换、音频压缩。

- 复用：`VideoToolkitEngine.Operation` + `ffmpeg-kit-full`
- 成本：3–5 天（含 UI、进度、取消、失败回退）
- 理由：GitHub 最大的一簇功能，复用度最高，不需要新依赖，用户感知直接
- 验收：每个操作输出可播放文件；取消能杀进程；不覆盖原文件；不支持的编码有明确提示；10 分钟 1080P 视频不 OOM

### 方案 B：图片处理 8 → 14

新增：黑白、像素化、素描、文字海报、EXIF 编辑、九宫格切图、ASCII；可选抠图换背景。

- 复用：`ImageToolbox.Options` + Bitmap/Canvas
- 成本：4–6 天；抠图另加 3–5 天
- 注意：不引 `RxLowpoly`（无许可证）；像素化/黑白/素描用 CPU 实现即可；EXIF 写入用 `ExifInterface`，保留原图
- 验收：12MP 图片不 OOM；EXIF 写入后系统相册/工具能读回；滤镜前后有对比预览；不覆盖原图

### 方案 C：安全与编码

新增：AES/DES/3DES/RC4、MD5/SHA/HMAC、进制转换、PNG LSB 隐写。

- 复用：`javax.crypto` + `MessageDigest` + `Mac`，无新依赖
- 成本：2–4 天
- 注意：密钥不写日志、不默认存盘；AES 用 GCM 或明确标注 CBC/IV；哈希只做摘要，不宣称“加密”
- 验收：NIST/RFC 测试向量通过；加解密 round-trip；错误密钥明确失败；大文件不一次性读入内存

### 方案 D：阅读 + 备份

新增：阅读替换规则、本地 CBZ 漫画、WebDAV 三版本云备份。

- 复用：`ReaderBookSourceRepository` 的 Legado 规则引擎；`Sardine`（Apache-2.0）；本地 CBZ 用 `ZipFile` + Coil
- 成本：6–9 天
- 注意：不做在线漫画源；WebDAV 凭据加密存储；冲突必须让用户选，不静默覆盖
- 验收：替换规则能按书开关；100 页 CBZ 翻页不 OOM；云备份能上传/下载/恢复 3 个版本；断网/401/空间不足有明确提示

---

## 六、许可证与风险

| 上游 | 许可证 | 用法 |
| --- | --- | --- |
| `sunkm/Voyage` | GPL-3.0 | 与当前 AGPL-3.0 可按开源惯例组合；建议功能级重写，保留版权/许可/NOTICE，正式发布前做一次许可复核 |
| `T8RIN/ImageToolbox` | Apache-2.0 | 可参考图片滤镜/OCR/抠图实现，保留 NOTICE 与专利条款 |
| `readium/kotlin-toolkit` | BSD-3-Clause | 可参考 EPUB/PDF/CBZ 渲染 |
| `roxycon-dev/Ciallo-Reader` | MIT | 可参考本地 TXT/EPUB/CBZ 阅读器结构 |
| `tesseract-ocr/tesseract` | Apache-2.0 | 离线 OCR 引擎；中文 traineddata 约十几 MB，需实测准确率 |
| `google-ai-edge/mediapipe` | Apache-2.0 | 本地人像分割/抠图；模型会增加包体 |
| `thegrizzlylabs/sardine-android` | Apache-2.0 | WebDAV 客户端 |
| `GopeedLab/gopeed` | GPL-3.0 | 多协议下载器；不建议引入，当前 DownloadManager/Media3 已够用，BitTorrent/ed2k 会扩大合规面 |
| `abhriyaroy/RxLowpoly` | 未声明 | **不引入**；低多边形自写或跳过 |

---

## 七、最终建议

如果只选一个，选 **方案 A：视频/音频处理 8 → 18**。它最符合“单模块继续深化”，复用现有引擎，新增功能都能被用户直接感知，而且能一次把 GitHub 版最集中的视频/音频配方补齐。

如果更想补“工具感”，选 **方案 C：安全与编码**，成本最低、纯本地、没有版权和模型风险。

如果更想补“内容阅读”，选 **方案 D**，但建议拆成两轮：先替换规则，再本地 CBZ，最后云备份。

云备份在产品优先级上是 P0，但它不是 GitHub 移植，且要新增 WebDAV/版本管理，建议单独一轮，不和 A/B/C 混做。

本轮只做审计，没有改代码、没有升版本、没有打包 APK。
