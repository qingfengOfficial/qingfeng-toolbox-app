# Round299 · 清风工具箱 v2.6 R70：上游源码直移（CryptX 文件签名 + ImageToolbox 图片切分）

日期：2026-12-22；版本：**2.6 / versionCode 26（不变）**

## 背景

延续用户「继续增加功能，直接移植源码，不要自己设计」要求，在 R69 的基础上继续从 GitHub 上游仓库选取依赖可控、许可兼容的真实模块，保留版权/许可与来源说明，应用内只补主题一致的页面、路由、入口、SAF 保存与必要安全保护。

- `PersonX-46/CryptX`（MIT）的 `cryptography/.../signature/`：`KeyLoader.kt`、`Signer.kt`、`Verifier.kt`，做「文件签名」工具。
- `T8RIN/ImageToolbox`（Apache-2.0）的 `feature/image-splitting`：`SplitParams.kt`、`AndroidImageSplitter.kt`，做「图片切分」（九宫格/多宫格）工具。

## 改动文件

- 新增 `app/src/main/java/com/example/cryptography/signature/{KeyLoader,Signer,Verifier}.kt`（与上游逐字节一致）
- 新增 `app/src/main/java/com/t8rin/imagetoolbox/image_splitting/domain/SplitParams.kt`（保留 Apache-2.0 头与 `withAspectRatio`，以本地 `SplitFormat` + `quality: Int` 替换上游 `ImageFormat/Quality`）
- 新增 `app/src/main/java/com/t8rin/imagetoolbox/image_splitting/data/AndroidImageSplitter.kt`（保留 Apache-2.0 头、切分循环与 `calculatePartSizes`，返回 `List<Bitmap>`）
- 新增 `security/FileSignatureScreen.kt`、`media/ImageSplitScreen.kt`
- 修改 `ui/QfRoutes.kt`（`TOOL_SIGNATURE` / `TOOL_IMAGE_SPLIT`）、`ui/MainScreen.kt`（注册两个 composable）、`ui/screens/ToolsScreen.kt`（安全新增「文件签名」、设计新增「图片切分」）
- 修改 `core/AppVersion.kt`（R70 置顶公告）、`README.md`、`THIRD_PARTY_NOTICES.md`（第三十一节）
- 新增 `CHANGELOG_v2.6_R70.md`、本报告；许可证沿用 R69 的 CryptX-MIT 与 ImageToolbox-Apache-2.0 副本，无新增依赖

## 验证

- 上游一致性：`KeyLoader.kt / Signer.kt / Verifier.kt` 与 CryptX 上游逐字节 `diff -q` 一致；`SplitParams.kt / AndroidImageSplitter.kt` 保留 Apache-2.0 头与核心算法，适配点写在文件头与 THIRD_PARTY_NOTICES 第三十一节。
- 静态接线：路由 `TOOL_SIGNATURE` / `TOOL_IMAGE_SPLIT` 注册于 QfRoutes + MainScreen；ToolsScreen 新增两个 ToolItem（74 条）；许可证副本 4 个文件存在；`AppVersion.NAME=2.6`、`CODE=26`，`app/build.gradle.kts` versionCode 26 / versionName 2.6。
- 编译：第一次 `:app:compileReleaseKotlin` 失败于 `FileSignatureScreen.kt:651` 的非法 `verifyResult?.let { ... } else if`；改为先 `val verified = verifyResult` 再 `if (verified != null) ... else ...` 后，第二次 `BUILD SUCCESSFUL in 3m 38s`（仅既有 deprecation 警告）。
- DEX：`:app:mergeDexRelease` `BUILD SUCCESSFUL in 6m 8s`。
- 打包：`:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` `BUILD SUCCESSFUL in 3m 39s`（内建签名校验通过）。
- 三包：aapt2 `com.toolbox.allinone versionCode='26' versionName='2.6'`，minSdk 29 / targetSdk 35；apksigner 证书 SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d` 与 R69 一致。
- DEX 检索（Python 原始字节）：三包均含 `com/example/cryptography/signature/KeyLoader`、`Signer`、`Verifier`、`com/t8rin/imagetoolbox/image_splitting/domain/SplitParams`、`data/AndroidImageSplitter`，以及「文件签名」「图片切分」「源码直移」「RSA-4096」「九宫格」「qingfeng-split-」；APK 内均含 `assets/licenses/CRYPTX_MIT.txt` 与 `assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。
- 产物 SHA-256：
  - arm64-v8a `a5cfcc7decdfe42733a3db50794cfcdea3b5e30b191bccd6ef181814a9d584d0`（183,591,689 字节）
  - universal `e735636ae8b52559275541a2b65fa64c0c6f375d7ff5c9ce31d5240c8e5a2259`（245,755,345 字节）
  - x86_64 `72c528d4e29b55de5c2093c820cb821305e99d24a12ace5f1b19bbb5f18b12a9`（190,800,867 字节）
- 单测：本轮未新增/未执行 JVM 单测（4GB 构建机限制）；无真机/模拟器与 layoutlib 截图。

## 未做与风险

- 无真机/模拟器：RSA-4096 生成耗时、PEM 导入/导出、签名/验签与相册切图保存尚未真机实测；未执行 JVM 单测与 layoutlib 截图（4GB 构建机限制）。
- 签名/验签通过 cacheDir 临时 File 走上游 API，完成立即删除；文件上限 512MB，超出会拒绝。
- 验签只识别原始二进制 `.sig`（RSA-4096 为 512 字节），不自动解析 Base64 文本。
- 图片切分上限 10×10=100 格，选图沿用 800 万像素上限；大图高格数时内存占用会上升。
- 上游 ImageToolbox 的 `ImageFormat/Quality` 与 `ImageGetter/ShareProvider` 已按工程现状适配为本地枚举与 SAF 保存，非逐字节复制核心之外的全部模块。