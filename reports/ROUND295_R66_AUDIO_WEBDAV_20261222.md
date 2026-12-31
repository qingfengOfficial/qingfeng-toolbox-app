# Round295 · 清风工具箱 v2.6 R66：音频工具箱 + WebDAV 云备份

日期：2026-12-22；版本：**2.6 / versionCode 26（不变）**

## 背景

按 `reports/ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md` 开源补缺清单继续补齐工具：清单中「独立音频工具箱 / 音频裁剪」与「版本化 WebDAV 云备份」仍为未完成项；CBZ、OCR、GPU 滤镜、EXIF、加密哈希、视频滤镜/倒放、进制转换、WOL 等前序轮次已落地。

## 改动文件

- 新增 `media/audio/AudioToolkitEngine.kt`、`media/audio/AudioToolkitScreen.kt`
- 新增 `data/backup/WebDavBackupManager.kt`、`ui/screens/WebDavBackupScreen.kt`
- 修改 `data/backup/BackupRestoreManager.kt`（新增 `exportBytes` / `restoreFromBytes`，原行为不变）
- 修改 `ui/QfRoutes.kt`、`ui/MainScreen.kt`、`ui/screens/ToolsScreen.kt`
- 修改 `core/AppVersion.kt`、`README.md`、`THIRD_PARTY_NOTICES.md`
- 新增 `app/src/test/java/com/toolbox/allinone/media/AudioToolkitEngineTest.kt`
- 新增 `CHANGELOG_v2.6_R66.md`、本报告

## 验证

- 编译：`compileReleaseKotlin` 成功（第 1/2 次失败后修 3 处：备份 `buildExportBytes`/`restoreFromRaw` 补 `suspend` 与 `return`、`LinearProgressIndicator` 改用命名 `modifier` 并移除当前 Material3 不支持的 `gapSize`/`drawStopIndicator`；第 3 次 BUILD SUCCESSFUL in 3m 8s）。
- 打包：`mergeDexRelease` BUILD SUCCESSFUL in 4m 37s；`assembleRelease -x lintVital*` BUILD SUCCESSFUL in 3m 26s（签名校验 OK）。
- 三包：aapt2 `versionCode=26 versionName=2.6` minSdk 29；apksigner 证书 SHA-256 `8252166e...a6362d` 与 R65 一致。
- 三包 DEX 均含「音频工具箱」「WebDAV 云备份」「格式转换」「atempo」「qingfeng-backup-」，以及 `AudioToolkitEngine`、`WebDavBackupManager`。
- 产物 SHA-256：
  - arm64-v8a `6a624c8fa987df96befca101dda4eb82a8a44d8c636654c7c2ccf146faefec78`
  - universal `55141bcce066706aa3b61f4f2be8643469aa803f8d90682c1b833ba007570a3c`
  - x86_64 `680879aecb0dd8d53f19de10afb1c8d3c9f656ec6d2cc83a3e12583b907dac5b`
- 单测 `AudioToolkitEngineTest` 已写入但本轮未执行（4GB 构建机限制，未跑测试任务）。
- 代码静态契约：音频 5 种操作、6 种格式、6 档码率、4 档采样率、5 档速度；WebDAV 配置加密、MKCOL/PROPFIND/PUT/GET/DELETE、保留 3 版、恢复二次确认。

## 未做与风险

- 真机未测：FFmpeg 各编码输出、合并多文件、取消/进度、WebDAV 真实服务器联通、Keystore 加解密与网络异常提示。
- WebDAV PROPFIND 解析基于标准 DAV 响应；若某服务使用自定义命名空间或绝对 URL 编码，真机需微调。
- 未新增第三方依赖；未运行 Debug 全量编译/单测/截图。
