# Round95 — 云枢局域网手机共享与 LocalSend 上游嵌入

日期：2026-11-12  
基线：清风工具箱 v2.2 Round94  
范围：云枢主入口重构、局域网只读共享服务、LocalSend 上游源码纳入与 Flutter add-to-app 接入准备。

## 1. 目标与边界

本轮按用户最终要求拆分两项能力：

- **云枢局域网共享**：发起者主动选择手机目录并启动共享；同一局域网其他设备扫码/输入地址浏览、预览、下载。
- **清风快传**：使用 LocalSend 上游完整 Flutter + Rust 实现处理设备发现、发送/接收、审批、队列、通知和传输协议；不再扩写第二套 Kotlin 网络引擎。

两者不共用端口、会话、文件权限、服务和传输队列。

## 2. 云枢实现内容

新增：

- `app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareScreen.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/cloudlan/CloudLanShareService.kt`

修改：

- `ui/QfRoutes.kt`
- `ui/MainScreen.kt`
- `ui/screens/ToolsScreen.kt`
- `filetools/FileToolsScreen.kt`
- `MainActivity.kt`
- `AndroidManifest.xml`

实现特性：

1. 通过 `OpenDocumentTree` 选择共享目录，并保存 SAF 读取授权。
2. 服务绑定 Wi-Fi/以太网接口上的私有 IPv4 地址，不绑定通配地址，不主动使用蜂窝公网接口。
3. 随机生成 256-bit 等效临时访问令牌；二维码和复制链接携带令牌。
4. 前台服务显示持续通知，通知操作可停止共享；运行期间使用 WakeLock 支持屏幕关闭后的服务响应。
5. 远端只开放 `GET` / `HEAD`：`/api/list`、`/api/info`、`/preview`、`/download`。
6. 文件目录列表按 SAF 子文档查询；浏览器不能提交任意 `content://` URI。服务仅允许访问本次共享树枚举并登记的文档 URI。
7. 浏览器页面包含应用安装包、图片、视频、音频、文档、压缩包、其他分类，以及当前目录搜索、图片/视频/PDF 预览。
8. 下载支持单区间 HTTP Range；未知文件长度使用 chunked stream，避免 `readBytes()` 将大文件整体载入内存。
9. 固定线程池限制并发；HTTP 请求头、目录列表和 URI 映射数量均设上限。
10. 停止共享会关闭 ServerSocket、释放 WakeLock、撤销 token 并清理运行状态。

安全边界：

- 远端无上传、覆盖、重命名、删除 API；默认只读。
- 访问令牌用于鉴权，不是加密。当前局域网服务使用 HTTP 明文，只能在可信 Wi-Fi/以太网中使用。
- 服务只绑定私有 IPv4 接口；仍需在真实设备上验证不同 OEM 的接口命名、热点和以太网环境。
- 单次共享仅选择一个 SAF 根目录；不自动暴露整台手机存储。

## 3. 云枢旧账号入口处理

- 主导航原 `CLOUD_DRIVE` 符号现在映射到 `cloud_lan_share`，打开新云枢局域网共享页面。
- Round94 的 E32 邮箱登录页面不再是主入口；旧 `CloudDriveRepository` / `CloudDriveScreen` 源文件暂时保留作历史迁移审计，未删除服务器数据，也未宣称完成云端数据迁移。
- 本轮未修改 E32 服务端；旧账号数据如需迁移到本机共享目录，仍须用户手动下载/备份，不能把旧 `ownerId` 数据直接映射为 SAF 文件。

## 4. LocalSend 上游源码纳入

纳入目录：`integrations/localsend/upstream/`

上游快照：LocalSend `1.18.2+64`。源码包含 Flutter UI、`packages/localsend_isolates`、Rust `packages/core`、Rust bridge、Android 原生 `MainActivity` / SAF helper、测试及 Apache-2.0 LICENSE。

新增：

- `integrations/localsend/android-host-bridge-template/LocalSendFlutterActivity.kt.template`
- `integrations/localsend/android-host-bridge-template/FastDocumentFile.kt.template`
- `integrations/localsend/android-host-bridge-template/FileOpener.kt.template`
- `integrations/localsend/prepare_flutter_module.sh`
- `integrations/localsend/finalize_host_integration.sh`
- `integrations/localsend/README.md`
- `integrations/localsend/PINNED_TOOLCHAIN.txt`
- `integrations/localsend/ANDROID_MANIFEST_MERGE_TEMPLATE.xml`
- `integrations/localsend/ANDROID_THEME_TEMPLATE.xml`

快传路由新增 `LocalSendHostEntryScreen`：当嵌入 Activity 类已由 AAR 接入时动态启动上游 LocalSend FlutterActivity；未接入时回退旧 Kotlin 兼容界面，并明确显示“LocalSend 上游迁移中”。这避免编译期直接依赖尚未生成的 Flutter embedding。

### 尚未完成的 LocalSend 构建步骤

上游工程工具链与清风宿主不同：

| 项目 | 清风宿主 | LocalSend 上游 |
|---|---|---|
| Kotlin | 1.9.20 | 2.2.0 |
| AGP | 8.7.3 | 8.12.1 |
| Gradle | 8.11.1 | 8.13 |
| Compile SDK | 35 | 36 |
| Flutter | 无 | 3.41.9 |
| Dart | 无 | 3.11.x |
| Rust | 无 | 1.97.1 |

准备脚本将原上游 `app/` 保留为 `app_upstream/`，再在原 workspace 的 `app/` 位置生成 Flutter add-to-app module；原 `packages/` 与 Rust workspace 路径保持不变。`flutter build aar` 成功后，finalizer 从生成的 POM 自动读取精确 Maven 坐标，再写入宿主依赖、复制原生桥接并合并 Activity/Service/权限。

**当前没有 Flutter/Dart/Rust/Android SDK，因此脚本未运行，AAR 未生成，finalizer 未运行，LocalSend UI 还不能在 ToolboxApp 中启动。** 旧 Kotlin 兼容引擎暂时保留作为回退。只有完成 AAR、宿主编译、双向 LocalSend 互操作和后台接收测试后，才应移除旧 `LanShareService`。

上游合并后会请求 `QUERY_ALL_PACKAGES`、`REQUEST_INSTALL_PACKAGES` 等权限；它们范围较大或受分发平台限制，正式分发前需要重新审查。Apache-2.0 LICENSE 已随源码保留。

## 5. 验证结果

- `round95_cloud_lan_static_test.py`：29/29 PASS。
- AndroidManifest XML：解析通过。
- 云枢浏览器端内嵌 JavaScript：提取后 `node --check` 通过。
- 新增 Kotlin 源文件使用本机 `kotlinc` 做语法解析扫描：未发现 `expecting` / `unexpected tokens` 等语法诊断；Android / Compose 依赖未提供，因此这不是类型检查或编译通过。
- `bash -n`：LocalSend 两个集成脚本语法通过。
- `test_round95_localsend_finalizer.py`：使用模拟 Flutter Maven POM 在临时宿主验证依赖/Manifest/桥接文件合并，并重复运行验证幂等性，通过。
- `./gradlew :app:compileDebugKotlin --offline`：未能进入 Gradle 构建。Wrapper 尝试下载项目锁定的 Gradle 8.11.1，配置的 `mirrors.cloud.tencent.com` DNS 返回 `UnknownHostException`。未更改用户要求保留的 Gradle 镜像配置。
- 未构建 APK；未执行 Android 真机、双设备、屏幕关闭、网络切换、热点/IPv6、超大文件 Range 下载实测。

## 6. 后续验收清单

1. Flutter 3.41.9 + Rust 1.97.1 下运行 `prepare_flutter_module.sh`、`flutter pub get`、`flutter build aar`。
2. 运行 `finalize_host_integration.sh`，检查合并后的 Manifest 和权限。
3. 宿主执行 `:app:compileDebugKotlin`、`assembleDebug`。
4. 两台 Android：清风↔官方 LocalSend 双向发送 APK、图片、视频、文档、文件夹、多文件。
5. 接收审批/拒绝、二维码配对、发现多网卡、通知、屏幕熄灭、App 切后台、进程重建、Wi-Fi 切换和取消恢复。
6. 云枢：SAF 根目录权限撤销、目录深层浏览、同 Wi-Fi 电脑浏览器、图片/视频/PDF、Range seek、大文件、并发浏览、停止立即失效、热点和以太网。
7. 完成以上真机验收后移除旧 Kotlin 快传引擎，避免双实现长期共存。


## 追加状态（Round103，2026-11-20）

当前产品入口已按用户后续要求收敛为一个原生“局域网传输中心”：旧云枢浏览器目录分享不再出现在主导航，历史 cloud_lan_share 路由只作为兼容入口并映射到统一中心；LocalSend 的浏览器链接分享选项在宿主嵌入 UI 中隐藏，实际应用内互传仍待 Flutter AAR 构建与双设备验收。旧 Kotlin 引擎源文件暂留用于迁移审计，不再作为用户入口或静默回退。
