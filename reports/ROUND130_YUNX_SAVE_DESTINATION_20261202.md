# Round130：YunX 八平台转存目录选择清风化

日期：2026-12-02  
基线：`清风工具箱_v2.3_Round129_YunX解析结果与取链界面清风化_20261202_src.tar.gz`  
应用版本：v2.3 / versionCode 5（本轮未升级应用版本）

## 本轮修改

1. 将 `embeddedInToolbox` 从 `ShareDetailScreen` 传递到八个平台的转存选择内容：夸克、迅雷、百度、139、UC、123、115、光鸭。每个 `SaveContent` 参数默认仍为 `false`，独立 YunX 模式不会启用新样式。
2. 扩展共享 `SaveStepScaffold`，仅在清风内嵌模式显示转存目标摘要卡。路径由当前平台 `Loaded.pathNames` 实时拼接根目录与当前层级，目录变化后随状态自动更新；已加载目录的子文件夹数量以带说明的标签展示。
3. 八个平台的目录行把 `embeddedInToolbox` 传给既有 `ShareFileRow`，复用清风文件类型标签与细描边。面包屑、返回上一级、打开目录、错误重试、转存按钮及原有列表仍然沿用各平台 ViewModel。
4. 新增目标摘要、提示和子文件夹数目的字符串资源，覆盖简体中文、繁体中文、英语、法语、日语。
5. 更新 AppVersion 公告、README、CHANGELOG 与 v2.3 发布说明；新增专项源码契约测试。

## 数据与行为边界

本轮是 UI 状态呈现和参数传播，没有替换平台数据流或转存业务函数。对比 Round129 原始归档，以下关键文件字节级一致：

- `ShareModels.kt`：`a5613e7f07a9519f061621fad9462341c6e4fd4558c3a5dca9cc6a92473d0e47`
- `DownloadTaskEntity.kt`：`4fa513556081a7fa372a1df84f5dcf97a92e0ecb4ee4656a69f270ab12f8853a`
- `ResolveViewModel.kt`：`d9e37f36e4ef0843f4e4d14bc59cb26743d6e0731d805627cbc4d5e9a80f87c3`
- `AppDatabase.kt`：`b12b6ef7f419b1b127ba00c4727a1befce38c1356f40827e82aa989d69c4674f`

因此没有更改分享文件模型、下载任务实体、转存 ViewModel、Room 数据库定义、下载 URL、旧任务记录或迁移，也没有新增 URL 加密。

## 验证

- Round130 转存目录契约：45/45。
- Round129 解析结果与取链回归：15/15。
- Round128 下载任务卡片回归：13/13。
- Round127 工作区回归：10/10。
- Round126 Compose 嵌入回归：15/15。
- Round106 YunX 集成回归：42/42。
- Round105 解析路由回归：17/17。
- 全项目离线静态门禁：XML 151/151、Kotlin 扫描 463 个、组合目的地 80 个、重复路由 0、未解析资源引用 0、错误 0、警告 0。
- Android 工程 XML（app 与 feature-yunx）：229/229 可解析。

### 未完成的验证

尝试运行 `./gradlew :app:compileDebugKotlin --offline --no-daemon`，Gradle Wrapper 仍尝试下载原配置 `https://mirrors.cloud.tencent.com/gradle/gradle-9.0.0-all.zip`，由于 `UnknownHostException: mirrors.cloud.tencent.com` 失败，Gradle 未启动。因此没有完成 Android Kotlin/Compose 编译、APK 构建、模拟器/真机检查或真实网盘登录与转存验收。没有修改 Gradle 镜像配置。

静态源码契约通过不等于八个平台在线转存成功；此版本仍是源码候选包，不应描述为已完成设备验收的正式 APK。
