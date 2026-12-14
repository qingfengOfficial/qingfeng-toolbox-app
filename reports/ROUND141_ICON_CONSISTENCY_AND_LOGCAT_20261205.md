# Round141 报告：图标一致性 + 应用内 catlog 日志系统（v2.4.0 / versionCode 15）

## 一、图标不一致的定位

用户反馈：**桌面图标是系统机器人，而“设置 → 应用 → 清风工具箱”里的图标是正常的**。

这条信息很关键，它把问题范围缩小到确定的一段：

| 读取方 | 走的接口 | 现象 |
| --- | --- | --- |
| 设置页（应用详情） | `ApplicationInfo.loadIcon()` → 直接读 `android:icon` | 正常 |
| 桌面启动器 | `LauncherApps` / `ActivityInfo.icon`（优先）+ 自己的图标缓存 | 机器人 |

结论：**PackageManager 侧资源没坏**，坏在“启动器这条链路”——部分启动器（尤其是云手机桌面、定制 ROM 桌面、装了图标包的桌面）优先读 `ActivityInfo.icon`，读不到就回退到自己的默认图标，而不是回退到 `ApplicationInfo.icon`。

## 二、处置

1. 新增统一图标资源 `res/drawable-nodpi/ic_qf_launcher.png`（512×512，青底 `#00A5B1` + 三条白色风线 + 白色方块，与品牌标识一致，无渐变避免 banding）。
2. `AndroidManifest.xml`：
   - `application` 的 `android:icon` / `android:roundIcon` → `@drawable/ic_qf_launcher`
   - `MainActivity` 显式补 `android:icon` / `android:roundIcon` → 同一资源
3. 桌面读 Application 还是读 Activity，拿到的都是同一张图；设置页与桌面不再可能出现两张不同的图。
4. 移除上一版 `mipmap-anydpi-v26` 自适应图标入口（v2.3.9 已移除，本版维持 PNG 方案），彻底不进入 `AdaptiveIconDrawable` 解析。

验证（`aapt2 dump badging`）：
```
application: label='清风工具箱' icon='res/drawable-nodpi-v4/ic_qf_launcher.png'
launchable-activity: name='com.toolbox.allinone.MainActivity' icon='res/drawable-nodpi-v4/ic_qf_launcher.png'
application-icon-120/160/240/320/480/640 → 全部同一张 PNG
```
`aapt2 dump xmltree AndroidManifest.xml` 显示 application 与 MainActivity 的 icon/roundIcon 资源 ID 相同（`@0x7f08012a`）。

## 三、日志系统（应用内 catlog）

目标：不再依赖“用户描述现象 + 开发者猜”，让应用自己能给出全部证据。

### 3.1 采集层

| 组件 | 职责 |
| --- | --- |
| `core/log/QfLog` | 统一日志中枢：8000 条环形缓冲、2MB×5 文件滚动、单线程写盘队列（调用方零阻塞）、`version` StateFlow 供 UI 防抖订阅 |
| `core/log/LogcatBridge` | `logcat --pid=<自身>` 持续捕获本进程全量输出（5000 行缓冲），ROM 限制时标记不可用并给出原因 |
| `core/log/LogGuard` | 未捕获异常快照、主线程卡顿看门狗（>1.5s）、生命周期、配置变更、内存压力、debug StrictMode |
| `core/log/LogAnalyzer` | 等级计数、高频 tag、重复报错聚合（≥3 次）、最近错误摘要 |
| `core/log/LogExporter` | 一键 zip：环境、全部日志文件、崩溃快照、运行缓冲、logcat、线程栈、诊断 |

### 3.2 崩溃现场包含什么

- 崩溃线程名、异常类型与消息、完整堆栈
- 应用版本、包名、Android 版本、机型、ABI、屏幕、pid/uid、JVM、内存
- 全部线程的栈（前 24 帧）
- 最近 300 条应用日志
- logcat 尾巴（600 行）
- native / java 内存占用

### 3.3 接入方式

- `ToolboxApp.onCreate` 里 `LogGuard.install(this)` 一次装好全部观测点。
- `AppLogger`（全项目历史调用点最多的门面）改为**转发到 QfLog**，签名保持不变，因此各模块原有 `AppLogger.i/w/e` 自动进入控制台，无需逐处改造。

### 3.4 控制台界面

设置 → 安全与诊断 → **日志控制台（catlog）**，五个标签：

1. **控制台**：本进程 logcat 原文，等宽字体按等级着色，支持等级过滤与关键字过滤、暂停跟随后可自由翻看历史。
2. **应用日志**：QfLog 结构化条目，含线程名与堆栈折叠。
3. **崩溃**：崩溃快照列表，可展开全文、复制。
4. **分析**：样本量、等级分布、高频 tag、重复报错、最近错误，附判定说明。
5. **设备**：运行环境全文，支持刷新并复制。

顶栏：搜索、暂停/继续跟随、刷新、导出 zip（SAF 保存）、清空（保留崩溃文件）。

### 3.5 性能约束

- 写日志只做“加锁入环形缓冲 + 入队”，不做文件 I/O；落盘在 `qf-log-writer` 单线程批量写。
- UI 不接收每条日志，只订阅 `version` 并在 220ms 防抖后整体取快照，避免高频重组。
- logcat 每 8 行推一次版本号，降低 StateFlow 更新频率。
- 环形缓冲与文件都有上限，长期运行不会把私有目录撑爆。

## 四、验证

- `:app:assembleDebug` 成功；`:app:testDebugUnitTest` + `:reader-core` + `:localsend-core` 共 **54 个单测全通过**（新增 `LogEntryTest` 6 个、`LogAnalyzerTest` 4 个）。
- `aapt2 dump badging`：versionCode 15 / versionName 2.4.0，application 与 launchable-activity 图标一致。
- APK 内 `res/drawable-nodpi-v4/ic_qf_launcher.png` 存在，23KB，512×512。

## 五、仍需用户侧确认

1. 卸载旧版后安装本版，桌面图标是否变为青色风线图标。
2. 若仍为机器人：进“日志控制台 → 设备”截图，或直接导出 zip 发回；同时说明桌面是不是第三方/云手机桌面。
3. 控制台里若显示“logcat 不可用”，属 ROM 限制，应用日志与崩溃快照仍然完整可用。

## 六、产物

- arm64 APK / universal APK / x86_64 APK（见交付列表）
- 源码包 + `PACKAGE_FILE_INDEX.sha256`