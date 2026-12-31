# 清风工具箱 v2.6（R70 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：继续按用户要求直接移植上游源码——CryptX 文件签名与 ImageToolbox 图片切分

## 一、文件签名（直接移植 CryptX）

- 上游：`PersonX-46/CryptX`（MIT，Copyright (c) 2024 PersonX）。
- 原样复制三个文件到 `app/src/main/java/com/example/cryptography/signature/`，与上游逐字节一致、未改算法：
  - `KeyLoader.kt`：RSA-4096 密钥对生成（`generateKeyPair()`）、PKCS#8 私钥 PEM 与 X.509 公钥 PEM 编码/加载。
  - `Signer.kt`：`SHA256withRSA` 流式签名（8192 字节缓冲）。
  - `Verifier.kt`：`SHA256withRSA` 流式验签。
- 新增 `security/FileSignatureScreen.kt`，三页签：
  1. **生成密钥**：后台线程生成 RSA-4096，对私钥/公钥 PEM 做截断预览，可分别保存 `.pem` 或复制全文；离开页面后内存密钥清除。
  2. **签名文件**：选择任意文件与私钥 PEM（可复用本次生成的私钥），流式签名后展示签名长度与签名 SHA-256，可保存 `.sig` 原始二进制或复制 Base64。
  3. **验证签名**：选择原始文件、公钥 PEM 与 `.sig`，给出明确的「签名有效 / 签名无效」结论与原因提示。
- 本页只补 SAF 选文件与 `cacheDir` 临时 File 中转（上游 API 需要 `File`），操作后立即删除；单文件上限 512MB，PEM/签名文本上限 64KB，避免占满缓存。
- 路由 `QfRoutes.TOOL_SIGNATURE = "tool_signature"`；工具中心「安全」分类新增「文件签名」。
- 许可证沿用 R69 的 `licenses/CryptX-MIT.txt` 与 `app/src/main/assets/licenses/CRYPTX_MIT.txt`。

## 二、图片切分（直接移植 ImageToolbox）

- 上游：`T8RIN/ImageToolbox`（Apache-2.0，Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)），`feature/image-splitting` 模块。
- 移植两个文件到 `app/src/main/java/com/t8rin/imagetoolbox/image_splitting/`：
  - `domain/SplitParams.kt`：保留 `withAspectRatio()` 按目标宽高比推算行列的算法与上游数据字段；`ImageFormat/Quality` 枚举替换为无依赖的本地 `SplitFormat`（PNG/JPEG）与 `quality: Int`。
  - `data/AndroidImageSplitter.kt`：保留切格双层循环与 `calculatePartSizes()` 逐格尺寸/百分比归一化算法；去掉上游 `ImageGetter`/`ShareProvider` 缓存和分享依赖，`split()` 直接返回 `List<Bitmap>`。
- 新增 `media/ImageSplitScreen.kt`：
  - 1–10 行 × 1–10 列（最多 100 张），预设 2×2 四宫格、3×3 九宫格、1×3、3×1。
  - 自定义各行/各列占比（正数、个数校验，按上游总和归一化，余数归最后一格）。
  - 「按宽高比推算」：支持 `1`、`16:9` 或小数，调用上游 `withAspectRatio()` 更新行列。
  - 预览用 `Canvas` 画出原图与按真实切分尺寸计算的网格分线；可切换 PNG 无损或 JPEG（质量 60–100）。
  - 保存通过 `OpenDocumentTree` 选择文件夹，在其中的 `qingfeng-split-yyyyMMdd-HHmmss` 子目录逐张写入 `tile-rXX-cXX.png/.jpg`，不覆盖原图。
  - 选图复用 `ImageStegoEngine.loadBitmap`（ImageDecoder，最多 800 万像素、软件位图）。
- 路由 `QfRoutes.TOOL_IMAGE_SPLIT = "tool_image_split"`；工具中心「设计」分类新增「图片切分」。
- 许可证沿用 R69 的 `licenses/ImageToolbox-Apache-2.0.txt` 与 `app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_upstream_port_signature_image_split_2026_12_22`。
- `README.md` 更新为 R70；`THIRD_PARTY_NOTICES.md` 新增第三十一节，记录上游文件、许可证与适配说明。
- 新增本文件与 `reports/ROUND299_R70_UPSTREAM_PORT_20261222.md`。
- 版本号保持 2.6 / versionCode 26 未变；未新增 Gradle 依赖。

## 四、验证与边界

- Release 编译、三 ABI 打包、签名与 DEX 校验见 ROUND299 报告。
- 无真机/模拟器：RSA-4096 密钥生成耗时、PEM 导入导出、签名/验签与相册切图保存尚未真机实测；本轮未执行 JVM 单测（4GB 构建机限制）。
- 验签页只接受本页/CryptX 生成的原始二进制 `.sig`（RSA-4096 为 512 字节），不自动解析 Base64 签名文本。
- 图片切分对超大图仍以 800 万像素为上限；10×10 会同时保留原图与中间格位图，极低内存设备可能较慢。