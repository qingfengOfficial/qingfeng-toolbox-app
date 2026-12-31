# 清风工具箱 v2.6（R66 持续增强）更新公告记录

> 记录时间：2026-12-22（UTC+8）  
> 版本基线：**versionName 2.6 / versionCode 26（保持 2.6 不变）**  
> 主题：按 GitHub 开源补缺清单新增「音频工具箱」与「WebDAV 云备份」两项工具

## 一、新增工具：音频工具箱

- 依据 `ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md`（EpMedia MIT 配方、RxFFmpeg 功能清单）；不引入第二个 FFmpeg，不复制上游代码，无新增依赖。
- `media/audio/AudioToolkitEngine.kt`：
  - 操作：格式转换、压缩、裁剪、变速（0.5x–2.0x，atempo 不变调）、合并（concat 滤镜，统一 44.1kHz/立体声/FLTP）。
  - 输出格式：MP3 / M4A / AAC / FLAC / WAV / OGG；码率 64–320 kbps；采样率自动 / 22.05k / 44.1k / 48k；无损格式忽略码率。
  - 输入通过应用私有缓存副本读取，输出写缓存文件，由系统文档选择器保存，不覆盖原文件。
  - 取消调用 `FFmpegKit.cancel`，失败时删除半成品并返回 FFmpeg 最后一行错误。
- `media/audio/AudioToolkitScreen.kt`：选择/追加/移除多文件、处理方式与参数 chips、裁剪双滑块、进度条与取消、输出结果保存与大小对比。
- 路由：`QfRoutes.AUDIO_TOOLKIT`（`audio_toolkit`），`MainScreen` 注册；工具中心新增「音频工具箱」条目（媒体分类）。

## 二、新增工具：WebDAV 云备份

- 依据开源补缺清单 P0「版本化云备份」与 Sardine（Apache-2.0）WebDAV 能力方向；使用工程已有 OkHttp 自实现（PROPFIND / MKCOL / PUT / GET / DELETE），未新增依赖。
- `data/backup/BackupRestoreManager.kt`：新增 `exportBytes`、`restoreFromBytes`，导出/恢复核心逻辑复用为 `buildExportBytes`、`restoreFromRaw`，原本机导入导出行为不变。
- `data/backup/WebDavBackupManager.kt`：
  - 配置：服务器地址（http/https 校验）、账号、应用密码（`LocalSecretBox` Android Keystore 加密保存，留空沿用旧密码）、云端目录（默认 `qingfeng-toolbox-backup`，自动 MKCOL）。
  - 上传：`qingfeng-backup-yyyyMMdd-HHmmss.json`，上传成功后仅保留最近 3 个版本；列表 PROPFIND 解析 href / 大小 / 修改时间；支持下载恢复与删除。
  - 错误提示区分 401/403/404/409/507；备份大小上限沿用 20 MB。
- `ui/screens/WebDavBackupScreen.kt`：配置表单、保存、测试连接、上传进度阶段、云端版本列表、恢复/删除二次确认、「上次恢复结果」摘要与 http 明文提示。
- 路由：`QfRoutes.WEBDAV_BACKUP`（`webdav_backup`），`MainScreen` 注册；工具中心新增「WebDAV 云备份」条目（安全分类，联网）。

## 三、公告与文档

- `core/AppVersion.kt` 新增置顶公告 `v2_6_enhance_audio_toolkit_webdav_backup_2026_12_22`。
- `README.md` 更新为 R66 持续增强；`THIRD_PARTY_NOTICES.md` 新增第二十七节（EpMedia / RxFFmpeg / Sardine / Nextcloud 参考边界）。
- 新增本文件、`reports/ROUND295_R66_AUDIO_WEBDAV_20261222.md` 与单测 `AudioToolkitEngineTest`（7 项参数/校验断言）。
- 版本号保持 2.6 / versionCode 26 未变。

## 四、验证与边界

- 编译/打包与三包校验见 ROUND295 报告。
- 无真机/模拟器：音频裁剪进度、各编码输出、合并多文件与真实 WebDAV 服务器（坚果云/Nextcloud）上传恢复均未实测；HTTPS 证书、重定向与服务端 PROPFIND 命名空间差异可能需真机微调。
- 未运行 Debug 全量编译/全量单测/新截图渲染（4GB 构建机限制）。
