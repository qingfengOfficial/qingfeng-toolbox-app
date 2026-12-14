# 清风工具箱 v2.3 · Round131 文件管理器 SAF 目录统计与 ZIP 创建安全增强

日期：2026-12-02  
基线：Round130 `清风工具箱_v2.3_Round130_YunX八平台转存目录清风化_20261202_src.tar.gz`  
范围：文件管理器目录属性统计、ZIP 创建预算、属性统计错误反馈与历史静态测试维护。  
构建约定：用户负责 Android Studio/Gradle 编译；本轮没有运行 Gradle、APK 构建或设备测试。

## 1. 本轮实际修改

### 1.1 SAF 目录属性统计

`FileBrowserTools.calculateSize()` 原先递归调用 `DocumentFile.listFiles()`，没有为目录统计设置最大条目数、层级和累计字节预算，也没有逐层检查协程取消。本轮增加：

- 最多 10,000 个目录/文件条目；
- 最多 128 层递归深度；
- 最多累计统计 2 GiB 文件数据；
- 每层递归前执行 `ensureActive()`；
- 通过规范化 URI 身份集合检测重复目录引用，避免异常 Provider 造成循环遍历。

超过预算、权限变化或 Provider 读取失败时抛出可读异常，不再无限遍历。

### 1.2 ZIP 创建

`compressToZip()` 继续使用应用私有临时 ZIP，完整创建成功后才写入 SAF 目标。本轮增加：

- 最多 10,000 个 ZIP 条目；
- 最多 128 层目录深度；
- 最多 2 GiB 实际读取源数据；
- 同时核对 Provider 声明文件长度和实际流式读取量，避免未知/不准确长度绕过上限；
- 检测重复目录 URI；
- 每次递归和流读取继续检查协程取消。

失败时继续在 `finally` 删除临时 ZIP；调用端仍删除未完成的目标文件。ZIP 解压已有路径穿越、条目数、单文件和总解压字节上限未改变。

### 1.3 属性统计 UI 错误反馈

`FileBrowserScreen.showProperty()` 增加取消异常透传与普通错误提示，并将 `busy=false` 放入 `finally`。目录超限或 SAF Provider 失败时，用户会看到“属性统计未完成”及具体原因，不会因为异常而遗留加载状态。

### 1.4 历史回归断言维护

- Round61 的许可证断言更新为检查当前根目录 AGPL-3.0 与独立第三方许可证台账，移除对早期已废弃自定义许可证文案的过时假设。
- Round62 的 Rhino ajax / LocalSend PIN 断言更新为当前真实方法签名与界面警告文案，未放宽安全要求。
- Round130 公告测试更新为 Round130 留在历史公告中、Round131 是当前最新公告。

## 2. 修改文件

- `app/src/main/java/com/toolbox/allinone/filetools/FileBrowserTools.kt`
- `app/src/main/java/com/toolbox/allinone/filetools/FileBrowserScreen.kt`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `tools/test_round131_file_browser_traversal_safety.py`（新增）
- `tools/test_round61_audit_remediation.py`
- `tools/test_round62_converter_security.py`
- `tools/test_round130_yunx_save_destination.py`
- `README.md`
- `CHANGELOG_v2.3.md`
- `docs/release/RELEASE_NOTES_v2.3.md`
- 本报告与验证记录

应用版本保持 `2.3 / versionCode 5`。未更改 Gradle 镜像、依赖、Manifest、SAF 授权策略、复制/移动逻辑、数据库或其他模块业务数据。

## 3. 定向静态验证

| 检查 | 结果 |
|---|---:|
| Round131 文件管理器安全专项 | 13/13 |
| Round48 文件扫描安全回归 | 10/10 |
| Round59 功能增强检查 | 通过 |
| Round60 文件管理/转换回归 | 23/23 |
| Round61 跨模块整改回归 | 15/15 |
| Round62 转换/PDF/Rhino/传输安全回归 | 18/18 |
| Round58 天气/小组件/文件管理回归 | 16/16 |
| Round123 LocalSend 原生核心契约 | 28/28 |
| Round122 云枢长度完整性 | 11/11 |
| Round124 云枢 SHA-256 | 7/7 |
| Round125 云枢断点续传 | 18/18 |
| Round130 YunX 转存回归 | 45/45 |
| 离线质量门禁 | XML 151/151；Kotlin 463；重复路由 0；未解析资源 0；错误 0；警告 0 |

一次性执行全部 `tools/test_*.py` 的批量命令超过执行时限，因此本报告只统计上表中明确完成的定向回归，不声称全量测试套件全部通过。

## 4. 验收边界

- 按用户要求，本轮没有执行 `./gradlew`、`compileDebugKotlin`、`assembleDebug` 或 APK 打包。
- 没有 Android 真机测试。SAF Provider 对 `listFiles()` 的实际响应、超大目录性能、取消响应时间、ZIP 写入不同 Provider 的行为，仍需用户编译安装后实测。
- 2 GiB 是本轮目录统计与 ZIP 创建的保护预算，不代表文件管理器所有复制/移动功能的容量上限；原有复制/移动预算保持独立。
- 静态契约与 XML 检查不等于 Kotlin 类型编译或运行时验证。

## 5. 结论

Round131 已对文件管理器两个递归热点增加资源预算、取消响应和循环引用保护，并补齐属性统计错误反馈；未触碰用户指定保持不变的 YunX URL/旧下载数据、音乐/视频业务、LocalSend/云枢协议与数据库结构。源码包可作为 Round131 候选基线交由用户本地编译。
