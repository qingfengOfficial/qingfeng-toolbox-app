# Round128：YunX 下载任务状态与进度卡片优化

日期：2026-12-02  
基线：`清风工具箱_v2.3_Round127_YunX三大工作区清风化_20261201_src.tar.gz`  
应用版本：v2.3 / versionCode 5（未升级）

## 本轮修改

1. 清风内嵌模式的单任务卡片增加状态徽标，明确区分等待、下载、暂停、失败、完成和分片合并阶段。
2. 已知总大小的任务显示当前百分比；合并阶段显示合并百分比，完成任务显示 100%。百分比从现有下载字节与合并统计计算，不写入数据库。
3. 文件夹下载组、组内子任务行和单任务卡片在内嵌模式下统一圆角与细描边，继续使用工具箱当前 Material 主题颜色。
4. 独立 YunX 模式通过 `embeddedInToolbox=false` 保持原有卡片外观。
5. `AppVersion`、应用内公告、README、v2.3 变更日志和发布说明更新为 Round128。

## 保留的业务行为与数据边界

- 保留暂停、继续、重试、删除、全部暂停/继续、删除全部、任务队列、文件夹展开/收起、长按复制直链/重新下载/删除、调试页、APK 安装和文件打开入口。
- 失败错误信息、速度、预计剩余时间和合并阶段原有进度显示继续使用原统计数据。
- 本轮只改 Compose 展示层；未修改 `DownloadTaskEntity` 字段、原始下载 URL、旧下载记录、Room schema/version 24、数据库迁移或 URL 字段加密策略。
- 没有改动 LocalSend、云枢、阅读器、音乐或视频模块；不接入 AAR，不加入 Boom。

## 验证结果

- Round128 下载卡片专项源码契约：13/13。
- Round127 YunX 工作区契约：10/10。
- Round126 YunX Compose 嵌入回归：15/15。
- Round106 YunX 集成与 XML 回归：42/42。
- Round105 解析入口回归：17/17。
- 离线静态质量门禁：Android XML 151/151；扫描 Kotlin 源文件 463 个；Composable destinations 80 个；重复路由 0；未解析资源引用 0；错误 0、警告 0。

## 未完成的验收

尝试执行 `./gradlew :app:compileDebugKotlin --offline --no-daemon`，Gradle Wrapper 仍需下载 `gradle-9.0.0-all.zip`，但原配置镜像域名 `mirrors.cloud.tencent.com` DNS 解析失败（`UnknownHostException`），因此 Gradle 未启动、Kotlin/Android 编译没有发生。没有生成 APK，也没有真机页面或真实网盘下载验收。未修改 Gradle 镜像源。

**结论：** Round128 的静态源码修改与回归检查完成；当前只能称为源码候选包，不能称为已编译或可正式发布的 APK。
