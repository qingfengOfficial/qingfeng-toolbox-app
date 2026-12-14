# 最新补充：Round134 可构建基线与 JVM 测试（2026-12-03）

| 检查项 | 结果 | 说明 |
|---|---:|---|
| `:app:assembleDebug` | 通过 | JDK 17.0.21.1 / Gradle 9.0.0 / SDK 36；213 MB debug APK |
| `:app:testDebugUnitTest` | 19/19 | 0 failures / 0 errors / 0 skipped |
| YunX schema | 已生成 | `feature-yunx/schemas/.../24.json` |
| 静态质量门禁 | 通过 | XML 151/151；Kotlin 464；重复路由 0；资源引用 159/0；错误/警告 0 |
| `:app:lintDebug` | 80 errors / 950 warnings | 未清零，不阻断 debug 构建 |
| 安装/真机/双设备/真实账号 | 未执行 | 需用户验收 |

本轮首次真实编译修复了 Kotlin 2.4 DSL、Manifest `maxSdkVersion` 合并、Room 2.6.1 KSP `unexpected jvm signature V`（Room 2.8.5 + App KSP）及 11 个源码错误。详见 `reports/ROUND134_BUILD_BASELINE_20261203.md` 与 `reports/ROUND134_VALIDATION_20261203.txt`。

---

# 最新补充：Round121 阅读器核心书源链路（2026-11-30）

| 检查项 | 结果 | 说明 |
|---|---:|---|
| Round121 核心链路收尾契约 | 8/8 | 详情/目录诊断、停用书源认证顺序、聚合搜索超时反馈 |
| Round119 书籍详情/目录链路 | 16/16 | 新统一 `loadBook()` 链路契约 |
| Round120 HTTP 响应解码 | 8/8 | 纯 Kotlin/JVM smoke：GBK、BOM、gzip、deflate 与解压限额 |
| 阅读器历史回归入口 | 19/19 | Round120 报告列出的 19 个入口在 Round121 源码上重跑全部通过 |
| 离线静态质量门禁 | 通过 | XML 151/151；Kotlin 459 个文件；重复路由 0；资源引用错误 0；错误 0、警告 0 |
| AppVersion 独立 Kotlin 编译 | 通过 | 最小 SharedPreferences API 桩，不是 Android 工程编译 |

本轮实际执行 `./gradlew :app:compileDebugKotlin --offline --stacktrace`，Wrapper 在下载原有 Gradle 9.0.0 时因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 退出；Gradle 未启动，无 APK、无真机验收。未修改 Gradle 镜像。真实第三方书源搜索/详情/目录/正文端到端验收仍未执行。详见 `reports/ROUND121_READER_CORE_CHAIN_HARDENING_20261130.md` 与 `reports/ROUND121_TEST_RESULTS.txt`。

---

# Round71–78 合并验证索引

本文件是验证索引，不把静态检查描述为 Android 编译或真机验收。具体历史轮次原始日志见 `history/`；Round78 流畅度记录见 `ROUND78_PERFORMANCE_OPTIMIZATION_20261104.md`。

| 项目 | 最新记录 | 说明 |
|---|---:|---|
| Round71 定向回归 | 18/18 | 音乐链路与列表 |
| Round72 定向回归 | 13/13 | LX HTTP transport |
| Round73 定向回归 | 32/32 | 歌词与续播 |
| Round74 定向回归 | 27/27 | 目录/榜单 |
| Round75 定向回归 | 9/9 | LX 音源适配 |
| Round76 静态检查 | 15/15 | 运行时加固 |
| Round76 Kotlin 领域断言 | 14/14 | 仅领域文件 kotlinc 编译 |
| Round77 定向回归 | 26/26 | LX 动作协议 |
| Round78 流畅度专项静态断言 | 15/15 | 音乐封面、文件列表与 Lazy 列表复用 |
| Round80 LX 取链防截断静态断言 | 25/25 | 总闸/兜底预留、分层时间片、试听判定、切源记忆、3 处编译错误 |
| Round79 MeloX-Android 音乐增强静态断言 | 36/36 | 均衡器、LrcLib 歌词兜底、授权与隐私登记 |
| Node bridge smoke | 7/7 | Native bridge stub，不是真实 JNI |
| 安全源代码回归 | 17/17 | 静态断言 |
| MusicLogSanitizer 纯 Kotlin 冒烟 | 6/6 | 独立 kotlinc 编译并运行 |
| XML 解析 | 151/151 | 资源结构 |
| Kotlin 文件扫描 | 383 | 静态扫描 |
| 导航目的地 | 78，重复 0 | 静态扫描 |
| 资源引用 | 157，未解析 0 | 静态扫描 |
| 质量门禁 | 错误 0，警告 0 | 离线静态门禁 |
| Round60–70 定向回归 | 全部通过 | 文件、转换、二维码、小组件、阅读、视频、天气等；详见对应工具脚本输出 |

## 未执行
- Android Gradle 全工程编译（Round78 尝试后被 Wrapper 下载 DNS 阻断，未进入 Kotlin 编译）。
- APK assembly、安装、模拟器或真机播放。
- Round78 真实设备 FrameTiming/Macrobenchmark、60/90/120Hz 帧时间、掉帧率、内存峰值、温升与耗电。
- Round79 均衡器在各输出设备（扬声器/有线/蓝牙/USB）上的实际生效情况；LrcLib 真实联网命中率；Kotlin 编译（本环境无 kotlinc/Android SDK）。
- QuickJS JNI 真机执行与真实第三方音源网络验收。

不要把 `140/140`、`14/14`、`7/7` 和 `17/17` 相加当成唯一用例总数：测试集合有重叠，且类型不同。


## Round84–85 音乐链路与诊断增强（2026-11-07）

| 项目 | 结果 | 说明 |
|---|---:|---|
| Round84 Trace/脱敏/取消 | 25/25 | 参考 `test_round84_music_trace_pipeline.py` |
| Round85 网络恢复/LX 能力矩阵 | 18/18 | 静态行为断言，不代表真实音源服务可用性 |
| Round85 诊断中心/日志 | 9/9 | Trace 检索、筛选、日志轮转、顺序清理 |
| 历史与新增专项脚本 | 20/20 脚本通过 | 各脚本断言合计 416 项；Round76 另有 Kotlin 领域断言 14/14 |
| 安全源代码回归 | 17/17 | 静态断言 |
| MusicLogSanitizer 纯 Kotlin 冒烟 | 6/6 | 独立 kotlinc 编译并运行 |
| XML 解析 | 151/151 | 资源结构 |
| Kotlin 文件扫描 | 388 | 静态扫描 |
| 导航目的地 | 78，重复 0 | 静态扫描 |
| 资源引用 | 157，未解析 0 | 静态扫描 |
| 质量门禁 | 错误 0，警告 0 | 离线静态门禁 |

### 未执行（Round85）
- Android Gradle 编译与 APK 构建：Wrapper 下载 Gradle 8.11.1 时原有腾讯镜像域名 DNS 失败；未更改镜像源。
- Android SDK 不在当前容器环境中，因此无法通过本次静态回归替代真实 Android 编译。
- 实际导入音源的 128k / 320k / FLAC、403 / 404 / 429 / 5xx、Token 过期、DNS/TLS、真实 CDN 和弱网/恢复测试仍需真机环境。
- LX 兼容矩阵读取的是脚本初始化握手所声明的能力、平台 ID 和音质档位；这不证明上游服务端对这些档位当前可用。脚本自身初始化代码仍可能执行其自带逻辑。


## Round86 音乐统一音源调度器（2026-11-07）

| 项目 | 结果 | 说明 |
|---|---:|---|
| 历史与新增回归脚本 | 21/21 脚本通过 | 合计 440 项静态/单测断言 |
| Round86 音源调度专项 | 24/24 | 偏好排序、歌曲级记忆、熔断、网络并发、强刷隔离、手动切源保护 |
| URL 探针本地 HTTP smoke | 6/6 | 200 音频、403、404、429、503、HTML 登录页 |
| 独立 Kotlin 编译检查 | 3/3 | Probe/Scheduler/RequestCoordinator；使用 Android/类型依赖桩，非 app module 编译 |
| 安全源代码回归 | 17/17 | 静态断言 |
| XML 解析 | 151/151 | 资源结构 |
| Kotlin 文件扫描 | 389 | 静态扫描 |
| 导航目的地 | 78，重复 0 | 静态扫描 |
| 资源引用 | 157，未解析 0 | 静态扫描 |
| 质量门禁 | 错误 0，警告 0 | 离线静态门禁 |

### 未执行（Round86）
- Android Gradle 编译、APK 构建与安装：Gradle 8.11.1 Wrapper 下载原有腾讯镜像时 DNS `UnknownHostException`；没有修改镜像源。
- Android SDK 不在当前容器环境；独立 Kotlin stub 编译不是完整 Android 工程编译。
- 实际第三方音源、不同码率、登录态、签名/CDN 失效、长时间连续播放和真机切源/蓝牙测试仍未执行。


## Round87 音乐队列与局域网快传（2026-11-07）

| 项目 | 结果 | 说明 |
|---|---:|---|
| 文件快传专项 | 22/22 | 文件夹/目录、时间戳、Wi-Fi Network 选择、多设备、文本消息、远端 APK 接口 |
| 音乐队列专项 | 8/8 | 清空确认、拖动/箭头排序、移除撤销、歌词时钟与跟随 |
| 播放/天气/闹钟回归 | 31/31 | 历史专项；歌词 100ms 插值断言与实现同步 |
| 安全源代码回归 | 17/17 | 静态断言 |
| XML 解析 | 151/151 | 资源结构 |
| Kotlin 文件扫描 | 389 | 静态扫描 |
| 导航目的地 | 78，重复 0 | 静态扫描 |
| 资源引用 | 157，未解析 0 | 静态扫描 |
| 质量门禁 | 错误 0，警告 0 | 离线静态门禁 |

### 未执行（Round87）
- Android Gradle 编译仍因原有 `mirrors.cloud.tencent.com` DNS 失败，未更换镜像源；容器未配置 Android SDK。
- 没有进行真机文件夹传输、时间戳校验、Wi-Fi/热点互传、三设备并发、远端 APK 下载或 90 MiB/s 速度测试。
- 局域网仍为 HTTP 明文，PIN 不等于链路加密；详见 `SECURITY.md` 与 `reports/history/ROUND87_MUSIC_QUEUE_LAN_TRANSFER_20261107.md`。


## Round111 阅读器绘制体系第一轮（2026-11-21）

| 项目 | 结果 | 说明 |
|---|---:|---|
| 阅读绘制/选区/批注静态契约 | 33/33 | 图片、样式、NinePatch/平铺、装饰、当前页选区、本机批注及 Curl 触点冲突隔离 |
| Round110 Curl 手势接线 | 16/16 | 实时手势输入与边界保护回归 |
| Round109 Legado 书源重构 | 14/14 | 书源规则归一、发现页、动态请求路径 |
| 阅读 Rhino / 音乐 QuickJS 隔离 | 10/10 | 模块运行时隔离 |
| 离线质量门禁 | 通过 | XML 151/151；Kotlin 448 个文件；重复路由 0；未解析资源 0 |
| 纯模型 / 批注 Store JVM 桩编译 | 通过 | 最小 Compose / Android / JSON API 桩，不代表 Android 全工程构建 |

Android `:app:compileDebugKotlin` 在 Wrapper 下载既有 Gradle 9.0.0 分发包时因 `mirrors.cloud.tencent.com` DNS `UnknownHostException` 中止，未进入 Gradle 启动；没有 APK、模拟器或真机验收。详见 `ROUND111_READER_RENDERER_20261121.md` 与 `ROUND111_STATIC_CHECKS_20261121.txt`。
