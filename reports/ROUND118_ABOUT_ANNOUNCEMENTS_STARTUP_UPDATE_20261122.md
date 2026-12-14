# Round118 — 关于页面、公告中心与启动更新检查

**日期：** 2026-11-22  
**基线：** 清风工具箱 v2.3 / versionCode 5，Round117  
**交付类型：** 完整源码候选包（不是 APK）

## 本轮修改

### 1. 关于页重新分区

- “工具箱”信息栏使用现有 `mipmap-xxxhdpi/ic_launcher_round.png`，不再在产品介绍区域显示作者头像。
- 补齐产品定位、功能组成（文件与传输、阅读与媒体、日常工具、个性化）、应用版本/版本代码、包名、最低 Android 版本、技术栈、项目许可、数据原则及真实项目仓库入口。
- “作者”信息栏单独使用现有 `drawable-nodpi/author_avatar.jpg`，显示作者名称、Coolapk 作者主页和作者 GitHub 主页。项目仓库按钮位于工具箱产品信息区；个人 GitHub 主页不再错误标注为“GitHub 项目”。
- 不重绘、不互换现有图像资源。

### 2. 公告中心

- 最新公告独立重点卡片，历史公告默认折叠，点开单条查看正文。
- 使用有界 `LazyColumn` 与固定底部“全部标记已读”操作，避免历史公告长内容挤压头部。
- 已读标志及版本号使用一次 SharedPreferences transaction 写入；公告数据与首页/设置页面共用 `AppVersion.ANNOUNCEMENTS`。
- Round118 公告插入历史首位，历史公告按日期/版本顺序保留。

### 3. 更新检查与弹窗

- `Updater.checkDetailed()` 使用 GitHub latest Release API，返回 `Available`、`UpToDate`、`Failed` 三种结果。网络错误、API 限流、无 Release 不再混成“当前已是最新”。
- Activity 每次 `ON_RESUME` 时重新发起检查；请求在 IO dispatcher 执行，设置连接/读取超时，不长期缓存旧检查结果。
- 对比版本号按数字段处理，例如 `2.10 > 2.9`。只有远端 Release 版本高于安装版本才提示更新。
- 如果 Release 附带 APK asset，则弹窗打开已校验 HTTPS GitHub 下载域名的 APK URL；没有 APK 时打开 Release 详情页。Release 页面 URL 必须属于目标 GitHub 仓库。
- 弹窗展示本机版本、远端版本、Release 标题和说明正文，说明正文可滚动。
- 同一个 Release 在当前进程内只弹一次，避免从外部浏览器/下载页返回后重复弹窗；每次进入前台仍重新检查，重新启动应用后也会重新提示当前可用的新版本。
- 设置页手动检查可分别提示已是最新、远端仓库低于当前本地版本、网络/API 检查失败。
- 不新增权限，复用现有 `INTERNET` 权限；不升级 Lifecycle 依赖。`AutoUpdateDialog` 使用宿主 MainActivity 的 `LifecycleOwner`。

## 当前更新源状态

截至 2026-11-22，本轮检查的公开仓库 `qingfengOfficial/qingfeng-kit` latest Release 是 v2.2，而本地源码版本为 v2.3 / versionCode 5。因此检查逻辑已经接入，但当前不会把 v2.2 误判为可升级版本，也不会弹出回退安装提示。仓库需要先发布版本号高于 v2.3 的 Release，才会触发启动更新弹窗。此轮没有代替项目所有者发布 GitHub Release。

## 兼容与范围

- 应用版本仍为 `2.3` / `versionCode 5`。
- 音乐、阅读、视频 UI 不混合；本轮未修改音乐/视频业务代码。
- 阅读继续使用 Rhino，音乐取链继续使用 QuickJS；本轮更新代码没有引入阅读脚本运行时或 QuickJS。
- 未修改 Gradle Wrapper 镜像，未更改 YunX/LocalSend/云枢传输，不新增下载直链加密，不迁移旧下载记录，也未更改下载 URL schema。
- `MainActivity` 已存在根层 `AutoUpdateDialog()` 挂载点，本轮补足生命周期监听与提示逻辑。

## 验证结果

- Round118 源码契约：31/31。
- Round110–118 阅读器/书源/Curl/公告等回归主断言：253/253。
- EPUB 2.0/3.0 ZIP 结构夹具：12/12。
- Kotlin 独立检查：`AppVersion.kt` 使用最小 `SharedPreferences` 接口桩编译通过；`Updater.kt` 使用 Kotlin 1.9.0、真实 kotlinx-coroutines JVM 库和最小 `org.json` API 桩编译通过；版本比较 smoke 9/9。
- 离线静态质量门禁：XML 151/151；Kotlin 458 个文件；Compose destination 80 个、重复路由 0；资源引用 159 个、未解析 0；错误 0、警告 0。

上述接口桩/Kotlin/JVM 检查不等于 Android 全工程编译，也不验证 GitHub API 在设备上的真实联网行为。

## Android 构建限制

已实际执行：

```text
./gradlew :app:compileDebugKotlin --no-daemon --stacktrace
```

Gradle Wrapper 尝试下载原有 `gradle-9.0.0-all.zip`，但 DNS 解析 `mirrors.cloud.tencent.com` 失败并抛出 `UnknownHostException`。Gradle 进程未启动，未进入 Kotlin/Android 工程编译阶段。没有生成 APK，没有完成 Android Studio 构建或真机验证。本轮没有更换镜像地址。
