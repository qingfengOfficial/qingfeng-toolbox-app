# Round272：主题可访问性 / 系统分享与磁贴 / PDF 批注与数字签名

日期：2026-12-13
范围：差距清单第 2、3、4 项的第一批真实链路；不新增依赖，不改导航结构。

## 1. 主题可访问性（第 2 项）

- `ui/theme/Theme.kt`
  - 新增 `ThemeKeys.FONT_SCALE = "theme_font_scale"`、`ThemeKeys.HIGH_CONTRAST = "theme_high_contrast"`。
  - `ToolboxTheme` 读取 `fontScale`（0.85–1.35）与 `highContrast`。
  - 字体缩放通过 `LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * fontScale)` 实现，只放大字体，不放大 dp/触控尺寸。
  - 高对比度把 `onSurfaceVariant` 提升为 `onSurface`，并加强 `outline`/`outlineVariant`。
- `ui/screens/ThemeStudioScreen.kt`
  - 新增字体缩放滑杆（85%–135%）、高对比度开关；应用时持久化，重置恢复 100%/关闭。
- `ui/theme/ThemeProfileCodec.kt`
  - 两个新键纳入导入/导出白名单。

## 2. 系统分享接收与快捷设置磁贴（第 3 项）

- `AndroidManifest.xml`
  - MainActivity 增加 `singleTop`，以及 `ACTION_SEND`（`text/plain`、`image/*`、`application/pdf`）、`ACTION_SEND_MULTIPLE`（`image/*`）、`ACTION_PROCESS_TEXT` 过滤器。
  - 注册 `SearchQuickTileService`、`MemoQuickTileService`，权限 `BIND_QUICK_SETTINGS_TILE`。
- `MainActivity.kt`
  - `sharedStream()` 兼容单 Uri 与多 Uri，Android 13 用类型化 `getParcelableExtra`。
  - 文件分享：申请持久 URI 权限，写入 `ExternalFileRequest`，导航 `file_tools`。
  - 文本/划词分享：写入 `NoteEntity`（标题“分享内容”、分类“分享”，上限 20,000 字），成功后导航 `tool_memo`。
- `QuickTileServices.kt`（新建）
  - 基类统一设置磁贴图标/标签；`SearchQuickTileService → global_search`，`MemoQuickTileService → tool_memo`。
  - Android 14 使用 `PendingIntent` 版本的 `startActivityAndCollapse`，旧版本走 `Intent`。

## 3. PDF 批注与数字签名（第 4 项）

- `filetools/PdfToolbox.kt`
  - `addTextAnnotation()`：按页码 + 相对坐标（0–1）写入 26×26 的 `PDAnnotationText` 便签，内容上限 4000 字，输出新 PDF。
  - `signDocument()`：
    - 运行时生成 RSA 2048 密钥对与 10 年自签名 X.509 证书；
    - `PDSignature` 设置 `FILTER_ADOBE_PPKLITE` / `SUBFILTER_ADBE_PKCS7_DETACHED`，写签名人、地点、用途、时间；
    - `PDVisibleSignDesigner` + `PDVisibleSigProperties` 在指定页左下角生成可见签名域（白底、蓝框、签名人/用途/地点/时间）；
    - BouncyCastle `CMSSignedDataGenerator` 生成 PKCS#7；
    - `saveIncremental()` 增量保存，保留原文档与已有签名。
- `filetools/PdfToolboxScreen.kt`
  - `PdfMode` 增加 `ANNOTATE`（第 18 种）与 `SIGN`（第 19 种），全部加入 `pdfModeGroups`。
  - 批注面板：页码、横向 0–1、纵向 0–1、批注内容。
  - 签名面板：签名人、用途、地点、页码。
  - 模式文案改为“19 种操作”，默认文件名增加“清风_加批注”“清风_已签名”。
  - 工具中心 PDF 条目同步为“19 种操作”，能力标签加入“批注 / 数字签名”；文件工具页描述加入“批注、签名”。

## 4. 审计与验证

- 新增 `src/tools/audit_round272_234.py`：56 项源码契约，覆盖主题键/UI/导入导出、Manifest 过滤器、分享路由、磁贴、PDF 两种新模式、19 个模式的分组完整性。
- 同步 `src/tools/audit_full_app_features.py`：PDF 模式数量与文案从 17 更新为 19。

验收结果（`.tasks/round272-theme-share-pdf/verify.log`）：

- `audit_round272_234.py`：58/58
- `audit_full_app_features.py`：42/42
- `audit_component_theme.py`：退出码 0
- `audit_theme_language.py`：退出码 0
- `audit_popup_shapes.py`：退出码 0
- `audit_ios_controls.py`：退出码 0
- `:app:compileDebugKotlin`：BUILD SUCCESSFUL（2m 13s，全部 up-to-date）

## 5. 未做与风险

- **未做 PDF OCR**：项目无 ML Kit 依赖/缓存，`--offline` 构建不能安全新增；现有“提取文字”只处理已有文字层。
- **未做视频 HLS/DASH 离线与下载内核**：Media3 offline 类存在但未接 `DownloadService`/下载索引；Gopeed native `.so` 不在源码包。本轮不把入口标成“已支持”。
- **未做 CA 信任链/时间戳/证书管理**：签名是本人自签名，适合完整性校验与个人留存，不等同于 CA 受信签名。
- **未做真机验收**：当前环境无 ADB 设备、无模拟器。分享面板、磁贴是否出现在目标 ROM、PDF 可见签名在 Android 运行时的渲染均未实测；只完成源码契约与 Kotlin 编译。
- **PDF 签名视觉位置固定**：只在指定页左下角，尺寸 180×60 pt，不提供拖拽定位。
- **分享文本去重**：同一段文本重复分享会生成多条备忘录，未做内容去重。
- **磁贴是单次动作**：点击即打开页面，不是常驻开关；`onStartListening` 只设置 `STATE_INACTIVE`，不反映当前页面状态。
