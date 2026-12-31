# Round296 · 清风工具箱 v2.6 R67：图片隐写 + 音频工具箱增强

日期：2026-12-22；版本：**2.6 / versionCode 26（不变）**

## 背景

延续 `reports/ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md` 与 `ROUND288_FULL_AUDIT_20261220.md`：CryptX 的图片隐写尚未落地，R66 音频工具箱只覆盖转换/压缩/裁剪/变速/合并，缺倒放、淡入淡出与混音。

## 改动文件

- 新增 `security/ImageStegoEngine.kt`、`security/ImageStegoScreen.kt`
- 修改 `media/audio/AudioToolkitEngine.kt`、`media/audio/AudioToolkitScreen.kt`
- 修改 `ui/QfRoutes.kt`、`ui/MainScreen.kt`、`ui/screens/ToolsScreen.kt`
- 修改 `core/AppVersion.kt`、`README.md`、`THIRD_PARTY_NOTICES.md`
- 修改 `app/src/test/java/com/toolbox/allinone/media/AudioToolkitEngineTest.kt`；新增 `app/src/test/java/com/toolbox/allinone/security/ImageStegoEngineTest.kt`
- 新增 `CHANGELOG_v2.6_R67.md`、本报告

## 验证

- 编译：`compileReleaseKotlin` 一次通过，BUILD SUCCESSFUL in 3m 32s。
- 打包：`mergeDexRelease` BUILD SUCCESSFUL in 4m 38s；`assembleRelease -x lintVital*` BUILD SUCCESSFUL in 3m 34s（签名校验 OK）。
- 三包：aapt2 `versionCode=26 versionName=2.6` minSdk 29；apksigner 证书 SHA-256 `8252166e...a6362d` 与 R66 一致。
- 三包 DEX 均含「图片隐写」「QFLSB1」「未发现清风隐写数据」「倒放」「淡入淡出」「混音」「amix=」以及 `ImageStegoEngine`、`ImageStegoScreen`。
- 产物 SHA-256：
  - arm64-v8a `78be72e82461820e85be159d12681092ecda18b5b5e28c0712320e0ac67a9031`
  - universal `bc7ec4df2b4d0fef458eee88e4cc0558fe3271f87932945b2b5ec3f663a2f43d`
  - x86_64 `ec0aac5c6736df8736dfdef6c033ac6983e435fd0d28366c5d62621ad0d70a6e`
- 单测 `AudioToolkitEngineTest`（已扩展 3 项）与 `ImageStegoEngineTest`（5 项）已写入但本轮未执行（4GB 构建机限制）。
- 静态契约：图片隐写 2 页签、10 字节头、800 万像素上限、PNG 输出；音频 8 种操作（新增 3 种）、FADE 4 档时长、MERGE/MIX 多输入。

## 未做与风险

- 无真机：相册解码（HEIC/WebP）、大图 PNG 保存、隐写提取与新增音频操作未实测；未执行 JVM 单测（构建机限制）。
- LSB 不抗压缩/编辑、不抗 stego 分析，不提供加密；已在界面与公告说明敏感内容先 AES。
- 未新增第三方依赖。
