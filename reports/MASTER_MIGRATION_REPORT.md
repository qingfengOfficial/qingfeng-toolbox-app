# 清风工具箱 v2.2 音乐链路与跨模块持续整改总报告（Round71–78）

日期：2026-11-04  
当前基线：Round78  
整理原则：以 Round78 完整源码为唯一当前基线；Round71–77 的连续源码变更保留在当前工程，旧完整源码包不叠加合并，历史报告仅用于追溯。

## 1. 总体结论

Round71–77 连续围绕现有 Compose / Media3 / QuickJS 架构增强音乐模块；Round78 在此基线上追加跨模块流畅度优化。当前源码包含音乐搜索与播放解析、多音源候选回退、LX HTTP transport、MeloX 歌词领域适配、目录/榜单与账号歌单功能，以及 LX User API 的 `musicUrl`、`lyric`、`pic` 三类脚本动作桥接。

本次整理没有改变播放器架构，没有把 React Native、SwiftUI 或 Apple 专属运行时并入 Android 工程；也没有更换 Gradle 镜像或主动升级 Kotlin、Compose、Media3、QuickJS 依赖。

## 2. Round71–78 变更合并摘要

| 轮次 | 主要内容 | 关键成果 |
|---|---|---|
| 71 | 音乐播放链路与信息列表 | 多音源探测预算、共享取链生命周期、签名 URL 缓存可信度、搜索代际保护、歌曲/歌单信息展示 |
| 72 | LX HTTP transport | 请求取消、重定向安全、跨域敏感头清理、Cookie host 隔离、响应体上限、引擎关闭时取消在途请求 |
| 73 | MeloX 歌词与续播规则适配 | LRC/YRC 时间轴、翻译/罗马音对齐、逐字高亮、队列进度持久化与恢复、应用内 GPL 来源披露 |
| 74 | 音乐目录、排行榜与信息展示 | 歌手/专辑/歌单目录、详情与榜单分组；复用现有页面与数据结构 |
| 75 | LX 音源成熟适配 | 音质协商、429 冷却、脚本平台匹配、跨平台歌曲匹配与质量策略 |
| 76 | LX 运行时加固 | 音质别名归一、脚本能力过滤、QuickJS 同步与缓存计时修正、日志 Warning 级别 |
| 77 | LX User API 动作扩展 | `musicUrl` / `lyric` / `pic` 统一桥接；MusicInfo 字段适配；常用 Buffer/编码/加密子集；导入大小与 ZIP 展开限制 |
| 78 | 跨模块流畅度专项 | 音乐封面并发合并/资源限额/原子缓存；文件列表取消无效尺寸动画；小组件与音乐列表补充稳定 key/contentType |

### Round78 跨模块流畅度补充

- 音乐封面加载增加同 URL 请求合并、全局并发上限、下载字节和图片像素上限、24 MiB 内存预算、SHA-256 磁盘键及临时文件替换。
- 文件管理器固定尺寸列表/网格移除无效 `animateContentSize()`；Widget Center、音乐库和播放历史补充 Lazy 列表稳定 key/contentType。
- 小尺寸歌曲列表封面使用静态占位，避免每个可见列表项都运行独立无限 shimmer。完整细节见 `reports/ROUND78_PERFORMANCE_OPTIMIZATION_20261104.md`。

## 3. 当前音乐能力分层

### 3.1 播放与音源
- 清风继续使用 Media3 作为播放器，QuickJS 负责执行兼容音源脚本。
- 多音源候选有并发上限、预算控制、健康排序和失败回退。
- LX 脚本动作包括 `musicUrl`、`lyric`、`pic`；动作能力需按脚本声明判断。未声明 `actions` 的旧脚本仅保留 `musicUrl` 兼容。
- HTTP transport 支持请求取消、有限重定向、跨 origin 敏感头清理、Cookie 按 host 隔离及响应体大小限制。
- 音质策略覆盖已适配标签及 `flac32bit` 等别名；未知档位不得伪装为已支持档位。

### 3.2 歌词、封面与播放恢复
- 歌词统一承接 LRC/YRC、翻译、罗马音和逐词数据；脚本歌词失败时保留原生接口回退。
- 封面采用缓存优先，缓存缺失时调用脚本 `pic`，失败后走既有原生/目录接口。
- 播放队列及当前曲目进度有持久化恢复逻辑；设备级后台、蓝牙和真实音源切换仍需真机验收。

### 3.3 账号、歌单、榜单和下载
- 既有账号中心包含多平台会话与歌单读取；部分平台依赖用户配置可信 API 桥接地址。
- 账号歌单与在线歌单已有单曲下载、勾选批量下载及任务反馈衔接。
- Round74 已包含歌手/专辑/歌单目录与榜单分组。部分目录检索仍走网易云兼容接口，不能描述为所有平台统一目录搜索。

## 4. 上游来源与移植边界

### LX Music Mobile
- 使用其 User API 行为与脚本协议作为兼容目标，Android 侧由清风 QuickJS + OkHttp transport 承载。
- 未将 React Native 页面、Redux store、Track Player 或整套 JS/TS 应用复制进工程。
- 当前兼容为协议/行为适配，不等于完整实现 Node.js、浏览器 API 或所有 LX 音源脚本依赖。

### MeloX
- 用户提供的 MeloX 快照实际为 Swift/SwiftUI 项目，不是 Android/Kotlin 项目。
- Round73 适配了可移植歌词解析/对齐与播放队列恢复规则；Apple UI、AVFoundation、Core ML、Watch/macOS 专属模块未移植。
- 相关 GPL-3.0 覆盖代码的组合分发授权问题仍未解决。

## 5. 质量验证汇总（静态/定向）

Round71–78 验证记录给出的定向测试：
- Round71：18/18
- Round72：13/13
- Round73：32/32
- Round74：27/27
- Round75：9/9
- Round76：15/15 静态检查；14/14 Kotlin 领域断言
- Round77：26/26；Node bridge smoke 7/7
- Round78：流畅度专项静态断言 15/15；离线质量门禁通过，383 个 Kotlin 文件扫描、78 个导航目的地且重复 0、157 个资源引用且未解析 0、错误 0、警告 0
- 安全源代码回归：17/17
- XML：151/151；Kotlin 静态扫描：383 个文件；导航目的地：78 个、重复 0；资源引用：157 项、未解析 0；质量门禁错误 0、警告 0。

注意：Round77 汇总的 `140/140` 是 Round71–77 定向静态套件统计，不包含单独列出的 Kotlin 领域断言、Node smoke 与安全回归。各轮测试集合有部分复用，不应将所有轮次数字相加解释为独立测试用例总量。

## 6. 尚未完成的验收与阻塞项

1. 未完成 Android 全工程 `compileDebugKotlin` / `assembleDebug`、APK 安装及真机播放验收；Round78 尝试编译时仍在 Wrapper 下载阶段因 `UnknownHostException: mirrors.cloud.tencent.com` 失败。
2. Node bridge smoke 不等于 QuickJS JNI 实际执行；需在 Android 设备检查线程回调、异常传播、内存释放和关闭/取消竞态。
3. `formData` 当前仅支持字符串键值；Buffer/crypto 仅覆盖常用子集，不保证所有 LX 脚本兼容。
4. 尚未验证真实 QQ/酷狗/酷我音源、429/Retry-After、CDN 重定向、Range、后台连续切歌、蓝牙输出。
5. QuickJS Android wrapper 的来源与许可证证明仍是第三方发布阻塞项。
6. MeloX GPL-3.0 代码与清风原有自定义限制性授权协议存在组合分发兼容问题，需法律/权利人确认后才能公开分发相关组合版本。
7. LX Mobile 补充条款及其依赖许可证、缓存/历史数据处理要求尚未完成逐项合规证明。
8. Round78 的封面缓存/列表改动未完成真实设备 FrameTiming/Macrobenchmark；没有声称达到 60/90/120 FPS。

## 7. 推荐验收顺序

1. 用户本地执行 `./gradlew :app:compileDebugKotlin` 与 `./gradlew :app:assembleDebug`。
2. 安装 APK，先验证 QuickJS JNI 生命周期，再导入一份可信 LX 音源脚本。
3. 分别验证搜索、`musicUrl`、音质切换、`lyric`、`pic`、429 冷却、失败回退与连续播放。
4. 验证账号歌单读取、单曲/批量下载、下载恢复和榜单/目录页面。
5. 在公开分发前完成第三方 SBOM、NOTICE、GPL 组合授权和 QuickJS native wrapper 来源审查。

## 8. 轮次原始记录

每轮的原始整改报告、变更清单、验证日志和历史编译记录均保存在 `reports/history/`；本报告作为跨轮次合并摘要，不替代原始记录。
