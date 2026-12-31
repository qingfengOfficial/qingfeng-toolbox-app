# Round302 · 清风工具箱 R73 开源移植候选清单索引（2026-12-23）

版本基线：**2.6 / versionCode 26（不变）**。本文件把 R73 前给用户列出的两份候选清单固化为索引，并标注后续落地状态。

## 来源一：ImageToolbox 上游（Apache-2.0）

本地上游：`/home/user/qf_upstream_r69/ImageToolbox`；许可副本 `licenses/ImageToolbox-Apache-2.0.txt`、`app/src/main/assets/licenses/IMAGETOOLBOX_APACHE-2.0.txt`。

| 编号 | 模块 | 内容 | 落地状态 |
|---:|---|---|---|
| 1 | 渐变生成器 `feature/gradient-maker` | 线性 / 径向 / 扫描渐变 + 网格渐变 | ✅ R73 已完成直移（见 `CHANGELOG_v2.6_R73.md`） |
| 2 | 马赛克拼图 `feature/photomosaic` | 目标图 + 素材图库拼贴 | ✅ R73 已完成直移 |
| 3 | 图片堆叠 `feature/image-stacking` | 多图按图层堆叠合成 | ✅ R73 已完成直移 |
| 4 | 图片水印 `feature/watermarking` | 文字 / 图片 / 印章水印 | ✅ R74 已完成直移（WatermarkParams/WatermarkingType/WatermarkApplier + androidwm 9.0.0 本地 AAR，新增文字/Logo/隐藏写入/隐藏检测，见 `CHANGELOG_v2.6_R74.md`） |
| 5 | 多帧融合 `feature/multi-frame-fusion` | OpenCV 多图对齐融合 | 依赖 OpenCV + ORB + 光流，暂不满足依赖可控 |
| 6 | 图片拼接 `feature/image-stitch` | OpenCV + LightGlue 全景拼接 | 依赖重，暂不移植；现有长图拼接已覆盖基础场景 |
| 7 | 快捷设置磁贴 `feature/quick-tiles` | 通知栏磁贴快捷入口 | ✅ R73 已完成 4 个 TileService（打开主界面/渐变/马赛克拼图/图片堆叠） |
| 8 | 拼图布局 `feature/collage-maker` | t8rin.collages 模板拼图 | ✅ R74 已完成直移 `lib/collages` 全套 + layouts_*.xz 模板目录（5000+ 模板），新增「模板拼图」工具（见 `CHANGELOG_v2.6_R74.md`） |
| 9 | R71/R72 新工具强化 | 保存体验 / 恢复默认 / 批量 | R72 已做 IO 保存与恢复默认；R73 继续检查 |
| 10 | 主界面 / 主题 / 音乐 / 阅读器 / 影视 | UI 与动效补强 | 持续进行 |
| 11 | 权限触发与安卓版本适配 | 权限中心审计 | 已有 PermissionCenter，持续审查 |
| 12 | 全功能 bug 排查 | 静态检查与修复 | 持续进行 |

## 来源二：Voyage APK 开源清单（`voyage_open_source_reference`）

- 手工清单：`reports/voyage_open_source_reference/MANIFEST.md`（`assets/licenses/*.txt` 10 项）
- 全量依赖：`reports/voyage_open_source_reference/DEPENDENCIES.md`（1.0.17 共 589 项）
- 版本差异：`reports/voyage_open_source_reference_1.1.4/CHANGES_vs_1.0.17.md`（1.1.4 共 733 项）
- 早期 GitHub 补缺：`reports/ROUND281_GITHUB_OPEN_SOURCE_PORT_20261213.md`

| 编号 | 上游项目（许可证） | 可移植内容 | 说明 |
|---:|---|---|---|
| 13 | Signalsmith Stretch + Linear（MIT） | 高质量变速 / 独立变调 | 需 NDK 原生库，暂不直移 |
| 14 | libebur128（MIT） | EBU R128 / LUFS 响度 | ✅ R74 已接入独立「音频响度计」：用工程 FFmpeg ebur128 滤镜（libebur128 实现）输出 Integrated LUFS / LRA / True Peak，不新增原生库 |
| 15 | Moodist（MIT）+ Freesound（CC0） | 自然环境音库 | 当前仅有离线双耳节拍与合成噪声 |
| 16 | shazamio-core（MIT） | 音频指纹 | 听歌识曲已落地 |
| 17 | YuNet + MODNet + OpenCV（MIT / Apache-2.0） | 人脸检测 / 人像抠图 | 现状仅 Android FaceDetector 构图，不引入大模型 |
| 18 | LiteRT（Apache-2.0） | 端侧推理运行时 | 基础设施，暂不引入 |
| 19 | sherpa-onnx（Apache-2.0） | 离线 ASR / TTS | 模型体积大，暂不引入 |
| 20 | ECDICT / chinese-xinhua / chinese-dictionary（MIT） | 离线词典数据 | ✅ R75 已完成：整理为内置 gzip SQLite（38,243 英汉 / 14,810 汉字 / 304,228 词语 / 30,895 成语 / 14,031 歇后语），新增「离线词典」工具（见 `CHANGELOG_v2.6_R75.md`） |
| 21 | hanzi-writer-data（Arphic Public License） | 汉字笔顺 | ✅ R75 已完成：内置 3500 常用字笔顺包（4.6MB），逐笔动画 + 在线补字，新增「汉字笔顺」工具；许可副本 `licenses/ARPHIC_PUBLIC_LICENSE.txt` |
| 22 | Readability4j（Apache-2.0） | 网页正文提取 | ✅ R73 已接入独立「网页正文提取」工具（readability4j 1.0.8） |
| 23 | dev.snipme:highlights（Apache-2.0） | 语法高亮引擎 | ✅ R73 已接入独立「代码高亮」工具（highlights-jvm 1.0.0） |
| 24 | lib-recur（Apache-2.0） | RFC 5545 重复规则 | ✅ R73 已接入独立「重复规则 RRULE」工具（lib-recur 0.16.1） |
| 25 | libphonenumber（Apache-2.0） | 手机号解析校验 | ✅ R73 已接入独立「手机号解析」工具（libphonenumber 9.0.46） |
| 26 | CyberChef（Apache-2.0） | 编码转换配方 | ✅ R75 已完成：Kotlin 原生实现 28 种链式算子（编码/经典密码/哈希/文本），新增「编码配方」工具；不内嵌 CyberChef Web 运行时 |
| 27 | AndroidLiquidGlass / backdrop（Apache-2.0） | 液态玻璃效果 | ✅ R75 已完成：`io.github.kyant0:backdrop:1.0.6`（compileSdk 36 兼容），玻璃胶囊导航接入 `layerBackdrop` + `drawBackdrop` 真模糊/高光，Haze 保留回退 |
| 28 | Miuix（Apache-2.0） | 玻璃 / 模糊 / 圆角组件 | ✅ R75 已完成：`miuix-squircle 0.9.3` 本地 AAR（仅调整 minCompileSdk 元数据），工具卡片改用 `squircleSurface`/`squircleBorder` 超椭圆 |
| 29 | XXPermissions（Apache-2.0） | 安卓权限适配框架 | ✅ R75 已完成：`XXPermissions 28.3` 接入 `ModulePermissionGate`，统一跨版本运行时权限请求与「不再询问」识别 |
| 30 | JmDNS（Apache-2.0） | mDNS 服务发现 | ✅ R75 已完成：`org.jmdns:jmdns:3.6.3`，新增「局域网发现」工具并广播本机 `_qingfeng._tcp.local.` |
| 31 | Flinger（MIT） | Compose 惯性滚动 | ✅ R75 已完成：`com.github.iamjosephmj:flinger:2.1.0`，工具中心与备忘列表接入 `FlingPresets.smooth()` |
| 32 | multiplatform-markdown-renderer（Apache-2.0） | Markdown 渲染 | ✅ R75 已完成：`0.40.2`（compileSdk 36 兼容），备忘 `MarkdownPreview` 替换为原生 Compose `Markdown` 渲染 |
| 33 | SnakeYAML Engine 2.10（Apache-2.0） | YAML 1.2 解析 / YAML↔JSON | ✅ R76 已移植（未编译验证）：新增「YAML 工具」（`texttools/YamlEngine.kt`、`YamlToolScreen.kt`），见 `CHANGELOG_v2.6_R76.md` |
| 34 | smbj 0.15.0（Apache-2.0） | SMB / Samba 客户端 | ✅ R77 已移植（未编译验证）：新增「SMB 文件浏览」（`remotefs/SmbBrowserEngine.kt`、`RemoteFileBrowserScreen.kt`），SMB2/SMB3 目录浏览与文本预览 |
| 35 | jsch 2.28.8（ISC / Revised BSD） | SSH / SFTP 客户端 | ✅ R77 已移植（未编译验证）：新增「SSH / SFTP 浏览」（`remotefs/SftpBrowserEngine.kt`），仅 SFTP 浏览与文本预览，不执行 Shell |
| 36 | NanoHTTPD 2.3.1（BSD-3-Clause） | 本地 HTTP 文件服务器 | ✅ R76 已移植（未编译验证）：新增「HTTP 文件服务器」（SAF 目录浏览/下载/可选 PUT 上传，`network/QfHttpFileServer.kt`、`HttpFileServerScreen.kt`） |
| 37 | weupnp 0.1.4（LGPL-2.1+） | UPnP IGD 端口映射 | ✅ R76 已移植（未编译验证）：新增「UPnP 端口映射」（发现网关/外网 IP/映射增删，`network/UpnpPortMapper.kt`、`UpnpPortMappingScreen.kt`） |
| 38 | dnsjava 3.6.5（BSD-3-Clause） | 完整 DNS 记录查询 | ✅ R76 已移植（未编译验证）：网络诊断 DNS 模式支持 10 种记录类型与 3 种解析器（`network/DnsLookup.kt`、`NetworkDiagnosticsScreen.kt`） |
| 39 | Apache POI 6.0.0（Apache-2.0） | Office 文档读写 | ✅ R77 已移植（未编译验证）：新增「Office 旧版文档」（`filetools/OfficeLegacyEngine.kt`、`OfficeLegacyScreen.kt`），.xls/.doc/.ppt 读取与 CSV→.xls；无 poi-ooxml，不支持 xlsx/docx/pptx |
| 40 | exp4j 0.4.8 + Commons Math 3.6.1（Apache-2.0） | 计算能力增强 | ✅ R76 已移植（未编译验证）：计算器表达式改 exp4j 并新增统计回归面板（`CalculatorViewModel.kt`、`StatisticsEngine.kt`、`StatisticsCard.kt`） |
| 41 | unit-api 2.2 + Indriya 2.2.4（BSD-3-Clause） | 单位换算增强 | ✅ R76 已移植（未编译验证）：新增 18 类 67 项 SI 扩展，换算器合计 37 类 180 项（`units/IndriyaCatalog.kt`、`ConverterScreen.kt`） |
| 42 | Compose 小件库 | Compose 组件补充 | ✅ R77 已移植（未编译验证）：kizitonwose Calendar 2.10.1 新增「开源月历」；Reorderable 3.1.0 接入快捷入口长按拖动排序（`KizitonwoseCalendarScreen.kt`、`QuickToolPickerScreen.kt`） |
| 43 | vico（Apache-2.0） | Compose 图表 | ✅ R77 已移植（未编译验证）：锁定 Vico 3.2.3（compileSdk 36），阅读统计 7 日趋势改为 `CartesianChartHost` 折线图（`ReaderHubScreen.kt`） |
| 44 | mocharealm lyrics | 歌词解析 | ✅ R77 已移植（未编译验证）：锁定 lyrics-core 0.4.5 + lyrics-ui 1.0.19，新增「歌词工坊」，`LyricParser.parseAny` 回退 AutoParser（`MochaLyricsCodec.kt`、`LyricsStudioScreen.kt`） |
| 45 | luaj（MIT） | Lua 脚本运行时 | ✅ R77 已移植（未编译验证）：新增「Lua 脚本」（`texttools/LuaScriptEngine.kt`、`LuaScriptScreen.kt`），LuaJ 3.0.1 沙箱禁用 io/os/package/luajava |
| 46 | telephoto（Apache-2.0） | Compose 图片缩放 / 加载 | ✅ R77 已移植（未编译验证）：看图页替换为 Telephoto 0.19.0 `Modifier.zoomable`，移除旧 zoomable 依赖（`ImageViewerScreen.kt`、`app/build.gradle.kts`） |

## 索引位置

- 项目 README「文档索引」已加入本文件链接。
- 后续每轮落地情况直接更新本表状态列，不再另起重复清单。
- R73 完成详情与未做项（重型原生/模型/大数据项）见 `CHANGELOG_v2.6_R73.md` 与 `reports/ROUND303_R73_OPEN_SOURCE_PORT_20261223.md`。
- R74 完成详情（模板拼图、图片数字水印、音频响度计）见 `CHANGELOG_v2.6_R74.md` 与 `reports/ROUND304_R74_OPEN_SOURCE_PORT_20261223.md`。
- R75 完成详情（#20/#21/#26–#32：离线词典、汉字笔顺、编码配方、局域网发现、backdrop、Miuix、XXPermissions、JmDNS、Flinger、multiplatform-markdown-renderer）见 `CHANGELOG_v2.6_R75.md` 与 `reports/ROUND305_R75_OPEN_SOURCE_PORT_20261223.md`。
- R76 完成详情（A 组 #33/#36/#37/#38/#40/#41：YAML、HTTP 文件服务器、UPnP 端口映射、dnsjava、exp4j + Commons Math、unit-api + Indriya）见 `CHANGELOG_v2.6_R76.md` 与 `reports/ROUND306_R76_OPEN_SOURCE_PORT_20261223.md`；R76 仅源码/依赖/许可/文档，尚未编译验证。
- R77 完成详情（剩余组 #34/#35/#39/#42/#43/#44/#45/#46：SMB、SSH/SFTP、Apache POI、Calendar + Reorderable、Vico、mocharealm lyrics、LuaJ、Telephoto）见 `CHANGELOG_v2.6_R77.md` 与 `reports/ROUND307_R77_OPEN_SOURCE_PORT_20261224.md`；R77 仅源码/依赖/路由/许可/文档，按要求未运行 Gradle，尚未编译验证。
