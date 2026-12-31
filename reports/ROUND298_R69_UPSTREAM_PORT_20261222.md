# Round298 · 清风工具箱 v2.6 R69：上游源码直移（ImageToolbox ASCII + CryptX 文件隐写）

日期：2026-12-22；版本：**2.6 / versionCode 26（不变）**

## 背景

用户明确要求「继续增加功能，直接移植源码，不要自己设计」。本轮查看并浅克隆两个候选仓库：`T8RIN/ImageToolbox`（Apache-2.0）与 `PersonX-46/CryptX`（MIT），选取依赖最独立、可直接复用源码的模块落地：
- ImageToolbox 的 `lib/ascii/ASCIIConverter.kt`（单文件 239 行，仅依赖 android.graphics 与 core-ktx），新增「ASCII 字符画」工具。
- CryptX 的 `cryptography/.../SteganographyUtils.kt`（单文件 119 行，仅依赖 android.graphics 与 core-ktx），新增「文件隐写」工具，支持任意文件而非 R67 自研文字格式。

## 改动文件

- 新增 `app/src/main/java/com/t8rin/ascii/ASCIIConverter.kt`（与上游逐字节一致，保留原 Apache-2.0 头与包名）
- 新增 `app/src/main/java/com/example/cryptography/utils/SteganographyUtils.kt`（保留 MIT 版权说明、原包名与 LSB 格式；`QF-PORT-FIX 1–3` 修复容量重复除 8、非法头校验、逐位读取内存）
- 新增 `media/AsciiArtScreen.kt`、`security/FileStegoScreen.kt`
- 修改 `ui/QfRoutes.kt`（`TOOL_ASCII` / `FILE_STEGO`）、`ui/MainScreen.kt`（注册两个 composable）、`ui/screens/ToolsScreen.kt`（新增两个工具条目）
- 修改 `core/AppVersion.kt`（R69 置顶公告）、`README.md`、`THIRD_PARTY_NOTICES.md`（第三十节）
- 新增 `licenses/CryptX-MIT.txt`、`licenses/ImageToolbox-Apache-2.0.txt` 及 `app/src/main/assets/licenses/` 同名运行时副本
- 新增 `CHANGELOG_v2.6_R69.md`、本报告

## 验证

- 静态接线：`ASCIIConverter.kt` 与上游 SHA/字节一致；路由、MainScreen、工具中心、公告与许可证检查 11/11 通过；toolItems 72 条；`AppVersion.NAME=2.6`、`CODE=26`。
- 编译：首次 `compileReleaseKotlin` 失败于 `AsciiArtScreen` 同时导入 `android.graphics.Color` 与 Compose `Color`；改成 `AndroidColor` 别名后第二次 `BUILD SUCCESSFUL in 5m 46s`（仅 deprecation 警告）。
- DEX：`:app:mergeDexRelease` `BUILD SUCCESSFUL in 7m 29s`。
- 打包：待 `assembleRelease` 完成（见下方追加）。
- 打包：`:app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease` `BUILD SUCCESSFUL in 3m 30s`（内建签名校验通过）。
- 三包：aapt2 `com.toolbox.allinone versionCode='26' versionName='2.6'`，minSdk 29 / targetSdk 35；apksigner 证书 SHA-256 `8252166e663f787f09aaa61a6319d19b42a533f4dd841b7e96d37dc0e1a6362d` 与 R68 一致。
- DEX 检索（Python 原始字节）：三包均含 `com/t8rin/ascii/ASCIIConverter`、`com/example/cryptography/utils/SteganographyUtils`、「ASCII 字符画」「文件隐写」「源码直移」「把任意文件藏进图片」；仅注释标记 `QF-PORT-FIX` 不在 DEX（符合预期）。APK 内均含 `assets/licenses/CRYPTX_MIT.txt` 与 `assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。
- 产物 SHA-256：
  - arm64-v8a `fb0125ad757a90ec7b20fbc7da01941d1d67c2b6d34d1fe3e4a3777f72b363e9`（183,395,081 字节）
  - universal `19a85cad3b8bd6aeab1a0b917cf866d1064a0ab927da6f06a2a071d03d23977e`（245,558,737 字节）
  - x86_64 `a55b02b8851bd799a624bc962b889371c6d453aff8b5364b6a7940e2f49bb3c4`（190,604,259 字节）
- 单测：本轮未新增/未执行 JVM 单测（4GB 构建机限制）；无真机/模拟器与 layoutlib 截图。


## 未做与风险

- 无真机/模拟器：ASCII 字符画选图、朝向/密度、复制与 TXT/PNG 保存，以及文件隐选拔文件、PNG 导出与提取还原尚未真机实测；未执行 layoutlib 截图与 JVM 单测（4GB 构建机限制）。
- 文件隐写保持 CryptX 原格式但修复了上游明显缺陷；未验证与上游 APK 生成文件的交叉互读（仅按源码格式逐位保持兼容）。
- 文件名 UTF-8 上限 512 字节在提取侧校验，写入侧尚未预先拦截超长文件名。
- 两种隐写页互不通用：R67 图片隐写页用自研 `QFLSB1` RGB 三通道文字格式，R69 文件隐写页用 CryptX 蓝通道单 bit 文件格式。
- LSB 均为轻度隐藏，不提供加密与抗篡改；敏感数据需先 AES-256-GCM 加密再隐藏。
- 未新增依赖、未引入 ImageToolbox 其他模块或 CryptX 其他功能。