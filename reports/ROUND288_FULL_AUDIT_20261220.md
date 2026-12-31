# Round288 全功能审查与开源能力补全（v2.9）

日期：2026-12-20（UTC+8）  
基线：R58 / v2.8 / versionCode 28  
结果：v2.9 / versionCode 29

## 1. 审查范围与方法

1. 静态扫描工具清单与导航注册：
   - `ui/screens/ToolsScreen.kt`：`toolItems` 中 `ToolItem(` 共 **66** 条。
   - `ui/QfRoutes.kt`：**88** 个路由常量；`ui/Navigation.kt`：**24** 个 `Screen` 项。
   - `ui/MainScreen.kt`：**108** 处 `composable(...)` 路由注册；对照工具条目、首页精选、搜索、收藏、最近使用与工作台映射，除 `tool_hub/*` 统一入口和 `tool_music` / `tool_reader` 别名外全部可达。
2. 占位与空壳排查：全仓库检索 `TODO / FIXME / 待实现 / 尚未实现 / 暂未实现 / NotImplementedError / 开发中 / 敬请期待 / 即将上线 / 暂未开放`，结果为 0；抽查主力页面均为完整实现。
3. 能力盘点（结合源码）：
   - 视频处理原仅 8 种操作（压缩/裁剪/变速/抽帧/提取音频/静音/旋转/GIF），缺常用画面调整与倒放。
   - 文字工具原有 7 组（统计/转换/行处理/编码/JSON/正则/拼音），缺进制转换。
   - 网络诊断原有 Ping/DNS/TCP/IP 子网，缺局域网唤醒。
   - 二维码有生成与相机扫描，缺相册选图识别。
   - 图片工具 11 模式、OCR、EXIF、PDF/Excel/加密/CBZ/阅读/音乐/影厅等保持原实现，未发现“开发中”占位。
4. 参考历史审计报告：`ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md`（开源选型与禁复制清单）、`ROUND287_DESIGN_USABILITY_AUDIT_20261217.md`（触控目标、Toast、字号、硬编码颜色等设计债）。

## 2. 本轮实际改动

### 2.1 视频处理（参考 EpMedia / RxFFmpeg）
- 新增 `BRIGHTEN / CONTRAST / DENOISE / REVERSE`，新增 `EffectLevel` 三档与 `effectFilter()`。
- 命令生成接入 `buildLegacyCommand`：`eq`、`hqdn3d`、`reverse` + `areverse`。
- UI 增加对应选择面板与倒放内存提示；输出后缀与图标 when 穷举同步补齐。
- 仅参考开源项目公开功能/滤镜配方，不复制代码、不新增第三方依赖。

### 2.2 文字工具进制转换
- 新增 `texttools/BaseConverter.kt`（BigInteger、2–36 进制、正负号、前缀识别、中文错误）。
- `TextToolsScreen` 新增「进制」模式与面板；拼音模式继续由 `else` 兜底。

### 2.3 网络诊断 Wake-on-LAN
- 新增 `network/WakeOnLan.kt`：MAC 解析、102 字节魔术包、UDP 9 发送。
- `NetworkDiagnosticsScreen` 新增 `DiagMode.WOL` Tab、输入框、按钮及结果展示；`NetworkProbeResult` 使用真实字段 `target/label/success/latencyMs/detail`。

### 2.4 二维码相册识别
- `QRCodeScreen` 接入 `PickVisualMedia` 与 `ImageDecoder`，相册按钮常驻扫描底栏与无相机权限页。
- 新逻辑封装为 `decodeQrFromImageUri`，与相机扫描共用 ZXing `MultiFormatReader`。

### 2.5 可用性与文档
- 触控目标：`MusicDiscoverScreen`「更多」36→44dp；`ToolManagerScreen` 上下移 28→40dp；`QuickToolPickerScreen` 移除点击区与选择按钮 36→44dp。
- `README.md` 顶部与当前版本段同步 v2.9；`AppVersion` 升 2.9/29 并置顶公告；`app/build.gradle.kts` 同步 versionCode 29 / versionName 2.9。

## 3. 本轮未做（明确边界）

- 未接入 WebDAV 云备份（需新增依赖与服务器配置，且当前 README 明确不做云同步；如需要可另起一轮评估 `thegrizzlylabs/sardine-android`）。
- 未新增独立音频工具箱/音频裁剪（现有视频处理中的提取音频与文件转换保持可用）。
- 未接入 MediaPipe 等 AI 能力；未批量重构 53 处 Toast 与全局硬编码颜色（属于更大范围设计债）。
- 未在真机/模拟器执行点按、局域网唤醒、真实相册识码或 FFmpeg 新滤镜；无 ADB/KVM，构建机仅有 JVM 单测与 APK 静态校验。

## 4. 外部参考

- EpMedia（MIT）：<https://github.com/yangjie10930/EpMedia> —— 功能列表包含滤镜、倒放音视频。
- RxFFmpeg：<https://github.com/microshow/RxFFmpeg> —— 功能列表包含倒放音视频、添加滤镜。
- ZXing（工程既有依赖）：相册识图继续使用其 `MultiFormatReader` 与 `RGBLuminanceSource`。
- Voyage 1.1.4（工程既有反编译参考）：网络唤醒、进制转换等工具型能力的交互参考；未复制其代码。

## 5. 验证

- 调试编译：`/home/user/qf_r59_compile2.log`（BUILD SUCCESSFUL 4m40s）。
- 全量单测：155/155 通过，`/home/user/qf_r59_test1.log`；新增 7 项（BaseConverterTest 3 / WakeOnLanTest 2 / VideoEffectRecipeTest 2）。
- Release：mergeDexRelease 需更大堆内存单独跑（`qf_r59_release2.log`，2300m），再 1536m 增量 assembleRelease 成功（`qf_r59_release3.log`，3m29s）；三包 APK 为 versionCode 29 / versionName 2.9，签名 SHA-256 与基线一致。
- 正式包：`清风工具箱-v2.9-R59-正式包/` 含三架构 APK、SHA256SUMS.txt、发布说明与真机验收清单。