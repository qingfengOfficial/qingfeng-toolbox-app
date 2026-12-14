# Round129：YunX 解析结果与取链界面清风化

日期：2026-12-02  
基线：`清风工具箱_v2.3_Round128_YunX下载状态卡片优化_20261202_src.tar.gz`  
应用版本：v2.3 / versionCode 5（本轮未升级应用版本）

## 本轮实际修改

### 1. 解析结果摘要

`ShareDetailScreen` 新增 `embeddedInToolbox` 可选参数，默认 `false`。清风内嵌时，在面包屑下方展示真实的 `SharePlatform.displayName`、当前目录名称和清风解析标识。平台名称来自现有识别状态，不另行猜测或维护第二份平台映射。

### 2. 文件列表类型识别

清风内嵌文件行增加轻量类型标签，分类依据仅为已经返回的 `ShareFile.isdir` 和文件名扩展名：文件夹、图片、视频、音频、文本、文档、压缩包、安装包或普通文件。内嵌列表卡片增加细描边。没有增加接口调用、缩略图请求或新的文件数据字段。

### 3. 下载直链弹窗

`DownloadLinkDialog` 增加默认关闭的内嵌展示参数。清风内嵌模式显示来源平台、普通直链/HLS 类型及可用的文件大小信息。下载 URL 仍原样显示，长按和复制按钮仍复制 `link.downloadUrl` 的原始字符串；“开始下载”仍调用原有 `ResolveViewModel.startDownload(link)`。独立 YunX 的十余个其他调用点不传内嵌参数，因此保留原弹窗外观。

## 数据与业务边界

本轮只改 Compose 展示和页面参数透传，不改解析器、平台识别算法、文件列表请求、取链逻辑、下载队列或下载执行流程。通过与 Round128 归档逐字节比较，以下文件 SHA-256 未变化：

| 文件 | SHA-256 |
|---|---|
| `ShareModels.kt` | `a5613e7f07a9519f061621fad9462341c6e4fd4558c3a5dca9cc6a92473d0e47` |
| `DownloadTaskEntity.kt` | `4fa513556081a7fa372a1df84f5dcf97a92e0ecb4ee4656a69f270ab12f8853a` |
| `ResolveViewModel.kt` | `d9e37f36e4ef0843f4e4d14bc59cb26743d6e0731d805627cbc4d5e9a80f87c3` |

因此本轮没有修改原始下载 URL 字段、旧下载记录、Room schema 或迁移，也没有新增 URL 字段加密。Round126 以来的 YunX Compose 嵌入边界、音乐/视频/阅读器、LocalSend 和云枢模块均不在本轮修改范围。

## 验证结果

- Round129 专项源码契约：15/15。
- Round128 下载状态卡片回归：13/13。
- Round127 工作区回归：10/10。
- Round126 Compose 嵌入回归：15/15。
- Round106 YunX 集成回归：42/42。
- Round105 解析入口回归：17/17。
- 安全源码回归：17/17。
- 全项目静态质量门禁：XML 151/151；扫描 Kotlin 463 个；检查 Compose 导航目的地 80 个，重复路由 0；检查 Android 资源引用 159 个，未解析资源 0；错误 0、警告 0。

### 未完成的验证

已尝试执行：

```text
./gradlew :app:compileDebugKotlin --offline --no-daemon
```

Gradle Wrapper 需要下载原配置的 `gradle-9.0.0-all.zip`，但 `mirrors.cloud.tencent.com` DNS 解析失败，抛出 `UnknownHostException`，Gradle 尚未启动。本轮没有修改镜像配置。故本轮不能声称 Kotlin/Android 编译通过；未生成 APK，也未完成真机界面、真实网盘取链或真实下载验收。

## 更新记录

已更新 `AppVersion.kt` 的最新公告 ID、标题、正文和公告列表；同步更新 README、`CHANGELOG_v2.3.md` 与 v2.3 发布说明。应用版本仍为 v2.3 / versionCode 5。
