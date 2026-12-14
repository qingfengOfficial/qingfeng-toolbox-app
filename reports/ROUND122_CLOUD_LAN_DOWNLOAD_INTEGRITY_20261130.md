# Round122 — 云枢下载完整性校验

日期：2026-11-30  
基线：清风工具箱 v2.3 Round121  
范围：云枢目录共享的客户端文件下载可靠性；未修改 LocalSend 上游协议、音乐、视频、YunX、阅读器和下载记录数据结构。

## 1. 问题确认

Round121 服务端 `/download` 已声明 `Content-Length`，并支持 HTTP Range；目录 `/api/list` 也会返回 SAF Provider 提供的文件 `size`。但原客户端只把响应流顺序写入 `OutputStream`，不核对 HTTP 状态是否为完整响应，也不比较实际收到字节数与目录记录/HTTP 长度。网络提前断开或文件在列目录后发生变化时，应用有可能把不完整文件反馈为已保存。

## 2. 本轮修改

- `CloudLanShareClient.download()` 增加 `expectedBytes` 参数，默认 `-1` 以兼容未知文件大小的 Provider；现有唯一 UI 调用点传入目录项 `node.size`。
- 只接受 HTTP 200 完整下载响应，非 200 响应均进入失败路径，避免把未请求的 206 部分响应当作完整文件。
- 在开始写入前比较 HTTP `Content-Length` 与已知的目录文件大小；读取过程中累计实际字节数；读取结束后分别对照目录元数据和 HTTP 声明长度。
- 将校验规则抽取为无 Android 依赖的 `CloudLanDownloadLengthGuard`，客户端在写入前与读完后分别调用；只有长度校验通过后才显式 flush 并返回实际字节数。长度不一致、远端文件变化或流读取异常都会抛出错误，不再显示“已保存”。
- UI 在失败时尝试通过 `DocumentsContract.deleteDocument()` 删除本次 `CreateDocument` 创建的目标文档；根据 Provider 返回结果区分“已清理”和“可能残留不完整文件”。
- 应用内公告、README、CHANGELOG 和发布说明更新为 Round122；应用仍为 v2.3 / versionCode 5。

## 3. 验证

- `tools/test_round122_cloud_lan_download_integrity.py`：11/11 项源码契约检查。
- `tools/round122/run_cloud_lan_length_smoke.sh`：独立 Kotlin/JVM 测试 8/8，覆盖正常、零字节、未知长度、文件变化、截断和超长数据。
- `tools/test_round104_native_cloud_share.py`：覆盖 SAF、TLS、只读 API 和下载入口的历史回归。
- `tools/round95_cloud_lan_static_test.py`：31/31，覆盖 Range、服务生命周期、传输中心路由与上游 LocalSend 集成边界。
- `tools/test_round104_native_cloud_share.py`：26/26；`tools/test_round103_unified_localsend_transfer_center.py`：22/22；LocalSend finalizer 幂等性测试通过。
- Round110–122 历史阅读器测试全部通过；`tools/qf_quality_gate.py`：XML 151/151、Kotlin 460 个文件扫描、80 个导航声明无重复路由、159 个资源引用无缺失，0 errors / 0 warnings。

上述为源码契约测试，不等于 Android 类型编译或双设备网络验收。当前环境未安装 Flutter、Dart、Rust/Cargo；LocalSend Flutter AAR 尚未构建。本轮重新执行 `./gradlew :app:compileDebugKotlin --no-daemon`，Wrapper 下载 `gradle-9.0.0-all.zip` 时仍因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 失败，Gradle 未启动；没有 APK 或真机测试。未修改原 Gradle 镜像。

## 4. 仍未完成

1. 内容级 SHA-256 文件哈希校验（本轮只有字节长度一致性校验）。
2. 云枢客户端断点续传 UI 与续传任务持久化。服务端 Range 支持不代表客户端已实现断点续传。
3. IPv6 地址发现、配对与连接。
4. 真实设备上验证 SAF Provider 文件大小元数据可靠性、删除失败场景、断网恢复与大文件下载。
5. LocalSend Flutter AAR/Rust 核心宿主构建、双设备发现与互传验收。

本轮没有把任何未执行的构建或真机测试标记为通过。
