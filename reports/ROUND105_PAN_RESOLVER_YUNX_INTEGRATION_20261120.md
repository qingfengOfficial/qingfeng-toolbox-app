# Round105：独立网盘解析入口与 YunX 外部应用接入

日期：2026-11-20  
基线：`清风工具箱_v2.3_双模式局域网传输中心_云枢原生共享_Round104_20261120_src.tar.gz`  
参考项目：用户上传的 `YunX-master.zip`（包名 `com.yunx.app`，版本 `1.3.1`，许可证 `AGPL-3.0`）

## 本轮完成

1. 新增独立路由 `pan_resolver`，不复用 `CLOUD_DRIVE`；Round104 的 `CLOUD_DRIVE = CLOUD_LAN_SHARE` 兼容别名保持原样。
2. 新增独立 `filetools/panresolver` 功能目录：
   - `PanShareDetector.kt`：仅做分享链接平台识别和提取码提示，不调用网盘接口。
   - `PanResolverViewModel.kt`：仅保存当前页面内存态；不会持久化分享链接或提取码。
   - `PanResolverScreen.kt`：链接粘贴、平台识别、提取码输入、解析唤起和账号/凭证边界提示。
   - `YunXCompanionContract.kt`：生成 YunX 已有的 `yunx://resolve?url=...&pwd=...` 深链。
3. 工具中心、文件工具页与快捷入口均已增加“网盘解析”。
4. Manifest 只增加对 `com.yunx.app` 的定向可见性查询，没有申请 `QUERY_ALL_PACKAGES`。
5. 分享链接只在用户点击“交给云析解析”时交给 YunX；清风工具箱不保存 Cookie/JWT、不访问 YunX 账号数据库、不把网盘任务写进 LocalSend 或云枢共享状态。
6. 视频解析功能未接入此入口，音乐 QuickJS、阅读 Rhino、LocalSend 与云枢原生 mTLS 传输逻辑未改动。

## YunX 项目审计结论

- YunX README 声明 AGPL-3.0，`LICENSE` 是 GNU AGPL v3；其网盘解析代码集中在 `data/network/ShareLinkParser.kt`、多个平台 `*ResolveRepository.kt` 与 `data/repository/AccountDirectory.kt`。
- YunX 当前版本使用 Kotlin 2.1.0、AGP 8.13.0、Compose BOM 2026.06.01、compileSdk 36；Round104 工具箱使用 Kotlin 1.9.20、AGP 8.7.3、Compose BOM 2024.10.01、compileSdk 35。直接复制完整网盘仓库会带入强版本耦合与大量 Room/网络/下载依赖，不能当作“复制几个文件”处理。
- YunX 现有 `util/DeepLinks.kt` 支持 `yunx://resolve?url=<编码链接>&pwd=<提取码>`；它从 `url` 取出原文，并把 `pwd` 拼回链接，`MainActivity` 再将其交给现有解析 Tab。本轮已逐项对照该接收逻辑。当前没有发现供第三方 App 调用的稳定 Binder/IPC 结果 API。
- 为避免把 AGPL 代码直接并入清风工具箱主 APK，本轮不复制 YunX 解析实现；采用用户设备上独立安装 YunX 后通过明确的 URI 深链唤起。这减少了源码链接与依赖混合，但并不构成正式法律意见，也不保证任何具体分发组合的法律结论。若未来要求把 YunX 解析 UI/仓库直接编入同一个 APK，应先处理 AGPL 对衍生/组合程序和对应源代码提供的义务。
- YunX 的 `Agent.md` §3.36 说明其账号 Cookie/JWT 和下载请求头现阶段以明文保存在应用私有数据中（另有口令派生 AES-GCM 认证备份）。清风工具箱没有复制该凭证存储方案；用户登录凭证仍留在 YunX 自己的应用空间。建议用户只在信任的官方版本中登录。

## 当前可用能力与边界

- 已实现：清风工具箱页面入口、链接识别、提取码输入、剪贴板粘贴、深链组装和指定目标包的唤起逻辑；真实跨应用跳转仍待设备验证。
- 必要条件：设备已独立安装 YunX（包名 `com.yunx.app`），并且其版本保留 `yunx://resolve` 深链行为。
- 不宣称已完成：清风工具箱内直接呈现远端目录、清风内直接登录网盘、清风下载中心直接接管 YunX 下载任务、跨应用返回解析结果、双端统一账号管理。这些都需要 YunX 增加稳定 IPC/API 或另行授权后进行更深度的双端协议开发。
- 如果 YunX 未安装，页面显示安装提示；清风工具箱不会静默切换到自己实现的网盘 API。

## 验证结果

- Round105 Python 静态集成检查：16/16 PASS（包含目标包名常量一致性、已识别 URL 规范化交接检查）。
- 纯 Kotlin JVM 冒烟：13 个平台域名识别用例（含 123pan API 分享地址与新版 lanzn.com 域名）、提取码识别、不支持域名拒绝、深链编码合同均 PASS。
- AndroidManifest XML 解析：PASS。
- 完整 `:app:compileDebugKotlin`：BLOCKED。实际执行 `./gradlew :app:compileDebugKotlin --no-daemon` 时，Gradle Wrapper 下载 8.11.1 因 `UnknownHostException: mirrors.cloud.tencent.com` 失败；未修改原镜像源。
- 对 4 个新增 Kotlin 文件和 4 个修改过的 Kotlin 文件进行语法扫描，没有发现语法专属诊断；由于未提供 Android/AndroidX/Compose/coroutines classpath，工具以未解析依赖报错退出，不能视为类型检查或编译通过。
- 未生成 APK，未进行 Android 真机安装、YunX 已安装/未安装两种状态的 UI 运行、跨应用深链跳转或真实网盘平台登录/解析测试。
- 逐项验证记录见 `reports/ROUND105_VALIDATION_20261120.txt`。

本轮交付的是工具箱内独立网盘解析入口和对 YunX 现有深链的应用间接入，不是把 YunX 全功能代码合并进清风工具箱，也不是清风工具箱内部原生网盘下载引擎。
