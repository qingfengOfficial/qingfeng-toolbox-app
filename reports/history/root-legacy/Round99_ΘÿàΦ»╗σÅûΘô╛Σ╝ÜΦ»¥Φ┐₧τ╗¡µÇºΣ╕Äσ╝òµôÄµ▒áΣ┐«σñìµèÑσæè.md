# Round99 阅读取链会话连续性与引擎池修复报告

## 本轮目标

在 Round98 已完成“音乐 QuickJS / 阅读 Rhino”分离的基础上，继续修复阅读书源跨页面状态丢失、临时引擎重复创建和引擎池生命周期竞争问题。本轮没有修改音乐模块取链代码。

## 修改内容

### 1. 阅读运行时提升到应用级

新增 `ReaderRuntimeContainer`，统一持有：
- `ReaderBookSourceRepository`
- `ReaderBookSourceEnginePool`

由 `AppContainer` 延迟创建并对阅读 UI 暴露。ReaderHub 和 ReaderScreen 现在取得同一仓库、同一引擎池，不再各自创建临时运行时。

### 2. 打通搜索到章节的会话连续性

ReaderHub 搜索、发现分组、目录读取继续通过应用级池执行；ReaderScreen 的初次目录加载、章节打开、下一章预加载也全部改用同一个池。相同书源的 Rhino 实例和 `java.put/get` 会话因此可跨 ReaderHub → ReaderScreen 导航保留，直到该书源实例因 LRU 淘汰或应用进程结束而释放。

### 3. 引擎池生命周期加固

- 同一书源仍由独立 `Mutex` 串行执行，避免共享 Rhino scope 并发访问。
- 增加引用计数，引用包括正在执行和等待锁的调用者。
- 空闲引擎最多保留 8 个，采用 LRU 淘汰，防止导入大量书源后引擎池无限增长。
- 只淘汰 `users == 0` 的空闲实例；活动/排队实例不会被淘汰。
- 关闭引擎池时立即清理空闲实例；活动实例等最后一个调用退出后再清理，避免释放正在执行的 Rhino 引擎。
- 引擎关闭与淘汰均在池锁外执行，避免长时间占用池监视器。

## 验证结果

| 验证项 | 结果 |
|---|---:|
| Round99 引擎池生命周期静态断言 | 13/13 |
| Reader Rhino 生命周期回归 | 10/10 |
| 书源导入兼容回归 | 11/11 |
| Round96 Reader 上下文回归 | 7/7 |
| 音乐/阅读架构边界 | 10/10 |
| 自定义书源阅读流程 | 11/11 |
| LocalSend 既有就绪检查 | 7/7 |
| Kotlin 引擎池隔离运行时测试 | 4 项通过：同源串行、LRU 淘汰、空闲实例释放、活动与排队任务退出后延迟释放 |
| 全项目离线静态质量门禁 | 151/151 XML；398 个 Kotlin 文件扫描；0 错误、0 警告 |

## 编译限制

尝试执行 `:app:compileDebugKotlin`，但项目的 `gradle-wrapper` 需要下载 Gradle 8.11.1，当前环境无法解析既定镜像 `mirrors.cloud.tencent.com`（UnknownHostException）。没有修改用户要求保留的 Gradle 镜像，也没有宣称 Android 工程编译、APK 构建或真机验证通过。

本轮单独抽取实际引擎池 Kotlin 类，使用本机 Kotlin 编译器和协程库编译并运行并发/淘汰测试；这不等同于完整 Android 工程编译。

## 未覆盖风险

- 任意第三方 JS 死循环仍无法保证被硬中断；不能宣称所有书源脚本都不会卡住或闪退。
- 当前验证以静态回归和 JVM 池行为测试为主，尚未对用户导入的全部 220 个书源逐个进行真实网络搜索、目录和正文测试。
- 仍需在 Android 设备上验证实际导航、进程回收、弱网、站点反爬和复杂书源 JS 兼容性。

## 音乐模块保护

音乐仍保留自己的 QuickJS 音源运行链路。本轮修改文件仅涉及 AppContainer 的 Reader 运行时组合、Reader 书源仓库中的 Reader 引擎池、ReaderHub、ReaderScreen、新增 ReaderRuntimeContainer 和回归测试；未修改音乐音源解析、音乐 JS 引擎或播放链路。
